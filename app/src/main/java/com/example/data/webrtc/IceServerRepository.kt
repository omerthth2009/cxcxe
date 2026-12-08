package com.example.data.webrtc

import android.util.Log
import com.example.data.media.SupabaseStorageConfig
import com.example.lifecycle.ErrorDomain
import com.example.lifecycle.WesalCrashlytics
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class IceFetchResult(
    val specs: List<IceServerSpec>,
    val hasTurnRelay: Boolean,
    val fromServer: Boolean,
)

class IceServerRepository(
    private val configProvider: () -> SupabaseStorageConfig = { SupabaseStorageConfig.fromBuildConfig() },
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val firebaseTokenProvider: suspend (forceRefresh: Boolean) -> String = defaultFirebaseTokenProvider(),
) {
    suspend fun fetchIceServersForCall(callId: String): IceFetchResult = withContext(Dispatchers.IO) {
        val fallback = IceFetchResult(
            specs = IceServerConfigBuilder.defaultStunSpecs(),
            hasTurnRelay = false,
            fromServer = false,
        )
        val cleanCallId = callId.trim()
        if (cleanCallId.isBlank()) {
            return@withContext fallback
        }
        val cfg = configProvider()
        if (!cfg.isConfigured()) {
            return@withContext fallback
        }

        try {
            var token = firebaseTokenProvider(false)
            if (token.isBlank()) {
                return@withContext fallback
            }

            var (code, bodyStr) = executeTurnIcePost(cfg, token, cleanCallId)
            if (code == 401) {
                val refreshed = runCatching { firebaseTokenProvider(true) }.getOrNull().orEmpty()
                if (refreshed.isNotBlank() && refreshed != token) {
                    token = refreshed
                    val retryResult = executeTurnIcePost(cfg, token, cleanCallId)
                    code = retryResult.first
                    bodyStr = retryResult.second
                }
            }

            if (code !in 200..299) {
                runCatching { Log.w(TAG, "turn-ice endpoint returned HTTP $code; falling back to STUN only") }
                WesalCrashlytics.logWarning(
                    domain = ErrorDomain.WEBRTC,
                    stage = "turn_ice_http_fallback",
                    message = "turn-ice HTTP $code",
                )
                return@withContext parseEdgeIceServersJson(bodyStr, fromServer = false)
            }

            return@withContext parseEdgeIceServersJson(bodyStr, fromServer = true)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            runCatching { Log.w(TAG, "turn-ice request failed (${t.javaClass.simpleName}); falling back to STUN only") }
            WesalCrashlytics.logWarning(
                domain = ErrorDomain.WEBRTC,
                stage = "turn_ice_network_fallback",
                message = "turn-ice fallback: ${t.javaClass.simpleName}",
            )
            fallback
        }
    }

    private suspend fun executeTurnIcePost(
        cfg: SupabaseStorageConfig,
        firebaseToken: String,
        callId: String,
    ): Pair<Int, String> {
        val payload = JSONObject().apply {
            put("callId", callId)
        }
        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        val anonKey = cfg.anonKey.trim()
        val reqBuilder = Request.Builder()
            .url("${cfg.normalizedBaseUrl}/functions/v1/turn-ice")
            .header("apikey", anonKey)
            .header("X-Firebase-Auth", "Bearer $firebaseToken")
            .header("Content-Type", "application/json")
            .header("Cache-Control", "no-store")
            .post(body)
        if (!anonKey.startsWith("sb_publishable_")) {
            reqBuilder.header("Authorization", "Bearer $anonKey")
        }
        val call = okHttpClient.newCall(reqBuilder.build())
        return executeCallCancellable(call).use { resp ->
            resp.code to resp.body?.string().orEmpty()
        }
    }

    private suspend fun executeCallCancellable(call: Call): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isCancelled || call.isCanceled()) {
                        if (cont.isActive) {
                            cont.resumeWithException(CancellationException("Cancelled", e))
                        }
                    } else if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }

    companion object {
        private const val TAG = "IceServerRepository"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val ALLOWED_SCHEMES = listOf("stun:", "stuns:", "turn:", "turns:")

        @Volatile
        private var sharedInstance: IceServerRepository? = null

        fun getInstance(): IceServerRepository {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: IceServerRepository().also { sharedInstance = it }
            }
        }

        fun parseEdgeIceServersJson(
            rawJson: String,
            fromServer: Boolean = true,
        ): IceFetchResult {
            val defaults = IceServerConfigBuilder.defaultStunSpecs()
            val root = runCatching { JSONObject(rawJson) }.getOrNull()
            val array = root?.optJSONArray("iceServers")
                ?: return IceFetchResult(specs = defaults, hasTurnRelay = false, fromServer = false)

            val merged = mutableListOf<IceServerSpec>()
            val seenStun = mutableSetOf<String>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val urls = extractUrls(obj)
                    .filter { url -> ALLOWED_SCHEMES.any { scheme -> url.startsWith(scheme, ignoreCase = true) } }
                if (urls.isEmpty()) continue

                val isTurnEntry = urls.any {
                    it.startsWith("turn:", ignoreCase = true) || it.startsWith("turns:", ignoreCase = true)
                }
                val username = obj.optString("username").trim().takeIf { it.isNotEmpty() && it != "null" }
                val credential = obj.optString("credential").trim().takeIf { it.isNotEmpty() && it != "null" }

                if (isTurnEntry) {
                    if (!username.isNullOrBlank() && !credential.isNullOrBlank()) {
                        merged.add(
                            IceServerSpec(
                                urls = urls,
                                username = username,
                                credential = credential,
                            )
                        )
                    }
                } else {
                    val freshStun = urls.filter { seenStun.add(it.lowercase()) }
                    if (freshStun.isNotEmpty()) {
                        merged.add(IceServerSpec(urls = freshStun))
                    }
                }
            }

            // Ensure baseline STUN servers are always present as well
            defaults.forEach { defaultSpec ->
                val fresh = defaultSpec.urls.filter { seenStun.add(it.lowercase()) }
                if (fresh.isNotEmpty()) {
                    merged.add(0, IceServerSpec(urls = fresh))
                }
            }

            val finalSpecs = if (merged.isEmpty()) defaults else merged
            val hasTurn = finalSpecs.any { spec ->
                spec.urls.any {
                    it.startsWith("turn:", ignoreCase = true) || it.startsWith("turns:", ignoreCase = true)
                } && !spec.username.isNullOrBlank() && !spec.credential.isNullOrBlank()
            }
            return IceFetchResult(
                specs = finalSpecs,
                hasTurnRelay = hasTurn,
                fromServer = fromServer && root.optBoolean("configured", hasTurn),
            )
        }

        private fun extractUrls(obj: JSONObject): List<String> {
            val raw = obj.opt("urls") ?: return emptyList()
            return when (raw) {
                is JSONArray -> buildList {
                    for (j in 0 until raw.length()) {
                        val value = raw.optString(j).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
                is String -> raw.trim().takeIf { it.isNotEmpty() }?.let(::listOf) ?: emptyList()
                else -> emptyList()
            }
        }

        private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()

        private fun defaultFirebaseTokenProvider(
            auth: FirebaseAuth = Firebase.auth,
        ): suspend (Boolean) -> String = { forceRefresh ->
            auth.currentUser?.getIdToken(forceRefresh)?.await()?.token.orEmpty()
        }
    }
}
