// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import android.content.SharedPreferences
import helium314.keyboard.event.Event
import helium314.keyboard.latin.utils.AiProofreadHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM unit tests for the 4-tier offline [VietTelexSlipFixer], offline sentence
 * [VietTelexSlipFixer.proofreadSentenceOffline] hybrid fallback, and [VietTelexSettings]
 * self-learning personal whitelist.
 */
class VietTelexSlipFixerTest {

    @Before
    fun setUp() {
        VietTelexSettings.current = VietTelexSettings.Values()
        VietTelexSettings.ignoredWords = emptySet()
    }

    @After
    fun tearDown() {
        VietTelexSettings.ignoredWords = emptySet()
    }

    // ---- Tier 1 (Cost 1): Doubled leading/trailing consonants & stray 'w' ----

    @Test
    fun tier1_doubledConsonantsAndStrayW() {
        assertEquals("trường", VietTelexSlipFixer.fix("ttrường"))
        assertEquals("cũng", VietTelexSlipFixer.fix("ccũng"))
        assertEquals("được", VietTelexSlipFixer.fix("đượcc"))
        assertEquals("không", VietTelexSlipFixer.fix("khôngg"))
        assertEquals("viết", VietTelexSlipFixer.fix("vieetws"))
        assertEquals("biết", VietTelexSlipFixer.fix("bietws"))
        assertEquals("tiếng", VietTelexSlipFixer.fix("tieengws"))
        assertEquals("diện", VietTelexSlipFixer.fix("dieenwj"))
        assertEquals("không", VietTelexSlipFixer.fix("khongwo"))
        assertEquals("Viết", VietTelexSlipFixer.fix("Vieetws", isSentenceStart = true))
        assertEquals("Trường", VietTelexSlipFixer.fix("Ttrường", isSentenceStart = true))
    }

    // ---- Tier 2 (Cost 2): Adjacent key transposition (2-thumb rhythm slip) ----

    @Test
    fun tier2_adjacentKeyTranspositions() {
        assertEquals("không", VietTelexSlipFixer.fix("kôhng"))
        assertEquals("Không", VietTelexSlipFixer.fix("Kôhng", isSentenceStart = true))
        assertEquals("người", VietTelexSlipFixer.fix("ngưiof"))
        assertEquals("tiếng", VietTelexSlipFixer.fix("tinegs"))
        assertEquals("muốn", VietTelexSlipFixer.fix("mouns"))
        assertEquals("được", VietTelexSlipFixer.fix("đợuc"))
    }

    // ---- Tier 3 (Cost 3): Delete 1 QWERTY-adjacent stray char ----

    @Test
    fun tier3_deleteQwertyAdjacentStrayChar() {
        assertEquals("không", VietTelexSlipFixer.fix("khônhg"))
        assertEquals("người", VietTelexSlipFixer.fix("ngươigf"))
        assertEquals("có", VietTelexSlipFixer.fix("cpos"))
        assertEquals("dược", VietTelexSlipFixer.fix("duocwjs"))
        assertEquals("được", VietTelexSlipFixer.fix("dduocwjs"))
        assertEquals("viết", VietTelexSlipFixer.fix("vieetsa"))
        assertEquals("học", VietTelexSlipFixer.fix("hocjk"))
        assertEquals("người", VietTelexSlipFixer.fix("nguwowifg"))
    }

    // ---- Tier 4 (Cost 4): u+e+<tone>/o+e+<tone> & QWERTY neighbor substitution ----

    @Test
    fun tier4_ueOeSlipsAndQwertyNeighborSubstitution() {
        assertEquals("tự", VietTelexSlipFixer.fix("tuej"))
        assertEquals("tứ", VietTelexSlipFixer.fix("tues"))
        assertEquals("từ", VietTelexSlipFixer.fix("tuef"))
        assertEquals("tử", VietTelexSlipFixer.fix("tuer"))
        assertEquals("sự", VietTelexSlipFixer.fix("suej"))
        assertEquals("cự", VietTelexSlipFixer.fix("cuej"))
        assertEquals("nữ", VietTelexSlipFixer.fix("nuer"))
        assertEquals("nữ", VietTelexSlipFixer.fix("nuex"))
        assertEquals("dứ", VietTelexSlipFixer.fix("dues"))
        assertEquals("chứ", VietTelexSlipFixer.fix("chues"))
        assertEquals("thự", VietTelexSlipFixer.fix("thuej"))
        assertEquals("tới", VietTelexSlipFixer.fix("toeis"))
        assertEquals("được", VietTelexSlipFixer.fix("dduoejc"))
        assertEquals("người", VietTelexSlipFixer.fix("ngyoiwf"))
        assertEquals("không", VietTelexSlipFixer.fix("khpng"))
    }

    // ---- Strict syllable validator ----

    @Test
    fun strictValidatorEnforcesStopCodaTonesAndDiphthongs() {
        assertTrue(VietTelexSlipFixer.isValidVietnameseSyllable("không"))
        assertTrue(VietTelexSlipFixer.isValidVietnameseSyllable("được"))
        assertTrue(VietTelexSlipFixer.isValidVietnameseSyllable("viết"))
        assertTrue(VietTelexSlipFixer.isValidVietnameseSyllable("quẻ"))
        assertTrue(VietTelexSlipFixer.isValidVietnameseSyllable("khỏe"))
        // Stop coda (c, ch, p, t) cannot take ngang/huyền/hỏi/ngã tones
        assertFalse(VietTelexSlipFixer.isValidVietnameseSyllable("viêt"))
        assertFalse(VietTelexSlipFixer.isValidVietnameseSyllable("hòc"))
        assertFalse(VietTelexSlipFixer.isValidVietnameseSyllable("đưởc"))
        // Open diphthongs without coda are incomplete
        assertFalse(VietTelexSlipFixer.isValidVietnameseSyllable("viê"))
        assertFalse(VietTelexSlipFixer.isValidVietnameseSyllable("ngươ"))
    }

    // ---- Protection lists: chat abbreviations, English, valid VN, proper nouns, numbers, acronyms ----

    @Test
    fun protectsChatAbbreviationsAndAcronymsAndNumbers() {
        val protectedTokens = listOf(
            "k", "ko", "kh", "dc", "đc", "đk", "dk", "ok", "oke", "oki", "uk", "uh", "uhm",
            "ntn", "tks", "cx", "cg", "bt", "nt", "đt", "dt", "sdt", "stk", "fb", "zl", "clb",
            "vl", "vcl", "vkl", "đm", "dm", "cmn", "ad", "ib", "rep", "acc", "app", "apk", "api",
            "key", "pro", "max", "air", "vip", "gym", "elo", "vnd", "usd", "usdt", "cny",
            "150k", "5.992", "APK", "VND", "USB", "HTML",
        )
        for (token in protectedTokens) {
            assertNull("Protected token '$token' must not be altered", VietTelexSlipFixer.fix(token))
        }
    }

    @Test
    fun protectsCommonEnglishWordsAndMorphology() {
        val englishWords = listOf(
            "true", "blue", "due", "clue", "glue", "fuel", "duel", "cue", "hue", "sue",
            "guest", "queue", "quiet", "quick", "quite", "text", "windows", "folder",
            "browser", "cursor", "wifi", "google", "update", "budget", "sentry",
            "case", "more", "care", "hard", "user", "iPhone", "YouTube",
            "action", "coding", "payment", "string", "block", "flash", "zoom",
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
    fun protectsMidSentenceProperNounsDoubleTapUndoAndIncompleteVieet() {
        // Mid-sentence capitalized proper nouns are protected
        assertNull(VietTelexSlipFixer.fix("Vieetsa", isSentenceStart = false))
        assertNull(VietTelexSlipFixer.fix("Kôhng", isSentenceStart = false))
        assertNull(VietTelexSlipFixer.fix("Hocjk", isSentenceStart = false))
        // Sentence-start capitalized slips are fixed preserving TitleCase
        assertEquals("Viết", VietTelexSlipFixer.fix("Vieetsa", isSentenceStart = true))
        assertEquals("Không", VietTelexSlipFixer.fix("Kôhng", isSentenceStart = true))
        // Explicit Telex double-tap undo produces shorter pure-ASCII committed text
        assertNull(VietTelexSlipFixer.fix("tuww", committedWord = "tuw"))
        assertNull(VietTelexSlipFixer.fix("ass", committedWord = "as"))
        assertNull(VietTelexSlipFixer.fix("aaa", committedWord = "aa"))
        // Auto-restored incomplete "vieet" must stay intact for re-edit
        assertNull(VietTelexSlipFixer.fix("vieet", committedWord = "vieet"))
    }

    // ---- Offline sentence proofreader (hybrid fallback for ✨ button) ----

    @Test
    fun proofreadSentenceOfflineFixesSlipsSpacingAndCapitalizationWhilePreservingNumbersAndUrls() {
        val input = "hôm nay  tôi kôhng  mouns vieetws , tổng là 5.992  đồng .  ngày mai ngưiof ấy sẽ đượcc nghỉ 150k"
        val expected = "Hôm nay tôi không muốn viết, tổng là 5.992 đồng. Ngày mai người ấy sẽ được nghỉ 150k"
        assertEquals(expected, AiProofreadHelper.proofreadSentenceOffline(input))

        // Protects URLs, emails, chat abbreviations, acronyms, emojis, and multiline structure
        val complex = "ko  đc gửi stk  qua https://aistudio.google.com/apikey  nhé !  tuej kiểm tra file APK 😊"
        val complexExpected = "Ko đc gửi stk qua https://aistudio.google.com/apikey nhé! Tự kiểm tra file APK 😊"
        assertEquals(complexExpected, VietTelexSlipFixer.proofreadSentenceOffline(complex))
    }

    // ---- Self-learning personal whitelist (>= 2 undos) ----

    @Test
    fun selfLearningWhitelistLearnsAfterTwoUndosAndCanBeManaged() {
        val prefs = InMemorySharedPreferences()

        // Before learning: "kôhng" is fixed to "không"
        assertEquals("không", VietTelexSlipFixer.fix("kôhng"))

        // 1st undo: count = 1 -> NOT yet learned
        assertFalse(VietTelexSettings.recordSlipUndo(prefs, "kôhng"))
        assertFalse(VietTelexSettings.isWordIgnored("kôhng"))
        assertEquals("không", VietTelexSlipFixer.fix("kôhng"))

        // 2nd undo: count = 2 -> LEARNED into personal whitelist
        assertTrue(VietTelexSettings.recordSlipUndo(prefs, "Kôhng"))
        assertTrue(VietTelexSettings.isWordIgnored("kôhng"))
        assertEquals(listOf("kôhng"), VietTelexSettings.getIgnoredWordsSorted(prefs))

        // Both single-word fixer and offline sentence proofreader now skip "kôhng"
        assertNull(VietTelexSlipFixer.fix("kôhng"))
        assertEquals(
            "Tôi kôhng viết",
            VietTelexSlipFixer.proofreadSentenceOffline("tôi kôhng vieetws")
        )

        // Removing the word re-enables fixing
        VietTelexSettings.removeIgnoredWord(prefs, "kôhng")
        assertFalse(VietTelexSettings.isWordIgnored("kôhng"))
        assertEquals("không", VietTelexSlipFixer.fix("kôhng"))

        // Clear all resets everything
        VietTelexSettings.recordSlipUndo(prefs, "tuej")
        assertTrue(VietTelexSettings.recordSlipUndo(prefs, "tuej"))
        assertTrue(VietTelexSettings.isWordIgnored("tuej"))
        VietTelexSettings.clearIgnoredWords(prefs)
        assertTrue(VietTelexSettings.getIgnoredWordsSorted(prefs).isEmpty())
        assertEquals("tự", VietTelexSlipFixer.fix("tuej"))
    }

    // ---- Combiner integration & slip-fix record ----

    @Test
    fun combinerIntegrationHonorsSlipFixToggleAndRecordsLastSlipFix() {
        fun typeAndCommit(raw: String, enabled: Boolean): Pair<String, VietTelexCombiner.SlipFixRecord?> {
            VietTelexSettings.current = VietTelexSettings.Values(telexSlipFix = enabled)
            val combiner = VietTelexCombiner()
            for (ch in raw) {
                combiner.processEvent(arrayListOf(), Event.createSoftwareKeypressEvent(ch.code, 0, 0, 0, false))
            }
            val result = combiner.commitBoundary(applySlipFix = true, isSentenceStart = true)
            return result to combiner.lastSlipFix
        }

        val (fixed1, rec1) = typeAndCommit("vieetws", enabled = true)
        assertEquals("viết", fixed1)
        assertNotNull(rec1)
        assertEquals("viết", rec1?.fixedWord)

        assertEquals("tự", typeAndCommit("tuej", enabled = true).first)
        assertEquals("sự", typeAndCommit("suej", enabled = true).first)
        assertEquals("biết", typeAndCommit("bietws", enabled = true).first)
        assertEquals("tiếng", typeAndCommit("tieengws", enabled = true).first)
        assertEquals("không", typeAndCommit("khpng", enabled = true).first)
        assertEquals("người", typeAndCommit("ngyoiwf", enabled = true).first)

        // When setting is OFF, raw auto-restored words remain unchanged and no slip record is stored
        val (offResult, offRec) = typeAndCommit("vieetws", enabled = false)
        assertEquals("vieetws", offResult)
        assertNull(offRec)
    }

    /** Lightweight pure-JVM SharedPreferences stub for fast whitelist tests without Robolectric. */
    private class InMemorySharedPreferences : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.let { LinkedHashSet(it) } ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private val removals = LinkedHashSet<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = value }
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = values?.let { LinkedHashSet(it) } }
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = value }
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = value }
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = value }
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) { removals.remove(key); pending[key] = value }
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) { pending.remove(key); removals.add(key) }
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) data.clear()
                for (k in removals) data.remove(k)
                data.putAll(pending)
            }
        }
    }
}
