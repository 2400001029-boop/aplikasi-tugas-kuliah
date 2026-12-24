package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.domain.model.ChatMessage
import com.example.domain.util.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class ChatbotConfigException(message: String) : IllegalStateException(message)

class ChatbotApiException(
    val statusCode: Int,
    message: String
) : IOException(message)

class CounselingChatbotService(
    private val client: OkHttpClient = defaultClient()
) {
    fun streamReply(
        studentName: String,
        history: List<ChatMessage>,
        userPrompt: String,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg"
    ): Flow<String> = flow {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            throw ChatbotConfigException(
                "Kunci API Gemini (GEMINI_API_KEY) belum diatur di panel Secrets AI Studio. Tambahkan GEMINI_API_KEY di panel Secrets lalu muat ulang aplikasi."
            )
        }

        val requestPayload = buildRequestJson(
            studentName = studentName,
            history = history,
            userPrompt = userPrompt,
            imageBase64 = imageBase64,
            imageMimeType = imageMimeType
        )

        var accumulated = ""
        try {
            accumulated = tryStreamWithTimeout(
                timeoutMs = PRIMARY_TIMEOUT_MS,
                modelName = PRIMARY_MODEL,
                thinkingLevel = "LOW",
                apiKey = apiKey,
                basePayload = requestPayload,
                onDelta = { fullSoFar -> emit(fullSoFar) }
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
            accumulated = tryStreamWithTimeout(
                timeoutMs = FALLBACK_TIMEOUT_MS,
                modelName = FALLBACK_MODEL,
                thinkingLevel = "MINIMAL",
                apiKey = apiKey,
                basePayload = requestPayload,
                onDelta = { fullSoFar -> emit(fullSoFar) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: ChatbotApiException) {
            if (!isFallbackEligible(e)) throw e
            val nextModel = if (e.statusCode == 404) LEGACY_FALLBACK_MODEL else FALLBACK_MODEL
            val nextThinking = if (e.statusCode == 404) null else "MINIMAL"
            Log.w(TAG, "Primary model hit status ${e.statusCode}; falling back to $nextModel", e)
            accumulated = tryStreamWithTimeout(
                timeoutMs = FALLBACK_TIMEOUT_MS,
                modelName = nextModel,
                thinkingLevel = nextThinking,
                apiKey = apiKey,
                basePayload = requestPayload,
                onDelta = { fullSoFar -> emit(fullSoFar) }
            )
        }

        if (accumulated.isBlank()) {
            throw IOException("Chatbot tidak menerima balasan teks dari model. Silakan coba kirim ulang.")
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun tryStreamWithTimeout(
        timeoutMs: Long,
        modelName: String,
        thinkingLevel: String?,
        apiKey: String,
        basePayload: JSONObject,
        onDelta: suspend (String) -> Unit
    ): String = withTimeout(timeoutMs) {
        val bodyJson = JSONObject(basePayload.toString())
        val genConfig = bodyJson.optJSONObject("generationConfig") ?: JSONObject()
        if (thinkingLevel != null) {
            genConfig.put(
                "thinkingConfig",
                JSONObject().put("thinkingLevel", thinkingLevel)
            )
        }
        bodyJson.put("generationConfig", genConfig)

        val url = "$BASE_URL/$modelName:streamGenerateContent?alt=sse&key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = client.newCall(request)
        currentCoroutineContext()[kotlinx.coroutines.Job]?.invokeOnCompletion {
            if (it != null) call.cancel()
        }

        val response = call.execute()
        response.use { resp ->
            if (!resp.isSuccessful) {
                val rawErr = resp.body?.string().orEmpty()
                val parsedMsg = parseErrorMessage(rawErr, resp.code)
                throw ChatbotApiException(resp.code, parsedMsg)
            }

            val stream = resp.body?.byteStream()
                ?: throw IOException("Respons streaming kosong dari server.")

            val buffer = StringBuilder()
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    currentCoroutineContext().ensureActive()
                    if (line.startsWith("data:")) {
                        val jsonStr = line.removePrefix("data:").trim()
                        if (jsonStr.isNotEmpty() && jsonStr != "[DONE]") {
                            val chunkText = extractTextFromSseChunk(jsonStr)
                            if (chunkText.isNotEmpty()) {
                                buffer.append(chunkText)
                                onDelta(buffer.toString())
                            }
                        }
                    }
                    line = reader.readLine()
                }
            }
            buffer.toString()
        }
    }

    private fun extractTextFromSseChunk(jsonStr: String): String {
        return try {
            val root = JSONObject(jsonStr)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) sb.append(text)
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseErrorMessage(rawBody: String, statusCode: Int): String {
        val apiMessage = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (statusCode) {
            400 -> if (apiMessage.contains("API key", ignoreCase = true)) {
                "GEMINI_API_KEY tidak valid. Periksa kunci API pada panel Secrets AI Studio."
            } else {
                apiMessage.ifBlank { "Permintaan tidak valid (HTTP 400)." }
            }
            401, 403 -> "Akses API Gemini ditolak (HTTP $statusCode). Pastikan GEMINI_API_KEY di panel Secrets aktif dan valid."
            429 -> "Batas permintaan API tercapai sementara (HTTP 429). Tunggu sebentar lalu tekan Coba Lagi."
            503, 504 -> "Server AI sedang sibuk sementara (HTTP $statusCode). Silakan coba lagi."
            else -> apiMessage.ifBlank { "Gagal menghubungi layanan chatbot (HTTP $statusCode)." }
        }
    }

    private fun isFallbackEligible(e: ChatbotApiException): Boolean {
        return e.statusCode in setOf(404, 429, 500, 503, 504)
    }

    private fun buildRequestJson(
        studentName: String,
        history: List<ChatMessage>,
        userPrompt: String,
        imageBase64: String?,
        imageMimeType: String
    ): JSONObject {
        val systemText = """
            Kamu adalah ${Constants.BOT_NAME}, asisten konseling akademik yang empatik, hangat, tenang, dan praktis untuk mahasiswa Indonesia.
            Nama konseli yang sedang berbicara denganmu adalah "$studentName".
            Fokus utamamu adalah membantu mahasiswa mengatasi prokrastinasi akademik (skripsi, tugas kuliah, ujian, kelelahan mental, perfeksionisme, kecemasan deadline).

            Panduan komunikasi:
            1. Gunakan bahasa Indonesia yang natural, hangat, suportif, tidak menghakimi, dan menyapa dengan kata "kamu".
            2. Validasi perasaan mahasiswa terlebih dahulu secara singkat, lalu tawarkan langkah praktis berbasis bukti (seperti Aturan 5 Menit, memecah tugas besar menjadi micro-task 15 menit, teknik Pomodoro 25/5, atau regulasi napas 4-7-8).
            3. Jaga jawaban tetap ringkas, rapi, dan mudah dibaca di layar ponsel (maksimal 2-4 paragraf singkat atau daftar langkah bernomor/poin maksimal 4 butir).
            4. Jangan pernah mengklaim sebagai psikolog klinis berlisensi atau membuat diagnosis medis. Jika mahasiswa tampak mengalami stres berat, krisis emosional, pikiran menyakiti diri, atau membutuhkan konseling mendalam, arahkan dengan lembut untuk menghubungi Konselor ${Constants.COUNSELOR_NAME} (melalui tombol WhatsApp di kanan atas atau menu Relaksasi & Jadwal) dan layanan darurat SEJIWA 119 ext. 8 bila darurat.
        """.trimIndent()

        val contentsArray = JSONArray()
        val recentHistory = history
            .filter { it.text.isNotBlank() }
            .takeLast(14)

        // Ensure alternating/valid turns where model never starts without a user turn
        for (msg in recentHistory) {
            val role = if (msg.senderRole == "konseli") "user" else "model"
            if (contentsArray.length() == 0 && role == "model") continue
            val contentText = buildString {
                if (msg.mediaType != "text" && msg.senderRole == "konseli") {
                    append("[Lampiran ${msg.mediaType}] ")
                }
                append(msg.text)
            }
            contentsArray.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", contentText)))
            )
        }

        // Avoid duplicating the latest user message if Firestore already emitted it into history
        val lastRole = contentsArray.optJSONObject(contentsArray.length() - 1)?.optString("role")
        val lastText = contentsArray.optJSONObject(contentsArray.length() - 1)
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            .orEmpty()
        if (lastRole == "user" && lastText.trim() == userPrompt.trim()) {
            contentsArray.remove(contentsArray.length() - 1)
        }

        val currentParts = JSONArray()
        if (!imageBase64.isNullOrBlank()) {
            currentParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", imageMimeType)
                        .put("data", imageBase64)
                )
            )
        }
        currentParts.put(JSONObject().put("text", userPrompt))

        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", currentParts)
        )

        val generationConfig = JSONObject()
            .put("temperature", 0.7)
            .put("maxOutputTokens", 1200)

        return JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
            )
            .put("contents", contentsArray)
            .put("generationConfig", generationConfig)
    }

    companion object {
        private const val TAG = "CounselingChatbot"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val LEGACY_FALLBACK_MODEL = "gemini-2.5-flash"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        fun encodeImageForPrompt(context: Context, uri: Uri): String? {
            return try {
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: return null
                val maxDim = 1024
                val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
                if (scaled !== decoded) decoded.recycle()
                decoded.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            } catch (e: Exception) {
                Log.w(TAG, "Could not encode image attachment for chatbot: ${e.message}")
                null
            }
        }
    }
}
