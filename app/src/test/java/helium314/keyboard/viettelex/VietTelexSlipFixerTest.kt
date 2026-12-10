// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import helium314.keyboard.event.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VietTelexSlipFixerTest {

    @Before
    fun setUp() {
        VietTelexSettings.current = VietTelexSettings.Values()
    }

    @Test
    fun groupA_extraWInCircumflexAndCompleteSyllables() {
        assertEquals("viết", VietTelexSlipFixer.fix("vieetws"))
        assertEquals("biết", VietTelexSlipFixer.fix("bietws"))
        assertEquals("tiếng", VietTelexSlipFixer.fix("tieengws"))
        assertEquals("diện", VietTelexSlipFixer.fix("dieenwj"))
        assertEquals("không", VietTelexSlipFixer.fix("khongwo"))
        // Preserves capitalization
        assertEquals("Viết", VietTelexSlipFixer.fix("Vieetws", isSentenceStart = true))
        assertEquals("VIẾT", VietTelexSlipFixer.fix("VIEETWS", isSentenceStart = true))
    }

    @Test
    fun groupB_wSlippedToEAfterUOrOWithTone() {
        assertEquals("tự", VietTelexSlipFixer.fix("tuej"))
        assertEquals("tứ", VietTelexSlipFixer.fix("tues"))
        assertEquals("từ", VietTelexSlipFixer.fix("tuef"))
        assertEquals("tử", VietTelexSlipFixer.fix("tuer"))
        assertEquals("sự", VietTelexSlipFixer.fix("suej"))
        assertEquals("cự", VietTelexSlipFixer.fix("cuej"))
        assertEquals("nữ", VietTelexSlipFixer.fix("nuex"))
        assertEquals("nử", VietTelexSlipFixer.fix("nuer"))
        assertEquals("dứ", VietTelexSlipFixer.fix("dues"))
        assertEquals("chứ", VietTelexSlipFixer.fix("chues"))
        assertEquals("thự", VietTelexSlipFixer.fix("thuej"))
        assertEquals("tới", VietTelexSlipFixer.fix("toeis"))
        assertEquals("được", VietTelexSlipFixer.fix("dduoejc"))
    }

    @Test
    fun groupC_trailingJunkKeyAdjacentToTelexMarkKey() {
        assertEquals("dược", VietTelexSlipFixer.fix("duocwjs"))
        assertEquals("được", VietTelexSlipFixer.fix("dduocwjs"))
        assertEquals("viết", VietTelexSlipFixer.fix("vieetsa"))
        assertEquals("học", VietTelexSlipFixer.fix("hocjk"))
        assertEquals("người", VietTelexSlipFixer.fix("nguwowifg"))
    }

    @Test
    fun groupC_protectsMidSentenceCapitalizedProperNouns() {
        // At sentence start: allowed
        assertEquals("Viết", VietTelexSlipFixer.fix("Vieetsa", isSentenceStart = true))
        // Mid-sentence capitalized proper noun: protected in Group C
        assertNull(VietTelexSlipFixer.fix("Vieetsa", isSentenceStart = false))
        assertNull(VietTelexSlipFixer.fix("Hocjk", isSentenceStart = false))
    }

    @Test
    fun protectsCommonEnglishWords() {
        val englishWords = listOf(
            "true", "blue", "due", "clue", "glue", "fuel", "duel", "cue", "hue", "sue",
            "guest", "queue", "quiet", "quick", "quite", "text", "windows", "folder",
            "browser", "cursor", "wifi", "google", "update", "budget", "sentry",
            "case", "more", "care", "hard", "user", "iPhone", "YouTube"
        )
        for (word in englishWords) {
            assertNull("English word '$word' must not be altered", VietTelexSlipFixer.fix(word))
        }
    }

    @Test
    fun protectsValidVietnameseUeAndOeWords() {
        val validCases = listOf(
            "quer" to "quẻ",
            "quees" to "quế",
            "quee" to "quê",
            "huees" to "huế",
            "tueej" to "tuệ",
            "thuee" to "thuê",
            "khoer" to "khỏe",
            "nhoef" to "nhòe",
            "loef" to "loè",
        )
        for ((raw, validWord) in validCases) {
            assertNull(
                "Valid Vietnamese word '$validWord' ($raw) must not be altered",
                VietTelexSlipFixer.fix(raw, committedWord = validWord)
            )
        }
    }

    @Test
    fun respectsDoubleTapUndoAndIncompleteAutoRestore() {
        // Explicit Telex double-tap undo produces shorter pure-ASCII committed text
        assertNull(VietTelexSlipFixer.fix("tuww", committedWord = "tuw"))
        assertNull(VietTelexSlipFixer.fix("ass", committedWord = "as"))
        assertNull(VietTelexSlipFixer.fix("aaa", committedWord = "aa"))
        // Auto-restored incomplete "vieet" must stay intact for re-edit
        assertNull(VietTelexSlipFixer.fix("vieet", committedWord = "vieet"))
    }

    @Test
    fun combinerIntegrationHonorsSlipFixSettingToggle() {
        fun typeAndCommit(raw: String, enabled: Boolean): String {
            VietTelexSettings.current = VietTelexSettings.Values(telexSlipFix = enabled)
            val combiner = VietTelexCombiner()
            for (ch in raw) {
                combiner.processEvent(arrayListOf(), Event.createSoftwareKeypressEvent(ch.code, 0, 0, 0, false))
            }
            return combiner.commitBoundary(applySlipFix = true, isSentenceStart = true)
        }

        assertEquals("viết", typeAndCommit("vieetws", enabled = true))
        assertEquals("tự", typeAndCommit("tuej", enabled = true))
        assertEquals("sự", typeAndCommit("suej", enabled = true))
        assertEquals("biết", typeAndCommit("bietws", enabled = true))
        assertEquals("tiếng", typeAndCommit("tieengws", enabled = true))

        // When setting is OFF, raw auto-restored words remain unchanged
        assertEquals("vieetws", typeAndCommit("vieetws", enabled = false))
        assertEquals("tuej", typeAndCommit("tuej", enabled = false))
    }
}
