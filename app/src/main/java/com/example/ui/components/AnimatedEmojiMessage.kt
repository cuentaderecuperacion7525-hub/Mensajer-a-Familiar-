package com.example.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.data.model.ChatMessageEntity
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.MessageType
import com.example.ui.theme.LocalDarkTheme
import com.example.util.DecodedStatusReply
import com.example.util.EmojiMessageHelper
import com.example.util.MessageFormatter
import com.example.util.TelegramAnimatedEmojiLoader
import com.example.util.TelegramAnimatedEmojiSession
import com.example.util.TelegramEmojiLoadResult
import com.example.util.TimeFormatters
import com.example.util.parseHexColor
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Optional override for system reduce-motion setting (used in UI tests).
 */
val LocalReduceMotionOverride = staticCompositionLocalOf<Boolean?> { null }

/**
 * Optional override for loading Telegram animated emoji assets (used in UI tests).
 */
val LocalTelegramEmojiLoaderOverride =
    staticCompositionLocalOf<(suspend (Context, String) -> TelegramEmojiLoadResult)?> { null }

private val EmojiTimestampLight = Color(0xFF5B6270)
private val EmojiTimestampDark = Color(0xFFC4CAD6)

/**
 * Bubble-less presentation for emoji-only chat messages (1 to 3 emojis).
 * Renders Telegram Animated Emojis (vector Lottie JSON / TGS, with Telegram animated WebP
 * fallback) playing once on send, receive, or tap, with elastic squash-and-stretch physics,
 * interactive multi-variant particle/Lottie effects on tap, silent static fallback offline,
 * and strict respect for Android's reduce-motion setting.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiOnlyMessageContent(
    message: ChatMessageEntity,
    emojis: List<String>,
    isMine: Boolean,
    isGroupChat: Boolean,
    sender: FamilyMemberEntity?,
    repliedMessage: ChatMessageEntity?,
    repliedSenderName: String?,
    isMultiSelectMode: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onReplyClick: (String) -> Unit,
    activeMemberId: String = "",
    decodedStatusReply: DecodedStatusReply? = null
) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val reduceMotionOverride = LocalReduceMotionOverride.current
    val reduceMotion = remember(context, reduceMotionOverride) {
        reduceMotionOverride ?: EmojiMessageHelper.isReduceMotionEnabled(context)
    }

    val shouldAutoPlayOnAppear = !reduceMotion
    val isFreshMessage = remember(message.id) {
        kotlin.math.abs(System.currentTimeMillis() - message.timestamp) < 15_000L
    }
    var replayTrigger by remember(message.id) { mutableIntStateOf(0) }

    val emojiSizeDp = EmojiMessageHelper.emojiDisplaySizeDp(emojis.size).dp
    val contentAlign = if (isMine) Alignment.End else Alignment.Start
    val metaPillBg = if (dark) Color.Black.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.65f)
    val metaTextColor = if (dark) EmojiTimestampDark else EmojiTimestampLight

    Column(
        horizontalAlignment = contentAlign,
        modifier = Modifier
            .widthIn(max = 310.dp)
            .combinedClickable(
                onClick = {
                    if (isMultiSelectMode) {
                        onToggleSelect()
                    } else if (!reduceMotion) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        replayTrigger++
                    }
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("emoji_only_message_${message.id}")
    ) {
        if (!message.forwardedFromName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = metaPillBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward,
                        contentDescription = null,
                        tint = metaTextColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Reenviado de ${message.forwardedFromName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = metaTextColor
                    )
                }
            }
        }

        if (isGroupChat && !isMine && sender != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = metaPillBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                Text(
                    text = "${sender.avatarEmoji} ${sender.name}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = parseHexColor(sender.avatarColorHex),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        if (decodedStatusReply != null) {
            StatusReplyQuoteCard(
                decoded = decodedStatusReply,
                activeMemberId = activeMemberId,
                isMine = isMine,
                dark = dark,
                onWallpaper = true,
                modifier = Modifier
                    .widthIn(min = 200.dp, max = 260.dp)
                    .padding(bottom = 5.dp)
            )
        }

        if (repliedMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (dark) Color(0xFF1F2430).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.88f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .widthIn(min = 120.dp, max = 260.dp)
                    .padding(bottom = 5.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onReplyClick(repliedMessage.id) }
            ) {
                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = repliedSenderName ?: "Mensaje",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val snippet = when (repliedMessage.type) {
                            MessageType.IMAGE -> "📷 Foto"
                            MessageType.VIDEO -> "🎬 Video"
                            MessageType.VOICE -> "🎤 Nota de voz"
                            MessageType.LOCATION -> "📍 ${repliedMessage.locationName ?: "Ubicación"}"
                            MessageType.DOCUMENT -> "📄 ${repliedMessage.fileName ?: "Documento"}"
                            MessageType.POLL -> "📊 ${repliedMessage.pollQuestion ?: "Encuesta"}"
                            MessageType.DELETED -> "Mensaje eliminado"
                            MessageType.TEXT -> MessageFormatter.stripMarkdownForPreview(repliedMessage.text)
                        }
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(vertical = 2.dp)
                .testTag("emoji_only_row_${message.id}")
        ) {
            emojis.forEachIndexed { index, emoji ->
                AnimatedTelegramEmojiGlyph(
                    messageId = message.id,
                    emoji = emoji,
                    index = index,
                    sizeDp = emojiSizeDp,
                    reduceMotion = reduceMotion,
                    shouldAutoPlay = shouldAutoPlayOnAppear,
                    showEntrancePop = isFreshMessage,
                    replayTrigger = replayTrigger,
                    modifier = Modifier.testTag("emoji_only_glyph_${message.id}_$index")
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(metaPillBg)
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("emoji_only_meta_${message.id}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (message.isEdited) {
                    Text(
                        text = "editado",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = metaTextColor
                    )
                }
                Text(
                    text = TimeFormatters.formatHourMinute(message.timestamp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = metaTextColor
                )
                if (isMine) {
                    MessageStatusIcon(status = message.status)
                }
            }
        }
    }
}

private class WebpPlaybackTracker(val messageId: String) {
    var pendingInitialStart: Boolean = false
    var initialStarted: Boolean = false
    var wasDetachedAfterStart: Boolean = false
    var pendingReplayTrigger: Int = 0
    var lastHandledReplayTrigger: Int = 0
    var activeDrawable: AnimatedImageDrawable? = null
    var onReattachAfterDetach: (() -> Unit)? = null
}

private fun triggerWebpOnceIfAttached(imageView: View, tracker: WebpPlaybackTracker) {
    if (!imageView.isAttachedToWindow || !imageView.isLaidOut || imageView.width <= 0 || imageView.height <= 0) {
        return
    }
    val anim = tracker.activeDrawable ?: return
    anim.repeatCount = 0
    if (tracker.pendingReplayTrigger > tracker.lastHandledReplayTrigger) {
        tracker.lastHandledReplayTrigger = tracker.pendingReplayTrigger
        tracker.pendingInitialStart = false
        tracker.initialStarted = true
        TelegramAnimatedEmojiSession.markPlayed(tracker.messageId)
        anim.stop()
        anim.start()
        imageView.invalidate()
    } else if (tracker.pendingInitialStart) {
        tracker.pendingInitialStart = false
        tracker.initialStarted = true
        TelegramAnimatedEmojiSession.markPlayed(tracker.messageId)
        anim.stop()
        anim.start()
        imageView.invalidate()
    }
}

@Composable
private fun AnimatedTelegramEmojiGlyph(
    messageId: String,
    emoji: String,
    index: Int,
    sizeDp: Dp,
    reduceMotion: Boolean,
    shouldAutoPlay: Boolean,
    showEntrancePop: Boolean = true,
    replayTrigger: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customLoader = LocalTelegramEmojiLoaderOverride.current

    var loadResult by remember(messageId, emoji) {
        mutableStateOf<TelegramEmojiLoadResult?>(null)
    }
    var asyncEffectJson by remember(messageId, emoji) {
        mutableStateOf<String?>(null)
    }
    var loadedEffectTrigger by remember(messageId, emoji) {
        mutableIntStateOf(-1)
    }
    var decodedWebpDrawable by remember(messageId, emoji, reduceMotion) {
        mutableStateOf<Drawable?>(null)
    }
    var reattachTrigger by remember(messageId, emoji) { mutableIntStateOf(0) }
    val effectiveReplayTrigger = replayTrigger + reattachTrigger
    val webpTracker = remember(messageId, emoji, reduceMotion) {
        WebpPlaybackTracker(messageId)
    }.apply {
        onReattachAfterDetach = {
            if (!reduceMotion) {
                reattachTrigger++
            }
        }
    }

    // Telegram-style elastic squash & stretch + slight playful tilt + one-shot gesture fallback
    val scaleXAnim = remember(messageId, emoji) { Animatable(1f) }
    val scaleYAnim = remember(messageId, emoji) { Animatable(1f) }
    val rotationAnim = remember(messageId, emoji) { Animatable(0f) }
    val translationYAnim = remember(messageId, emoji) { Animatable(0f) }
    val burstProgress = remember(messageId, emoji) { Animatable(0f) }
    var burstActive by remember(messageId, emoji) { mutableStateOf(false) }
    var hasPlayedInitialMotion by remember(messageId, emoji) { mutableStateOf(false) }
    var didEntrancePop by remember(messageId, emoji) { mutableStateOf(false) }
    var lastHandledMotionReplay by remember(messageId, emoji) { mutableIntStateOf(0) }
    var lastHandledUserTap by remember(messageId, emoji) { mutableIntStateOf(0) }

    val supportsAnimatedImageDrawable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    // Load Telegram animated emoji asset (Telegram rlottie-rendered Animated WebP primary on Android 9+, TGS/Lottie fallback) off main thread
    LaunchedEffect(messageId, emoji) {
        val fetched = if (customLoader != null) {
            customLoader(context, emoji)
        } else {
            TelegramAnimatedEmojiLoader.loadAnimatedEmoji(context, emoji)
        }

        if (fetched is TelegramEmojiLoadResult.WebpReady && !reduceMotion && supportsAnimatedImageDrawable) {
            val drawable = decodeAnimatedWebp(fetched.file)
            if (drawable != null) {
                decodedWebpDrawable = drawable
                loadResult = fetched
            } else {
                runCatching { fetched.file.delete() }
                decodedWebpDrawable = null
                loadResult = TelegramEmojiLoadResult.NetworkError
            }
        } else {
            decodedWebpDrawable = null
            loadResult = fetched
        }
    }

    // Re-decode fresh AnimatedImageDrawable from disk cache on tap replay or scroll re-attach so Frame-0 playback is guaranteed on every OEM
    LaunchedEffect(loadResult, effectiveReplayTrigger, reduceMotion) {
        if (effectiveReplayTrigger <= 0 || reduceMotion || !supportsAnimatedImageDrawable) return@LaunchedEffect
        val webpReady = loadResult as? TelegramEmojiLoadResult.WebpReady ?: return@LaunchedEffect
        val fresh = decodeAnimatedWebp(webpReady.file)
        if (fresh != null) {
            decodedWebpDrawable = fresh
        }
    }

    // Fetch Telegram interactive effect overlay independently (cycling variants on tap) without delaying emoji playback
    LaunchedEffect(messageId, emoji, reduceMotion, replayTrigger) {
        if (customLoader == null && !reduceMotion && TelegramAnimatedEmojiLoader.hasAnyInteractiveEffect(emoji)) {
            val fetchedEffect = TelegramAnimatedEmojiLoader.loadEffectLottie(
                context = context,
                emoji = emoji,
                variantIndex = replayTrigger
            )
            if (fetchedEffect != null) {
                asyncEffectJson = fetchedEffect
                loadedEffectTrigger = replayTrigger
            }
        } else {
            asyncEffectJson = null
            loadedEffectTrigger = -1
        }
    }

    // Immediate spring entrance pop + playful tilt at 0ms when newly sent/received so motion starts right away
    LaunchedEffect(messageId, emoji, shouldAutoPlay, showEntrancePop, reduceMotion) {
        if (!reduceMotion && shouldAutoPlay && showEntrancePop && !didEntrancePop) {
            didEntrancePop = true
            val dir = if (index % 2 == 0) 1f else -1f
            scaleXAnim.snapTo(0.62f)
            scaleYAnim.snapTo(0.62f)
            rotationAnim.snapTo(6f * dir)
            coroutineScope {
                launch {
                    scaleXAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                launch {
                    scaleYAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                launch {
                    rotationAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        }
    }

    // Trigger Telegram squash-and-stretch + expressive one-shot fallback + thematic burst on send/receive/scroll/tap
    LaunchedEffect(loadResult, reduceMotion, effectiveReplayTrigger) {
        if (reduceMotion) {
            scaleXAnim.snapTo(1f)
            scaleYAnim.snapTo(1f)
            rotationAnim.snapTo(0f)
            translationYAnim.snapTo(0f)
            burstActive = false
            burstProgress.snapTo(0f)
            return@LaunchedEffect
        }

        val current = loadResult ?: return@LaunchedEffect
        val isTapReplay = replayTrigger > lastHandledUserTap
        val isReattachReplay = effectiveReplayTrigger > lastHandledMotionReplay
        val shouldRunInitial = !hasPlayedInitialMotion && shouldAutoPlay
        if (!isTapReplay && !isReattachReplay && !shouldRunInitial) return@LaunchedEffect

        if (isTapReplay) {
            lastHandledUserTap = replayTrigger
        }
        if (isReattachReplay) {
            lastHandledMotionReplay = effectiveReplayTrigger
        }
        hasPlayedInitialMotion = true
        val usesFallbackGlyph = current !is TelegramEmojiLoadResult.LottieReady &&
            decodedWebpDrawable !is AnimatedImageDrawable
        if (usesFallbackGlyph) {
            TelegramAnimatedEmojiSession.markPlayed(messageId)
        }
        val hasRealLottieEffect = when (current) {
            is TelegramEmojiLoadResult.LottieReady -> !(asyncEffectJson ?: current.effectJson).isNullOrBlank()
            is TelegramEmojiLoadResult.WebpReady -> !(asyncEffectJson ?: current.effectJson).isNullOrBlank()
            else -> !asyncEffectJson.isNullOrBlank()
        }
        val showParticles = !hasRealLottieEffect &&
            particleKindForEmoji(emoji) != null &&
            (isTapReplay || EmojiMessageHelper.hasInteractiveEffect(emoji)) &&
            current != TelegramEmojiLoadResult.NetworkError

        coroutineScope {
            if (usesFallbackGlyph) {
                val preset = idlePresetForEmoji(emoji)
                val dir = if ((index + replayTrigger) % 2 == 0) 1f else -1f
                when (preset) {
                    TelegramIdlePreset.HEARTBEAT -> {
                        launch {
                            scaleXAnim.animateTo(1.26f, tween(150, easing = FastOutSlowInEasing))
                            scaleXAnim.animateTo(0.96f, tween(130, easing = FastOutSlowInEasing))
                            scaleXAnim.animateTo(1.18f, tween(140, easing = FastOutSlowInEasing))
                            scaleXAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            scaleYAnim.animateTo(1.26f, tween(150, easing = FastOutSlowInEasing))
                            scaleYAnim.animateTo(0.96f, tween(130, easing = FastOutSlowInEasing))
                            scaleYAnim.animateTo(1.18f, tween(140, easing = FastOutSlowInEasing))
                            scaleYAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            rotationAnim.animateTo(7f * dir, tween(180))
                            rotationAnim.animateTo(-5f * dir, tween(180))
                            rotationAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                    }
                    TelegramIdlePreset.JOY_BOUNCE -> {
                        launch {
                            scaleXAnim.snapTo(1.18f)
                            scaleXAnim.animateTo(0.90f, tween(160, easing = FastOutSlowInEasing))
                            scaleXAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            scaleYAnim.snapTo(0.84f)
                            scaleYAnim.animateTo(1.16f, tween(160, easing = FastOutSlowInEasing))
                            scaleYAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            translationYAnim.animateTo(-0.14f, tween(180, easing = FastOutSlowInEasing))
                            translationYAnim.animateTo(0.03f, tween(150, easing = FastOutSlowInEasing))
                            translationYAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            rotationAnim.animateTo(11f * dir, tween(150))
                            rotationAnim.animateTo(-9f * dir, tween(170))
                            rotationAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                    }
                    TelegramIdlePreset.ENERGETIC_FLICKER -> {
                        launch {
                            scaleXAnim.animateTo(1.22f, tween(140, easing = FastOutSlowInEasing))
                            scaleXAnim.animateTo(0.94f, tween(130))
                            scaleXAnim.animateTo(1.12f, tween(130))
                            scaleXAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            scaleYAnim.animateTo(1.22f, tween(140, easing = FastOutSlowInEasing))
                            scaleYAnim.animateTo(0.94f, tween(130))
                            scaleYAnim.animateTo(1.12f, tween(130))
                            scaleYAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            translationYAnim.animateTo(-0.10f, tween(160))
                            translationYAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                    }
                    TelegramIdlePreset.TREMBLE -> {
                        launch {
                            scaleXAnim.animateTo(1.12f, tween(120))
                            scaleXAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                        launch {
                            scaleYAnim.animateTo(1.12f, tween(120))
                            scaleYAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                        launch {
                            repeat(3) { step ->
                                rotationAnim.animateTo(if (step % 2 == 0) 6f else -6f, tween(70))
                            }
                            rotationAnim.animateTo(0f, tween(120))
                        }
                    }
                    TelegramIdlePreset.PLAYFUL_FLOAT -> {
                        launch {
                            scaleXAnim.snapTo(if (isTapReplay) 1.20f else 0.78f)
                            scaleYAnim.snapTo(if (isTapReplay) 0.82f else 0.78f)
                            launch {
                                scaleXAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                            }
                            launch {
                                scaleYAnim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                            }
                        }
                        launch {
                            translationYAnim.animateTo(-0.10f, tween(200, easing = FastOutSlowInEasing))
                            translationYAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                        }
                        launch {
                            rotationAnim.animateTo(12f * dir, tween(190, easing = FastOutSlowInEasing))
                            rotationAnim.animateTo(-7f * dir, tween(180, easing = FastOutSlowInEasing))
                            rotationAnim.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                    }
                }
            } else if (isTapReplay) {
                // Elastic rubber-hose squash & stretch + micro-tilt on tap
                launch {
                    scaleXAnim.snapTo(1.22f)
                    scaleYAnim.snapTo(0.80f)
                    launch {
                        scaleXAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    launch {
                        scaleYAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
                launch {
                    val dir = if ((index + replayTrigger) % 2 == 0) 1f else -1f
                    rotationAnim.snapTo(8f * dir)
                    rotationAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }

            // Particle burst overlay (hearts, confetti, embers, sparkles) - always clears in finally even if cancelled
            if (showParticles) {
                launch {
                    burstActive = true
                    try {
                        burstProgress.snapTo(0f)
                        burstProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 720, easing = LinearEasing)
                        )
                    } finally {
                        burstActive = false
                    }
                }
            } else {
                burstActive = false
            }
        }
    }

    val nativeFontSp = when {
        sizeDp >= 90.dp -> 76.sp
        sizeDp >= 60.dp -> 50.sp
        else -> 38.sp
    }

    val currentResult = loadResult
    val activeWebp = if (!reduceMotion) decodedWebpDrawable else null
    val effectiveEffectJson = when (currentResult) {
        is TelegramEmojiLoadResult.LottieReady -> asyncEffectJson ?: currentResult.effectJson
        is TelegramEmojiLoadResult.WebpReady -> asyncEffectJson ?: currentResult.effectJson
        else -> asyncEffectJson
    }
    val effectiveEffectTrigger = if (asyncEffectJson != null) loadedEffectTrigger else replayTrigger

    // Telegram emoji messages rest calmly after their single playback instead of wobbling infinitely
    val idleMotion = rememberTelegramIdleMotionState(
        emoji = emoji,
        index = index,
        enabled = false
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .semantics { contentDescription = emoji }
    ) {
        when {
            currentResult is TelegramEmojiLoadResult.LottieReady -> {
                TelegramLottieEmojiPlayer(
                    messageId = messageId,
                    emoji = emoji,
                    lottieJson = currentResult.json,
                    effectJson = effectiveEffectJson,
                    sizeDp = sizeDp,
                    reduceMotion = reduceMotion,
                    shouldAutoPlay = shouldAutoPlay,
                    replayTrigger = effectiveReplayTrigger,
                    effectTrigger = effectiveEffectTrigger,
                    idleMotion = idleMotion,
                    verifyVisiblePixels = (customLoader == null),
                    onLottieParseError = {
                        if (customLoader == null) {
                            scope.launch {
                                val fallback = TelegramAnimatedEmojiLoader.loadAnimatedWebpFallback(context, emoji)
                                loadResult = fallback
                                if (fallback is TelegramEmojiLoadResult.WebpReady && !reduceMotion && supportsAnimatedImageDrawable) {
                                    val drawable = decodeAnimatedWebp(fallback.file)
                                    if (drawable != null) {
                                        decodedWebpDrawable = drawable
                                    } else {
                                        runCatching { fallback.file.delete() }
                                        loadResult = TelegramEmojiLoadResult.NetworkError
                                        decodedWebpDrawable = null
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.graphicsLayer {
                        if (!reduceMotion) {
                            scaleX = scaleXAnim.value
                            scaleY = scaleYAnim.value
                            rotationZ = rotationAnim.value
                        }
                    }
                )
            }

            activeWebp != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                val isStaticWebp = activeWebp !is AnimatedImageDrawable
                if (activeWebp is AnimatedImageDrawable) {
                    webpTracker.activeDrawable = activeWebp
                    if (shouldAutoPlay && webpTracker.lastHandledReplayTrigger == 0 && !webpTracker.initialStarted && !webpTracker.pendingInitialStart) {
                        webpTracker.pendingInitialStart = true
                    }
                    if (effectiveReplayTrigger > webpTracker.lastHandledReplayTrigger) {
                        webpTracker.pendingReplayTrigger = effectiveReplayTrigger
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            isClickable = false
                            isLongClickable = false
                            isFocusable = false
                            importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                                override fun onViewAttachedToWindow(v: View) {
                                    if (webpTracker.wasDetachedAfterStart) {
                                        webpTracker.wasDetachedAfterStart = false
                                        webpTracker.onReattachAfterDetach?.invoke()
                                    } else {
                                        v.postOnAnimation {
                                            triggerWebpOnceIfAttached(v, webpTracker)
                                        }
                                    }
                                }

                                override fun onViewDetachedFromWindow(v: View) {
                                    val anim = (v as? ImageView)?.drawable as? AnimatedImageDrawable
                                    anim?.stop()
                                    if (webpTracker.initialStarted) {
                                        webpTracker.wasDetachedAfterStart = true
                                    }
                                }
                            })
                            addOnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
                                if (right > left && bottom > top) {
                                    v.postOnAnimation {
                                        triggerWebpOnceIfAttached(v, webpTracker)
                                    }
                                }
                            }
                        }
                    },
                    update = { imageView ->
                        if (imageView.drawable !== activeWebp) {
                            imageView.setImageDrawable(activeWebp)
                        }
                        if (activeWebp is AnimatedImageDrawable) {
                            activeWebp.repeatCount = 0
                            if (reduceMotion) {
                                if (activeWebp.isRunning) activeWebp.stop()
                            } else {
                                imageView.postOnAnimation {
                                    triggerWebpOnceIfAttached(imageView, webpTracker)
                                }
                            }
                        }
                    },
                    onRelease = { imageView ->
                        (imageView.drawable as? AnimatedImageDrawable)?.stop()
                        imageView.setImageDrawable(null)
                    },
                    modifier = Modifier
                        .size(sizeDp)
                        .graphicsLayer {
                            if (!reduceMotion) {
                                scaleX = scaleXAnim.value * if (isStaticWebp) idleMotion.scaleX else 1f
                                scaleY = scaleYAnim.value * if (isStaticWebp) idleMotion.scaleY else 1f
                                rotationZ = rotationAnim.value + if (isStaticWebp) idleMotion.rotationZ else 0f
                                translationY = (translationYAnim.value + if (isStaticWebp) idleMotion.translationYRatio else 0f) * size.height
                                if (isStaticWebp) {
                                    translationX = idleMotion.translationXRatio * size.width
                                }
                            }
                        }
                )
                if (!effectiveEffectJson.isNullOrBlank() && !reduceMotion) {
                    TelegramEffectLottieOverlay(
                        messageId = messageId,
                        emoji = emoji,
                        effectJson = effectiveEffectJson,
                        sizeDp = sizeDp,
                        reduceMotion = reduceMotion,
                        shouldAutoPlay = shouldAutoPlay,
                        replayTrigger = replayTrigger,
                        effectTrigger = effectiveEffectTrigger
                    )
                }
            }

            else -> {
                Text(
                    text = emoji,
                    fontSize = nativeFontSp,
                    lineHeight = nativeFontSp * 1.1f,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.displayMedium.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    modifier = Modifier.graphicsLayer {
                        if (!reduceMotion) {
                            scaleX = scaleXAnim.value * idleMotion.scaleX
                            scaleY = scaleYAnim.value * idleMotion.scaleY
                            rotationZ = rotationAnim.value + idleMotion.rotationZ
                            translationX = idleMotion.translationXRatio * size.width
                            translationY = (translationYAnim.value + idleMotion.translationYRatio) * size.height
                        }
                    }
                )
            }
        }

        if (burstActive && !reduceMotion) {
            TelegramParticleBurstOverlay(
                emoji = emoji,
                progress = burstProgress.value,
                modifier = Modifier.requiredSize(sizeDp * 2.1f)
            )
        }
    }
}

private data class TelegramIdleMotionState(
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationZ: Float = 0f,
    val translationXRatio: Float = 0f,
    val translationYRatio: Float = 0f
)

private enum class TelegramIdlePreset {
    HEARTBEAT,
    JOY_BOUNCE,
    ENERGETIC_FLICKER,
    TREMBLE,
    PLAYFUL_FLOAT
}

private fun idlePresetForEmoji(emoji: String): TelegramIdlePreset {
    val clean = EmojiMessageHelper.stripVariationSelectors(emoji)
    return when {
        clean in setOf("❤", "💖", "💕", "💘", "💝", "😍", "🥰", "😘") -> TelegramIdlePreset.HEARTBEAT
        clean in setOf("😂", "🤣", "🥳", "🎉", "🎊", "👏", "😜", "😝") -> TelegramIdlePreset.JOY_BOUNCE
        clean in setOf("🔥", "❤‍🔥", "✨", "⭐", "🌟", "⚡", "🤩", "💯", "🤯") -> TelegramIdlePreset.ENERGETIC_FLICKER
        clean in setOf("😢", "😭", "🥺", "😱") -> TelegramIdlePreset.TREMBLE
        else -> TelegramIdlePreset.PLAYFUL_FLOAT
    }
}

@Composable
private fun rememberTelegramIdleMotionState(
    emoji: String,
    index: Int,
    enabled: Boolean
): TelegramIdleMotionState {
    if (!enabled) return TelegramIdleMotionState()

    val preset = remember(emoji) { idlePresetForEmoji(emoji) }
    val dir = if (index % 2 == 0) 1f else -1f
    val transition = rememberInfiniteTransition(label = "tg_idle_${preset.name}")

    return when (preset) {
        TelegramIdlePreset.HEARTBEAT -> {
            val beatScale by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1250
                        1.00f at 0
                        1.15f at 160 using FastOutSlowInEasing
                        1.01f at 320 using FastOutSlowInEasing
                        1.10f at 460 using FastOutSlowInEasing
                        1.00f at 680 using FastOutSlowInEasing
                        1.00f at 1250
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "heart_beat"
            )
            val sway by transition.animateFloat(
                initialValue = -3f * dir,
                targetValue = 3f * dir,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "heart_sway"
            )
            TelegramIdleMotionState(
                scaleX = beatScale,
                scaleY = beatScale,
                rotationZ = sway
            )
        }

        TelegramIdlePreset.JOY_BOUNCE -> {
            val stretch by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 900
                        0.0f at 0
                        1.0f at 260 using FastOutSlowInEasing
                        -0.5f at 520 using FastOutSlowInEasing
                        0.0f at 900
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "joy_stretch"
            )
            val rock by transition.animateFloat(
                initialValue = -6f * dir,
                targetValue = 6f * dir,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "joy_rock"
            )
            TelegramIdleMotionState(
                scaleX = 1f - stretch * 0.06f,
                scaleY = 1f + stretch * 0.09f,
                rotationZ = rock,
                translationYRatio = -stretch * 0.055f
            )
        }

        TelegramIdlePreset.ENERGETIC_FLICKER -> {
            val pulse by transition.animateFloat(
                initialValue = 0.96f,
                targetValue = 1.11f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "flicker_pulse"
            )
            val lift by transition.animateFloat(
                initialValue = 0.02f,
                targetValue = -0.045f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "flicker_lift"
            )
            TelegramIdleMotionState(
                scaleX = pulse,
                scaleY = pulse,
                rotationZ = (pulse - 1.035f) * 40f * dir,
                translationYRatio = lift
            )
        }

        TelegramIdlePreset.TREMBLE -> {
            val shiver by transition.animateFloat(
                initialValue = -0.025f * dir,
                targetValue = 0.025f * dir,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "tremble_x"
            )
            val bob by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0.035f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "tremble_y"
            )
            TelegramIdleMotionState(
                scaleX = 1.01f,
                scaleY = 0.99f,
                translationXRatio = shiver,
                translationYRatio = bob
            )
        }

        TelegramIdlePreset.PLAYFUL_FLOAT -> {
            val breath by transition.animateFloat(
                initialValue = 0.96f,
                targetValue = 1.07f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "float_breath"
            )
            val tilt by transition.animateFloat(
                initialValue = -4f * dir,
                targetValue = 4f * dir,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "float_tilt"
            )
            TelegramIdleMotionState(
                scaleX = breath,
                scaleY = breath,
                rotationZ = tilt,
                translationYRatio = (1f - breath) * 0.45f
            )
        }
    }
}

@Composable
private fun TelegramEffectLottieOverlay(
    messageId: String,
    emoji: String,
    effectJson: String,
    sizeDp: Dp,
    reduceMotion: Boolean,
    shouldAutoPlay: Boolean,
    replayTrigger: Int,
    effectTrigger: Int = replayTrigger
) {
    if (reduceMotion || effectJson.isBlank()) return
    val effectCompositionResult = rememberLottieComposition(
        spec = LottieCompositionSpec.JsonString(effectJson),
        cacheKey = "tg_effect_${emoji.hashCode()}_${effectJson.hashCode()}"
    )
    val effectComposition = effectCompositionResult.value
    val effectAnimatable = rememberLottieAnimatable()
    var lastHandledReplay by remember(messageId, emoji) { mutableIntStateOf(0) }
    var hasPlayedInitial by remember(messageId, emoji) { mutableStateOf(false) }

    LaunchedEffect(effectComposition, replayTrigger, effectTrigger, effectJson, shouldAutoPlay) {
        val comp = effectComposition ?: return@LaunchedEffect
        val triggerReady = effectTrigger == replayTrigger || effectTrigger < 0
        val isTapReplay = triggerReady && replayTrigger > lastHandledReplay
        val shouldRunInitial = replayTrigger == 0 && !hasPlayedInitial && shouldAutoPlay
        if (isTapReplay) {
            lastHandledReplay = replayTrigger
            hasPlayedInitial = true
            effectAnimatable.snapTo(composition = comp, progress = 0f)
            effectAnimatable.animate(
                composition = comp,
                iterations = 1,
                initialProgress = 0f,
                continueFromPreviousAnimate = false
            )
        } else if (shouldRunInitial) {
            hasPlayedInitial = true
            effectAnimatable.snapTo(composition = comp, progress = 0f)
            effectAnimatable.animate(
                composition = comp,
                iterations = 1,
                initialProgress = 0f,
                continueFromPreviousAnimate = false
            )
        }
    }

    if (effectComposition != null && effectAnimatable.isPlaying) {
        LottieAnimation(
            composition = effectComposition,
            progress = { effectAnimatable.progress },
            safeMode = true,
            modifier = Modifier.requiredSize(sizeDp * 2.1f)
        )
    }
}

private fun isLottieCompositionVisiblyDrawable(
    composition: com.airbnb.lottie.LottieComposition
): Boolean {
    if (composition.layers.isEmpty() || composition.bounds.isEmpty || composition.duration <= 0f) {
        return false
    }
    return runCatching {
        val size = 32
        val bitmap = android.graphics.Bitmap.createBitmap(
            size,
            size,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        val drawable = com.airbnb.lottie.LottieDrawable().apply {
            this.composition = composition
            setBounds(0, 0, size, size)
        }
        val canvas = android.graphics.Canvas(bitmap)
        val pixels = IntArray(size * size)

        fun hasVisiblePixelsAt(progressValue: Float): Boolean {
            bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
            drawable.progress = progressValue
            drawable.draw(canvas)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            return pixels.any { (it ushr 24) > 8 }
        }

        val visibleAtStart = hasVisiblePixelsAt(0f)
        val visibleAtMid = visibleAtStart && hasVisiblePixelsAt(0.5f)
        val visibleAtEnd = visibleAtMid && hasVisiblePixelsAt(1f)
        bitmap.recycle()
        visibleAtStart && visibleAtMid && visibleAtEnd
    }.getOrDefault(false)
}

@Composable
private fun TelegramLottieEmojiPlayer(
    messageId: String,
    emoji: String,
    lottieJson: String,
    effectJson: String?,
    sizeDp: Dp,
    reduceMotion: Boolean,
    shouldAutoPlay: Boolean,
    replayTrigger: Int,
    effectTrigger: Int,
    idleMotion: TelegramIdleMotionState,
    verifyVisiblePixels: Boolean = true,
    onLottieParseError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val compositionResult = rememberLottieComposition(
        spec = LottieCompositionSpec.JsonString(lottieJson),
        cacheKey = "tg_emoji_${emoji.hashCode()}_${lottieJson.hashCode()}"
    )
    val composition = compositionResult.value
    val animatable = rememberLottieAnimatable()
    var lastHandledReplay by remember(messageId, emoji, lottieJson) { mutableIntStateOf(0) }
    var hasPlayedInitial by remember(messageId, emoji, lottieJson) { mutableStateOf(false) }
    var reportedFailure by remember(lottieJson) { mutableStateOf(false) }
    var verifiedVisible by remember(composition, verifyVisiblePixels) {
        mutableStateOf(
            when {
                composition == null -> null
                !verifyVisiblePixels -> (composition.duration > 0f)
                else -> null
            }
        )
    }

    LaunchedEffect(compositionResult.isFailure, composition, verifyVisiblePixels) {
        if (compositionResult.isFailure && !reportedFailure) {
            reportedFailure = true
            onLottieParseError()
            return@LaunchedEffect
        }
        val comp = composition ?: return@LaunchedEffect
        val isVisible = if (!verifyVisiblePixels) {
            comp.duration > 0f
        } else {
            withContext(Dispatchers.Default) {
                isLottieCompositionVisiblyDrawable(comp)
            }
        }
        verifiedVisible = isVisible
        if (!isVisible && !reportedFailure) {
            reportedFailure = true
            onLottieParseError()
        }
    }

    LaunchedEffect(composition, verifiedVisible, reduceMotion, shouldAutoPlay, replayTrigger) {
        val comp = composition ?: return@LaunchedEffect
        if (verifiedVisible != true || comp.duration <= 0f) return@LaunchedEffect
        if (reduceMotion) {
            hasPlayedInitial = true
            animatable.snapTo(composition = comp, progress = 0f)
            return@LaunchedEffect
        }

        val isTapReplay = replayTrigger > lastHandledReplay
        val shouldRunInitial = !hasPlayedInitial && shouldAutoPlay
        if (isTapReplay) {
            lastHandledReplay = replayTrigger
            hasPlayedInitial = true
            TelegramAnimatedEmojiSession.markPlayed(messageId)
            animatable.snapTo(composition = comp, progress = 0f)
            animatable.animate(
                composition = comp,
                iterations = 1,
                initialProgress = 0f,
                continueFromPreviousAnimate = false
            )
        } else if (shouldRunInitial) {
            hasPlayedInitial = true
            TelegramAnimatedEmojiSession.markPlayed(messageId)
            animatable.snapTo(composition = comp, progress = 0f)
            animatable.animate(
                composition = comp,
                iterations = 1,
                initialProgress = 0f,
                continueFromPreviousAnimate = false
            )
        } else if (!hasPlayedInitial) {
            hasPlayedInitial = true
            animatable.snapTo(composition = comp, progress = 0f)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp)
    ) {
        if (composition != null && verifiedVisible == true && composition.duration > 0f) {
            LottieAnimation(
                composition = composition,
                progress = { if (reduceMotion) 0f else animatable.progress },
                safeMode = true,
                modifier = Modifier.size(sizeDp)
            )
            if (!effectJson.isNullOrBlank() && !reduceMotion) {
                TelegramEffectLottieOverlay(
                    messageId = messageId,
                    emoji = emoji,
                    effectJson = effectJson,
                    sizeDp = sizeDp,
                    reduceMotion = reduceMotion,
                    shouldAutoPlay = shouldAutoPlay,
                    replayTrigger = replayTrigger,
                    effectTrigger = effectTrigger
                )
            }
        } else {
            val fallbackSp = when {
                sizeDp >= 90.dp -> 76.sp
                sizeDp >= 60.dp -> 50.sp
                else -> 38.sp
            }
            Text(
                text = emoji,
                fontSize = fallbackSp,
                lineHeight = fallbackSp * 1.1f,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.displayMedium.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier.graphicsLayer {
                    if (!reduceMotion) {
                        scaleX = idleMotion.scaleX
                        scaleY = idleMotion.scaleY
                        rotationZ = idleMotion.rotationZ
                        translationX = idleMotion.translationXRatio * size.width
                        translationY = idleMotion.translationYRatio * size.height
                    }
                }
            )
        }
    }
}

private enum class TelegramParticleKind {
    HEARTS,
    CONFETTI,
    EMBERS,
    SPARKLES
}

private fun particleKindForEmoji(emoji: String): TelegramParticleKind? {
    val clean = EmojiMessageHelper.stripVariationSelectors(emoji)
    return when {
        clean in setOf("❤", "💖", "💕", "💘", "💝", "🫶", "💋", "😘", "😍", "🥰") -> TelegramParticleKind.HEARTS
        clean in setOf("🎉", "🥳", "🎊", "🎈", "🍾", "🥂", "🎇", "🎆") -> TelegramParticleKind.CONFETTI
        clean in setOf("🔥", "❤‍🔥", "🌶") -> TelegramParticleKind.EMBERS
        clean in setOf("✨", "⭐", "🌟", "⚡", "🤩", "💯") -> TelegramParticleKind.SPARKLES
        else -> null
    }
}

@Composable
private fun TelegramParticleBurstOverlay(
    emoji: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val kind = remember(emoji) { particleKindForEmoji(emoji) } ?: return
    Canvas(modifier = modifier) {
        val t = FastOutSlowInEasing.transform(progress.coerceIn(0f, 1f))
        val alpha = (1f - progress).coerceIn(0f, 1f)
        if (alpha <= 0.01f) return@Canvas

        val cx = size.width / 2f
        val cy = size.height / 2f
        val emojiSpan = size.minDimension / 2.1f
        val baseRadius = emojiSpan * 0.68f

        when (kind) {
            TelegramParticleKind.HEARTS -> {
                val colors = listOf(Color(0xFFFF3B5C), Color(0xFFFF6B8B), Color(0xFFFF92B2))
                for (i in 0 until 8) {
                    val angle = (-150.0 + i * (120.0 / 7.0)) * PI / 180.0
                    val dist = baseRadius * (0.35f + t * 0.90f)
                    val px = cx + (cos(angle) * dist * 0.85f).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat() - t * baseRadius * 0.35f
                    val heartSize = (emojiSpan * 0.14f) * (1f - progress * 0.35f)
                    drawMiniHeart(
                        center = Offset(px, py),
                        heartSize = heartSize,
                        color = colors[i % colors.size].copy(alpha = alpha)
                    )
                }
            }

            TelegramParticleKind.CONFETTI -> {
                val colors = listOf(
                    Color(0xFFFF4D6D),
                    Color(0xFFFFBE0B),
                    Color(0xFF3A86FF),
                    Color(0xFF2EC4B6),
                    Color(0xFF9B5DE5)
                )
                for (i in 0 until 12) {
                    val angle = (i * 30.0 + 15.0) * PI / 180.0
                    val dist = baseRadius * (0.28f + t * 1.05f)
                    val px = cx + (cos(angle) * dist).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat() + (progress * progress * baseRadius * 0.32f)
                    val ribbonW = emojiSpan * 0.10f
                    val ribbonH = emojiSpan * 0.055f
                    rotate(degrees = i * 36f + progress * 180f, pivot = Offset(px, py)) {
                        drawRect(
                            color = colors[i % colors.size].copy(alpha = alpha),
                            topLeft = Offset(px - ribbonW / 2f, py - ribbonH / 2f),
                            size = Size(ribbonW, ribbonH)
                        )
                    }
                }
            }

            TelegramParticleKind.EMBERS -> {
                val colors = listOf(Color(0xFFFF5400), Color(0xFFFF9E00), Color(0xFFFFD166))
                for (i in 0 until 10) {
                    val spread = ((i - 4.5f) / 4.5f)
                    val px = cx + spread * baseRadius * (0.45f + t * 0.45f) +
                        sin(progress * 6f + i) * (emojiSpan * 0.05f)
                    val py = cy - t * baseRadius * (0.65f + (i % 3) * 0.25f)
                    val radius = (emojiSpan * 0.05f) * (1f - progress * 0.5f)
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = alpha),
                        radius = radius,
                        center = Offset(px, py)
                    )
                }
            }

            TelegramParticleKind.SPARKLES -> {
                val colors = listOf(Color(0xFFFFD166), Color(0xFFFFF3B0), Color(0xFF72EFDD))
                for (i in 0 until 8) {
                    val angle = (i * 45.0) * PI / 180.0
                    val dist = baseRadius * (0.38f + t * 0.88f)
                    val px = cx + (cos(angle) * dist).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat()
                    val starSize = (emojiSpan * 0.12f) * (1f - progress * 0.25f)
                    drawFourPointSparkle(
                        center = Offset(px, py),
                        radius = starSize,
                        color = colors[i % colors.size].copy(alpha = alpha)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawMiniHeart(
    center: Offset,
    heartSize: Float,
    color: Color
) {
    val r = heartSize / 2f
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.9f)
        cubicTo(
            center.x - r * 1.4f, center.y + r * 0.1f,
            center.x - r * 1.1f, center.y - r * 1.1f,
            center.x, center.y - r * 0.35f
        )
        cubicTo(
            center.x + r * 1.1f, center.y - r * 1.1f,
            center.x + r * 1.4f, center.y + r * 0.1f,
            center.x, center.y + r * 0.9f
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private suspend fun decodeAnimatedWebp(file: File): Drawable? = withContext(Dispatchers.IO) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@withContext null
    runCatching {
        val source = ImageDecoder.createSource(file)
        ImageDecoder.decodeDrawable(source).also { drawable ->
            if (drawable is AnimatedImageDrawable) {
                drawable.repeatCount = 0
            }
        }
    }.getOrNull()
}
