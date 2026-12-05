package com.example.lifecycle

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.util.concurrent.atomic.AtomicBoolean

data class CrashlyticsRecordedEvent(
    val timestampMs: Long,
    val type: String,
    val stage: String,
    val message: String,
    val stackTracePreview: String = "",
)

/**
 * Centralized Firebase Crashlytics wrapper that captures non-fatal runtime/UI/GPU exceptions,
 * lifecycle & navigation breadcrumbs, configuration keys, and uncaught thread crashes with
 * full stack traces while remaining safe during isolated unit tests.
 */
object WesalCrashlytics {

    const val TAG = "WesalCrashlytics"
    private const val MAX_EVENTS = 64

    private val eventsInitialized = AtomicBoolean(false)
    private val crashlyticsConfigured = AtomicBoolean(false)
    private val lock = Any()
    private val recordedEvents = ArrayDeque<CrashlyticsRecordedEvent>(MAX_EVENTS)

    @Volatile
    private var appContextRef: Context? = null

    fun initialize(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx

        if (!crashlyticsConfigured.get()) {
            crashlyticsOrNull(appCtx)?.let { crashlytics ->
                if (crashlyticsConfigured.compareAndSet(false, true)) {
                    runCatching {
                        crashlytics.isCrashlyticsCollectionEnabled = true
                        crashlytics.setCustomKey("app_version_name", BuildConfig.VERSION_NAME)
                        crashlytics.setCustomKey("app_version_code", BuildConfig.VERSION_CODE)
                        crashlytics.setCustomKey("build_type", if (BuildConfig.DEBUG) "debug" else "release")
                        crashlytics.setCustomKey("device_sdk_int", Build.VERSION.SDK_INT)
                        crashlytics.log("WesalCrashlytics initialized")
                    }.onFailure { err ->
                        crashlyticsConfigured.set(false)
                        Log.w(TAG, "Crashlytics setup skipped: ${err.message}")
                    }
                }
            }
        }

        if (eventsInitialized.compareAndSet(false, true)) {
            appendEvent(
                type = "INIT",
                stage = "application",
                message = "Crashlytics initialized (debug=${BuildConfig.DEBUG})",
            )
        }
    }

    fun logBreadcrumb(message: String) {
        crashlyticsOrNull()?.let { crashlytics ->
            runCatching { crashlytics.log(message) }
        }
        appendEvent(type = "BREADCRUMB", stage = "trace", message = message)
    }

    fun setCustomKey(key: String, value: String) {
        if (key.isBlank()) return
        crashlyticsOrNull()?.let { crashlytics ->
            runCatching { crashlytics.setCustomKey(key, value) }
        }
    }

    fun setCustomKey(key: String, value: Boolean) {
        if (key.isBlank()) return
        crashlyticsOrNull()?.let { crashlytics ->
            runCatching { crashlytics.setCustomKey(key, value) }
        }
    }

    fun recordNonFatal(
        stage: String,
        throwable: Throwable,
        extras: Map<String, String> = emptyMap(),
    ) {
        val stackPreview = throwable.stackTraceToString().take(1500)
        crashlyticsOrNull()?.let { crashlytics ->
            runCatching {
                crashlytics.setCustomKey("error_stage", stage)
                crashlytics.setCustomKey("last_lifecycle", WesalActivityLifecycleLogger.lastTransitionSummary)
                extras.forEach { (k, v) ->
                    if (k.isNotBlank()) crashlytics.setCustomKey(k, v)
                }
                crashlytics.log("NonFatal[$stage]: ${throwable.javaClass.simpleName}: ${throwable.message}")
                crashlytics.recordException(throwable)
            }.onFailure { err ->
                Log.w(TAG, "Failed forwarding non-fatal to Crashlytics: ${err.message}")
            }
        }
        Log.e(TAG, "Recorded non-fatal [$stage]: ${throwable.javaClass.simpleName}: ${throwable.message}", throwable)
        appendEvent(
            type = "NON_FATAL",
            stage = stage,
            message = "${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}",
            stackTracePreview = stackPreview,
        )
    }

    fun recordFatalContext(threadName: String, throwable: Throwable) {
        val stackPreview = throwable.stackTraceToString().take(1500)
        crashlyticsOrNull()?.let { crashlytics ->
            runCatching {
                crashlytics.setCustomKey("fatal_thread", threadName)
                crashlytics.setCustomKey("last_lifecycle", WesalActivityLifecycleLogger.lastTransitionSummary)
                crashlytics.log("Uncaught[$threadName]: ${throwable.javaClass.simpleName}: ${throwable.message}")
            }
        }
        appendEvent(
            type = "FATAL_CONTEXT",
            stage = "uncaught_exception",
            message = "thread=$threadName ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}",
            stackTracePreview = stackPreview,
        )
    }

    fun recentEvents(): List<CrashlyticsRecordedEvent> = synchronized(lock) {
        recordedEvents.toList()
    }

    fun clearEventsForTest() {
        synchronized(lock) {
            recordedEvents.clear()
        }
    }

    private fun crashlyticsOrNull(ctx: Context? = appContextRef): FirebaseCrashlytics? {
        return runCatching {
            val context = ctx
            if (context != null) {
                if (FirebaseApp.getApps(context).isEmpty()) return null
            } else {
                FirebaseApp.getInstance()
            }
            FirebaseCrashlytics.getInstance()
        }.getOrNull()
    }

    private fun appendEvent(
        type: String,
        stage: String,
        message: String,
        stackTracePreview: String = "",
    ) {
        synchronized(lock) {
            if (recordedEvents.size >= MAX_EVENTS) recordedEvents.removeFirst()
            recordedEvents.addLast(
                CrashlyticsRecordedEvent(
                    timestampMs = System.currentTimeMillis(),
                    type = type,
                    stage = stage,
                    message = message,
                    stackTracePreview = stackTracePreview,
                )
            )
        }
    }
}
