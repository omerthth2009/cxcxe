package com.example.data.ai

import android.util.Log
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SmartAiRepository"

data class SmartThreadToolsResult(
    val summary: String,
    val smartReplies: List<String>,
)

class SmartAiRepository {
    private val textModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val smartRepliesModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "ملخص واضح ومختصر للمحادثة باللغة العربية من ٣ إلى ٥ نقاط"),
                "replies" to Schema.array(
                    items = Schema.string(description = "رد مقترح قصير وطبيعي باللغة العربية"),
                    description = "قائمة من ٣ ردود قصيرة ومفيدة مناسبة لآخر رسالة في المحادثة",
                ),
            ),
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            },
        )
    }

    suspend fun translateMessage(text: String, targetLanguageAr: String): String {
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

    suspend fun analyzeThread(messages: List<Message>, currentUserId: String): SmartThreadToolsResult {
        val transcriptLines = messages
            .filter { !it.deleted && it.resolvedType() != MessageType.SYSTEM }
            .takeLast(30)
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
            حلّل مقتطف المحادثة التالي وقدم:
            1) ملخصاً عربياً واضحاً ومختصراً لأهم الأفكار والقرارات والمهام (٣ إلى ٥ نقاط).
            2) ثلاثة ردود سريعة قصيرة ومناسبة باللغة العربية يرسلها المستخدم ("أنا") استكمالاً للحوار.

            المحادثة:
            ${transcriptLines.joinToString("\n")}
        """.trimIndent()

        return try {
            val response = withTimeout(50_000L) {
                smartRepliesModel.generateContent(prompt)
            }
            val rawJson = response.text?.trim().orEmpty()
            if (rawJson.isBlank()) {
                throw IllegalStateException("أعاد المساعد الذكي استجابة فارغة.")
            }
            val json = JSONObject(rawJson)
            val summary = json.optString("summary").trim()
            val arr = json.optJSONArray("replies")
            val replies = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val r = arr.optString(i).trim()
                        if (r.isNotBlank()) add(r)
                    }
                }
            }.take(4)

            if (summary.isBlank() && replies.isEmpty()) {
                throw IllegalStateException("تعذر استخلاص الملخص أو الردود المقترحة.")
            }
            SmartThreadToolsResult(summary = summary, smartReplies = replies)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Thread analysis timed out", e)
            throw IllegalStateException("انتهت مهلة التحليل الذكي. حاول مجدداً.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Thread analysis failed", e)
            throw IllegalStateException(e.localizedMessage ?: "تعذر تشغيل المساعد الذكي.", e)
        }
    }
}
