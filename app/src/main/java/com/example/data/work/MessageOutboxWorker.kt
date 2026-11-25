package com.example.data.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.firestore.FirestoreProvider
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.repository.ChatRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OutboxProcessingResult(
    val deliveredCount: Int = 0,
    val rescheduledCount: Int = 0,
    val permanentlyFailedCount: Int = 0,
    val immediateRetryRecommended: Boolean = false,
    val earliestNextRetryAtMillis: Long? = null,
)

object OutboxRetryClassifier {
    @Volatile
    private var uploadBucketUnavailableInSession: Boolean = false

    fun isUploadBucketUnavailable(): Boolean = uploadBucketUnavailableInSession

    fun resetSessionUploadStateForTest() {
        uploadBucketUnavailableInSession = false
    }

    fun recordUploadFailure(error: Throwable) {
        val storageException = generateSequence(error) { it.cause }
            .filterIsInstance<StorageException>()
            .firstOrNull()
        if (storageException != null) {
            if (storageException.errorCode in setOf(
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND,
                ) || storageException.httpResultCode == 404
            ) {
                uploadBucketUnavailableInSession = true
            }
            return
        }
        val msg = error.message?.lowercase().orEmpty()
        if ((msg.contains("bucket") && msg.contains("not found")) ||
            msg.contains("object does not exist at location")
        ) {
            uploadBucketUnavailableInSession = true
        }
    }

    fun isRetryableFailure(error: Throwable): Boolean {
        if (error is CancellationException) return true
        val firestoreException = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreException != null) {
            return when (firestoreException.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.NOT_FOUND,
                FirebaseFirestoreException.Code.ALREADY_EXISTS,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                FirebaseFirestoreException.Code.OUT_OF_RANGE,
                FirebaseFirestoreException.Code.UNIMPLEMENTED,
                FirebaseFirestoreException.Code.DATA_LOSS,
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> false

                FirebaseFirestoreException.Code.ABORTED,
                FirebaseFirestoreException.Code.CANCELLED,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.INTERNAL,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.UNKNOWN,
                FirebaseFirestoreException.Code.OK -> true
            }
        }
        val storageException = generateSequence(error) { it.cause }
            .filterIsInstance<StorageException>()
            .firstOrNull()
        if (storageException != null) {
            if (storageException.httpResultCode in setOf(401, 403, 404)) return false
            return when (storageException.errorCode) {
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_PROJECT_NOT_FOUND,
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_QUOTA_EXCEEDED -> false
                else -> true
            }
        }
        return when (error) {
            is IllegalArgumentException,
            is IllegalStateException -> false
            is IOException -> true
            else -> true
        }
    }

    fun isStorageConfigurationOrAuthFailure(error: Throwable): Boolean {
        val storageException = generateSequence(error) { it.cause }
            .filterIsInstance<StorageException>()
            .firstOrNull()
        if (storageException != null) {
            return storageException.errorCode in setOf(
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_QUOTA_EXCEEDED,
            ) || storageException.httpResultCode in setOf(401, 403, 404)
        }
        val msg = error.message?.lowercase().orEmpty()
        return (msg.contains("bucket") && msg.contains("not found")) ||
            msg.contains("does not exist") ||
            msg.contains("terminated the upload session") ||
            msg.contains("app check") ||
            (msg.contains("storage") && (msg.contains("403") || msg.contains("404")))
    }

    fun formatArabicFailureReason(error: Throwable): String {
        val firestoreException = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreException != null) {
            return when (firestoreException.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "لا توجد صلاحية لإرسال هذه الرسالة في المحادثة"
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "تعذر الاتصال بالخادم، ستُعاد المحاولة تلقائياً"
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "المحادثة غير موجودة أو لم تعد متاحة"
                else -> firestoreException.localizedMessage ?: "تعذر تسليم الرسالة"
            }
        }
        val storageException = generateSequence(error) { it.cause }
            .filterIsInstance<StorageException>()
            .firstOrNull()
        if (storageException != null) {
            return when {
                storageException.errorCode in setOf(
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND,
                ) || storageException.httpResultCode == 404 ->
                    "خدمة التخزين السحابي غير مفعّلة لهذا المشروع بعد"
                storageException.errorCode in setOf(
                    StorageException.ERROR_NOT_AUTHORIZED,
                    StorageException.ERROR_NOT_AUTHENTICATED,
                ) || storageException.httpResultCode in setOf(401, 403) ->
                    "لا توجد صلاحية لرفع المرفق إلى التخزين السحابي"
                storageException.errorCode == StorageException.ERROR_QUOTA_EXCEEDED ->
                    "تم تجاوز حصة التخزين السحابي المتاحة"
                storageException.errorCode in setOf(
                    StorageException.ERROR_RETRY_LIMIT_EXCEEDED,
                    StorageException.ERROR_CANCELED,
                ) ->
                    "تعذر رفع المرفق، ستُعاد المحاولة تلقائياً"
                else -> storageException.localizedMessage ?: "تعذر رفع المرفق إلى التخزين السحابي"
            }
        }
        return error.localizedMessage?.take(280) ?: "تعذر إرسال الرسالة، بانتظار إعادة المحاولة"
    }
}

/**
 * Durable background WorkManager task that processes persistent outgoing messages stored in
 * `/users/{uid}/outboxMessages/{outboxId}` and retries transient failures with exponential backoff
 * even if the application process was killed while offline or mid-send.
 */
class MessageOutboxWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val expectedUid = inputData.getString(KEY_EXPECTED_UID)?.takeIf { it.isNotBlank() }
        if (expectedUid != null && expectedUid != uid) return Result.success()
        val db = FirestoreProvider.getInstance(applicationContext)
        val chatRepository = ChatRepository(db, Firebase.auth)

        val senderName = runCatching {
            val snap = FirestoreProvider.getDocumentWithCacheFallback(
                db.collection("users").document(uid),
                timeoutMs = 1_500L,
            )
            snap?.getString("displayName")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم وصال"

        val targetOutboxId = inputData.getString(KEY_OUTBOX_ID)?.takeIf { it.isNotBlank() }

        return try {
            val summary = chatRepository.processPendingOutbox(
                senderName = senderName,
                targetOutboxId = targetOutboxId,
            )

            val earliestNext = summary.earliestNextRetryAtMillis
            if (earliestNext != null && summary.rescheduledCount > 0) {
                val delayMs = (earliestNext - System.currentTimeMillis()).coerceAtLeast(5_000L)
                MessageOutboxScheduler.scheduleDelayedFlush(
                    context = applicationContext,
                    delayMillis = delayMs,
                )
            }

            if (summary.immediateRetryRecommended && runAttemptCount < MAX_WORKER_ATTEMPTS) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (OutboxRetryClassifier.isRetryableFailure(e) && runAttemptCount < MAX_WORKER_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_OUTBOX_ID = "outbox_id"
        const val KEY_EXPECTED_UID = "expected_uid"
        private const val MAX_WORKER_ATTEMPTS = 6
    }
}

object MessageOutboxScheduler {
    const val UNIQUE_FLUSH_WORK_NAME = "wesal_outbox_flush"
    const val UNIQUE_DELAYED_RETRY_WORK_NAME = "wesal_outbox_delayed_retry"
    const val TAG_OUTBOX = "wesal_message_outbox"
    private const val BACKOFF_SECONDS = 15L

    fun enqueueFlush(
        context: Context,
        outboxId: String? = null,
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val expectedUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val pairs = buildList {
            if (!outboxId.isNullOrBlank()) add(MessageOutboxWorker.KEY_OUTBOX_ID to outboxId)
            if (!expectedUid.isNullOrBlank()) add(MessageOutboxWorker.KEY_EXPECTED_UID to expectedUid)
        }.toTypedArray()
        val input = workDataOf(*pairs)

        val request = OneTimeWorkRequestBuilder<MessageOutboxWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .setInputData(input)
            .addTag(TAG_OUTBOX)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueWorkName = UNIQUE_FLUSH_WORK_NAME,
                existingWorkPolicy = ExistingWorkPolicy.REPLACE,
                request = request,
            )
        }
    }

    fun scheduleDelayedFlush(
        context: Context,
        delayMillis: Long,
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val expectedUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val input = if (!expectedUid.isNullOrBlank()) {
            workDataOf(MessageOutboxWorker.KEY_EXPECTED_UID to expectedUid)
        } else {
            workDataOf()
        }

        val request = OneTimeWorkRequestBuilder<MessageOutboxWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(5_000L), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .setInputData(input)
            .addTag(TAG_OUTBOX)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueWorkName = UNIQUE_DELAYED_RETRY_WORK_NAME,
                existingWorkPolicy = ExistingWorkPolicy.REPLACE,
                request = request,
            )
        }
    }

    fun syncPending(context: Context, items: List<OutboxMessage>) {
        val now = System.currentTimeMillis()
        val retryable = items.filter {
            val status = it.resolvedStatus()
            (status == OutboxStatus.QUEUED || status == OutboxStatus.SENDING) && it.hasRemainingRetries()
        }
        if (retryable.isEmpty()) return

        val readyNow = retryable.any { it.nextRetryAtMillis <= now }
        if (readyNow) {
            enqueueFlush(context)
        } else {
            val nextAt = retryable.minOf { it.nextRetryAtMillis }
            scheduleDelayedFlush(context, (nextAt - now).coerceAtLeast(5_000L))
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(UNIQUE_FLUSH_WORK_NAME)
            wm.cancelUniqueWork(UNIQUE_DELAYED_RETRY_WORK_NAME)
        }
    }
}
