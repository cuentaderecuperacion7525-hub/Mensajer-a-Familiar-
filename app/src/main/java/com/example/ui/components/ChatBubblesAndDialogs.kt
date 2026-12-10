package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import com.example.data.model.ChatMessageEntity
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.JsonHelpers
import com.example.data.model.MessageType
import com.example.ui.theme.IncomingBubbleDark
import com.example.ui.theme.IncomingBubbleLight
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.OutgoingBubbleDark
import com.example.ui.theme.OutgoingBubbleLight
import com.example.ui.theme.ReadBlue
import com.example.ui.theme.StatusQuoteOwnerAccentDark
import com.example.ui.theme.StatusQuoteOwnerAccentLight
import com.example.util.DecodedStatusReply
import com.example.util.DocumentMediaHelper
import com.example.util.EmojiMessageHelper
import com.example.util.ImageCompressionHelper
import com.example.util.ImageGalleryAndShareHelper
import com.example.util.LinkPreviewData
import com.example.util.LinkPreviewHelper
import com.example.util.LocationHelper
import com.example.util.MessageFormatter
import com.example.util.StatusReplyCodec
import com.example.util.StatusReplyKind
import com.example.util.TimeFormatters
import com.example.util.VideoMediaHelper
import com.example.util.parseHexColor
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

val QuickReactionEmojis = listOf("❤️", "😂", "👍", "😮", "🙏", "🎉")

val PickerEmojis = listOf(
    "😀", "😂", "🤣", "🥰", "😍", "😘", "🥳", "😎",
    "😭", "🤔", "🤗", "😴", "🙌", "👍", "👏", "🙏",
    "❤️", "💖", "🔥", "🎉", "✨", "💯", "🏡", "🍕",
    "🌮", "☕", "🛒", "⚽", "🚗", "📍", "📷", "✅"
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    isMine: Boolean,
    isGroupChat: Boolean,
    sender: FamilyMemberEntity?,
    repliedMessage: ChatMessageEntity?,
    repliedSenderName: String?,
    activeMemberId: String,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    isPlayingVoice: Boolean,
    voicePlaybackProgress: Float,
    searchQuery: String,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onReplyClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onToggleVoicePlay: () -> Unit,
    onVotePoll: (String) -> Unit,
    onToggleReaction: (String) -> Unit,
    onStopLiveLocation: ((String) -> Unit)? = null,
    onSwipeReply: (() -> Unit)? = null,
    voicePlaybackSpeed: Float = 1.0f,
    onCycleVoiceSpeed: () -> Unit = {},
    downloadProgress: Float? = null,
    onVideoClick: (ChatMessageEntity) -> Unit = {},
    onDocumentClick: ((ChatMessageEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipeOffsetX = remember(message.id) { Animatable(0f) }

    val bubbleBg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isMine && dark -> OutgoingBubbleDark
        isMine -> OutgoingBubbleLight
        dark -> IncomingBubbleDark
        else -> IncomingBubbleLight
    }
    val bubbleBorderColor = if (!dark && !isMine && !isSelected) {
        MaterialTheme.colorScheme.outline
    } else Color.Transparent
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    val reactionsMap = remember(message.reactionsJson) { JsonHelpers.decodeReactions(message.reactionsJson) }
    val groupedReactions = remember(reactionsMap) {
        reactionsMap.values.groupingBy { it }.eachCount()
    }
    val decodedStatusReply = remember(message.type, message.text, message.videoThumbnailData) {
        if (message.type == MessageType.TEXT) {
            StatusReplyCodec.decode(message.text, message.videoThumbnailData)
        } else {
            null
        }
    }
    val displayBodyText = decodedStatusReply?.replyText ?: message.text
    val emojiOnlyList = remember(message.type, displayBodyText) {
        if (message.type == MessageType.TEXT) {
            EmojiMessageHelper.parseEmojiOnlyMessage(displayBodyText)
        } else {
            emptyList()
        }
    }

    val swipeThresholdPx = 115f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onSwipeReply != null && !isMultiSelectMode && message.type != MessageType.DELETED) {
                    Modifier.pointerInput(message.id, isMultiSelectMode, message.type) {
                        var didHaptic = false
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (swipeOffsetX.value >= swipeThresholdPx) {
                                    onSwipeReply()
                                }
                                didHaptic = false
                                scope.launch { swipeOffsetX.animateTo(0f) }
                            },
                            onDragCancel = {
                                didHaptic = false
                                scope.launch { swipeOffsetX.animateTo(0f) }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (swipeOffsetX.value + dragAmount).coerceIn(0f, 165f)
                                if (next >= swipeThresholdPx && !didHaptic) {
                                    didHaptic = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                scope.launch { swipeOffsetX.snapTo(next) }
                            }
                        )
                    }
                } else Modifier
            )
    ) {
        if (swipeOffsetX.value > 10f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = (swipeOffsetX.value / swipeThresholdPx).coerceIn(0f, 0.25f))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Responder deslizando",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = (swipeOffsetX.value / swipeThresholdPx).coerceIn(0.25f, 1f)),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else Color.Transparent
                )
                .padding(horizontal = 12.dp, vertical = 3.dp),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            if (emojiOnlyList.isNotEmpty()) {
                EmojiOnlyMessageContent(
                    message = message,
                    emojis = emojiOnlyList,
                    isMine = isMine,
                    isGroupChat = isGroupChat,
                    sender = sender,
                    repliedMessage = repliedMessage,
                    repliedSenderName = repliedSenderName,
                    isMultiSelectMode = isMultiSelectMode,
                    onToggleSelect = onToggleSelect,
                    onLongPress = onLongPress,
                    onReplyClick = onReplyClick,
                    activeMemberId = activeMemberId,
                    decodedStatusReply = decodedStatusReply
                )
            } else {
            Surface(
                shape = bubbleShape,
                color = bubbleBg,
                tonalElevation = 0.dp,
                shadowElevation = if (dark) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(min = 96.dp, max = 310.dp)
                    .border(
                        width = if (bubbleBorderColor != Color.Transparent) 0.75.dp else 0.dp,
                        color = bubbleBorderColor,
                        shape = bubbleShape
                    )
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {
                            if (isMultiSelectMode) onToggleSelect()
                            else onLongPress()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .testTag("message_bubble_${message.id}")
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (!message.forwardedFromName.isNullOrBlank() && message.type != MessageType.DELETED) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Reenviado de ${message.forwardedFromName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isGroupChat && !isMine && sender != null) {
                        Text(
                            text = "${sender.avatarEmoji} ${sender.name}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = parseHexColor(sender.avatarColorHex)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }

                if (repliedMessage != null && message.type != MessageType.DELETED) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect()
                                    else onReplyClick(repliedMessage.id)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPress()
                                }
                            )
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
                                    color = MaterialTheme.colorScheme.primary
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

                when (message.type) {
                    MessageType.DELETED -> {
                        Text(
                            text = "🚫 Mensaje eliminado para todos",
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MessageType.TEXT -> {
                        if (decodedStatusReply != null) {
                            StatusReplyQuoteCard(
                                decoded = decodedStatusReply,
                                activeMemberId = activeMemberId,
                                isMine = isMine,
                                dark = dark,
                                onWallpaper = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            )
                        }
                        val detectedUrl = remember(displayBodyText) {
                            LinkPreviewHelper.extractFirstUrl(displayBodyText)
                        }
                        var linkPreview by remember(detectedUrl) {
                            mutableStateOf(detectedUrl?.let { LinkPreviewHelper.getCachedPreview(it) })
                        }
                        LaunchedEffect(detectedUrl) {
                            if (detectedUrl != null && linkPreview == null) {
                                linkPreview = LinkPreviewHelper.fetchPreview(detectedUrl)
                            }
                        }
                        if (displayBodyText.isNotBlank()) {
                            Text(
                                text = MessageFormatter.formatRichText(displayBodyText, searchQuery),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (detectedUrl != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val preview = linkPreview ?: LinkPreviewData(
                                url = detectedUrl,
                                host = detectedUrl.removePrefix("https://").removePrefix("http://").substringBefore('/'),
                                title = "Abrir enlace",
                                description = detectedUrl
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isMultiSelectMode) onToggleSelect()
                                            else {
                                                val opened = com.example.util.LinkPreviewHelper.openUrlSafely(context, detectedUrl)
                                                if (!opened) {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "No se encontró una aplicación para abrir este enlace",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onLongPress()
                                        }
                                    )
                                    .testTag("link_preview_${message.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preview.host,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preview.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (preview.description.isNotBlank() && preview.description != preview.title) {
                                            Text(
                                                text = preview.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Abrir enlace",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    MessageType.IMAGE -> {
                        if (!message.mediaUri.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageCompressionHelper.resolveCoilModel(message.mediaUri),
                                contentDescription = "Imagen compartida",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isMultiSelectMode) onToggleSelect()
                                            else onImageClick(message.mediaUri)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onLongPress()
                                        }
                                    )
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = MessageFormatter.formatRichText(message.text, searchQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    MessageType.VIDEO -> {
                        val sizeLabel = DocumentMediaHelper.formatFileSize(message.fileSizeBytes)
                        val durLabel = TimeFormatters.formatDuration(message.voiceDurationSec.coerceAtLeast(1))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F172A))
                                .combinedClickable(
                                    onClick = {
                                        if (isMultiSelectMode) onToggleSelect()
                                        else onVideoClick(message)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPress()
                                    }
                                )
                                .testTag("video_card_${message.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!message.videoThumbnailData.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageCompressionHelper.resolveCoilModel(message.videoThumbnailData),
                                    contentDescription = "Vista previa de video",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (downloadProgress != null) {
                                    CircularProgressIndicator(
                                        progress = { downloadProgress.coerceIn(0.05f, 1f) },
                                        color = Color.White,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(32.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Reproducir video",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Videocam,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$durLabel · $sizeLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (downloadProgress != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "Descargando video ${(downloadProgress * 100).toInt()}%...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = MessageFormatter.formatRichText(message.text, searchQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    MessageType.VOICE -> {
                        val amps = remember(message.voiceWaveformJson) {
                            JsonHelpers.decodeFloatList(message.voiceWaveformJson)
                                .ifEmpty { listOf(0.4f, 0.7f, 0.5f, 0.9f, 0.6f, 0.4f, 0.8f, 0.5f) }
                        }
                        val isVoicePlayed = remember(message.playedByMemberIdsJson, message.senderId) {
                            JsonHelpers.decodeStringList(message.playedByMemberIdsJson)
                                .any { it != message.senderId }
                        }
                        val speedLabel = when (voicePlaybackSpeed) {
                            1.5f -> "1.5x"
                            2.0f -> "2x"
                            else -> "1x"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect() else onToggleVoicePlay()
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (isVoicePlayed) ReadBlue else MaterialTheme.colorScheme.primary)
                                    .testTag("play_voice_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlayingVoice) "Pausar nota de voz" else "Reproducir nota de voz",
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(26.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    amps.forEachIndexed { idx, amp ->
                                        val frac = (idx + 1).toFloat() / amps.size.toFloat()
                                        val active = isPlayingVoice && frac <= voicePlaybackProgress
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(amp.coerceIn(0.2f, 1f))
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(
                                                    when {
                                                        active -> ReadBlue
                                                        isVoicePlayed -> ReadBlue.copy(alpha = 0.65f)
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                    }
                                                )
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isPlayingVoice) {
                                            val elapsed = (message.voiceDurationSec * voicePlaybackProgress).toInt()
                                            "${TimeFormatters.formatDuration(elapsed)} / ${TimeFormatters.formatDuration(message.voiceDurationSec)}"
                                        } else {
                                            TimeFormatters.formatDuration(message.voiceDurationSec)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isVoicePlayed) "● Escuchado" else "● Nota de voz",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isVoicePlayed) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isVoicePlayed) ReadBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .clickable { onCycleVoiceSpeed() }
                                    .testTag("voice_speed_${message.id}")
                            ) {
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    MessageType.DOCUMENT -> {
                        val docName = message.fileName?.ifBlank { null }
                            ?: message.text.ifBlank { "Documento adjunto" }
                        val extLabel = docName.substringAfterLast('.', "")
                            .uppercase(Locale.US)
                            .take(4)
                            .ifBlank { "DOC" }
                        val sizeLabel = DocumentMediaHelper.formatFileSize(message.fileSizeBytes)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isMultiSelectMode) {
                                            onToggleSelect()
                                        } else if (onDocumentClick != null) {
                                            onDocumentClick(message)
                                        } else {
                                            scope.launch {
                                                val res = DocumentMediaHelper.openDocumentExternally(
                                                    context = context,
                                                    messageId = message.id,
                                                    fileName = docName,
                                                    mimeType = message.fileMimeType,
                                                    mediaData = message.mediaUri
                                                )
                                                res.onFailure { err ->
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        err.localizedMessage ?: "No se pudo abrir el archivo",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPress()
                                    }
                                )
                                .testTag("document_card_${message.id}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Filled.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = extLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = docName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (downloadProgress != null) {
                                                "Descargando ${(downloadProgress * 100).toInt()}% ($sizeLabel)"
                                            } else {
                                                "$sizeLabel · Toca para abrir"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (downloadProgress != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { downloadProgress.coerceIn(0.05f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                    MessageType.LOCATION -> {
                        val liveUntil = message.locationLiveUntil ?: 0L
                        var nowMs by remember(message.id, liveUntil) {
                            mutableLongStateOf(System.currentTimeMillis())
                        }
                        LaunchedEffect(message.id, liveUntil) {
                            while (liveUntil > System.currentTimeMillis()) {
                                kotlinx.coroutines.delay(30_000L)
                                nowMs = System.currentTimeMillis()
                            }
                        }
                        val isLiveActive = liveUntil > nowMs
                        val remainingMin = if (isLiveActive) {
                            ((liveUntil - nowMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                        } else 0L
                        val locTitle = message.locationName ?: "Ubicación"
                        val locAddr = message.locationAddress.orEmpty()
                        val coordText = if (message.locationLat != null && message.locationLng != null) {
                            String.format(Locale.US, "%.5f, %.5f", message.locationLat, message.locationLng)
                        } else null

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isMultiSelectMode) onToggleSelect()
                                        else LocationHelper.openInMaps(
                                            context = context,
                                            name = locTitle,
                                            address = locAddr,
                                            lat = message.locationLat,
                                            lng = message.locationLng
                                        )
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPress()
                                    }
                                )
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(98.dp)
                                        .background(if (dark) Color(0xFF1E293B) else Color(0xFFE3EEF8)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val gridColor = if (dark) Color.White.copy(alpha = 0.14f) else Color.White
                                    val accentRoad = if (dark) Color(0xFF38BDF8).copy(alpha = 0.25f) else Color(0xFF93C5FD).copy(alpha = 0.5f)
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(0f, size.height * 0.30f),
                                            end = Offset(size.width, size.height * 0.70f),
                                            strokeWidth = 11f
                                        )
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(size.width * 0.28f, 0f),
                                            end = Offset(size.width * 0.68f, size.height),
                                            strokeWidth = 9f
                                        )
                                        drawLine(
                                            color = accentRoad,
                                            start = Offset(0f, size.height * 0.78f),
                                            end = Offset(size.width, size.height * 0.22f),
                                            strokeWidth = 7f
                                        )
                                        drawCircle(
                                            color = if (isLiveActive) Color(0xFF10B981).copy(alpha = 0.22f)
                                            else Color(0xFF1A73E8).copy(alpha = 0.18f),
                                            radius = size.minDimension * 0.34f,
                                            center = center
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(if (isLiveActive) OnlineGreen else MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.LocationOn,
                                            contentDescription = "Ubicación",
                                            tint = Color.White
                                        )
                                    }
                                    if (isLiveActive) {
                                        Surface(
                                            shape = RoundedCornerShape(50.dp),
                                            color = OnlineGreen,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp)
                                        ) {
                                            Text(
                                                text = "● EN VIVO · ${remainingMin} min",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else if (message.locationLiveUntil != null) {
                                        Surface(
                                            shape = RoundedCornerShape(50.dp),
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp)
                                        ) {
                                            Text(
                                                text = "Ubicación en vivo finalizada",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (coordText != null) {
                                        Surface(
                                            shape = RoundedCornerShape(50.dp),
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = coordText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = locTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (locAddr.isNotBlank()) {
                                        Text(
                                            text = locAddr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Abrir en Google Maps",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (isMine && isLiveActive && onStopLiveLocation != null) {
                                            Surface(
                                                shape = RoundedCornerShape(50.dp),
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50.dp))
                                                    .clickable { onStopLiveLocation(message.id) }
                                                    .testTag("stop_live_location_${message.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.StopCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Detener",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    MessageType.POLL -> {
                        val options = remember(message.pollOptionsJson) {
                            JsonHelpers.decodePollOptions(message.pollOptionsJson)
                        }
                        val totalVotes = remember(options) { options.sumOf { it.voterIds.size } }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Poll,
                                contentDescription = "Encuesta",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.pollQuestion ?: "Encuesta",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        options.forEach { opt ->
                            val votedByMe = opt.voterIds.contains(activeMemberId)
                            val pct = if (totalVotes > 0) (opt.voterIds.size * 100) / totalVotes else 0
                            val fraction = if (totalVotes > 0) opt.voterIds.size.toFloat() / totalVotes else 0f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isMultiSelectMode) onToggleSelect() else onVotePoll(opt.id)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onLongPress()
                                        }
                                    )
                                    .testTag("poll_option_${message.id}_${opt.id}")
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .matchParentSize()
                                            .background(
                                                if (votedByMe) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                            )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (votedByMe) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = "Tu voto",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Text(opt.text, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text(
                                            text = "$pct% (${opt.voterIds.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "$totalVotes voto(s) · Toca una opción para votar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEdited && message.type != MessageType.DELETED) {
                        Text(
                            text = "editado",
                            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = TimeFormatters.formatHourMinute(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine && message.type != MessageType.DELETED) {
                        MessageStatusIcon(status = message.status)
                    }
                }
            }
        }
            }

        if (groupedReactions.isNotEmpty() && message.type != MessageType.DELETED) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                groupedReactions.forEach { (emoji, count) ->
                    val reactedByMe = reactionsMap[activeMemberId] == emoji
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = if (reactedByMe) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .clickable { onToggleReaction(emoji) }
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusReplyQuoteCard(
    decoded: DecodedStatusReply,
    activeMemberId: String,
    isMine: Boolean,
    dark: Boolean,
    onWallpaper: Boolean,
    modifier: Modifier = Modifier
) {
    val payload = decoded.payload
    val isOwnerView = activeMemberId.isNotBlank() && payload.ownerMemberId == activeMemberId
    val accentColor = when {
        isOwnerView -> if (dark) StatusQuoteOwnerAccentDark else StatusQuoteOwnerAccentLight
        else -> MaterialTheme.colorScheme.primary
    }
    val cardContainerColor = when {
        onWallpaper -> if (dark) IncomingBubbleDark.copy(alpha = 0.92f) else IncomingBubbleLight.copy(alpha = 0.92f)
        dark -> Color.Black.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    }
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val thumbBitmap = remember(decoded.thumbnailData) {
        ImageCompressionHelper.decodeToBitmap(decoded.thumbnailData)?.asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cardContainerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .testTag("status_reply_quote_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = StatusReplyCodec.formatQuoteHeaderTitle(payload, activeMemberId),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (payload.kind) {
                        StatusReplyKind.VIDEO -> Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = subtitleColor,
                            modifier = Modifier.size(15.dp)
                        )
                        StatusReplyKind.PHOTO -> Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            tint = subtitleColor,
                            modifier = Modifier.size(14.dp)
                        )
                        StatusReplyKind.TEXT -> Unit
                    }
                    Text(
                        text = StatusReplyCodec.formatQuoteSubtitle(payload),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(
                        if (payload.kind == StatusReplyKind.TEXT) {
                            parseHexColor(payload.backgroundHex)
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    thumbBitmap != null -> {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = "Vista previa del momento",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    !decoded.thumbnailData.isNullOrBlank() -> {
                        AsyncImage(
                            model = ImageCompressionHelper.resolveCoilModel(decoded.thumbnailData),
                            contentDescription = "Vista previa del momento",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    payload.kind == StatusReplyKind.TEXT -> {
                        Text(
                            text = payload.snippet.ifBlank { "Momento" },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(4.dp)
                        )
                    }
                    payload.kind == StatusReplyKind.VIDEO -> {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Estado de video",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Estado de foto",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsBottomSheet(
    message: ChatMessageEntity,
    isMine: Boolean,
    isAdmin: Boolean,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit = {},
    onMessageInfo: () -> Unit = {},
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onStartMultiSelect: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 20.dp)) {
            if (message.type != MessageType.DELETED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickReactionEmojis.forEach { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onReact(emoji)
                                    onDismiss()
                                }
                                .testTag("react_$emoji")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ListItem(
                    headlineContent = { Text("Responder") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    modifier = Modifier.clickable { onReply(); onDismiss() }.testTag("action_reply")
                )
                ListItem(
                    headlineContent = { Text("Reenviar") },
                    leadingContent = { Icon(Icons.Filled.Forward, contentDescription = null) },
                    modifier = Modifier.clickable { onForward(); onDismiss() }.testTag("action_forward")
                )
                if (isMine) {
                    ListItem(
                        headlineContent = { Text("Info. del mensaje") },
                        leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
                        modifier = Modifier.clickable { onMessageInfo(); onDismiss() }.testTag("action_info")
                    )
                }
                if (message.text.isNotBlank()) {
                    ListItem(
                        headlineContent = { Text("Copiar texto") },
                        leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        modifier = Modifier.clickable { onCopy(); onDismiss() }.testTag("action_copy")
                    )
                }
                if (isMine && message.type == MessageType.TEXT) {
                    ListItem(
                        headlineContent = { Text("Editar mensaje") },
                        leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        modifier = Modifier.clickable { onEdit(); onDismiss() }.testTag("action_edit")
                    )
                }
                ListItem(
                    headlineContent = { Text(if (isPinned) "Desfijar mensaje" else "Fijar mensaje arriba") },
                    leadingContent = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    modifier = Modifier.clickable { onTogglePin(); onDismiss() }.testTag("action_pin")
                )
            }
            ListItem(
                headlineContent = { Text("Seleccionar varios mensajes") },
                leadingContent = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                modifier = Modifier.clickable { onStartMultiSelect(); onDismiss() }.testTag("action_multiselect")
            )
            ListItem(
                headlineContent = { Text("Eliminar para mí") },
                leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null) },
                modifier = Modifier.clickable { onDeleteForMe(); onDismiss() }.testTag("action_delete_me")
            )
            if ((isMine || isAdmin) && message.type != MessageType.DELETED) {
                ListItem(
                    headlineContent = { Text("Eliminar para todos", color = MaterialTheme.colorScheme.error) },
                    leadingContent = {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.clickable { onDeleteForEveryone(); onDismiss() }.testTag("action_delete_all")
                )
            }
        }
    }
}

@Composable
fun ImagePreviewSendDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vista previa de foto") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Vista previa",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Añadir comentario (opcional)") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("image_caption_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(caption) },
                modifier = Modifier.testTag("send_image_confirm")
            ) { Text("Enviar foto") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun FullScreenImageDialog(
    imageUri: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val parentDarkTheme = LocalDarkTheme.current
    val scope = rememberCoroutineScope()
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showHeaderBar by remember { mutableStateOf(false) }

    var photoScale by remember { mutableFloatStateOf(1f) }
    var photoOffset by remember { mutableStateOf(Offset.Zero) }
    var imageAspectRatio by remember(imageUri) { mutableStateOf<Float?>(null) }

    if (!view.isInEditMode) {
        DisposableEffect(parentDarkTheme) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !parentDarkTheme
                controller?.isAppearanceLightNavigationBars = !parentDarkTheme
            }
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            kotlinx.coroutines.delay(2800L)
            feedbackBanner = null
        }
    }

    BackHandler(enabled = true) {
        if (showOptionsMenu) showOptionsMenu = false
        else if (photoScale > 1.05f) {
            photoScale = 1f
            photoOffset = Offset.Zero
        } else onDismiss()
    }

    Surface(
        color = Color.Black,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .pointerInput(imageUri) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (photoScale * zoom).coerceIn(1f, 5f)
                            photoScale = nextScale
                            if (nextScale <= 1.05f) {
                                photoOffset = Offset.Zero
                            } else {
                                val containerW = size.width.toFloat()
                                val containerH = size.height.toFloat()
                                val aspect = imageAspectRatio
                                val (renderedW, renderedH) = if (aspect != null && aspect > 0f && containerW > 0f && containerH > 0f) {
                                    val containerAspect = containerW / containerH
                                    if (aspect > containerAspect) {
                                        containerW to (containerW / aspect)
                                    } else {
                                        (containerH * aspect) to containerH
                                    }
                                } else {
                                    containerW to containerH
                                }
                                val maxX = ((renderedW * nextScale - containerW) / 2f).coerceAtLeast(0f)
                                val maxY = ((renderedH * nextScale - containerH) / 2f).coerceAtLeast(0f)
                                val targetX = (photoOffset.x + pan.x).coerceIn(-maxX, maxX)
                                val targetY = (photoOffset.y + pan.y).coerceIn(-maxY, maxY)
                                photoOffset = Offset(targetX, targetY)
                            }
                        }
                    }
                    .pointerInput(imageUri) {
                        detectTapGestures(
                            onTap = {
                                if (photoScale <= 1.05f) {
                                    showHeaderBar = !showHeaderBar
                                } else {
                                    photoScale = 1f
                                    photoOffset = Offset.Zero
                                }
                            },
                            onDoubleTap = {
                                photoScale = if (photoScale > 1.2f) 1f else 2.5f
                                photoOffset = Offset.Zero
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageCompressionHelper.resolveCoilModel(imageUri),
                    contentDescription = "Imagen ampliada",
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val intrinsic = state.painter.intrinsicSize
                        if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f) {
                            imageAspectRatio = intrinsic.width / intrinsic.height
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = photoScale,
                            scaleY = photoScale,
                            translationX = photoOffset.x,
                            translationY = photoOffset.y
                        )
                )
            }

            AnimatedVisibility(
                visible = showHeaderBar,
                enter = fadeIn(animationSpec = tween(150)),
                exit = fadeOut(animationSpec = tween(150)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.White.copy(alpha = 0.14f), CircleShape)
                            .testTag("close_fullscreen_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("fullscreen_image_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Opciones de imagen",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Guardar en galería") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    scope.launch {
                                        val res = ImageGalleryAndShareHelper.saveImageToGallery(context, imageUri)
                                        feedbackBanner = res.getOrElse {
                                            it.localizedMessage ?: "No se pudo guardar la foto"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("save_image_gallery_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    scope.launch {
                                        val res = ImageGalleryAndShareHelper.shareImageExternally(context, imageUri)
                                        res.onFailure { err ->
                                            feedbackBanner = err.localizedMessage ?: "No se pudo compartir la foto"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("share_image_external_button")
                            )
                        }
                    }
                }
            }

            if (feedbackBanner != null) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Text(
                        text = feedbackBanner!!,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VideoPreviewSendDialog(
    videoUri: Uri,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Enviar video al chat")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Video listo para enviar (máx. 5 MB)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Añadir comentario al video (opcional)") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("video_caption_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(caption) },
                modifier = Modifier.testTag("send_video_confirm")
            ) { Text("Enviar video") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun FullScreenVideoDialog(
    videoFile: File,
    caption: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val parentDarkTheme = LocalDarkTheme.current
    val scope = rememberCoroutineScope()
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var showOptionsMenu by remember { mutableStateOf(false) }

    if (!view.isInEditMode) {
        DisposableEffect(parentDarkTheme) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !parentDarkTheme
                controller?.isAppearanceLightNavigationBars = !parentDarkTheme
            }
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            kotlinx.coroutines.delay(2800L)
            feedbackBanner = null
        }
    }

    BackHandler(enabled = true) {
        if (showOptionsMenu) showOptionsMenu = false else onDismiss()
    }

    Surface(
        color = Color.Black,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(Color.White.copy(alpha = 0.14f), CircleShape)
                        .testTag("close_fullscreen_video_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOptionsMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.White.copy(alpha = 0.14f), CircleShape)
                            .testTag("fullscreen_video_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Opciones de video",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showOptionsMenu,
                        onDismissRequest = { showOptionsMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Guardar en galería") },
                            leadingIcon = {
                                Icon(Icons.Filled.Download, contentDescription = null)
                            },
                            onClick = {
                                showOptionsMenu = false
                                scope.launch {
                                    val res = VideoMediaHelper.saveVideoToGallery(context, videoFile)
                                    feedbackBanner = res.getOrElse {
                                        it.localizedMessage ?: "No se pudo guardar el video"
                                    }
                                }
                            },
                            modifier = Modifier.testTag("save_video_gallery_button")
                        )
                        DropdownMenuItem(
                            text = { Text("Compartir") },
                            leadingIcon = {
                                Icon(Icons.Filled.Share, contentDescription = null)
                            },
                            onClick = {
                                showOptionsMenu = false
                                scope.launch {
                                    val res = VideoMediaHelper.shareVideoExternally(context, videoFile, caption)
                                    res.onFailure { err ->
                                        feedbackBanner = err.localizedMessage ?: "No se pudo compartir el video"
                                    }
                                }
                            },
                            modifier = Modifier.testTag("share_video_external_button")
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val lifecycleOwner = LocalLifecycleOwner.current
                var isAppInBackground by remember { mutableStateOf(false) }
                var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> {
                                isAppInBackground = true
                                runCatching { videoViewRef?.takeIf { it.isPlaying }?.pause() }
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                isAppInBackground = false
                            }
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }
                DisposableEffect(videoFile.absolutePath) {
                    onDispose {
                        runCatching { videoViewRef?.stopPlayback() }
                        videoViewRef = null
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            videoViewRef = this
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoPath(videoFile.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                if (!isAppInBackground) {
                                    start()
                                }
                            }
                            setOnErrorListener { _, _, _ ->
                                feedbackBanner = "No se pudo reproducir este archivo de video."
                                true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (caption.isNotBlank() || feedbackBanner != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (feedbackBanner != null) {
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.White.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = feedbackBanner!!,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LocationPickerDialog(
    onDismiss: () -> Unit,
    onSendLocation: (name: String, address: String, lat: Double?, lng: Double?, liveDurationMinutes: Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var customName by remember { mutableStateOf("") }
    var customAddress by remember { mutableStateOf("") }
    var resolvedLat by remember { mutableStateOf<Double?>(null) }
    var resolvedLng by remember { mutableStateOf<Double?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var liveDurationMinutes by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartir ubicación") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Modo de ubicación:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "Actual",
                        15 to "En vivo 15m",
                        60 to "En vivo 1h"
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = liveDurationMinutes == mins,
                            onClick = { liveDurationMinutes = mins },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f).testTag("location_mode_$mins")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isFetchingGps = true
                            gpsError = null
                            LocationHelper.fetchCurrentGpsLocation(context)
                                .onSuccess { gps ->
                                    if (customName.isBlank()) customName = gps.title
                                    customAddress = gps.address
                                    resolvedLat = gps.latitude
                                    resolvedLng = gps.longitude
                                }
                                .onFailure { err ->
                                    gpsError = err.localizedMessage ?: "No se pudo obtener el GPS actual."
                                }
                            isFetchingGps = false
                        }
                    },
                    enabled = !isFetchingGps,
                    modifier = Modifier.fillMaxWidth().testTag("fetch_gps_button")
                ) {
                    if (isFetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Obteniendo GPS...")
                    } else {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Obtener mi ubicación GPS actual")
                    }
                }

                if (gpsError != null) {
                    Text(
                        text = gpsError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (resolvedLat != null && resolvedLng != null) {
                    Text(
                        text = String.format(Locale.US, "GPS listo: %.5f, %.5f", resolvedLat, resolvedLng),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Nombre del lugar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("location_name_input")
                )
                OutlinedTextField(
                    value = customAddress,
                    onValueChange = { customAddress = it },
                    label = { Text("Dirección o referencia") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("location_address_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendLocation(customName, customAddress, resolvedLat, resolvedLng, liveDurationMinutes) },
                enabled = customName.isNotBlank() || resolvedLat != null,
                modifier = Modifier.testTag("location_send_button")
            ) {
                Text(if (liveDurationMinutes > 0) "Compartir en vivo" else "Enviar ubicación")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun PollCreatorDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear encuesta rápida") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Pregunta") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it },
                        label = { Text("Opción ${idx + 1}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            autoCorrectEnabled = true
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("poll_option_input_$idx")
                    )
                }
                if (options.size < 4) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Añadir opción")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreatePoll(question, options.toList()) },
                enabled = question.isNotBlank() && options.count { it.isNotBlank() } >= 2,
                modifier = Modifier.testTag("poll_send_button")
            ) { Text("Enviar encuesta") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
