// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Lightweight Gboard-style inline translation helper.
 * Uses Android's built-in HttpURLConnection and org.json.JSONArray on a dedicated background thread
 * with zero external dependencies so it never conflicts with ProGuard/R8 or blocks the UI thread.
 */
object TranslateHelper {
    const val PREF_TRANSLATE_SOURCE_LANG = "translate_source_lang"
    const val PREF_TRANSLATE_TARGET_LANG = "translate_target_lang"
    const val AUTO_DETECT_CODE = "auto"
    const val ERROR_NO_NETWORK = "Không có kết nối mạng"

    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000
    private const val ENDPOINT_BASE = "https://translate.googleapis.com/translate_a/single"

    enum class TranslateLanguage(val code: String, val displayName: String) {
        VI("vi", "Việt"),
        EN("en", "Anh"),
        ZH_CN("zh-CN", "Trung");

        fun next(): TranslateLanguage {
            val all = entries
            return all[(ordinal + 1) % all.size]
        }

        companion object {
            fun fromCode(code: String?): TranslateLanguage? =
                entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
        }
    }

    data class LanguagePair(
        val source: TranslateLanguage,
        val target: TranslateLanguage
    )

    sealed class TranslateResult {
        data class Success(val translatedText: String) : TranslateResult()
        data class Error(val message: String) : TranslateResult()
    }

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ioskey-translate").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    fun defaultPair(): LanguagePair = LanguagePair(TranslateLanguage.VI, TranslateLanguage.EN)

    fun loadLanguagePair(prefs: SharedPreferences): LanguagePair {
        val source = TranslateLanguage.fromCode(prefs.getString(PREF_TRANSLATE_SOURCE_LANG, TranslateLanguage.VI.code))
            ?: TranslateLanguage.VI
        val target = TranslateLanguage.fromCode(prefs.getString(PREF_TRANSLATE_TARGET_LANG, TranslateLanguage.EN.code))
            ?: TranslateLanguage.EN
        return if (source == target) {
            LanguagePair(source, source.next())
        } else {
            LanguagePair(source, target)
        }
    }

    fun saveLanguagePair(prefs: SharedPreferences, pair: LanguagePair) {
        prefs.edit {
            putString(PREF_TRANSLATE_SOURCE_LANG, pair.source.code)
            putString(PREF_TRANSLATE_TARGET_LANG, pair.target.code)
        }
    }

    /**
     * Selects a new source language. If [newSource] matches the current target,
     * automatically swaps source and target so all 6 bidirectional pairs stay valid.
     */
    fun selectSource(current: LanguagePair, newSource: TranslateLanguage): LanguagePair {
        return if (newSource == current.target) {
            LanguagePair(source = newSource, target = current.source)
        } else {
            LanguagePair(source = newSource, target = current.target)
        }
    }

    /**
     * Selects a new target language. If [newTarget] matches the current source,
     * automatically swaps source and target so all 6 bidirectional pairs stay valid.
     */
    fun selectTarget(current: LanguagePair, newTarget: TranslateLanguage): LanguagePair {
        return if (newTarget == current.source) {
            LanguagePair(source = current.target, target = newTarget)
        } else {
            LanguagePair(source = current.source, target = newTarget)
        }
    }

    fun cycleSource(current: LanguagePair): LanguagePair = selectSource(current, current.source.next())

    fun cycleTarget(current: LanguagePair): LanguagePair = selectTarget(current, current.target.next())

    fun swap(current: LanguagePair): LanguagePair = LanguagePair(source = current.target, target = current.source)

    /**
     * Parses the JSON response from `translate.googleapis.com/translate_a/single`
     * and concatenates every sentence segment in `jsonArray.getJSONArray(0)` so multi-sentence
     * translations are never truncated.
     */
    fun parseTranslatedText(jsonResponse: String?): String? {
        if (jsonResponse.isNullOrBlank()) return null
        return try {
            val root = JSONArray(jsonResponse)
            val segments = root.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                val segment = segments.optJSONArray(i) ?: continue
                if (!segment.isNull(0)) {
                    val piece = segment.optString(0, "")
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                    }
                }
            }
            sb.toString().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Runs translation asynchronously on a background thread and delivers [TranslateResult] on the Main Thread.
     */
    fun translateAsync(
        text: String,
        sourceCode: String,
        targetCode: String,
        onResult: (TranslateResult) -> Unit
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            mainHandler.post { onResult(TranslateResult.Success("")) }
            return
        }
        executor.execute {
            val result = translateBlocking(trimmed, sourceCode, targetCode)
            mainHandler.post { onResult(result) }
        }
    }

    internal fun translateBlocking(
        text: String,
        sourceCode: String,
        targetCode: String
    ): TranslateResult {
        var connection: HttpURLConnection? = null
        return try {
            val encodedText = URLEncoder.encode(text, "UTF-8")
            val encodedSource = URLEncoder.encode(sourceCode, "UTF-8")
            val encodedTarget = URLEncoder.encode(targetCode, "UTF-8")
            val urlStr = "$ENDPOINT_BASE?client=gtx&sl=$encodedSource&tl=$encodedTarget&dt=t&q=$encodedText"

            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return TranslateResult.Error(ERROR_NO_NETWORK)
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                reader.readText()
            }
            val parsed = parseTranslatedText(body)
            if (parsed != null) {
                TranslateResult.Success(parsed)
            } else {
                TranslateResult.Error(ERROR_NO_NETWORK)
            }
        } catch (_: Throwable) {
            TranslateResult.Error(ERROR_NO_NETWORK)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
                // ignore
            }
        }
    }
}
