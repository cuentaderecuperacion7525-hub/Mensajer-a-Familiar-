package com.example.util

import android.content.Context
import android.provider.Settings
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-Kotlin helpers for detecting emoji-only chat messages (1 to 3 grapheme clusters),
 * mapping emoji graphemes to Telegram Animated Emoji (Lottie JSON / TGS / Animated WebP)
 * and Telegram Emoji Effect assets, and lazily caching them on disk off the main thread.
 */
object EmojiMessageHelper {

    const val MAX_EMOJI_ONLY_COUNT = 3
    private const val TELEMOJI_PAGES_BASE = "https://saeedtahmtan.github.io/telemoji"
    private const val TELEMOJI_JSDELIVR_BASE = "https://cdn.jsdelivr.net/gh/saeedtahmtan/telemoji@main"
    private const val TELEMOJI_RAW_BASE = "https://raw.githubusercontent.com/saeedtahmtan/telemoji/main"
    private const val TELEMOJI_MEDIA_BASE = "https://media.githubusercontent.com/media/saeedtahmtan/telemoji/main"
    private const val TELEGRAM_EFFECTS_RAW_BASE = "https://raw.githubusercontent.com/ilyhalight/telegram-emoji-effects/master"
    private const val TELEGRAM_EFFECTS_MEDIA_BASE = "https://media.githubusercontent.com/media/ilyhalight/telegram-emoji-effects/master"
    private const val NOTO_ANIMATED_EMOJI_BASE = "https://fonts.gstatic.com/s/e/notoemoji/latest"

    private const val CP_ZWJ = 0x200D
    private const val CP_VS16 = 0xFE0F
    private const val CP_VS15 = 0xFE0E
    private const val CP_KEYCAP = 0x20E3
    private const val CP_TAG_START = 0xE0020
    private const val CP_TAG_END = 0xE007E
    private const val CP_TAG_TERM = 0xE007F
    private const val CP_BLACK_FLAG = 0x1F3F4

    /**
     * Returns the list of 1..3 emoji grapheme clusters if [rawText] contains ONLY
     * 1 to 3 emojis (ignoring whitespace), or an empty list otherwise.
     */
    fun parseEmojiOnlyMessage(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()

        val codePoints = ArrayList<Int>(rawText.length)
        var i = 0
        while (i < rawText.length) {
            val cp = rawText.codePointAt(i)
            i += Character.charCount(cp)
            codePoints.add(cp)
        }

        val emojis = ArrayList<String>(MAX_EMOJI_ONLY_COUNT)
        var idx = 0
        val n = codePoints.size

        while (idx < n) {
            val cp = codePoints[idx]
            if (isIgnorableWhitespace(cp)) {
                idx++
                continue
            }

            if (cp == CP_VS15) return emptyList()

            val nextIdx = consumeEmojiCluster(codePoints, idx)
            if (nextIdx <= idx) {
                return emptyList()
            }

            if (emojis.size >= MAX_EMOJI_ONLY_COUNT) {
                return emptyList()
            }

            val sb = StringBuilder()
            for (k in idx until nextIdx) {
                sb.appendCodePoint(codePoints[k])
            }
            emojis.add(sb.toString())
            idx = nextIdx
        }

        return if (emojis.size in 1..MAX_EMOJI_ONLY_COUNT) emojis else emptyList()
    }

    /**
     * Display size in dp per emoji according to total count in an emoji-only message,
     * matching Telegram's expressive standalone emoji sizing:
     * 1 emoji = 96dp, 2 emojis = 64dp, 3 emojis = 48dp.
     */
    fun emojiDisplaySizeDp(count: Int): Int = when (count) {
        1 -> 96
        2 -> 64
        else -> 48
    }

    /**
     * Converts a single emoji grapheme into a deterministic lowercase hex sequence
     * (stripping U+FE0F and zero-padding short BMP codepoints to 4 hex characters).
     */
    fun emojiToCodepointSequence(emoji: String): String {
        val parts = ArrayList<String>(4)
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == CP_VS16) continue
            parts.add(Integer.toHexString(cp).lowercase(Locale.US).padStart(4, '0'))
        }
        return parts.joinToString("_")
    }

    /**
     * Converts an emoji into uppercase `U+XXXX` codepoint notation used by Telegram emoji datasets
     * (e.g. `U+1F60E`, `U+2764-U+FE0F`, `U+1F44D-U+1F3FD`).
     */
    fun emojiToTelegramUnicodeId(
        emoji: String,
        includeVs16: Boolean = true,
        separator: String = "-",
        stripSkinTone: Boolean = false
    ): String {
        val parts = ArrayList<String>(6)
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (!includeVs16 && cp == CP_VS16) continue
            if (stripSkinTone && isSkinToneModifier(cp)) continue
            val hex = Integer.toHexString(cp).uppercase(Locale.US)
            val padded = if (hex.length < 4) hex.padStart(4, '0') else hex
            parts.add("U+$padded")
        }
        return parts.joinToString(separator)
    }

    /**
     * Returns prioritized Unicode keys to match Telegram animated emoji files across registries
     * and CDN directories (exact with VS16, without VS16, base without skin tone if applicable).
     */
    fun telegramUnicodeKeyCandidates(emoji: String): List<String> {
        val candidates = LinkedHashSet<String>(6)
        val exactDash = emojiToTelegramUnicodeId(emoji, includeVs16 = true, separator = "-")
        val noVsDash = emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        val exactUnderscore = emojiToTelegramUnicodeId(emoji, includeVs16 = true, separator = "_")
        val noVsUnderscore = emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "_")
        val baseNoToneDash = emojiToTelegramUnicodeId(
            emoji,
            includeVs16 = false,
            separator = "-",
            stripSkinTone = true
        )
        val hexUnderscore = emojiToCodepointSequence(emoji)
        val hexDash = hexUnderscore.replace('_', '-')

        listOf(
            exactDash,
            noVsDash,
            exactUnderscore,
            noVsUnderscore,
            baseNoToneDash,
            hexUnderscore,
            hexDash
        ).forEach { key ->
            if (key.isNotBlank()) candidates.add(key)
        }
        return candidates.toList()
    }

    /**
     * Primary Telegram Lottie JSON CDN URL for [emoji].
     */
    fun buildTelegramLottieUrl(emoji: String): String {
        val id = emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        return "$TELEMOJI_PAGES_BASE/lottie/animated/$id.json"
    }

    /**
     * Primary Telegram Animated WebP CDN URL for [emoji].
     */
    fun buildTelegramWebpUrl(emoji: String): String {
        val id = emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        return "$TELEMOJI_PAGES_BASE/webp/animated/$id.webp"
    }

    /**
     * Primary Telegram Emoji Effect Lottie URL for signature celebratory/reaction emojis.
     */
    fun buildTelegramEffectLottieUrl(emoji: String): String? {
        if (!hasInteractiveEffect(emoji)) return null
        val id = emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        return "$TELEGRAM_EFFECTS_RAW_BASE/lottie/$id/0.json"
    }

    fun hasInteractiveEffect(emoji: String): Boolean {
        val normalized = stripVariationSelectors(emoji)
        return normalized in INTERACTIVE_EFFECT_EMOJIS
    }

    internal fun stripVariationSelectors(emoji: String): String {
        val sb = StringBuilder(emoji.length)
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (cp != CP_VS16 && cp != CP_VS15) {
                sb.appendCodePoint(cp)
            }
        }
        return sb.toString()
    }

    internal val INTERACTIVE_EFFECT_EMOJIS = setOf(
        "❤", "💖", "💕", "💘", "💝", "🫶", "💋", "😘", "😍", "🥰", "🤩",
        "🎉", "🥳", "🎊", "🎈", "🍾", "🥂", "🎇", "🎆", "🔥", "❤‍🔥",
        "✨", "⭐", "🌟", "⚡", "💥", "😂", "🤣", "👏", "🙌", "👍", "🙏",
        "💯", "🤯", "😱", "😡", "🤬", "💩", "🎃", "👻", "💀", "🤡",
        "😢", "😭", "🥶", "🥵", "👑", "💎", "🚀", "🏆", "⚽", "🎯"
    )

    internal val REGISTRY_ENDPOINTS = listOf(
        "$TELEMOJI_PAGES_BASE/emojis.json",
        "$TELEMOJI_JSDELIVR_BASE/emojis.json",
        "$TELEMOJI_RAW_BASE/emojis.json",
        "$TELEMOJI_PAGES_BASE/flags.json",
        "$TELEMOJI_JSDELIVR_BASE/flags.json",
        "$TELEMOJI_RAW_BASE/flags.json"
    )

    internal val TELEMOJI_BASE_URLS = listOf(
        TELEMOJI_PAGES_BASE,
        TELEMOJI_JSDELIVR_BASE,
        TELEMOJI_RAW_BASE,
        TELEMOJI_MEDIA_BASE
    )

    internal val TELEMOJI_WEBP_BASE_URLS = listOf(
        TELEMOJI_MEDIA_BASE,
        TELEMOJI_PAGES_BASE,
        TELEMOJI_JSDELIVR_BASE
    )

    internal val TELEMOJI_LOTTIE_BASE_URLS = listOf(
        TELEMOJI_RAW_BASE,
        TELEMOJI_JSDELIVR_BASE,
        TELEMOJI_PAGES_BASE,
        TELEMOJI_MEDIA_BASE
    )

    internal val EFFECTS_MANIFEST_URLS = listOf(
        "$TELEGRAM_EFFECTS_RAW_BASE/manifest.json"
    )

    internal val EFFECTS_BASE_URLS = listOf(
        TELEGRAM_EFFECTS_RAW_BASE,
        TELEGRAM_EFFECTS_MEDIA_BASE
    )

    internal const val NOTO_ANIMATED_BASE_URL = NOTO_ANIMATED_EMOJI_BASE

    /**
     * Checks Android system "Remove animations" / Animator duration scale setting.
     */
    fun isReduceMotionEnabled(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }

    private fun isIgnorableWhitespace(cp: Int): Boolean {
        return Character.isWhitespace(cp) || cp == 0x00A0 || cp == 0xFEFF
    }

    private fun consumeEmojiCluster(codePoints: List<Int>, start: Int): Int {
        val n = codePoints.size
        if (start >= n) return start

        // 1. Regional indicator flag pair (e.g. 🇲🇽)
        if (isRegionalIndicator(codePoints[start])) {
            return if (start + 1 < n && isRegionalIndicator(codePoints[start + 1])) {
                start + 2
            } else {
                start
            }
        }

        // 2. Keycap sequence: [0-9#*] + optional U+FE0F + U+20E3
        if (isKeycapBase(codePoints[start])) {
            var pos = start + 1
            if (pos < n && codePoints[pos] == CP_VS16) pos++
            return if (pos < n && codePoints[pos] == CP_KEYCAP) pos + 1 else start
        }

        // 3. Subdivision flag tag sequence: U+1F3F4 + tag_spec+ + U+E007F
        if (codePoints[start] == CP_BLACK_FLAG && start + 2 < n && isTagChar(codePoints[start + 1])) {
            var pos = start + 1
            while (pos < n && isTagChar(codePoints[pos])) {
                pos++
            }
            if (pos < n && codePoints[pos] == CP_TAG_TERM) {
                return pos + 1
            }
        }

        // 4. Standard emoji component, optionally chained with ZWJ (U+200D)
        var pos = consumeSingleEmojiComponent(codePoints, start)
        if (pos <= start) return start

        while (pos < n && codePoints[pos] == CP_ZWJ) {
            val afterZwj = pos + 1
            if (afterZwj >= n) return start
            val nextCompEnd = consumeSingleEmojiComponent(codePoints, afterZwj)
            if (nextCompEnd <= afterZwj) return start
            pos = nextCompEnd
        }

        return pos
    }

    private fun consumeSingleEmojiComponent(codePoints: List<Int>, start: Int): Int {
        val n = codePoints.size
        if (start >= n) return start
        val base = codePoints[start]

        val hasNextVs16 = start + 1 < n && codePoints[start + 1] == CP_VS16
        val hasNextSkinTone = start + 1 < n && isSkinToneModifier(codePoints[start + 1])

        if (start + 1 < n && codePoints[start + 1] == CP_VS15) return start

        val validBase = isDefaultEmojiPresentation(base) ||
            (isTextDefaultEmojiCapable(base) && (hasNextVs16 || hasNextSkinTone))

        if (!validBase) return start

        var pos = start + 1
        if (pos < n && codePoints[pos] == CP_VS16) pos++
        if (pos < n && isSkinToneModifier(codePoints[pos])) pos++
        if (pos < n && codePoints[pos] == CP_VS16) pos++
        return pos
    }

    private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    private fun isSkinToneModifier(cp: Int): Boolean = cp in 0x1F3FB..0x1F3FF

    private fun isKeycapBase(cp: Int): Boolean =
        cp in '0'.code..'9'.code || cp == '#'.code || cp == '*'.code

    private fun isTagChar(cp: Int): Boolean = cp in CP_TAG_START..CP_TAG_END

    private fun isDefaultEmojiPresentation(cp: Int): Boolean {
        return when (cp) {
            in 0x1F004..0x1F004,
            in 0x1F0CF..0x1F0CF,
            in 0x1F18E..0x1F18E,
            in 0x1F191..0x1F19A,
            in 0x1F201..0x1F201,
            in 0x1F21A..0x1F21A,
            in 0x1F22F..0x1F22F,
            in 0x1F232..0x1F236,
            in 0x1F238..0x1F23A,
            in 0x1F250..0x1F251,
            in 0x1F300..0x1F3FA,
            in 0x1F400..0x1F64F,
            in 0x1F680..0x1F6FF,
            in 0x1F7E0..0x1F7EB,
            in 0x1F7F0..0x1F7F0,
            in 0x1F900..0x1FAFF,
            0x231A, 0x231B,
            in 0x23E9..0x23EC,
            0x23F0, 0x23F3,
            0x25FD, 0x25FE,
            0x2614, 0x2615,
            in 0x2648..0x2653,
            0x267F, 0x2693, 0x26A1,
            0x26AA, 0x26AB,
            0x26BD, 0x26BE,
            0x26C4, 0x26C5,
            0x26CE, 0x26D4, 0x26EA,
            0x26F2, 0x26F3, 0x26F5, 0x26FA, 0x26FD,
            0x2705, 0x270A, 0x270B, 0x2728,
            0x274C, 0x274E,
            in 0x2753..0x2755,
            0x2757,
            in 0x2795..0x2797,
            0x27B0, 0x27BF,
            0x2B1B, 0x2B1C, 0x2B50, 0x2B55 -> true
            else -> false
        }
    }

    private fun isTextDefaultEmojiCapable(cp: Int): Boolean {
        return when (cp) {
            0x00A9, 0x00AE, 0x203C, 0x2049, 0x2122, 0x2139,
            in 0x2194..0x2199,
            0x21A9, 0x21AA,
            0x2328, 0x23CF,
            in 0x23ED..0x23EF,
            0x23F1, 0x23F2,
            in 0x23F8..0x23FA,
            0x24C2,
            0x25AA, 0x25AB, 0x25B6, 0x25C0,
            in 0x25FB..0x25FC,
            in 0x2600..0x26FF,
            in 0x2700..0x27BF,
            0x2934, 0x2935,
            in 0x2B05..0x2B07,
            0x3030, 0x303D, 0x3297, 0x3299,
            in 0x1F170..0x1F171,
            in 0x1F17E..0x1F17F,
            0x1F202, 0x1F237 -> true
            else -> false
        }
    }
}

/**
 * Tracks which emoji-only messages have already auto-played once during the current app session
 * so scrolling away and back does not replay animations automatically.
 */
object TelegramAnimatedEmojiSession {
    private val playedMessageIds = ConcurrentHashMap.newKeySet<String>()

    fun shouldAutoPlay(messageId: String): Boolean = !playedMessageIds.contains(messageId)

    fun markPlayed(messageId: String) {
        playedMessageIds.add(messageId)
    }

    fun consumeShouldAutoPlay(messageId: String): Boolean {
        return playedMessageIds.add(messageId)
    }

    fun hasPlayed(messageId: String): Boolean = playedMessageIds.contains(messageId)

    fun clearForTest() {
        playedMessageIds.clear()
    }
}

sealed class TelegramEmojiLoadResult {
    data class LottieReady(val json: String, val effectJson: String? = null) : TelegramEmojiLoadResult()
    data class WebpReady(val file: File, val effectJson: String? = null) : TelegramEmojiLoadResult()
    data object NotAnimated : TelegramEmojiLoadResult()
    data object NetworkError : TelegramEmojiLoadResult()
}

internal data class TelegramRegistryPaths(
    val lottiePaths: List<String> = emptyList(),
    val tgsPaths: List<String> = emptyList(),
    val webpPaths: List<String> = emptyList()
)

/**
 * Lazily fetches, decompresses (`.tgs` -> Lottie JSON), and caches Telegram Animated Emojis
 * and Telegram Emoji Effects on disk (`cacheDir/telegram_animated_emoji`).
 * Runs completely off the main thread (`Dispatchers.IO`).
 */
object TelegramAnimatedEmojiLoader {
    private const val CACHE_DIR_NAME = "telegram_animated_emoji_v6"
    private const val EFFECTS_DIR_NAME = "telegram_emoji_effects"
    private const val REGISTRY_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_UNZIPPED_LOTTIE_BYTES = 2 * 1024 * 1024 // 2 MB guard

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val registryMutex = Mutex()
    private val effectsManifestMutex = Mutex()
    private val inFlightEmojiKeys = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var registryLoaded = false
    @Volatile private var effectsManifestLoaded = false

    private val registryIndex = ConcurrentHashMap<String, TelegramRegistryPaths>()
    private val effectsIndex = ConcurrentHashMap<String, List<String>>()
    private val effectsVariantsIndex = ConcurrentHashMap<String, List<List<String>>>()
    private val notFoundKeys = ConcurrentHashMap.newKeySet<String>()
    private val failedLottieKeys = ConcurrentHashMap.newKeySet<String>()
    private val notFoundEffects = ConcurrentHashMap.newKeySet<String>()

    // Remember the first working template pattern so subsequent emojis resolve on the 1st request
    @Volatile private var preferredLottiePattern: String? = null
    @Volatile private var preferredTgsPattern: String? = null
    @Volatile private var preferredWebpPattern: String? = null

    internal fun clearSessionFailuresForTest() {
        notFoundKeys.clear()
        failedLottieKeys.clear()
        notFoundEffects.clear()
    }

    suspend fun prewarmRegistry(context: Context) = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val effectsDir = File(context.cacheDir, EFFECTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        ensureRegistryLoaded(cacheDir)
        ensureEffectsManifestLoaded(effectsDir)
    }

    suspend fun prefetchEmoji(context: Context, emoji: String) = withContext(Dispatchers.IO) {
        val key = EmojiMessageHelper.emojiToTelegramUnicodeId(
            emoji,
            includeVs16 = false,
            separator = "-"
        ).ifBlank { EmojiMessageHelper.emojiToCodepointSequence(emoji) }
        if (key.isBlank() || !inFlightEmojiKeys.add(key)) return@withContext
        try {
            loadAnimatedEmoji(context, emoji)
            if (hasAnyInteractiveEffect(emoji)) {
                loadEffectLottie(context, emoji, variantIndex = 0)
            }
        } finally {
            inFlightEmojiKeys.remove(key)
        }
    }

    suspend fun loadAnimatedEmoji(context: Context, emoji: String): TelegramEmojiLoadResult =
        withContext(Dispatchers.IO) {
            val sequence = EmojiMessageHelper.emojiToCodepointSequence(emoji)
            if (sequence.isBlank()) return@withContext TelegramEmojiLoadResult.NotAnimated

            val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            val safeKey = EmojiMessageHelper.emojiToTelegramUnicodeId(
                emoji,
                includeVs16 = false,
                separator = "-"
            ).ifBlank { sequence }

            val supportsAnimatedWebp = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
            val cachedWebpFile = File(cacheDir, "$safeKey.webp")
            val cachedLottieFile = File(cacheDir, "$safeKey.json")
            val lottieAllowed = !failedLottieKeys.contains(safeKey)

            // 1. On Android 9+, prioritize cached Telegram rlottie-rendered Animated WebP for 100% exact artwork & gestures
            if (supportsAnimatedWebp && cachedWebpFile.isFile && cachedWebpFile.length() >= 12L) {
                return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
            }

            // Otherwise check cached vector TGS / Lottie JSON from disk
            if (lottieAllowed && cachedLottieFile.isFile && cachedLottieFile.length() >= 32L) {
                val cachedJson = runCatching { cachedLottieFile.readText(Charsets.UTF_8) }.getOrNull()
                if (cachedJson != null && isValidLottieJson(cachedJson)) {
                    return@withContext TelegramEmojiLoadResult.LottieReady(cachedJson, effectJson = null)
                } else {
                    runCatching { cachedLottieFile.delete() }
                }
            }

            if (notFoundKeys.contains(safeKey)) {
                return@withContext TelegramEmojiLoadResult.NotAnimated
            }

            var anyNetworkError = false

            // 2. Ensure telemoji registry is loaded first so exact animated/reaction/flag paths resolve in 1 request
            ensureRegistryLoaded(cacheDir)

            if (supportsAnimatedWebp) {
                for (url in buildRegistryWebpUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            if (isValidWebpHeader(fetched.data)) {
                                writeAtomically(cachedWebpFile, fetched.data)
                                rememberWorkingPattern(url, isLottie = false, isTgs = false)
                                return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }

                for (url in buildDirectWebpCandidateUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            if (isValidWebpHeader(fetched.data)) {
                                writeAtomically(cachedWebpFile, fetched.data)
                                rememberWorkingPattern(url, isLottie = false, isTgs = false)
                                return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }
            }

            // 3. Try Telegram vector TGS / Lottie JSON (primary on Android < 9, or fallback when WebP wasn't listed / timed out)
            if (lottieAllowed) {
                for (url in buildRegistryLottieUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            val json = decodeLottieOrTgs(fetched.data)
                            if (json != null) {
                                writeAtomically(cachedLottieFile, json.toByteArray(Charsets.UTF_8))
                                rememberWorkingPattern(url, isLottie = true, isTgs = url.endsWith(".tgs", true))
                                return@withContext TelegramEmojiLoadResult.LottieReady(json, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }

                for (url in buildDirectLottieCandidateUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            val json = decodeLottieOrTgs(fetched.data)
                            if (json != null) {
                                writeAtomically(cachedLottieFile, json.toByteArray(Charsets.UTF_8))
                                rememberWorkingPattern(url, isLottie = true, isTgs = url.endsWith(".tgs", true))
                                return@withContext TelegramEmojiLoadResult.LottieReady(json, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }
            }

            // 4. Last-resort fallback: Google Animated Noto Emoji (only when no Telegram asset exists)
            if (supportsAnimatedWebp) {
                for (url in buildNotoWebpCandidateUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            if (isValidWebpHeader(fetched.data)) {
                                writeAtomically(cachedWebpFile, fetched.data)
                                return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }
            }
            if (lottieAllowed) {
                for (url in buildNotoLottieCandidateUrls(emoji)) {
                    when (val fetched = fetchBytes(url)) {
                        is FetchOutcome.Bytes -> {
                            val json = decodeLottieOrTgs(fetched.data)
                            if (json != null) {
                                writeAtomically(cachedLottieFile, json.toByteArray(Charsets.UTF_8))
                                return@withContext TelegramEmojiLoadResult.LottieReady(json, effectJson = null)
                            }
                        }
                        FetchOutcome.NotFound -> Unit
                        FetchOutcome.NetworkFailure -> anyNetworkError = true
                    }
                }
            }

            if (anyNetworkError) {
                TelegramEmojiLoadResult.NetworkError
            } else {
                notFoundKeys.add(safeKey)
                TelegramEmojiLoadResult.NotAnimated
            }
        }

    /**
     * Marks a Lottie/TGS payload as unsupported on the current device and falls back to
     * Telegram Animated WebP directly when a Lottie JSON fails runtime parsing.
     */
    suspend fun loadAnimatedWebpFallback(context: Context, emoji: String): TelegramEmojiLoadResult =
        withContext(Dispatchers.IO) {
            val sequence = EmojiMessageHelper.emojiToCodepointSequence(emoji)
            if (sequence.isBlank()) return@withContext TelegramEmojiLoadResult.NotAnimated

            val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            val safeKey = EmojiMessageHelper.emojiToTelegramUnicodeId(
                emoji,
                includeVs16 = false,
                separator = "-"
            ).ifBlank { sequence }
            failedLottieKeys.add(safeKey)
            runCatching { File(cacheDir, "$safeKey.json").delete() }

            val cachedWebpFile = File(cacheDir, "$safeKey.webp")

            if (cachedWebpFile.isFile && cachedWebpFile.length() >= 12L) {
                return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
            }

            var anyNetworkError = false
            ensureRegistryLoaded(cacheDir)
            for (url in buildRegistryWebpUrls(emoji)) {
                when (val fetched = fetchBytes(url)) {
                    is FetchOutcome.Bytes -> {
                        if (isValidWebpHeader(fetched.data)) {
                            writeAtomically(cachedWebpFile, fetched.data)
                            rememberWorkingPattern(url, isLottie = false, isTgs = false)
                            return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                        }
                    }
                    FetchOutcome.NotFound -> Unit
                    FetchOutcome.NetworkFailure -> anyNetworkError = true
                }
            }

            for (url in buildDirectWebpCandidateUrls(emoji)) {
                when (val fetched = fetchBytes(url)) {
                    is FetchOutcome.Bytes -> {
                        if (isValidWebpHeader(fetched.data)) {
                            writeAtomically(cachedWebpFile, fetched.data)
                            rememberWorkingPattern(url, isLottie = false, isTgs = false)
                            return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                        }
                    }
                    FetchOutcome.NotFound -> Unit
                    FetchOutcome.NetworkFailure -> anyNetworkError = true
                }
            }

            for (url in buildNotoWebpCandidateUrls(emoji)) {
                when (val fetched = fetchBytes(url)) {
                    is FetchOutcome.Bytes -> {
                        if (isValidWebpHeader(fetched.data)) {
                            writeAtomically(cachedWebpFile, fetched.data)
                            return@withContext TelegramEmojiLoadResult.WebpReady(cachedWebpFile, effectJson = null)
                        }
                    }
                    FetchOutcome.NotFound -> Unit
                    FetchOutcome.NetworkFailure -> anyNetworkError = true
                }
            }
            if (anyNetworkError) TelegramEmojiLoadResult.NetworkError else TelegramEmojiLoadResult.NotAnimated
        }

    fun hasAnyInteractiveEffect(emoji: String): Boolean {
        if (EmojiMessageHelper.hasInteractiveEffect(emoji)) return true
        val candidates = EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)
        return candidates.any { k ->
            effectsVariantsIndex.containsKey(k) ||
                effectsVariantsIndex.containsKey(k.uppercase(Locale.US)) ||
                effectsIndex.containsKey(k) ||
                effectsIndex.containsKey(k.uppercase(Locale.US))
        }
    }

    internal fun resolveEffectVariantCount(emoji: String): Int {
        for (candidateKey in EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)) {
            val variants = effectsVariantsIndex[candidateKey]
                ?: effectsVariantsIndex[candidateKey.uppercase(Locale.US)]
            if (!variants.isNullOrEmpty()) return variants.size
        }
        return if (EmojiMessageHelper.hasInteractiveEffect(emoji)) 1 else 0
    }

    /**
     * Fetches Telegram's optional full-gesture effect overlay Lottie asynchronously without
     * delaying initial emoji rendering. Cycles across available variants when [variantIndex] > 0.
     */
    suspend fun loadEffectLottie(
        context: Context,
        emoji: String,
        variantIndex: Int = 0
    ): String? =
        withContext(Dispatchers.IO) {
            loadEffectLottieIfAvailable(context, emoji, variantIndex)
        }

    private suspend fun loadEffectLottieIfAvailable(
        context: Context,
        emoji: String,
        variantIndex: Int = 0
    ): String? {
        val key = EmojiMessageHelper.emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        if (key.isBlank() || notFoundEffects.contains(key)) return null

        val effectsDir = File(context.cacheDir, EFFECTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

        ensureEffectsManifestLoaded(effectsDir)
        if (!hasAnyInteractiveEffect(emoji)) return null

        var manifestVariants: List<List<String>> = emptyList()
        for (candidateKey in EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)) {
            val found = effectsVariantsIndex[candidateKey]
                ?: effectsVariantsIndex[candidateKey.uppercase(Locale.US)]
            if (!found.isNullOrEmpty()) {
                manifestVariants = found
                break
            }
        }

        val targetSlot = if (manifestVariants.isNotEmpty()) {
            Math.floorMod(variantIndex, manifestVariants.size)
        } else if (!effectsManifestLoaded && variantIndex > 0) {
            Math.floorMod(variantIndex, 3)
        } else {
            0
        }

        suspend fun loadSlot(slot: Int): String? {
            val variantCache = File(effectsDir, "${key}_v${slot}.json")
            val legacyCache = if (slot == 0) File(effectsDir, "$key.json") else null
            for (cacheFile in listOfNotNull(variantCache, legacyCache)) {
                if (cacheFile.isFile && cacheFile.length() >= 32L) {
                    val json = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
                    if (json != null && isValidLottieJson(json)) return json
                    runCatching { cacheFile.delete() }
                }
            }

            val candidates = LinkedHashSet<String>()
            if (manifestVariants.isNotEmpty() && slot < manifestVariants.size) {
                manifestVariants[slot].forEach { rel ->
                    candidates.addAll(expandRelativeAssetUrls(rel, EmojiMessageHelper.EFFECTS_BASE_URLS))
                }
            } else {
                EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji).forEach { candidateKey ->
                    effectsIndex[candidateKey]?.forEach { rel ->
                        candidates.addAll(expandRelativeAssetUrls(rel, EmojiMessageHelper.EFFECTS_BASE_URLS))
                    }
                }
                candidates.add("${EmojiMessageHelper.EFFECTS_BASE_URLS[0]}/lottie/$key/$slot.json")
                candidates.add("${EmojiMessageHelper.EFFECTS_BASE_URLS[0]}/tgs/$key/$slot.tgs")
                candidates.add("${EmojiMessageHelper.EFFECTS_BASE_URLS[1]}/lottie/$key/$slot.json")
            }

            for (url in candidates) {
                when (val fetched = fetchBytes(url)) {
                    is FetchOutcome.Bytes -> {
                        val json = decodeLottieOrTgs(fetched.data)
                        if (json != null) {
                            writeAtomically(variantCache, json.toByteArray(Charsets.UTF_8))
                            return json
                        }
                    }
                    FetchOutcome.NotFound, FetchOutcome.NetworkFailure -> Unit
                }
            }
            return null
        }

        loadSlot(targetSlot)?.let { return it }
        if (targetSlot != 0) {
            loadSlot(0)?.let { return it }
        }
        notFoundEffects.add(key)
        return null
    }

    private suspend fun ensureRegistryLoaded(cacheDir: File) {
        if (registryLoaded) return
        registryMutex.withLock {
            if (registryLoaded) return
            val emojisCache = File(cacheDir, "_telemoji_emojis.json")
            val flagsCache = File(cacheDir, "_telemoji_flags.json")

            val emojisText = loadCachedOrFetchText(
                cacheFile = emojisCache,
                urls = EmojiMessageHelper.REGISTRY_ENDPOINTS.filter { it.endsWith("emojis.json") }
            )
            if (!emojisText.isNullOrBlank()) {
                parseRegistryJsonInto(emojisText, registryIndex)
            }

            val flagsText = loadCachedOrFetchText(
                cacheFile = flagsCache,
                urls = EmojiMessageHelper.REGISTRY_ENDPOINTS.filter { it.endsWith("flags.json") }
            )
            if (!flagsText.isNullOrBlank()) {
                parseRegistryJsonInto(flagsText, registryIndex)
            }
            if (!emojisText.isNullOrBlank() || !flagsText.isNullOrBlank()) {
                registryLoaded = true
            }
        }
    }

    private suspend fun ensureEffectsManifestLoaded(effectsDir: File) {
        if (effectsManifestLoaded) return
        effectsManifestMutex.withLock {
            if (effectsManifestLoaded) return
            val manifestFile = File(effectsDir, "_effects_manifest.json")
            val text = loadCachedOrFetchText(
                cacheFile = manifestFile,
                urls = EmojiMessageHelper.EFFECTS_MANIFEST_URLS
            )
            if (!text.isNullOrBlank()) {
                parseEffectsManifestInto(text, effectsIndex, effectsVariantsIndex)
                effectsManifestLoaded = true
            }
        }
    }

    private fun loadCachedOrFetchText(cacheFile: File, urls: List<String>): String? {
        val now = System.currentTimeMillis()
        if (cacheFile.isFile && cacheFile.length() > 2L && (now - cacheFile.lastModified()) < REGISTRY_TTL_MS) {
            val existing = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!existing.isNullOrBlank() && (existing.trimStart().startsWith("{") || existing.trimStart().startsWith("["))) {
                return existing
            }
        }
        for (url in urls) {
            val outcome = fetchBytes(url)
            if (outcome is FetchOutcome.Bytes) {
                val text = outcome.data.toString(Charsets.UTF_8).trim()
                if (text.startsWith("{") || text.startsWith("[")) {
                    writeAtomically(cacheFile, outcome.data)
                    return text
                }
            }
        }
        // Return stale cache if offline
        return if (cacheFile.isFile) runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    private fun buildRegistryMatches(emoji: String): Set<TelegramRegistryPaths> {
        val keyCandidates = EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)
        val stripped = EmojiMessageHelper.stripVariationSelectors(emoji)
        val registryMatches = LinkedHashSet<TelegramRegistryPaths>()
        registryIndex[emoji]?.let(registryMatches::add)
        registryIndex[stripped]?.let(registryMatches::add)
        keyCandidates.forEach { k ->
            registryIndex[k]?.let(registryMatches::add)
            registryIndex[k.uppercase(Locale.US)]?.let(registryMatches::add)
        }
        return registryMatches
    }

    private fun buildRegistryLottieUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        for (entry in buildRegistryMatches(emoji)) {
            entry.lottiePaths.forEach { rel ->
                urls.addAll(expandRelativeAssetUrls(rel, EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS))
            }
            entry.tgsPaths.forEach { rel ->
                urls.addAll(expandRelativeAssetUrls(rel, EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS))
            }
        }
        return urls.toList()
    }

    private fun buildRegistryWebpUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        for (entry in buildRegistryMatches(emoji)) {
            entry.webpPaths.forEach { rel ->
                urls.addAll(expandRelativeAssetUrls(rel, EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS))
            }
        }
        return urls.toList()
    }

    internal fun buildDirectLottieCandidateUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        val keyCandidates = EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)

        preferredLottiePattern?.let { pattern ->
            keyCandidates.forEach { k ->
                urls.add(pattern.replace("{KEY}", "${k}_1"))
                urls.add(pattern.replace("{KEY}", k))
            }
        }
        preferredTgsPattern?.let { pattern ->
            keyCandidates.forEach { k ->
                urls.add(pattern.replace("{KEY}", "${k}_1"))
                urls.add(pattern.replace("{KEY}", k))
            }
        }

        val baseKey = EmojiMessageHelper.emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        val baseKeyWithVs = EmojiMessageHelper.emojiToTelegramUnicodeId(emoji, includeVs16 = true, separator = "-")
        val keys = listOf(baseKey, baseKeyWithVs).distinct().filter { it.isNotBlank() }

        for (k in keys) {
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/lottie/animated/${k}_1.json")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/tgs/animated/${k}_1.tgs")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[1]}/lottie/animated/${k}_1.json")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[1]}/tgs/animated/${k}_1.tgs")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/lottie/reactions/${k}_1.json")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/lottie/animated/$k.json")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/tgs/animated/$k.tgs")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[2]}/lottie/animated/$k.json")
        }

        val baseNoTone = EmojiMessageHelper.emojiToTelegramUnicodeId(
            emoji,
            includeVs16 = false,
            separator = "-",
            stripSkinTone = true
        )
        if (baseNoTone.isNotBlank() && baseNoTone != baseKey && baseNoTone != baseKeyWithVs) {
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/lottie/animated/${baseNoTone}_1.json")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/tgs/animated/${baseNoTone}_1.tgs")
            urls.add("${EmojiMessageHelper.TELEMOJI_LOTTIE_BASE_URLS[0]}/lottie/animated/$baseNoTone.json")
        }

        return urls.toList()
    }

    internal fun buildNotoLottieCandidateUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        for (hex in buildNotoHexCandidates(emoji)) {
            urls.add("${EmojiMessageHelper.NOTO_ANIMATED_BASE_URL}/$hex/lottie.json")
        }
        return urls.toList()
    }

    internal fun buildNotoWebpCandidateUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        for (hex in buildNotoHexCandidates(emoji)) {
            urls.add("${EmojiMessageHelper.NOTO_ANIMATED_BASE_URL}/$hex/512.webp")
        }
        return urls.toList()
    }

    private fun buildNotoHexCandidates(emoji: String): List<String> {
        val out = LinkedHashSet<String>(3)
        val rawHex = EmojiMessageHelper.emojiToCodepointSequence(emoji)
        if (rawHex.isNotBlank()) out.add(rawHex)
        val noPadParts = rawHex.split('_').filter { it.isNotBlank() }.map { it.trimStart('0').ifEmpty { "0" } }
        val compactHex = noPadParts.joinToString("_")
        if (compactHex.isNotBlank()) out.add(compactHex)
        val baseNoTone = EmojiMessageHelper.emojiToTelegramUnicodeId(
            emoji,
            includeVs16 = false,
            separator = "_",
            stripSkinTone = true
        ).replace("U+", "").lowercase(Locale.US)
        if (baseNoTone.isNotBlank()) out.add(baseNoTone)
        return out.toList()
    }

    internal fun buildDirectWebpCandidateUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        val keyCandidates = EmojiMessageHelper.telegramUnicodeKeyCandidates(emoji)

        preferredWebpPattern?.let { pattern ->
            keyCandidates.forEach { k ->
                urls.add(pattern.replace("{KEY}", "${k}_1"))
                urls.add(pattern.replace("{KEY}", k))
            }
        }

        val baseKey = EmojiMessageHelper.emojiToTelegramUnicodeId(emoji, includeVs16 = false, separator = "-")
        val baseKeyWithVs = EmojiMessageHelper.emojiToTelegramUnicodeId(emoji, includeVs16 = true, separator = "-")
        val keys = listOf(baseKey, baseKeyWithVs).distinct().filter { it.isNotBlank() }

        for (k in keys) {
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/animated/${k}_1.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/reactions/${k}_1.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/animated/$k.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/reactions/$k.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/flags/$k.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/$k.webp")
        }

        val baseNoTone = EmojiMessageHelper.emojiToTelegramUnicodeId(
            emoji,
            includeVs16 = false,
            separator = "-",
            stripSkinTone = true
        )
        if (baseNoTone.isNotBlank() && baseNoTone != baseKey && baseNoTone != baseKeyWithVs) {
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/animated/${baseNoTone}_1.webp")
            urls.add("${EmojiMessageHelper.TELEMOJI_WEBP_BASE_URLS[0]}/webp/animated/$baseNoTone.webp")
        }

        return urls.toList()
    }

    private fun buildWebpCandidateUrls(emoji: String): List<String> {
        val urls = LinkedHashSet<String>()
        urls.addAll(buildRegistryWebpUrls(emoji))
        urls.addAll(buildDirectWebpCandidateUrls(emoji))
        urls.addAll(buildNotoWebpCandidateUrls(emoji))
        return urls.toList()
    }

    private fun expandRelativeAssetUrls(pathOrUrl: String, bases: List<String>): List<String> {
        val trimmed = pathOrUrl.trim()
        if (trimmed.isBlank()) return emptyList()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return listOf(trimmed)
        }
        val clean = trimmed.removePrefix("./").removePrefix("/")
        return bases.map { base -> "$base/$clean" }
    }

    private fun rememberWorkingPattern(url: String, isLottie: Boolean, isTgs: Boolean) {
        val marker = url.substringAfterLast('/', "").substringBeforeLast('.', "")
        if (marker.isBlank()) return
        val template = url.replace("/$marker.", "/{KEY}.")
        when {
            isTgs -> if (preferredTgsPattern == null) preferredTgsPattern = template
            isLottie -> if (preferredLottiePattern == null) preferredLottiePattern = template
            else -> if (preferredWebpPattern == null) preferredWebpPattern = template
        }
    }

    internal fun decodeLottieOrTgs(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val text = if (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) {
            gunzipToUtf8(bytes) ?: return null
        } else {
            bytes.toString(Charsets.UTF_8)
        }
        return if (isValidLottieJson(text)) text else null
    }

    internal fun gunzipToUtf8(bytes: ByteArray): String? {
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = gzip.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_UNZIPPED_LOTTIE_BYTES) return null
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrNull()
    }

    internal fun isValidLottieJson(text: String): Boolean {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{")) return false
        if (trimmed.startsWith("version https://git-lfs")) return false
        return trimmed.contains("\"layers\"") &&
            (trimmed.contains("\"v\"") || trimmed.contains("\"fr\"") || trimmed.contains("\"op\""))
    }

    internal fun isValidWebpHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
    }

    internal fun parseRegistryJsonInto(
        rawJson: String,
        target: MutableMap<String, TelegramRegistryPaths>
    ) {
        runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.startsWith("[")) {
                collectRegistryArray(JSONArray(trimmed), target)
            } else if (trimmed.startsWith("{")) {
                collectRegistryObject(JSONObject(trimmed), null, target)
            }
        }
    }

    private fun collectRegistryArray(
        array: JSONArray,
        target: MutableMap<String, TelegramRegistryPaths>
    ) {
        for (i in 0 until array.length()) {
            when (val item = array.opt(i)) {
                is JSONObject -> collectRegistryObject(item, null, target)
                is JSONArray -> collectRegistryArray(item, target)
            }
        }
    }

    private fun collectRegistryObject(
        obj: JSONObject,
        parentKey: String?,
        target: MutableMap<String, TelegramRegistryPaths>
    ) {
        val lottieList = mutableListOf<String>()
        val tgsList = mutableListOf<String>()
        val webpList = mutableListOf<String>()

        val categoryHint = obj.optString("category", "").trim().lowercase(Locale.US)
        val subFolder = when {
            categoryHint.contains("reaction") -> "reactions"
            categoryHint.contains("flag") -> "flags"
            else -> "animated"
        }

        fun addPathCandidate(value: String?) {
            val v = value?.trim().orEmpty()
            if (v.isBlank()) return
            val hasSlash = v.contains('/')
            when {
                v.endsWith(".json", ignoreCase = true) -> {
                    if (hasSlash) lottieList.add(v) else lottieList.add("lottie/$subFolder/$v")
                }
                v.endsWith(".tgs", ignoreCase = true) -> {
                    if (hasSlash) tgsList.add(v) else tgsList.add("tgs/$subFolder/$v")
                }
                v.endsWith(".webp", ignoreCase = true) -> {
                    if (hasSlash) {
                        webpList.add(v)
                    } else {
                        val base = v.removeSuffix(".webp")
                        lottieList.add("lottie/$subFolder/$base.json")
                        tgsList.add("tgs/$subFolder/$base.tgs")
                        webpList.add("webp/$subFolder/$v")
                    }
                }
            }
        }

        listOf("file_lottie", "lottie", "json", "lottieUrl", "jsonUrl", "lottie_url", "lottiePath").forEach {
            addPathCandidate(obj.optString(it, ""))
        }
        listOf("file_tgs", "tgs", "tgsUrl", "tgs_url", "tgsPath").forEach {
            addPathCandidate(obj.optString(it, ""))
        }
        listOf("file_webp", "webp", "webpUrl", "webp_url", "webpPath", "animated", "url", "path", "file").forEach {
            addPathCandidate(obj.optString(it, ""))
        }
        listOf("files", "formats", "paths", "assets").forEach { nestedName ->
            obj.optJSONObject(nestedName)?.let { nested ->
                nested.keys().forEach { k ->
                    addPathCandidate(nested.optString(k, ""))
                }
            }
        }

        val hasDirectAssets = lottieList.isNotEmpty() || tgsList.isNotEmpty() || webpList.isNotEmpty()
        if (hasDirectAssets) {
            val keys = LinkedHashSet<String>()
            parentKey?.takeIf { it.isNotBlank() }?.let(keys::add)
            listOf("emoji", "char", "unicode", "emoji_code", "code", "codepoint", "codepoints", "id").forEach { field ->
                val rawVal = obj.optString(field, "").trim()
                if (rawVal.isNotBlank() && rawVal != "null") {
                    keys.add(rawVal)
                    keys.add(rawVal.uppercase(Locale.US))
                    val stripped = EmojiMessageHelper.stripVariationSelectors(rawVal)
                    if (stripped.isNotBlank()) keys.add(stripped)
                }
            }
            val newPaths = TelegramRegistryPaths(
                lottiePaths = lottieList.distinct(),
                tgsPaths = tgsList.distinct(),
                webpPaths = webpList.distinct()
            )
            keys.forEach { key ->
                val existing = target[key]
                target[key] = if (existing == null) {
                    prioritizeRegistryPaths(newPaths)
                } else {
                    prioritizeRegistryPaths(
                        TelegramRegistryPaths(
                            lottiePaths = (existing.lottiePaths + newPaths.lottiePaths).distinct(),
                            tgsPaths = (existing.tgsPaths + newPaths.tgsPaths).distinct(),
                            webpPaths = (existing.webpPaths + newPaths.webpPaths).distinct()
                        )
                    )
                }
            }
        }

        // Recurse into child containers (handles category maps & wrapper objects like {"emojis": [...]})
        val iter = obj.keys()
        while (iter.hasNext()) {
            val key = iter.next()
            if (key == "files" || key == "formats" || key == "paths" || key == "assets") continue
            when (val child = obj.opt(key)) {
                is JSONObject -> collectRegistryObject(child, key, target)
                is JSONArray -> collectRegistryArray(child, target)
            }
        }
    }

    private fun prioritizeRegistryPaths(paths: TelegramRegistryPaths): TelegramRegistryPaths {
        fun rankPath(p: String): Int {
            val lower = p.lowercase(Locale.US)
            val folderRank = when {
                lower.contains("/animated/") -> 0
                lower.contains("/reactions/") -> 1
                lower.contains("/generic_anim/") -> 2
                lower.contains("/flags/") -> 3
                lower.contains("/default_status/") || lower.contains("/status/") -> 4
                lower.contains("/dice/") -> 5
                lower.contains("/premium_gifts/") -> 6
                lower.contains("/topic_icons/") -> 9
                else -> 7
            }
            val variantRank = if (lower.contains("_1.")) 0 else 1
            return folderRank * 10 + variantRank
        }
        return TelegramRegistryPaths(
            lottiePaths = paths.lottiePaths.sortedBy(::rankPath),
            tgsPaths = paths.tgsPaths.sortedBy(::rankPath),
            webpPaths = paths.webpPaths.sortedBy(::rankPath)
        )
    }

    internal fun parseEffectsManifestInto(
        rawJson: String,
        target: MutableMap<String, List<String>>,
        variantsTarget: MutableMap<String, List<List<String>>>? = null
    ) {
        runCatching {
            val root = JSONObject(rawJson)
            val keys = root.keys()
            while (keys.hasNext()) {
                val emojiKey = keys.next()
                val arr = root.optJSONArray(emojiKey) ?: continue
                val paths = mutableListOf<String>()
                val variantGroups = mutableListOf<List<String>>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val fileObj = item.optJSONObject("file") ?: item
                    val lottie = fileObj.optString("lottie", "").trim()
                    val tgs = fileObj.optString("tgs", "").trim()
                    val group = mutableListOf<String>()
                    if (lottie.isNotBlank()) {
                        paths.add(lottie)
                        group.add(lottie)
                    }
                    if (tgs.isNotBlank()) {
                        paths.add(tgs)
                        group.add(tgs)
                    }
                    if (group.isNotEmpty()) {
                        variantGroups.add(group.distinct())
                    }
                }
                if (paths.isNotEmpty()) {
                    target[emojiKey] = paths.distinct()
                    target[emojiKey.uppercase(Locale.US)] = paths.distinct()
                }
                if (variantsTarget != null && variantGroups.isNotEmpty()) {
                    variantsTarget[emojiKey] = variantGroups
                    variantsTarget[emojiKey.uppercase(Locale.US)] = variantGroups
                }
            }
        }
    }

    private sealed class FetchOutcome {
        data class Bytes(val data: ByteArray) : FetchOutcome()
        data object NotFound : FetchOutcome()
        data object NetworkFailure : FetchOutcome()
    }

    private fun fetchBytes(url: String): FetchOutcome {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json,application/octet-stream,image/webp,*/*")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 || response.code == 410 -> FetchOutcome.NotFound
                    response.isSuccessful -> {
                        val bytes = response.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            FetchOutcome.Bytes(bytes)
                        } else {
                            FetchOutcome.NetworkFailure
                        }
                    }
                    else -> FetchOutcome.NetworkFailure
                }
            }
        } catch (_: Throwable) {
            FetchOutcome.NetworkFailure
        }
    }

    private fun writeAtomically(targetFile: File, data: ByteArray) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${Thread.currentThread().id}.tmp")
            tmpFile.writeBytes(data)
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    fun clearMemoryCacheForTest() {
        notFoundKeys.clear()
        failedLottieKeys.clear()
        notFoundEffects.clear()
        registryIndex.clear()
        effectsIndex.clear()
        effectsVariantsIndex.clear()
        registryLoaded = false
        effectsManifestLoaded = false
        preferredLottiePattern = null
        preferredTgsPattern = null
        preferredWebpPattern = null
    }
}
