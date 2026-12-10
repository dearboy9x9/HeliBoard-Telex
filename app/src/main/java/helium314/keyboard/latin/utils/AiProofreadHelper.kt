// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Gemini AI sentence-level Vietnamese spelling & Telex context proofreader.
 *
 * Uses Android's built-in [HttpURLConnection] and [JSONObject]/[JSONArray] on a dedicated
 * background executor (zero external dependencies, safe under ProGuard/R8, never blocks Main Thread).
 */
object AiProofreadHelper {
    const val PREF_AI_API_KEY = "ai_proofread_api_key"
    const val PREF_AI_MODEL = "ai_proofread_model"
    const val PREF_DOUBLE_SPACE_AI_PROOFREAD = "double_space_ai_proofread"

    const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
    const val MODEL_HYDROGEN = "gemini-4-hydrogen"
    const val MODEL_FLASH = "gemini-3.8-flash"
    const val DEFAULT_MODEL = MODEL_FLASH_LITE

    val SUPPORTED_MODELS = listOf(
        MODEL_FLASH_LITE,
        MODEL_HYDROGEN,
        MODEL_FLASH,
    )

    const val MAX_CONTEXT_CHARS = 500
    const val DOUBLE_SPACE_TIMEOUT_MS = 400L
    const val TEST_SAMPLE_SENTENCE = "À vieetws nó không tuej động"

    const val CONNECT_TIMEOUT_MS = 8000
    const val READ_TIMEOUT_MS = 15000
    const val TEMPERATURE = 0.1

    private const val ENDPOINT_PREFIX = "https://generativelanguage.googleapis.com/v1beta/models/"
    private const val ENDPOINT_SUFFIX = ":generateContent"

    const val SYSTEM_PROMPT =
        "Bạn là công cụ sửa lỗi chính tả và gõ trượt Telex tiếng Việt tích hợp trong bàn phím điện thoại. " +
            "Hãy đọc toàn bộ đoạn văn bản người dùng gửi và sửa sạch lỗi chính tả, lỗi gõ trượt Telex " +
            "(VD: vieetws -> viết, tuej -> tự), dấu câu và từ sai ngữ cảnh. QUY TẮC TUYỆT ĐỐI: " +
            "1) Giữ nguyên 100% ý gốc, thái độ và cách xưng hô thân mật (tao, mày, ừa, nhỉ, nhé, ok...). " +
            "2) Không đổi các từ tiếng Anh, tên riêng, từ viết tắt hoặc từ lóng hợp lệ theo ngữ cảnh. " +
            "3) Chỉ trả về duy nhất đoạn văn bản đã sửa, tuyệt đối không thêm giải thích hay dấu ngoặc kép bao ngoài."

    enum class ErrorType {
        NO_API_KEY,
        NO_NETWORK,
        INVALID_API_KEY,
        RATE_LIMITED,
        MODEL_NOT_FOUND,
        EMPTY_RESPONSE,
        UNKNOWN,
    }

    sealed class AiResult {
        data class Success(val correctedText: String) : AiResult()
        data class Error(val type: ErrorType, val httpCode: Int = 0, val detail: String = "") : AiResult()
    }

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ioskey-ai-proofread").apply { isDaemon = true }
    }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    @JvmStatic
    fun getApiKey(prefs: SharedPreferences): String =
        prefs.getString(PREF_AI_API_KEY, "")?.trim().orEmpty()

    @JvmStatic
    fun hasApiKey(prefs: SharedPreferences): Boolean = getApiKey(prefs).isNotEmpty()

    @JvmStatic
    fun hasApiKey(context: Context): Boolean = hasApiKey(context.prefs())

    @JvmStatic
    fun getModel(prefs: SharedPreferences): String {
        val stored = prefs.getString(PREF_AI_MODEL, DEFAULT_MODEL)?.trim().orEmpty()
        return stored.ifEmpty { DEFAULT_MODEL }
    }

    @JvmStatic
    fun formatErrorMessage(context: Context, error: AiResult.Error): String = when (error.type) {
        ErrorType.NO_API_KEY -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_no_api_key)
        ErrorType.NO_NETWORK -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_error_network)
        ErrorType.INVALID_API_KEY -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_error_invalid_key)
        ErrorType.RATE_LIMITED -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_error_rate_limit)
        ErrorType.MODEL_NOT_FOUND -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_error_model)
        ErrorType.EMPTY_RESPONSE, ErrorType.UNKNOWN -> context.getString(helium314.keyboard.latin.R.string.ai_proofread_error_unknown)
    }

    /**
     * Masks an API key for safe display in Settings UI (e.g. "AIza••••••••1234").
     */
    @JvmStatic
    fun maskApiKey(apiKey: String): String {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length <= 8) return "••••••••"
        return trimmed.take(4) + "••••••••" + trimmed.takeLast(4)
    }

    /**
     * Builds the Gemini v1beta `generateContent` endpoint URL for [model].
     */
    @JvmStatic
    fun buildEndpointUrl(model: String): String {
        val effectiveModel = model.trim().ifEmpty { DEFAULT_MODEL }
        val encodedModel = URLEncoder.encode(effectiveModel, "UTF-8")
        return "$ENDPOINT_PREFIX$encodedModel$ENDPOINT_SUFFIX"
    }

    /**
     * Constructs the Gemini `generateContent` JSON request body with [SYSTEM_PROMPT] and `temperature = 0.1`.
     */
    @JvmStatic
    fun buildRequestPayload(userText: String): JSONObject {
        val systemPart = JSONObject().put("text", SYSTEM_PROMPT)
        val systemInstruction = JSONObject().put("parts", JSONArray().put(systemPart))

        val userPart = JSONObject().put("text", userText)
        val userContent = JSONObject()
            .put("role", "user")
            .put("parts", JSONArray().put(userPart))

        val generationConfig = JSONObject()
            .put("temperature", TEMPERATURE)

        return JSONObject()
            .put("systemInstruction", systemInstruction)
            .put("contents", JSONArray().put(userContent))
            .put("generationConfig", generationConfig)
    }

    /**
     * Extracts the corrected text from a Gemini `generateContent` JSON response.
     * Skips any internal reasoning ("thought") parts and returns `null` if no usable text exists.
     */
    @JvmStatic
    fun parseResponseText(jsonResponse: String?): String? {
        if (jsonResponse.isNullOrBlank()) return null
        return try {
            val root = JSONObject(jsonResponse)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val firstCandidate = candidates.optJSONObject(0) ?: return null
            val content = firstCandidate.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                if (!part.isNull("text")) {
                    val piece = part.optString("text", "")
                    if (piece.isNotEmpty()) sb.append(piece)
                }
            }
            sb.toString().trim().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Maps a non-2xx HTTP response code and optional JSON error body into a typed [AiResult.Error].
     */
    @JvmStatic
    fun mapHttpError(httpCode: Int, errorBody: String? = null): AiResult.Error {
        val detail = extractErrorMessage(errorBody)
        val type = when (httpCode) {
            400, 401, 403 -> ErrorType.INVALID_API_KEY
            404 -> ErrorType.MODEL_NOT_FOUND
            429 -> ErrorType.RATE_LIMITED
            else -> ErrorType.UNKNOWN
        }
        return AiResult.Error(type = type, httpCode = httpCode, detail = detail)
    }

    private fun extractErrorMessage(errorBody: String?): String {
        if (errorBody.isNullOrBlank()) return ""
        return try {
            val root = JSONObject(errorBody)
            root.optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    /**
     * Extracts the target proofreading segment before cursor:
     * - Caps to at most [maxChars] UTF-16 characters without splitting a surrogate pair / emoji.
     * - Prefers the segment starting after the nearest newline (`\n`) before cursor.
     */
    @JvmStatic
    @JvmOverloads
    fun extractTargetSegment(textBeforeCursor: CharSequence?, maxChars: Int = MAX_CONTEXT_CHARS): String {
        if (textBeforeCursor.isNullOrEmpty()) return ""
        val full = textBeforeCursor.toString()
        var slice = if (full.length > maxChars) {
            full.substring(full.length - maxChars)
        } else {
            full
        }
        // Guard against splitting a UTF-16 surrogate pair (e.g. emoji) at the cut boundary
        if (slice.isNotEmpty() && Character.isLowSurrogate(slice[0])) {
            slice = slice.substring(1)
        }
        val lastNewline = slice.lastIndexOf('\n')
        return if (lastNewline >= 0) slice.substring(lastNewline + 1) else slice
    }

    /**
     * Counts whitespace-delimited words in [text].
     */
    @JvmStatic
    fun countWords(text: String?): Int {
        if (text.isNullOrBlank()) return 0
        var count = 0
        var inWord = false
        for (ch in text) {
            if (Character.isWhitespace(ch)) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    /**
     * Offline hybrid fallback proofreader powered by the 4-tier [VietTelexSlipFixer].
     */
    @JvmStatic
    @JvmOverloads
    fun proofreadSentenceOffline(
        text: String,
        settings: helium314.keyboard.viettelex.VietTelexSettings.Values? =
            helium314.keyboard.viettelex.VietTelexSettings.current,
        ignoredWords: Set<String> = helium314.keyboard.viettelex.VietTelexSettings.ignoredWords,
    ): String = helium314.keyboard.viettelex.VietTelexSlipFixer.proofreadSentenceOffline(
        text = text,
        settings = settings,
        ignoredWords = ignoredWords,
    )

    /**
     * Runs AI proofreading asynchronously on a background thread and delivers [AiResult] on Main Thread.
     */
    @JvmStatic
    fun proofreadAsync(
        text: String,
        apiKey: String,
        model: String = DEFAULT_MODEL,
        onResult: (AiResult) -> Unit,
    ) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            mainHandler.post { onResult(AiResult.Error(ErrorType.NO_API_KEY)) }
            return
        }
        val trimmedText = text.trim()
        if (trimmedText.isEmpty()) {
            mainHandler.post { onResult(AiResult.Success("")) }
            return
        }
        executor.execute {
            val result = proofreadBlocking(trimmedText, trimmedKey, model)
            mainHandler.post { onResult(result) }
        }
    }

    /**
     * Sends [TEST_SAMPLE_SENTENCE] to verify API key & model connectivity from Settings.
     */
    @JvmStatic
    fun testConnectionAsync(
        apiKey: String,
        model: String = DEFAULT_MODEL,
        onResult: (AiResult) -> Unit,
    ) {
        proofreadAsync(TEST_SAMPLE_SENTENCE, apiKey, model, onResult)
    }

    internal fun proofreadBlocking(
        text: String,
        apiKey: String,
        model: String = DEFAULT_MODEL,
    ): AiResult {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) return AiResult.Error(ErrorType.NO_API_KEY)

        var connection: HttpURLConnection? = null
        return try {
            val url = URL(buildEndpointUrl(model))
            val payload = buildRequestPayload(text).toString()

            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", trimmedKey)
            }

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val errBody = try {
                    connection.errorStream?.let { stream ->
                        BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
                    }
                } catch (_: Throwable) {
                    null
                }
                return mapHttpError(code, errBody)
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                reader.readText()
            }
            val parsed = parseResponseText(body)
            if (parsed != null) {
                AiResult.Success(parsed)
            } else {
                AiResult.Error(ErrorType.EMPTY_RESPONSE, httpCode = code)
            }
        } catch (_: UnknownHostException) {
            AiResult.Error(ErrorType.NO_NETWORK)
        } catch (_: SocketTimeoutException) {
            AiResult.Error(ErrorType.NO_NETWORK)
        } catch (_: IOException) {
            AiResult.Error(ErrorType.NO_NETWORK)
        } catch (t: Throwable) {
            AiResult.Error(ErrorType.UNKNOWN, detail = t.message.orEmpty())
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
                // ignore
            }
        }
    }
}
