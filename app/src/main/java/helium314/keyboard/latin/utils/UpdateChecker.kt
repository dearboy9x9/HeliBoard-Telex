// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import helium314.keyboard.latin.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * In-app update checker backed by GitHub Releases API (`dearboy9x9/KeyVN`).
 *
 * Uses Android's built-in [HttpURLConnection] and [JSONObject]/[JSONArray] on a background
 * executor (zero external dependencies, R8/ProGuard safe, never touches Main Thread, and never
 * requires `REQUEST_INSTALL_PACKAGES` since downloads open in the user's browser).
 */
object UpdateChecker {
    const val API_LATEST_RELEASE_URL = "https://api.github.com/repos/dearboy9x9/KeyVN/releases/latest"
    const val FALLBACK_RELEASES_URL = "https://github.com/dearboy9x9/KeyVN/releases/latest"
    const val USER_AGENT = "KeyVN-Android"
    const val PLAY_STORE_PACKAGE = "com.android.vending"

    const val CONNECT_TIMEOUT_MS = 8000
    const val READ_TIMEOUT_MS = 10000
    const val MAX_CHANGELOG_CHARS = 400

    enum class ErrorType {
        NO_NETWORK,
        RATE_LIMITED,
        NO_RELEASE_FOUND,
        INVALID_RESPONSE,
        UNKNOWN,
    }

    sealed class UpdateResult {
        data class UpdateAvailable(
            val latestVersion: String,
            val displayTag: String,
            val changelog: String,
            val apkDownloadUrl: String,
            val htmlUrl: String,
        ) : UpdateResult()

        data class UpToDate(
            val currentVersion: String,
            val latestVersion: String,
            val htmlUrl: String,
        ) : UpdateResult()

        data class Error(
            val type: ErrorType,
            val httpCode: Int = 0,
        ) : UpdateResult()
    }

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "keyvn-update-checker").apply { isDaemon = true }
    }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Parses a version/tag string into integer SemVer components:
     * strips leading `v`/`V` and any pre-release/build suffix after `-` or `+`.
     * Example: `"v1.4.0"` -> `[1, 4, 0]`, `"1.3.1-debug"` -> `[1, 3, 1]`.
     */
    @JvmStatic
    fun parseSemVer(version: String?): List<Int> {
        if (version.isNullOrBlank()) return emptyList()
        var cleaned = version.trim()
        if (cleaned.startsWith("v", ignoreCase = true)) {
            cleaned = cleaned.substring(1)
        }
        val dashIdx = cleaned.indexOf('-')
        if (dashIdx >= 0) cleaned = cleaned.substring(0, dashIdx)
        val plusIdx = cleaned.indexOf('+')
        if (plusIdx >= 0) cleaned = cleaned.substring(0, plusIdx)
        cleaned = cleaned.trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split('.').mapNotNull { part ->
            val digits = part.takeWhile { it.isDigit() }
            digits.toIntOrNull()
        }
    }

    /**
     * Normalizes a version string for clean display (e.g. `"v1.4.0"` -> `"1.4.0"`).
     */
    @JvmStatic
    fun normalizeDisplayVersion(version: String?): String {
        val trimmed = version?.trim().orEmpty()
        return if (trimmed.startsWith("v", ignoreCase = true)) trimmed.substring(1) else trimmed
    }

    /**
     * Returns `true` if [latestTag] represents a strictly newer SemVer version than [currentVersion].
     * Ensures numeric comparison (e.g. `1.10.0 > 1.9.0`, `v1.4.1-beta > 1.4.0`).
     */
    @JvmStatic
    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latestParts = parseSemVer(latestTag)
        val currentParts = parseSemVer(currentVersion)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    /**
     * Picks the best `.apk` asset download URL for the device's [supportedAbis]:
     * 1. First `.apk` matching the highest-priority ABI in [supportedAbis] (e.g. `arm64-v8a`)
     * 2. First `.apk` containing `"universal"`
     * 3. First `.apk` asset available
     * 4. [fallbackHtmlUrl] (or [FALLBACK_RELEASES_URL] if blank)
     */
    @JvmStatic
    fun pickBestApkUrl(
        assetsJson: JSONArray?,
        supportedAbis: Array<String>,
        fallbackHtmlUrl: String = FALLBACK_RELEASES_URL,
    ): String {
        val fallback = fallbackHtmlUrl.trim().ifEmpty { FALLBACK_RELEASES_URL }
        if (assetsJson == null || assetsJson.length() == 0) return fallback

        val apkAssets = ArrayList<Pair<String, String>>(assetsJson.length())
        for (i in 0 until assetsJson.length()) {
            val item = assetsJson.optJSONObject(i) ?: continue
            val name = item.optString("name", "").trim()
            val url = item.optString("browser_download_url", "").trim()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                apkAssets.add(name.lowercase() to url)
            }
        }
        if (apkAssets.isEmpty()) return fallback

        // 1. Match highest-priority device ABI
        for (abi in supportedAbis) {
            val normAbi = abi.trim().lowercase()
            if (normAbi.isEmpty()) continue
            apkAssets.firstOrNull { (name, _) -> normAbi in name }?.let { return it.second }
        }

        // 2. Fallback to universal APK
        apkAssets.firstOrNull { (name, _) -> "universal" in name }?.let { return it.second }

        // 3. Fallback to first available APK
        return apkAssets.first().second
    }

    private val HORIZONTAL_RULE_REGEX = Regex("""^\s*([-*_])\1{2,}\s*$""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)\]\([^)]+\)""")
    private val BARE_URL_REGEX = Regex("""^\s*https?://\S+\s*$""")
    private val LEADING_HEADING_REGEX = Regex("""^\s*#{1,6}\s*""")

    /**
     * Extracts a clean, concise changelog suitable for a mobile update dialog:
     * - Prefers the top section before the first `---` divider (the "What's new" section).
     * - Strips GitHub asset media links (`user-attachments/assets`), HTML tags (`<img`, `<p`),
     *   Markdown tables, and bare URLs.
     * - Caps cleanly around [maxChars] (~400 chars).
     */
    @JvmStatic
    @JvmOverloads
    fun extractCleanChangelog(body: String?, maxChars: Int = MAX_CHANGELOG_CHARS): String {
        if (body.isNullOrBlank()) return ""
        val normalized = body.replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = normalized.split('\n')

        // Prefer the top "What's new" section before the first horizontal rule `---`
        val dividerIndex = rawLines.indexOfFirst { HORIZONTAL_RULE_REGEX.matches(it) }
        val sectionLines = if (dividerIndex > 0) {
            val top = rawLines.subList(0, dividerIndex)
            if (top.any { it.isNotBlank() }) top else rawLines
        } else {
            rawLines
        }

        val cleanedLines = ArrayList<String>()
        for (rawLine in sectionLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if ("user-attachments/assets" in trimmed) continue
            if (trimmed.startsWith("<img", ignoreCase = true)
                || trimmed.startsWith("<p", ignoreCase = true)
                || trimmed.startsWith("</p", ignoreCase = true)
                || trimmed.startsWith("<a ", ignoreCase = true)
                || trimmed.startsWith("</a>", ignoreCase = true)
            ) continue
            if (trimmed.startsWith("|") && trimmed.endsWith("|")) continue
            if (BARE_URL_REGEX.matches(trimmed)) continue

            var line = HTML_TAG_REGEX.replace(trimmed, "")
            line = MARKDOWN_LINK_REGEX.replace(line, "$1")
            line = LEADING_HEADING_REGEX.replace(line, "")
            line = line.replace("**", "").replace("__", "").trim()
            if (line.isEmpty()) continue

            // Format markdown bullets neatly
            if (line.startsWith("- ") || line.startsWith("* ")) {
                line = "• " + line.substring(2).trim()
            }
            cleanedLines.add(line)
        }

        // If the first line is just a redundant "Có gì mới ở bản v..." header and there is content below, drop it
        val finalLines = if (cleanedLines.size > 1 && (
                cleanedLines[0].contains("Có gì mới", ignoreCase = true)
                    || cleanedLines[0].contains("What's new", ignoreCase = true)
            )
        ) {
            cleanedLines.drop(1)
        } else {
            cleanedLines
        }

        val joined = finalLines.joinToString("\n").trim()
        if (joined.length <= maxChars) return joined
        val cut = joined.substring(0, maxChars).trimEnd()
        val lastSpace = cut.lastIndexOf(' ')
        val niceCut = if (lastSpace > maxChars / 2) cut.substring(0, lastSpace).trimEnd() else cut
        return "$niceCut…"
    }

    /**
     * Parses a GitHub Releases `/latest` JSON response into a typed [UpdateResult].
     */
    @JvmStatic
    fun parseReleaseJson(
        jsonBody: String?,
        currentVersion: String,
        supportedAbis: Array<String>,
    ): UpdateResult {
        if (jsonBody.isNullOrBlank()) return UpdateResult.Error(ErrorType.INVALID_RESPONSE)
        return try {
            val root = JSONObject(jsonBody)
            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return UpdateResult.Error(ErrorType.INVALID_RESPONSE)

            val htmlUrl = root.optString("html_url", "").trim().ifEmpty { FALLBACK_RELEASES_URL }
            val latestClean = normalizeDisplayVersion(tagName)
            val currentClean = normalizeDisplayVersion(currentVersion)

            if (!isNewerVersion(tagName, currentVersion)) {
                return UpdateResult.UpToDate(
                    currentVersion = currentClean,
                    latestVersion = latestClean,
                    htmlUrl = htmlUrl,
                )
            }

            val assets = root.optJSONArray("assets")
            val apkUrl = pickBestApkUrl(assets, supportedAbis, htmlUrl)
            val changelog = extractCleanChangelog(root.optString("body", ""))
            UpdateResult.UpdateAvailable(
                latestVersion = latestClean,
                displayTag = if (tagName.startsWith("v", ignoreCase = true)) tagName else "v$tagName",
                changelog = changelog,
                apkDownloadUrl = apkUrl,
                htmlUrl = htmlUrl,
            )
        } catch (_: Throwable) {
            UpdateResult.Error(ErrorType.INVALID_RESPONSE)
        }
    }

    /**
     * Checks whether this app was installed via Google Play Store (`com.android.vending`).
     */
    @JvmStatic
    fun isInstalledFromPlayStore(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
            installer == PLAY_STORE_PACKAGE
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Opens the app's Google Play Store page (falls back to web Play Store URL if Play Store app is absent).
     */
    @JvmStatic
    fun openPlayStoreListing(context: Context) {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            openUrlInBrowser(context, "https://play.google.com/store/apps/details?id=$pkg")
        } catch (_: Throwable) {
            openUrlInBrowser(context, "https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    /**
     * Opens [url] safely in the default browser via `Intent.ACTION_VIEW`.
     */
    @JvmStatic
    fun openUrlInBrowser(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            Toast.makeText(context, R.string.update_open_browser_error, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Formats a user-friendly localized error message for [error] (never exposes raw error codes).
     */
    @JvmStatic
    fun formatErrorMessage(context: Context, error: UpdateResult.Error): String = when (error.type) {
        ErrorType.NO_NETWORK -> context.getString(R.string.update_error_network)
        ErrorType.RATE_LIMITED -> context.getString(R.string.update_error_rate_limit)
        ErrorType.NO_RELEASE_FOUND -> context.getString(R.string.update_error_not_found)
        ErrorType.INVALID_RESPONSE, ErrorType.UNKNOWN -> context.getString(R.string.update_error_unknown)
    }

    /**
     * Runs the GitHub Releases check on a background thread and posts [UpdateResult] on the Main Thread.
     */
    @JvmStatic
    @JvmOverloads
    fun checkForUpdatesAsync(
        currentVersion: String,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS,
        onResult: (UpdateResult) -> Unit,
    ) {
        executor.execute {
            val result = checkForUpdatesBlocking(currentVersion, supportedAbis)
            mainHandler.post { onResult(result) }
        }
    }

    internal fun checkForUpdatesBlocking(
        currentVersion: String,
        supportedAbis: Array<String>,
    ): UpdateResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(API_LATEST_RELEASE_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }

            val code = connection.responseCode
            when (code) {
                in 200..299 -> {
                    val body = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8))
                        .use { it.readText() }
                    parseReleaseJson(body, currentVersion, supportedAbis)
                }
                403, 429 -> UpdateResult.Error(ErrorType.RATE_LIMITED, httpCode = code)
                404 -> UpdateResult.Error(ErrorType.NO_RELEASE_FOUND, httpCode = code)
                else -> UpdateResult.Error(ErrorType.UNKNOWN, httpCode = code)
            }
        } catch (_: UnknownHostException) {
            UpdateResult.Error(ErrorType.NO_NETWORK)
        } catch (_: SocketTimeoutException) {
            UpdateResult.Error(ErrorType.NO_NETWORK)
        } catch (_: IOException) {
            UpdateResult.Error(ErrorType.NO_NETWORK)
        } catch (_: Throwable) {
            UpdateResult.Error(ErrorType.UNKNOWN)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
                // ignore
            }
        }
    }
}
