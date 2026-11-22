package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class EncodedDocument(
    val base64: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
)

data class EncodedVideo(
    val videoBase64: String,
    val thumbnailBase64: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

enum class StoryCropAspect(val labelAr: String, val ratio: Float?) {
    ORIGINAL("الأصلي", null),
    STORY_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    STANDARD_4_3("4:3", 4f / 3f),
}

object MediaCompressor {
    // Keep base64 strings comfortably below the 600,000-char Firestore rule cap (~420KB raw)
    private const val MAX_IMAGE_BYTES = 320 * 1024
    private const val MAX_FILE_BYTES = 400 * 1024
    private const val MAX_THUMB_BYTES = 80 * 1024
    private const val MAX_IMAGE_DIMENSION = 960

    suspend fun compressImageToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeScaledBitmap(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة الصورة المختارة"))
            val result = compressBitmapToBase64(bitmap)
            bitmap.recycle()
            result
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun compressAvatarToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val source = decodeScaledBitmap(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة الصورة المختارة"))
            val maxDim = 360
            val scale = min(1f, maxDim.toFloat() / max(source.width, source.height).coerceAtLeast(1))
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    source,
                    max(1, (source.width * scale).roundToInt()),
                    max(1, (source.height * scale).roundToInt()),
                    true
                )
            } else source
            val stream = ByteArrayOutputStream()
            var quality = 85
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            while (stream.size() > 110 * 1024 && quality > 35) {
                stream.reset()
                quality -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            }
            if (scaled != source) scaled.recycle()
            source.recycle()
            val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length > 175_000) {
                return@withContext Result.failure(IllegalArgumentException("حجم الصورة الشخصية كبير جداً"))
            }
            Result.success(encoded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun compressCoverToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val source = decodeScaledBitmap(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة صورة الغلاف المختارة"))
            val maxDim = 800
            val scale = min(1f, maxDim.toFloat() / max(source.width, source.height).coerceAtLeast(1))
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    source,
                    max(1, (source.width * scale).roundToInt()),
                    max(1, (source.height * scale).roundToInt()),
                    true
                )
            } else source
            val stream = ByteArrayOutputStream()
            var quality = 82
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            while (stream.size() > 145 * 1024 && quality > 35) {
                stream.reset()
                quality -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            }
            if (scaled != source) scaled.recycle()
            source.recycle()
            val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length > 220_000) {
                return@withContext Result.failure(IllegalArgumentException("حجم صورة الغلاف كبير جداً"))
            }
            Result.success(encoded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decodeUriToBitmap(context: Context, uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val bmp = decodeScaledBitmap(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر فتح الصورة"))
            Result.success(bmp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun compressBitmapToBase64(bitmap: Bitmap): Result<String> {
        return try {
            val stream = ByteArrayOutputStream()
            var quality = 86
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            while (stream.size() > MAX_IMAGE_BYTES && quality > 30) {
                stream.reset()
                quality -= 10
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            }
            var working = bitmap
            if (stream.size() > MAX_IMAGE_BYTES) {
                working = Bitmap.createScaledBitmap(
                    bitmap,
                    max(1, (bitmap.width * 0.65f).toInt()),
                    max(1, (bitmap.height * 0.65f).toInt()),
                    true
                )
                stream.reset()
                working.compress(Bitmap.CompressFormat.JPEG, 72, stream)
                if (working != bitmap) working.recycle()
            }
            val bytes = stream.toByteArray()
            if (bytes.size > MAX_FILE_BYTES) {
                return Result.failure(IllegalArgumentException("حجم الصورة كبير جداً حتى بعد الضغط"))
            }
            Result.success(Base64.encodeToString(bytes, Base64.NO_WRAP))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun cropBitmapForPreview(
        sourceBitmap: Bitmap,
        aspect: StoryCropAspect,
        panXFraction: Float = 0.5f,
        panYFraction: Float = 0.5f,
    ): Bitmap {
        val targetRatio = aspect.ratio ?: return sourceBitmap
        val srcW = sourceBitmap.width
        val srcH = sourceBitmap.height
        val srcRatio = srcW.toFloat() / max(1, srcH).toFloat()
        val cropW: Int
        val cropH: Int
        if (srcRatio > targetRatio) {
            cropH = srcH
            cropW = (srcH * targetRatio).roundToInt().coerceIn(1, srcW)
        } else {
            cropW = srcW
            cropH = (srcW / targetRatio).roundToInt().coerceIn(1, srcH)
        }
        val maxOffsetX = (srcW - cropW).coerceAtLeast(0)
        val maxOffsetY = (srcH - cropH).coerceAtLeast(0)
        val x = (maxOffsetX * panXFraction.coerceIn(0f, 1f)).roundToInt()
        val y = (maxOffsetY * panYFraction.coerceIn(0f, 1f)).roundToInt()
        return Bitmap.createBitmap(sourceBitmap, x, y, cropW, cropH)
    }

    suspend fun cropBitmapAndEncode(
        sourceBitmap: Bitmap,
        aspect: StoryCropAspect,
        panXFraction: Float = 0.5f,
        panYFraction: Float = 0.5f,
    ): Result<String> = withContext(Dispatchers.Default) {
        try {
            val cropped = cropBitmapForPreview(sourceBitmap, aspect, panXFraction, panYFraction)
            val encoded = compressBitmapToBase64(cropped)
            if (cropped != sourceBitmap) cropped.recycle()
            encoded
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readVideoDurationMs(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun trimVideoToClipAndEncode(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
    ): Result<EncodedVideo> = withContext(Dispatchers.IO) {
        val totalDuration = readVideoDurationMs(context, uri)
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = if (endMs > safeStart + 400L) endMs else totalDuration
        val needTrim = totalDuration > 0L && (safeStart > 250L || (safeEnd in 1 until (totalDuration - 250L)))

        if (!needTrim) {
            return@withContext encodeVideoToBase64WithThumb(context, uri)
        }

        val trimmedFile = File(context.cacheDir, "trim_${System.currentTimeMillis()}.mp4")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, uri, null)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) {
                return@withContext encodeVideoToBase64WithThumb(context, uri)
            }

            muxer = MediaMuxer(trimmedFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndexMap = HashMap<Int, Int>()
            var maxBufferSize = 256 * 1024
            var rotationDegrees = 0

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    trackIndexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = max(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_ROTATION)) {
                        rotationDegrees = format.getInteger(MediaFormat.KEY_ROTATION)
                    }
                }
            }

            if (trackIndexMap.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("لا توجد مسارات فيديو صالحة في الملف"))
            }

            if (rotationDegrees != 0) {
                runCatching { muxer.setOrientationHint(rotationDegrees) }
            }

            muxer.start()
            val startUs = safeStart * 1000L
            val endUs = safeEnd * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTime = extractor.sampleTime
                if (endUs > 0L && sampleTime > endUs) break

                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[srcTrack]
                if (dstTrack != null) {
                    bufferInfo.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null

            val result = encodeVideoToBase64WithThumb(context, Uri.fromFile(trimmedFile))
            trimmedFile.delete()
            result
        } catch (_: Exception) {
            runCatching { muxer?.release() }
            trimmedFile.delete()
            encodeVideoToBase64WithThumb(context, uri)
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun encodeVideoToBase64WithThumb(context: Context, uri: Uri): Result<EncodedVideo> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة ملف الفيديو"))
            if (bytes.size > MAX_FILE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("الحد الأقصى لحجم الفيديو للمزامنة السحابية 400 كيلوبايت — قصّ المقطع لمدة أقصر")
                )
            }

            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var thumbB64 = ""
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val thumbStream = ByteArrayOutputStream()
                    val scaled = Bitmap.createScaledBitmap(frame, 360, max(200, (360f * frame.height / max(1, frame.width)).toInt()), true)
                    scaled.compress(Bitmap.CompressFormat.JPEG, 72, thumbStream)
                    val tb = thumbStream.toByteArray()
                    if (tb.size <= MAX_THUMB_BYTES) {
                        thumbB64 = Base64.encodeToString(tb, Base64.NO_WRAP)
                    }
                    if (scaled != frame) scaled.recycle()
                    frame.recycle()
                }
            } finally {
                runCatching { retriever.release() }
            }

            Result.success(
                EncodedVideo(
                    videoBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    thumbnailBase64 = thumbB64,
                    durationMs = durationMs.coerceIn(0L, 300_000L),
                    sizeBytes = bytes.size.toLong(),
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeBase64VideoToTempFile(context: Context, base64: String, cacheKey: String): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "video_cache").apply { mkdirs() }
            val safeKey = cacheKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val file = File(dir, "$safeKey.mp4")
            if (!file.exists() || file.length() == 0L) {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                file.writeBytes(bytes)
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveStatusMediaToDevice(context: Context, status: StatusItem): Result<String> = withContext(Dispatchers.IO) {
        val rawBase64 = status.mediaBase64 ?: return@withContext Result.failure(IllegalArgumentException("لا توجد وسائط للحفظ"))
        val isVideo = status.resolvedType() == StatusType.VIDEO
        val ext = if (isVideo) "mp4" else "jpg"
        val mime = if (isVideo) "video/mp4" else "image/jpeg"
        val fileName = "Wesal_${System.currentTimeMillis()}.$ext"
        return@withContext try {
            val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        if (isVideo) Environment.DIRECTORY_MOVIES + "/Wesal" else Environment.DIRECTORY_PICTURES + "/Wesal"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(collection, values)
                    ?: return@withContext Result.failure(IllegalStateException("تعذر إنشاء ملف الحفظ"))
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Result.success("تم حفظ القصة في المعرض")
            } else {
                // Zero-permission export via Android Share / Save Sheet on older Android versions
                val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
                val file = File(dir, fileName)
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(share, "حفظ أو مشاركة القصة").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success("اختر مكان حفظ أو مشاركة القصة")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareStatusMedia(context: Context, status: StatusItem): Result<Unit> {
        val rawBase64 = status.mediaBase64 ?: return Result.failure(IllegalArgumentException("لا توجد وسائط للمشاركة"))
        val isVideo = status.resolvedType() == StatusType.VIDEO
        val ext = if (isVideo) "mp4" else "jpg"
        val mime = if (isVideo) "video/mp4" else "image/jpeg"
        return try {
            val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
            val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
            val file = File(dir, "wesal_story_${status.id.ifBlank { "media" }}.$ext")
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!status.caption.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, status.caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة القصة"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readFileToBase64(context: Context, uri: Uri): Result<EncodedDocument> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var fileName = "document"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            fileName = cursor.getString(nameIdx) ?: "document"
                        }
                    }
                }

            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة الملف المختار"))

            if (bytes.size > MAX_FILE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("الحد الأقصى لحجم الملف للمزامنة السحابية هو 400 كيلوبايت")
                )
            }

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(
                EncodedDocument(
                    base64 = base64,
                    fileName = fileName.take(150),
                    mimeType = mimeType.take(90),
                    sizeBytes = bytes.size.toLong(),
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private fun cacheKeyFor(base64: String): String =
        "${base64.length}:${base64.hashCode()}"

    fun getCachedBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return bitmapCache.get(cacheKeyFor(base64))
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val key = cacheKeyFor(base64)
        bitmapCache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                bitmapCache.put(key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeBase64ToBitmapAsync(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        getCachedBitmap(base64)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeBase64ToBitmap(base64)
        }
    }

    fun openBase64File(context: Context, base64: String, fileName: String, mimeType: String): Result<Unit> {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF]"), "_")
            val file = File(dir, safeName.ifBlank { "file.bin" })
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, fileName))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun calculateCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        fun folderSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        folderSize(context.cacheDir)
    }

    suspend fun clearAppCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = calculateCacheSizeBytes(context)
        context.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        before
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val maxSide = max(width, height)
                if (maxSide > MAX_IMAGE_DIMENSION) {
                    val ratio = MAX_IMAGE_DIMENSION.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        max(1, (width * ratio).toInt()),
                        max(1, (height * ratio).toInt())
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return null

        val maxSide = max(rawBitmap.width, rawBitmap.height)
        if (maxSide <= MAX_IMAGE_DIMENSION) return rawBitmap
        val scale = MAX_IMAGE_DIMENSION.toFloat() / maxSide.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            rawBitmap,
            max(1, (rawBitmap.width * scale).toInt()),
            max(1, (rawBitmap.height * scale).toInt()),
            true
        )
        if (scaled != rawBitmap) rawBitmap.recycle()
        return scaled
    }
}
