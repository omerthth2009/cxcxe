package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaCompressor
import com.example.data.media.SupabaseAccessDeniedException
import com.example.data.media.SupabaseBadRequestException
import com.example.data.media.SupabaseConfigurationException
import com.example.data.media.SupabaseStorageConfig
import com.example.data.media.SupabaseStorageRepository
import com.example.data.media.VoiceNoteManager
import com.example.data.work.OutboxRetryClassifier
import com.example.ui.components.buildOsmStaticTileUrl
import com.example.ui.components.buildOsmWebMapUrl
import com.example.ui.components.computeOsmTileInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupabaseStorageAndMediaTest {

    /**
     * In-memory OkHttp transport simulating Supabase Edge Function `media-gate` + Supabase Storage signed URLs.
     * Supports:
     * - Two-user conversation participant ACL (`chatParticipants`)
     * - Expired signed URL rejection (403) + fresh signed URL refresh
     * - Account switching via dynamic Firebase token & UID check
     * - Progress streaming and mid-upload cancellation hooks
     */
    private class FakeSupabaseBackend(
        private val chatParticipants: Map<String, Set<String>> = mapOf(
            "chat_alice_bob" to setOf("uid_alice", "uid_bob"),
        ),
        private val forwardedMessageRefs: Map<Pair<String, String>, String> = emptyMap(),
    ) : Interceptor {

        val objects = ConcurrentHashMap<String, ByteArray>()
        val gateCalls = mutableListOf<Pair<String, String>>() // uid to action
        var expiredDownloadTokens = mutableSetOf("expired_sig_token")
        var slowUploadLatch: CountDownLatch? = null
        private val tokenCounter = AtomicInteger(1)

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            val url = req.url.toString()

            return when {
                url.endsWith("/functions/v1/media-gate") -> handleMediaGate(req)
                url.contains("/storage/v1/object/upload/sign/") -> handleSignedUpload(req)
                url.contains("/storage/v1/object/sign/") || url.contains("/storage/v1/object/public/") -> handleSignedDownload(req)
                else -> jsonResponse(req, 404, JSONObject().put("error", "Unknown endpoint: $url"))
            }
        }

        private fun parseFirebaseUid(req: Request): String? {
            val authHeader = req.header("X-Firebase-Auth").orEmpty().removePrefix("Bearer ").trim()
            return if (authHeader.startsWith("firebase-jwt-")) {
                authHeader.removePrefix("firebase-jwt-")
            } else {
                null
            }
        }

        private fun handleMediaGate(req: Request): Response {
            val apiKey = req.header("apikey")
            val auth = req.header("Authorization")
            if (apiKey != "sb_publishable_test_anon" || auth != null) {
                return jsonResponse(req, 401, JSONObject().put("error", "Invalid Supabase apikey/Authorization headers"))
            }
            val callerUid = parseFirebaseUid(req)
                ?: return jsonResponse(req, 401, JSONObject().put("error", "Invalid or missing Firebase token"))

            val buf = Buffer()
            req.body?.writeTo(buf)
            val bodyJson = JSONObject(buf.readUtf8())
            val action = bodyJson.optString("action")
            val storagePath = bodyJson.optString("storagePath")
            synchronized(gateCalls) {
                gateCalls.add(callerUid to action)
            }

            if (storagePath.contains("..") || storagePath.isBlank()) {
                return jsonResponse(req, 400, JSONObject().put("error", "Invalid storagePath"))
            }

            val bucket = SupabaseStorageRepository.resolveBucketForPath(storagePath)
            // Enforce participant membership for chat/voice objects
            val segments = storagePath.split("/")
            if (bucket == SupabaseStorageRepository.BUCKET_VOICE || bucket == SupabaseStorageRepository.BUCKET_CHAT_MEDIA) {
                val chatId = segments.getOrNull(1).orEmpty()
                val allowedUids = chatParticipants[chatId] ?: emptySet()
                val hasOriginAccess = callerUid in allowedUids
                val fwdChatId = bodyJson.optString("chatId")
                val fwdMsgId = bodyJson.optString("messageId")
                val hasForwardedAccess = action == "sign-download" &&
                    fwdChatId.isNotBlank() &&
                    fwdMsgId.isNotBlank() &&
                    callerUid in (chatParticipants[fwdChatId] ?: emptySet()) &&
                    forwardedMessageRefs[fwdChatId to fwdMsgId] == storagePath
                if (!hasOriginAccess && !hasForwardedAccess) {
                    return jsonResponse(
                        req,
                        403,
                        JSONObject().put("error", "ليست لديك صلاحية الوصول إلى وسائط هذه المحادثة"),
                    )
                }
            }

            // Enforce voice max duration <= 2 minutes (120,000 ms)
            if (action == "sign-upload" && bucket == SupabaseStorageRepository.BUCKET_VOICE) {
                val dur = bodyJson.optLong("durationMs", 0L)
                if (dur > VoiceNoteManager.MAX_RECORDING_DURATION_MS) {
                    return jsonResponse(
                        req,
                        400,
                        JSONObject().put("error", "تجاوزت الرسالة الصوتية الحد الأقصى (دقيقتان)"),
                    )
                }
            }

            return when (action) {
                "sign-upload" -> {
                    val pathOwner = segments.getOrNull(2).orEmpty()
                    if (bucket != SupabaseStorageRepository.BUCKET_AVATARS &&
                        bucket != SupabaseStorageRepository.BUCKET_STATUSES &&
                        pathOwner != callerUid
                    ) {
                        return jsonResponse(req, 403, JSONObject().put("error", "لا يمكنك الرفع نيابة عن مستخدم آخر"))
                    }
                    val tok = "upload_tok_${tokenCounter.getAndIncrement()}"
                    val signedUpload = "/object/upload/sign/$bucket/$storagePath?token=$tok"
                    val publicUrl = if (bucket == SupabaseStorageRepository.BUCKET_AVATARS) {
                        "/object/public/$bucket/$storagePath"
                    } else {
                        JSONObject.NULL
                    }
                    jsonResponse(
                        req,
                        200,
                        JSONObject()
                            .put("signedUrl", signedUpload)
                            .put("bucket", bucket)
                            .put("path", storagePath)
                            .put("publicUrl", publicUrl),
                    )
                }
                "sign-download" -> {
                    if (!objects.containsKey(storagePath)) {
                        return jsonResponse(req, 404, JSONObject().put("error", "Object not found"))
                    }
                    val tok = "fresh_sig_${tokenCounter.getAndIncrement()}"
                    val signedDownload = "/object/sign/$bucket/$storagePath?token=$tok"
                    jsonResponse(
                        req,
                        200,
                        JSONObject()
                            .put("signedUrl", signedDownload)
                            .put("expiresInSeconds", 3600),
                    )
                }
                "delete" -> {
                    objects.remove(storagePath)
                    jsonResponse(req, 200, JSONObject().put("deleted", true))
                }
                else -> jsonResponse(req, 400, JSONObject().put("error", "Unsupported action"))
            }
        }

        private fun handleSignedUpload(req: Request): Response {
            slowUploadLatch?.await(2, TimeUnit.SECONDS)
            val fullPath = req.url.encodedPath
            val marker = "/storage/v1/object/upload/sign/"
            val after = fullPath.substringAfter(marker)
            val objectPath = after.substringAfter("/") // strip bucket
            val buf = Buffer()
            req.body?.writeTo(buf)
            objects[objectPath] = buf.readByteArray()
            return jsonResponse(req, 200, JSONObject().put("Key", objectPath))
        }

        private fun handleSignedDownload(req: Request): Response {
            val token = req.url.queryParameter("token").orEmpty()
            if (token in expiredDownloadTokens) {
                return jsonResponse(req, 403, JSONObject().put("error", "Signed URL expired"))
            }
            val fullPath = req.url.encodedPath
            val after = when {
                fullPath.contains("/object/sign/") -> fullPath.substringAfter("/object/sign/")
                else -> fullPath.substringAfter("/object/public/")
            }
            val objectPath = after.substringAfter("/")
            val data = objects[objectPath]
                ?: return jsonResponse(req, 404, JSONObject().put("error", "Not found"))
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(data.toResponseBody("application/octet-stream".toMediaType()))
                .build()
        }

        private fun jsonResponse(req: Request, code: Int, json: JSONObject): Response {
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(json.toString().toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
    }

    private fun createRepo(
        backend: FakeSupabaseBackend,
        uidRef: AtomicReference<String?>,
        configured: Boolean = true,
    ): SupabaseStorageRepository {
        val client = OkHttpClient.Builder()
            .addInterceptor(backend)
            .build()
        return SupabaseStorageRepository(
            configProvider = {
                if (configured) {
                    SupabaseStorageConfig(
                        baseUrl = "https://demo-project.supabase.co",
                        anonKey = "sb_publishable_test_anon",
                    )
                } else {
                    SupabaseStorageConfig(baseUrl = "", anonKey = "")
                }
            },
            okHttpClient = client,
            firebaseTokenProvider = {
                val u = uidRef.get()
                if (u.isNullOrBlank()) "" else "firebase-jwt-$u"
            },
            currentUidProvider = { uidRef.get() },
        )
    }

    @Test
    fun `missing Supabase configuration throws SupabaseConfigurationException and marks outbox non-retryable`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backend = FakeSupabaseBackend()
        val uidRef = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, uidRef, configured = false)
        assertFalse(repo.isConfigured())

        val tmp = File(context.cacheDir, "unconfigured_sample.m4a").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val res = repo.uploadFile(
            storagePath = "voice_messages/chat_alice_bob/uid_alice/msg1.m4a",
            file = tmp,
            contentType = "audio/mp4",
            durationMs = 5_000L,
        )
        assertTrue(res.isFailure)
        val err = res.exceptionOrNull()
        assertTrue(err is SupabaseConfigurationException)
        assertFalse(OutboxRetryClassifier.isRetryableFailure(err!!))
        tmp.delete()
    }

    @Test
    fun `two-user voice and chat media upload, progress callback, signed download, expired URL recovery, and access restriction`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backend = FakeSupabaseBackend(
            chatParticipants = mapOf("chat_alice_bob" to setOf("uid_alice", "uid_bob")),
        )
        val activeUid = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, activeUid)

        // 1. Alice uploads a 128 KB image into chat_alice_bob
        val payload = ByteArray(128 * 1024) { idx -> (idx % 251).toByte() }
        val srcFile = File(context.cacheDir, "alice_photo.jpg").apply { writeBytes(payload) }
        val storagePath = "chat_media/chat_alice_bob/uid_alice/img_01.jpg"
        val progressUpdates = mutableListOf<Long>()

        val uploadRes = repo.uploadFile(
            storagePath = storagePath,
            file = srcFile,
            contentType = "image/jpeg",
            operationId = "op_img_01",
            onProgress = { uploaded, _ -> progressUpdates.add(uploaded) },
        )
        assertTrue("Expected upload success: ${uploadRes.exceptionOrNull()}", uploadRes.isSuccess)
        val uploaded = uploadRes.getOrThrow()
        assertEquals(SupabaseStorageRepository.BUCKET_CHAT_MEDIA, uploaded.bucket)
        assertEquals(storagePath, uploaded.storagePath)
        assertTrue(uploaded.mediaUrl.contains("/object/sign/${SupabaseStorageRepository.BUCKET_CHAT_MEDIA}/"))
        assertTrue(progressUpdates.isNotEmpty())
        assertEquals(payload.size.toLong(), progressUpdates.last())

        // 2. Bob downloads via expired signed URL -> automatically refreshes signed URL via media-gate and succeeds
        activeUid.set("uid_bob")
        val bobDest = File(context.cacheDir, "bob_downloaded_img.jpg").apply { delete() }
        val expiredUrl = "https://demo-project.supabase.co/storage/v1/object/sign/wesal-chat-media/$storagePath?token=expired_sig_token"
        val bobDownloadRes = repo.downloadToFile(
            storagePath = storagePath,
            mediaUrl = expiredUrl,
            destFile = bobDest,
        )
        assertTrue("Expected Bob download success: ${bobDownloadRes.exceptionOrNull()}", bobDownloadRes.isSuccess)
        assertArrayEquals(payload, bobDest.readBytes())

        // 3. Unauthorized user Eve attempts to sign download -> HTTP 403 SupabaseAccessDeniedException
        activeUid.set("uid_eve")
        val eveUrlRes = repo.createSignedDownloadUrl(storagePath, forceRefresh = true)
        assertTrue(eveUrlRes.isFailure)
        val deniedErr = eveUrlRes.exceptionOrNull()
        assertTrue(deniedErr is SupabaseAccessDeniedException)
        assertEquals(403, (deniedErr as SupabaseAccessDeniedException).httpCode)
        assertFalse(OutboxRetryClassifier.isRetryableFailure(deniedErr))

        // 4. Voice note duration > 2 minutes rejected by media-gate (400 Bad Request)
        activeUid.set("uid_alice")
        val voiceFile = File(context.cacheDir, "long_voice.m4a").apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val overLimitRes = repo.uploadFile(
            storagePath = "voice_messages/chat_alice_bob/uid_alice/v_too_long.m4a",
            file = voiceFile,
            contentType = "audio/mp4",
            durationMs = VoiceNoteManager.MAX_RECORDING_DURATION_MS + 1_000L,
        )
        assertTrue(overLimitRes.isFailure)
        assertTrue(overLimitRes.exceptionOrNull() is SupabaseBadRequestException)

        srcFile.delete()
        bobDest.delete()
        voiceFile.delete()
    }

    @Test
    fun `account switching clears signed URL cache so new user must re-authorize`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backend = FakeSupabaseBackend(
            chatParticipants = mapOf("chat_alice_bob" to setOf("uid_alice")),
        )
        val activeUid = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, activeUid)

        val storagePath = "chat_media/chat_alice_bob/uid_alice/secret_doc.pdf"
        val srcFile = File(context.cacheDir, "secret.pdf").apply { writeBytes("confidential".toByteArray()) }
        assertTrue(repo.uploadFile(storagePath, srcFile, "application/pdf").isSuccess)

        // Alice caches signed URL
        val aliceUrl1 = repo.createSignedDownloadUrl(storagePath).getOrThrow()
        assertNotNull(aliceUrl1)

        // Switch account -> clearSessionCaches() + switch UID to unauthorized Bob
        repo.clearSessionCaches()
        activeUid.set("uid_bob")

        val bobRes = repo.createSignedDownloadUrl(storagePath)
        assertTrue(bobRes.isFailure)
        assertTrue(bobRes.exceptionOrNull() is SupabaseAccessDeniedException)

        srcFile.delete()
    }

    @Test
    fun `cancelTransfer aborts an in-flight upload cleanly`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backend = FakeSupabaseBackend()
        val latch = CountDownLatch(1)
        backend.slowUploadLatch = latch
        val activeUid = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, activeUid)

        val src = File(context.cacheDir, "cancel_test.mp4").apply { writeBytes(ByteArray(32 * 1024)) }
        val opId = "upload_cancel_op"
        val deferred = async {
            repo.uploadFile(
                storagePath = "chat_media/chat_alice_bob/uid_alice/vid_cancel.mp4",
                file = src,
                contentType = "video/mp4",
                operationId = opId,
            )
        }
        delay(80)
        repo.cancelTransfer(opId)
        latch.countDown()

        val outcome = runCatching { deferred.await() }
        val wasCancelled = outcome.exceptionOrNull() is CancellationException ||
            outcome.getOrNull()?.isFailure == true
        assertTrue("Expected in-flight upload to cancel", wasCancelled)
        src.delete()
    }

    @Test
    fun `MediaCompressor and ChatMediaManager resolve remote media through SupabaseStorageRepository with expired URL refresh`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backend = FakeSupabaseBackend()
        val activeUid = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, activeUid)

        val videoBytes = "FAKE_MP4_STREAM_DATA".toByteArray()
        val videoSrc = File(context.cacheDir, "story_src.mp4").apply { writeBytes(videoBytes) }
        val storyPath = "statuses/uid_alice/story_123.mp4"
        assertTrue(repo.uploadFile(storyPath, videoSrc, "video/mp4").isSuccess)

        val expiredStoryUrl = "https://demo-project.supabase.co/storage/v1/object/sign/wesal-statuses/$storyPath?token=expired_sig_token"
        val cachedVideo = MediaCompressor.downloadRemoteMediaToCacheFile(
            context = context,
            mediaUrl = expiredStoryUrl,
            storagePath = storyPath,
            cacheKey = "test_story_123",
            extension = "mp4",
            storageRepository = repo,
        )
        assertNotNull(cachedVideo)
        assertArrayEquals(videoBytes, cachedVideo!!.readBytes())

        val refreshedUrl = ChatMediaManager.resolveFreshDownloadUrl(
            mediaUrl = null,
            storagePath = storyPath,
            forceRefresh = true,
            storageRepository = repo,
        )
        assertNotNull(refreshedUrl)
        assertTrue(refreshedUrl!!.contains("fresh_sig_"))

        videoSrc.delete()
        cachedVideo.delete()
    }

    @Test
    fun `bucket routing, limits, and OSM location map preview helpers stay valid and accurate`() {
        assertEquals(120_000L, VoiceNoteManager.MAX_RECORDING_DURATION_MS)
        assertEquals(30L * 1024L * 1024L, ChatMediaManager.MAX_CHAT_MEDIA_BYTES)

        assertEquals(
            SupabaseStorageRepository.BUCKET_VOICE,
            SupabaseStorageRepository.resolveBucketForPath("voice_messages/c1/u1/v1.m4a"),
        )
        assertEquals(
            SupabaseStorageRepository.BUCKET_CHAT_MEDIA,
            SupabaseStorageRepository.resolveBucketForPath("chat_media/c1/u1/pic.jpg"),
        )
        assertEquals(
            SupabaseStorageRepository.BUCKET_STATUSES,
            SupabaseStorageRepository.resolveBucketForPath("statuses/u1/st1.mp4"),
        )
        assertEquals(
            SupabaseStorageRepository.BUCKET_AVATARS,
            SupabaseStorageRepository.resolveBucketForPath("avatars/u1/avatar.jpg"),
        )

        val tile = computeOsmTileInfo(lat = 33.3152, lng = 44.3661, zoom = 15)
        assertTrue(tile.tileUrl.startsWith("https://tile.openstreetmap.org/15/"))
        assertTrue(tile.pinXFraction in 0.16f..0.84f)
        assertTrue(tile.pinYFraction in 0.16f..0.84f)
        assertEquals(tile.tileUrl, buildOsmStaticTileUrl(33.3152, 44.3661, 15))
        assertEquals(
            "https://www.openstreetmap.org/?mlat=33.315200&mlon=44.366100#map=16/33.315200/44.366100",
            buildOsmWebMapUrl(33.3152, 44.3661, 16),
        )
    }

    @Test
    fun `cross-chat forwarded media sends destination chatId and messageId for recipient authorization while blocking unauthorized callers`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val origPath = "chat_media/chat_alice_bob/uid_alice/forwarded_pic.jpg"
        val backend = FakeSupabaseBackend(
            chatParticipants = mapOf(
                "chat_alice_bob" to setOf("uid_alice", "uid_bob"),
                "chat_bob_charlie" to setOf("uid_bob", "uid_charlie"),
            ),
            forwardedMessageRefs = mapOf(("chat_bob_charlie" to "msg_fwd_1") to origPath),
        )
        val activeUid = AtomicReference<String?>("uid_alice")
        val repo = createRepo(backend, activeUid)

        val payload = "forwarded_photo_bytes".toByteArray()
        val srcFile = File(context.cacheDir, "fwd_src.jpg").apply { writeBytes(payload) }
        assertTrue(repo.uploadFile(origPath, srcFile, "image/jpeg").isSuccess)

        // Charlie is only in chat_bob_charlie (not chat_alice_bob): direct download without forwarded ref fails (403)
        activeUid.set("uid_charlie")
        val noContextRes = repo.createSignedDownloadUrl(origPath, forceRefresh = true)
        assertTrue(noContextRes.isFailure)
        assertTrue(noContextRes.exceptionOrNull() is SupabaseAccessDeniedException)

        // With forwarded destination chatId + messageId, Charlie can download via ChatMediaManager
        val charlieFileRes = ChatMediaManager.resolvePlayableOrViewableFile(
            context = context,
            cacheKey = "fwd_charlie_test",
            mediaUrl = null,
            storagePath = origPath,
            mimeType = "image/jpeg",
            storageRepository = repo,
            chatId = "chat_bob_charlie",
            messageId = "msg_fwd_1",
        )
        assertTrue("Expected Charlie forwarded media download success: ${charlieFileRes.exceptionOrNull()}", charlieFileRes.isSuccess)
        assertArrayEquals(payload, charlieFileRes.getOrThrow().readBytes())

        // Unauthorized Eve spoofing destination chatId/messageId still fails (403)
        activeUid.set("uid_eve")
        val eveRes = repo.createSignedDownloadUrl(
            storagePath = origPath,
            forceRefresh = true,
            chatId = "chat_bob_charlie",
            messageId = "msg_fwd_1",
        )
        assertTrue(eveRes.isFailure)
        assertTrue(eveRes.exceptionOrNull() is SupabaseAccessDeniedException)

        srcFile.delete()
        charlieFileRes.getOrNull()?.delete()
    }
}
