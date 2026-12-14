package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.calls.WebRtcCallManager
import com.example.data.model.CallType
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.util.TimeFormatters
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import org.webrtc.SurfaceViewRenderer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallOverlayScreen(
    callState: ActiveCallUiState,
    webRtcCallManager: WebRtcCallManager? = null,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit = {},
    onRequestStartScreenShare: ((resultCode: Int, data: Intent) -> Unit)? = null,
    onStopScreenShare: () -> Unit = {},
    onBeforeLaunchSystemPrompt: () -> Unit = {},
    onMinimizeCall: () -> Unit = {},
    onEndCall: () -> Unit
) {
    BackHandler(enabled = true) {
        onMinimizeCall()
    }
    val context = LocalContext.current
    val view = LocalView.current
    val screenShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            onRequestStartScreenShare?.invoke(result.resultCode, data)
        }
    }

    val shouldKeepScreenOn = callState.callType == CallType.VIDEO || callState.isSpeakerOn
    DisposableEffect(view, shouldKeepScreenOn) {
        val window = (view.context as? Activity)?.window
        val prevKeepScreenOn = view.keepScreenOn
        if (shouldKeepScreenOn) {
            view.keepScreenOn = true
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            view.keepScreenOn = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            view.keepScreenOn = prevKeepScreenOn
            if (prevKeepScreenOn) {
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val hasRemoteVideo by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideo ?: MutableStateFlow(false)
    }.collectAsState()
    val hasRemoteVideoFrame by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideoFrame ?: MutableStateFlow(false)
    }.collectAsState()
    val isCameraStreaming by remember(webRtcCallManager) {
        webRtcCallManager?.isCameraStreaming ?: MutableStateFlow(false)
    }.collectAsState()
    val iceStateText by remember(webRtcCallManager) {
        webRtcCallManager?.iceStateText ?: MutableStateFlow("Señal activa")
    }.collectAsState()

    var localPipOffsetX by remember { mutableFloatStateOf(0f) }
    var localPipOffsetY by remember { mutableFloatStateOf(0f) }

    val pulse = rememberInfiniteTransition(label = "call_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val density = LocalDensity.current

    val backdropBrush = Brush.verticalGradient(
        colors = if (callState.callType == CallType.VIDEO && callState.isCameraOn) {
            listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0B1120))
        } else {
            listOf(Color(0xFF0B1120), Color(0xFF172133), Color(0xFF090D16))
        }
    )

    val showLiveRemoteVideo = callState.callType == CallType.VIDEO &&
        callState.isConnected &&
        hasRemoteVideo &&
        hasRemoteVideoFrame

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        val availableWidth = maxWidth
        val maxDragLeftPx = with(density) { (maxWidth - 118.dp - 32.dp).toPx().coerceAtLeast(0f) }
        val maxDragUpPx = with(density) { (maxHeight * 0.55f).toPx().coerceAtLeast(0f) }
        val maxDragDownPx = with(density) { 24.dp.toPx() }

        // Remote full-screen WebRTC Video Renderer when video track is attached;
        // keeps an opaque backdrop over the SurfaceView punch-hole until the call connects and a valid remote frame renders.
        if (callState.callType == CallType.VIDEO && hasRemoteVideo && webRtcCallManager != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).also { renderer ->
                        webRtcCallManager.bindRemoteVideoRenderer(renderer)
                    }
                },
                update = { renderer ->
                    webRtcCallManager.bindRemoteVideoRenderer(renderer)
                },
                onRelease = { renderer ->
                    webRtcCallManager.unbindRemoteVideoRenderer(renderer)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("remote_video_renderer")
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (showLiveRemoteVideo) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        } else {
                            backdropBrush
                        }
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar with Minimize Button and Header info
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onMinimizeCall,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("call_minimize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimizar llamada",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (callState.isConnected) OnlineGreen else Color(0xFF60A5FA))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (callState.callType == CallType.VIDEO) "VIDEOLLAMADA HD" else "LLAMADA DE VOZ HD",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = callState.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        callState.isConnected -> "Conectado · ${TimeFormatters.formatDuration(callState.durationSec)}"
                        callState.isAccepted || !callState.isOutgoing -> "Conectando audio/video..."
                        else -> "Sonando en dispositivos..."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF93C5FD)
                )
                if (callState.isConnected || callState.isAccepted || !callState.isOutgoing) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = iceStateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }

            // Center Avatar (shown for voice calls or until live remote video renders while connected)
            if (!showLiveRemoteVideo) {
                Box(contentAlignment = Alignment.Center) {
                    if (!callState.isConnected) {
                        Box(
                            modifier = Modifier
                                .size(160.dp)
                                .scale(ringScale)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                    }
                    MemberAvatar(
                        emoji = callState.avatarEmoji,
                        colorHex = callState.avatarColorHex,
                        photoData = callState.avatarPhotoData,
                        nameForInitials = callState.title,
                        isGroupAvatar = callState.isGroupCall,
                        size = 136.dp,
                        cornerRadius = 68.dp
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Local PiP Camera View for Video Calls (Draggable & Instant Sync)
            if (callState.callType == CallType.VIDEO) {
                if ((callState.isCameraOn || callState.isScreenSharing) && webRtcCallManager != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        tonalElevation = 4.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .align(Alignment.End)
                            .offset { IntOffset(localPipOffsetX.roundToInt(), localPipOffsetY.roundToInt()) }
                            .pointerInput(maxDragLeftPx, maxDragUpPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    localPipOffsetX = (localPipOffsetX + dragAmount.x).coerceIn(-maxDragLeftPx, 0f)
                                    localPipOffsetY = (localPipOffsetY + dragAmount.y).coerceIn(-maxDragUpPx, maxDragDownPx)
                                }
                            }
                            .size(width = 118.dp, height = 160.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .testTag("local_pip_video_card")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AndroidView(
                                factory = { ctx ->
                                    SurfaceViewRenderer(ctx).also { renderer ->
                                        renderer.setZOrderMediaOverlay(true)
                                        webRtcCallManager.bindLocalVideoRenderer(renderer)
                                    }
                                },
                                update = { renderer ->
                                    webRtcCallManager.bindLocalVideoRenderer(renderer)
                                },
                                onRelease = { renderer ->
                                    webRtcCallManager.unbindLocalVideoRenderer(renderer)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!isCameraStreaming && !callState.isScreenSharing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.4f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Iniciando...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopStart)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (callState.isScreenSharing) Color(0xFF1A5FD4).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (callState.isScreenSharing) "Pantalla" else "Tú",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (!callState.isScreenSharing) {
                                    IconButton(
                                        onClick = onSwitchCamera,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Cameraswitch,
                                            contentDescription = "Girar cámara",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (callState.isScreenSharing) "🖥️ Compartiendo pantalla" else "📷 Cámara pausada",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Bottom Controls
            val showCameraBtn = callState.callType == CallType.VIDEO
            val showScreenShareBtn = showCameraBtn && onRequestStartScreenShare != null &&
                (callState.isScreenSharing || webRtcCallManager?.hasLocalVideoTrack() != false)
            val showSwitchCamBtn = showCameraBtn && callState.isCameraOn && !callState.isScreenSharing
            val showCarrierBtn = callState.targetPhoneNumber.isNotBlank()
            val controlCount = 3 + // Mic, Altavoz, Colgar
                (if (showCameraBtn) 1 else 0) +
                (if (showScreenShareBtn) 1 else 0) +
                (if (showSwitchCamBtn) 1 else 0) +
                (if (showCarrierBtn) 1 else 0)
            val useTwoRowFlow = controlCount >= 6 || availableWidth < 340.dp
            val compactButtons = controlCount >= 7
            val actionButtonSize = if (compactButtons) 48.dp else 52.dp
            val hangupButtonSize = if (compactButtons) 52.dp else 60.dp

            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                val renderButtons: @Composable () -> Unit = {
                    CallControlButton(
                        icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (callState.isMuted) "Silencio" else "Mic",
                        active = callState.isMuted,
                        tag = "call_mute_button",
                        compact = compactButtons,
                        buttonSize = actionButtonSize,
                        onClick = onToggleMute
                    )
                    CallControlButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Altavoz",
                        active = callState.isSpeakerOn,
                        tag = "call_speaker_button",
                        compact = compactButtons,
                        buttonSize = actionButtonSize,
                        onClick = onToggleSpeaker
                    )
                    if (showCameraBtn) {
                        CallControlButton(
                            icon = if (callState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            label = "Cámara",
                            active = !callState.isCameraOn,
                            tag = "call_camera_button",
                            compact = compactButtons,
                            buttonSize = actionButtonSize,
                            onClick = onToggleCamera
                        )
                    }
                    if (showScreenShareBtn) {
                        CallControlButton(
                            icon = if (callState.isScreenSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                            label = if (callState.isScreenSharing) "Dejar" else "Pantalla",
                            active = callState.isScreenSharing,
                            tag = "call_screen_share_button",
                            compact = compactButtons,
                            buttonSize = actionButtonSize,
                            onClick = {
                                if (callState.isScreenSharing) {
                                    onStopScreenShare()
                                } else {
                                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                                    if (mpm != null) {
                                        runCatching {
                                            val captureIntent = mpm.createScreenCaptureIntent()
                                            onBeforeLaunchSystemPrompt()
                                            screenShareLauncher.launch(captureIntent)
                                        }.onFailure {
                                            android.widget.Toast.makeText(
                                                context,
                                                "No se pudo solicitar permiso para compartir pantalla",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                        )
                    }
                    if (showSwitchCamBtn) {
                        CallControlButton(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Girar",
                            active = false,
                            tag = "call_switch_camera_button",
                            compact = compactButtons,
                            buttonSize = actionButtonSize,
                            onClick = onSwitchCamera
                        )
                    }
                    if (showCarrierBtn) {
                        CallControlButton(
                            icon = Icons.Filled.Call,
                            label = "Teléfono",
                            active = false,
                            tag = "call_carrier_button",
                            compact = compactButtons,
                            buttonSize = actionButtonSize,
                            onClick = {
                                try {
                                    com.example.util.SystemPromptSuppression.suppressNextBiometricRelock()
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${callState.targetPhoneNumber}"))
                                    )
                                } catch (_: Exception) {
                                }
                            }
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(min = hangupButtonSize)
                    ) {
                        IconButton(
                            onClick = onEndCall,
                            modifier = Modifier
                                .size(hangupButtonSize)
                                .clip(CircleShape)
                                .background(DangerRed)
                                .testTag("call_hangup_button")
                        ) {
                            Icon(
                                Icons.Filled.CallEnd,
                                contentDescription = "Colgar llamada",
                                tint = Color.White,
                                modifier = Modifier.size(if (compactButtons) 24.dp else 28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Colgar",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compactButtons) 10.sp else 11.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (useTwoRowFlow) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        maxItemsInEachRow = if (controlCount == 6) 3 else 4
                    ) {
                        renderButtons()
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        renderButtons()
                    }
                }
            }
        }
    }
}

/**
 * Sleek, in-app floating overlay displayed when the user minimizes a call to navigate FamiChat.
 * Draggable anywhere on the screen with full quick controls, live remote video, and tap-to-maximize.
 */
@Composable
fun InAppFloatingCallOverlay(
    callState: ActiveCallUiState,
    webRtcCallManager: WebRtcCallManager? = null,
    onMaximize: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onEndCall: () -> Unit
) {
    val hasRemoteVideo by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideo ?: MutableStateFlow(false)
    }.collectAsState()
    val hasRemoteVideoFrame by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideoFrame ?: MutableStateFlow(false)
    }.collectAsState()
    val density = LocalDensity.current

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var voicePillSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }

        if (callState.callType == CallType.VIDEO) {
            val cardWidthPx = with(density) { 138.dp.toPx() }
            val cardHeightPx = with(density) { 194.dp.toPx() }
            val minX = -(containerWidthPx - cardWidthPx).coerceAtLeast(0f)
            val maxY = (containerHeightPx - cardHeightPx).coerceAtLeast(0f)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.94f),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.5.dp, if (callState.isConnected) OnlineGreen else Color(0xFF60A5FA)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .pointerInput(minX, maxY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(minX, 0f)
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxY)
                        }
                    }
                    .size(width = 138.dp, height = 194.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onMaximize)
                    .testTag("in_app_floating_call_card")
            ) {
                val showFloatingLiveVideo = callState.isConnected && hasRemoteVideo && hasRemoteVideoFrame
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasRemoteVideo && webRtcCallManager != null) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).also { renderer ->
                                    webRtcCallManager.bindRemoteVideoRenderer(renderer)
                                }
                            },
                            update = { renderer ->
                                webRtcCallManager.bindRemoteVideoRenderer(renderer)
                            },
                            onRelease = { renderer ->
                                webRtcCallManager.unbindRemoteVideoRenderer(renderer)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (!showFloatingLiveVideo || webRtcCallManager == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MemberAvatar(
                                    emoji = callState.avatarEmoji,
                                    colorHex = callState.avatarColorHex,
                                    photoData = callState.avatarPhotoData,
                                    nameForInitials = callState.title,
                                    isGroupAvatar = callState.isGroupCall,
                                    size = 52.dp,
                                    cornerRadius = 26.dp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (callState.isConnected) "En llamada" else "Conectando...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    // Top Bar inside card: Duration badge + Fullscreen/Expand Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (callState.isConnected) OnlineGreen else Color(0xFF60A5FA))
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (callState.isConnected) TimeFormatters.formatDuration(callState.durationSec) else "HD",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = onMaximize,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("floating_call_expand_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInFull,
                                contentDescription = "Pantalla completa",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Bottom controls: quick mute + quick hangup
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (callState.isMuted) Color.White else Color.White.copy(alpha = 0.22f))
                                .testTag("floating_call_mute_button")
                        ) {
                            Icon(
                                imageVector = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = if (callState.isMuted) "Activar micrófono" else "Silenciar",
                                tint = if (callState.isMuted) DangerRed else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onEndCall,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(DangerRed)
                                .testTag("floating_call_hangup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = "Colgar llamada",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Voice call compact floating pill
            val minPillX = -(containerWidthPx - voicePillSize.width.toFloat()).coerceAtLeast(0f)
            val maxPillY = (containerHeightPx - voicePillSize.height.toFloat()).coerceAtLeast(0f)
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.96f),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .onSizeChanged { voicePillSize = it }
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .pointerInput(minPillX, maxPillY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(minPillX, 0f)
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxPillY)
                        }
                    }
                    .clip(RoundedCornerShape(32.dp))
                    .clickable(onClick = onMaximize)
                    .testTag("in_app_floating_call_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemberAvatar(
                        emoji = callState.avatarEmoji,
                        colorHex = callState.avatarColorHex,
                        photoData = callState.avatarPhotoData,
                        nameForInitials = callState.title,
                        isGroupAvatar = callState.isGroupCall,
                        size = 36.dp,
                        cornerRadius = 18.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.widthIn(max = 110.dp)) {
                        Text(
                            text = callState.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                callState.isConnected -> TimeFormatters.formatDuration(callState.durationSec)
                                callState.isAccepted || !callState.isOutgoing -> "Conectando..."
                                else -> "Llamando..."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (callState.isConnected) OnlineGreen else Color(0xFF93C5FD)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (callState.isMuted) Color.White else Color.White.copy(alpha = 0.16f))
                            .testTag("floating_call_mute_button")
                    ) {
                        Icon(
                            imageVector = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = if (callState.isMuted) "Activar micrófono" else "Silenciar",
                            tint = if (callState.isMuted) DangerRed else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(DangerRed)
                            .testTag("floating_call_hangup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "Colgar llamada",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tag: String,
    compact: Boolean = false,
    buttonSize: androidx.compose.ui.unit.Dp = 52.dp,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(min = buttonSize)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.16f))
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF1A73E8) else Color.White,
                modifier = Modifier.size(if (compact) 21.dp else 24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 10.sp else 11.sp
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean, borderless view rendered when the OS enters Android Picture-in-Picture mode
 * during an active call (shows remote video or caller avatar + live timer without clipped controls).
 */
@Composable
fun CallPictureInPictureView(
    callState: ActiveCallUiState,
    webRtcCallManager: WebRtcCallManager? = null
) {
    val hasRemoteVideo by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideo ?: MutableStateFlow(false)
    }.collectAsState()
    val hasRemoteVideoFrame by remember(webRtcCallManager) {
        webRtcCallManager?.hasRemoteVideoFrame ?: MutableStateFlow(false)
    }.collectAsState()

    val pipBackdrop = Brush.verticalGradient(
        listOf(Color(0xFF0B1120), Color(0xFF1E293B))
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pipBackdrop)
            .testTag("system_pip_call_view")
    ) {
        val showPipLiveVideo = callState.callType == CallType.VIDEO &&
            callState.isConnected &&
            hasRemoteVideo &&
            hasRemoteVideoFrame
        if (callState.callType == CallType.VIDEO && hasRemoteVideo && webRtcCallManager != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).also { renderer ->
                        webRtcCallManager.bindRemoteVideoRenderer(renderer)
                    }
                },
                update = { renderer ->
                    webRtcCallManager.bindRemoteVideoRenderer(renderer)
                },
                onRelease = { renderer ->
                    webRtcCallManager.unbindRemoteVideoRenderer(renderer)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showPipLiveVideo && webRtcCallManager != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (callState.isConnected) OnlineGreen else Color(0xFF60A5FA))
                    )
                    Text(
                        text = if (callState.isConnected) {
                            "${callState.title} · ${TimeFormatters.formatDuration(callState.durationSec)}"
                        } else {
                            callState.title
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pipBackdrop)
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MemberAvatar(
                    emoji = callState.avatarEmoji,
                    colorHex = callState.avatarColorHex,
                    photoData = callState.avatarPhotoData,
                    nameForInitials = callState.title,
                    isGroupAvatar = callState.isGroupCall,
                    size = 56.dp,
                    cornerRadius = 28.dp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = callState.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (callState.isConnected) TimeFormatters.formatDuration(callState.durationSec) else "Conectando...",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (callState.isConnected) OnlineGreen else Color(0xFF93C5FD)
                )
            }
        }
    }
}
