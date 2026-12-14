package com.example.calls

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerationAndroid
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RendererCommon
import org.webrtc.RtpParameters
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

data class CaptureProfile(
    val width: Int,
    val height: Int,
    val fps: Int
)

class WebRtcCallManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
    private var proximityWakeLock: android.os.PowerManager.WakeLock? = null

    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var audioSender: RtpSender? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoSender: RtpSender? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var screenCapturer: ScreenCapturerAndroid? = null
    private var screenSurfaceTextureHelper: SurfaceTextureHelper? = null
    private var screenVideoSource: VideoSource? = null
    private var screenVideoTrack: VideoTrack? = null
    private var activeCameraWidth: Int = 640
    private var activeCameraHeight: Int = 480
    private var activeCameraFps: Int = 24

    private var boundLocalRenderer: SurfaceViewRenderer? = null
    private var boundRemoteRenderer: SurfaceViewRenderer? = null
    private val initializedRenderers = java.util.Collections.newSetFromMap(
        java.util.WeakHashMap<SurfaceViewRenderer, Boolean>()
    )

    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val sdpLock = Any()
    private var remoteDescriptionSet = false
    private var lastAppliedAnswerSdp: String? = null
    private var pendingRemoteAnswerSdp: String? = null
    private var lastAppliedOfferSdp: String? = null
    private var inFlightOfferSdp: String? = null
    @Volatile
    private var pendingRemoteRestartRequest: Boolean = false
    @Volatile
    private var remoteVideoHasValidDimensions: Boolean = false

    private var isCallerRole: Boolean = false
    private var currentIsVideoCall: Boolean = false
    private var currentIsSpeakerOn: Boolean = false
    private var cameraEnabledBeforeScreenShare: Boolean = true
    private var onOfferCreatedCallback: ((String) -> Unit)? = null
    private var onIceRestartRequestedCallback: (() -> Unit)? = null
    private var iceRestartCount: Int = 0
    private var lastIceRestartAtMs: Long = 0L
    private var pendingDisconnectRestartRunnable: Runnable? = null
    private var pendingCheckingRecoveryRunnable: Runnable? = null

    private val _hasRemoteVideo = MutableStateFlow(false)
    val hasRemoteVideo: StateFlow<Boolean> = _hasRemoteVideo.asStateFlow()

    private val _hasRemoteVideoFrame = MutableStateFlow(false)
    val hasRemoteVideoFrame: StateFlow<Boolean> = _hasRemoteVideoFrame.asStateFlow()

    private val _iceStateText = MutableStateFlow("Conectando red...")
    val iceStateText: StateFlow<String> = _iceStateText.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _isCameraStreaming = MutableStateFlow(false)
    val isCameraStreaming: StateFlow<Boolean> = _isCameraStreaming.asStateFlow()

    private val _isScreenSharing = MutableStateFlow(false)
    val isScreenSharing: StateFlow<Boolean> = _isScreenSharing.asStateFlow()

    companion object {
        @Volatile
        private var factoryInitialized = false

        const val TARGET_VIDEO_WIDTH = 1280
        const val TARGET_VIDEO_HEIGHT = 720
        const val TARGET_VIDEO_FPS = 30
        const val VIDEO_MAX_BITRATE_BPS = 2_000_000
        const val VIDEO_MIN_BITRATE_BPS = 250_000
        const val AUDIO_MAX_BITRATE_BPS = 48_000

        private const val MAX_ICE_RESTARTS = 12
        private const val ICE_RESTART_COOLDOWN_MS = 6_000L
        private const val REMOTE_RESTART_REQUEST_COOLDOWN_MS = 4_000L
        private const val DISCONNECT_RECOVERY_DELAY_MS = 2_500L
        private const val CHECKING_RECOVERY_DELAY_MS = 8_000L

        const val ICE_RESTART_SIGNAL_MID = "__FAMICHAT_CMD__"
        const val ICE_RESTART_SIGNAL_CMD = "ICE_RESTART_REQUEST"

        fun isIceRestartRequestSignal(sdpMid: String, candidate: String): Boolean =
            sdpMid == ICE_RESTART_SIGNAL_MID && candidate.startsWith(ICE_RESTART_SIGNAL_CMD)

        fun isValidRemoteVideoFrameSize(width: Int, height: Int): Boolean =
            width > 0 && height > 0

        /**
         * Builds the ordered TURN/TURNS server URI list.
         * When using the default public OpenRelay service, includes port 80 (UDP/TCP)
         * and port 443 TCP/TLS upfront because many mobile carriers block UDP on port 443.
         */
        fun buildTurnServerUris(customTurnUrl: String): List<String> {
            val parsed = TurnServerHelper.normalizeTurnUrls(customTurnUrl)
            val isOpenRelay = parsed.isEmpty() ||
                parsed.all { it.contains("openrelay.metered.ca", ignoreCase = true) }
            if (!isOpenRelay) return parsed
            return buildList {
                add("turn:openrelay.metered.ca:80")
                add("turn:openrelay.metered.ca:80?transport=tcp")
                add("turn:openrelay.metered.ca:443?transport=tcp")
                add("turns:openrelay.metered.ca:443?transport=tcp")
                parsed.forEach { uri ->
                    if (uri !in this) add(uri)
                }
            }
        }

        private val STUN_SERVERS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302",
            "stun:stun2.l.google.com:19302",
            "stun:stun3.l.google.com:19302",
            "stun:stun4.l.google.com:19302",
            "stun:openrelay.metered.ca:80"
        )

        /**
         * Selects the best camera capture profile up to 720p @ 30fps,
         * falling back gracefully on older front cameras.
         */
        fun selectOptimalCaptureProfile(
            supported: List<Pair<Int, Int>>,
            targetWidth: Int = TARGET_VIDEO_WIDTH,
            targetHeight: Int = TARGET_VIDEO_HEIGHT,
            targetFps: Int = TARGET_VIDEO_FPS
        ): CaptureProfile {
            if (supported.isEmpty()) {
                return CaptureProfile(targetWidth, targetHeight, targetFps)
            }
            val exactHd = supported.firstOrNull { (w, h) ->
                (w == targetWidth && h == targetHeight) || (w == targetHeight && h == targetWidth)
            }
            if (exactHd != null) {
                return CaptureProfile(exactHd.first, exactHd.second, targetFps)
            }
            val capped = supported.filter { (w, h) ->
                maxOf(w, h) <= maxOf(targetWidth, targetHeight) &&
                    minOf(w, h) <= minOf(targetWidth, targetHeight) &&
                    minOf(w, h) >= 360
            }
            val best = capped.maxByOrNull { (w, h) ->
                val pixels = w.toLong() * h.toLong()
                val aspectPenalty = kotlin.math.abs((w.toDouble() / h.coerceAtLeast(1)) - (16.0 / 9.0))
                pixels - (aspectPenalty * 120_000).toLong()
            } ?: supported.minByOrNull { (w, h) ->
                kotlin.math.abs(w - targetWidth) + kotlin.math.abs(h - targetHeight)
            } ?: (640 to 480)
            return CaptureProfile(best.first, best.second, targetFps)
        }

        /**
         * Tunes Opus voice parameters in SDP for WhatsApp-like clarity and resilience:
         * - useinbandfec=1 (Forward Error Correction for 4G/5G packet loss recovery)
         * - usedtx=1 (Discontinuous Transmission to save bandwidth for video during silence)
         * - maxaveragebitrate=48000 (48 kbps wideband HD voice)
         * - minptime=10 (low latency)
         */
        fun tuneSdpForHdQuality(sdp: String): String {
            if (sdp.isBlank()) return sdp
            val lineBreak = if (sdp.contains("\r\n")) "\r\n" else "\n"
            val lines = sdp.split("\r\n", "\n").toMutableList()
            val opusRtpmapRegex = Regex("^a=rtpmap:(\\d+) opus/48000(?:/\\d+)?$", RegexOption.IGNORE_CASE)
            var opusPayload: String? = null
            var opusRtpmapIndex = -1
            for (i in lines.indices) {
                val match = opusRtpmapRegex.matchEntire(lines[i].trim())
                if (match != null) {
                    opusPayload = match.groupValues[1]
                    opusRtpmapIndex = i
                    break
                }
            }
            if (opusPayload == null) return sdp

            val desiredParams = linkedMapOf(
                "minptime" to "10",
                "useinbandfec" to "1",
                "usedtx" to "1",
                "maxaveragebitrate" to AUDIO_MAX_BITRATE_BPS.toString()
            )
            val fmtpPrefix = "a=fmtp:$opusPayload "
            val fmtpIndex = lines.indexOfFirst { it.startsWith(fmtpPrefix) }
            if (fmtpIndex >= 0) {
                val existingRaw = lines[fmtpIndex].removePrefix(fmtpPrefix).trim()
                val existingMap = linkedMapOf<String, String>()
                existingRaw.split(";").forEach { part ->
                    val trimmed = part.trim()
                    if (trimmed.isNotEmpty()) {
                        val eq = trimmed.indexOf('=')
                        if (eq > 0) {
                            existingMap[trimmed.substring(0, eq).trim()] = trimmed.substring(eq + 1).trim()
                        } else {
                            existingMap[trimmed] = ""
                        }
                    }
                }
                desiredParams.forEach { (k, v) -> existingMap[k] = v }
                val rebuilt = existingMap.entries.joinToString(";") { (k, v) ->
                    if (v.isEmpty()) k else "$k=$v"
                }
                lines[fmtpIndex] = "$fmtpPrefix$rebuilt"
            } else if (opusRtpmapIndex >= 0) {
                val built = desiredParams.entries.joinToString(";") { (k, v) -> "$k=$v" }
                lines.add(opusRtpmapIndex + 1, "$fmtpPrefix$built")
            }
            return lines.joinToString(lineBreak)
        }
    }

    private var customTurnUrl: String = PreferencesManager.DEFAULT_TURN_URL
    private var customTurnUsername: String = PreferencesManager.DEFAULT_TURN_USERNAME
    private var customTurnCredential: String = PreferencesManager.DEFAULT_TURN_CREDENTIAL

    fun setCustomTurnConfig(url: String, username: String, credential: String) {
        customTurnUrl = url.trim().ifBlank { PreferencesManager.DEFAULT_TURN_URL }
        customTurnUsername = username.trim().ifBlank { PreferencesManager.DEFAULT_TURN_USERNAME }
        customTurnCredential = credential.trim().ifBlank { PreferencesManager.DEFAULT_TURN_CREDENTIAL }
    }

    fun ensureFactoryReady(): Boolean {
        if (peerConnectionFactory != null && eglBase != null) return true
        return try {
            synchronized(WebRtcCallManager::class.java) {
                if (!factoryInitialized) {
                    val initOptions = PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                    PeerConnectionFactory.initialize(initOptions)
                    factoryInitialized = true
                }
            }
            val egl = EglBase.create()
            eglBase = egl
            val audioModule = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioModule)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            audioModule.release()
            true
        } catch (_: Throwable) {
            _iceStateText.value = "Modo voz/señal activa"
            false
        }
    }

    private fun acquireLocks(isVideoCall: Boolean) {
        try {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            if (pm != null && wakeLock == null) {
                wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "FamiChat::CallWakeLock").apply {
                    setReferenceCounted(false)
                    acquire(4 * 60 * 60 * 1000L) // 4 hours safeguard
                }
            }
            val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            if (wm != null && wifiLock == null) {
                wifiLock = wm.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "FamiChat::CallWifiLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
            if (!isVideoCall && pm != null && proximityWakeLock == null) {
                if (pm.isWakeLockLevelSupported(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                    proximityWakeLock = pm.newWakeLock(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "FamiChat::ProximityWakeLock").apply {
                        setReferenceCounted(false)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseLocks() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        } catch (_: Throwable) {}
        try {
            wifiLock?.let { if (it.isHeld) it.release() }
            wifiLock = null
        } catch (_: Throwable) {}
        try {
            proximityWakeLock?.let { if (it.isHeld) it.release() }
            proximityWakeLock = null
        } catch (_: Throwable) {}
    }

    private fun initRenderer(renderer: SurfaceViewRenderer, egl: EglBase, isLocal: Boolean) {
        if (!initializedRenderers.contains(renderer)) {
            try {
                val events = if (!isLocal) {
                    object : RendererCommon.RendererEvents {
                        override fun onFirstFrameRendered() {
                            if (remoteVideoHasValidDimensions) {
                                _hasRemoteVideoFrame.value = true
                            }
                        }

                        override fun onFrameResolutionChanged(videoWidth: Int, videoHeight: Int, rotation: Int) {
                            val valid = isValidRemoteVideoFrameSize(videoWidth, videoHeight)
                            remoteVideoHasValidDimensions = valid
                            _hasRemoteVideoFrame.value = valid
                        }
                    }
                } else {
                    null
                }
                renderer.init(egl.eglBaseContext, events)
                renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                renderer.setEnableHardwareScaler(true)
                if (isLocal) {
                    renderer.setZOrderMediaOverlay(true)
                    renderer.setMirror(_isFrontCamera.value)
                }
                initializedRenderers.add(renderer)
            } catch (_: Throwable) {
            }
        }
    }

    private fun configureAudioRouting(enableSpeaker: Boolean) {
        try {
            currentIsSpeakerOn = enableSpeaker
            val am = audioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { prev -> runCatching { am.abandonAudioFocusRequest(prev) } }
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                            try {
                                am.mode = AudioManager.MODE_IN_COMMUNICATION
                                setSpeakerphone(currentIsSpeakerOn)
                            } catch (_: Throwable) {}
                        }
                    }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                            try {
                                am.mode = AudioManager.MODE_IN_COMMUNICATION
                                setSpeakerphone(currentIsSpeakerOn)
                            } catch (_: Throwable) {}
                        }
                    },
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            setSpeakerphone(enableSpeaker)
        } catch (_: Throwable) {
        }
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphone(enabled: Boolean) {
        currentIsSpeakerOn = enabled
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val targetDevice = if (enabled) {
                    devices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    // Automatically prefer Bluetooth / wired headset when speaker is off, else earpiece
                    devices.firstOrNull {
                        it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                    } ?: devices.firstOrNull {
                        it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
                    } ?: devices.firstOrNull {
                        it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                }
                if (targetDevice != null) {
                    am.setCommunicationDevice(targetDevice)
                } else {
                    am.isSpeakerphoneOn = enabled
                }
            } else {
                if (!enabled && am.isBluetoothScoAvailableOffCall) {
                    runCatching { am.startBluetoothSco() }
                    runCatching { am.isBluetoothScoOn = true }
                } else {
                    runCatching { am.isBluetoothScoOn = false }
                    runCatching { am.stopBluetoothSco() }
                }
                am.isSpeakerphoneOn = enabled
            }

            // Proximity sensor management for handset voice calls
            try {
                if (enabled || currentIsVideoCall) {
                    if (proximityWakeLock?.isHeld == true) {
                        proximityWakeLock?.release()
                    }
                } else {
                    if (proximityWakeLock?.isHeld == false) {
                        proximityWakeLock?.acquire(4 * 60 * 60 * 1000L)
                    }
                }
            } catch (_: Throwable) {}
        } catch (_: Throwable) {
        }
    }

    private fun applyAdaptiveMediaBitrates() {
        try {
            videoSender?.let { sender ->
                val params = sender.parameters
                params.degradationPreference = RtpParameters.DegradationPreference.BALANCED
                params.encodings?.forEach { enc ->
                    enc.maxBitrateBps = VIDEO_MAX_BITRATE_BPS
                    enc.minBitrateBps = VIDEO_MIN_BITRATE_BPS
                    enc.maxFramerate = TARGET_VIDEO_FPS
                }
                sender.parameters = params
            }
        } catch (_: Throwable) {
        }
        try {
            audioSender?.let { sender ->
                val params = sender.parameters
                params.encodings?.forEach { enc ->
                    enc.maxBitrateBps = AUDIO_MAX_BITRATE_BPS
                }
                sender.parameters = params
            }
        } catch (_: Throwable) {
        }
    }

    private fun cancelPendingDisconnectRecovery() {
        pendingDisconnectRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDisconnectRestartRunnable = null
    }

    private fun cancelPendingCheckingRecovery() {
        pendingCheckingRecoveryRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingCheckingRecoveryRunnable = null
    }

    private fun scheduleCheckingRecoveryIfNeeded() {
        if (iceRestartCount >= MAX_ICE_RESTARTS) return
        cancelPendingCheckingRecovery()
        val runnable = Runnable {
            val pc = peerConnection ?: return@Runnable
            if (pc.iceConnectionState() != PeerConnection.IceConnectionState.CHECKING) return@Runnable
            if (!remoteDescriptionSet) {
                if (isCallerRole) pendingRemoteRestartRequest = true
                return@Runnable
            }
            if (iceRestartCount >= MAX_ICE_RESTARTS) return@Runnable
            val now = System.currentTimeMillis()
            if (now - lastIceRestartAtMs < ICE_RESTART_COOLDOWN_MS) return@Runnable
            if (isCallerRole) {
                if (pc.signalingState() == PeerConnection.SignalingState.STABLE) {
                    executeCallerIceRestart(pc)
                } else {
                    pendingRemoteRestartRequest = true
                }
            } else {
                iceRestartCount++
                lastIceRestartAtMs = now
                _iceStateText.value = "Solicitando reconexión..."
                onIceRestartRequestedCallback?.invoke()
            }
        }
        pendingCheckingRecoveryRunnable = runnable
        mainHandler.postDelayed(runnable, CHECKING_RECOVERY_DELAY_MS)
    }

    private fun scheduleIceRestartIfNeeded(immediate: Boolean) {
        if (!remoteDescriptionSet) return
        if (iceRestartCount >= MAX_ICE_RESTARTS) return
        val now = System.currentTimeMillis()
        if (now - lastIceRestartAtMs < ICE_RESTART_COOLDOWN_MS) return

        cancelPendingDisconnectRecovery()
        val runnable = Runnable {
            val pc = peerConnection ?: return@Runnable
            if (!remoteDescriptionSet) return@Runnable
            val state = pc.iceConnectionState()
            if (state != PeerConnection.IceConnectionState.DISCONNECTED &&
                state != PeerConnection.IceConnectionState.FAILED
            ) {
                return@Runnable
            }
            if (iceRestartCount >= MAX_ICE_RESTARTS) return@Runnable
            if (isCallerRole) {
                if (pc.signalingState() != PeerConnection.SignalingState.STABLE) {
                    pendingRemoteRestartRequest = true
                    return@Runnable
                }
                executeCallerIceRestart(pc)
            } else {
                iceRestartCount++
                lastIceRestartAtMs = System.currentTimeMillis()
                _iceStateText.value = "Solicitando reconexión..."
                onIceRestartRequestedCallback?.invoke()
            }
        }
        pendingDisconnectRestartRunnable = runnable
        val delayMs = if (immediate) 1_500L else DISCONNECT_RECOVERY_DELAY_MS
        mainHandler.postDelayed(runnable, delayMs)
    }

    fun performCallerIceRestartFromRemoteRequest() {
        mainHandler.post {
            if (!isCallerRole) return@post
            val pc = peerConnection
            if (pc == null || !remoteDescriptionSet || pc.signalingState() != PeerConnection.SignalingState.STABLE) {
                pendingRemoteRestartRequest = true
                return@post
            }
            if (iceRestartCount >= MAX_ICE_RESTARTS) return@post
            val now = System.currentTimeMillis()
            if (now - lastIceRestartAtMs < REMOTE_RESTART_REQUEST_COOLDOWN_MS) return@post
            pendingRemoteRestartRequest = false
            executeCallerIceRestart(pc)
        }
    }

    private fun drainPendingRemoteRestartRequest() {
        if (!pendingRemoteRestartRequest || !isCallerRole) return
        val pc = peerConnection ?: return
        if (!remoteDescriptionSet || pc.signalingState() != PeerConnection.SignalingState.STABLE) return
        pendingRemoteRestartRequest = false
        performCallerIceRestartFromRemoteRequest()
    }

    private fun executeCallerIceRestart(pc: PeerConnection) {
        if (!remoteDescriptionSet || pc.signalingState() != PeerConnection.SignalingState.STABLE) return
        iceRestartCount++
        lastIceRestartAtMs = System.currentTimeMillis()
        _iceStateText.value = "Reconectando red..."
        try {
            val restartConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(
                    MediaConstraints.KeyValuePair(
                        "OfferToReceiveVideo",
                        if (currentIsVideoCall) "true" else "false"
                    )
                )
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return
                        val tuned = SessionDescription(desc.type, tuneSdpForHdQuality(desc.description))
                        pc.setLocalDescription(
                            object : SimpleSdpObserver() {
                                override fun onSetSuccess() {
                                    onOfferCreatedCallback?.invoke(tuned.description)
                                    val queuedAnswer = synchronized(sdpLock) { pendingRemoteAnswerSdp }
                                    if (!queuedAnswer.isNullOrBlank()) {
                                        applyRemoteAnswerIfNeeded(queuedAnswer)
                                    }
                                }
                            },
                            tuned
                        )
                    }
                },
                restartConstraints
            )
        } catch (_: Throwable) {
        }
    }

    private fun createPeerConnectionAndTracks(
        isVideoCall: Boolean,
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onIceConnected: () -> Unit
    ): PeerConnection? {
        closeSessionInternal(clearRenderers = false, clearPendingSignalState = false)
        if (!ensureFactoryReady()) return null
        val factory = peerConnectionFactory ?: return null
        val egl = eglBase ?: return null

        currentIsVideoCall = isVideoCall
        configureAudioRouting(enableSpeaker = isVideoCall)
        acquireLocks(isVideoCall = isVideoCall)

        val iceServers = buildList {
            STUN_SERVERS.forEach { stun ->
                add(PeerConnection.IceServer.builder(stun).createIceServer())
            }
            val turnUrls = buildTurnServerUris(customTurnUrl)
            turnUrls.forEach { turnUri ->
                add(
                    PeerConnection.IceServer.builder(turnUri)
                        .setUsername(customTurnUsername)
                        .setPassword(customTurnCredential)
                        .createIceServer()
                )
            }
        }
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceCandidatePoolSize = 4
        }

        val pc = factory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    when (state) {
                        PeerConnection.IceConnectionState.CHECKING -> {
                            _iceStateText.value = "Estableciendo audio/video HD..."
                            scheduleCheckingRecoveryIfNeeded()
                        }
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            cancelPendingDisconnectRecovery()
                            cancelPendingCheckingRecovery()
                            iceRestartCount = 0
                            pendingRemoteRestartRequest = false
                            applyAdaptiveMediaBitrates()
                            _iceStateText.value = if (currentIsVideoCall) "Video HD en vivo" else "Voz HD en vivo"
                            mainHandler.post { onIceConnected() }
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            cancelPendingCheckingRecovery()
                            _iceStateText.value = "Reconectando señal..."
                            scheduleIceRestartIfNeeded(immediate = false)
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            cancelPendingCheckingRecovery()
                            remoteVideoHasValidDimensions = false
                            _hasRemoteVideoFrame.value = false
                            _iceStateText.value = "Reintentando conexión..."
                            scheduleIceRestartIfNeeded(immediate = true)
                        }
                        else -> {}
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) {
                        onLocalIceCandidate(candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {}
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        track.setEnabled(true)
                        remoteVideoTrack = track
                        _hasRemoteVideo.value = true
                        mainHandler.post {
                            boundRemoteRenderer?.let { renderer ->
                                eglBase?.let { egl -> initRenderer(renderer, egl, isLocal = false) }
                                runCatching { track.addSink(renderer) }
                            }
                        }
                    }
                }
            }
        ) ?: return null

        peerConnection = pc

        // Audio track (crystal-clear voice with AEC/NS/AGC)
        try {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googTypingNoiseDetection", "true"))
            }
            val aSource = factory.createAudioSource(audioConstraints)
            audioSource = aSource
            val aTrack = factory.createAudioTrack("FAMICHAT_AUDIO_0", aSource)
            aTrack.setEnabled(true)
            localAudioTrack = aTrack
            audioSender = pc.addTrack(aTrack, listOf("FAMICHAT_STREAM"))
        } catch (_: Throwable) {
        }

        // Video track (HD 720p @ 30fps with automatic fallback for older cameras)
        val hasCameraPermission = androidx.core.content.ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (isVideoCall && hasCameraPermission) {
            try {
                val enumerator = Camera2Enumerator(appContext)
                val deviceNames = enumerator.deviceNames
                val frontName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                    ?: deviceNames.firstOrNull()
                if (frontName != null) {
                    _isFrontCamera.value = enumerator.isFrontFacing(frontName)
                    val capturer = enumerator.createCapturer(frontName, null)
                    if (capturer != null) {
                        videoCapturer = capturer
                        val texHelper = SurfaceTextureHelper.create("FamiChatCamThread", egl.eglBaseContext)
                        surfaceTextureHelper = texHelper
                        val vSource = factory.createVideoSource(capturer.isScreencast)
                        videoSource = vSource
                        capturer.initialize(texHelper, appContext, vSource.capturerObserver)

                        val supportedFormats: List<CameraEnumerationAndroid.CaptureFormat> = runCatching {
                            enumerator.getSupportedFormats(frontName)
                        }.getOrNull().orEmpty()
                        val profile = selectOptimalCaptureProfile(
                            supported = supportedFormats.map { it.width to it.height },
                            targetWidth = TARGET_VIDEO_WIDTH,
                            targetHeight = TARGET_VIDEO_HEIGHT,
                            targetFps = TARGET_VIDEO_FPS
                        )
                        val maxSupportedFps = supportedFormats
                            .firstOrNull { it.width == profile.width && it.height == profile.height }
                            ?.framerate?.max?.let { it / 1000 }
                            ?.coerceIn(15, TARGET_VIDEO_FPS)
                            ?: TARGET_VIDEO_FPS

                        runCatching {
                            capturer.startCapture(profile.width, profile.height, maxSupportedFps)
                            activeCameraWidth = profile.width
                            activeCameraHeight = profile.height
                            activeCameraFps = maxSupportedFps
                            _isCameraStreaming.value = true
                        }.onFailure {
                            runCatching {
                                capturer.startCapture(640, 480, 24)
                                activeCameraWidth = 640
                                activeCameraHeight = 480
                                activeCameraFps = 24
                                _isCameraStreaming.value = true
                            }
                        }

                        val vTrack = factory.createVideoTrack("FAMICHAT_VIDEO_0", vSource)
                        vTrack.setEnabled(true)
                        localVideoTrack = vTrack
                        videoSender = pc.addTrack(vTrack, listOf("FAMICHAT_STREAM"))

                        mainHandler.post {
                            boundLocalRenderer?.let { renderer ->
                                initRenderer(renderer, egl, isLocal = true)
                                runCatching { vTrack.addSink(renderer) }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        applyAdaptiveMediaBitrates()
        return pc
    }

    fun startCallerSession(
        isVideoCall: Boolean,
        onOfferCreated: (String) -> Unit,
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onIceConnected: () -> Unit = {},
        onCallError: (String) -> Unit = {}
    ) {
        try {
            val pc = createPeerConnectionAndTracks(isVideoCall, onLocalIceCandidate, onIceConnected)
            if (pc == null) {
                onCallError("No se pudo iniciar la conexión de la llamada.")
                return
            }
            isCallerRole = true
            onOfferCreatedCallback = onOfferCreated
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(
                    MediaConstraints.KeyValuePair(
                        "OfferToReceiveVideo",
                        if (isVideoCall) "true" else "false"
                    )
                )
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) {
                            onCallError("No se pudo preparar la llamada.")
                            return
                        }
                        val tuned = SessionDescription(desc.type, tuneSdpForHdQuality(desc.description))
                        pc.setLocalDescription(
                            object : SimpleSdpObserver() {
                                override fun onSetSuccess() {
                                    onOfferCreated(tuned.description)
                                    val queuedAnswer = synchronized(sdpLock) { pendingRemoteAnswerSdp }
                                    if (!queuedAnswer.isNullOrBlank()) {
                                        applyRemoteAnswerIfNeeded(queuedAnswer)
                                    }
                                }

                                override fun onSetFailure(error: String?) {
                                    onCallError("Error al configurar la llamada.")
                                }
                            },
                            tuned
                        )
                    }

                    override fun onCreateFailure(error: String?) {
                        onCallError("Error al iniciar la llamada.")
                    }
                },
                constraints
            )
        } catch (_: Throwable) {
            onCallError("No se pudo iniciar la llamada.")
        }
    }

    fun startCalleeSession(
        isVideoCall: Boolean,
        offerSdp: String,
        onAnswerCreated: (String) -> Unit,
        onLocalIceCandidate: (IceCandidate) -> Unit,
        onIceRestartRequested: () -> Unit = {},
        onIceConnected: () -> Unit = {},
        onCallError: (String) -> Unit = {}
    ) {
        try {
            val pc = createPeerConnectionAndTracks(isVideoCall, onLocalIceCandidate, onIceConnected)
            if (pc == null) {
                onCallError("No se pudo conectar la llamada.")
                return
            }
            isCallerRole = false
            onIceRestartRequestedCallback = onIceRestartRequested
            synchronized(sdpLock) {
                inFlightOfferSdp = offerSdp
            }
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, tuneSdpForHdQuality(offerSdp))
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        synchronized(sdpLock) {
                            lastAppliedOfferSdp = offerSdp
                            inFlightOfferSdp = null
                        }
                        remoteDescriptionSet = true
                        drainPendingCandidates()
                        val constraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            mandatory.add(
                                MediaConstraints.KeyValuePair(
                                    "OfferToReceiveVideo",
                                    if (isVideoCall) "true" else "false"
                                )
                            )
                        }
                        pc.createAnswer(
                            object : SimpleSdpObserver() {
                                override fun onCreateSuccess(desc: SessionDescription?) {
                                    if (desc == null) {
                                        onCallError("No se pudo contestar la llamada.")
                                        return
                                    }
                                    val tuned = SessionDescription(desc.type, tuneSdpForHdQuality(desc.description))
                                    pc.setLocalDescription(
                                        object : SimpleSdpObserver() {
                                            override fun onSetSuccess() {
                                                applyAdaptiveMediaBitrates()
                                                onAnswerCreated(tuned.description)
                                            }

                                            override fun onSetFailure(error: String?) {
                                                onCallError("Error al conectar el audio o video.")
                                            }
                                        },
                                        tuned
                                    )
                                }

                                override fun onCreateFailure(error: String?) {
                                    onCallError("No se pudo responder la llamada.")
                                }
                            },
                            constraints
                        )
                    }

                    override fun onSetFailure(error: String?) {
                        synchronized(sdpLock) {
                            if (inFlightOfferSdp == offerSdp) inFlightOfferSdp = null
                        }
                        onCallError("Error de señalización en la llamada.")
                    }
                },
                remoteOffer
            )
        } catch (_: Throwable) {
            synchronized(sdpLock) {
                if (inFlightOfferSdp == offerSdp) inFlightOfferSdp = null
            }
            onCallError("No se pudo conectar la llamada.")
        }
    }

    /**
     * Handles a renegotiation / ICE-restart SDP offer sent by the caller when the network changes.
     */
    fun handleRemoteIceRestartOffer(
        offerSdp: String,
        onAnswerCreated: (String) -> Unit,
        onCallError: (String) -> Unit = {}
    ) {
        if (offerSdp.isBlank()) return
        synchronized(sdpLock) {
            if (offerSdp == lastAppliedOfferSdp || offerSdp == inFlightOfferSdp) return
        }
        val pc = peerConnection ?: return
        try {
            synchronized(sdpLock) {
                inFlightOfferSdp = offerSdp
            }
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, tuneSdpForHdQuality(offerSdp))
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        synchronized(sdpLock) {
                            lastAppliedOfferSdp = offerSdp
                            inFlightOfferSdp = null
                        }
                        remoteDescriptionSet = true
                        drainPendingCandidates()
                        val constraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            mandatory.add(
                                MediaConstraints.KeyValuePair(
                                    "OfferToReceiveVideo",
                                    if (currentIsVideoCall) "true" else "false"
                                )
                            )
                        }
                        pc.createAnswer(
                            object : SimpleSdpObserver() {
                                override fun onCreateSuccess(desc: SessionDescription?) {
                                    if (desc == null) return
                                    val tuned = SessionDescription(desc.type, tuneSdpForHdQuality(desc.description))
                                    pc.setLocalDescription(
                                        object : SimpleSdpObserver() {
                                            override fun onSetSuccess() {
                                                applyAdaptiveMediaBitrates()
                                                onAnswerCreated(tuned.description)
                                            }

                                            override fun onSetFailure(error: String?) {
                                                onCallError("Se perdió la reconexión de la llamada.")
                                            }
                                        },
                                        tuned
                                    )
                                }

                                override fun onCreateFailure(error: String?) {
                                    onCallError("Se perdió la reconexión de la llamada.")
                                }
                            },
                            constraints
                        )
                    }

                    override fun onSetFailure(error: String?) {
                        synchronized(sdpLock) {
                            if (inFlightOfferSdp == offerSdp) inFlightOfferSdp = null
                        }
                        onCallError("Se perdió la reconexión de la llamada.")
                    }
                },
                remoteOffer
            )
        } catch (_: Throwable) {
            synchronized(sdpLock) {
                if (inFlightOfferSdp == offerSdp) inFlightOfferSdp = null
            }
            onCallError("Se perdió la reconexión de la llamada.")
        }
    }

    fun applyRemoteAnswerIfNeeded(answerSdp: String) {
        if (answerSdp.isBlank()) return
        val pc = peerConnection
        synchronized(sdpLock) {
            if (answerSdp == lastAppliedAnswerSdp) return
            if (pc == null || pc.signalingState() != PeerConnection.SignalingState.HAVE_LOCAL_OFFER) {
                pendingRemoteAnswerSdp = answerSdp
                return
            }
            if (pendingRemoteAnswerSdp == answerSdp) {
                pendingRemoteAnswerSdp = null
            }
        }
        val activePc = pc ?: return
        try {
            val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, tuneSdpForHdQuality(answerSdp))
            activePc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        synchronized(sdpLock) {
                            lastAppliedAnswerSdp = answerSdp
                            if (pendingRemoteAnswerSdp == answerSdp) {
                                pendingRemoteAnswerSdp = null
                            }
                        }
                        remoteDescriptionSet = true
                        drainPendingCandidates()
                        applyAdaptiveMediaBitrates()
                        mainHandler.post { drainPendingRemoteRestartRequest() }
                    }

                    override fun onSetFailure(error: String?) {
                        synchronized(sdpLock) {
                            if (lastAppliedAnswerSdp == answerSdp) {
                                lastAppliedAnswerSdp = null
                            }
                        }
                    }
                },
                remoteAnswer
            )
        } catch (_: Throwable) {
        }
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidateSdp: String) {
        if (candidateSdp.isBlank()) return
        try {
            val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateSdp)
            val pc = peerConnection
            if (pc != null && remoteDescriptionSet) {
                pc.addIceCandidate(candidate)
            } else {
                synchronized(pendingRemoteCandidates) {
                    pendingRemoteCandidates.add(candidate)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun drainPendingCandidates() {
        val pc = peerConnection ?: return
        synchronized(pendingRemoteCandidates) {
            val copy = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
            copy.forEach { cand ->
                runCatching { pc.addIceCandidate(cand) }
            }
        }
    }

    fun setMuted(muted: Boolean) {
        try {
            localAudioTrack?.setEnabled(!muted)
            audioManager?.isMicrophoneMute = muted
        } catch (_: Throwable) {
        }
    }

    fun hasLocalVideoTrack(): Boolean = localVideoTrack != null

    fun setCameraEnabled(enabled: Boolean) {
        try {
            localVideoTrack?.setEnabled(enabled)
        } catch (_: Throwable) {
        }
    }

    fun switchCamera() {
        try {
            val capturer = videoCapturer ?: return
            capturer.switchCamera(
                object : CameraVideoCapturer.CameraSwitchHandler {
                    override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                        _isFrontCamera.value = isFrontCamera
                        mainHandler.post {
                            boundLocalRenderer?.setMirror(isFrontCamera)
                        }
                    }

                    override fun onCameraSwitchError(errorDescription: String?) {}
                }
            )
        } catch (_: Throwable) {
        }
    }

    fun startScreenShare(
        mediaProjectionPermissionResultCode: Int,
        data: Intent,
        onProjectionStopped: () -> Unit = {}
    ): Boolean {
        if (mediaProjectionPermissionResultCode != android.app.Activity.RESULT_OK) return false
        val factory = peerConnectionFactory ?: return false
        val egl = eglBase ?: return false
        val sender = videoSender ?: return false
        return try {
            disposeScreenShareResources()
            val capturer = ScreenCapturerAndroid(
                data,
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        mainHandler.post {
                            if (_isScreenSharing.value) {
                                stopScreenShare()
                                onProjectionStopped()
                            }
                        }
                    }
                }
            )
            val texHelper = SurfaceTextureHelper.create("FamiChatScreenThread", egl.eglBaseContext)
            val sSource = factory.createVideoSource(true)
            capturer.initialize(texHelper, appContext, sSource.capturerObserver)

            val dm = appContext.resources.displayMetrics
            val maxDim = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
            val scale = minOf(1f, 1280f / maxDim)
            val captureW = ((dm.widthPixels * scale).toInt() / 2 * 2).coerceIn(360, 1280)
            val captureH = ((dm.heightPixels * scale).toInt() / 2 * 2).coerceIn(360, 1280)
            capturer.startCapture(captureW, captureH, 15)

            cameraEnabledBeforeScreenShare = localVideoTrack?.enabled() ?: false
            runCatching { videoCapturer?.stopCapture() }
            boundLocalRenderer?.let { r -> runCatching { localVideoTrack?.removeSink(r) } }

            val sTrack = factory.createVideoTrack("FAMICHAT_SCREEN_0", sSource)
            sTrack.setEnabled(true)
            sender.setTrack(sTrack, false)

            screenCapturer = capturer
            screenSurfaceTextureHelper = texHelper
            screenVideoSource = sSource
            screenVideoTrack = sTrack
            _isScreenSharing.value = true

            mainHandler.post {
                boundLocalRenderer?.let { renderer ->
                    initRenderer(renderer, egl, isLocal = true)
                    renderer.setMirror(false)
                    runCatching { sTrack.addSink(renderer) }
                }
            }
            true
        } catch (_: Throwable) {
            disposeScreenShareResources()
            _isScreenSharing.value = false
            false
        }
    }

    fun stopScreenShare() {
        val wasSharing = _isScreenSharing.value || screenCapturer != null || screenVideoTrack != null
        _isScreenSharing.value = false
        try {
            boundLocalRenderer?.let { r -> runCatching { screenVideoTrack?.removeSink(r) } }
            localVideoTrack?.let { camTrack ->
                runCatching { camTrack.setEnabled(cameraEnabledBeforeScreenShare) }
                runCatching { videoSender?.setTrack(camTrack, false) }
            }
            if (currentIsVideoCall && cameraEnabledBeforeScreenShare) {
                runCatching {
                    videoCapturer?.startCapture(activeCameraWidth, activeCameraHeight, activeCameraFps)
                }.onFailure {
                    runCatching { videoCapturer?.startCapture(640, 480, 24) }
                }
            }
            mainHandler.post {
                val renderer = boundLocalRenderer
                val camTrack = localVideoTrack
                if (renderer != null && camTrack != null) {
                    renderer.setMirror(_isFrontCamera.value)
                    runCatching { camTrack.removeSink(renderer) }
                    runCatching { camTrack.addSink(renderer) }
                }
            }
        } catch (_: Throwable) {
        }
        if (wasSharing) {
            disposeScreenShareResources()
        }
    }

    private fun disposeScreenShareResources() {
        try {
            screenCapturer?.let { cap ->
                runCatching { cap.stopCapture() }
                runCatching { cap.dispose() }
            }
            screenCapturer = null
        } catch (_: Throwable) {}
        try {
            screenSurfaceTextureHelper?.dispose()
            screenSurfaceTextureHelper = null
        } catch (_: Throwable) {}
        try {
            screenVideoTrack?.dispose()
            screenVideoTrack = null
            screenVideoSource?.dispose()
            screenVideoSource = null
        } catch (_: Throwable) {}
    }

    fun bindLocalVideoRenderer(renderer: SurfaceViewRenderer) {
        boundLocalRenderer = renderer
        mainHandler.post {
            if (boundLocalRenderer !== renderer) return@post
            try {
                val egl = eglBase
                if (egl != null) {
                    initRenderer(renderer, egl, isLocal = true)
                    val activeTrack = if (_isScreenSharing.value) screenVideoTrack ?: localVideoTrack else localVideoTrack
                    renderer.setMirror(!_isScreenSharing.value && _isFrontCamera.value)
                    activeTrack?.let { track ->
                        runCatching { track.removeSink(renderer) }
                        runCatching { track.addSink(renderer) }
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun unbindLocalVideoRenderer(renderer: SurfaceViewRenderer) {
        mainHandler.post {
            runCatching { localVideoTrack?.removeSink(renderer) }
            runCatching { screenVideoTrack?.removeSink(renderer) }
            if (boundLocalRenderer === renderer) {
                boundLocalRenderer = null
            }
            if (initializedRenderers.remove(renderer)) {
                runCatching { renderer.release() }
            }
        }
    }

    fun bindRemoteVideoRenderer(renderer: SurfaceViewRenderer) {
        boundRemoteRenderer = renderer
        mainHandler.post {
            if (boundRemoteRenderer !== renderer) return@post
            try {
                val egl = eglBase
                if (egl != null) {
                    initRenderer(renderer, egl, isLocal = false)
                    remoteVideoTrack?.let { track ->
                        runCatching { track.removeSink(renderer) }
                        runCatching { track.addSink(renderer) }
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun unbindRemoteVideoRenderer(renderer: SurfaceViewRenderer) {
        mainHandler.post {
            runCatching { remoteVideoTrack?.removeSink(renderer) }
            runCatching { renderer.clearImage() }
            if (boundRemoteRenderer === renderer) {
                boundRemoteRenderer = null
                remoteVideoHasValidDimensions = false
                _hasRemoteVideoFrame.value = false
            }
            if (initializedRenderers.remove(renderer)) {
                runCatching { renderer.release() }
            }
        }
    }

    fun prepareNewCallSession() {
        closeSessionInternal(clearRenderers = false, clearPendingSignalState = true)
    }

    private fun closeSessionInternal(
        clearRenderers: Boolean = true,
        clearPendingSignalState: Boolean = true
    ) {
        releaseLocks()
        cancelPendingDisconnectRecovery()
        cancelPendingCheckingRecovery()
        isCallerRole = false
        currentIsVideoCall = false
        _isCameraStreaming.value = false
        onOfferCreatedCallback = null
        onIceRestartRequestedCallback = null
        iceRestartCount = 0
        lastIceRestartAtMs = 0L
        remoteDescriptionSet = false
        synchronized(sdpLock) {
            lastAppliedAnswerSdp = null
            lastAppliedOfferSdp = null
            inFlightOfferSdp = null
            if (clearPendingSignalState) {
                pendingRemoteAnswerSdp = null
            }
        }
        if (clearPendingSignalState) {
            pendingRemoteRestartRequest = false
            synchronized(pendingRemoteCandidates) {
                pendingRemoteCandidates.clear()
            }
        }
        remoteVideoHasValidDimensions = false
        _hasRemoteVideo.value = false
        _hasRemoteVideoFrame.value = false
        _isScreenSharing.value = false
        cameraEnabledBeforeScreenShare = true
        _iceStateText.value = "Conectando red..."

        try {
            val localR = boundLocalRenderer
            val remoteR = boundRemoteRenderer
            localR?.let { r ->
                runCatching { localVideoTrack?.removeSink(r) }
                runCatching { screenVideoTrack?.removeSink(r) }
            }
            remoteR?.let { r -> runCatching { remoteVideoTrack?.removeSink(r) } }
            if (clearRenderers) {
                boundLocalRenderer = null
                boundRemoteRenderer = null
                mainHandler.post {
                    listOfNotNull(localR, remoteR).forEach { r ->
                        if (initializedRenderers.remove(r)) {
                            runCatching { r.release() }
                        }
                    }
                    initializedRenderers.clear()
                }
            }
        } catch (_: Throwable) {
        }

        disposeScreenShareResources()

        try {
            videoCapturer?.let { cap ->
                runCatching { cap.stopCapture() }
                runCatching { cap.dispose() }
            }
            videoCapturer = null
        } catch (_: Throwable) {
        }

        try {
            surfaceTextureHelper?.dispose()
            surfaceTextureHelper = null
        } catch (_: Throwable) {
        }

        try {
            localVideoTrack?.dispose()
            localVideoTrack = null
            videoSender = null
            remoteVideoTrack = null
            videoSource?.dispose()
            videoSource = null
        } catch (_: Throwable) {
        }

        try {
            localAudioTrack?.dispose()
            localAudioTrack = null
            audioSender = null
            audioSource?.dispose()
            audioSource = null
        } catch (_: Throwable) {
        }

        try {
            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null
        } catch (_: Throwable) {
        }

        try {
            val am = audioManager
            if (am != null) {
                am.isMicrophoneMute = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    runCatching {
                        am.isBluetoothScoOn = false
                        am.stopBluetoothSco()
                    }
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                }
                am.mode = AudioManager.MODE_NORMAL
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(null)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun closeSession() {
        closeSessionInternal()
    }

    fun disposeFactory() {
        closeSessionInternal()
        try {
            peerConnectionFactory?.dispose()
            peerConnectionFactory = null
        } catch (_: Throwable) {
        }
        try {
            eglBase?.release()
            eglBase = null
        } catch (_: Throwable) {
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
