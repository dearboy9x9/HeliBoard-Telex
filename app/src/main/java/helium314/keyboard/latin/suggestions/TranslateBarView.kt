// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.TranslateHelper
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.latin.utils.prefs
import java.util.concurrent.atomic.AtomicLong

/**
 * Compact Gboard-style inline translation bar positioned directly above the suggestion strip.
 * Keeps Telex composition and Voice input 100% intact while open.
 */
class TranslateBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    interface Listener {
        fun getTextBeforeCursorForTranslate(maxChars: Int): CharSequence?
        fun applyTranslation(originalText: String?, translatedText: String, replaceOriginal: Boolean)
        fun onTranslateBarClosed()
    }

    private var listener: Listener? = null
    private var languagePair: TranslateHelper.LanguagePair = TranslateHelper.loadLanguagePair(context.prefs())
    private var currentColors: Colors? = null

    private var latestSourceText: String? = null
    private var latestTranslatedText: String? = null
    private var isFromClipboard: Boolean = false
    private var lastClipboardSourceText: String? = null
    private var lastAppliedTranslation: String? = null

    private val requestCounter = AtomicLong(0L)
    private val debounceHandler = Handler(Looper.getMainLooper())
    private val debounceRunnable = Runnable { performLiveTranslate() }

    private val sourceBtn: TextView
    private val swapBtn: TextView
    private val targetBtn: TextView
    private val clipboardBtn: TextView
    private val closeBtn: TextView
    private val previewContainer: LinearLayout
    private val previewText: TextView
    private val applyBtn: TextView

    init {
        orientation = VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
        val padH = 8.dpToPx(resources)
        val padV = 5.dpToPx(resources)
        setPadding(padH, padV, padH, padV)

        LayoutInflater.from(context).inflate(R.layout.translate_bar, this, true)

        sourceBtn = findViewById(R.id.translate_source_btn)
        swapBtn = findViewById(R.id.translate_swap_btn)
        targetBtn = findViewById(R.id.translate_target_btn)
        clipboardBtn = findViewById(R.id.translate_clipboard_btn)
        closeBtn = findViewById(R.id.translate_close_btn)
        previewContainer = findViewById(R.id.translate_preview_container)
        previewText = findViewById(R.id.translate_preview_text)
        applyBtn = findViewById(R.id.translate_apply_btn)

        updateLanguageButtons()
        Settings.getValues()?.mColors?.let { applyTheme(it) }

        sourceBtn.setOnClickListener {
            languagePair = TranslateHelper.cycleSource(languagePair)
            TranslateHelper.saveLanguagePair(context.prefs(), languagePair)
            updateLanguageButtons()
            retranslateAfterLanguageChange()
        }

        targetBtn.setOnClickListener {
            languagePair = TranslateHelper.cycleTarget(languagePair)
            TranslateHelper.saveLanguagePair(context.prefs(), languagePair)
            updateLanguageButtons()
            retranslateAfterLanguageChange()
        }

        swapBtn.setOnClickListener {
            languagePair = TranslateHelper.swap(languagePair)
            TranslateHelper.saveLanguagePair(context.prefs(), languagePair)
            updateLanguageButtons()
            retranslateAfterLanguageChange()
        }

        clipboardBtn.setOnClickListener {
            translateFromClipboard()
        }

        closeBtn.setOnClickListener {
            hide()
            listener?.onTranslateBarClosed()
        }

        val applyClick = OnClickListener {
            val translated = latestTranslatedText
            if (!translated.isNullOrEmpty()) {
                val replaceOriginal = !isFromClipboard
                val original = if (replaceOriginal) latestSourceText else null
                lastAppliedTranslation = translated
                listener?.applyTranslation(original, translated, replaceOriginal)
                clearPreview()
            }
        }
        previewContainer.setOnClickListener(applyClick)
        applyBtn.setOnClickListener(applyClick)
    }

    fun setListener(newListener: Listener?) {
        listener = newListener
    }

    fun isTranslateVisible(): Boolean = visibility == View.VISIBLE

    fun applyTheme(colors: Colors) {
        currentColors = colors
        val bgColor = colors.get(ColorType.MAIN_BACKGROUND)
        val keyBgColor = colors.get(ColorType.KEY_BACKGROUND)
        val funcBgColor = colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND)
        val accentColor = colors.get(ColorType.ACTION_KEY_BACKGROUND)
        val textColor = colors.get(ColorType.KEY_TEXT)
        val hintColor = colors.get(ColorType.KEY_HINT_TEXT)
        val actionTextColor = colors.get(ColorType.ACTION_KEY_ICON)

        setBackgroundColor(bgColor)

        val pillRadius = 8.dpToPx(resources).toFloat()
        val cardRadius = 10.dpToPx(resources).toFloat()

        sourceBtn.background = roundedRect(keyBgColor, pillRadius)
        sourceBtn.setTextColor(textColor)

        targetBtn.background = roundedRect(keyBgColor, pillRadius)
        targetBtn.setTextColor(textColor)

        swapBtn.setTextColor(accentColor)

        clipboardBtn.background = roundedRect(funcBgColor, pillRadius)
        clipboardBtn.setTextColor(textColor)

        closeBtn.setTextColor(textColor)

        previewContainer.background = roundedRect(keyBgColor, cardRadius)
        previewText.setTextColor(if (latestTranslatedText != null) textColor else hintColor)

        applyBtn.background = roundedRect(accentColor, pillRadius)
        applyBtn.setTextColor(actionTextColor)
    }

    fun show(colors: Colors?) {
        languagePair = TranslateHelper.loadLanguagePair(context.prefs())
        updateLanguageButtons()
        if (colors != null) applyTheme(colors)
        lastAppliedTranslation = null
        visibility = View.VISIBLE
        clearPreview()
        scheduleLiveTranslate(immediate = true)
    }

    fun hide() {
        cancelPending()
        clearPreview()
        visibility = View.GONE
    }

    fun cancelPending() {
        debounceHandler.removeCallbacks(debounceRunnable)
        requestCounter.incrementAndGet()
    }

    /** Called when user types a character, deletes, or picks a suggestion. */
    fun onUserInputChanged() {
        if (!isTranslateVisible()) return
        lastAppliedTranslation = null
        isFromClipboard = false
        lastClipboardSourceText = null
        scheduleLiveTranslate(immediate = false)
    }

    /** Called on selection updates (e.g. Voice input committing text or cursor movement). */
    fun onSelectionOrVoiceUpdated() {
        if (!isTranslateVisible()) return
        if (isFromClipboard) return
        scheduleLiveTranslate(immediate = false)
    }

    fun scheduleLiveTranslate(immediate: Boolean) {
        if (!isTranslateVisible()) return
        debounceHandler.removeCallbacks(debounceRunnable)
        if (immediate) {
            debounceHandler.post(debounceRunnable)
        } else {
            debounceHandler.postDelayed(debounceRunnable, DEBOUNCE_DELAY_MS)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelPending()
    }

    private fun updateLanguageButtons() {
        sourceBtn.text = "${languagePair.source.displayName} ▾"
        targetBtn.text = "${languagePair.target.displayName} ▾"
    }

    private fun retranslateAfterLanguageChange() {
        lastAppliedTranslation = null
        if (isFromClipboard && !lastClipboardSourceText.isNullOrBlank()) {
            requestTranslation(
                sourceTextToReplace = null,
                textToTranslate = lastClipboardSourceText!!,
                sourceCode = TranslateHelper.AUTO_DETECT_CODE,
                targetCode = languagePair.target.code,
                fromClipboard = true
            )
        } else {
            scheduleLiveTranslate(immediate = true)
        }
    }

    private fun performLiveTranslate() {
        if (!isTranslateVisible()) return
        val rawBefore = listener?.getTextBeforeCursorForTranslate(MAX_LOOKBACK_CHARS)?.toString()
        if (rawBefore.isNullOrEmpty()) {
            clearPreview()
            return
        }

        // Focus on the current paragraph/sentence being typed (after last newline)
        val currentLine = rawBefore
            .substringAfterLast('\n')
            .substringAfterLast('\r')
            .trimStart()

        if (currentLine.isBlank()) {
            clearPreview()
            return
        }

        val trimmed = currentLine.trim()
        if (lastAppliedTranslation != null && trimmed == lastAppliedTranslation) {
            return
        }

        isFromClipboard = false
        lastClipboardSourceText = null
        requestTranslation(
            sourceTextToReplace = currentLine,
            textToTranslate = trimmed,
            sourceCode = languagePair.source.code,
            targetCode = languagePair.target.code,
            fromClipboard = false
        )
    }

    private fun translateFromClipboard() {
        if (!isTranslateVisible()) return
        debounceHandler.removeCallbacks(debounceRunnable)
        lastAppliedTranslation = null

        val clipText = try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
            } else null
        } catch (_: Throwable) {
            null
        }

        if (clipText.isNullOrEmpty()) {
            latestSourceText = null
            latestTranslatedText = null
            isFromClipboard = true
            lastClipboardSourceText = null
            showStatusText(context.getString(R.string.translate_clipboard_empty))
            return
        }

        val snippet = if (clipText.length > MAX_LOOKBACK_CHARS) {
            clipText.substring(0, MAX_LOOKBACK_CHARS)
        } else {
            clipText
        }
        isFromClipboard = true
        lastClipboardSourceText = snippet
        requestTranslation(
            sourceTextToReplace = null,
            textToTranslate = snippet,
            sourceCode = TranslateHelper.AUTO_DETECT_CODE,
            targetCode = languagePair.target.code,
            fromClipboard = true
        )
    }

    private fun requestTranslation(
        sourceTextToReplace: String?,
        textToTranslate: String,
        sourceCode: String,
        targetCode: String,
        fromClipboard: Boolean
    ) {
        val reqId = requestCounter.incrementAndGet()
        latestSourceText = sourceTextToReplace
        latestTranslatedText = null
        showStatusText(context.getString(R.string.translate_loading))

        TranslateHelper.translateAsync(textToTranslate, sourceCode, targetCode) { result ->
            if (!isTranslateVisible() || reqId != requestCounter.get()) return@translateAsync
            when (result) {
                is TranslateHelper.TranslateResult.Success -> {
                    val out = result.translatedText
                    if (out.isBlank()) {
                        clearPreview()
                    } else {
                        latestSourceText = sourceTextToReplace
                        latestTranslatedText = out
                        isFromClipboard = fromClipboard
                        previewText.text = out
                        currentColors?.let { previewText.setTextColor(it.get(ColorType.KEY_TEXT)) }
                        applyBtn.text = context.getString(
                            if (fromClipboard) R.string.translate_apply_insert else R.string.translate_apply_replace
                        )
                        applyBtn.visibility = View.VISIBLE
                    }
                }
                is TranslateHelper.TranslateResult.Error -> {
                    latestTranslatedText = null
                    showStatusText(result.message)
                }
            }
        }
    }

    private fun showStatusText(message: String) {
        previewText.text = message
        currentColors?.let { previewText.setTextColor(it.get(ColorType.KEY_HINT_TEXT)) }
        applyBtn.visibility = View.GONE
    }

    private fun clearPreview() {
        latestSourceText = null
        latestTranslatedText = null
        previewText.text = context.getString(R.string.translate_hint)
        currentColors?.let { previewText.setTextColor(it.get(ColorType.KEY_HINT_TEXT)) }
        applyBtn.visibility = View.GONE
    }

    private fun roundedRect(color: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(color)
        }

    companion object {
        private const val DEBOUNCE_DELAY_MS = 600L
        private const val MAX_LOOKBACK_CHARS = 500
    }
}
