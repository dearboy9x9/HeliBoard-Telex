// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import android.content.Context
import com.viettelex.keyboard.AdjacentKeyFixer
import com.viettelex.keyboard.KeyboardData
import com.viettelex.keyboard.ReEdit
import com.viettelex.keyboard.VNSuggest
import helium314.keyboard.event.Event
import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.inputlogic.SpaceState
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.prefs
import java.util.Locale

/**
 * Every place where HeliBoard code calls into Vietnamese Telex goes through this object, so the
 * upstream files only carry one-line hook calls. Keep the logic here, not in the upstream files.
 */
object VietTelexHooks {
    const val COMBINING_SPEC = "viet_telex"

    // ---- LatinIME ----

    /** Called from LatinIME.onCreate: lexicon asset access and preference snapshot. */
    @JvmStatic
    fun onCreate(context: Context) {
        val assets = context.applicationContext.assets
        KeyboardData.install { name -> runCatching { assets.open(name) }.getOrNull() }
        VietTelexSettings.install(context)
    }

    // ---- InputLogic ----

    /** Vietnamese subtypes without explicit combining rules use the Telex combiner. */
    @JvmStatic
    fun combiningSpecFor(combiningSpec: String?, settingsValues: SettingsValues?): String? =
        if (combiningSpec.isNullOrEmpty() && settingsValues != null && settingsValues.mLocale.language == "vi")
            COMBINING_SPEC
        else combiningSpec

    /** [beforeCodeInput] result: nothing for InputLogic to do. */
    const val ACTION_NONE = 0
    /** [beforeCodeInput] result: unlearn the composing word and reset the entire input state. */
    const val ACTION_UNLEARN_AND_RESET = 1
    /** [beforeCodeInput] result: commit the composing word without separator. */
    const val ACTION_COMMIT_TYPED = 2
    /** [beforeCodeInput] result: reset the entire input state, keeping the composing word in the text. */
    const val ACTION_RESET = 3

    data class SlipUndoResult(val undone: Boolean, val newlyLearnedWord: String?)

    /**
     * Runs at the start of InputLogic.onCodeInput (inside the batch edit). Finishes a word picked
     * from the suggestion strip when typing continues after it, and re-seeds the word before the
     * cursor when a tone/horn key follows a finished word ("Sửa dấu từ đã gõ").
     * Returns one of the ACTION_ constants for things only InputLogic can do.
     */
    @JvmStatic
    fun beforeCodeInput(
        wordComposer: WordComposer, connection: RichInputConnection, spaceState: Int,
        settingsValues: SettingsValues, event: Event
    ): Int {
        if (!wordComposer.hasVietTelexCombiner()) return ACTION_NONE
        if (event.keyCode != helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.DELETE) {
            wordComposer.vietTelexCombiner?.pendingSlipUndo = null
        }
        if (SpaceState.PHANTOM == spaceState && wordComposer.isComposingWord
            && !event.isFunctionalKeyEvent && event.codePoint >= 0
            && !settingsValues.isWordSeparator(event.codePoint)
        ) {
            return if (wordComposer.isCursorFrontOrMiddleOfComposingWord) ACTION_UNLEARN_AND_RESET
            else ACTION_COMMIT_TYPED
        }
        // A letter typed at the front or in the middle of the composing word, e.g. after the app
        // emptied the field while a word was being composed (search box "X"). InputLogic resets in
        // handleNonSeparatorEvent, but only after the combiner has already passed the key through
        // raw; reset first (same rules as handleNonSeparatorEvent) so the combiner starts clean.
        if (wordComposer.isComposingWord && wordComposer.isCursorFrontOrMiddleOfComposingWord
            && !event.isFunctionalKeyEvent && event.codePoint > 0
            && !settingsValues.isWordSeparator(event.codePoint)
        ) {
            return if (wordComposer.isCursorInFrontOfComposingWord) ACTION_RESET else ACTION_UNLEARN_AND_RESET
        }
        if (!wordComposer.isComposingWord && (VietTelexSettings.current?.reEditWords ?: true)
            && !event.isFunctionalKeyEvent && event.codePoint > 0 && event.codePoint < 128
            && !connection.hasSelection()
        ) {
            val ch = event.codePoint.toChar()
            if (!ReEdit.isTransformKey(ch, false)) return ACTION_NONE
            val before = connection.getTextBeforeCursor(64, 0) ?: return ACTION_NONE
            val after = connection.getTextAfterCursor(2, 0)
            if (!ReEdit.atWordEnd(after?.toString() ?: "")) return ACTION_NONE
            val trailing = ReEdit.trailingWord(before.toString()) ?: return ACTION_NONE
            val vt = wordComposer.vietTelexCombiner ?: return ACTION_NONE
            if (vt.canSeedAndTransform(trailing, ch)) {
                connection.deleteTextBeforeCursor(trailing.length)
                wordComposer.reset()
                if (vt.seedForTransform(trailing)) wordComposer.syncVietTelexState(true, true)
            }
        }
        return ACTION_NONE
    }

    /**
     * After a backspace when suggestions are not looked up: re-open the word that was just
     * committed so tones can be changed. Deletes it from the field and returns the text that
     * InputLogic must set as composing text, or null.
     */
    @JvmStatic
    fun reopenAfterDelete(wordComposer: WordComposer, connection: RichInputConnection): String? {
        if (!wordComposer.hasVietTelexCombiner() || !(VietTelexSettings.current?.reEditWords ?: true)
            || connection.hasSelection()
        ) return null
        val before = connection.getTextBeforeCursor(64, 0) ?: return null
        val vt = wordComposer.vietTelexCombiner ?: return null
        if (!vt.engine.canReopenLastCommit) return null
        val reopened = vt.engine.reopenLastCommit()
        if (reopened == null || !before.toString().endsWith(reopened)) {
            vt.engine.reset()
            return null
        }
        wordComposer.syncVietTelexState(true, true)
        connection.deleteTextBeforeCursor(reopened.length)
        return reopened
    }

    /** Applies auto-restore and optional offline Telex slip recovery right before commit at a boundary. */
    @JvmStatic
    @JvmOverloads
    fun finishBoundary(
        wordComposer: WordComposer,
        connection: RichInputConnection? = null,
        settingsValues: SettingsValues? = null,
        allowSlipFix: Boolean = false,
    ) {
        val vt = wordComposer.vietTelexCombiner ?: return
        if (!wordComposer.isComposingWord || wordComposer.isBatchMode) return
        val canSlipFix = allowSlipFix && isEligibleForSlipFix(settingsValues)
        val isSentenceStart = if (canSlipFix) detectSentenceStart(wordComposer, connection) else true
        vt.commitBoundary(applySlipFix = canSlipFix, isSentenceStart = isSentenceStart)
        wordComposer.syncVietTelexState(true, false)
        wordComposer.setAutoCorrection(null)
    }

    /**
     * Promotes the just-applied slip fix into a one-shot pending undo state when committed by Space.
     * Any other separator clears the pending undo state.
     */
    @JvmStatic
    fun recordSlipFixAfterSeparator(wordComposer: WordComposer, codePoint: Int) {
        val vt = wordComposer.vietTelexCombiner ?: return
        val record = vt.lastSlipFix
        vt.lastSlipFix = null
        if (record != null && codePoint == helium314.keyboard.latin.common.Constants.CODE_SPACE) {
            vt.pendingSlipUndo = VietTelexCombiner.PendingSlipUndo(
                originalWord = record.originalWord,
                fixedWord = record.fixedWord,
                separator = " ",
            )
        } else {
            vt.pendingSlipUndo = null
        }
    }

    /** Clears any pending 1-backspace slip undo state. */
    @JvmStatic
    fun clearPendingSlipUndo(wordComposer: WordComposer) {
        val vt = wordComposer.vietTelexCombiner ?: return
        vt.pendingSlipUndo = null
        vt.lastSlipFix = null
    }

    /**
     * iOS-style 1-Backspace instant undo for the most recent offline slip fix.
     *
     * When the cursor is immediately after `fixedWord + " "`, deletes that span and restores
     * `originalWord`, clears the pending undo state (so a 2nd Backspace deletes characters normally),
     * and records the undo towards the personal self-learning whitelist (threshold >= 2).
     */
    @JvmStatic
    fun tryUndoSlipFixOnBackspace(
        wordComposer: WordComposer,
        connection: RichInputConnection,
        context: Context,
    ): SlipUndoResult? {
        val vt = wordComposer.vietTelexCombiner ?: return null
        val pending = vt.pendingSlipUndo ?: return null
        vt.pendingSlipUndo = null
        vt.lastSlipFix = null
        if (connection.hasSelection()) return null
        val expected = pending.fixedWord + pending.separator
        val before = connection.getTextBeforeCursor(expected.length, 0)?.toString() ?: return null
        if (before != expected) return null

        connection.deleteTextBeforeCursor(expected.length)
        connection.commitText(pending.originalWord, 1)
        val newlyLearned = VietTelexSettings.recordSlipUndo(
            context.prefs(),
            pending.originalWord,
        )
        return SlipUndoResult(
            undone = true,
            newlyLearnedWord = if (newlyLearned) pending.originalWord else null,
        )
    }

    private fun isEligibleForSlipFix(settingsValues: SettingsValues?): Boolean {
        if (settingsValues == null) return true
        if (settingsValues.mLocale.language != "vi") return false
        val attrs = settingsValues.mInputAttributes
        if (attrs.mIsPasswordField || attrs.isTypeNull()) return false
        if (helium314.keyboard.latin.utils.InputTypeUtils.isUriOrEmailType(attrs.mInputType)) return false
        return true
    }

    private fun detectSentenceStart(wordComposer: WordComposer, connection: RichInputConnection?): Boolean {
        if (connection == null) return true
        val typedLen = wordComposer.typedWord?.length ?: 0
        val before = connection.getTextBeforeCursor(typedLen + 8, 0)?.toString() ?: return true
        val prefix = if (typedLen > 0 && before.length >= typedLen) {
            before.substring(0, before.length - typedLen)
        } else {
            before
        }
        val trimmed = prefix.trimEnd(' ', '\t')
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        return last == '\n' || last == '\r' || last == '.' || last == '!' || last == '?' || last == ':' || last == '…'
    }

    /** A separator was committed; may apply a retroactive English correction to previous words. */
    @JvmStatic
    fun noteBoundaryCharacter(wordComposer: WordComposer, codePoint: Int, connection: RichInputConnection) {
        if (codePoint < 0 || codePoint > 0xFFFF) return
        wordComposer.vietTelexCombiner?.noteBoundaryCharacter(codePoint.toChar(), connection)
    }

    /** Input restarted or the cursor moved: forget cross-word context. */
    @JvmStatic
    fun resetContext(wordComposer: WordComposer) {
        val vt = wordComposer.vietTelexCombiner ?: return
        vt.resetContext()
        wordComposer.syncVietTelexState(false, false)
    }

    // ---- Suggest ----

    /** Adds Vietnamese completions and slip corrections to [suggestionsContainer]. */
    @JvmStatic
    fun addSuggestions(
        wordComposer: WordComposer, typedWordString: String,
        suggestionsContainer: ArrayList<SuggestedWordInfo>, currentLocale: Locale
    ) {
        if (!wordComposer.isComposingWord) return
        if (currentLocale.language != "vi" && wordComposer.vietTelexRawKeystrokes == null) return
        val raw = wordComposer.vietTelexRawKeystrokes ?: typedWordString
        if (raw.isEmpty() || typedWordString.isEmpty()) return

        val pool = VNSuggest.matches(typedWordString, poolLimit = 24, excluding = typedWordString.lowercase())
        val autoFixAdjacent = VietTelexSettings.current?.autoFixAdjacent != false
        val fix = if (autoFixAdjacent && pool.isEmpty() && raw.length >= 2) {
            AdjacentKeyFixer.lexiconCorrection(raw, { VietTelexCombiner.composeTrial(it) }, false)
        } else null
        val slip = if (autoFixAdjacent && fix == null && raw.length >= 2) {
            AdjacentKeyFixer.lexiconToneSlip(raw, { VietTelexCombiner.composeTrial(it) }, false)
        } else null

        // follow the case of what is being typed: "Viê" → "Việt", "VIÊ" → "VIỆT"
        val capitalizeFirst = typedWordString.firstOrNull()?.isUpperCase() == true
        val allCaps = typedWordString.codePointCount(0, typedWordString.length) > 1
            && typedWordString.any { it.isLetter() } && typedWordString.none { it.isLowerCase() }
        fun applyCase(word: String): String = when {
            word.isEmpty() -> word
            allCaps -> word.uppercase(currentLocale)
            capitalizeFirst -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
        fun info(word: String, score: Int) = SuggestedWordInfo(
            word, "", score, SuggestedWordInfo.KIND_CORRECTION, Dictionary.DICTIONARY_USER_TYPED,
            SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE
        )

        val typedLower = typedWordString.lowercase()
        val placed = HashSet<String>()
        var insertPos = 0
        // Puts [word] at [insertPos]. A copy the main dictionary already suggested is moved here
        // instead of being kept further down: the dictionary often already has the most frequent
        // completions ("không" for "khôn"), and skipping them pushed them off the strip.
        fun place(word: String, score: Int): Boolean {
            val formatted = applyCase(word)
            val lower = formatted.lowercase()
            if (lower == typedLower || !placed.add(lower)) return false
            // only entries after insertPos can match: earlier ones are words placed here before
            suggestionsContainer.removeAll { it.word.lowercase() == lower }
            suggestionsContainer.add(insertPos++, info(formatted, score))
            return true
        }

        if (fix != null) place(fix, SuggestedWordInfo.MAX_SCORE - 1)

        var score = SuggestedWordInfo.MAX_SCORE - 10
        for (candidate in pool.take(5)) {
            if (place(candidate.word, score)) score--
        }

        if (slip != null) place(slip, score)
    }
}
