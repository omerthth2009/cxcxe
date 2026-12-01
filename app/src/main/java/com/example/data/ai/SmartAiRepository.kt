package com.example.data.ai

import android.util.Base64
import android.util.Log
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SmartAiRepository"

data class SmartThreadToolsResult(
    val summary: String,
    val keyPoints: List<String> = emptyList(),
    val topics: List<String> = emptyList(),
    val smartReplies: List<String> = emptyList(),
    val isPlaceholder: Boolean = false,
)

interface AiRepository {
    suspend fun translateMessage(text: String, targetLanguageAr: String): String
    suspend fun summarizeSingleMessage(text: String): SmartThreadToolsResult
    suspend fun transcribeAudioNote(base64Audio: String): String
    suspend fun transcribeAudioBytes(bytes: ByteArray, mimeType: String = "audio/mp4"): String
    suspend fun analyzeThread(messages: List<Message>, currentUserId: String): SmartThreadToolsResult
}

class FirebaseAiRepository : AiRepository {
    private val textModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val smartRepliesModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "ملخص واضح ومختصر باللغة العربية"),
                "keyPoints" to Schema.array(
                    items = Schema.string(description = "معلومة مهمة أو موعد أو قرار أو مهمة مستخلصة"),
                    description = "أهم المعلومات والتفاصيل المستخرجة من النص أو المحادثة (حتى 5 نقاط)",
                ),
                "topics" to Schema.array(
                    items = Schema.string(description = "محور رئيسي أو تصنيف لتنظيم المحادثة الطويلة"),
                    description = "تنظيم المحادثة في محاور أو أقسام واضحة (حتى 4 محاور)",
                ),
                "replies" to Schema.array(
                    items = Schema.string(description = "رد مقترح قصير وطبيعي باللغة العربية"),
                    description = "قائمة من ٣ ردود قصيرة ومفيدة مناسبة",
                ),
            ),
            optionalProperties = listOf("topics"),
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            },
        )
    }

    override suspend fun translateMessage(text: String, targetLanguageAr: String): String {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "النص فارغ ولا يمكن ترجمته." }
        val prompt = """
            ترجم الرسالة التالية بدقة وأسلوب طبيعي إلى اللغة: $targetLanguageAr.
            أعد النص المترجم فقط دون أي مقدمات أو شروحات إضافية.

            النص:
            $clean
        """.trimIndent()
        return try {
            val response = withTimeout(45_000L) {
                textModel.generateContent(prompt)
            }
            val result = response.text?.trim().orEmpty()
            if (result.isBlank()) {
                throw IllegalStateException("لم يُرجِع النموذج نصاً مترجماً.")
            }
            result
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            throw IllegalStateException("انتهت مهلة الترجمة. يرجى المحاولة مرة أخرى.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            throw IllegalStateException(e.localizedMessage ?: "تعذر إتمام الترجمة الذكية.", e)
        }
    }

    override suspend fun summarizeSingleMessage(text: String): SmartThreadToolsResult {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "النص فارغ ولا يمكن تلخيصه." }
        val prompt = """
            لخّص الرسالة الطويلة التالية باللغة العربية مع استخراج أهم المعلومات والمواعيد أو الطلبات، واقتراح ٣ ردود مناسبة:

            الرسالة:
            ${clean.take(4000)}
        """.trimIndent()
        return executeStructuredAnalysis(prompt, "تعذر تلخيص الرسالة.")
    }

    override suspend fun transcribeAudioNote(base64Audio: String): String {
        val clean = base64Audio.trim()
        require(clean.isNotEmpty()) { "الملف الصوتي فارغ." }
        val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrElse {
            throw IllegalArgumentException("تعذر قراءة بيانات الصوت.")
        }
        return transcribeAudioBytes(bytes, "audio/mp4")
    }

    override suspend fun transcribeAudioBytes(bytes: ByteArray, mimeType: String): String {
        if (bytes.isEmpty() || bytes.size > 18 * 1024 * 1024) {
            throw IllegalArgumentException("حجم الصوت غير مدعوم للتفريغ المباشر.")
        }
        return try {
            val response = withTimeout(60_000L) {
                textModel.generateContent(
                    content {
                        inlineData(bytes, mimeType)
                        text("فرّغ الكلام المنطوق في هذا المقطع الصوتي بدقة وبنفس لغته دون إضافات أو مقدمات. إذا لم يوجد كلام واضح اكتب: (لا يوجد كلام واضح في التسجيل).")
                    }
                )
            }
            val transcript = response.text?.trim().orEmpty()
            if (transcript.isBlank()) {
                throw IllegalStateException("لم يُرجِع النموذج نصاً مفرّغاً.")
            }
            transcript
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio transcription timed out", e)
            throw IllegalStateException("انتهت مهلة تفريغ الصوت. حاول مجدداً.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio transcription failed", e)
            throw IllegalStateException(e.localizedMessage ?: "تعذر تفريغ الرسالة الصوتية.", e)
        }
    }

    override suspend fun analyzeThread(messages: List<Message>, currentUserId: String): SmartThreadToolsResult {
        val transcriptLines = messages
            .filter { !it.deleted && it.resolvedType() != MessageType.SYSTEM }
            .takeLast(40)
            .mapNotNull { msg ->
                val body = when {
                    msg.ephemeral -> "[وسائط للعرض لمرة واحدة]"
                    msg.resolvedType() == MessageType.LOCATION -> "[موقع: ${msg.locationLabel ?: "محدد"}]"
                    msg.resolvedType() == MessageType.POLL -> "[استطلاع: ${msg.pollQuestion ?: msg.text}]"
                    msg.text.isNotBlank() -> msg.text.take(400)
                    msg.resolvedType() == MessageType.IMAGE -> "[صورة]"
                    msg.resolvedType() == MessageType.VIDEO -> "[فيديو]"
                    msg.resolvedType() == MessageType.AUDIO -> "[رسالة صوتية]"
                    msg.resolvedType() == MessageType.FILE -> "[ملف: ${msg.fileName ?: "مستند"}]"
                    else -> ""
                }
                if (body.isBlank()) null
                else {
                    val speaker = if (msg.senderId == currentUserId) "أنا" else msg.senderName.ifBlank { "عضو" }
                    "$speaker: $body"
                }
            }

        if (transcriptLines.isEmpty()) {
            throw IllegalStateException("لا توجد رسائل نصية كافية لتحليلها حالياً.")
        }

        val prompt = """
            حلّل مقتطف المحادثة التالي وقدم بصيغة منظمة:
            1) summary: ملخص عربي واضح ومختصر.
            2) keyPoints: أهم المعلومات والتفاصيل والقرارات والمهام والمواعيد المذكورة.
            3) topics: تنظيم المحادثة الطويلة إلى محاور أو موضوعات واضحة.
            4) replies: ثلاثة ردود سريعة قصيرة ومناسبة باللغة العربية يرسلها المستخدم ("أنا") استكمالاً للحوار.

            المحادثة:
            ${transcriptLines.joinToString("\n")}
        """.trimIndent()

        return executeStructuredAnalysis(prompt, "تعذر تشغيل المساعد الذكي.")
    }

    private suspend fun executeStructuredAnalysis(prompt: String, fallbackError: String): SmartThreadToolsResult {
        return try {
            val response = withTimeout(55_000L) {
                smartRepliesModel.generateContent(prompt)
            }
            val rawJson = response.text?.trim().orEmpty()
            if (rawJson.isBlank()) {
                throw IllegalStateException("أعاد المساعد الذكي استجابة فارغة.")
            }
            val parsed = SmartAiRepository.parseThreadToolsJson(rawJson)
            if (parsed.summary.isBlank() && parsed.keyPoints.isEmpty() && parsed.smartReplies.isEmpty()) {
                throw IllegalStateException("تعذر استخلاص الملخص أو الردود المقترحة.")
            }
            parsed
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Thread analysis timed out", e)
            throw IllegalStateException("انتهت مهلة التحليل الذكي. حاول مجدداً.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Thread analysis failed", e)
            throw IllegalStateException(e.localizedMessage ?: fallbackError, e)
        }
    }
}

class PlaceholderAiRepository : AiRepository {
    override suspend fun translateMessage(text: String, targetLanguageAr: String): String {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "النص فارغ ولا يمكن ترجمته." }
        return "[نموذج تجريبي — تتطلب الترجمة الذكية عبر Gemini تفعيل Firebase AI Logic]\n($targetLanguageAr): ${clean.take(120)}"
    }

    override suspend fun summarizeSingleMessage(text: String): SmartThreadToolsResult {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "النص فارغ ولا يمكن تلخيصه." }
        return SmartThreadToolsResult(
            summary = "ملخص تجريبي: ${clean.take(140)}${if (clean.length > 140) "…" else ""}",
            keyPoints = listOf("يتطلب التحليل الذكي الفعلي عبر Gemini تفعيل Firebase."),
            topics = listOf("معاينة محلية"),
            smartReplies = listOf("تم الاستلام، شكراً لك", "سأراجع التفاصيل قريباً", "مفهوم، بالتوفيق!"),
            isPlaceholder = true,
        )
    }

    override suspend fun transcribeAudioNote(base64Audio: String): String {
        require(base64Audio.isNotBlank()) { "الملف الصوتي فارغ." }
        return "[نص تجريبي] يتطلب تفريغ الرسائل الصوتية عبر Gemini تفعيل Firebase."
    }

    override suspend fun transcribeAudioBytes(bytes: ByteArray, mimeType: String): String {
        if (bytes.isEmpty()) throw IllegalArgumentException("حجم الصوت غير مدعوم للتفريغ المباشر.")
        return "[نص تجريبي] يتطلب تفريغ الرسائل الصوتية عبر Gemini تفعيل Firebase."
    }

    override suspend fun analyzeThread(messages: List<Message>, currentUserId: String): SmartThreadToolsResult {
        return SmartThreadToolsResult(
            summary = "ملخص تجريبي للمحادثة (${messages.size} رسالة). فعّل Firebase لتشغيل التحليل عبر Gemini.",
            keyPoints = listOf("الاستجابة الحالية تجريبية لأن Firebase غير مُفعّل في هذه النسخة."),
            topics = listOf("معاينة تجريبية"),
            smartReplies = listOf("شكراً لك!", "حسناً، سأتابع معك", "ممتاز، نواصل لاحقاً"),
            isPlaceholder = true,
        )
    }
}

class SmartAiRepository(
    private val delegate: AiRepository = if (isFirebaseAiAvailable()) {
        FirebaseAiRepository()
    } else {
        PlaceholderAiRepository()
    },
) : AiRepository by delegate {

    companion object {
        fun isFirebaseAiAvailable(): Boolean {
            return runCatching { FirebaseApp.getInstance() }.isSuccess
        }

        fun parseThreadToolsJson(rawJson: String): SmartThreadToolsResult {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val json = try {
                JSONObject(cleaned)
            } catch (_: Exception) {
                return SmartThreadToolsResult(summary = cleaned)
            }
            val summary = json.optString("summary").trim()
            val keyPoints = extractStringList(json, "keyPoints", max = 6)
            val topics = extractStringList(json, "topics", max = 5)
            val replies = extractStringList(json, "replies", max = 4)
            return SmartThreadToolsResult(
                summary = summary,
                keyPoints = keyPoints,
                topics = topics,
                smartReplies = replies,
            )
        }

        private fun extractStringList(json: JSONObject, key: String, max: Int): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotBlank()) add(value)
                }
            }.take(max)
        }
    }
}
