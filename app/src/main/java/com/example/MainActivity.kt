package com.example

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppFontScale
import com.example.data.local.AppThemeMode
import com.example.data.local.PreferencesManager
import com.example.data.model.CallType
import com.example.data.model.ChatType
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.PresenceStatus
import com.example.data.remote.FamilyCloudRepository
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.authStateFlow
import com.example.ui.components.PinVerificationDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AdminAdvancedSettingsScreen
import com.example.ui.screens.AdminDiagnosticsScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AppUpdatesScreen
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.CallPictureInPictureView
import com.example.ui.screens.InAppFloatingCallOverlay
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.FamilyHelpScreen
import com.example.ui.screens.FamilySetupScreen
import com.example.ui.screens.FontSizeSettingsScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.LicensesScreen
import com.example.ui.screens.MainHomeScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.ProfileSelectorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WhatsNewScreen
import com.example.ui.theme.FamiChatTheme
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.FamilyViewModel
import com.example.ui.viewmodel.MainTab
import com.example.util.FamiChatNotificationHelper
import com.example.util.StartupTimelineTracker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

object Routes {
    const val SELECTOR = "selector"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings_appearance"
    const val SETTINGS_FONT_SIZE = "settings_font_size"
    const val SETTINGS_WHATS_NEW = "settings_whats_new"
    const val SETTINGS_LICENSES = "settings_licenses"
    const val SETTINGS_ABOUT = "settings_about"
    const val SETTINGS_HELP = "settings_help"
    const val UPDATES = "updates"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN_ADVANCED = "admin_advanced"
    const val ADMIN_DIAGNOSTICS = "admin_diagnostics"
    const val ADMIN = "admin"
    const val CHAT = "chat/{chatId}"
    fun chat(chatId: String) = "chat/$chatId"
}

class MainActivity : ComponentActivity() {
    companion object {
        private const val SPLASH_MAX_HOLD_MS = 2_000L
        const val ACTION_PIP_TOGGLE_MUTE = "com.example.calls.ACTION_PIP_TOGGLE_MUTE"
        const val ACTION_PIP_END_CALL = "com.example.calls.ACTION_PIP_END_CALL"

        fun shouldUseSystemPip(activeCall: ActiveCallUiState?): Boolean =
            activeCall != null && activeCall.callType == CallType.VIDEO
    }

    private var pendingNotifChatId by mutableStateOf<String?>(null)
    private var currentActiveCallGetter: (() -> ActiveCallUiState?)? = null
    private var onPipToggleMute: (() -> Unit)? = null
    private var onPipEndCall: (() -> Unit)? = null
    private var isInPictureInPictureState by mutableStateOf(false)

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_TOGGLE_MUTE -> onPipToggleMute?.invoke()
                ACTION_PIP_END_CALL -> onPipEndCall?.invoke()
            }
        }
    }

    fun setCallHandlers(
        getter: (() -> ActiveCallUiState?)?,
        toggleMute: (() -> Unit)? = null,
        endCall: (() -> Unit)? = null
    ) {
        currentActiveCallGetter = getter
        onPipToggleMute = toggleMute
        onPipEndCall = endCall
    }

    private fun supportsSystemPip(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildVideoCallPipParams(active: ActiveCallUiState): PictureInPictureParams {
        val muteIcon = Icon.createWithResource(
            this,
            if (active.isMuted) R.drawable.ic_pip_mic_off else R.drawable.ic_pip_mic
        )
        val muteLabel = if (active.isMuted) "Activar" else "Silenciar"
        val muteIntent = PendingIntent.getBroadcast(
            this,
            9101,
            Intent(ACTION_PIP_TOGGLE_MUTE).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangupIcon = Icon.createWithResource(this, R.drawable.ic_pip_call_end)
        val hangupIntent = PendingIntent.getBroadcast(
            this,
            9102,
            Intent(ACTION_PIP_END_CALL).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val actions = listOf(
            RemoteAction(muteIcon, muteLabel, muteLabel, muteIntent),
            RemoteAction(hangupIcon, "Colgar", "Colgar llamada", hangupIntent)
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(9, 16))
            .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(true)
            builder.setSeamlessResizeEnabled(true)
            val hintRect = Rect()
            if (window?.decorView?.getGlobalVisibleRect(hintRect) == true && !hintRect.isEmpty) {
                builder.setSourceRectHint(hintRect)
            }
        }
        return builder.build()
    }

    fun updateSystemPipParams(activeCall: ActiveCallUiState?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !supportsSystemPip()) return
        val isVideoActive = shouldUseSystemPip(activeCall)
        runCatching {
            if (isVideoActive && activeCall != null) {
                setPictureInPictureParams(buildVideoCallPipParams(activeCall))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(false)
                        .setActions(emptyList())
                        .build()
                )
            } else {
                setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setActions(emptyList())
                        .build()
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val active = currentActiveCallGetter?.invoke()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            shouldUseSystemPip(active) &&
            active != null &&
            supportsSystemPip() &&
            !isInPictureInPictureMode &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        ) {
            runCatching {
                enterPictureInPictureMode(buildVideoCallPipParams(active))
            }
        }
    }

    @Volatile
    private var isStartupReadyForSplash: Boolean = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val chatId = intent.getStringExtra(FamiChatNotificationHelper.EXTRA_OPEN_CHAT_ID)
        if (!chatId.isNullOrBlank()) {
            pendingNotifChatId = chatId
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartElapsedMs = SystemClock.elapsedRealtime()
        // Dismiss cleanly in a single step so Android 12+ / OEM launchers never replay or flash the icon twice
        splashScreen.setOnExitAnimationListener { splashScreenView ->
            splashScreenView.remove()
        }
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            isInPictureInPictureState = isInPictureInPictureMode
        }
        addOnPictureInPictureModeChangedListener { info ->
            isInPictureInPictureState = info.isInPictureInPictureMode
        }
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter().apply {
                addAction(ACTION_PIP_TOGGLE_MUTE)
                addAction(ACTION_PIP_END_CALL)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val appCtx = applicationContext
        StartupTimelineTracker.recordOnCreate(appCtx, savedInstanceState != null)

        val bootPrefs = PreferencesManager(appCtx)
        val initialDisplayPrefs = bootPrefs.readBootDisplayPrefsSync()
        val systemDarkNow =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val initialIsDark = when (initialDisplayPrefs.themeMode) {
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
            AppThemeMode.SYSTEM -> systemDarkNow
        }
        window.setBackgroundDrawable(
            ColorDrawable(if (initialIsDark) 0xFF0D1117.toInt() else AndroidColor.WHITE)
        )
        val initialBarStyle = if (initialIsDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = initialBarStyle,
            navigationBarStyle = initialBarStyle
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !initialIsDark
            isAppearanceLightNavigationBars = !initialIsDark
        }
        StartupTimelineTracker.recordThemeApplied(
            context = appCtx,
            themeLabel = initialDisplayPrefs.themeMode.label,
            fontScaleLabel = initialDisplayPrefs.fontScale.label,
            fromFastCache = initialDisplayPrefs.fromFastCache
        )

        splashScreen.setKeepOnScreenCondition {
            !isStartupReadyForSplash &&
                (SystemClock.elapsedRealtime() - splashStartElapsedMs) < SPLASH_MAX_HOLD_MS
        }

        val hadInitialFirebaseUser = Firebase.auth.currentUser != null
        pendingNotifChatId = intent?.getStringExtra(FamiChatNotificationHelper.EXTRA_OPEN_CHAT_ID)
        setContent {
            val context = LocalContext.current
            val appContext = context.applicationContext
            val prefs = remember { bootPrefs }
            val scope = rememberCoroutineScope()
            val themeMode by prefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = initialDisplayPrefs.themeMode)
            val fontScalePref by prefs.fontScaleFlow.collectAsStateWithLifecycle(initialValue = initialDisplayPrefs.fontScale)
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> systemDark
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    window.setBackgroundDrawable(
                        ColorDrawable(if (isDarkTheme) 0xFF0D1117.toInt() else AndroidColor.WHITE)
                    )
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            FamiChatTheme(
                darkTheme = isDarkTheme,
                fontScaleMultiplier = fontScalePref.multiplier,
                onToggleTheme = {
                    scope.launch {
                        prefs.setThemeMode(if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK)
                    }
                }
            ) {
                var signedInOverride by remember { mutableStateOf<FirebaseUser?>(null) }
                var isExplicitSignedOut by remember { mutableStateOf(false) }
                val signedInUser = currentUser ?: signedInOverride
                LaunchedEffect(signedInUser?.uid) {
                    if (signedInUser != null) {
                        isExplicitSignedOut = false
                    }
                }
                if (signedInUser == null) {
                    var isAuthLoading by remember { mutableStateOf(!isExplicitSignedOut) }
                    var authError by remember { mutableStateOf<String?>(null) }
                    var authRetryTick by remember { mutableStateOf(0) }

                    LaunchedEffect(authRetryTick, isExplicitSignedOut) {
                        if (isExplicitSignedOut) {
                            isAuthLoading = false
                            isStartupReadyForSplash = true
                            return@LaunchedEffect
                        }
                        isAuthLoading = true
                        authError = null
                        try {
                            withTimeout(12_000L) {
                                Firebase.auth.signInAnonymously().await()
                            }
                            signedInOverride = Firebase.auth.currentUser
                        } catch (e: Exception) {
                            authError = e.localizedMessage ?: "No se pudo conectar. Verifica tu internet."
                            isStartupReadyForSplash = true
                        } finally {
                            isAuthLoading = false
                        }
                    }

                    if (isAuthLoading) {
                        FamiChatLogoLoadingScreen(subtitle = "Conectando a FamiChat...")
                    } else {
                        LaunchedEffect(Unit) {
                            isStartupReadyForSplash = true
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_famichat_logo),
                                    contentDescription = "FamiChat",
                                    modifier = Modifier.size(72.dp)
                                )
                                Text(
                                    text = if (isExplicitSignedOut) {
                                        "Cerraste sesión en este dispositivo."
                                    } else {
                                        authError ?: "No se pudo conectar"
                                    },
                                    color = if (isExplicitSignedOut) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                                Button(
                                    onClick = {
                                        isExplicitSignedOut = false
                                        authRetryTick++
                                    }
                                ) {
                                    Text(if (isExplicitSignedOut) "Volver a conectar" else "Reintentar")
                                }
                            }
                        }
                    }
                } else {
                    LaunchedEffect(signedInUser.uid) {
                        StartupTimelineTracker.recordFirebaseSessionReady(
                            context = appContext,
                            uid = signedInUser.uid,
                            alreadySignedIn = hadInitialFirebaseUser
                        )
                    }
                    val vm: FamilyViewModel = viewModel(
                        key = "family_vm_${signedInUser.uid}",
                        factory = remember(signedInUser.uid) {
                            object : ViewModelProvider.Factory {
                                @Suppress("UNCHECKED_CAST")
                                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                    StartupTimelineTracker.recordViewModelCreated(
                                        context = appContext,
                                        uid = signedInUser.uid
                                    )
                                    return FamilyViewModel(
                                        appContext = appContext,
                                        cloudRepo = FamilyCloudRepository(appContext),
                                        prefs = prefs,
                                        currentUserId = signedInUser.uid
                                    ) as T
                                }
                            }
                        }
                    )
                    FamiChatApp(
                        vm = vm,
                        userEmail = signedInUser.email.orEmpty(),
                        userName = signedInUser.displayName.orEmpty(),
                        isDarkTheme = isDarkTheme,
                        isInPipMode = isInPictureInPictureState,
                        externalOpenChatId = pendingNotifChatId,
                        onConsumeExternalOpenChatId = { pendingNotifChatId = null },
                        onStartupFirstFrameReady = {
                            isStartupReadyForSplash = true
                        },
                        onStartupVisualReady = { screenName ->
                            StartupTimelineTracker.recordFirstScreenVisible(appContext, screenName)
                            isStartupReadyForSplash = true
                        },
                        onSignOutGoogle = {
                            isExplicitSignedOut = true
                            signedInOverride = null
                            scope.launch {
                                prefs.setActiveMemberId(null)
                                prefs.setActiveFamilyId(null)
                                GoogleAuthHelper.signOut(appContext)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }
}

@Composable
private fun FamiChatLogoLoadingScreen(subtitle: String? = null) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("startup_logo_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_famichat_logo),
                contentDescription = "FamiChat",
                modifier = Modifier.size(84.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "FamiChat",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(20.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.8.dp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FamiChatApp(
    vm: FamilyViewModel,
    userEmail: String,
    userName: String,
    isDarkTheme: Boolean,
    isInPipMode: Boolean = false,
    externalOpenChatId: String?,
    onConsumeExternalOpenChatId: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onStartupFirstFrameReady: () -> Unit = {},
    onStartupVisualReady: (String) -> Unit = {}
) {
    val appContext = LocalContext.current.applicationContext
    val currentActivity = LocalActivity.current as? MainActivity
    DisposableEffect(currentActivity, vm) {
        currentActivity?.setCallHandlers(
            getter = { vm.activeCall.value },
            toggleMute = vm::toggleCallMute,
            endCall = vm::endActiveCall
        )
        onDispose {
            currentActivity?.setCallHandlers(null)
            currentActivity?.updateSystemPipParams(null)
        }
    }
    LaunchedEffect(externalOpenChatId) {
        if (!externalOpenChatId.isNullOrBlank()) {
            vm.requestOpenChatFromNotification(externalOpenChatId)
            onConsumeExternalOpenChatId()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setAppForeground(true)
                Lifecycle.Event.ON_STOP -> vm.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.setAppForeground(false)
        }
    }

    val isSessionReady by vm.isSessionReady.collectAsStateWithLifecycle()
    val showFamilySpacesSetup by vm.showFamilySpacesSetup.collectAsStateWithLifecycle()
    val myFamilies by vm.myFamilies.collectAsStateWithLifecycle()
    val activeFamily by vm.activeFamily.collectAsStateWithLifecycle()
    val activeFamilyId by vm.activeFamilyId.collectAsStateWithLifecycle()
    val isFamilyActionBusy by vm.isFamilyActionBusy.collectAsStateWithLifecycle()
    val isMembersLoading by vm.isMembersLoading.collectAsStateWithLifecycle()
    val profileLoadError by vm.profileLoadError.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val selectorMembers by vm.selectorMembers.collectAsStateWithLifecycle()
    val isDeviceLockedToIsolated by vm.isDeviceLockedToIsolatedProfile.collectAsStateWithLifecycle()
    val visibleMembers by vm.visibleMembers.collectAsStateWithLifecycle()
    val adminManageableMembers by vm.adminManageableMembers.collectAsStateWithLifecycle()
    val isCurrentUserFamilyOwner by vm.isCurrentUserFamilyOwner.collectAsStateWithLifecycle()
    val activeMember by vm.activeMember.collectAsStateWithLifecycle()
    val activeMemberId by vm.activeMemberId.collectAsStateWithLifecycle()

    LaunchedEffect(isSessionReady) {
        if (isSessionReady) {
            StartupTimelineTracker.recordSessionRestored(
                context = appContext,
                hasActiveProfile = vm.activeMember.value != null || !vm.activeMemberId.value.isNullOrBlank()
            )
        }
    }

    if (!isSessionReady) {
        FamiChatLogoLoadingScreen()
        return
    }

    if (showFamilySpacesSetup) {
        SideEffect {
            onStartupFirstFrameReady()
        }
        LaunchedEffect(Unit) {
            onStartupVisualReady("Configurar familia")
        }
        FamilySetupScreen(
            userEmail = userEmail,
            userName = userName,
            families = myFamilies,
            isBusy = isFamilyActionBusy,
            isDarkTheme = isDarkTheme,
            onToggleTheme = vm::toggleTheme,
            onSelectFamily = vm::selectFamilySpace,
            onCreateFamily = vm::createNewFamily,
            onJoinFamily = vm::joinFamilyWithCode,
            onSignOutGoogle = onSignOutGoogle
        )
        return
    }

    val navController = rememberNavController()
    val initialRoute = remember {
        if (vm.activeMember.value != null || !vm.activeMemberId.value.isNullOrBlank()) {
            Routes.HOME
        } else {
            Routes.SELECTOR
        }
    }
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val chatPreviews by vm.chatPreviews.collectAsStateWithLifecycle()
    val rawChats by vm.rawChats.collectAsStateWithLifecycle()
    val allMessages by vm.allMessages.collectAsStateWithLifecycle()
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    val calls by vm.calls.collectAsStateWithLifecycle()
    val shoppingItems by vm.shoppingItems.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val masterPin by vm.masterPin.collectAsStateWithLifecycle()
    val switchPin by vm.switchPin.collectAsStateWithLifecycle()
    val notificationsEnabled by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val chatWallpapers by vm.chatWallpapers.collectAsStateWithLifecycle()
    val chatNotificationTones by vm.chatNotificationTones.collectAsStateWithLifecycle()
    val chatClearedAtMap by vm.chatClearedAtMap.collectAsStateWithLifecycle()
    val locallyHiddenMessageKeys by vm.locallyHiddenMessageKeys.collectAsStateWithLifecycle()
    val blockedMemberIds by vm.blockedMemberIds.collectAsStateWithLifecycle()
    val pendingNotificationChatId by vm.pendingNotificationChatId.collectAsStateWithLifecycle()
    val updateRepoSlug by vm.updateRepoSlug.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val lastUpdateCheckAt by vm.lastUpdateCheckAt.collectAsStateWithLifecycle()
    val versionHistoryState by vm.versionHistoryState.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val fontScale by vm.fontScale.collectAsStateWithLifecycle()
    val activeCall by vm.activeCall.collectAsStateWithLifecycle()
    val incomingCall by vm.incomingCall.collectAsStateWithLifecycle()
    LaunchedEffect(currentActivity, activeCall?.callId, activeCall?.callType, activeCall?.isMuted) {
        currentActivity?.updateSystemPipParams(activeCall)
    }
    val voiceRecording by vm.voiceRecording.collectAsStateWithLifecycle()
    val playingVoiceId by vm.playingVoiceMessageId.collectAsStateWithLifecycle()
    val playingVoiceProgress by vm.playingVoiceProgress.collectAsStateWithLifecycle()
    val voicePlaybackSpeed by vm.voicePlaybackSpeed.collectAsStateWithLifecycle()
    val mediaTransferProgress by vm.mediaTransferProgress.collectAsStateWithLifecycle()
    val statusPublishState by vm.statusPublishState.collectAsStateWithLifecycle()
    val favoriteMusicTracks by vm.favoriteMusicTracks.collectAsStateWithLifecycle()
    val activeUploadLabel by vm.activeUploadLabel.collectAsStateWithLifecycle()
    val activeUploadProgress by vm.activeUploadProgress.collectAsStateWithLifecycle()
    val fcmToken by vm.fcmToken.collectAsStateWithLifecycle()
    val isFcmTokenSavedInCloud by vm.isFcmTokenSavedInCloud.collectAsStateWithLifecycle()
    val cloudPushSyncError by vm.cloudPushSyncError.collectAsStateWithLifecycle()
    val realtimeBackgroundEnabled by vm.realtimeBackgroundServiceEnabled.collectAsStateWithLifecycle()
    val turnUrl by vm.turnUrl.collectAsStateWithLifecycle()
    val turnUsername by vm.turnUsername.collectAsStateWithLifecycle()
    val turnCredential by vm.turnCredential.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val pinLockoutRemainingSec by vm.pinLockoutRemainingSec.collectAsStateWithLifecycle()
    val occupiedMemberPrompt by vm.occupiedProfilePrompt.collectAsStateWithLifecycle()
    val globalSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        try {
            globalSnackbarHostState.currentSnackbarData?.dismiss()
            globalSnackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        } finally {
            if (vm.snackbarMessage.value == msg) {
                vm.clearSnackbar()
            }
        }
    }

    var pendingProtectedMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var showSwitchKeyDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var pendingCallAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCallType by remember { mutableStateOf<CallType?>(null) }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { _ ->
            val audioGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val cameraGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            val requestedType = pendingCallType
            val action = pendingCallAction
            pendingCallAction = null
            pendingCallType = null
            if (!audioGranted) {
                vm.showMessage("Activa el permiso de micrófono para hacer o contestar llamadas")
            } else {
                if (requestedType == CallType.VIDEO && !cameraGranted) {
                    vm.showMessage("Sin permiso de cámara: la videollamada continuará solo con audio")
                }
                action?.invoke()
            }
        }
    )

    fun runWithCallPermissions(callType: CallType, action: () -> Unit) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (callType == CallType.VIDEO &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            action()
        } else {
            pendingCallType = callType
            pendingCallAction = action
            callPermissionsLauncher.launch(needed.toTypedArray())
        }
    }

    fun navigateSingleTop(route: String) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute == route) return
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    fun navigateToChatSingleTop(chatId: String) {
        val currentEntry = navController.currentBackStackEntry
        val isSameChat = currentEntry?.destination?.route == Routes.CHAT &&
            currentEntry.arguments?.getString("chatId") == chatId
        if (isSameChat) return
        navController.navigate(Routes.chat(chatId)) {
            launchSingleTop = true
        }
    }

    fun safePopBack(expectedRoute: String) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute == expectedRoute && navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    val hasPendingNotificationChat = pendingNotificationChatId != null &&
        chatPreviews.any { it.chat.id == pendingNotificationChatId }
    LaunchedEffect(pendingNotificationChatId, activeMember?.id, hasPendingNotificationChat) {
        val targetChatId = pendingNotificationChatId ?: return@LaunchedEffect
        if (activeMember != null && hasPendingNotificationChat) {
            vm.selectTab(MainTab.CHATS)
            vm.openChat(targetChatId)
            navController.navigate(Routes.chat(targetChatId)) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
            vm.consumePendingNotificationChatId()
        }
    }

    LaunchedEffect(activeMemberId, isSessionReady) {
        if (isSessionReady && activeMemberId.isNullOrBlank()) {
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute != null && currentRoute != Routes.SELECTOR) {
                vm.closeChat()
                navController.navigate(Routes.SELECTOR) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = initialRoute,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(220)
                ) + fadeIn(animationSpec = tween(180), initialAlpha = 0.92f)
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(220),
                    targetOffset = { it / 4 }
                )
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(220),
                    initialOffset = { it / 4 }
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(220)
                )
            }
        ) {
            composable(Routes.SELECTOR) {
                SideEffect {
                    onStartupFirstFrameReady()
                }
                LaunchedEffect(Unit) {
                    onStartupVisualReady("Selector de perfiles")
                }
                LaunchedEffect(activeMember?.id) {
                    if (activeMember != null &&
                        navController.currentBackStackEntry?.destination?.route == Routes.SELECTOR
                    ) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SELECTOR) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                ProfileSelectorScreen(
                    members = selectorMembers,
                    isMembersLoading = isMembersLoading,
                    snackbarMessage = null,
                    onClearSnackbar = {},
                    onSelectMember = { member ->
                        if (member.isAdmin) {
                            pendingProtectedMember = member
                        } else {
                            vm.selectProfile(member.id)
                        }
                    },
                    onRetryLoad = vm::retryLoadProfiles,
                    errorMessage = profileLoadError,
                    isDarkTheme = isDarkTheme,
                    currentDeviceId = vm.currentDeviceId,
                    occupiedMemberPrompt = occupiedMemberPrompt,
                    onDismissOccupiedPrompt = vm::dismissOccupiedProfilePrompt,
                    isDeviceLockedToIsolated = isDeviceLockedToIsolated,
                    onEnterIsolatedCode = vm::enterIsolatedProfileWithCode
                )
            }

            composable(Routes.HOME) {
                val member = activeMember
                val pendingMemberId = activeMemberId
                if (member == null) {
                    if (pendingMemberId.isNullOrBlank()) {
                        LaunchedEffect(Unit) {
                            navController.navigate(Routes.SELECTOR) {
                                popUpTo(Routes.HOME) { inclusive = true }
                            }
                        }
                    } else {
                        FamiChatLogoLoadingScreen()
                    }
                } else {
                    SideEffect {
                        onStartupFirstFrameReady()
                    }
                    LaunchedEffect(Unit) {
                        onStartupVisualReady("Chats")
                    }
                    val userGroupsCount = remember(chatPreviews) {
                        chatPreviews.count { it.chat.type == ChatType.GROUP }
                    }
                    MainHomeScreen(
                        activeMember = member,
                        allMembers = visibleMembers,
                        userGroupsCount = userGroupsCount,
                        isDarkTheme = isDarkTheme,
                        notificationsEnabled = notificationsEnabled,
                        updateRepoSlug = updateRepoSlug,
                        updateState = updateState,
                        selectedTab = selectedTab,
                        searchQuery = searchQuery,
                        chatPreviews = chatPreviews,
                        statuses = statuses,
                        calls = calls,
                        shoppingItems = shoppingItems,
                        events = events,
                        notes = notes,
                        snackbarMessage = null,
                        onClearSnackbar = {},
                        onToggleTheme = vm::toggleTheme,
                        onToggleNotifications = vm::setNotificationsEnabled,
                        onUpdateOwnProfile = vm::updateOwnProfileDetails,
                        onPublishTextStatus = vm::publishTextStatus,
                        onPublishPhotoStatus = vm::publishPhotoStatus,
                        onPublishVideoStatus = vm::publishVideoStatus,
                        statusPublishState = statusPublishState,
                        onPublishStatus = vm::publishStatus,
                        onPublishStatusBatch = vm::publishStatusBatch,
                        onCancelStatusPublish = vm::cancelStatusPublish,
                        onDismissStatusPublishError = vm::dismissStatusPublishError,
                        onResetStatusPublishSession = vm::resetStatusPublishSession,
                        onPrepareStatusVideo = vm::prepareStatusVideo,
                        onSaveStatusMediaToGallery = vm::saveStatusMediaToGallery,
                        mediaTransferProgress = mediaTransferProgress,
                        onMarkStatusViewed = vm::markStatusViewed,
                        onDeleteStatus = vm::deleteStatus,
                        onReplyToStatus = { st, replyText ->
                            vm.replyToStatus(st, replyText) { chatId ->
                                navigateToChatSingleTop(chatId)
                            }
                        },
                        onCheckForUpdate = { vm.checkForAppUpdate(isAutoCheck = false, forceRefresh = true) },
                        onSaveUpdateRepoSlug = { vm.saveUpdateRepoSlug(it, triggerCheck = true) },
                        onDownloadUpdate = vm::downloadAndInstallUpdate,
                        onResetUpdateState = vm::resetUpdateState,
                        onSelectTab = vm::selectTab,
                        onSearchChange = vm::updateSearchQuery,
                        onOpenChat = { chatId ->
                            vm.openChat(chatId)
                            navigateToChatSingleTop(chatId)
                        },
                        onTogglePinChat = vm::togglePinChat,
                        onToggleMuteChat = vm::toggleMuteChat,
                        onStartDirectChat = { otherId ->
                            vm.createOrOpenDirectChat(otherId) { chatId ->
                                navigateToChatSingleTop(chatId)
                            }
                        },
                        onSwitchProfile = {
                            if (com.example.util.MemberVisibilityHelper.isMemberRestricted(member)) {
                                // Isolated profiles cannot switch to other family profiles
                            } else if (member.isAdmin) {
                                vm.logoutToSelector()
                                navController.navigate(Routes.SELECTOR) {
                                    popUpTo(0) { inclusive = true }
                                }
                            } else {
                                showSwitchKeyDialog = true
                            }
                        },
                        onOpenAdminPanel = {
                            if (member.isAdmin) {
                                navigateSingleTop(Routes.ADMIN)
                            }
                        },
                        onStartCall = { chatId, title, emoji, colorHex, callType ->
                            runWithCallPermissions(callType) {
                                vm.startCall(chatId, title, emoji, colorHex, callType)
                            }
                        },
                        onAddShoppingItem = vm::addShoppingItem,
                        onToggleShoppingItem = vm::toggleShoppingItem,
                        onDeleteShoppingItem = vm::deleteShoppingItem,
                        onClearCheckedShopping = vm::clearCheckedShoppingItems,
                        onAddEvent = vm::addFamilyEvent,
                        onDeleteEvent = vm::deleteFamilyEvent,
                        onSaveNote = vm::saveFamilyNote,
                        onDeleteNote = vm::deleteFamilyNote,
                        onOpenSettings = { navigateSingleTop(Routes.SETTINGS) },
                        onOpenNotifications = { navigateSingleTop(Routes.NOTIFICATIONS) },
                        isSwitchPinActive = switchPin.isNotBlank(),
                        favoriteMusicTracks = favoriteMusicTracks,
                        onToggleFavoriteMusicTrack = vm::toggleFavoriteMusicTrack
                    )
                }
            }

            composable(Routes.SETTINGS) {
                val member = activeMember
                if (member == null) {
                    LaunchedEffect(Unit) { safePopBack(Routes.SETTINGS) }
                } else {
                    SettingsScreen(
                        isAdmin = member.isAdmin,
                        isDarkTheme = isDarkTheme,
                        notificationsEnabled = notificationsEnabled,
                        updateRepoSlug = updateRepoSlug,
                        updateState = updateState,
                        onBack = { safePopBack(Routes.SETTINGS) },
                        onOpenNotifications = { navigateSingleTop(Routes.NOTIFICATIONS) },
                        onToggleTheme = vm::toggleTheme,
                        onCheckForUpdate = { vm.checkForAppUpdate(isAutoCheck = false, forceRefresh = true) },
                        onSaveUpdateRepoSlug = { vm.saveUpdateRepoSlug(it, triggerCheck = true) },
                        onDownloadUpdate = vm::downloadAndInstallUpdate,
                        onResetUpdateState = vm::resetUpdateState,
                        onOpenAdvanced = {
                            if (member.isAdmin) {
                                navigateSingleTop(Routes.ADMIN_ADVANCED)
                            }
                        },
                        onOpenUpdates = { navigateSingleTop(Routes.UPDATES) },
                        themeMode = themeMode,
                        fontScale = fontScale,
                        onOpenAppearance = { navigateSingleTop(Routes.SETTINGS_APPEARANCE) },
                        onOpenFontSize = { navigateSingleTop(Routes.SETTINGS_FONT_SIZE) },
                        onOpenAdminPanel = {
                            if (member.isAdmin) {
                                navigateSingleTop(Routes.ADMIN)
                            }
                        },
                        onOpenDiagnostics = {
                            if (member.isAdmin) {
                                navigateSingleTop(Routes.ADMIN_DIAGNOSTICS)
                            }
                        },
                        onOpenAbout = { navigateSingleTop(Routes.SETTINGS_ABOUT) },
                        onOpenHelp = { navigateSingleTop(Routes.SETTINGS_HELP) }
                    )
                }
            }

            composable(Routes.SETTINGS_APPEARANCE) {
                AppearanceSettingsScreen(
                    selectedMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onSelectMode = vm::setThemeMode,
                    onBack = { safePopBack(Routes.SETTINGS_APPEARANCE) }
                )
            }

            composable(Routes.SETTINGS_FONT_SIZE) {
                FontSizeSettingsScreen(
                    selectedScale = fontScale,
                    isDarkTheme = isDarkTheme,
                    onSelectScale = vm::setFontScale,
                    onBack = { safePopBack(Routes.SETTINGS_FONT_SIZE) }
                )
            }

            composable(Routes.SETTINGS_WHATS_NEW) {
                val bundledNotes = BuildConfig.VERSION_RELEASE_NOTES.trim()
                val matchingNotes = bundledNotes.ifBlank {
                    when (val st = updateState) {
                        is com.example.util.AppUpdateUiState.UpdateAvailable ->
                            if (st.release.versionName == BuildConfig.VERSION_NAME) st.release.releaseNotes else ""
                        is com.example.util.AppUpdateUiState.Downloading ->
                            if (st.release.versionName == BuildConfig.VERSION_NAME) st.release.releaseNotes else ""
                        is com.example.util.AppUpdateUiState.ReadyToInstall ->
                            if (st.release.versionName == BuildConfig.VERSION_NAME) st.release.releaseNotes else ""
                        else -> ""
                    }
                }
                WhatsNewScreen(
                    installedVersionName = BuildConfig.VERSION_NAME,
                    versionReleaseNotes = matchingNotes,
                    isDarkTheme = isDarkTheme,
                    onBack = { safePopBack(Routes.SETTINGS_WHATS_NEW) }
                )
            }

            composable(Routes.SETTINGS_LICENSES) {
                LicensesScreen(
                    isDarkTheme = isDarkTheme,
                    onBack = { safePopBack(Routes.SETTINGS_LICENSES) }
                )
            }

            composable(Routes.SETTINGS_ABOUT) {
                AboutScreen(
                    installedVersionName = BuildConfig.VERSION_NAME,
                    isDarkTheme = isDarkTheme,
                    onOpenLicenses = { navigateSingleTop(Routes.SETTINGS_LICENSES) },
                    onBack = { safePopBack(Routes.SETTINGS_ABOUT) }
                )
            }

            composable(Routes.SETTINGS_HELP) {
                FamilyHelpScreen(
                    isDarkTheme = isDarkTheme,
                    onBack = { safePopBack(Routes.SETTINGS_HELP) }
                )
            }

            composable(Routes.UPDATES) {
                val member = activeMember
                if (member == null) {
                    LaunchedEffect(Unit) { safePopBack(Routes.UPDATES) }
                } else {
                    AppUpdatesScreen(
                        isAdmin = member.isAdmin,
                        isDarkTheme = isDarkTheme,
                        currentRepoSlug = updateRepoSlug,
                        updateState = updateState,
                        lastCheckedAtMs = lastUpdateCheckAt,
                        versionHistoryState = versionHistoryState,
                        onCheckForUpdate = { vm.checkForAppUpdate(isAutoCheck = false, forceRefresh = true) },
                        onRetryCheckForUpdate = { vm.checkForAppUpdate(isAutoCheck = false, forceRefresh = true) },
                        onDownloadUpdate = vm::downloadAndInstallUpdate,
                        onCancelDownload = vm::cancelUpdateDownload,
                        onOpenWhatsNew = { navigateSingleTop(Routes.SETTINGS_WHATS_NEW) },
                        onLoadVersionHistory = vm::loadVersionHistoryOnDemand,
                        onPostponeUpdate = { vm.postponeUpdateFor24Hours() },
                        onBack = { safePopBack(Routes.UPDATES) }
                    )
                }
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationSettingsScreen(
                    notificationsEnabled = notificationsEnabled,
                    realtimeBackgroundEnabled = realtimeBackgroundEnabled,
                    snackbarMessage = null,
                    onClearSnackbar = {},
                    onToggleNotifications = vm::setNotificationsEnabled,
                    onToggleRealtimeBackground = vm::setRealtimeBackgroundServiceEnabled,
                    onSendTestNotification = vm::sendTestPushNotification,
                    onBack = { safePopBack(Routes.NOTIFICATIONS) }
                )
            }

            composable(Routes.ADMIN_ADVANCED) {
                val isAdmin = activeMember?.isAdmin == true
                AdminAdvancedSettingsScreen(
                    isAdmin = isAdmin,
                    onBack = { safePopBack(Routes.ADMIN_ADVANCED) },
                    onOpenDiagnostics = {
                        if (isAdmin) {
                            navigateSingleTop(Routes.ADMIN_DIAGNOSTICS)
                        }
                    }
                )
            }

            composable(Routes.ADMIN_DIAGNOSTICS) {
                val member = activeMember
                AdminDiagnosticsScreen(
                    isAdmin = member?.isAdmin == true,
                    familyId = activeFamilyId.orEmpty(),
                    memberName = member?.name.orEmpty(),
                    notificationsEnabled = notificationsEnabled,
                    fcmToken = fcmToken.orEmpty(),
                    turnUrl = turnUrl,
                    turnUsername = turnUsername,
                    turnCredential = turnCredential,
                    snackbarMessage = null,
                    onClearSnackbar = {},
                    onSendTestNotification = vm::sendTestPushNotification,
                    onSaveTurnConfig = vm::saveTurnConfig,
                    onBack = { safePopBack(Routes.ADMIN_DIAGNOSTICS) },
                    isFcmTokenSavedInCloud = isFcmTokenSavedInCloud,
                    cloudPushSyncError = cloudPushSyncError,
                    onRetryPushSync = vm::retryPushRegistration,
                    currentAuthUid = vm.currentUserId,
                    familyOwnerUid = activeFamily?.ownerUid.orEmpty(),
                    isCloudAdmin = isCurrentUserFamilyOwner || (activeFamily?.adminUids?.contains(vm.currentUserId) == true)
                )
            }

            composable(
                route = Routes.CHAT,
                arguments = listOf(navArgument("chatId") { type = NavType.StringType })
            ) { backStackEntry ->
                val chatId = backStackEntry.arguments?.getString("chatId") ?: return@composable
                val member = activeMember
                val chatUi = chatPreviews.find { it.chat.id == chatId }
                if (member == null) {
                    LaunchedEffect(chatId) { safePopBack(Routes.CHAT) }
                } else if (chatUi == null) {
                    BackHandler {
                        vm.closeChat()
                        safePopBack(Routes.CHAT)
                    }
                    LaunchedEffect(chatId, member.id) {
                        delay(10_000L)
                        vm.showMessage("No se pudo abrir el chat en este momento.")
                        vm.closeChat()
                        safePopBack(Routes.CHAT)
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Sincronizando conversación...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val chatMessages = remember(
                        allMessages,
                        chatId,
                        member.id,
                        chatClearedAtMap,
                        locallyHiddenMessageKeys
                    ) {
                        allMessages.filter { msg ->
                            msg.chatId == chatId &&
                                FamilyViewModel.isMessageVisibleForMember(
                                    msg = msg,
                                    memberId = member.id,
                                    clearedAtMap = chatClearedAtMap,
                                    locallyHiddenKeys = locallyHiddenMessageKeys
                                )
                        }
                    }
                    LaunchedEffect(chatMessages.size, member.id) {
                        vm.markChatMessagesAsRead(chatId)
                    }
                    val directPartnerId = if (chatUi.chat.type == ChatType.DIRECT) {
                        chatUi.participants.firstOrNull { it.id != member.id }?.id
                    } else null
                    val isDirectPartnerBlocked = directPartnerId != null && blockedMemberIds.contains(directPartnerId)
                    ChatRoomScreen(
                        chatUi = chatUi,
                        activeMember = member,
                        allMembers = visibleMembers,
                        allChatPreviews = chatPreviews,
                        calls = calls,
                        selectedWallpaperKey = chatWallpapers[chatId] ?: "default",
                        selectedNotificationToneUri = chatNotificationTones[chatId].orEmpty(),
                        isContactBlocked = isDirectPartnerBlocked,
                        onToggleBlockContact = { vm.toggleDirectChatContactBlocked(chatId) },
                        messages = chatMessages,
                        voiceRecording = voiceRecording,
                        playingVoiceMessageId = playingVoiceId,
                        playingVoiceProgress = playingVoiceProgress,
                        snackbarMessage = null,
                        onClearSnackbar = {},
                        onBack = {
                            vm.closeChat()
                            safePopBack(Routes.CHAT)
                        },
                        onSendText = { text, replyId -> vm.sendTextMessage(chatId, text, replyId) },
                        onSendImage = { uri, caption, replyId -> vm.sendImageMessage(chatId, uri, caption, replyId) },
                        onSendLocation = { name, addr, lat, lng, replyId, liveMins ->
                            vm.sendLocationMessage(chatId, name, addr, lat, lng, replyId, liveMins)
                        },
                        onSendDocument = { uri, replyId -> vm.sendDocumentMessage(chatId, uri, replyId) },
                        onSendVideo = { uri, caption, replyId -> vm.sendVideoMessage(chatId, uri, caption, replyId) },
                        onOpenDocument = vm::openOrDownloadDocument,
                        onOpenVideo = vm::openOrDownloadVideo,
                        voicePlaybackSpeed = voicePlaybackSpeed,
                        onCycleVoiceSpeed = vm::cycleVoicePlaybackSpeed,
                        mediaTransferProgress = mediaTransferProgress,
                        activeUploadLabel = activeUploadLabel,
                        activeUploadProgress = activeUploadProgress,
                        onStopLiveLocation = vm::stopLiveLocationSharing,
                        onSendPoll = { q, opts -> vm.sendPollMessage(chatId, q, opts) },
                        onVotePoll = vm::voteOnPoll,
                        onEditMessage = vm::editMessage,
                        onForwardMessage = vm::forwardMessage,
                        onSelectWallpaper = { key -> vm.setChatWallpaper(chatId, key) },
                        onSelectNotificationTone = { uri -> vm.setChatNotificationTone(chatId, uri) },
                        onToggleReaction = vm::toggleReaction,
                        onTogglePin = { msgId -> vm.togglePinMessage(chatId, msgId) },
                        onTogglePinChat = { vm.togglePinChat(chatId) },
                        onToggleMuteChat = { vm.toggleMuteChat(chatId) },
                        onDeleteForMe = vm::deleteMessagesForMe,
                        onClearChat = { vm.clearChatForMe(chatId) },
                        onDeleteForEveryone = vm::deleteMessagesForEveryone,
                        onStartVoiceRecording = { vm.startVoiceRecording(chatId) },
                        onCancelVoiceRecording = vm::cancelVoiceRecording,
                        onSendVoiceRecording = { replyId -> vm.finishAndSendVoiceRecording(chatId, replyId) },
                        onToggleVoicePlay = vm::toggleVoicePlayback,
                        onStartCall = { callType ->
                            runWithCallPermissions(callType) {
                                vm.startCall(
                                    chatId = chatId,
                                    title = chatUi.displayTitle,
                                    avatarEmoji = chatUi.displayEmoji,
                                    avatarColorHex = chatUi.displayColorHex,
                                    callType = callType
                                )
                            }
                        },
                        onTypingChange = { isTyping ->
                            vm.updateLivePresence(
                                chatId = chatId,
                                status = if (isTyping) PresenceStatus.TYPING else PresenceStatus.ONLINE,
                                forceClear = !isTyping
                            )
                        },
                        onToggleTheme = vm::toggleTheme,
                        onGoToHomePanel = {
                            vm.closeChat()
                            if (!navController.popBackStack(Routes.HOME, inclusive = false)) {
                                navController.navigate(Routes.HOME) { launchSingleTop = true }
                            }
                        },
                        onSwitchProfile = {
                            if (com.example.util.MemberVisibilityHelper.isMemberRestricted(member)) {
                                // Isolated profiles cannot switch to other family profiles
                            } else if (member.isAdmin) {
                                vm.closeChat()
                                vm.logoutToSelector()
                                navController.navigate(Routes.SELECTOR) {
                                    popUpTo(0) { inclusive = true }
                                }
                            } else {
                                showSwitchKeyDialog = true
                            }
                        }
                    )
                }
            }

            composable(Routes.ADMIN) {
                if (activeMember?.isAdmin != true) {
                    LaunchedEffect(activeMember?.id) {
                        safePopBack(Routes.ADMIN)
                    }
                } else {
                    AdminPanelScreen(
                        members = adminManageableMembers,
                        chats = rawChats,
                        currentMemberId = activeMember?.id,
                        familyName = activeFamily?.name.orEmpty(),
                        inviteCode = activeFamily?.inviteCode.orEmpty(),
                        currentMasterPin = masterPin,
                        currentSwitchPin = switchPin,
                        currentUpdateRepo = updateRepoSlug,
                        onBack = { safePopBack(Routes.ADMIN) },
                        onSaveMember = { id, name, role, isAdmin, color, emoji, phone, bio, newPhotoUri, removePhoto ->
                            vm.saveFamilyMember(
                                existingId = id,
                                name = name,
                                roleLabel = role,
                                isAdmin = isAdmin,
                                colorHex = color,
                                emoji = emoji,
                                phoneNumber = phone,
                                bioText = bio,
                                newPhotoUri = newPhotoUri,
                                removePhoto = removePhoto
                            )
                        },
                        onSaveMemberWithRestriction = vm::saveFamilyMember,
                        canManageIsolatedProfiles = isCurrentUserFamilyOwner,
                        onDeleteMember = vm::deleteFamilyMember,
                        onSaveGroup = vm::saveGroup,
                        onDeleteGroup = vm::deleteGroup,
                        onUpdateMasterPin = vm::updateMasterPin,
                        onUpdateSwitchPin = vm::updateSwitchPin,
                        onUpdateRepoSlug = { vm.saveUpdateRepoSlug(it, triggerCheck = false) },
                        onChangeFamilySpace = vm::clearActiveFamilySpace,
                        onReleaseMemberDevice = vm::releaseMemberDevice,
                        onVerifyMasterPin = vm::verifyPin,
                        isCloudAdminAuthorized = isCurrentUserFamilyOwner || (activeFamily?.adminUids?.contains(vm.currentUserId) == true),
                        currentAuthUid = vm.currentUserId,
                        familyId = activeFamilyId.orEmpty(),
                        onOpenDiagnostics = { navigateSingleTop(Routes.ADMIN_DIAGNOSTICS) }
                    )
                }
            }
        }

        pendingProtectedMember?.let { protectedMember ->
            PinVerificationDialog(
                title = "Contraseña de ${protectedMember.name}",
                subtitle = "Ingresa el PIN de 4 dígitos para entrar",
                pinLength = 4,
                lockoutSecondsRemaining = pinLockoutRemainingSec,
                onVerify = vm::verifyPin,
                onSuccess = {
                    pendingProtectedMember = null
                    vm.selectProfile(protectedMember.id, forceRebind = true)
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SELECTOR) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onDismiss = {
                    pendingProtectedMember = null
                }
            )
        }

        if (showSwitchKeyDialog) {
            PinVerificationDialog(
                title = "Cambiar de perfil (Switch)",
                subtitle = "Ingresa la clave de 4 dígitos autorizada por el administrador",
                pinLength = 4,
                lockoutSecondsRemaining = pinLockoutRemainingSec,
                onVerify = vm::verifySwitchKey,
                onSuccess = {
                    showSwitchKeyDialog = false
                    vm.closeChat()
                    vm.logoutToSelector()
                    navController.navigate(Routes.SELECTOR) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onDismiss = {
                    showSwitchKeyDialog = false
                }
            )
        }

        activeCall?.let { call ->
            if (isInPipMode) {
                CallPictureInPictureView(
                    callState = call,
                    webRtcCallManager = vm.webRtcCallManager
                )
            } else if (call.isMinimized) {
                InAppFloatingCallOverlay(
                    callState = call,
                    webRtcCallManager = vm.webRtcCallManager,
                    onMaximize = vm::maximizeCall,
                    onToggleMute = vm::toggleCallMute,
                    onToggleSpeaker = vm::toggleCallSpeaker,
                    onToggleCamera = vm::toggleCallCamera,
                    onEndCall = vm::endActiveCall
                )
            } else {
                CallOverlayScreen(
                    callState = call,
                    webRtcCallManager = vm.webRtcCallManager,
                    onToggleMute = vm::toggleCallMute,
                    onToggleSpeaker = vm::toggleCallSpeaker,
                    onToggleCamera = vm::toggleCallCamera,
                    onSwitchCamera = vm::switchCallCamera,
                    onMinimizeCall = vm::minimizeCall,
                    onEndCall = vm::endActiveCall
                )
            }
        }

        incomingCall?.let { call ->
            val caller = visibleMembers.find { it.id == call.callerId }
            IncomingCallOverlay(
                call = call,
                callerMember = caller,
                onAccept = {
                    runWithCallPermissions(call.callType) {
                        vm.acceptIncomingCall(call)
                    }
                },
                onDecline = { vm.declineIncomingCall(call) }
            )
        }

        SnackbarHost(
            hostState = globalSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .testTag("global_snackbar_host")
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}
