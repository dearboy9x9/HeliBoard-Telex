// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

import com.viettelex.keyboard.AdjacentKeyFixer
import com.viettelex.keyboard.VNSuggest
import com.viettelex.telexcore.SyllableValidator
import java.text.Normalizer

/**
 * Offline Vietnamese Telex key-slip recovery layer (runs on word boundary: Space / punctuation).
 *
 * Only activates when the committed word is NOT already a valid Vietnamese syllable, is NOT a
 * protected English word, and was NOT explicitly undone by Telex double-tap cancellation.
 *
 * Handles three adjacent-key QWERTY slip classes:
 * - Group A: Stray 'w' near 'e'/'s'/'q' in circumflex/complete syllables (e.g. vieetws -> viết,
 *   bietws -> biết, tieengws -> tiếng, dieenwj -> diện, khongwo -> không).
 * - Group B: 'w' slipped to 'e' right after 'u' or 'o' with a tone key (e.g. tuej -> tự,
 *   tues -> tứ, suej -> sự, nuex -> nữ, nuer -> nử, toeis -> tới) while protecting valid
 *   Vietnamese ue/oe words (quẻ, quế, quê, huế, tuệ, thuê, khỏe, nhòe, loè).
 * - Group C: Single accidental junk key at the word tail adjacent to a Telex mark/tone key
 *   (s, f, r, x, j, w, d) (e.g. duocwjs -> dược, vieetsa -> viết, hocjk -> học), skipping
 *   mid-sentence capitalized proper nouns.
 */
object VietTelexSlipFixer {

    private val TELEX_TONE_KEYS = setOf('s', 'f', 'r', 'x', 'j')
    private val TELEX_MARK_KEYS = setOf('s', 'f', 'r', 'x', 'j', 'w', 'd')

    /** Valid Vietnamese ASCII onsets (excluding 'q' so qu+e words are never altered by Group B). */
    private val GROUP_B_ONSETS = listOf(
        "ngh", "ch", "dd", "gh", "gi", "kh", "ng", "nh", "ph", "th", "tr",
        "b", "c", "d", "g", "h", "k", "l", "m", "n", "p", "r", "s", "t", "v", "x", ""
    )

    /** Common English words that must never be altered by offline Telex slip recovery. */
    val PROTECTED_ENGLISH_WORDS: Set<String> = hashSetOf(
        // Required core protected words
        "true", "blue", "due", "clue", "glue", "fuel", "duel", "cue", "hue", "sue",
        "guest", "guests", "queue", "queues", "quiet", "quick", "quite",
        "text", "texts", "windows", "window", "folder", "folders", "browser", "browsers",
        "cursor", "cursors", "wifi", "google", "update", "updates", "updated",
        "budget", "budgets", "sentry",
        // Common English words containing ue/oe/w or Telex-like tails
        "user", "users", "value", "values", "issue", "issues", "argue", "argues",
        "venue", "venues", "vague", "rogue", "plague", "league", "tongue", "unique",
        "opaque", "torque", "cheque", "mosque", "statue", "virtue", "tissue", "rescue",
        "pursue", "avenue", "revenue", "continue", "overdue", "residue", "cruel", "gruel",
        "fluent", "query", "quest", "quell", "quilt", "queen", "queer", "quench",
        "squeeze", "square", "squad", "squash", "squat", "squid", "quote", "quotes",
        "shoes", "shoe", "goes", "does", "toes", "foes", "woes", "hoes", "poet", "poem",
        "poetry", "aloe", "canoe", "oboe", "echoes", "heroes", "tomatoes", "potatoes",
        "news", "view", "views", "laws", "paws", "raws", "saws", "jaws", "flaws", "draws",
        "shows", "flows", "glows", "grows", "knows", "blows", "slows", "snows", "throws",
        "crowd", "crowds", "down", "town", "brown", "crown", "drown", "frown", "gown",
        "power", "tower", "lower", "flower", "shower", "owner", "answer", "sewer", "newer",
        "fewer", "viewer", "review", "preview", "interview", "overview", "network",
        "framework", "homework", "teamwork", "workflow", "password", "keyword", "forward",
        "backward", "toward", "towards", "award", "reward", "software", "hardware",
        "firmware", "website", "websites", "web", "week", "weekend", "weekly", "weight",
        "weird", "welcome", "well", "west", "what", "wheel", "when", "where", "whether",
        "which", "while", "white", "who", "whole", "whom", "whose", "why", "wide", "width",
        "wife", "wild", "will", "win", "wind", "wine", "wing", "winner", "winter", "wire",
        "wireless", "wise", "wish", "with", "within", "without", "wolf", "woman", "women",
        "wonder", "wood", "word", "words", "work", "worker", "world", "worry", "worse",
        "worst", "worth", "would", "wound", "wrap", "write", "writer", "wrong", "wrote",
        // Common tech / brand / everyday English words
        "server", "service", "client", "cloud", "github", "gitlab", "docker", "linux",
        "macos", "android", "iphone", "ipad", "apple", "gemini", "openai", "claude",
        "kotlin", "java", "python", "swift", "rust", "golang", "react", "flutter",
        "gradle", "maven", "commit", "branch", "merge", "rebase", "deploy", "debug",
        "release", "build", "error", "warning", "status", "config", "setting", "settings",
        "profile", "account", "login", "logout", "signup", "token", "secret", "apikey",
        "prompt", "model", "chat", "email", "gmail", "zoom", "slack", "teams", "discord",
        "youtube", "facebook", "tiktok", "zalo", "shopee", "lazada", "grab", "momo",
        "excel", "chrome", "safari", "firefox", "edge", "vscode", "studio", "terminal",
        "script", "table", "index", "cache", "redis", "mongo", "mysql", "postgres",
        "nginx", "proxy", "domain", "https", "http", "json", "html", "yaml", "regex",
        "async", "await", "class", "struct", "enum", "const", "final", "static", "public",
        "private", "return", "import", "export", "module", "package", "library", "plugin",
        "widget", "layout", "screen", "button", "dialog", "toast", "theme", "light", "dark",
        "color", "style", "font", "icon", "image", "video", "audio", "music", "photo",
        "camera", "phone", "mobile", "laptop", "tablet", "mouse", "keyboard", "monitor",
        "router", "cable", "charge", "battery", "memory", "storage", "backup", "restore",
        "upload", "download", "install", "remove", "delete", "create", "select", "insert",
        "search", "filter", "sort", "group", "count", "total", "price", "order", "invoice",
        "report", "chart", "graph", "score", "grade", "level", "stage", "phase", "sprint",
        "ticket", "patch", "hotfix", "check", "test", "tests", "suite", "mock", "spec",
        "docs", "readme", "guide", "manual", "note", "notes", "todo", "done", "draft",
        "ready", "start", "stop", "pause", "reset", "clear", "clean", "close", "open",
        "save", "load", "read", "send", "push", "pull", "sync", "ping", "admin", "member",
        "staff", "team", "role", "roles", "scope", "grant", "allow", "deny", "block",
        "trust", "audit", "trace", "event", "alert", "stack", "heap", "tree", "node",
        "link", "path", "route", "host", "port", "socket", "stream", "file", "files",
        "disk", "drive", "quota", "limit", "rate", "retry", "delay", "sleep", "wait",
        "lock", "guard", "watch", "probe", "health", "alive", "live", "local", "azure",
        "figma", "notion", "linear", "jira", "trello", "canva", "adobe", "unity", "steam",
        "uber", "netflix", "spotify", "amazon", "paypal", "stripe", "visa",
        // Common short English words that could collide with tail deletion
        "case", "base", "vase", "nose", "rose", "pose", "lose", "hose", "dose", "muse",
        "fuse", "wise", "rise", "size", "safe", "cafe", "life", "wife", "more", "core",
        "bore", "sore", "tore", "wore", "gore", "lore", "pore", "care", "bare", "dare",
        "fare", "hare", "mare", "rare", "ware", "hire", "fire", "tire", "pure", "cure",
        "sure", "lure", "here", "mere", "were", "hard", "card", "ward", "yard", "lord",
        "bird", "nerd", "herd", "ford", "next", "desk", "best", "rest", "west", "fast",
        "last", "past", "cast", "vast", "mast", "list", "mist", "fist", "cost", "lost",
        "most", "post", "must", "dust", "just", "rust", "lust", "bust", "gust", "plus",
        "thus", "this", "that", "they", "them", "then", "than", "from", "have", "been",
        "very", "good", "time", "year", "work", "make", "take", "give", "come", "know",
        "some", "home", "name", "same", "game", "came", "line", "mine", "fine", "nine",
        "date", "late", "mate", "rate", "gate", "hate", "true", "free", "need", "keep",
        "feel", "seem", "seen", "week", "meet", "deep", "help", "left", "next", "send",
        "head", "hand", "part", "place", "point", "right", "great", "small", "large",
        "short", "first", "after", "under", "never", "every", "still", "might", "could",
        "should", "about", "there", "their", "these", "those", "other", "first", "water",
    )

    private val IMPOSSIBLE_VN_PREFIXES = arrayOf(
        "bl", "br", "cl", "cr", "dr", "fl", "fr", "gl", "gr", "pl", "pr",
        "sc", "sk", "sl", "sm", "sn", "sp", "st", "sw", "tw", "wr", "str", "spr", "scr", "shr", "spl", "squ"
    )

    private val NON_ASCII_VN_LETTERS = setOf(
        'ă', 'â', 'ê', 'ô', 'ơ', 'ư', 'đ',
        'Ă', 'Â', 'Ê', 'Ô', 'Ơ', 'Ư', 'Đ'
    )

    /**
     * Attempts to recover a valid Vietnamese syllable from a broken Telex word at word boundary.
     *
     * @param rawKeystrokes Raw ASCII keystrokes typed for the word.
     * @param committedWord The word produced by TelexEngine before slip fixing (defaults to [rawKeystrokes]).
     * @param isSentenceStart Whether the word starts a sentence (used to protect mid-sentence proper nouns).
     * @param settings Optional VietTelex settings snapshot.
     * @return The corrected Vietnamese syllable, or `null` if no safe recovery applies.
     */
    @JvmStatic
    @JvmOverloads
    fun fix(
        rawKeystrokes: String,
        committedWord: String = rawKeystrokes,
        isSentenceStart: Boolean = true,
        settings: VietTelexSettings.Values? = VietTelexSettings.current,
    ): String? {
        if (rawKeystrokes.length !in 3..14) return null
        if (!rawKeystrokes.all { it in 'a'..'z' || it in 'A'..'Z' }) return null

        // 1. If the committed word is ALREADY a valid standard Vietnamese syllable, never alter it.
        if (committedWord.isNotEmpty() && SyllableValidator.isValidSyllable(committedWord, teencode = false)) {
            return null
        }

        // 2. Respect explicit Telex double-tap undo (e.g. "tuww" -> "tuw", "ass" -> "as", "aaa" -> "aa").
        if (committedWord.length < rawKeystrokes.length && committedWord.all { it.code < 128 }) {
            return null
        }

        // 3. Skip mixed internal casing (e.g. iPhone, YouTube, GitHub, MacBook).
        if (hasMixedInternalCaps(rawKeystrokes)) return null

        val lowerRaw = rawKeystrokes.lowercase()

        // 4. Protect common English words and impossible Vietnamese initials.
        if (isProtectedEnglish(lowerRaw)) return null

        // Group A: Stray 'w' near 'e'/'s'/'q' in circumflex or complete syllables.
        fixGroupA(rawKeystrokes, lowerRaw, settings)?.let { return it }

        // Group B: 'w' slipped to 'e' right after 'u' or 'o' with a tone key.
        fixGroupB(rawKeystrokes, lowerRaw, settings)?.let { return it }

        // Group C: Single accidental junk key at the word tail adjacent to a Telex mark/tone key.
        fixGroupC(rawKeystrokes, lowerRaw, isSentenceStart, settings)?.let { return it }

        return null
    }

    /**
     * Group A:
     * - Delete a stray 'w' (not at index 0) -> recompose (e.g. vieetws -> viết, tieengws -> tiếng,
     *   dieenwj -> diện, khongwo -> không).
     * - If deleting 'w' does not produce a valid standard Vietnamese syllable and the word contains 'e',
     *   try replacing 'w' with QWERTY-adjacent 'e' (e.g. bietws -> bietes -> biết, vietws -> vietes -> viết).
     */
    private fun fixGroupA(raw: String, lowerRaw: String, settings: VietTelexSettings.Values?): String? {
        if ('w' !in lowerRaw) return null
        val wIndices = lowerRaw.indices.filter { it > 0 && lowerRaw[it] == 'w' }.reversed()
        if (wIndices.isEmpty()) return null

        val candidates = ArrayList<String>(4)

        // A1: Try removing each stray 'w'
        for (idx in wIndices) {
            val candidateRaw = raw.removeRange(idx, idx + 1)
            val composed = composeStrict(candidateRaw, settings) ?: continue
            if (composed.lowercase() != candidateRaw.lowercase() && !isIncompleteOpenDiphthong(composed)) {
                candidates.add(composed)
            }
        }
        pickBestCandidate(candidates)?.let { return it }

        // A2: Try replacing 'w' with adjacent 'e' when the word already has 'e' (e.g. bietws -> bietes -> biết)
        if ('e' in lowerRaw) {
            for (idx in wIndices) {
                val replacement = if (raw[idx].isUpperCase()) 'E' else 'e'
                val candidateRaw = raw.substring(0, idx) + replacement + raw.substring(idx + 1)
                val composed = composeStrict(candidateRaw, settings) ?: continue
                if (hasNonAsciiVnLetter(composed) && !isIncompleteOpenDiphthong(composed)) {
                    candidates.add(composed)
                }
            }
            pickBestCandidate(candidates)?.let { return it }
        }

        return null
    }

    /**
     * Group B:
     * 'w' slipped to adjacent 'e' right after 'u' or 'o' with a tone key:
     * - <valid onset (not q)> + u + e + <rest with tone key> (e.g. tuej -> tự, tues -> tứ, suej -> sự, nuex -> nữ, nuer -> nử)
     * - <valid onset (not q)> + (u)o + e + <rest> (e.g. toeis -> tới, moeis -> mới, dduoejc -> được)
     */
    private fun fixGroupB(raw: String, lowerRaw: String, settings: VietTelexSettings.Values?): String? {
        if ('e' !in lowerRaw) return null
        if (lowerRaw.startsWith("q")) return null

        val onset = GROUP_B_ONSETS.firstOrNull { lowerRaw.startsWith(it) } ?: return null
        val afterOnset = lowerRaw.substring(onset.length)

        // B1: onset + "ue" + rest (not "uee", must contain a tone key s/f/r/x/j)
        if (afterOnset.startsWith("ue") && !afterOnset.startsWith("uee")) {
            val rest = afterOnset.substring(2)
            if (rest.isNotEmpty() && rest.any { it in TELEX_TONE_KEYS }) {
                val eIdx = onset.length + 1
                val replacement = if (raw[eIdx].isUpperCase()) 'W' else 'w'
                val candidateRaw = raw.substring(0, eIdx) + replacement + raw.substring(eIdx + 1)
                val composed = composeStrict(candidateRaw, settings)
                if (composed != null && composed.lowercase() != candidateRaw.lowercase()) {
                    return composed
                }
            }
        }

        // B2: onset + "oe" + rest or onset + "uoe" + rest (not double 'ee')
        val eOffsetInAfter = when {
            afterOnset.startsWith("uoe") && !afterOnset.startsWith("uoee") -> 2
            afterOnset.startsWith("oe") && !afterOnset.startsWith("oee") -> 1
            else -> -1
        }
        if (eOffsetInAfter > 0) {
            val rest = afterOnset.substring(eOffsetInAfter + 1)
            val hasToneOrCoda = rest.isNotEmpty() && (rest.any { it in TELEX_TONE_KEYS } || rest[0] in "icmnptu")
            if (hasToneOrCoda) {
                val eIdx = onset.length + eOffsetInAfter
                val replacement = if (raw[eIdx].isUpperCase()) 'W' else 'w'
                val candidateRaw = raw.substring(0, eIdx) + replacement + raw.substring(eIdx + 1)
                val composed = composeStrict(candidateRaw, settings)
                if (composed != null && composed.lowercase() != candidateRaw.lowercase() && !isIncompleteOpenDiphthong(composed)) {
                    return composed
                }
            }
        }

        return null
    }

    /**
     * Group C:
     * Delete at most 1 accidental trailing junk character immediately adjacent on QWERTY to a
     * Telex mark/tone key (s, f, r, x, j, w, d) when the recovered word is a complete Vietnamese
     * syllable (length >= 2) clearly matching a Telex pattern.
     */
    private fun fixGroupC(
        raw: String,
        lowerRaw: String,
        isSentenceStart: Boolean,
        settings: VietTelexSettings.Values?
    ): String? {
        // Protect mid-sentence capitalized proper nouns and ALL-CAPS acronyms.
        val firstUpper = raw[0].isUpperCase()
        val allCaps = raw.all { it.isUpperCase() }
        if (allCaps) return null
        if (firstUpper && !isSentenceStart) return null

        val len = lowerRaw.length
        if (len < 4) return null

        val hasDd = lowerRaw.startsWith("dd")
        fun isActiveMarkKey(ch: Char): Boolean = when (ch) {
            'd' -> hasDd
            else -> ch in TELEX_MARK_KEYS
        }

        val tailStart = maxOf(1, len - 2)
        val candidates = ArrayList<String>(4)

        for (i in (len - 1) downTo tailStart) {
            val ch = lowerRaw[i]
            val prev = lowerRaw[i - 1]
            val next = if (i + 1 < len) lowerRaw[i + 1] else null
            val prev2 = if (i == len - 1 && i >= 2) lowerRaw[i - 2] else null

            val adjacentMarkKey: Char? = when {
                isActiveMarkKey(prev) && isQwertyAdjacent(ch, prev) -> prev
                next != null && isActiveMarkKey(next) && isQwertyAdjacent(ch, next) -> next
                prev2 != null && isActiveMarkKey(prev2) && isQwertyAdjacent(ch, prev2) -> prev2
                else -> null
            }
            if (adjacentMarkKey == null) continue

            val candidateRaw = raw.removeRange(i, i + 1)
            val candidateLower = candidateRaw.lowercase()
            if (candidateLower in PROTECTED_ENGLISH_WORDS) continue

            val composed = composeStrict(candidateRaw, settings) ?: continue
            // Must clearly match a Telex pattern (actually transformed diacritics/tones)
            if (composed.lowercase() == candidateLower) continue
            if (isIncompleteOpenDiphthong(composed)) continue

            val hasLetterMark = hasNonAsciiVnLetter(composed)
            // Guard English silent-e words like "case", "more", "care", "safe"
            if (i == len - 1 && ch == 'e' && prev in "sfrx" && !hasLetterMark) continue

            // Require either a Vietnamese letter diacritic (ă, â, ê, ô, ơ, ư, đ) or a clearly non-English slip pair
            if (!hasLetterMark && !isClearlyNonEnglishSlipPair(prev, ch, next)) continue

            candidates.add(composed)
        }

        return pickBestCandidate(candidates)
    }

    private fun composeStrict(rawKeys: String, settings: VietTelexSettings.Values?): String? {
        if (rawKeys.length < 2) return null
        val engine = VietTelexCombiner.createTrialEngine(settings).apply {
            freeMarking = true
            simpleTelex = settings?.simpleTelex ?: true
            liveSpellCheck = settings?.liveSpellCheck ?: true
            eagerEnglishRestore = true
            contextualEnglish = false
            teencode = false
        }
        for (ch in rawKeys) {
            engine.feed(ch)
        }
        val committed = engine.commitText(true)
        if (committed.codePointCount(0, committed.length) < 2) return null
        if (!SyllableValidator.isValidSyllable(committed, teencode = false)) return null
        return committed
    }

    private fun pickBestCandidate(candidates: List<String>): String? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0]
        return candidates.maxByOrNull { word ->
            runCatching { VNSuggest.frequency(word.lowercase()) ?: 0 }.getOrDefault(0)
        }
    }

    private fun isProtectedEnglish(lowerRaw: String): Boolean {
        if (lowerRaw in PROTECTED_ENGLISH_WORDS) return true
        // Standard Vietnamese syllables never start with f, j, w, z
        if (lowerRaw[0] in "fjwz") return true
        for (prefix in IMPOSSIBLE_VN_PREFIXES) {
            if (lowerRaw.startsWith(prefix)) return true
        }
        return false
    }

    private fun hasMixedInternalCaps(word: String): Boolean {
        if (word.length <= 1) return false
        val rest = word.substring(1)
        val hasUpperRest = rest.any { it.isUpperCase() }
        if (!hasUpperRest) return false
        val allCaps = word.all { it.isUpperCase() }
        return !allCaps
    }

    private fun isQwertyAdjacent(a: Char, b: Char): Boolean {
        if (a == b) return false
        return AdjacentKeyFixer.neighbors[b]?.contains(a) == true
    }

    private fun hasNonAsciiVnLetter(word: String): Boolean {
        val nfd = Normalizer.normalize(word, Normalizer.Form.NFD)
        // Strip combining tone marks (0300, 0301, 0303, 0309, 0323) and check if any letter still has a base mark
        val sb = StringBuilder(nfd.length)
        for (ch in nfd) {
            if (ch.code !in intArrayOf(0x0300, 0x0301, 0x0303, 0x0309, 0x0323)) {
                sb.append(ch)
            }
        }
        val toneless = Normalizer.normalize(sb, Normalizer.Form.NFC)
        return toneless.any { it in NON_ASCII_VN_LETTERS }
    }

    /**
     * Open diphthongs iê / uô / ươ cannot stand as complete Vietnamese syllables without a coda
     * (e.g. "viê" from deleting 't' in "vieet" is incomplete).
     */
    private fun isIncompleteOpenDiphthong(word: String): Boolean {
        val toneless = AdjacentKeyFixer.stripTones(word).lowercase()
        return toneless.endsWith("iê") || toneless.endsWith("uô") || toneless.endsWith("ươ") || toneless.endsWith("yê")
    }

    private fun isClearlyNonEnglishSlipPair(prev: Char, ch: Char, next: Char?): Boolean {
        if (prev == 'j' || ch == 'j' || next == 'j') return true
        if (prev == 'w' || ch == 'w' || next == 'w') return true
        if (prev == 'f' && ch in "gdcvt") return true
        if (prev == 's' && ch in "dxz") return true
        if (prev == 'x' && ch in "czds") return true
        if (prev == 'r' && ch in "fg") return true
        if (next != null && ch in "dgfvcz" && next in TELEX_TONE_KEYS) return true
        return false
    }
}
