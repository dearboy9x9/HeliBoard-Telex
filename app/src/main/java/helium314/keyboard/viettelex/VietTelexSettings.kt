// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import android.content.Context
import android.content.SharedPreferences
import helium314.keyboard.latin.utils.prefs

/**
 * Vietnamese Telex preferences, kept outside HeliBoard's Settings/SettingsValues/Defaults so the
 * upstream files stay untouched. [current] is null until [install] runs (e.g. in JVM unit tests);
 * callers treat null exactly like the former "no SettingsValues" case.
 */
object VietTelexSettings {
    const val PREF_FREE_MARKING = "vn_free_marking"
    const val PREF_SIMPLE_TELEX = "vn_simple_telex"
    const val PREF_CONTEXTUAL_ENGLISH = "vn_contextual_english"
    const val PREF_AUTO_FIX_ADJACENT = "vn_auto_fix_adjacent"
    const val PREF_AUTO_RESTORE = "vn_auto_restore"
    const val PREF_LIVE_SPELL_CHECK = "vn_live_spell_check"
    const val PREF_RE_EDIT_WORDS = "vn_re_edit_words"
    const val PREF_VIET_TELEX_SLIP_FIX = "vn_telex_slip_fix"
    const val PREF_VIET_SLIP_UNDO_COUNTS = "vn_slip_undo_counts"
    const val PREF_VIET_SLIP_IGNORED_WORDS = "vn_slip_ignored_words"

    /** Number of 1-backspace undos before a word is automatically added to the personal whitelist. */
    const val SLIP_LEARN_UNDO_THRESHOLD = 2

    /** Display order in the settings UI. */
    val ALL_KEYS = listOf(
        PREF_FREE_MARKING, PREF_SIMPLE_TELEX, PREF_CONTEXTUAL_ENGLISH, PREF_AUTO_FIX_ADJACENT,
        PREF_VIET_TELEX_SLIP_FIX, PREF_VIET_SLIP_IGNORED_WORDS, PREF_AUTO_RESTORE,
        PREF_LIVE_SPELL_CHECK, PREF_RE_EDIT_WORDS,
    )

    private val BOOLEAN_KEYS = setOf(
        PREF_FREE_MARKING, PREF_SIMPLE_TELEX, PREF_CONTEXTUAL_ENGLISH, PREF_AUTO_FIX_ADJACENT,
        PREF_VIET_TELEX_SLIP_FIX, PREF_AUTO_RESTORE, PREF_LIVE_SPELL_CHECK, PREF_RE_EDIT_WORDS,
    )

    /** All options default to on. */
    const val DEFAULT = true

    class Values(
        val freeMarking: Boolean = DEFAULT,
        val simpleTelex: Boolean = DEFAULT,
        val contextualEnglish: Boolean = DEFAULT,
        val autoFixAdjacent: Boolean = DEFAULT,
        val telexSlipFix: Boolean = DEFAULT,
        val autoRestore: Boolean = DEFAULT,
        val liveSpellCheck: Boolean = DEFAULT,
        val reEditWords: Boolean = DEFAULT,
    ) {
        constructor(prefs: SharedPreferences) : this(
            freeMarking = prefs.getBoolean(PREF_FREE_MARKING, DEFAULT),
            simpleTelex = prefs.getBoolean(PREF_SIMPLE_TELEX, DEFAULT),
            contextualEnglish = prefs.getBoolean(PREF_CONTEXTUAL_ENGLISH, DEFAULT),
            autoFixAdjacent = prefs.getBoolean(PREF_AUTO_FIX_ADJACENT, DEFAULT),
            telexSlipFix = prefs.getBoolean(PREF_VIET_TELEX_SLIP_FIX, DEFAULT),
            autoRestore = prefs.getBoolean(PREF_AUTO_RESTORE, DEFAULT),
            liveSpellCheck = prefs.getBoolean(PREF_LIVE_SPELL_CHECK, DEFAULT),
            reEditWords = prefs.getBoolean(PREF_RE_EDIT_WORDS, DEFAULT),
        )
    }

    @Volatile
    @JvmStatic
    var current: Values? = null
        internal set // tests reset it

    @Volatile
    @JvmStatic
    var ignoredWords: Set<String> = emptySet()
        internal set

    // SharedPreferences keeps listeners in a weak map, so hold a strong reference here.
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    @JvmStatic
    fun install(context: Context) {
        val prefs = context.prefs()
        current = Values(prefs)
        ignoredWords = readIgnoredWords(prefs)
        if (listener == null) {
            val l = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                if (key == null || key in BOOLEAN_KEYS) current = Values(sp)
                if (key == null || key == PREF_VIET_SLIP_IGNORED_WORDS) ignoredWords = readIgnoredWords(sp)
            }
            listener = l
            prefs.registerOnSharedPreferenceChangeListener(l)
        }
    }

    @JvmStatic
    fun isWordIgnored(word: String): Boolean {
        val norm = normalizeWord(word)
        return norm.isNotEmpty() && norm in ignoredWords
    }

    @JvmStatic
    fun readIgnoredWords(prefs: SharedPreferences): Set<String> {
        val raw = prefs.getStringSet(PREF_VIET_SLIP_IGNORED_WORDS, null) ?: return emptySet()
        return raw.asSequence()
            .map { normalizeWord(it) }
            .filter { it.isNotEmpty() }
            .toCollection(LinkedHashSet())
    }

    @JvmStatic
    fun getIgnoredWordsSorted(prefs: SharedPreferences): List<String> =
        readIgnoredWords(prefs).sorted()

    /**
     * Records a 1-backspace undo for [originalWord].
     * Once the undo count reaches [SLIP_LEARN_UNDO_THRESHOLD] (2), adds the normalized word to
     * [PREF_VIET_SLIP_IGNORED_WORDS] and returns `true` (newly learned).
     */
    @JvmStatic
    fun recordSlipUndo(prefs: SharedPreferences, originalWord: String): Boolean {
        val norm = normalizeWord(originalWord)
        if (norm.isEmpty()) return false

        val existingIgnored = readIgnoredWords(prefs)
        if (norm in existingIgnored) {
            ignoredWords = existingIgnored
            return false
        }

        val counts = parseUndoCounts(prefs.getString(PREF_VIET_SLIP_UNDO_COUNTS, null))
        val newCount = (counts[norm] ?: 0) + 1
        counts[norm] = newCount

        val newlyLearned = newCount >= SLIP_LEARN_UNDO_THRESHOLD
        val editor = prefs.edit()
        if (newlyLearned) {
            counts.remove(norm)
            val updatedIgnored = LinkedHashSet(existingIgnored)
            updatedIgnored.add(norm)
            editor.putStringSet(PREF_VIET_SLIP_IGNORED_WORDS, updatedIgnored)
            ignoredWords = updatedIgnored
        }
        editor.putString(PREF_VIET_SLIP_UNDO_COUNTS, encodeUndoCounts(counts))
        editor.apply()
        return newlyLearned
    }

    @JvmStatic
    fun removeIgnoredWord(prefs: SharedPreferences, word: String) {
        val norm = normalizeWord(word)
        if (norm.isEmpty()) return
        val updatedIgnored = LinkedHashSet(readIgnoredWords(prefs))
        updatedIgnored.remove(norm)
        val counts = parseUndoCounts(prefs.getString(PREF_VIET_SLIP_UNDO_COUNTS, null))
        counts.remove(norm)
        prefs.edit()
            .putStringSet(PREF_VIET_SLIP_IGNORED_WORDS, updatedIgnored)
            .putString(PREF_VIET_SLIP_UNDO_COUNTS, encodeUndoCounts(counts))
            .apply()
        ignoredWords = updatedIgnored
    }

    @JvmStatic
    fun clearIgnoredWords(prefs: SharedPreferences) {
        prefs.edit()
            .remove(PREF_VIET_SLIP_IGNORED_WORDS)
            .remove(PREF_VIET_SLIP_UNDO_COUNTS)
            .apply()
        ignoredWords = emptySet()
    }

    internal fun parseUndoCounts(raw: String?): MutableMap<String, Int> {
        val out = LinkedHashMap<String, Int>()
        if (raw.isNullOrBlank()) return out
        for (line in raw.split('\n')) {
            val eq = line.lastIndexOf('=')
            if (eq <= 0 || eq >= line.length - 1) continue
            val word = normalizeWord(line.substring(0, eq))
            val count = line.substring(eq + 1).toIntOrNull() ?: continue
            if (word.isNotEmpty() && count > 0) out[word] = count
        }
        return out
    }

    internal fun encodeUndoCounts(counts: Map<String, Int>): String =
        counts.entries
            .filter { it.key.isNotEmpty() && it.value > 0 }
            .joinToString("\n") { "${it.key}=${it.value}" }

    private fun normalizeWord(word: String): String =
        word.trim().lowercase()
}
