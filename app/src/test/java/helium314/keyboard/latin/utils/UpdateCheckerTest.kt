// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateCheckerTest {

    @Test
    fun isNewerVersionComparesSemVerAccurately() {
        assertTrue(UpdateChecker.isNewerVersion("v1.4.0", "1.3.1"))
        assertTrue(UpdateChecker.isNewerVersion("v1.10.0", "1.9.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.4.0", "1.4.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.3.0", "1.4.0"))
        assertTrue(UpdateChecker.isNewerVersion("v1.4.1-beta", "1.4.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.3.1", "1.3.1-debug"))
        assertTrue(UpdateChecker.isNewerVersion("V2.0.0", "1.99.99"))
        assertFalse(UpdateChecker.isNewerVersion("", "1.4.0"))
    }

    @Test
    fun pickBestApkUrlPrefersDeviceAbiThenUniversalThenFallback() {
        val arm64Url = "https://github.com/dearboy9x9/KeyVN/releases/download/v1.4.0/KeyVN-v1.4.0-arm64-v8a.apk"
        val universalUrl = "https://github.com/dearboy9x9/KeyVN/releases/download/v1.4.0/KeyVN-v1.4.0-universal.apk"
        val htmlUrl = "https://github.com/dearboy9x9/KeyVN/releases/tag/v1.4.0"

        val assets = JSONArray()
            .put(JSONObject().put("name", "checksums.txt").put("browser_download_url", "https://example.com/checksums.txt"))
            .put(JSONObject().put("name", "KeyVN-v1.4.0-universal.apk").put("browser_download_url", universalUrl))
            .put(JSONObject().put("name", "KeyVN-v1.4.0-arm64-v8a.apk").put("browser_download_url", arm64Url))

        // Prefers arm64-v8a on 64-bit ARM devices
        assertEquals(
            arm64Url,
            UpdateChecker.pickBestApkUrl(assets, arrayOf("arm64-v8a", "armeabi-v7a"), htmlUrl)
        )

        // Falls back to universal when device ABI does not match arm64-v8a
        assertEquals(
            universalUrl,
            UpdateChecker.pickBestApkUrl(assets, arrayOf("x86_64", "armeabi-v7a"), htmlUrl)
        )

        // Falls back to html_url when no .apk asset exists
        val noApkAssets = JSONArray()
            .put(JSONObject().put("name", "notes.txt").put("browser_download_url", "https://example.com/notes.txt"))
        assertEquals(
            htmlUrl,
            UpdateChecker.pickBestApkUrl(noApkAssets, arrayOf("arm64-v8a"), htmlUrl)
        )
    }

    @Test
    fun extractCleanChangelogStripsHtmlMediaLinksTablesAndLongTail() {
        val rawBody = """
            ## 🆕 Có gì mới ở bản v1.4.0

            - Thêm nút **Kiểm tra cập nhật** 1 chạm ngay trong Cài đặt
            - Tự động chọn đúng bản APK cho cấu trúc chip máy

            <p align="center">
              <img src="https://github.com/user-attachments/assets/4ed344a4-ee6e-43c9-a936-55fff788b58e" width="260" />
            </p>

            https://github.com/user-attachments/assets/48b5bafa-0d51-43f4-9d97-2fc16dcf2347

            ---

            # KeyVN — Bàn phím Tiếng Việt tối giản & AI
            | Tính năng | Mô tả |
            |---|---|
            | Telex | Rất dài... |
        """.trimIndent()

        val cleaned = UpdateChecker.extractCleanChangelog(rawBody)
        assertTrue(cleaned.contains("Thêm nút Kiểm tra cập nhật 1 chạm ngay trong Cài đặt"))
        assertTrue(cleaned.contains("Tự động chọn đúng bản APK cho cấu trúc chip máy"))
        assertFalse(cleaned.contains("<img"))
        assertFalse(cleaned.contains("user-attachments/assets"))
        assertFalse(cleaned.contains("Tính năng"))
        assertTrue(cleaned.length <= UpdateChecker.MAX_CHANGELOG_CHARS + 1)
    }

    @Test
    fun parseReleaseJsonHandlesUpdateAvailableUpToDateAndInvalidJson() {
        val json = JSONObject()
            .put("tag_name", "v1.4.0")
            .put("html_url", "https://github.com/dearboy9x9/KeyVN/releases/tag/v1.4.0")
            .put("body", "## 🆕 Có gì mới ở bản v1.4.0\n\nThêm kiểm tra cập nhật tự động.\n\n---\nPhần cũ")
            .put(
                "assets",
                JSONArray().put(
                    JSONObject()
                        .put("name", "KeyVN-v1.4.0-arm64-v8a.apk")
                        .put("browser_download_url", "https://github.com/dearboy9x9/KeyVN/releases/download/v1.4.0/KeyVN-v1.4.0-arm64-v8a.apk")
                )
            )
            .toString()

        val available = UpdateChecker.parseReleaseJson(json, "1.3.1", arrayOf("arm64-v8a"))
        assertTrue(available is UpdateChecker.UpdateResult.UpdateAvailable)
        val ok = available as UpdateChecker.UpdateResult.UpdateAvailable
        assertEquals("1.4.0", ok.latestVersion)
        assertEquals("Thêm kiểm tra cập nhật tự động.", ok.changelog)
        assertTrue(ok.apkDownloadUrl.endsWith("KeyVN-v1.4.0-arm64-v8a.apk"))

        val upToDate = UpdateChecker.parseReleaseJson(json, "1.4.0", arrayOf("arm64-v8a"))
        assertTrue(upToDate is UpdateChecker.UpdateResult.UpToDate)

        val invalid = UpdateChecker.parseReleaseJson("{invalid", "1.4.0", arrayOf("arm64-v8a"))
        assertTrue(invalid is UpdateChecker.UpdateResult.Error)
    }
}
