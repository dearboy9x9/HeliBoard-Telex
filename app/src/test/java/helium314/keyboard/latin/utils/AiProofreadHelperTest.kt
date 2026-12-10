// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiProofreadHelperTest {

    @Test
    fun buildEndpointUrlSupportsDefaultAndConfiguredModels() {
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent",
            AiProofreadHelper.buildEndpointUrl(AiProofreadHelper.DEFAULT_MODEL)
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent",
            AiProofreadHelper.buildEndpointUrl(AiProofreadHelper.MODEL_HYDROGEN)
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent",
            AiProofreadHelper.buildEndpointUrl(AiProofreadHelper.MODEL_FLASH)
        )
        // Blank falls back to default model
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent",
            AiProofreadHelper.buildEndpointUrl("   ")
        )
    }

    @Test
    fun buildRequestPayloadContainsSystemPromptUserTextAndTemperature() {
        val sample = "À vieetws nó không tuej động"
        val payload = AiProofreadHelper.buildRequestPayload(sample)

        val sysParts = payload.getJSONObject("systemInstruction").getJSONArray("parts")
        assertEquals(1, sysParts.length())
        assertEquals(AiProofreadHelper.SYSTEM_PROMPT, sysParts.getJSONObject(0).getString("text"))

        val contents = payload.getJSONArray("contents")
        assertEquals(1, contents.length())
        val userObj = contents.getJSONObject(0)
        assertEquals("user", userObj.getString("role"))
        assertEquals(sample, userObj.getJSONArray("parts").getJSONObject(0).getString("text"))

        val genConfig = payload.getJSONObject("generationConfig")
        assertEquals(0.1, genConfig.getDouble("temperature"), 1e-6)
    }

    @Test
    fun parseResponseTextExtractsSingleMultiAndSkipsThoughtParts() {
        val singlePartJson = """
            {
              "candidates": [
                {
                  "content": {
                    "role": "model",
                    "parts": [
                      { "text": "À viết nó không tự động" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("À viết nó không tự động", AiProofreadHelper.parseResponseText(singlePartJson))

        val multiPartWithThoughtJson = """
            {
              "candidates": [
                {
                  "content": {
                    "role": "model",
                    "parts": [
                      { "thought": true, "text": "Internal reasoning..." },
                      { "text": "Hôm nay trời đẹp, " },
                      { "text": "đi uống cà phê nhé!" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals(
            "Hôm nay trời đẹp, đi uống cà phê nhé!",
            AiProofreadHelper.parseResponseText(multiPartWithThoughtJson)
        )
    }

    @Test
    fun parseResponseTextHandlesMalformedAndEmptySafely() {
        assertNull(AiProofreadHelper.parseResponseText(null))
        assertNull(AiProofreadHelper.parseResponseText(""))
        assertNull(AiProofreadHelper.parseResponseText("not valid json"))
        assertNull(AiProofreadHelper.parseResponseText("{}"))
        assertNull(AiProofreadHelper.parseResponseText("""{"candidates":[]}"""))
        assertNull(AiProofreadHelper.parseResponseText("""{"candidates":[{"content":{"parts":[{"text":"   "}]}}]}"""))
    }

    @Test
    fun mapHttpErrorClassifiesStandardGeminiErrors() {
        val err400 = AiProofreadHelper.mapHttpError(400, """{"error":{"message":"API key not valid."}}""")
        assertEquals(AiProofreadHelper.ErrorType.INVALID_API_KEY, err400.type)
        assertEquals(400, err400.httpCode)
        assertEquals("API key not valid.", err400.detail)

        val err403 = AiProofreadHelper.mapHttpError(403, null)
        assertEquals(AiProofreadHelper.ErrorType.INVALID_API_KEY, err403.type)

        val err404 = AiProofreadHelper.mapHttpError(404, """{"error":{"message":"Model not found"}}""")
        assertEquals(AiProofreadHelper.ErrorType.MODEL_NOT_FOUND, err404.type)

        val err429 = AiProofreadHelper.mapHttpError(429, """{"error":{"message":"Quota exceeded"}}""")
        assertEquals(AiProofreadHelper.ErrorType.RATE_LIMITED, err429.type)

        val err500 = AiProofreadHelper.mapHttpError(500, "internal error")
        assertEquals(AiProofreadHelper.ErrorType.UNKNOWN, err500.type)
    }

    @Test
    fun extractTargetSegmentRespectsNewlinesMaxCharsAndSurrogatePairs() {
        assertEquals(
            "dòng hai cần sửa",
            AiProofreadHelper.extractTargetSegment("dòng một\ndòng hai cần sửa", 500)
        )
        assertEquals("", AiProofreadHelper.extractTargetSegment("dòng một\n", 500))

        // Emoji surrogate pair at the exact cut boundary must not be split
        val emoji = "\uD83D\uDE00" // 😀 (2 UTF-16 chars)
        val input = "ab" + emoji + "cd" // length 6: [a, b, high, low, c, d]
        // Cutting last 3 chars would start at low surrogate; helper must drop orphaned low surrogate -> "cd"
        assertEquals("cd", AiProofreadHelper.extractTargetSegment(input, maxChars = 3))
        // Cutting last 4 chars keeps the full emoji intact -> "😀cd"
        assertEquals(emoji + "cd", AiProofreadHelper.extractTargetSegment(input, maxChars = 4))
    }

    @Test
    fun countWordsAndMaskApiKey() {
        assertEquals(0, AiProofreadHelper.countWords(""))
        assertEquals(0, AiProofreadHelper.countWords("   \t "))
        assertEquals(1, AiProofreadHelper.countWords("xin"))
        assertEquals(2, AiProofreadHelper.countWords("xin chào"))
        assertEquals(6, AiProofreadHelper.countWords("À vieetws nó không tuej động"))

        assertEquals("", AiProofreadHelper.maskApiKey(""))
        assertEquals("••••••••", AiProofreadHelper.maskApiKey("short"))
        assertEquals("AIza••••••••7890", AiProofreadHelper.maskApiKey("AIzaSyTestExampleKey1234567890"))
    }

    @Test
    fun proofreadBlockingRejectsEmptyApiKeySafely() {
        val result = AiProofreadHelper.proofreadBlocking("xin chao ban", "   ")
        assertTrue(result is AiProofreadHelper.AiResult.Error)
        assertEquals(
            AiProofreadHelper.ErrorType.NO_API_KEY,
            (result as AiProofreadHelper.AiResult.Error).type
        )
    }
}
