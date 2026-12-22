package com.example

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CallType
import com.example.data.model.FamilyMemberEntity
import com.example.ui.screens.AdminDiagnosticsScreen
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.InAppFloatingCallOverlay
import com.example.ui.screens.MainHomeScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.ProfileSelectorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.MainTab
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateUiState
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FamiChat", appName)
  }

  @Test
  fun `app update checker selects newest release containing an apk asset`() {
    val json = org.json.JSONArray(
      """
      [
        {
          "tag_name": "v2.1.2-c13",
          "name": "Draft tag without apk",
          "draft": false,
          "assets": []
        },
        {
          "tag_name": "v2.1.1-c12",
          "name": "FamiChat v2.1.1 (Build 12)",
          "draft": false,
          "assets": [
            {
              "name": "FamiChat-v2.1.1-c12-debug.apk",
              "size": 24576000,
              "browser_download_url": "https://github.com/u/r/releases/download/v2.1.1-c12/FamiChat-v2.1.1-c12-debug.apk"
            }
          ]
        }
      ]
      """.trimIndent()
    )
    val selected = AppUpdateChecker.selectBestReleaseFromApiJsonArray(json, "https://github.com/u/r/releases")
    assertEquals("v2.1.1-c12", selected?.tagName)
    assertEquals(12, selected?.versionCode)
    assertEquals(24_576_000L, selected?.apkSizeBytes)
    assertTrue(selected?.downloadUrl?.endsWith(".apk") == true)
  }

  @Test
  fun `notification helper creates message and call channels`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.util.FamiChatNotificationHelper.ensureChannels(context)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
      val msgCh = mgr.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_MESSAGES)
      val callCh = mgr.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_CALLS)
      org.junit.Assert.assertNotNull(msgCh)
      org.junit.Assert.assertNotNull(callCh)
    }
  }

  @Test
  fun `family status 24h TTL and chat wallpaper palette work correctly`() {
    assertEquals(24 * 60 * 60 * 1000L, com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS)
    val defaultLight = com.example.ui.components.ChatWallpaperPalette.resolveColor("default", isDark = false)
    val mintLight = com.example.ui.components.ChatWallpaperPalette.resolveColor("mint", isDark = false)
    val unknownLight = com.example.ui.components.ChatWallpaperPalette.resolveColor("non_existent", isDark = false)
    assertEquals(defaultLight, unknownLight)
    org.junit.Assert.assertNotEquals(defaultLight, mintLight)

    val ids = listOf("m_papa", "m_mama")
    val encoded = com.example.data.model.JsonHelpers.encodeStringList(ids)
    assertEquals(ids, com.example.data.model.JsonHelpers.decodeStringList(encoded))
  }

  @Test
  fun `chunked media splitting video message and voice played status work correctly`() {
    val samplePayload = "A".repeat(400_000) + "B".repeat(120_000)
    val chunks = com.example.util.DocumentMediaHelper.splitIntoChunks(samplePayload)
    assertEquals(2, chunks.size)
    assertEquals(380_000, chunks[0].length)
    assertEquals(140_000, chunks[1].length)
    assertEquals(samplePayload, chunks.joinToString(""))

    val videoMsg = com.example.data.model.ChatMessageEntity(
      id = "msg_vid_1",
      chatId = "group_main",
      senderId = "m_papa",
      text = "Video familiar",
      type = com.example.data.model.MessageType.VIDEO,
      status = com.example.data.model.MessageStatus.DELIVERED,
      timestamp = 1_700_000_000_000L,
      voiceDurationSec = 12,
      videoThumbnailData = "data:image/jpeg;base64,thumb",
      chunkCount = 2,
      playedByMemberIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_mama"))
    )
    assertEquals(com.example.data.model.MessageType.VIDEO, videoMsg.type)
    assertEquals(2, videoMsg.chunkCount)
    assertTrue(com.example.data.model.JsonHelpers.decodeStringList(videoMsg.playedByMemberIdsJson).contains("m_mama"))

    val chunkEntity = com.example.data.model.MediaChunkEntity(
      id = "msg_vid_1_0",
      messageId = "msg_vid_1",
      chunkIndex = 0,
      totalChunks = 2,
      data = "chunk_payload",
      authorUid = "uid_1"
    )
    assertEquals(0, chunkEntity.chunkIndex)
    assertTrue(com.example.data.local.PreferencesManager.DEFAULT_TURN_URL.contains("turn:openrelay.metered.ca"))

    val videoStatus = com.example.data.model.FamilyStatusEntity(
      id = "st_vid_1",
      memberId = "m_papa",
      text = "Video de estado",
      mediaUri = "chunked:video/mp4",
      mediaType = "VIDEO",
      videoThumbnailData = "data:image/jpeg;base64,/9j/4AAQ=",
      videoDurationSec = 9,
      chunkCount = 2
    )
    assertTrue(videoStatus.isVideo)
    assertEquals(9, videoStatus.videoDurationSec)
    assertEquals(2, videoStatus.chunkCount)

    val model1 = com.example.util.ImageCompressionHelper.resolveCoilModel("data:image/jpeg;base64,/9j/4AAQ=")
    val model2 = com.example.util.ImageCompressionHelper.resolveCoilModel("data:image/jpeg;base64,/9j/4AAQ=")
    assertSame(model1, model2)
  }

  @Test
  fun `video media helper caches atomically finds legacy cache and cleans expired status videos`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sampleB64 = android.util.Base64.encodeToString(byteArrayOf(0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70), android.util.Base64.NO_WRAP)
    val writeRes = com.example.util.VideoMediaHelper.writeAssembledVideoToCache(
      context = context,
      messageId = "st_test123",
      fileName = "estado_st_test123.mp4",
      fullDataUri = "data:video/mp4;base64,$sampleB64"
    )
    assertTrue(writeRes.isSuccess)
    val cachedFile = writeRes.getOrNull()!!
    assertTrue(cachedFile.exists())
    assertEquals(cachedFile.absolutePath, com.example.util.VideoMediaHelper.findExistingCachedVideoFile(context, "st_test123", "estado_st_test123.mp4")?.absolutePath)

    // Distinct message IDs sharing the same 6-char suffix must never collide in cache
    val fileA = com.example.util.VideoMediaHelper.getCachedVideoFile(context, "msg_alpha_abcdef", "clip.mp4")
    val fileB = com.example.util.VideoMediaHelper.getCachedVideoFile(context, "msg_beta_abcdef", "clip.mp4")
    org.junit.Assert.assertNotEquals(fileA.name, fileB.name)

    // Simulate expired status file > 26h old
    cachedFile.setLastModified(System.currentTimeMillis() - (27L * 60L * 60L * 1000L))
    com.example.util.VideoMediaHelper.cleanupExpiredStatusVideos(context)
    assertFalse(cachedFile.exists())
  }

  @Test
  fun `settings hides Administrador section for non admin and shows Administracion and Diagnostico for admin`() {
    val isAdminState = androidx.compose.runtime.mutableStateOf(false)
    composeTestRule.setContent {
      SettingsScreen(
        isAdmin = isAdminState.value,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        onBack = {},
        onOpenNotifications = {},
        onToggleTheme = {},
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onOpenAdvanced = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_notifications_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_admin_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_diagnostics_row").assertDoesNotExist()
    assertEquals(0, composeTestRule.onAllNodesWithText("ADMINISTRADOR").fetchSemanticsNodes().size)

    composeTestRule.runOnUiThread { isAdminState.value = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ADMINISTRADOR").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_admin_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_diagnostics_row").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `notifications screen avoids technical terms and triggers test alert`() {
    var tested = false
    composeTestRule.setContent {
      NotificationSettingsScreen(
        notificationsEnabled = false,
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleNotifications = {},
        onSendTestNotification = { tested = true },
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Notificaciones desactivadas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_activate_button").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("FCM", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("WorkManager", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("token", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("tópico", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("notifications_test_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(tested)
  }

  @Test
  fun `admin diagnostics removes quick guide and hides token and channel until expanded`() {
    val fakeToken = "fcm_test_token_1234567890"
    composeTestRule.setContent {
      AdminDiagnosticsScreen(
        isAdmin = true,
        familyId = "fam_123",
        memberName = "José Manuel Martínez",
        notificationsEnabled = true,
        fcmToken = fakeToken,
        turnUrl = "turn:openrelay.metered.ca:80",
        turnUsername = "openrelayproject",
        turnCredential = "openrelayproject",
        snackbarMessage = null,
        onClearSnackbar = {},
        onSendTestNotification = {},
        onSaveTurnConfig = { _, _, _ -> },
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    // No Guía rápida anywhere
    assertEquals(0, composeTestRule.onAllNodesWithText("Guía rápida", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    // Token and channel hidden initially
    assertEquals(0, composeTestRule.onAllNodesWithText("famichat_fam_123").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText(fakeToken).fetchSemanticsNodes().size)

    // Tap "Ver detalles técnicos" -> reveals channel and token
    composeTestRule.onNodeWithTag("toggle_technical_details_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("famichat_fam_123").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText(fakeToken).performScrollTo().assertIsDisplayed()
  }

  private fun dispatchSystemBack() {
    composeTestRule.runOnUiThread {
      val latestDialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
      if (latestDialog != null && latestDialog.isShowing) {
        if (latestDialog is androidx.activity.ComponentDialog) {
          latestDialog.onBackPressedDispatcher.onBackPressed()
        } else {
          @Suppress("DEPRECATION")
          latestDialog.onBackPressed()
        }
      } else {
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
      }
    }
    composeTestRule.waitForIdle()
  }

  private fun sampleMember(id: String = "m_1", name: String = "Cristopher", isAdmin: Boolean = false) =
    FamilyMemberEntity(
      id = id,
      name = name,
      roleLabel = if (isAdmin) "Papá" else "Hijo",
      isAdmin = isAdmin,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "🧑🏽"
    )

  @Test
  fun `back navigation double press within 3s exits app from Chats and resets silently after 3s`() {
    val me = sampleMember()
    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        selectedTab = MainTab.CHATS,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = {},
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {}
      )
    }
    composeTestRule.waitForIdle()

    // 1st back press on Chats -> arms silently, does NOT finish
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertFalse(composeTestRule.activity.isFinishing)

    // Wait > 3s -> disarms silently, next back still does NOT finish
    composeTestRule.mainClock.advanceTimeBy(3_500L)
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertFalse(composeTestRule.activity.isFinishing)

    // Press again within 3s -> exits app cleanly
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.activity.isFinishing)
  }

  @Test
  fun `back navigation returns from Calls tab to Chats and closes overflow menu and profile sheet first`() {
    val me = sampleMember()
    val tabState = androidx.compose.runtime.mutableStateOf(MainTab.CHATS)
    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        selectedTab = tabState.value,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = { tabState.value = it },
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {}
      )
    }
    composeTestRule.waitForIdle()

    // Overflow menu open -> back closes menu without exiting
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu").assertIsDisplayed()
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("home_more_menu").assertDoesNotExist()
    assertFalse(composeTestRule.activity.isFinishing)

    // Profile options sheet open -> back closes sheet and stays on Home
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_profile_options").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_options_dialog").assertIsDisplayed()
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("profile_options_dialog").assertDoesNotExist()
    assertFalse(composeTestRule.activity.isFinishing)

    // Switch to Llamadas tab -> back returns to Chats tab
    composeTestRule.runOnUiThread { tabState.value = MainTab.CALLS }
    composeTestRule.waitForIdle()
    dispatchSystemBack()
    assertEquals(MainTab.CHATS, tabState.value)
    assertFalse(composeTestRule.activity.isFinishing)
  }

  @Test
  fun `back navigation during active call minimizes call without hanging up and floating overlay allows maximize and end call`() {
    var ended = false
    var minimized = false
    composeTestRule.setContent {
      CallOverlayScreen(
        callState = ActiveCallUiState(
          callId = "call_1",
          chatId = "chat_1",
          title = "Mamá",
          avatarEmoji = "👩🏽",
          avatarColorHex = "#6B4FD8",
          callType = CallType.VOICE,
          isOutgoing = true,
          isConnected = true,
          durationSec = 15
        ),
        onToggleMute = {},
        onToggleSpeaker = {},
        onToggleCamera = {},
        onMinimizeCall = { minimized = true },
        onEndCall = { ended = true }
      )
    }
    composeTestRule.waitForIdle()

    // 1st back -> minimizes call so user can navigate the app, does NOT end call
    dispatchSystemBack()
    assertTrue(minimized)
    assertFalse(ended)

    // Trigger hangup button directly from full screen -> ends call
    composeTestRule.onNodeWithTag("call_hangup_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(ended)
  }

  @Test
  fun `in app floating call overlay renders minimized call, supports maximize, mute and end call`() {
    var maximized = false
    var ended = false
    var muted = false
    val activeCall = ActiveCallUiState(
      callId = "call_min",
      chatId = "chat_1",
      title = "Mamá",
      avatarEmoji = "👩🏽",
      avatarColorHex = "#6B4FD8",
      callType = CallType.VIDEO,
      isOutgoing = false,
      isConnected = true,
      durationSec = 45,
      isMinimized = true
    )

    composeTestRule.setContent {
      InAppFloatingCallOverlay(
        callState = activeCall,
        webRtcCallManager = null,
        onMaximize = { maximized = true },
        onToggleMute = { muted = !muted },
        onToggleSpeaker = {},
        onToggleCamera = {},
        onEndCall = { ended = true }
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("in_app_floating_call_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("floating_call_expand_button").performClick()
    assertTrue(maximized)

    composeTestRule.onNodeWithTag("floating_call_mute_button").performClick()
    assertTrue(muted)

    composeTestRule.onNodeWithTag("floating_call_hangup_button").performClick()
    assertTrue(ended)
  }

  @Test
  fun `system pip call view renders clean call state and call service is configured with microphone foreground type`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.util.FamiChatNotificationHelper.ensureChannels(context)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
      assertNotNull(mgr.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_ACTIVE_CALL))
    }

    val serviceInfo = context.packageManager.getServiceInfo(
      android.content.ComponentName(context, com.example.calls.FamiChatCallService::class.java),
      android.content.pm.PackageManager.GET_META_DATA
    )
    assertFalse(serviceInfo.exported)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
      assertTrue(
        (serviceInfo.foregroundServiceType and android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0
      )
    }

    composeTestRule.setContent {
      com.example.ui.screens.CallPictureInPictureView(
        callState = ActiveCallUiState(
          callId = "call_pip",
          chatId = "chat_1",
          title = "Mamá",
          avatarEmoji = "👩🏽",
          avatarColorHex = "#6B4FD8",
          callType = CallType.VIDEO,
          isOutgoing = false,
          isConnected = true,
          durationSec = 75
        ),
        webRtcCallManager = null
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("system_pip_call_view").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mamá").assertIsDisplayed()
    composeTestRule.onNodeWithText("01:15").assertIsDisplayed()

    val videoCall = ActiveCallUiState(
      callId = "c_vid",
      chatId = "chat_1",
      title = "Mamá",
      avatarEmoji = "👩🏽",
      avatarColorHex = "#6B4FD8",
      callType = CallType.VIDEO
    )
    val voiceCall = videoCall.copy(callId = "c_voice", callType = CallType.VOICE)
    assertTrue(MainActivity.shouldUseSystemPip(videoCall))
    assertFalse(MainActivity.shouldUseSystemPip(voiceCall))
    assertFalse(MainActivity.shouldUseSystemPip(null))

    val activityInfo = context.packageManager.getActivityInfo(
      android.content.ComponentName(context, MainActivity::class.java),
      android.content.pm.PackageManager.GET_META_DATA
    )
    assertTrue((activityInfo.configChanges and android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE) != 0)
    assertTrue((activityInfo.configChanges and android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE) != 0)
    assertTrue((activityInfo.configChanges and android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT) != 0)
    assertTrue((activityInfo.configChanges and android.content.pm.ActivityInfo.CONFIG_ORIENTATION) != 0)
    assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_pip_mic))
    assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_pip_mic_off))
    assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_pip_call_end))
  }

  @Test
  fun `back navigation across NavHost routes, profile selection, and notification deep link works cleanly`() {
    val me = sampleMember()
    lateinit var navRef: androidx.navigation.NavHostController
    composeTestRule.setContent {
      val navController = rememberNavController()
      navRef = navController
      NavHost(navController = navController, startDestination = Routes.SELECTOR) {
        composable(Routes.SELECTOR) {
          ProfileSelectorScreen(
            members = listOf(me),
            isMembersLoading = false,
            snackbarMessage = null,
            onClearSnackbar = {},
            onSelectMember = {
              navController.navigate(Routes.HOME) {
                popUpTo(Routes.SELECTOR) { inclusive = true }
                launchSingleTop = true
              }
            },
            onRetryLoad = {}
          )
        }
        composable(Routes.HOME) {
          MainHomeScreen(
            activeMember = me,
            allMembers = listOf(me),
            userGroupsCount = 1,
            isDarkTheme = false,
            notificationsEnabled = true,
            updateRepoSlug = "",
            updateState = AppUpdateUiState.Idle,
            selectedTab = MainTab.CHATS,
            searchQuery = "",
            chatPreviews = emptyList(),
            statuses = emptyList(),
            calls = emptyList(),
            shoppingItems = emptyList(),
            events = emptyList(),
            notes = emptyList(),
            snackbarMessage = null,
            onClearSnackbar = {},
            onToggleTheme = {},
            onToggleNotifications = {},
            onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
            onPublishTextStatus = { _, _ -> },
            onPublishPhotoStatus = { _, _ -> },
            onMarkStatusViewed = {},
            onDeleteStatus = {},
            onReplyToStatus = { _, _ -> },
            onCheckForUpdate = {},
            onSaveUpdateRepoSlug = {},
            onDownloadUpdate = {},
            onResetUpdateState = {},
            onSelectTab = {},
            onSearchChange = {},
            onOpenChat = {},
            onStartDirectChat = {},
            onSwitchProfile = {},
            onOpenAdminPanel = {},
            onStartCall = { _, _, _, _, _ -> },
            onAddShoppingItem = { _, _, _ -> },
            onToggleShoppingItem = {},
            onDeleteShoppingItem = {},
            onClearCheckedShopping = {},
            onAddEvent = { _, _, _, _, _, _ -> },
            onDeleteEvent = {},
            onSaveNote = { _, _, _, _, _ -> },
            onDeleteNote = {},
            onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } }
          )
        }
        composable(Routes.SETTINGS) {
          SettingsScreen(
            isAdmin = false,
            isDarkTheme = false,
            notificationsEnabled = true,
            updateRepoSlug = "",
            updateState = AppUpdateUiState.Idle,
            onBack = { navController.popBackStack() },
            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
            onToggleTheme = {},
            onCheckForUpdate = {},
            onSaveUpdateRepoSlug = {},
            onDownloadUpdate = {},
            onResetUpdateState = {},
            onOpenAdvanced = {}
          )
        }
        composable(Routes.NOTIFICATIONS) {
          NotificationSettingsScreen(
            notificationsEnabled = true,
            snackbarMessage = null,
            onClearSnackbar = {},
            onToggleNotifications = {},
            onSendTestNotification = {},
            onBack = { navController.popBackStack() }
          )
        }
        composable(Routes.CHAT) {
          androidx.compose.material3.Text("MockChatRoom")
        }
      }
    }
    composeTestRule.waitForIdle()

    // Pick profile -> replaces SELECTOR with HOME
    composeTestRule.onNodeWithTag("profile_card_${me.id}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Routes.HOME, navRef.currentBackStackEntry?.destination?.route)

    // Back from HOME must NOT go back to SELECTOR ("¿Quién eres?")
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(Routes.HOME, navRef.currentBackStackEntry?.destination?.route)
    assertEquals(0, composeTestRule.onAllNodesWithText("¿Quién eres?").fetchSemanticsNodes().size)

    // Wait >3s to disarm double-back exit, then navigate HOME -> SETTINGS -> NOTIFICATIONS
    composeTestRule.mainClock.advanceTimeBy(3_500L)
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread {
      navRef.navigate(Routes.SETTINGS) { launchSingleTop = true }
      navRef.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }
    }
    composeTestRule.waitForIdle()
    assertEquals(Routes.NOTIFICATIONS, navRef.currentBackStackEntry?.destination?.route)

    // Back -> SETTINGS -> Back -> HOME
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(Routes.SETTINGS, navRef.currentBackStackEntry?.destination?.route)
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(Routes.HOME, navRef.currentBackStackEntry?.destination?.route)

    // Simulate notification deep link anchored directly over HOME even if opened from SETTINGS
    composeTestRule.runOnUiThread {
      navRef.navigate(Routes.SETTINGS) { launchSingleTop = true }
      navRef.navigate(Routes.chat("chat_notif")) {
        popUpTo(Routes.HOME) { inclusive = false }
        launchSingleTop = true
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(Routes.CHAT, navRef.currentBackStackEntry?.destination?.route)

    // Back from notification chat -> returns directly to HOME (Chats) and does NOT exit app
    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(Routes.HOME, navRef.currentBackStackEntry?.destination?.route)
    assertFalse(composeTestRule.activity.isFinishing)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `chat room back closes menu, search, and confirmation dialog before leaving chat`() {
    val me = sampleMember()
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "chat_fam",
        type = com.example.data.model.ChatType.GROUP,
        title = "Familia",
        avatarColorHex = "#1A5FD4",
        avatarEmoji = "🏡",
        participantIdsJson = "[\"${me.id}\"]"
      ),
      displayTitle = "Familia",
      displayEmoji = "🏡",
      displayColorHex = "#1A5FD4",
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Hola familia",
      lastMessageTime = "12:00",
      unreadCount = 0,
      lastMessageStatus = com.example.data.model.MessageStatus.READ,
      isLastMessageFromMe = true,
      participants = listOf(me)
    )
    var leftChat = false
    var deletedMessages = false
    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me),
        messages = listOf(
          com.example.data.model.ChatMessageEntity(
            id = "msg_1",
            chatId = "chat_fam",
            senderId = me.id,
            text = "Hola familia",
            timestamp = 1_700_000_000_000L
          )
        ),
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = { leftChat = true },
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = { deletedMessages = true },
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // 1. Open header overflow menu -> back closes menu only
    composeTestRule.onNodeWithTag("chat_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_more_menu").assertIsDisplayed()
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("chat_more_menu").assertDoesNotExist()
    assertFalse(leftChat)

    // 2. Open "Vaciar chat" confirmation dialog -> back closes dialog without deleting messages
    composeTestRule.onNodeWithTag("chat_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_menu_clear_chat").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("¿Deseas vaciar todos los mensajes de este chat para ti?").assertIsDisplayed()
    dispatchSystemBack()
    assertEquals(0, composeTestRule.onAllNodesWithText("¿Deseas vaciar todos los mensajes de este chat para ti?").fetchSemanticsNodes().size)
    assertFalse(deletedMessages)
    assertFalse(leftChat)

    // 3. Back directly from chat -> calls onBack()
    dispatchSystemBack()
    assertTrue(leftChat)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `chats list displays online, short-date last seen, and never connected on the right side of direct rows`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val mama = sampleMember(id = "m_mama", name = "Mamá")
    val hijo1 = sampleMember(id = "m_h1", name = "Cristian Fernando")
    val hijo2 = sampleMember(id = "m_h2", name = "Cristopher")

    val groupPreview = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "chat_general",
        type = com.example.data.model.ChatType.GROUP,
        title = "Mi Familia",
        avatarColorHex = "#1A5FD4",
        avatarEmoji = "🏠",
        participantIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      displayTitle = "Mi Familia",
      displayEmoji = "🏠",
      displayColorHex = "#1A5FD4",
      isOnline = false,
      subtitleStatus = "2 miembros",
      lastMessagePreview = "Sin mensajes aún",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, mama),
      rightStatusText = ""
    )

    val onlineWithMessage = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_mama",
        type = com.example.data.model.ChatType.DIRECT,
        title = "Mamá",
        avatarColorHex = "#6B4FD8",
        avatarEmoji = "👩🏽",
        participantIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      displayTitle = "Mamá",
      displayEmoji = "👩🏽",
      displayColorHex = "#6B4FD8",
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Ya llegué a la casa",
      lastMessageTime = "12:04",
      unreadCount = 1,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, mama),
      rightStatusText = "En línea"
    )

    val oldLastSeenEmpty = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "virtual_direct_${hijo1.id}",
        type = com.example.data.model.ChatType.DIRECT,
        title = hijo1.name,
        avatarColorHex = "#C94521",
        avatarEmoji = "🧑🏽",
        participantIdsJson = "[\"${me.id}\",\"${hijo1.id}\"]"
      ),
      displayTitle = hijo1.name,
      displayEmoji = "🧑🏽",
      displayColorHex = "#C94521",
      isOnline = false,
      subtitleStatus = "Últ. vez 15 nov 14:30",
      lastMessagePreview = "Sin mensajes aún",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, hijo1),
      rightStatusText = "Últ. vez 15 nov 14:30"
    )

    val neverConnectedEmpty = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "virtual_direct_${hijo2.id}",
        type = com.example.data.model.ChatType.DIRECT,
        title = hijo2.name,
        avatarColorHex = "#B0306A",
        avatarEmoji = "🧑🏽",
        participantIdsJson = "[\"${me.id}\",\"${hijo2.id}\"]"
      ),
      displayTitle = hijo2.name,
      displayEmoji = "🧑🏽",
      displayColorHex = "#B0306A",
      isOnline = false,
      subtitleStatus = "No se ha conectado",
      lastMessagePreview = "Sin mensajes aún",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, hijo2),
      rightStatusText = "No se ha conectado"
    )

    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me, mama, hijo1, hijo2),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        selectedTab = MainTab.CHATS,
        searchQuery = "",
        chatPreviews = listOf(groupPreview, onlineWithMessage, oldLastSeenEmpty, neverConnectedEmpty),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = {},
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {}
      )
    }
    composeTestRule.waitForIdle()

    // Group row should not render direct presence badge
    composeTestRule.onNodeWithTag("chat_presence_chat_general", useUnmergedTree = true).assertDoesNotExist()
    // Direct with messages shows both message time, message preview, and right-aligned "En línea"
    composeTestRule.onNodeWithTag("chats_lazy_column").performScrollToIndex(1)
    composeTestRule.waitForIdle()
    val nameBounds = composeTestRule.onNodeWithText("Mamá", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    val timeBounds = composeTestRule.onNodeWithText("12:04", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val previewBounds = composeTestRule.onNodeWithText("Ya llegué a la casa", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val presenceBounds = composeTestRule.onNodeWithTag("chat_presence_direct_mama", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    composeTestRule.onNodeWithText("En línea", useUnmergedTree = true).assertIsDisplayed()
    assertTrue("La hora debe estar alineada verticalmente con el nombre", kotlin.math.abs(timeBounds.top - nameBounds.top) < 12f)
    assertTrue("La conexión debe mostrarse debajo de la hora", presenceBounds.top >= timeBounds.bottom - 2f)
    assertTrue("La conexión debe quedar arriba del avance de mensaje", presenceBounds.bottom <= previewBounds.top + 2f)
    assertTrue("La conexión debe quedar al lado derecho", presenceBounds.right >= timeBounds.right - 8f)
    // Older last-seen date formatted with short month
    composeTestRule.onNodeWithTag("chats_lazy_column").performScrollToIndex(2)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_presence_virtual_direct_${hijo1.id}", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Últ. vez 15 nov 14:30", useUnmergedTree = true).assertIsDisplayed()
    // Never connected contact shows discrete label on right while keeping "Sin mensajes aún"
    composeTestRule.onNodeWithTag("chats_lazy_column").performScrollToIndex(3)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_presence_virtual_direct_${hijo2.id}", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("No se ha conectado", useUnmergedTree = true).assertIsDisplayed()
    val emptyNodes = composeTestRule.onAllNodesWithText("Sin mensajes aún", useUnmergedTree = true)
    val countAfterScroll = emptyNodes.fetchSemanticsNodes().size
    assertTrue("Debe mostrarse 'Sin mensajes aún' en grupos y chats vacíos", countAfterScroll > 0)
    emptyNodes[countAfterScroll - 1].assertIsDisplayed()
    composeTestRule.onNodeWithTag("chats_lazy_column").performScrollToIndex(0)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("Sin mensajes aún", useUnmergedTree = true)[0].assertIsDisplayed()
    composeTestRule.onNodeWithText("Toca para saludar", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `empty chat displays privacy notice with learn more sheet, closes sheet on back, and hides once messages exist`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val mama = sampleMember(id = "m_mama", name = "Mamá")
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_mama",
        type = com.example.data.model.ChatType.DIRECT,
        title = "Mamá",
        avatarColorHex = "#6B4FD8",
        avatarEmoji = "👩🏽",
        participantIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      displayTitle = "Mamá",
      displayEmoji = "👩🏽",
      displayColorHex = "#6B4FD8",
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Sin mensajes aún",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, mama),
      rightStatusText = "En línea"
    )
    val messagesState = androidx.compose.runtime.mutableStateOf<List<com.example.data.model.ChatMessageEntity>>(emptyList())
    var leftChat = false

    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, mama),
        messages = messagesState.value,
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = { leftChat = true },
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = {},
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // 1. Empty chat shows notice and exact copy (without prohibited wording or old greeting elements)
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertIsDisplayed()
    composeTestRule.onNodeWithText("Aún no hay mensajes con Mamá").assertDoesNotExist()
    composeTestRule.onNodeWithText("Envíale un saludo para empezar.").assertDoesNotExist()
    composeTestRule.onNodeWithText("¡Hola!").assertDoesNotExist()
    composeTestRule.onNodeWithText("¿Cómo estás?").assertDoesNotExist()
    composeTestRule.onNodeWithText("Te quiero").assertDoesNotExist()
    composeTestRule.onNodeWithText(
      "Los mensajes y las llamadas de este chat son privados. Solo las personas de tu familia en este chat pueden acceder a ellos."
    ).assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("extremo a extremo", substring = true, ignoreCase = true)
        .fetchSemanticsNodes().size
    )

    // 2. Tap "Más información" -> opens bottom sheet
    composeTestRule.onNodeWithTag("empty_chat_privacy_learn_more").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("empty_chat_privacy_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText(
      "FamiChat es un espacio solo para tu familia. Los mensajes y las llamadas están protegidos mientras viajan por internet y solo pueden verlos las personas que forman parte de este chat."
    ).assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("extremo a extremo", substring = true, ignoreCase = true)
        .fetchSemanticsNodes().size
    )

    // 3. System back closes the bottom sheet without leaving the chat
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("empty_chat_privacy_sheet").assertDoesNotExist()
    assertFalse(leftChat)

    // 4. First message arrives/is sent -> privacy notice disappears immediately
    composeTestRule.runOnUiThread {
      messagesState.value = listOf(
        com.example.data.model.ChatMessageEntity(
          id = "msg_first",
          chatId = "direct_mama",
          senderId = mama.id,
          text = "Hola!",
          timestamp = 1_700_000_000_000L
        )
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertDoesNotExist()

    // 5. Message is deleted/hidden for current member -> chat is empty again and privacy notice reappears
    composeTestRule.runOnUiThread {
      messagesState.value = listOf(
        com.example.data.model.ChatMessageEntity(
          id = "msg_first",
          chatId = "direct_mama",
          senderId = mama.id,
          text = "Hola!",
          timestamp = 1_700_000_000_000L,
          hiddenForMemberIdsJson = "[\"${me.id}\"]"
        )
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `contact info opens full screen from chat header without kinship or birthday, supports actions, calls, media, wallpaper sheet, and back returns to chat`() {
    val calCreated = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 10, 9, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calCall1 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 17, 17, 40, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calCall2 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 16, 10, 15, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val contact = sampleMember(id = "m_mama", name = "Tila del Carmen").copy(
      roleLabel = "Mamá Especial",
      avatarColorHex = "#6B4FD8",
      bioText = "Siempre aquí para todos",
      isOnline = true,
      lastSeenText = "En casa",
      createdAt = calCreated.timeInMillis,
      liveStatusAt = calCall1.timeInMillis
    )
    val chatUiState = androidx.compose.runtime.mutableStateOf(
      com.example.ui.viewmodel.ChatThreadUi(
        chat = com.example.data.model.ChatThreadEntity(
          id = "direct_mama",
          type = com.example.data.model.ChatType.DIRECT,
          title = contact.name,
          avatarColorHex = contact.avatarColorHex,
          avatarEmoji = contact.avatarEmoji,
          participantIdsJson = "[\"${me.id}\",\"${contact.id}\"]"
        ),
        displayTitle = contact.name,
        displayEmoji = contact.avatarEmoji,
        displayColorHex = contact.avatarColorHex,
        partnerBioText = contact.bioText,
        isOnline = true,
        subtitleStatus = "En casa",
        lastMessagePreview = "Mira este enlace",
        lastMessageTime = "18:00",
        unreadCount = 0,
        lastMessageStatus = null,
        isLastMessageFromMe = false,
        participants = listOf(me, contact),
        isPinned = false,
        isMuted = false,
        rightStatusText = "En casa"
      )
    )
    val selectedWallpaper = androidx.compose.runtime.mutableStateOf("default")
    val selectedTone = androidx.compose.runtime.mutableStateOf("")
    val startedCalls = mutableListOf<com.example.data.model.CallType>()
    var leftChat = false

    val sampleMessages = listOf(
      com.example.data.model.ChatMessageEntity(
        id = "img_1", chatId = "direct_mama", senderId = contact.id, text = "Foto 1",
        type = com.example.data.model.MessageType.IMAGE, mediaUri = "https://example.com/1.jpg", timestamp = 1_700_000_001L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "img_2", chatId = "direct_mama", senderId = contact.id, text = "Foto 2",
        type = com.example.data.model.MessageType.IMAGE, mediaUri = "https://example.com/2.jpg", timestamp = 1_700_000_002L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "img_3", chatId = "direct_mama", senderId = contact.id, text = "Foto 3",
        type = com.example.data.model.MessageType.IMAGE, mediaUri = "https://example.com/3.jpg", timestamp = 1_700_000_003L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "img_4", chatId = "direct_mama", senderId = contact.id, text = "Foto 4",
        type = com.example.data.model.MessageType.IMAGE, mediaUri = "https://example.com/4.jpg", timestamp = 1_700_000_004L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "img_5", chatId = "direct_mama", senderId = contact.id, text = "Foto 5",
        type = com.example.data.model.MessageType.IMAGE, mediaUri = "https://example.com/5.jpg", timestamp = 1_700_000_005L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "doc_1", chatId = "direct_mama", senderId = me.id, text = "",
        type = com.example.data.model.MessageType.DOCUMENT, fileName = "Receta.pdf", fileSizeBytes = 2048L, timestamp = 1_700_000_006L
      ),
      com.example.data.model.ChatMessageEntity(
        id = "link_1", chatId = "direct_mama", senderId = contact.id, text = "Checa https://famichat.example.com/hola",
        type = com.example.data.model.MessageType.TEXT, timestamp = 1_700_000_007L
      )
    )
    val sampleCalls = listOf(
      com.example.data.model.CallRecordEntity(
        id = "c1", chatId = "direct_mama", title = contact.name, callerId = contact.id,
        avatarColorHex = contact.avatarColorHex, avatarEmoji = contact.avatarEmoji,
        callType = com.example.data.model.CallType.VOICE, direction = com.example.data.model.CallDirection.INCOMING,
        durationSec = 720, timestamp = calCall1.timeInMillis, callStatus = com.example.data.model.CallSignalStatus.ENDED
      ),
      com.example.data.model.CallRecordEntity(
        id = "c2", chatId = "direct_mama", title = contact.name, callerId = contact.id,
        avatarColorHex = contact.avatarColorHex, avatarEmoji = contact.avatarEmoji,
        callType = com.example.data.model.CallType.VOICE, direction = com.example.data.model.CallDirection.MISSED,
        durationSec = 0, timestamp = calCall2.timeInMillis, callStatus = com.example.data.model.CallSignalStatus.MISSED
      )
    )

    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUiState.value,
        activeMember = me,
        allMembers = listOf(me, contact),
        calls = sampleCalls,
        selectedWallpaperKey = selectedWallpaper.value,
        selectedNotificationToneUri = selectedTone.value,
        messages = sampleMessages,
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = { leftChat = true },
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onSelectWallpaper = { selectedWallpaper.value = it },
        onSelectNotificationTone = { selectedTone.value = it },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onTogglePinChat = { chatUiState.value = chatUiState.value.copy(isPinned = !chatUiState.value.isPinned) },
        onToggleMuteChat = { chatUiState.value = chatUiState.value.copy(isMuted = !chatUiState.value.isMuted) },
        onDeleteForMe = {},
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = { startedCalls.add(it) },
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // Tap chat header to open full-screen ContactInfoScreen
    composeTestRule.onNodeWithTag("chat_header_info_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_info_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tila del Carmen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_info_status_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("En casa").assertIsDisplayed()
    composeTestRule.onNodeWithText("Siempre aquí para todos").assertIsDisplayed()
    composeTestRule.onNodeWithText("Miembro desde 10 nov 2026").assertIsDisplayed()

    // Kinship (roleLabel), birthday, and "Información" card MUST NOT appear
    composeTestRule.onNodeWithText("Mamá Especial", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Cumpleaños", substring = true, ignoreCase = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Información", ignoreCase = true).assertDoesNotExist()

    // Recent calls section is intentionally omitted in ContactInfoScreen (already exists in Llamadas tab)
    composeTestRule.onNodeWithTag("contact_info_recent_calls_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("LLAMADAS RECIENTES").assertDoesNotExist()

    // Shared counts (5 photos with +1 overflow, 1 file, 1 link)
    composeTestRule.onNodeWithTag("contact_info_shared_tabs").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Fotos 5").assertIsDisplayed()
    composeTestRule.onNodeWithText("Archivos 1").assertIsDisplayed()
    composeTestRule.onNodeWithText("Enlaces 1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_shared_photo_3").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_shared_photos_overflow", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("+1", useUnmergedTree = true).assertIsDisplayed()

    // Chat settings card: wallpaper sheet, notification tone default, pin & mute switches
    composeTestRule.onNodeWithTag("contact_setting_wallpaper").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("contact_wallpaper_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_wallpaper_option_mint").performClick()
    composeTestRule.waitForIdle()
    assertEquals("mint", selectedWallpaper.value)
    composeTestRule.onNodeWithTag("contact_setting_wallpaper_value", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Menta", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("contact_setting_notification_tone").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Predeterminado", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("contact_setting_pin_chat").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("contact_setting_mute_chat").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(chatUiState.value.isPinned)
    assertTrue(chatUiState.value.isMuted)

    // Voice & video actions trigger existing call callbacks
    composeTestRule.onNodeWithTag("contact_action_voice_call").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("contact_action_video_call").performClick()
    assertEquals(listOf(com.example.data.model.CallType.VOICE, com.example.data.model.CallType.VIDEO), startedCalls)

    // System back closes ContactInfoScreen and returns to the chat without leaving chat
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("contact_info_screen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("chat_header_info_button").assertIsDisplayed()
    assertFalse(leftChat)

    // Reopen ContactInfoScreen and tap "Buscar" -> returns to chat with in-chat search open
    composeTestRule.onNodeWithTag("chat_header_info_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("contact_action_search").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("contact_info_screen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("in_chat_search_input").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `contact info hides status pill, recent calls, and member since when data is absent`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val contact = sampleMember(id = "m_hijo", name = "Cristopher").copy(
      roleLabel = "Hijo 2",
      bioText = "",
      isOnline = false,
      lastSeenText = "No se ha conectado",
      createdAt = 0L,
      liveStatusAt = 0L,
      linkedAuthUid = ""
    )
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_cris",
        type = com.example.data.model.ChatType.DIRECT,
        title = contact.name,
        avatarColorHex = contact.avatarColorHex,
        avatarEmoji = contact.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${contact.id}\"]"
      ),
      displayTitle = contact.name,
      displayEmoji = contact.avatarEmoji,
      displayColorHex = contact.avatarColorHex,
      partnerBioText = "",
      isOnline = false,
      subtitleStatus = "No se ha conectado",
      lastMessagePreview = "Sin mensajes aún",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, contact),
      rightStatusText = "No se ha conectado"
    )

    composeTestRule.setContent {
      com.example.ui.screens.ContactInfoScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, contact),
        visibleMessages = emptyList(),
        calls = emptyList(),
        selectedWallpaperKey = "default",
        selectedNotificationToneUri = "",
        isContactBlocked = false,
        onSelectWallpaper = {},
        onSelectNotificationTone = {},
        onTogglePinChat = {},
        onToggleMuteChat = {},
        onStartCall = {},
        onSearchInChat = {},
        onOpenImage = {},
        onOpenDocument = {},
        onRequestClearChat = {},
        onRequestToggleBlockContact = {},
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_info_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cristopher").assertIsDisplayed()
    composeTestRule.onNodeWithText("No se ha conectado").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_info_status_pill").assertDoesNotExist()
    composeTestRule.onNodeWithTag("contact_info_member_since").assertDoesNotExist()
    composeTestRule.onNodeWithTag("contact_info_recent_calls_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("Hijo 2").assertDoesNotExist()
    composeTestRule.onNodeWithTag("contact_shared_photos_empty").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Aún no se han compartido fotos en este chat.").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `emoji only messages render without bubble at 64 48 40 dp while 4+ and mixed text keep normal bubble`() {
    com.example.util.TelegramAnimatedEmojiSession.clearForTest()
    val longPressedIds = mutableListOf<String>()
    val now = 1_763_480_000_000L

    val msg1Mine = com.example.data.model.ChatMessageEntity(
      id = "e1", chatId = "c1", senderId = "me",
      type = com.example.data.model.MessageType.TEXT, text = "😎",
      status = com.example.data.model.MessageStatus.READ, timestamp = now
    )
    val msg2Recv = com.example.data.model.ChatMessageEntity(
      id = "e2", chatId = "c1", senderId = "other",
      type = com.example.data.model.MessageType.TEXT, text = "😎😎",
      status = com.example.data.model.MessageStatus.DELIVERED, timestamp = now + 1000
    )
    val msg3Mine = com.example.data.model.ChatMessageEntity(
      id = "e3", chatId = "c1", senderId = "me",
      type = com.example.data.model.MessageType.TEXT, text = "👍🏽 🇲🇽 👨‍👩‍👧‍👦",
      status = com.example.data.model.MessageStatus.SENT, timestamp = now + 2000
    )
    val msg4Normal = com.example.data.model.ChatMessageEntity(
      id = "e4", chatId = "c1", senderId = "me",
      type = com.example.data.model.MessageType.TEXT, text = "😎😎😎😎",
      status = com.example.data.model.MessageStatus.SENT, timestamp = now + 3000
    )
    val msgMixedNormal = com.example.data.model.ChatMessageEntity(
      id = "e5", chatId = "c1", senderId = "other",
      type = com.example.data.model.MessageType.TEXT, text = "hola 😎",
      status = com.example.data.model.MessageStatus.READ, timestamp = now + 4000
    )

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        com.example.ui.components.LocalTelegramEmojiLoaderOverride provides { _, emoji ->
          if (emoji == "😎") {
            com.example.util.TelegramEmojiLoadResult.LottieReady(
              """{"v":"5.5.2","fr":60,"ip":0,"op":60,"w":512,"h":512,"ddd":0,"assets":[],"layers":[]}"""
            )
          } else {
            com.example.util.TelegramEmojiLoadResult.NotAnimated
          }
        }
      ) {
        androidx.compose.foundation.layout.Column {
          listOf(
            msg1Mine to true,
            msg2Recv to false,
            msg3Mine to true,
            msg4Normal to true,
            msgMixedNormal to false
          ).forEach { (msg, isMine) ->
            com.example.ui.components.ChatMessageBubble(
              message = msg,
              isMine = isMine,
              isGroupChat = false,
              sender = null,
              repliedMessage = null,
              repliedSenderName = null,
              activeMemberId = "me",
              isSelected = false,
              isMultiSelectMode = false,
              isPlayingVoice = false,
              voicePlaybackProgress = 0f,
              searchQuery = "",
              onToggleSelect = {},
              onLongPress = { longPressedIds.add(msg.id) },
              onReplyClick = {},
              onImageClick = {},
              onToggleVoicePlay = {},
              onVotePoll = {},
              onToggleReaction = {}
            )
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    // 1, 2, 3 emojis render without message_bubble_* and with emoji_only_message_* + exact sizes
    composeTestRule.onNodeWithTag("emoji_only_message_e1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("message_bubble_e1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("emoji_only_glyph_e1_0", useUnmergedTree = true).assertWidthIsEqualTo(96.dp)
    composeTestRule.onNodeWithTag("emoji_only_meta_e1", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("emoji_only_message_e2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("message_bubble_e2").assertDoesNotExist()
    composeTestRule.onNodeWithTag("emoji_only_glyph_e2_0", useUnmergedTree = true).assertWidthIsEqualTo(64.dp)
    composeTestRule.onNodeWithTag("emoji_only_glyph_e2_1", useUnmergedTree = true).assertWidthIsEqualTo(64.dp)

    composeTestRule.onNodeWithTag("emoji_only_message_e3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("message_bubble_e3").assertDoesNotExist()
    composeTestRule.onNodeWithTag("emoji_only_glyph_e3_0", useUnmergedTree = true).assertWidthIsEqualTo(48.dp)
    composeTestRule.onNodeWithTag("emoji_only_glyph_e3_2", useUnmergedTree = true).assertWidthIsEqualTo(48.dp)

    // Right alignment for mine vs left alignment for received
    val mineBounds = composeTestRule.onNodeWithTag("emoji_only_message_e1").getUnclippedBoundsInRoot()
    val recvBounds = composeTestRule.onNodeWithTag("emoji_only_message_e2").getUnclippedBoundsInRoot()
    assertTrue("Mine emoji should be aligned to the right", mineBounds.left > recvBounds.left)

    // 4+ emojis and mixed text keep normal chat bubble
    composeTestRule.onNodeWithTag("message_bubble_e4").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_only_message_e4").assertDoesNotExist()
    composeTestRule.onNodeWithTag("message_bubble_e5").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_only_message_e5").assertDoesNotExist()

    // Tap replays without opening menu; long-press opens message actions
    composeTestRule.onNodeWithTag("emoji_only_message_e1").performClick()
    composeTestRule.waitForIdle()
    assertTrue(longPressedIds.isEmpty())

    composeTestRule.onNodeWithTag("emoji_only_message_e1").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    assertEquals(listOf("e1"), longPressedIds)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `older emoji messages auto play once again when re-entering composition while scrolling history`() {
    com.example.util.TelegramAnimatedEmojiSession.clearForTest()
    com.example.util.TelegramAnimatedEmojiSession.markPlayed("e_old_scroll")
    var loaderCalls = 0
    val visible = androidx.compose.runtime.mutableStateOf(true)
    val oldMsg = com.example.data.model.ChatMessageEntity(
      id = "e_old_scroll",
      chatId = "c1",
      senderId = "other",
      type = com.example.data.model.MessageType.TEXT,
      text = "😂",
      status = com.example.data.model.MessageStatus.READ,
      timestamp = System.currentTimeMillis() - 86_400_000L
    )

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        com.example.ui.components.LocalTelegramEmojiLoaderOverride provides { _, _ ->
          loaderCalls++
          com.example.util.TelegramEmojiLoadResult.LottieReady(
            """{"v":"5.5.2","fr":60,"ip":0,"op":60,"w":512,"h":512,"ddd":0,"assets":[],"layers":[]}"""
          )
        }
      ) {
        if (visible.value) {
          com.example.ui.components.EmojiOnlyMessageContent(
            message = oldMsg,
            emojis = listOf("😂"),
            isMine = false,
            isGroupChat = false,
            sender = null,
            repliedMessage = null,
            repliedSenderName = null,
            isMultiSelectMode = false,
            onToggleSelect = {},
            onLongPress = {},
            onReplyClick = {}
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(1, loaderCalls)
    composeTestRule.onNodeWithTag("emoji_only_message_e_old_scroll").assertIsDisplayed()

    // Simulate scrolling away (leaving viewport/composition) and scrolling back up
    visible.value = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_only_message_e_old_scroll").assertDoesNotExist()

    visible.value = true
    composeTestRule.waitForIdle()
    assertEquals(2, loaderCalls)
    composeTestRule.onNodeWithTag("emoji_only_message_e_old_scroll").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `emoji only messages render statically on offline error and reduce motion across all wallpapers`() {
    com.example.util.TelegramAnimatedEmojiSession.clearForTest()
    val msgOffline = com.example.data.model.ChatMessageEntity(
      id = "e_off", chatId = "c1", senderId = "me",
      type = com.example.data.model.MessageType.TEXT, text = "❤️",
      status = com.example.data.model.MessageStatus.DELIVERED, timestamp = 1_763_480_000_000L
    )

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        com.example.ui.components.LocalReduceMotionOverride provides true,
        com.example.ui.components.LocalTelegramEmojiLoaderOverride provides { _, _ ->
          com.example.util.TelegramEmojiLoadResult.NetworkError
        }
      ) {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.ChatWallpaperPalette.options.forEach { wallpaper ->
            androidx.compose.foundation.layout.Box {
              com.example.ui.components.ChatMessageBubble(
                message = msgOffline.copy(id = "e_${wallpaper.key}"),
                isMine = true,
                isGroupChat = false,
                sender = null,
                repliedMessage = null,
                repliedSenderName = null,
                activeMemberId = "me",
                isSelected = false,
                isMultiSelectMode = false,
                isPlayingVoice = false,
                voicePlaybackProgress = 0f,
                searchQuery = "",
                onToggleSelect = {},
                onLongPress = {},
                onReplyClick = {},
                onImageClick = {},
                onToggleVoicePlay = {},
                onVotePoll = {},
                onToggleReaction = {}
              )
            }
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    com.example.ui.components.ChatWallpaperPalette.options.forEach { wallpaper ->
      composeTestRule.onNodeWithTag("emoji_only_message_e_${wallpaper.key}").assertIsDisplayed()
      composeTestRule.onNodeWithTag("emoji_only_meta_e_${wallpaper.key}", useUnmergedTree = true).assertIsDisplayed()
    }
  }

  @Test
  fun `telegram emoji registry and effects manifest parsers handle array and map schemas`() {
    val registrySample = """
      [
        {
          "emoji": "❤️",
          "unicode": "U+2764-U+FE0F",
          "formats": {
            "lottie": "lottie/U+2764.json",
            "tgs": "tgs/U+2764.tgs",
            "webp": "webp/animated/U+2764.webp"
          }
        },
        {
          "code": "U+1F600",
          "category": "Smileys",
          "file": "U+1F600.webp"
        }
      ]
    """.trimIndent()
    val parsedRegistry = mutableMapOf<String, com.example.util.TelegramRegistryPaths>()
    com.example.util.TelegramAnimatedEmojiLoader.parseRegistryJsonInto(registrySample, parsedRegistry)
    val heartEntry = parsedRegistry["❤️"] ?: parsedRegistry["U+2764-U+FE0F"]
    assertEquals(listOf("lottie/U+2764.json"), heartEntry?.lottiePaths)
    assertEquals(listOf("tgs/U+2764.tgs"), heartEntry?.tgsPaths)
    assertEquals(listOf("webp/animated/U+2764.webp"), heartEntry?.webpPaths)
    val grinEntry = parsedRegistry["U+1F600"]
    assertEquals(listOf("lottie/animated/U+1F600.json"), grinEntry?.lottiePaths)
    assertEquals(listOf("tgs/animated/U+1F600.tgs"), grinEntry?.tgsPaths)
    assertEquals(listOf("webp/animated/U+1F600.webp"), grinEntry?.webpPaths)

    // Verify real telemoji emojis.json schema (file_webp, file_lottie, file_tgs, emoji_code) and animated > topic_icons priority
    val realTelemojiSample = """
      [
        {
          "emoji": "🔥",
          "type": "animated",
          "file_tgs": "tgs/animated/U+1F525_1.tgs",
          "file_webp": "webp/animated/U+1F525_1.webp",
          "emoji_code": "U+1F525",
          "variant": 1,
          "file_lottie": "lottie/animated/U+1F525_1.json"
        },
        {
          "emoji": "🔥",
          "type": "topic_icons",
          "file_tgs": "tgs/topic_icons/U+1F525_1.tgs",
          "file_webp": "webp/topic_icons/U+1F525_1.webp",
          "emoji_code": "U+1F525",
          "variant": 1,
          "file_lottie": "lottie/topic_icons/U+1F525_1.json"
        }
      ]
    """.trimIndent()
    val realParsed = mutableMapOf<String, com.example.util.TelegramRegistryPaths>()
    com.example.util.TelegramAnimatedEmojiLoader.parseRegistryJsonInto(realTelemojiSample, realParsed)
    val fireEntry = realParsed["🔥"] ?: realParsed["U+1F525"]
    assertEquals("webp/animated/U+1F525_1.webp", fireEntry?.webpPaths?.firstOrNull())
    assertEquals("lottie/animated/U+1F525_1.json", fireEntry?.lottiePaths?.firstOrNull())
    assertEquals("tgs/animated/U+1F525_1.tgs", fireEntry?.tgsPaths?.firstOrNull())

    val effectsSample = """
      {
        "U+1F389": [
          {
            "id": "eff1",
            "type": "animated",
            "file": {
              "tgs": "tgs/U+1F389/0.tgs",
              "lottie": "lottie/U+1F389/0.json"
            }
          }
        ],
        "U+2764": [
          {
            "id": "heart0",
            "type": "animated",
            "file": {
              "tgs": "tgs/U+2764/0.tgs",
              "lottie": "lottie/U+2764/0.json"
            }
          },
          {
            "id": "heart1",
            "type": "animated",
            "file": {
              "tgs": "tgs/U+2764/1.tgs",
              "lottie": "lottie/U+2764/1.json"
            }
          }
        ]
      }
    """.trimIndent()
    val parsedEffects = mutableMapOf<String, List<String>>()
    val parsedVariants = mutableMapOf<String, List<List<String>>>()
    com.example.util.TelegramAnimatedEmojiLoader.parseEffectsManifestInto(
      effectsSample,
      parsedEffects,
      parsedVariants
    )
    assertEquals(listOf("lottie/U+1F389/0.json", "tgs/U+1F389/0.tgs"), parsedEffects["U+1F389"])
    assertEquals(1, parsedVariants["U+1F389"]?.size)
    assertEquals(2, parsedVariants["U+2764"]?.size)
    assertEquals(listOf("lottie/U+2764/0.json", "tgs/U+2764/0.tgs"), parsedVariants["U+2764"]?.get(0))
    assertEquals(listOf("lottie/U+2764/1.json", "tgs/U+2764/1.tgs"), parsedVariants["U+2764"]?.get(1))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `settings screen shows Acerca de with Version and FamilyHelp and opens Licenses via AboutScreen`() {
    val screenState = androidx.compose.runtime.mutableStateOf("settings")
    composeTestRule.setContent {
      when (screenState.value) {
        "settings" -> SettingsScreen(
          isAdmin = false,
          isDarkTheme = false,
          notificationsEnabled = true,
          updateRepoSlug = "",
          updateState = AppUpdateUiState.Idle,
          onBack = {},
          onOpenNotifications = {},
          onToggleTheme = {},
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onOpenAdvanced = {},
          onOpenAbout = { screenState.value = "about" },
          onOpenHelp = { screenState.value = "help" }
        )
        "about" -> com.example.ui.screens.AboutScreen(
          installedVersionName = BuildConfig.VERSION_NAME,
          isDarkTheme = false,
          onOpenLicenses = { screenState.value = "licenses" },
          onBack = { screenState.value = "settings" }
        )
        "licenses" -> com.example.ui.screens.LicensesScreen(
          isDarkTheme = false,
          onBack = { screenState.value = "about" }
        )
        else -> com.example.ui.screens.FamilyHelpScreen(
          isDarkTheme = false,
          onBack = { screenState.value = "settings" }
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("ACERCA DE").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_version_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText(BuildConfig.VERSION_NAME, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_licenses_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_help_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("family_help_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("help_faq_answer_0", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("help_faq_item_2").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("help_faq_answer_2", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("help_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_about_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("about_licenses_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithText("Emojis animados estilo Telegram (Telemoji) y efectos interactivos")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule.onNodeWithTag("license_lottie_compose").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("license_material_icons").performScrollTo().assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `novedades tab replaces avisos, shows red dot, recientes and vistos, opens viewer, creates status, and backs to chats`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val mama = sampleMember(id = "m_mama", name = "Tila del Carmen")
    val hijo = sampleMember(id = "m_hijo", name = "Cristian Fernando")
    val now = System.currentTimeMillis()

    val tabState = androidx.compose.runtime.mutableStateOf(MainTab.CHATS)
    val statusesState = androidx.compose.runtime.mutableStateOf(
      listOf(
        com.example.data.model.FamilyStatusEntity(
          id = "st_mama_1",
          memberId = mama.id,
          text = "Buenos días familia",
          mediaType = "VIDEO",
          createdAt = now - 60_000L,
          expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS,
          viewedByMemberIdsJson = "[]"
        ),
        com.example.data.model.FamilyStatusEntity(
          id = "st_hijo_1",
          memberId = hijo.id,
          text = "En camino",
          createdAt = now - 120_000L,
          expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS,
          viewedByMemberIdsJson = "[\"${me.id}\"]"
        )
      )
    )
    val notesState = androidx.compose.runtime.mutableStateOf(
      listOf(
        com.example.data.model.FamilyNoteEntity(
          id = "n1",
          title = "Cena familiar",
          content = "Hoy a las 8 pm en casa",
          authorId = mama.id,
          colorHex = "#FFF4CC",
          isPinned = true
        )
      )
    )

    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me, mama, hijo),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        selectedTab = tabState.value,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = statusesState.value,
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = notesState.value,
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = { statusId ->
          statusesState.value = statusesState.value.map { st ->
            if (st.id == statusId) st.copy(viewedByMemberIdsJson = "[\"${me.id}\"]") else st
          }
        },
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = { tabState.value = it },
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {}
      )
    }
    composeTestRule.waitForIdle()

    // Bottom bar has Chats, Grupos, Llamadas, Momentos — no Avisos; Chats stories strip preserved
    composeTestRule.onNodeWithTag("nav_chats").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_groups").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_calls").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_updates").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_moments_icon", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Momentos").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mi momento").assertIsDisplayed()
    composeTestRule.onNodeWithText("Avisos").assertDoesNotExist()
    composeTestRule.onNodeWithTag("family_status_strip").assertIsDisplayed()

    // Red dot appears on Momentos icon while mama's status is unseen
    composeTestRule.onNodeWithTag("nav_updates_unread_dot", useUnmergedTree = true).assertIsDisplayed()

    // Switch to Momentos tab
    composeTestRule.onNodeWithTag("nav_updates").performClick()
    composeTestRule.waitForIdle()
    assertEquals(MainTab.UPDATES, tabState.value)

    // Header is "Momentos" with Momentos overflow icon; camera FAB is shown
    composeTestRule.onNodeWithTag("updates_top_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_more_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fab_new_status").assertIsDisplayed()

    // Pinned family notices card is visible because notes is non-empty
    composeTestRule.onNodeWithTag("updates_family_notices_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Avisos de la familia").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cena familiar").assertIsDisplayed()

    // Recientes section with "Añadir momento" / "Tu día en una foto"
    composeTestRule.onNodeWithText("Recientes").assertIsDisplayed()
    composeTestRule.onNodeWithText("Añadir momento").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tu día en una foto").assertIsDisplayed()

    // Sin ver (mama with video badge) and Vistos (hijo)
    composeTestRule.onNodeWithTag("updates_section_recent").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sin ver").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_recent_row_${mama.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_video_play_badge_st_mama_1", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_section_viewed").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_viewed_row_${hijo.id}").assertIsDisplayed()

    // Tap mama's status -> opens viewer & marks viewed -> moves from Recientes to Vistos and clears red dot
    composeTestRule.onNodeWithTag("updates_recent_row_${mama.id}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_reply_input").assertIsDisplayed()
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("status_reply_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("updates_recent_row_${mama.id}").assertDoesNotExist()
    composeTestRule.onNodeWithTag("updates_viewed_row_${mama.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_updates_unread_dot", useUnmergedTree = true).assertDoesNotExist()

    // Tap camera FAB -> opens existing CreateStatusDialog
    composeTestRule.onNodeWithTag("fab_new_status").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsDisplayed()
    dispatchSystemBack()
    composeTestRule.onNodeWithTag("publish_status_button").assertDoesNotExist()

    // Back gesture from Novedades returns to Chats
    dispatchSystemBack()
    assertEquals(MainTab.CHATS, tabState.value)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `novedades empty state hides notices card when empty and shows my status when active`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val now = System.currentTimeMillis()
    var addClicked = 0
    var openedMine = false

    composeTestRule.setContent {
      com.example.ui.screens.UpdatesTabScreen(
        activeMember = me,
        allMembers = listOf(me),
        statuses = listOf(
          com.example.data.model.FamilyStatusEntity(
            id = "st_me_1",
            memberId = me.id,
            text = "Listo para hoy",
            createdAt = now - 30_000L,
            expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS
          )
        ),
        notes = emptyList(),
        isDarkTheme = false,
        onAddStatus = { addClicked++ },
        onOpenMemberStatuses = { if (it.member.id == me.id) openedMine = true }
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("updates_family_notices_card").assertDoesNotExist()
    composeTestRule.onNodeWithText("Mi momento").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_empty_message").assertIsDisplayed()
    composeTestRule.onNodeWithText("Aún no hay momentos. Toca la cámara para compartir tu día.").assertIsDisplayed()

    composeTestRule.onNodeWithTag("updates_my_status_row").performClick()
    assertTrue(openedMine)

    composeTestRule.onNodeWithTag("updates_add_another_status_button").performClick()
    assertEquals(1, addClicked)

    // Verify unseen detector ignores own statuses and flips to false once viewed
    val own = com.example.data.model.FamilyStatusEntity(id = "s1", memberId = me.id, viewedByMemberIdsJson = "[]")
    val unseen = com.example.data.model.FamilyStatusEntity(id = "s2", memberId = "m_other", viewedByMemberIdsJson = "[]")
    val seen = unseen.copy(viewedByMemberIdsJson = "[\"${me.id}\"]")
    assertFalse(com.example.ui.screens.hasUnviewedFamilyStatuses(listOf(own), me.id))
    assertTrue(com.example.ui.screens.hasUnviewedFamilyStatuses(listOf(own, unseen), me.id))
    assertFalse(com.example.ui.screens.hasUnviewedFamilyStatuses(listOf(own, seen), me.id))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `vaciar chat desde menu de tres puntos limpia toda la conversacion y permite mensajes nuevos`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val other = sampleMember(id = "m_other", name = "Cristian Fernando")
    val chatId = "chat_direct_clear_test"
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = chatId,
        type = com.example.data.model.ChatType.DIRECT,
        title = other.name,
        avatarColorHex = other.avatarColorHex,
        avatarEmoji = other.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${other.id}\"]"
      ),
      displayTitle = other.name,
      displayEmoji = other.avatarEmoji,
      displayColorHex = other.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Cuarto mensaje",
      lastMessageTime = "18:00",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, other)
    )
    val baseTs = 1_700_000_000_000L

    val rawMessages = androidx.compose.runtime.mutableStateOf(
      listOf(
        com.example.data.model.ChatMessageEntity(id = "msg_1", chatId = chatId, senderId = me.id, text = "Primer mensaje", timestamp = baseTs + 1_000L),
        com.example.data.model.ChatMessageEntity(id = "msg_2", chatId = chatId, senderId = other.id, text = "Segundo mensaje", timestamp = baseTs + 2_000L),
        com.example.data.model.ChatMessageEntity(id = "msg_3", chatId = chatId, senderId = me.id, text = "Tercer mensaje", timestamp = baseTs + 3_000L),
        com.example.data.model.ChatMessageEntity(id = "msg_4", chatId = chatId, senderId = other.id, text = "Cuarto mensaje", timestamp = baseTs + 4_000L),
        // Clock-skewed message slightly ahead of clear timestamp
        com.example.data.model.ChatMessageEntity(id = "msg_skew", chatId = chatId, senderId = other.id, text = "Mensaje adelantado", timestamp = baseTs + 15_000L)
      )
    )
    val clearedAtMap = androidx.compose.runtime.mutableStateOf<Map<String, Long>>(emptyMap())
    val locallyHidden = androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
    var clearInvocations = 0

    composeTestRule.setContent {
      val visibleForMe = rawMessages.value.filter { msg ->
        com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
          msg = msg,
          memberId = me.id,
          clearedAtMap = clearedAtMap.value,
          locallyHiddenKeys = locallyHidden.value
        )
      }
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, other),
        messages = visibleForMe,
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = {},
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = {},
        onClearChat = {
          clearInvocations++
          val clearTs = baseTs + 10_000L
          val skewed = rawMessages.value.filter { it.timestamp > clearTs }.map {
            com.example.data.local.PreferencesManager.hiddenMessageKey(me.id, it.id)
          }
          clearedAtMap.value = clearedAtMap.value + (
            com.example.data.local.PreferencesManager.chatClearedAtKey(me.id, chatId) to clearTs
            )
          locallyHidden.value = locallyHidden.value + skewed
        },
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // All 5 messages initially visible; privacy notice hidden
    composeTestRule.onNodeWithText("Primer mensaje").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cuarto mensaje").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mensaje adelantado").assertIsDisplayed()
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertDoesNotExist()

    // Open 3-dots menu -> tap "Vaciar chat" -> confirm
    composeTestRule.onNodeWithTag("chat_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_menu_clear_chat").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("clear_chat_confirm_button").performClick()
    composeTestRule.waitForIdle()

    // ALL messages are cleared at once (not just one) and empty-chat notice reappears
    assertEquals(1, clearInvocations)
    composeTestRule.onNodeWithText("Primer mensaje").assertDoesNotExist()
    composeTestRule.onNodeWithText("Segundo mensaje").assertDoesNotExist()
    composeTestRule.onNodeWithText("Tercer mensaje").assertDoesNotExist()
    composeTestRule.onNodeWithText("Cuarto mensaje").assertDoesNotExist()
    composeTestRule.onNodeWithText("Mensaje adelantado").assertDoesNotExist()
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertIsDisplayed()

    // Other participant still sees all messages unaffected
    assertTrue(
      rawMessages.value.all { msg ->
        com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
          msg = msg,
          memberId = other.id,
          clearedAtMap = clearedAtMap.value,
          locallyHiddenKeys = locallyHidden.value
        )
      }
    )

    // New message arriving after clear displays normally and hides empty notice again
    rawMessages.value = rawMessages.value + com.example.data.model.ChatMessageEntity(
      id = "msg_after",
      chatId = chatId,
      senderId = other.id,
      text = "Mensaje nuevo después de vaciar",
      timestamp = baseTs + 20_000L
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Mensaje nuevo después de vaciar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("empty_chat_privacy_notice").assertDoesNotExist()
  }

  @Test
  fun `preferences manager persists chatClearedAt and locallyHiddenMessageKeys`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val prefs = com.example.data.local.PreferencesManager(context)
    val ts = 1_750_000_000_000L
    prefs.setChatClearedAt(
      memberId = "m_me",
      chatId = "chat_persisted",
      clearedAtMs = ts,
      extraHiddenMessageIds = listOf("m_skew_1")
    )
    prefs.addLocallyHiddenMessages("m_me", listOf("m_single_1", "m_single_2"))

    val clearedMap = prefs.chatClearedAtFlow.first()
    val hiddenKeys = prefs.locallyHiddenMessageKeysFlow.first()
    assertEquals(ts, clearedMap[com.example.data.local.PreferencesManager.chatClearedAtKey("m_me", "chat_persisted")])
    assertTrue(hiddenKeys.contains(com.example.data.local.PreferencesManager.hiddenMessageKey("m_me", "m_skew_1")))
    assertTrue(hiddenKeys.contains(com.example.data.local.PreferencesManager.hiddenMessageKey("m_me", "m_single_1")))
    assertTrue(hiddenKeys.contains(com.example.data.local.PreferencesManager.hiddenMessageKey("m_me", "m_single_2")))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `profile selector transitions cleanly from loading to retry or loaded profiles without sticking on spinner`() {
    val isLoading = androidx.compose.runtime.mutableStateOf(true)
    val membersState = androidx.compose.runtime.mutableStateOf<List<FamilyMemberEntity>>(emptyList())
    val snackbar = androidx.compose.runtime.mutableStateOf<String?>(null)
    var retryCount = 0

    composeTestRule.setContent {
      ProfileSelectorScreen(
        members = membersState.value,
        isMembersLoading = isLoading.value,
        snackbarMessage = snackbar.value,
        onClearSnackbar = { snackbar.value = null },
        onSelectMember = {},
        onRetryLoad = {
          retryCount++
          membersState.value = listOf(
            sampleMember(id = "m_admin", name = "José Manuel", isAdmin = true),
            sampleMember(id = "m_hijo", name = "Cristian Fernando", isAdmin = false)
          )
        }
      )
    }
    composeTestRule.waitForIdle()

    // Initial loading state shows spinner
    composeTestRule.onNodeWithTag("selector_loading_state").assertIsDisplayed()

    // Once loading finishes with empty list, spinner disappears and retry card stays visible even after snackbar clears
    isLoading.value = false
    snackbar.value = "Error temporal de red"
    composeTestRule.waitForIdle()
    snackbar.value = null
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("selector_loading_state").assertDoesNotExist()
    composeTestRule.onNodeWithTag("selector_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("selector_retry_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, retryCount)
    composeTestRule.onNodeWithText("José Manuel").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cristian Fernando").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `profile selector respects dark theme palette when dark mode is applied`() {
    val members = listOf(
      sampleMember(id = "m_admin", name = "José Manuel", isAdmin = true),
      sampleMember(id = "m_hijo", name = "Cristian Fernando", isAdmin = false)
    )
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        ProfileSelectorScreen(
          members = members,
          isMembersLoading = false,
          snackbarMessage = null,
          onClearSnackbar = {},
          onSelectMember = {},
          onRetryLoad = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_selector_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_card_m_admin").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_card_m_hijo").assertIsDisplayed()
    composeTestRule.onNodeWithText("Papá · con PIN").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `google sign in screen shows browser fallback option for devices without google play services`() {
    composeTestRule.setContent {
      com.example.ui.screens.GoogleSignInScreen(
        isDarkTheme = false,
        onToggleTheme = {},
        onSignedIn = {}
      )
    }
    composeTestRule.waitUntil(timeoutMillis = 6_000L) {
      composeTestRule.onAllNodesWithText("Continuar con Google").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("google_signin_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_browser_signin_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Entrar desde el navegador (sin Servicios de Google)").assertIsDisplayed()
  }

  @Test
  fun `preferences manager persists and restores initial session snapshot with cached family members`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val prefs = com.example.data.local.PreferencesManager(context)
    val members = listOf(
      sampleMember(id = "m_admin", name = "José Manuel", isAdmin = true).copy(roleLabel = "Papá", avatarEmoji = "👨🏽"),
      sampleMember(id = "m_hijo_1", name = "Cristian", isAdmin = false).copy(roleLabel = "Hijo", avatarEmoji = "👦🏽"),
      sampleMember(id = "m_hijo_2", name = "Mateo", isAdmin = false).copy(roleLabel = "Hijo", avatarEmoji = "🧒🏽")
    )
    prefs.setActiveFamilyId("fam_fast_boot")
    prefs.setActiveMemberId("m_hijo_1")
    prefs.saveCachedFamilyMembers("fam_fast_boot", members)

    val snapshot = prefs.readInitialSessionSnapshot()
    assertEquals("fam_fast_boot", snapshot.activeFamilyId)
    assertEquals("m_hijo_1", snapshot.activeMemberId)
    assertEquals("fam_fast_boot", snapshot.cachedFamilyId)
    assertEquals(3, snapshot.cachedMembers.size)
    assertEquals("Cristian", snapshot.cachedMembers.first { it.id == "m_hijo_1" }.name)
    assertTrue(snapshot.cachedMembers.first { it.id == "m_admin" }.isAdmin)

    prefs.clearCachedFamilyMembers()
    val cleared = prefs.readInitialSessionSnapshot()
    assertTrue(cleared.cachedMembers.isEmpty())
  }

  @Test
  fun `realtime service notification channel is silent minimal and builds ongoing notification`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    com.example.util.FamiChatNotificationHelper.ensureChannels(context)
    val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val realtimeChannel = manager.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_REALTIME_SYNC)
    org.junit.Assert.assertNotNull(realtimeChannel)
    assertEquals(android.app.NotificationManager.IMPORTANCE_MIN, realtimeChannel.importance)
    assertFalse(realtimeChannel.canShowBadge())

    val notification = com.example.util.FamiChatNotificationHelper.buildRealtimeServiceNotification(context)
    assertTrue((notification.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0)
    assertEquals(com.example.util.FamiChatNotificationHelper.CHANNEL_REALTIME_SYNC, notification.channelId)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `my profile screen matches redesigned layout and saves changes only on button tap`() {
    var savedNickname: String? = null
    var savedColor: String? = null
    var savedOnline: Boolean? = null
    var savedStatus: String? = null
    var savedBio: String? = null
    var savedRemovePhoto: Boolean? = null
    var dismissed = false

    val adminMember = sampleMember(
      id = "m_admin",
      name = "José Manuel Martínez",
      isAdmin = true
    ).copy(
      avatarColorHex = "#1A5FD4",
      bioText = "",
      isOnline = true,
      lastSeenText = "Desconectado",
      avatarPhotoData = "data:image/jpeg;base64,/9j/4AAQSkZJRg=="
    )

    composeTestRule.setContent {
      com.example.ui.screens.MyProfileScreen(
        member = adminMember,
        onUpdateProfile = { nickname, colorHex, isOnline, statusText, bioText, _, removePhoto ->
          savedNickname = nickname
          savedColor = colorHex
          savedOnline = isOnline
          savedStatus = statusText
          savedBio = bioText
          savedRemovePhoto = removePhoto
        },
        onDismiss = { dismissed = true }
      )
    }
    composeTestRule.waitForIdle()

    // Full-screen header, admin pill, camera hint, and no old standalone photo buttons
    composeTestRule.onNodeWithTag("profile_options_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mi perfil").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_admin_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("Administrador").assertIsDisplayed()
    composeTestRule.onNodeWithText("Toca la cámara para editar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tomar foto").assertDoesNotExist()
    composeTestRule.onNodeWithText("Elegir de galería").assertDoesNotExist()
    composeTestRule.onNodeWithText("Quitar foto").assertDoesNotExist()

    // 6 color swatches present and Save disabled while unchanged
    for (idx in 0 until 6) {
      composeTestRule.onNodeWithTag("profile_color_swatch_$idx").assertExists()
    }
    composeTestRule.onNodeWithTag("profile_save_status_button").assertIsNotEnabled()

    // No status chip selected initially when lastSeenText is Desconectado
    listOf("En línea", "En casa", "Ocupado", "En el trabajo", "En la escuela").forEach { chip ->
      composeTestRule.onNodeWithTag("profile_status_chip_$chip").assertIsNotSelected()
    }

    // Bio placeholder & 0/80 counter
    composeTestRule.onNodeWithText("Escribe algo que te represente").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_bio_counter").assertTextEquals("0/80")

    // Photo menu opens on avatar tap with 3 options; Quitar foto asks confirmation first
    composeTestRule.onNodeWithTag("profile_avatar_photo_menu_trigger").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_take_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_change_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_remove_photo_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("¿Quitar foto de perfil?").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_remove_photo_confirm_button").performClick()
    composeTestRule.waitForIdle()

    // Select 3rd color, enter bio, select "En casa", toggle last seen switch OFF
    composeTestRule.onNodeWithTag("profile_color_swatch_2").performClick()
    composeTestRule.onNodeWithTag("profile_bio_input").performTextInput("Siempre con la familia")
    composeTestRule.onNodeWithTag("profile_status_chip_En casa").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_bio_counter").assertTextEquals("22/80")
    composeTestRule.onNodeWithTag("profile_status_chip_En casa").assertIsSelected()
    composeTestRule.onNodeWithTag("profile_status_chip_En línea").assertIsNotSelected()

    composeTestRule.onNodeWithTag("profile_last_seen_subtitle")
      .assertTextEquals("La familia verá cuándo te conectaste.")
    composeTestRule.onNodeWithTag("profile_online_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_last_seen_subtitle")
      .assertTextEquals("Nadie verá cuándo te conectaste.")

    // Nothing saved until tapping Guardar cambios
    assertEquals(null, savedStatus)
    composeTestRule.onNodeWithTag("profile_save_status_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertEquals("José Manuel Martínez", savedNickname)
    assertEquals("#0E7C66", savedColor)
    assertEquals(false, savedOnline)
    assertEquals("En casa", savedStatus)
    assertEquals("Siempre con la familia", savedBio)
    assertEquals(true, savedRemovePhoto)
    assertFalse(dismissed)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `my profile screen asks confirmation before closing with unsaved changes and hides admin badge for non-admin`() {
    var dismissCount = 0
    val regularMember = sampleMember(
      id = "m_member",
      name = "Sofía",
      isAdmin = false
    ).copy(
      avatarColorHex = "#6B4FD8",
      avatarPhotoData = "",
      lastSeenText = "Ocupado"
    )

    composeTestRule.setContent {
      com.example.ui.screens.MyProfileScreen(
        member = regularMember,
        onUpdateProfile = { _, _, _, _, _, _, _ -> },
        onDismiss = { dismissCount++ }
      )
    }
    composeTestRule.waitForIdle()

    // Non-admin does not show Administrador pill; saved status is pre-selected
    composeTestRule.onNodeWithTag("profile_admin_badge").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_status_chip_Ocupado").assertIsSelected()

    // Without photo, photo menu omits "Quitar foto"
    composeTestRule.onNodeWithTag("profile_avatar_photo_menu_trigger").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_take_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_change_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_remove_photo_button").assertDoesNotExist()
    // Dismiss menu by clicking avatar/closing
    composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()

    // Make an edit, then tap X -> discard confirmation appears instead of closing directly
    composeTestRule.onNodeWithTag("profile_status_chip_En el trabajo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_close_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(0, dismissCount)
    composeTestRule.onNodeWithText("¿Salir sin guardar?").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_discard_cancel_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, dismissCount)

    // Tap X again and confirm Salir -> dismisses
    composeTestRule.onNodeWithTag("profile_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_discard_confirm_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, dismissCount)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `my profile last seen switch tracks showLastSeen independently of transient isOnline and hides contact timestamp when off`() {
    val memberWithShowEnabledWhileOffline = sampleMember(
      id = "m_priv_check",
      name = "Carlos",
      isAdmin = false
    ).copy(
      isOnline = false,
      showLastSeen = true,
      liveStatusAt = System.currentTimeMillis() - 180_000L,
      lastSeenText = "Últ. vez hace 3 min"
    )

    // Even when transient isOnline is false, showLastSeen=true keeps switch ON
    composeTestRule.setContent {
      com.example.ui.screens.MyProfileScreen(
        member = memberWithShowEnabledWhileOffline,
        onUpdateProfile = { _, _, _, _, _, _, _ -> },
        onDismiss = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_last_seen_subtitle")
      .assertTextEquals("La familia verá cuándo te conectaste.")

    // When showLastSeen=false, contact info hides last seen timestamp completely
    val hiddenMember = memberWithShowEnabledWhileOffline.copy(showLastSeen = false)
    assertEquals(
      "",
      com.example.ui.screens.resolveContactLastSeen(hiddenMember, "Últ. vez hace 3 min")
    )
    assertTrue(
      com.example.ui.screens.resolveContactLastSeen(memberWithShowEnabledWhileOffline, "")
        .startsWith("Últ. vez")
    )
  }

  @Test
  fun `selected profile session persists atomically and partial member cache updates never drop active member`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)

    val admin = sampleMember(id = "m_admin_persist", name = "José Manuel", isAdmin = true)
    val sister = sampleMember(id = "m_sister_persist", name = "Ana", isAdmin = false)

    // Atomically save selected session as done in FamilyViewModel.selectProfile
    prefs.saveSelectedSession(
      familyId = "fam_persist_1",
      memberId = sister.id,
      members = listOf(admin, sister)
    )

    val snapshot1 = prefs.readInitialSessionSnapshot()
    assertEquals("fam_persist_1", snapshot1.activeFamilyId)
    assertEquals(sister.id, snapshot1.activeMemberId)
    assertEquals("fam_persist_1", snapshot1.cachedFamilyId)
    assertTrue(snapshot1.cachedMembers.any { it.id == sister.id })

    // Simulate a partial Firestore members snapshot that temporarily omits the active member
    prefs.saveCachedFamilyMembers(
      familyId = "fam_persist_1",
      members = listOf(admin),
      preserveMemberId = sister.id
    )

    val snapshot2 = prefs.readInitialSessionSnapshot()
    assertEquals("fam_persist_1", snapshot2.activeFamilyId)
    assertEquals(sister.id, snapshot2.activeMemberId)
    assertTrue(
      "Active member must remain in cachedMembers after partial snapshot so cold restart enters HOME directly",
      snapshot2.cachedMembers.any { it.id == sister.id }
    )
    assertTrue(snapshot2.cachedMembers.any { it.id == admin.id })
  }

  @Test
  fun `app updates screen hides repo editor hides technical details for non admin and expands read only details for admin`() {
    val isAdminState = androidx.compose.runtime.mutableStateOf(false)
    val updateState = androidx.compose.runtime.mutableStateOf<AppUpdateUiState>(
      AppUpdateUiState.UpToDate(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    )
    var checkClicks = 0
    var cancelClicks = 0
    val repoSlug = "privado-owner/FamiChat-Privado"

    composeTestRule.setContent {
      com.example.ui.screens.AppUpdatesScreen(
        isAdmin = isAdminState.value,
        isDarkTheme = false,
        currentRepoSlug = repoSlug,
        updateState = updateState.value,
        lastCheckedAtMs = System.currentTimeMillis(),
        onCheckForUpdate = { checkClicks++ },
        onDownloadUpdate = {},
        onCancelDownload = { cancelClicks++ },
        onOpenWhatsNew = {},
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    // Pantalla 1: Clean layout matching Image 1 (NO big status circle or "Estás al día" outside)
    composeTestRule.onNodeWithText("Actualizaciones").assertIsDisplayed()
    composeTestRule.onNodeWithText("Buscar actualizaciones").assertIsDisplayed()
    composeTestRule.onNodeWithText("Comprueba si hay una versión nueva de FamiChat").assertIsDisplayed()
    composeTestRule.onNodeWithText("Novedades de esta versión").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mira lo nuevo que trae").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_dialog_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("updates_row_new_badge_dot", useUnmergedTree = true).assertDoesNotExist()

    // "Cambiar repositorio", "Detalles técnicos", and repo slug must NOT appear for non-admin
    assertEquals(0, composeTestRule.onAllNodesWithText("Cambiar repositorio", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Detalles técnicos", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText(repoSlug, substring = true).fetchSemanticsNodes().size)

    // Switch to admin: "Detalles técnicos" with "Admin" pill appears collapsed; expanding reveals build & secure channel WITHOUT repo slug
    composeTestRule.runOnUiThread { isAdminState.value = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_technical_details_toggle").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Admin").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText(repoSlug, substring = true).fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("updates_technical_details_toggle").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Compilación: ${BuildConfig.VERSION_CODE}").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Canal de actualización: Configurado").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText(repoSlug, substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Cambiar repositorio", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // Cuadro 2: Tap "Buscar actualizaciones" when UpToDate -> opens "Estás al día" dialog
    composeTestRule.onNodeWithTag("updates_check_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, checkClicks)
    composeTestRule.onNodeWithTag("updates_state_up_to_date").assertIsDisplayed()
    composeTestRule.onNodeWithText("Estás al día").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tienes la última versión: ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_last_checked_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_accept_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_dialog_card").assertDoesNotExist()

    // Cuadro 3: UpdateAvailable -> red dot appears next to title; tapping opens dialog with Qué incluye, Actualizar ahora, Más tarde
    val release = com.example.util.AppReleaseInfo(
      tagName = "v2.9.0",
      versionName = "2.9.0",
      versionCode = BuildConfig.VERSION_CODE + 1,
      releaseNotes = "- Mejoras de llamadas y seguridad.\n- Ahorro de batería.",
      downloadUrl = "https://github.com/privado-owner/FamiChat-Privado/releases/download/v2.9.0/FamiChat.apk",
      releasePageUrl = "https://github.com/privado-owner/FamiChat-Privado/releases/tag/v2.9.0"
    )
    composeTestRule.runOnUiThread {
      updateState.value = AppUpdateUiState.UpdateAvailable(
        installedVersionName = BuildConfig.VERSION_NAME,
        installedVersionCode = BuildConfig.VERSION_CODE,
        release = release
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_row_new_badge_dot", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_check_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Hay una versión nueva").assertIsDisplayed()
    composeTestRule.onNodeWithText("Versión 2.9.0").assertIsDisplayed()
    composeTestRule.onNodeWithText("Qué incluye").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mejoras de llamadas y seguridad.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Actualizar ahora").assertIsDisplayed()
    composeTestRule.onNodeWithText("Más tarde").assertIsDisplayed()

    // Cuadro 4B: Downloading -> shows "Descargando versión 2.9.0", "42 %", "No cierres la app", and red "Cancelar"
    composeTestRule.runOnUiThread {
      updateState.value = AppUpdateUiState.Downloading(
        release = release,
        progressPercent = 42,
        downloadedBytes = 4L * 1024L * 1024L,
        totalBytes = 10L * 1024L * 1024L
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Descargando versión 2.9.0").assertIsDisplayed()
    composeTestRule.onNodeWithText("42 %").assertIsDisplayed()
    composeTestRule.onNodeWithText("No cierres la app").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_cancel_download_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, cancelClicks)
    composeTestRule.onNodeWithTag("updates_dialog_card").assertDoesNotExist()

    // Cuadro 4E: Error -> shows "No se pudo completar", "Sin conexión", "Reintentar", "Cerrar"
    composeTestRule.runOnUiThread {
      updateState.value = AppUpdateUiState.Error("Sin conexión a internet. Verifica tu red e inténtalo de nuevo.")
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_check_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("No se pudo completar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sin conexión").assertIsDisplayed()
    composeTestRule.onNodeWithText("Reintentar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cerrar").assertIsDisplayed()
  }

  @Test
  fun `settings shows Actualizaciones row with update dot and home menu omits Buscar actualizacion`() {
    var openedUpdates = false
    val release = com.example.util.AppReleaseInfo(
      tagName = "v2.9.0",
      versionName = "2.9.0",
      versionCode = BuildConfig.VERSION_CODE + 1,
      releaseNotes = "Novedades",
      downloadUrl = "https://github.com/owner/repo/releases/download/v2.9.0/app.apk",
      releasePageUrl = "https://github.com/owner/repo/releases/tag/v2.9.0"
    )
    val availableState = AppUpdateUiState.UpdateAvailable(
      installedVersionName = BuildConfig.VERSION_NAME,
      installedVersionCode = BuildConfig.VERSION_CODE,
      release = release
    )

    val showHome = androidx.compose.runtime.mutableStateOf(false)
    val member = sampleMember(id = "m_u1", name = "José Manuel", isAdmin = true)

    composeTestRule.setContent {
      if (!showHome.value) {
        SettingsScreen(
          isAdmin = true,
          isDarkTheme = false,
          notificationsEnabled = true,
          updateRepoSlug = "owner/repo",
          updateState = availableState,
          onBack = {},
          onOpenNotifications = {},
          onToggleTheme = {},
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onOpenAdvanced = {},
          onOpenUpdates = { openedUpdates = true }
        )
      } else {
        MainHomeScreen(
          activeMember = member,
          allMembers = listOf(member),
          userGroupsCount = 1,
          isDarkTheme = false,
          notificationsEnabled = true,
          updateRepoSlug = "owner/repo",
          updateState = availableState,
          selectedTab = MainTab.CHATS,
          searchQuery = "",
          chatPreviews = emptyList(),
          statuses = emptyList(),
          calls = emptyList(),
          shoppingItems = emptyList(),
          events = emptyList(),
          notes = emptyList(),
          snackbarMessage = null,
          onClearSnackbar = {},
          onToggleTheme = {},
          onToggleNotifications = {},
          onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
          onPublishTextStatus = { _, _ -> },
          onPublishPhotoStatus = { _, _ -> },
          onMarkStatusViewed = {},
          onDeleteStatus = {},
          onReplyToStatus = { _, _ -> },
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onSelectTab = {},
          onSearchChange = {},
          onOpenChat = {},
          onStartDirectChat = {},
          onSwitchProfile = {},
          onOpenAdminPanel = {},
          onStartCall = { _, _, _, _, _ -> },
          onAddShoppingItem = { _, _, _ -> },
          onToggleShoppingItem = {},
          onDeleteShoppingItem = {},
          onClearCheckedShopping = {},
          onAddEvent = { _, _, _, _, _, _ -> },
          onDeleteEvent = {},
          onSaveNote = { _, _, _, _, _ -> },
          onDeleteNote = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // In Settings: row is "Actualizaciones", shows badge dot, and opens dedicated screen on tap
    composeTestRule.onNodeWithText("Actualizaciones").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_update_row_badge_dot", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_update_row").performClick()
    assertTrue(openedUpdates)

    // In MainHomeScreen: 3-dot icon shows subtle blue dot, overflow menu shows clean Ajustes row and NO Buscar actualización
    composeTestRule.runOnUiThread { showHome.value = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu_update_dot", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_settings").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_check_update").assertDoesNotExist()
    assertEquals(0, composeTestRule.onAllNodesWithText("Buscar actualización", substring = true).fetchSemanticsNodes().size)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `settings shows Al dia without red dot when up to date and supports Appearance, FontSize, and WhatsNew subscreens`() {
    var selectedMode = com.example.data.local.AppThemeMode.SYSTEM
    var selectedScale = com.example.data.local.AppFontScale.NORMAL
    val screenState = androidx.compose.runtime.mutableStateOf("settings")
    val notesState = androidx.compose.runtime.mutableStateOf("")

    composeTestRule.setContent {
      when (screenState.value) {
        "settings" -> SettingsScreen(
          isAdmin = false,
          isDarkTheme = false,
          notificationsEnabled = false,
          updateRepoSlug = "",
          updateState = AppUpdateUiState.UpToDate(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE
          ),
          themeMode = selectedMode,
          fontScale = selectedScale,
          onBack = {},
          onOpenNotifications = {},
          onToggleTheme = {},
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onOpenAdvanced = {},
          onOpenUpdates = { screenState.value = "updates" },
          onOpenAppearance = { screenState.value = "appearance" },
          onOpenFontSize = { screenState.value = "font_size" }
        )
        "updates" -> com.example.ui.screens.AppUpdatesScreen(
          isAdmin = false,
          isDarkTheme = false,
          currentRepoSlug = "",
          updateState = AppUpdateUiState.UpToDate(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE
          ),
          lastCheckedAtMs = System.currentTimeMillis(),
          onCheckForUpdate = {},
          onDownloadUpdate = {},
          onCancelDownload = {},
          onOpenWhatsNew = { screenState.value = "whats_new" },
          onBack = { screenState.value = "settings" }
        )
        "appearance" -> com.example.ui.screens.AppearanceSettingsScreen(
          selectedMode = selectedMode,
          isDarkTheme = false,
          onSelectMode = { selectedMode = it },
          onBack = { screenState.value = "settings" }
        )
        "font_size" -> com.example.ui.screens.FontSizeSettingsScreen(
          selectedScale = selectedScale,
          isDarkTheme = false,
          onSelectScale = { selectedScale = it },
          onBack = { screenState.value = "settings" }
        )
        "whats_new" -> com.example.ui.screens.WhatsNewScreen(
          installedVersionName = BuildConfig.VERSION_NAME,
          versionReleaseNotes = notesState.value,
          isDarkTheme = false,
          onBack = { screenState.value = "settings" }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Up to date shows "Al día" and NO red dot or "Nueva", and Novedades lives inside Actualizaciones
    composeTestRule.onNodeWithText("PREFERENCIAS").assertIsDisplayed()
    composeTestRule.onNodeWithText("APLICACIÓN").assertIsDisplayed()
    composeTestRule.onNodeWithText("Desactivadas", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Automático", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Normal", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Al día", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_update_row_badge_dot", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_whats_new_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_share_app_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Compartir FamiChat").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Nueva", useUnmergedTree = true).fetchSemanticsNodes().size)

    // Appearance sub-screen
    composeTestRule.onNodeWithTag("settings_appearance_row").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Claro").assertIsDisplayed()
    composeTestRule.onNodeWithText("Oscuro").assertIsDisplayed()
    composeTestRule.onNodeWithText("Automático (igual que el teléfono)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("appearance_option_dark").performClick()
    assertEquals(com.example.data.local.AppThemeMode.DARK, selectedMode)
    composeTestRule.onNodeWithTag("appearance_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Oscuro", useUnmergedTree = true).assertIsDisplayed()

    // Font size sub-screen
    composeTestRule.onNodeWithTag("settings_font_size_row").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Así se verá el texto de tus mensajes.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("font_size_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("font_size_option_large").performClick()
    assertEquals(com.example.data.local.AppFontScale.LARGE, selectedScale)
    composeTestRule.onNodeWithTag("font_size_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Grande", useUnmergedTree = true).assertIsDisplayed()

    // Ajustes -> Actualizaciones opens clean Pantalla 1, and tapping Buscar actualizaciones shows Estás al día dialog
    composeTestRule.onNodeWithTag("settings_update_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_check_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_whats_new_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_check_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Estás al día").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tienes la última versión: ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_accept_button").performClick()
    composeTestRule.waitForIdle()

    // Actualizaciones -> Novedades de esta versión sub-screen: empty fallback and populated list
    composeTestRule.onNodeWithTag("updates_whats_new_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Versión ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
    composeTestRule.onNodeWithText("No hay novedades para esta versión.").assertIsDisplayed()

    composeTestRule.runOnUiThread {
      notesState.value = "- Mejoras en Ajustes\n- Nuevo tamaño de letra"
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Mejoras en Ajustes").assertIsDisplayed()
    composeTestRule.onNodeWithText("Nuevo tamaño de letra").assertIsDisplayed()
  }

  @Test
  fun `preferences manager persists themeMode and fontScale locally`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)

    prefs.setThemeMode(com.example.data.local.AppThemeMode.DARK)
    prefs.setFontScale(com.example.data.local.AppFontScale.LARGE)

    assertEquals(com.example.data.local.AppThemeMode.DARK, prefs.themeModeFlow.first())
    assertEquals(com.example.data.local.AppFontScale.LARGE, prefs.fontScaleFlow.first())

    prefs.setThemeMode(com.example.data.local.AppThemeMode.SYSTEM)
    prefs.setFontScale(com.example.data.local.AppFontScale.SMALL)

    assertEquals(com.example.data.local.AppThemeMode.SYSTEM, prefs.themeModeFlow.first())
    assertEquals(com.example.data.local.AppFontScale.SMALL, prefs.fontScaleFlow.first())
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `home overflow menu matches redesigned 4 row layout for admin, 3 rows for non admin, and conditional switch lock`() {
    val isAdminState = androidx.compose.runtime.mutableStateOf(true)
    val switchPinActiveState = androidx.compose.runtime.mutableStateOf(true)
    var switched = false
    var openedSettings = false
    var openedAdmin = false

    composeTestRule.setContent {
      val member = sampleMember(
        id = if (isAdminState.value) "m_admin" else "m_member",
        name = if (isAdminState.value) "José Manuel" else "Tila del Carmen",
        isAdmin = isAdminState.value
      )
      MainHomeScreen(
        activeMember = member,
        allMembers = listOf(member),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = AppUpdateUiState.Idle,
        selectedTab = MainTab.CHATS,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = {},
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = { switched = true },
        onOpenAdminPanel = { openedAdmin = true },
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {},
        onOpenSettings = { openedSettings = true },
        isSwitchPinActive = switchPinActiveState.value
      )
    }
    composeTestRule.waitForIdle()

    // Open menu as Admin with Switch PIN active -> 4 rows + lock icon
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mi perfil", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Foto, estado y frase", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Cambiar de perfil", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Pide la clave de seguridad", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile_lock", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Ajustes", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Notificaciones, tema y más", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Administración", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Solo para el administrador", useUnmergedTree = true).assertIsDisplayed()

    // No separate Notificaciones or Tema oscuro rows inside the 3-dot menu
    composeTestRule.onNodeWithTag("menu_toggle_push_notifications").assertDoesNotExist()
    composeTestRule.onNodeWithTag("menu_toggle_theme").assertDoesNotExist()

    // Tapping Administración fires callback and dismisses menu
    composeTestRule.onNodeWithTag("menu_admin_panel").performClick()
    composeTestRule.waitForIdle()
    assertTrue(openedAdmin)
    composeTestRule.onNodeWithTag("home_more_menu").assertDoesNotExist()

    // Switch to non-admin & inactive PIN -> only 3 rows, no Administración, no lock icon
    composeTestRule.runOnUiThread {
      isAdminState.value = false
      switchPinActiveState.value = false
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_profile_options").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_admin_panel").assertDoesNotExist()
    composeTestRule.onNodeWithTag("menu_switch_profile_lock", useUnmergedTree = true).assertDoesNotExist()

    // Tapping Cambiar de perfil and Ajustes trigger their callbacks
    composeTestRule.onNodeWithTag("menu_switch_profile").performClick()
    composeTestRule.waitForIdle()
    assertTrue(switched)

    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_settings").performClick()
    composeTestRule.waitForIdle()
    assertTrue(openedSettings)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `my profile screen adapts cleanly to dark theme without losing controls or save flow`() {
    val member = sampleMember(id = "m_dark", name = "José Manuel Martínez", isAdmin = true)
    var savedNickname = ""
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.screens.MyProfileScreen(
          member = member,
          onUpdateProfile = { nick, _, _, _, _, _, _ -> savedNickname = nick },
          onDismiss = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_options_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Mi perfil").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_admin_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_online_switch").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_save_status_button").assertIsNotEnabled()

    composeTestRule.onNodeWithTag("profile_status_chip_En casa").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_save_status_button").assertIsEnabled().performClick()
    assertEquals("José Manuel Martínez", savedNickname)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `global snackbar host displays confirmation immediately on AdminPanelScreen`() {
    val snackbarMessageState = androidx.compose.runtime.mutableStateOf<String?>(null)
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        val hostState = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
        androidx.compose.runtime.LaunchedEffect(snackbarMessageState.value) {
          val msg = snackbarMessageState.value ?: return@LaunchedEffect
          hostState.showSnackbar(msg)
        }
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
          com.example.ui.screens.AdminPanelScreen(
            members = listOf(sampleMember(id = "m_admin", name = "José Manuel", isAdmin = true)),
            chats = emptyList(),
            currentMemberId = "m_admin",
            familyName = "Mi Familia",
            inviteCode = "NIDO01",
            currentMasterPin = "1234",
            currentSwitchPin = "2580",
            currentUpdateRepo = "",
            onBack = {},
            onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
            onDeleteMember = {},
            onSaveGroup = { _, _, _, _, _ -> },
            onDeleteGroup = {},
            onUpdateMasterPin = { snackbarMessageState.value = "Contraseña actualizada en este dispositivo" },
            onUpdateSwitchPin = {},
            onUpdateRepoSlug = {},
            onChangeFamilySpace = {}
          )
          androidx.compose.material3.SnackbarHost(
            hostState = hostState,
            modifier = androidx.compose.ui.Modifier
              .align(androidx.compose.ui.Alignment.BottomCenter)
              .testTag("global_snackbar_host")
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.runOnUiThread {
      snackbarMessageState.value = "Contraseña actualizada en este dispositivo"
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Panel de Administración").assertIsDisplayed()
    composeTestRule.onNodeWithText("Contraseña actualizada en este dispositivo").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `whats new screen displays bundled release notes for current version offline`() {
    val bundled = BuildConfig.VERSION_RELEASE_NOTES.trim()
    assertTrue("BuildConfig.VERSION_RELEASE_NOTES should not be blank for current version", bundled.isNotBlank())
    val firstBullet = bundled.lines()
      .map { it.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() }
      .firstOrNull { it.isNotBlank() }
      .orEmpty()
    assertTrue("Bundled notes should contain at least one non-empty bullet", firstBullet.isNotBlank())
    assertFalse("Bundled notes should not contain raw unicode escape sequences", bundled.contains("\\u"))

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.screens.WhatsNewScreen(
          installedVersionName = BuildConfig.VERSION_NAME,
          versionReleaseNotes = bundled,
          isDarkTheme = true,
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("whats_new_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Versión ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("whats_new_empty_text").assertDoesNotExist()
    composeTestRule.onNodeWithText(firstBullet).assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `magic pill check updates button switches to Buscando with white spinner and disables while checking`() {
    val updateState = androidx.compose.runtime.mutableStateOf<AppUpdateUiState>(
      AppUpdateUiState.UpToDate(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    )
    var clicks = 0

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.screens.AppUpdatesScreen(
          isAdmin = false,
          isDarkTheme = true,
          currentRepoSlug = "privado-owner/FamiChat-Privado",
          updateState = updateState.value,
          lastCheckedAtMs = System.currentTimeMillis(),
          onCheckForUpdate = {
            clicks++
            updateState.value = AppUpdateUiState.Checking
          },
          onDownloadUpdate = {},
          onCancelDownload = {},
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("updates_check_button").assertIsDisplayed().assertIsEnabled()
    composeTestRule.onNodeWithText("Buscar actualizaciones").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_checking_indicator").assertDoesNotExist()

    composeTestRule.onNodeWithTag("updates_check_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, clicks)
    composeTestRule.onNodeWithTag("updates_dialog_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("updates_check_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("updates_state_checking").assertIsDisplayed()
    composeTestRule.onNodeWithText("Buscando actualizaciones…", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_checking_indicator", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_checking_progress_bar").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `realtime background service defaults to false and notifications screen toggles it cleanly`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)
    assertFalse("Persistent FamiChat activo service should be OFF by default when server push is active", prefs.realtimeBackgroundServiceEnabledFlow.first())
    prefs.setRealtimeBackgroundServiceEnabled(true)
    assertTrue(prefs.realtimeBackgroundServiceEnabledFlow.first())
    prefs.setRealtimeBackgroundServiceEnabled(false)
    assertFalse(prefs.realtimeBackgroundServiceEnabledFlow.first())

    val realtimeEnabled = androidx.compose.runtime.mutableStateOf(false)
    composeTestRule.setContent {
      NotificationSettingsScreen(
        notificationsEnabled = true,
        realtimeBackgroundEnabled = realtimeEnabled.value,
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleNotifications = {},
        onToggleRealtimeBackground = { realtimeEnabled.value = it },
        onSendTestNotification = {},
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Conexión permanente (sin Google)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_realtime_bg_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(realtimeEnabled.value)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `app updates screen hides whats included card when release notes are empty handles version history and postpones for 24h`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)

    val emptyRelease = com.example.util.AppReleaseInfo(
      tagName = "v2.9.1",
      versionName = "2.9.1",
      versionCode = BuildConfig.VERSION_CODE + 1,
      releaseNotes = "",
      downloadUrl = "https://github.com/owner/repo/releases/download/v2.9.1/FamiChat.apk",
      releasePageUrl = "https://github.com/owner/repo/releases/tag/v2.9.1"
    )
    val updateState = androidx.compose.runtime.mutableStateOf<AppUpdateUiState>(
      AppUpdateUiState.UpdateAvailable(
        installedVersionName = BuildConfig.VERSION_NAME,
        installedVersionCode = BuildConfig.VERSION_CODE,
        release = emptyRelease
      )
    )
    val historyState = androidx.compose.runtime.mutableStateOf<com.example.util.VersionHistoryUiState>(
      com.example.util.VersionHistoryUiState.Idle
    )
    var historyRequested = 0
    var postponeClicks = 0

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(
        darkTheme = true,
        fontScaleMultiplier = com.example.data.local.AppFontScale.LARGE.multiplier
      ) {
        com.example.ui.screens.AppUpdatesScreen(
          isAdmin = false,
          isDarkTheme = true,
          currentRepoSlug = "owner/repo",
          updateState = updateState.value,
          lastCheckedAtMs = System.currentTimeMillis(),
          versionHistoryState = historyState.value,
          onCheckForUpdate = {},
          onDownloadUpdate = {},
          onCancelDownload = {},
          onLoadVersionHistory = { historyRequested++ },
          onPostponeUpdate = { postponeClicks++ },
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Red dot is visible next to Buscar actualizaciones; tap to open UpdateAvailable dialog
    composeTestRule.onNodeWithTag("updates_row_new_badge_dot", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_check_button").performClick()
    composeTestRule.waitForIdle()

    // Empty release notes -> NO "Qué incluye" section shown (works cleanly with LARGE font scale)
    composeTestRule.onNodeWithText("Hay una versión nueva").assertIsDisplayed()
    composeTestRule.onNodeWithText("Versión 2.9.1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_whats_included_card").assertDoesNotExist()
    assertEquals(0, composeTestRule.onAllNodesWithText("Qué incluye").fetchSemanticsNodes().size)

    // Tap "Más tarde" -> invokes postpone callback, closes dialog, and keeps red dot on Pantalla 1
    composeTestRule.onNodeWithTag("updates_later_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, postponeClicks)
    composeTestRule.onNodeWithTag("updates_dialog_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("updates_row_new_badge_dot", useUnmergedTree = true).assertIsDisplayed()

    val snoozedUntil = System.currentTimeMillis() + com.example.util.AppUpdateChecker.DAILY_CHECK_INTERVAL_MS
    prefs.setUpdateSnoozedUntil(snoozedUntil)
    assertTrue(com.example.util.AppUpdateChecker.isUpdatePromptSnoozed(prefs.updateSnoozedUntilFlow.first()))

    val history = listOf(
      com.example.util.VersionHistoryEntry("2.8.33", listOf("Ahorro de batería", "Sin duplicados")),
      com.example.util.VersionHistoryEntry("2.8.32", emptyList())
    )
    val encoded = com.example.util.AppUpdateChecker.encodeVersionHistoryJson(history)
    prefs.setCachedVersionHistoryJson(encoded)
    assertEquals(history, com.example.util.AppUpdateChecker.decodeVersionHistoryJson(prefs.getCachedVersionHistoryJson()))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `boot display prefs mirror and local startup timeline display in admin diagnostics only`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)

    kotlinx.coroutines.runBlocking {
      // 1. Saving theme & fontScale mirrors immediately into SharedPreferences for synchronous pre-frame read
      prefs.setThemeMode(com.example.data.local.AppThemeMode.DARK)
      prefs.setFontScale(com.example.data.local.AppFontScale.LARGE)
    }
    val fastBoot = prefs.readBootDisplayPrefsSync()
    assertTrue(fastBoot.fromFastCache)
    assertEquals(com.example.data.local.AppThemeMode.DARK, fastBoot.themeMode)
    assertEquals(com.example.data.local.AppFontScale.LARGE, fastBoot.fontScale)

    // 2. Clearing SharedPreferences mirror falls back once to DataStore and backfills the mirror
    context.getSharedPreferences("famichat_boot_display_prefs", Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
    val fallbackBoot = prefs.readBootDisplayPrefsSync()
    assertFalse(fallbackBoot.fromFastCache)
    assertEquals(com.example.data.local.AppThemeMode.DARK, fallbackBoot.themeMode)
    assertEquals(com.example.data.local.AppFontScale.LARGE, fallbackBoot.fontScale)
    assertTrue(prefs.readBootDisplayPrefsSync().fromFastCache)

    // 3. StartupTimelineTracker records onCreate counts, ViewModel counts, UID change, and all startup events locally
    com.example.util.StartupTimelineTracker.resetForTest(context)
    com.example.util.StartupTimelineTracker.recordOnCreate(context, hasSavedInstanceState = false)
    com.example.util.StartupTimelineTracker.recordThemeApplied(context, "Oscuro", "Grande", fromFastCache = true)
    com.example.util.StartupTimelineTracker.recordFirebaseSessionReady(context, "uid_alpha_001", alreadySignedIn = true)
    com.example.util.StartupTimelineTracker.recordViewModelCreated(context, "uid_alpha_001")
    com.example.util.StartupTimelineTracker.recordSessionRestored(context, hasActiveProfile = true)
    com.example.util.StartupTimelineTracker.recordFirstScreenVisible(context, "Chats")

    val cleanSnap = com.example.util.StartupTimelineTracker.readSnapshot(context)
    assertEquals(1, cleanSnap.onCreateCount)
    assertEquals(1, cleanSnap.viewModelCreateCount)
    assertFalse(cleanSnap.uidChanged)
    assertEquals(6, cleanSnap.events.size)

    // Simulate a second onCreate & ViewModel creation with a different UID
    com.example.util.StartupTimelineTracker.recordOnCreate(context, hasSavedInstanceState = true)
    com.example.util.StartupTimelineTracker.recordViewModelCreated(context, "uid_beta_999")
    val recreatedSnap = com.example.util.StartupTimelineTracker.readSnapshot(context)
    assertEquals(2, recreatedSnap.onCreateCount)
    assertEquals(2, recreatedSnap.viewModelCreateCount)
    assertTrue(recreatedSnap.uidChanged)

    // 4. AdminDiagnosticsScreen displays the startup timeline card for admin
    composeTestRule.setContent {
      AdminDiagnosticsScreen(
        isAdmin = true,
        familyId = "fam_123",
        memberName = "José Manuel Martínez",
        notificationsEnabled = true,
        fcmToken = "fcm_tok",
        turnUrl = "turn:openrelay.metered.ca:80",
        turnUsername = "openrelayproject",
        turnCredential = "openrelayproject",
        snackbarMessage = null,
        onClearSnackbar = {},
        onSendTestNotification = {},
        onSaveTurnConfig = { _, _, _ -> },
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("diagnostics_startup_timeline_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Línea de tiempo del último arranque").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("onCreate (#1)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Primera pantalla visible").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("copy_startup_timeline_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `boot session mirror restores active profile synchronously and stays in sync on logout and backfill`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)
    val members = listOf(
      FamilyMemberEntity(
        id = "m_admin",
        name = "José Manuel Martínez",
        roleLabel = "Papá",
        isAdmin = true,
        avatarColorHex = "#1A73E8",
        avatarEmoji = "👨🏻"
      ),
      FamilyMemberEntity(
        id = "m_mom",
        name = "Mamá",
        roleLabel = "Mamá",
        isAdmin = false,
        avatarColorHex = "#34A853",
        avatarEmoji = "👩🏻"
      )
    )

    // 1. Fresh device with empty DataStore & empty mirror returns empty snapshot and marks mirror initialized
    kotlinx.coroutines.runBlocking {
      prefs.setActiveFamilyId(null)
      prefs.setActiveMemberId(null)
      prefs.clearCachedFamilyMembers()
    }
    context.getSharedPreferences("famichat_boot_session_prefs", Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
    val emptySnap = prefs.readInitialSessionSnapshotSync()
    assertTrue(emptySnap != null)
    assertEquals(null, emptySnap?.activeMemberId)

    // 2. Saving selected session populates the synchronous mirror immediately
    kotlinx.coroutines.runBlocking {
      prefs.saveSelectedSession("fam_fast_01", "m_admin", members)
    }
    val fastSnap = prefs.readInitialSessionSnapshotSync()
    assertTrue(fastSnap != null)
    assertEquals("fam_fast_01", fastSnap!!.activeFamilyId)
    assertEquals("m_admin", fastSnap.activeMemberId)
    assertEquals("fam_fast_01", fastSnap.cachedFamilyId)
    assertEquals(2, fastSnap.cachedMembers.size)

    // 3. Clearing mirror (simulating first open after update) falls back once to DataStore synchronously
    // and backfills the mirror immediately so no second loading screen flashes
    context.getSharedPreferences("famichat_boot_session_prefs", Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
    val upgradedSnap = prefs.readInitialSessionSnapshotSync()
    assertEquals("fam_fast_01", upgradedSnap?.activeFamilyId)
    assertEquals("m_admin", upgradedSnap?.activeMemberId)
    assertEquals(2, upgradedSnap?.cachedMembers?.size)
    // Mirror is now initialized for instant subsequent reads
    assertTrue(
      context.getSharedPreferences("famichat_boot_session_prefs", Context.MODE_PRIVATE)
        .getBoolean("initialized", false)
    )

    // 4. Logging out to selector clears activeMemberId in mirror while keeping family & cached members
    kotlinx.coroutines.runBlocking {
      prefs.setActiveMemberId(null)
    }
    val selectorSnap = prefs.readInitialSessionSnapshotSync()
    assertEquals("fam_fast_01", selectorSnap?.activeFamilyId)
    assertEquals(null, selectorSnap?.activeMemberId)
    assertEquals(2, selectorSnap?.cachedMembers?.size)

    // 5. Clearing cached members removes cached members from mirror
    kotlinx.coroutines.runBlocking {
      prefs.clearCachedFamilyMembers()
    }
    val clearedSnap = prefs.readInitialSessionSnapshotSync()
    assertTrue(clearedSnap?.cachedMembers.orEmpty().isEmpty())
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `contact info screen adapts cleanly when dark theme is applied`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val contact = sampleMember(id = "m_mom", name = "Tila del Carmen").copy(
      bioText = "Siempre aquí",
      isOnline = true,
      lastSeenText = "En casa",
      liveStatusAt = System.currentTimeMillis()
    )
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_tila",
        type = com.example.data.model.ChatType.DIRECT,
        title = contact.name,
        avatarColorHex = contact.avatarColorHex,
        avatarEmoji = contact.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${contact.id}\"]"
      ),
      displayTitle = contact.name,
      displayEmoji = contact.avatarEmoji,
      displayColorHex = contact.avatarColorHex,
      partnerBioText = contact.bioText,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Hola",
      lastMessageTime = "10:00",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, contact),
      rightStatusText = "En línea"
    )

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.screens.ContactInfoScreen(
          chatUi = chatUi,
          activeMember = me,
          allMembers = listOf(me, contact),
          visibleMessages = emptyList(),
          calls = emptyList(),
          selectedWallpaperKey = "default",
          selectedNotificationToneUri = "",
          isContactBlocked = false,
          onSelectWallpaper = {},
          onSelectNotificationTone = {},
          onTogglePinChat = {},
          onToggleMuteChat = {},
          onStartCall = {},
          onSearchInChat = {},
          onOpenImage = {},
          onOpenDocument = {},
          onRequestClearChat = {},
          onRequestToggleBlockContact = {},
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_info_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tila del Carmen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_info_status_pill").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status composer opens on text tab preserves text across tabs asks discard only with content and respects photo video gallery`() {
    var closedCount = 0
    val publishCalls = mutableListOf<com.example.ui.viewmodel.StatusPublishRequest>()

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusComposerScreen(
          publishState = com.example.ui.viewmodel.StatusPublishUiState.Idle,
          onPublish = { publishCalls.add(it) },
          onCancelPublish = {},
          onDismissPublishError = {},
          onClose = { closedCount++ }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Starts on unified Text Studio with tap prompt, 4 right tools, audience pill, disabled Send button
    composeTestRule.onNodeWithTag("status_composer_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_media_studio").assertIsDisplayed()
    composeTestRule.onNodeWithText("Se borra en 24 horas").assertDoesNotExist()
    composeTestRule.onNodeWithText("Toca para escribir…").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_sticker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_music_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_draw").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_audience_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsNotEnabled()

    // Empty close button closes immediately without discard confirmation
    composeTestRule.onNodeWithTag("status_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, closedCount)
    composeTestRule.onNodeWithTag("status_discard_dialog").assertDoesNotExist()

    // Select a different color, enter text in compact bottom comment pill, and verify enabled Send button
    composeTestRule.onNodeWithTag("status_color_option_1").performClick()
    composeTestRule.onNodeWithTag("status_text_input").performTextInput("Hoy cenamos en casa")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsEnabled()

    // Also open Text tool in Text Studio to add a styled canvas layer
    composeTestRule.onNodeWithTag("studio_tool_text").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tool_text_input").performTextInput("Familia")
    composeTestRule.onNodeWithTag("tool_text_done").performClick()
    composeTestRule.waitForIdle()

    // Switch to Foto and Video galleries and verify titles/tiles, then return to Texto with preserved state
    composeTestRule.onNodeWithTag("status_tab_photo").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Recientes").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_take_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_pick_gallery_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("status_tab_video").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Videos").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_record_video_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_pick_video_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("status_tab_text").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Hoy cenamos en casa").assertIsDisplayed()

    // Closing with content shows unified discard confirmation; Keep Editing keeps state, Discard closes
    composeTestRule.onNodeWithTag("status_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_discard_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("¿Descartar el momento?").assertIsDisplayed()
    composeTestRule.onNodeWithText("Se perderán los cambios sin publicar.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_discard_keep_editing").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_discard_dialog").assertDoesNotExist()

    // Publish invokes callback with entered text, chosen color (#1A5FD4), and overlayBundle
    composeTestRule.onNodeWithTag("publish_status_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, publishCalls.size)
    assertEquals("Hoy cenamos en casa", publishCalls.first().text)
    assertEquals("#1A5FD4", publishCalls.first().backgroundHex)
    assertEquals("Familia", publishCalls.first().overlayBundle?.texts?.firstOrNull()?.text)

    // Confirm Discard closes composer
    composeTestRule.onNodeWithTag("status_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_discard_confirm").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, closedCount)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status composer uploading cancel and offline retry dialogs follow theme without losing text`() {
    val publishState = androidx.compose.runtime.mutableStateOf<com.example.ui.viewmodel.StatusPublishUiState>(
      com.example.ui.viewmodel.StatusPublishUiState.Idle
    )
    var dismissErrorCalls = 0

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.components.StatusComposerScreen(
          publishState = publishState.value,
          onPublish = {},
          onCancelPublish = {},
          onDismissPublishError = { dismissErrorCalls++ },
          onClose = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Type text, then move into Publishing state -> disables Send button without clearing text
    composeTestRule.onNodeWithTag("status_text_input").performTextInput("Estado en camino")
    composeTestRule.waitForIdle()

    publishState.value = com.example.ui.viewmodel.StatusPublishUiState.Publishing(
      mode = com.example.ui.viewmodel.StatusComposerMode.TEXT,
      progress = 0.62f
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Estado en camino").assertIsDisplayed()

    // Switch to error state -> displays inline retry banner, re-enables Send button, preserves text
    publishState.value = com.example.ui.viewmodel.StatusPublishUiState.Error("Sin conexión. Tu estado no se perdió.")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("studio_publish_error_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("No se pudo publicar. Inténtalo de nuevo").assertIsDisplayed()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsEnabled()
    composeTestRule.onNodeWithText("Estado en camino").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_publish_error_banner").performClick()
    assertEquals(1, dismissErrorCalls)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status composer uses zero permission system photo picker alongside camera roll dropdown`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val cameraCacheDir = java.io.File(app.cacheDir, "camera_photos").apply { mkdirs() }
    val samplePhoto = java.io.File(cameraCacheDir, "test_status_roll.jpg").apply {
      writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
    }
    try {
      composeTestRule.setContent {
        com.example.ui.theme.FamiChatTheme(darkTheme = false) {
          com.example.ui.components.StatusComposerScreen(
            publishState = com.example.ui.viewmodel.StatusPublishUiState.Idle,
            onPublish = {},
            onCancelPublish = {},
            onDismissPublishError = {},
            onClose = {}
          )
        }
      }
      composeTestRule.waitForIdle()

      // Photo tab immediately offers Cámara + Galería (PickVisualMedia) with zero storage permissions
      composeTestRule.onNodeWithTag("status_tab_photo").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("status_take_photo_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("status_pick_gallery_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("status_request_gallery_permission_button").assertDoesNotExist()

      composeTestRule.onNodeWithTag("status_gallery_title_recents").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("status_album_dropdown").assertIsDisplayed()
      composeTestRule.onNodeWithText("Selector del sistema").assertIsDisplayed()
    } finally {
      samplePhoto.delete()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status composer video tab uses system video picker and record button without storage permissions`() {
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusComposerScreen(
          publishState = com.example.ui.viewmodel.StatusPublishUiState.Idle,
          onPublish = {},
          onCancelPublish = {},
          onDismissPublishError = {},
          onClose = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_tab_video").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_record_video_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_pick_video_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_request_gallery_permission_button").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status composer music picker searches toggles favorites attaches track to publish and removes it`() {
    val sampleTracks = listOf(
      com.example.util.StatusMusicTrack(
        trackId = "t1",
        title = "Desde Que Te Tengo",
        artist = "Carín León",
        previewUrl = "https://example.com/1.m4a"
      ),
      com.example.util.StatusMusicTrack(
        trackId = "t2",
        title = "BbY WOW",
        artist = "KAROL G",
        previewUrl = "https://example.com/2.m4a"
      )
    )
    val publishCalls = mutableListOf<com.example.ui.viewmodel.StatusPublishRequest>()
    val toggledFavs = mutableListOf<com.example.util.StatusMusicTrack>()

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusComposerScreen(
          publishState = com.example.ui.viewmodel.StatusPublishUiState.Idle,
          onPublish = { publishCalls.add(it) },
          onCancelPublish = {},
          onDismissPublishError = {},
          onClose = {},
          favoriteMusicTracks = emptyList(),
          onToggleFavoriteMusicTrack = { toggledFavs.add(it) },
          musicSearchCatalog = { Result.success(sampleTracks) }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open music picker bottom sheet from Text composer
    composeTestRule.onNodeWithTag("status_music_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_music_picker_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Buscar canciones").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_category_suggestions").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_category_favorites").assertIsDisplayed()
    composeTestRule.onNodeWithText("Desde Que Te Tengo").assertIsDisplayed()

    // Toggle favorite star and select track
    composeTestRule.onNodeWithTag("music_favorite_t1").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, toggledFavs.size)
    assertEquals("t1", toggledFavs.first().trackId)

    composeTestRule.onNodeWithTag("music_select_t1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_trimmer_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_trimmer_waveform").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_trimmer_confirm").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_trimmer_play_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("music_trimmer_waveform").performTouchInput {
      click(center.copy(x = right * 0.88f))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_trimmer_confirm").performClick()
    composeTestRule.waitForIdle()

    // Pill is shown and publish request includes selected musicTrack
    composeTestRule.onNodeWithTag("status_selected_music_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("Desde Que Te Tengo · Carín León").assertIsDisplayed()

    composeTestRule.onNodeWithTag("status_text_input").performTextInput("Buenos días familia")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_status_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, publishCalls.size)
    assertEquals("t1", publishCalls.first().musicTrack?.trackId)
    assertEquals("Desde Que Te Tengo", publishCalls.first().musicTrack?.title)
    assertTrue((publishCalls.first().musicTrack?.trimStartSec ?: 0) > 0)

    // Remove attached music pill
    composeTestRule.onNodeWithTag("status_music_remove_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_selected_music_pill").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status viewer displays attached music attribution pill and mute toggle`() {
    val member = com.example.data.model.FamilyMemberEntity(
      id = "m_mama",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👩🏽"
    )
    val track = com.example.util.StatusMusicTrack(
      trackId = "t_view",
      title = "Las Mañanitas",
      artist = "Mariachi Vargas",
      previewUrl = "https://example.com/mananitas.m4a"
    )
    val now = System.currentTimeMillis()
    val status = com.example.data.model.FamilyStatusEntity(
      id = "st_music_1",
      memberId = "m_mama",
      text = "¡Feliz cumpleaños!",
      mediaType = "TEXT",
      backgroundHex = "#0E7C66",
      createdAt = now,
      expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS,
      musicTrack = track
    )
    val group = com.example.ui.components.MemberStatusGroup(
      member = member,
      items = listOf(status),
      hasUnviewed = false
    )

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusViewerDialog(
          group = group,
          activeMemberId = "m_otro",
          allMembers = listOf(member),
          onMarkViewed = {},
          onDeleteStatus = {},
          onReplyStatus = { _, _ -> },
          onDismiss = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_viewer_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_viewer_music_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_viewer_music_waves", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertWidthIsEqualTo(13.dp)
      .assertHeightIsEqualTo(13.dp)
    composeTestRule.onNodeWithText("Las Mañanitas · Mariachi Vargas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_viewer_mute_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("status_more_options_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_viewer_mute_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_viewer_mute_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_viewer_waveform_scrubber").assertDoesNotExist()
    composeTestRule.onNodeWithTag("status_viewer_play_pause_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("status_viewer_scrubber_track").assertDoesNotExist()
    composeTestRule.onNodeWithTag("status_viewer_time_label").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status viewers bottom sheet shows visualizations count delete and direct chat action`() {
    val me = com.example.data.model.FamilyMemberEntity(
      id = "m_me",
      name = "Yo",
      roleLabel = "Mamá",
      isAdmin = true,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👩🏽"
    )
    val papa = com.example.data.model.FamilyMemberEntity(
      id = "m_papa",
      name = "Papá",
      roleLabel = "Papá",
      isAdmin = false,
      avatarColorHex = "#0E7C66",
      avatarEmoji = "👨🏽"
    )
    val luna = com.example.data.model.FamilyMemberEntity(
      id = "m_luna",
      name = "Luna",
      roleLabel = "Hija",
      isAdmin = false,
      avatarColorHex = "#8E24AA",
      avatarEmoji = "👧🏽"
    )
    val now = System.currentTimeMillis()
    val status = com.example.data.model.FamilyStatusEntity(
      id = "st_viewers_1",
      memberId = "m_me",
      text = "Hola familia",
      mediaType = "TEXT",
      backgroundHex = "#128C7E",
      createdAt = now,
      expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS,
      viewedByMemberIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_me", "m_papa", "m_luna"))
    )
    val group = com.example.ui.components.MemberStatusGroup(
      member = me,
      items = listOf(status),
      hasUnviewed = false
    )
    val messagedIds = mutableListOf<String>()
    val deletedIds = mutableListOf<String>()

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusViewerDialog(
          group = group,
          activeMemberId = "m_me",
          allMembers = listOf(me, papa, luna),
          onMarkViewed = {},
          onDeleteStatus = { deletedIds.add(it) },
          onReplyStatus = { _, _ -> },
          onMessageViewer = { messagedIds.add(it) },
          onDismiss = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_viewers_trigger_pill").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_viewers_bottom_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Visto por 2").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 visualizaciones").assertIsDisplayed()
    composeTestRule.onNodeWithText("Papá").assertIsDisplayed()
    composeTestRule.onNodeWithText("Luna").assertIsDisplayed()

    composeTestRule.onNodeWithTag("status_viewer_message_button_m_papa").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("m_papa"), messagedIds)
    composeTestRule.onNodeWithTag("status_viewers_bottom_sheet").assertDoesNotExist()

    // Reopen and verify delete action
    composeTestRule.onNodeWithTag("status_viewers_trigger_pill").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_viewers_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("st_viewers_1"), deletedIds)
  }

  @Test
  fun `status music codec packs and unpacks without altering approved status media payloads`() {
    val track = com.example.util.StatusMusicTrack(
      trackId = "101",
      title = "Las Mañanitas",
      artist = "Mariachi Vargas",
      artworkUrl = "https://is1-ssl.mzstatic.com/image/thumb/art.jpg",
      previewUrl = "https://audio-ssl.itunes.apple.com/preview.m4a",
      durationSec = 30,
      muteOriginalVideo = true
    )

    val (textMedia, textThumb) = com.example.util.StatusMusicCodec.packStatusFields(
      mediaType = "TEXT",
      rawMediaData = null,
      rawVideoThumbnailData = null,
      musicTrack = track
    )
    assertNull(textMedia)
    assertTrue(textThumb?.startsWith("fmusic:") == true)
    val unpackedText = com.example.util.StatusMusicCodec.unpackStatusFields(textMedia, textThumb)
    assertNull(unpackedText.first)
    assertNull(unpackedText.second)
    assertEquals(track, unpackedText.third)

    val imgDataUri = "data:image/jpeg;base64,ABC123=="
    val (imgMedia, imgThumb) = com.example.util.StatusMusicCodec.packStatusFields(
      mediaType = "IMAGE",
      rawMediaData = imgDataUri,
      rawVideoThumbnailData = null,
      musicTrack = track.copy(muteOriginalVideo = false)
    )
    assertEquals(imgDataUri, imgMedia)
    val unpackedImg = com.example.util.StatusMusicCodec.unpackStatusFields(imgMedia, imgThumb)
    assertEquals(imgDataUri, unpackedImg.first)
    assertNull(unpackedImg.second)
    assertEquals("Las Mañanitas", unpackedImg.third?.title)

    val (vidMedia, vidThumb) = com.example.util.StatusMusicCodec.packStatusFields(
      mediaType = "VIDEO",
      rawMediaData = "chunked:video/mp4",
      rawVideoThumbnailData = "data:image/jpeg;base64,THUMB==",
      musicTrack = track
    )
    assertTrue(vidMedia?.startsWith("chunked:video/mp4|fmusic:") == true)
    val unpackedVid = com.example.util.StatusMusicCodec.unpackStatusFields(vidMedia, vidThumb)
    assertEquals("chunked:video/mp4", unpackedVid.first)
    assertEquals("data:image/jpeg;base64,THUMB==", unpackedVid.second)
    assertEquals(true, unpackedVid.third?.muteOriginalVideo)

    val encodedList = com.example.util.StatusMusicCodec.encodeTrackList(listOf(track))
    val decodedList = com.example.util.StatusMusicCodec.decodeTrackList(encodedList)
    assertEquals(1, decodedList.size)
    assertEquals("101", decodedList.first().trackId)
  }

  @Test
  fun `status music catalog parser normalizes https filters invalid items and deduplicates ids`() {
    val sampleJson = """
      {
        "resultCount": 4,
        "results": [
          {
            "trackId": 555,
            "trackName": "Desde Que Te Tengo",
            "artistName": "Carín León",
            "previewUrl": "http://audio-ssl.itunes.apple.com/sample1.m4a",
            "artworkUrl100": "http://is1-ssl.mzstatic.com/art1.jpg"
          },
          {
            "trackId": 555,
            "trackName": "Duplicate Track",
            "artistName": "Dup",
            "previewUrl": "https://audio-ssl.itunes.apple.com/sample1.m4a"
          },
          {
            "trackId": 777,
            "trackName": "No Preview Track",
            "artistName": "Sin Audio",
            "previewUrl": ""
          },
          {
            "trackId": 888,
            "trackName": "BbY WOW",
            "artistName": "KAROL G",
            "previewUrl": "https://audio-ssl.itunes.apple.com/sample2.m4a",
            "artworkUrl100": "https://is1-ssl.mzstatic.com/art2.jpg"
          }
        ]
      }
    """.trimIndent()

    val tracks = com.example.util.StatusMusicCatalog.parseItunesSearchJson(sampleJson)
    assertEquals(2, tracks.size)
    assertEquals("555", tracks[0].trackId)
    assertEquals("https://audio-ssl.itunes.apple.com/sample1.m4a", tracks[0].previewUrl)
    assertEquals("https://is1-ssl.mzstatic.com/art1.jpg", tracks[0].artworkUrl)
    assertEquals("888", tracks[1].trackId)
    assertEquals("KAROL G", tracks[1].artist)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status music picker back clears search focus before dismissing and search button submits cleanly`() {
    val queriedTerms = mutableListOf<String>()
    var closedComposerCount = 0
    val sampleTracks = listOf(
      com.example.util.StatusMusicTrack(
        trackId = "t_back",
        title = "Desde Que Te Tengo",
        artist = "Carín León",
        previewUrl = "https://example.com/1.m4a"
      )
    )

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.components.StatusComposerScreen(
          publishState = com.example.ui.viewmodel.StatusPublishUiState.Idle,
          onPublish = {},
          onCancelPublish = {},
          onDismissPublishError = {},
          onClose = { closedComposerCount++ },
          musicSearchCatalog = { term ->
            queriedTerms.add(term)
            Result.success(sampleTracks)
          }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open music picker
    composeTestRule.onNodeWithTag("status_music_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_picker_sheet").assertIsDisplayed()

    // Focus search input and type query
    composeTestRule.onNodeWithTag("status_music_search_input").performClick()
    composeTestRule.onNodeWithTag("status_music_search_input").performTextInput("carin")
    composeTestRule.waitForIdle()

    // First Back press clears search focus without closing the music picker or the status composer
    composeTestRule.runOnIdle {
      composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_picker_sheet").assertIsDisplayed()
    assertEquals(0, closedComposerCount)

    // Focus again, tap magnifying glass search button -> triggers immediate search & stays in picker
    composeTestRule.onNodeWithTag("status_music_search_input").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_search_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(queriedTerms.contains("carin"))
    composeTestRule.onNodeWithTag("status_music_picker_sheet").assertIsDisplayed()

    // Second Back press (when search is no longer focused) dismisses only the music picker
    composeTestRule.runOnIdle {
      composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_picker_sheet").assertDoesNotExist()
    composeTestRule.onNodeWithTag("status_composer_screen").assertIsDisplayed()
    assertEquals(0, closedComposerCount)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status media studio supports text stickers 30s music trimmer draw mentions audience picker and send error`() {
    val members = listOf(
      com.example.data.model.FamilyMemberEntity(
        id = "m_mama",
        name = "Mamá",
        roleLabel = "Mamá",
        isAdmin = true,
        avatarColorHex = "#1A73E8",
        avatarEmoji = "👩"
      ),
      com.example.data.model.FamilyMemberEntity(
        id = "m_papa",
        name = "Papá",
        roleLabel = "Papá",
        isAdmin = false,
        avatarColorHex = "#0E7C66",
        avatarEmoji = "👨"
      ),
      com.example.data.model.FamilyMemberEntity(
        id = "m_luna",
        name = "Luna",
        roleLabel = "Hija",
        isAdmin = false,
        avatarColorHex = "#6B4FD8",
        avatarEmoji = "👧"
      )
    )
    val sampleTracks = listOf(
      com.example.util.StatusMusicTrack(
        trackId = "t_trim",
        title = "Cielito Lindo",
        artist = "Mariachi",
        previewUrl = "https://example.com/cielito.m4a",
        durationSec = 45
      )
    )
    val initialDraft = com.example.util.StatusStudioDraftItem(
      id = "draft_photo_1",
      uri = android.net.Uri.parse("content://media/external/images/media/42"),
      isVideo = false
    )
    val activeDraftState = androidx.compose.runtime.mutableStateOf(initialDraft)
    val publishState = androidx.compose.runtime.mutableStateOf<com.example.ui.viewmodel.StatusPublishUiState>(
      com.example.ui.viewmodel.StatusPublishUiState.Idle
    )
    var publishClicked = 0
    var errorDismissed = 0

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.components.StatusMediaStudioScreen(
          drafts = listOf(activeDraftState.value),
          activeIndex = 0,
          activeDraft = activeDraftState.value,
          publishState = publishState.value,
          allMembers = members,
          activeMemberId = "m_mama",
          favoriteMusicTracks = emptyList(),
          onToggleFavoriteMusicTrack = {},
          musicSearchCatalog = { Result.success(sampleTracks) },
          onSelectDraftIndex = {},
          onRemoveDraftAt = {},
          onUpdateActiveDraft = { transform ->
            activeDraftState.value = transform(activeDraftState.value)
          },
          onRequestAddMedia = { _, _ -> },
          onRequestClose = {},
          onDismissPublishError = { errorDismissed++ },
          onPublishDrafts = { publishClicked++ }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Structure: Close button, 4 right tool buttons (Texto, Sticker, Música, Dibujo), bottom two rows, NO top "Publicar" button
    composeTestRule.onNodeWithTag("status_close_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_sticker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("status_music_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_tool_draw").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_audience_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("Momentos (Familia)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Publicar").assertDoesNotExist() // Only icon Send button has contentDescription "Publicar"

    // 1. Texto tool: opens toolbar + Listo, hides bottom bar, saves text on Listo
    composeTestRule.onNodeWithTag("studio_tool_text").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("studio_text_tool_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_audience_pill").assertDoesNotExist()
    composeTestRule.onNodeWithTag("tool_text_input").performTextInput("Fiesta")
    composeTestRule.onNodeWithTag("tool_text_bg_btn").performClick()
    composeTestRule.onNodeWithTag("tool_text_done").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, activeDraftState.value.overlays.texts.size)
    assertEquals("Fiesta", activeDraftState.value.overlays.texts.first().text)

    // 2. Sticker tool: Emojis search + Útiles tab -> Familia badge
    composeTestRule.onNodeWithTag("studio_tool_sticker").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_sticker_picker_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sticker_tab_useful").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sticker_useful_family").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, activeDraftState.value.overlays.stickers.size)
    assertEquals("Familia", activeDraftState.value.overlays.stickers.first().value)

    // 3. Música tool -> Catalog -> 30s Trimmer -> top tag with X to remove
    composeTestRule.onNodeWithTag("status_music_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_select_t_trim").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_music_trimmer_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_trimmer_confirm").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_selected_music_pill").assertIsDisplayed()

    // 4. Dibujo tool opens & closes on Listo
    composeTestRule.onNodeWithTag("studio_tool_draw").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tool_draw_eraser").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_draw_clear").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_draw_done").performClick()
    composeTestRule.waitForIdle()

    // 5. Row 1 comment & @ mention popup
    composeTestRule.onNodeWithTag("studio_mention_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("studio_mention_popup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_mention_member_m_papa").performClick()
    composeTestRule.waitForIdle()
    assertTrue(activeDraftState.value.caption.contains("@Papá"))

    // 6. Row 2 Audience picker ("Personas concretas")
    composeTestRule.onNodeWithTag("studio_audience_pill").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_audience_picker_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audience_option_specific").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audience_member_row_m_luna").performClick() // Uncheck Luna, leaving only Papá
    composeTestRule.onNodeWithTag("audience_apply_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("m_papa"), activeDraftState.value.overlays.audienceMemberIds)
    composeTestRule.onNodeWithText("Momentos (1 pers.)").assertIsDisplayed()

    // 7. Send button -> Publishing disables button -> Error shows exact retry message and re-enables button
    composeTestRule.onNodeWithTag("publish_status_button").assertIsEnabled()
    composeTestRule.onNodeWithTag("publish_status_button").performClick()
    assertEquals(1, publishClicked)

    publishState.value = com.example.ui.viewmodel.StatusPublishUiState.Publishing(
      mode = com.example.ui.viewmodel.StatusComposerMode.PHOTO,
      progress = 0.5f
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsNotEnabled()

    publishState.value = com.example.ui.viewmodel.StatusPublishUiState.Error("network")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("No se pudo publicar. Inténtalo de nuevo").assertIsDisplayed()
    composeTestRule.onNodeWithTag("publish_status_button").assertIsEnabled()
  }

  @Test
  fun `status editor codec packs and unpacks overlays trim info and enforces member visibility`() {
    val bundle = com.example.util.StatusOverlayBundle(
      texts = listOf(
        com.example.util.StatusTextOverlay(
          id = "t1",
          text = "Hola familia",
          xNorm = 0.45f,
          yNorm = 0.55f,
          scale = 1.3f,
          rotationDeg = 12f,
          colorArgb = 0xFFEF4444L,
          style = com.example.util.StatusTextStyle.MONOSPACE,
          align = com.example.util.StatusTextAlign.LEFT,
          hasBackground = true,
          zOrder = 3
        )
      ),
      stickers = listOf(
        com.example.util.StatusStickerOverlay(
          id = "s1",
          kind = com.example.util.StatusStickerKind.FAMILY_BADGE,
          value = "Familia",
          xNorm = 0.5f,
          yNorm = 0.3f,
          scale = 1.1f,
          rotationDeg = -5f,
          zOrder = 4
        )
      ),
      strokes = listOf(
        com.example.util.StatusDrawingStroke(
          id = "d1",
          points = listOf(
            com.example.util.StatusDrawingPoint(0.1f, 0.2f),
            com.example.util.StatusDrawingPoint(0.5f, 0.6f)
          ),
          colorArgb = 0xFF3B82F6L,
          strokeWidthNorm = 0.02f,
          isEraser = false
        )
      ),
      audienceMemberIds = listOf("m_papa", "m_hija")
    )

    val track = com.example.util.StatusMusicTrack(
      trackId = "trk_1",
      title = "Amor",
      artist = "Artista",
      previewUrl = "https://example.com/audio.m4a",
      durationSec = 45,
      trimStartSec = 8,
      trimDurationSec = 24,
      muteOriginalVideo = true
    )

    val (packedMedia, packedThumb) = com.example.util.StatusMusicCodec.packFullStatusFields(
      mediaType = "VIDEO",
      rawMediaData = "chunked:vid_123",
      rawVideoThumbnailData = "thumb_b64",
      musicTrack = track,
      overlayBundle = bundle
    )

    val unpacked = com.example.util.StatusMusicCodec.unpackFullStatusFields(packedMedia, packedThumb)
    assertEquals("chunked:vid_123", unpacked.mediaData)
    assertEquals("thumb_b64", unpacked.videoThumbnailData)
    assertEquals("trk_1", unpacked.musicTrack?.trackId)
    assertEquals(8, unpacked.musicTrack?.trimStartSec)
    assertEquals(24, unpacked.musicTrack?.trimDurationSec)
    assertEquals(true, unpacked.musicTrack?.muteOriginalVideo)
    assertEquals("Hola familia", unpacked.overlayBundle?.texts?.firstOrNull()?.text)
    assertEquals(com.example.util.StatusStickerKind.FAMILY_BADGE, unpacked.overlayBundle?.stickers?.firstOrNull()?.kind)
    assertEquals(2, unpacked.overlayBundle?.strokes?.firstOrNull()?.points?.size)
    assertEquals(listOf("m_papa", "m_hija"), unpacked.overlayBundle?.audienceMemberIds)

    val restrictedStatus = com.example.data.model.FamilyStatusEntity(
      id = "st_priv",
      memberId = "m_mama",
      text = "Solo para algunos",
      mediaType = "VIDEO",
      createdAt = 1000L,
      expiresAt = 999999999L,
      visibleToMemberIds = listOf("m_papa")
    )
    assertTrue(com.example.util.StatusEditorCodec.isStatusVisibleToMember(restrictedStatus, "m_mama"))
    assertTrue(com.example.util.StatusEditorCodec.isStatusVisibleToMember(restrictedStatus, "m_papa"))
    assertFalse(com.example.util.StatusEditorCodec.isStatusVisibleToMember(restrictedStatus, "m_hijo"))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status music picker resets scroll to top after scrolling down and performing a search`() {
    val initialTracks = (1..20).map { idx ->
      com.example.util.StatusMusicTrack(
        trackId = "init_$idx",
        title = "Cancion Inicial $idx",
        artist = "Artista $idx",
        previewUrl = "https://example.com/init_$idx.m4a"
      )
    }
    val searchedTracks = (1..20).map { idx ->
      com.example.util.StatusMusicTrack(
        trackId = "found_$idx",
        title = "Resultado Buscado $idx",
        artist = "Band $idx",
        previewUrl = "https://example.com/found_$idx.m4a"
      )
    }

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.components.StatusMusicPickerSheet(
          selectedTrack = null,
          favoriteTracks = emptyList(),
          onToggleFavorite = {},
          onSelectTrack = {},
          onDismiss = {},
          searchCatalog = { q ->
            if (q.equals("amor", ignoreCase = true)) Result.success(searchedTracks)
            else Result.success(initialTracks)
          }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll down to bottom item
    composeTestRule.onNodeWithTag("status_music_results_list").performScrollToIndex(16)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Cancion Inicial 20").assertIsDisplayed()

    // Now search for "amor" and submit search -> scroll must return to item 1 (Resultado Buscado 1)
    composeTestRule.onNodeWithTag("status_music_search_input").performClick()
    composeTestRule.onNodeWithTag("status_music_search_input").performTextInput("amor")
    composeTestRule.onNodeWithTag("status_music_search_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Resultado Buscado 1").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `status viewer renders overlay stickers and styled texts for TEXT statuses`() {
    val member = com.example.data.model.FamilyMemberEntity(
      id = "m_mama",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = true,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👩"
    )
    val now = System.currentTimeMillis()
    val bundle = com.example.util.StatusOverlayBundle(
      texts = listOf(
        com.example.util.StatusTextOverlay(
          id = "txt_1",
          text = "Feliz viernes",
          xNorm = 0.5f,
          yNorm = 0.45f,
          colorArgb = 0xFFFFFFFFL,
          style = com.example.util.StatusTextStyle.BOLD
        )
      ),
      stickers = listOf(
        com.example.util.StatusStickerOverlay(
          id = "stk_1",
          kind = com.example.util.StatusStickerKind.FAMILY_BADGE,
          value = "Familia",
          xNorm = 0.5f,
          yNorm = 0.62f
        )
      )
    )
    val status = com.example.data.model.FamilyStatusEntity(
      id = "st_text_overlay",
      memberId = "m_mama",
      text = "Con cariño",
      mediaUri = null,
      mediaType = "TEXT",
      backgroundHex = "#1A5FD4",
      createdAt = now,
      expiresAt = now + 86_400_000L,
      overlayBundle = bundle
    )

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.components.StatusViewerDialog(
          group = com.example.ui.components.MemberStatusGroup(
            member = member,
            items = listOf(status),
            hasUnviewed = false
          ),
          activeMemberId = "m_papa",
          allMembers = listOf(member),
          onMarkViewed = {},
          onDeleteStatus = {},
          onReplyStatus = { _, _ -> },
          onDismiss = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("status_viewer_text_overlays").assertIsDisplayed()
    composeTestRule.onNodeWithText("Feliz viernes").assertIsDisplayed()
    composeTestRule.onNodeWithText("👨‍👩‍👧‍👦 Familia").assertIsDisplayed()
    composeTestRule.onNodeWithText("Con cariño").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `chat message bubble renders owner and responder status reply quote cards cleanly`() {
    val owner = com.example.data.model.FamilyMemberEntity(
      id = "m_owner",
      name = "Hermano",
      roleLabel = "Hermano",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "🧑🏽"
    )
    val responder = com.example.data.model.FamilyMemberEntity(
      id = "m_responder",
      name = "Yo",
      roleLabel = "Mamá",
      isAdmin = true,
      avatarColorHex = "#0E7C66",
      avatarEmoji = "👩🏽"
    )
    val payload = com.example.util.StatusReplyPayload(
      statusId = "st_vid_1",
      ownerMemberId = owner.id,
      ownerName = owner.name,
      kind = com.example.util.StatusReplyKind.VIDEO,
      snippet = "",
      backgroundHex = "#0B141A",
      videoDurationSec = 15
    )
    val encodedText = com.example.util.StatusReplyCodec.encode(payload, "Y esa foto ?")
    val msg = com.example.data.model.ChatMessageEntity(
      id = "msg_status_reply_1",
      chatId = "chat_1",
      senderId = responder.id,
      text = encodedText,
      type = com.example.data.model.MessageType.TEXT,
      status = com.example.data.model.MessageStatus.READ,
      timestamp = System.currentTimeMillis()
    )

    val viewAsOwner = androidx.compose.runtime.mutableStateOf(false)

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = true) {
        com.example.ui.components.ChatMessageBubble(
          message = msg,
          isMine = !viewAsOwner.value,
          isGroupChat = false,
          sender = responder,
          repliedMessage = null,
          repliedSenderName = null,
          activeMemberId = if (viewAsOwner.value) owner.id else responder.id,
          isSelected = false,
          isMultiSelectMode = false,
          isPlayingVoice = false,
          voicePlaybackProgress = 0f,
          searchQuery = "",
          onToggleSelect = {},
          onLongPress = {},
          onReplyClick = {},
          onImageClick = {},
          onToggleVoicePlay = {},
          onVotePoll = {},
          onToggleReaction = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Responder sees outgoing bubble with "<Owner> • Momento"
    composeTestRule.onNodeWithTag("status_reply_quote_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Hermano • Momento").assertIsDisplayed()
    composeTestRule.onNodeWithText("Video (0:15)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Y esa foto ?").assertIsDisplayed()

    // Owner sees incoming bubble with "Tú • Momento"
    viewAsOwner.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("status_reply_quote_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Tú • Momento").assertIsDisplayed()
    composeTestRule.onNodeWithText("Video (0:15)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Y esa foto ?").assertIsDisplayed()
  }

  @Test
  fun `status reply codec roundtrips json payload, strips preview prefix, and preserves prefix on edit`() {
    val payload = com.example.util.StatusReplyPayload(
      statusId = "st_42",
      ownerMemberId = "m_hermano",
      ownerName = "Hermano Número Personal",
      kind = com.example.util.StatusReplyKind.VIDEO,
      snippet = "",
      backgroundHex = "#0B141A",
      videoDurationSec = 15
    )
    val encoded = com.example.util.StatusReplyCodec.encode(payload, "Y esa foto ?")
    assertTrue(com.example.util.StatusReplyCodec.isStatusReply(encoded))

    val decoded = com.example.util.StatusReplyCodec.decode(encoded, "data:image/jpeg;base64,ABC=")
    assertEquals("Y esa foto ?", decoded?.replyText)
    assertEquals("st_42", decoded?.payload?.statusId)
    assertEquals(com.example.util.StatusReplyKind.VIDEO, decoded?.payload?.kind)
    assertEquals(15, decoded?.payload?.videoDurationSec)
    assertEquals("data:image/jpeg;base64,ABC=", decoded?.thumbnailData)

    assertEquals("Y esa foto ?", com.example.util.MessageFormatter.stripMarkdownForPreview(encoded))
    val edited = com.example.util.StatusReplyCodec.preservePrefixOnEdit(encoded, "¿De cuándo es esa foto?")
    val reDecoded = com.example.util.StatusReplyCodec.decode(edited)
    assertEquals("¿De cuándo es esa foto?", reDecoded?.replyText)
    assertEquals("Hermano Número Personal", reDecoded?.payload?.ownerName)
  }

  @Test
  fun `status music codec preserves music and overlay metadata within 150k thumbnail budget`() {
    val track = com.example.util.StatusMusicTrack(
      trackId = "t_budget",
      title = "Amor Eterno",
      artist = "Rocío Dúrcal",
      previewUrl = "https://example.com/amor.m4a",
      durationSec = 30
    )
    val bundle = com.example.util.StatusOverlayBundle(
      audienceMemberIds = listOf("m_mama", "m_papa"),
      texts = listOf(com.example.util.StatusTextOverlay(id = "txt1", text = "Recuerdo"))
    )
    val hugeThumb = "data:image/jpeg;base64," + "A".repeat(149_950)
    val (packedMedia, packedThumb) = com.example.util.StatusMusicCodec.packFullStatusFields(
      mediaType = "VIDEO",
      rawMediaData = "data:video/mp4;base64,AAAA",
      rawVideoThumbnailData = hugeThumb,
      musicTrack = track,
      overlayBundle = bundle
    )
    assertNotNull(packedThumb)
    assertTrue((packedThumb?.length ?: 0) <= 150_000)

    val unpacked = com.example.util.StatusMusicCodec.unpackFullStatusFields(packedMedia, packedThumb)
    assertEquals("Amor Eterno", unpacked.musicTrack?.title)
    assertEquals(listOf("m_mama", "m_papa"), unpacked.overlayBundle?.audienceMemberIds)
    assertEquals("Recuerdo", unpacked.overlayBundle?.texts?.firstOrNull()?.text)
  }

  @Test
  fun `status music codec preserves restricted audience even when overlay payload exceeds cap`() {
    val hugePoints = (0 until 8_000).map { idx ->
      com.example.util.StatusDrawingPoint(xNorm = (idx % 100) / 100f, yNorm = (idx % 50) / 100f)
    }
    val hugeBundle = com.example.util.StatusOverlayBundle(
      strokes = listOf(
        com.example.util.StatusDrawingStroke(
          id = "huge_stroke",
          points = hugePoints
        )
      ),
      audienceMemberIds = listOf("m_admin", "m_esposa")
    )
    val packed = com.example.util.StatusMusicCodec.packFullStatusFields(
      mediaType = "VIDEO",
      rawMediaData = "video_ref",
      rawVideoThumbnailData = "x".repeat(149_900),
      musicTrack = null,
      overlayBundle = hugeBundle
    )
    val unpacked = com.example.util.StatusMusicCodec.unpackFullStatusFields(
      rawMediaData = packed.first,
      rawVideoThumbnailData = packed.second
    )
    assertEquals(listOf("m_admin", "m_esposa"), unpacked.overlayBundle?.audienceMemberIds)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `settings screen opens AboutScreen with developer info privacy contact and licenses`() {
    val showAbout = androidx.compose.runtime.mutableStateOf(false)
    var openedLicenses = false

    composeTestRule.setContent {
      if (!showAbout.value) {
        SettingsScreen(
          isAdmin = false,
          isDarkTheme = false,
          notificationsEnabled = true,
          updateRepoSlug = "",
          updateState = AppUpdateUiState.Idle,
          onBack = {},
          onOpenNotifications = {},
          onToggleTheme = {},
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onOpenAdvanced = {},
          onOpenAbout = { showAbout.value = true }
        )
      } else {
        com.example.ui.screens.AboutScreen(
          installedVersionName = BuildConfig.VERSION_NAME,
          isDarkTheme = true,
          onOpenLicenses = { openedLicenses = true },
          onBack = { showAbout.value = false }
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_about_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("about_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_version_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_developer_name").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("José Manuel Martínez Ayala").assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_privacy_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_contact_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("about_contact_feedback").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("about_whats_new_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("about_licenses_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertTrue(openedLicenses)
  }

  @Test
  fun `preferences manager creates stable device installation id and tracks per member binding flags`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(context)
    val id1 = prefs.getOrCreateDeviceInstallationId()
    val id2 = prefs.getOrCreateDeviceInstallationId()
    assertTrue(id1.startsWith("dev_"))
    assertEquals(id1, id2)

    assertFalse(prefs.isDeviceBoundLocally("fam_1", "m_esposa"))
    prefs.setDeviceBoundLocally("fam_1", "m_esposa", true)
    assertTrue(prefs.isDeviceBoundLocally("fam_1", "m_esposa"))
    prefs.clearDeviceBindingFlags()
    assertFalse(prefs.isDeviceBoundLocally("fam_1", "m_esposa"))
    assertEquals(id1, prefs.getOrCreateDeviceInstallationId())
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `profile selector marks occupied profile and shows alert dialog without entering profile`() {
    val admin = sampleMember(id = "m_papa", name = "José Manuel", isAdmin = true)
      .copy(activeDeviceId = "dev_other", activeDeviceLabel = "Otro celular")
    val occupiedWife = FamilyMemberEntity(
      id = "m_esposa",
      name = "Tila del Carmen",
      roleLabel = "Esposa",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽",
      activeDeviceId = "dev_wife_phone",
      activeDeviceLabel = "Samsung Galaxy A54"
    )
    val freeSon = FamilyMemberEntity(
      id = "m_hijo",
      name = "Cristopher",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "🧑🏽",
      activeDeviceId = ""
    )

    val occupiedPromptState = androidx.compose.runtime.mutableStateOf<FamilyMemberEntity?>(null)
    val enteredIds = mutableListOf<String>()

    composeTestRule.setContent {
      ProfileSelectorScreen(
        members = listOf(admin, occupiedWife, freeSon),
        isMembersLoading = false,
        snackbarMessage = null,
        onClearSnackbar = {},
        currentDeviceId = "dev_son_phone",
        occupiedMemberPrompt = occupiedPromptState.value,
        onDismissOccupiedPrompt = { occupiedPromptState.value = null },
        onSelectMember = { member ->
          if (com.example.ui.viewmodel.isMemberOccupiedByOtherDevice(member, "dev_son_phone")) {
            occupiedPromptState.value = member
          } else {
            enteredIds.add(member.id)
          }
        },
        onRetryLoad = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_card_m_esposa").performClick()
    composeTestRule.waitForIdle()

    assertTrue(enteredIds.isEmpty())
    composeTestRule.onNodeWithTag("profile_occupied_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Perfil en uso").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_occupied_dismiss").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_occupied_dialog").assertDoesNotExist()

    composeTestRule.onNodeWithTag("profile_card_m_hijo").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("m_hijo"), enteredIds)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `admin panel displays bound devices and confirms before releasing a family member device`() {
    val admin = sampleMember(id = "m_papa", name = "José Manuel", isAdmin = true)
      .copy(activeDeviceId = "dev_admin", activeDeviceLabel = "Pixel 8")
    val wife = FamilyMemberEntity(
      id = "m_esposa",
      name = "Tila del Carmen",
      roleLabel = "Esposa",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽",
      activeDeviceId = "dev_wife",
      activeDeviceLabel = "Samsung Galaxy A54"
    )
    val son = FamilyMemberEntity(
      id = "m_hijo",
      name = "Cristopher",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "🧑🏽",
      activeDeviceId = ""
    )

    val releasedIds = mutableListOf<String>()

    composeTestRule.setContent {
      com.example.ui.screens.AdminPanelScreen(
        members = listOf(admin, wife, son),
        chats = emptyList(),
        currentMemberId = admin.id,
        familyName = "Familia Martínez",
        inviteCode = "FAM123",
        currentMasterPin = "7525",
        currentSwitchPin = "2580",
        currentUpdateRepo = "",
        onBack = {},
        onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
        onDeleteMember = {},
        onSaveGroup = { _, _, _, _, _ -> },
        onDeleteGroup = {},
        onUpdateMasterPin = {},
        onUpdateSwitchPin = {},
        onUpdateRepoSlug = {},
        onChangeFamilySpace = {},
        onReleaseMemberDevice = { releasedIds.add(it) }
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_device_status_m_esposa").assertIsDisplayed()
    composeTestRule.onNodeWithText("En uso en: Samsung Galaxy A54").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sin dispositivo vinculado").assertIsDisplayed()
    composeTestRule.onNodeWithTag("release_member_device_m_papa").assertDoesNotExist()
    composeTestRule.onNodeWithTag("release_member_device_m_hijo").assertDoesNotExist()

    composeTestRule.onNodeWithTag("release_member_device_m_esposa").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("release_device_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_release_device_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf("m_esposa"), releasedIds)
    composeTestRule.onNodeWithTag("release_device_confirm_dialog").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `admin panel allows releasing stale linked account when activeDeviceId is blank`() {
    val admin = com.example.data.model.FamilyMemberEntity(
      id = "m_papa",
      name = "José Manuel",
      roleLabel = "Administrador",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽",
      activeDeviceId = "dev_papa",
      activeDeviceLabel = "Pixel 8"
    )
    val staleSon = com.example.data.model.FamilyMemberEntity(
      id = "m_cristian",
      name = "Cristian",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "🧑🏽",
      activeDeviceId = "",
      linkedAuthUid = "uid_old_account"
    )

    val releasedIds = mutableListOf<String>()
    composeTestRule.setContent {
      com.example.ui.screens.AdminPanelScreen(
        members = listOf(admin, staleSon),
        chats = emptyList(),
        currentMemberId = admin.id,
        familyName = "Familia Martínez",
        inviteCode = "FAM123",
        currentMasterPin = "7525",
        currentSwitchPin = "2580",
        currentUpdateRepo = "",
        onBack = {},
        onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
        onDeleteMember = {},
        onSaveGroup = { _, _, _, _, _ -> },
        onDeleteGroup = {},
        onUpdateMasterPin = {},
        onUpdateSwitchPin = {},
        onUpdateRepoSlug = {},
        onChangeFamilySpace = {},
        onReleaseMemberDevice = { releasedIds.add(it) }
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_device_status_m_cristian").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cuenta vinculada (sin teléfono)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("release_member_device_m_cristian").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("confirm_release_device_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("m_cristian"), releasedIds)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `fcm messaging service posts background message notification immediately even without foreground service`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val prefs = com.example.data.local.PreferencesManager(context)
    prefs.setNotificationsEnabled(true)
    prefs.saveSelectedSession(
      familyId = "fam_test",
      memberId = "m_mama",
      members = listOf(
        sampleMember(id = "m_papa", name = "José Manuel", isAdmin = true),
        sampleMember(id = "m_mama", name = "Tila del Carmen", isAdmin = false)
      )
    )
    com.example.push.FamiChatAppRuntimeState.isAppForeground = false

    val service = org.robolectric.Robolectric.setupService(com.example.push.FamiChatMessagingService::class.java)
    val remoteMessage = com.google.firebase.messaging.RemoteMessage.Builder("123456@fcm.googleapis.com")
      .setMessageId("rm_1")
      .setData(
        mapOf(
          "type" to "message",
          "messageId" to "msg_bg_1",
          "chatId" to "chat_direct_1",
          "chatTitle" to "José Manuel",
          "senderId" to "m_papa",
          "senderName" to "José Manuel",
          "body" to "Hola, ¿ya viste esto?",
          "isGroup" to "false",
          "targetMemberIds" to "m_mama",
          "timestamp" to "1764490000000"
        )
      )
      .build()

    service.onMessageReceived(remoteMessage)

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val shadowNm = org.robolectric.Shadows.shadowOf(nm)
    val posted = shadowNm.allNotifications
    assertTrue("Expected FCM notification to be posted immediately in background", posted.isNotEmpty())
    val contentTitle = posted.first().extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
    val contentText = posted.first().extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString()
    assertEquals("José Manuel", contentTitle)
    assertEquals("Hola, ¿ya viste esto?", contentText)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `fcm manifest services permissions metadata and notification channels are properly configured`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    assertTrue(context is com.example.FamiChatApplication)

    val pm = context.packageManager
    val pkgInfo = pm.getPackageInfo(
      context.packageName,
      android.content.pm.PackageManager.GET_PERMISSIONS or
        android.content.pm.PackageManager.GET_SERVICES or
        android.content.pm.PackageManager.GET_RECEIVERS or
        android.content.pm.PackageManager.GET_META_DATA
    )
    val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(permissions.contains(android.Manifest.permission.POST_NOTIFICATIONS))
    assertTrue(permissions.contains(android.Manifest.permission.WAKE_LOCK))
    assertTrue(permissions.contains(android.Manifest.permission.VIBRATE))
    assertTrue(permissions.contains(android.Manifest.permission.RECEIVE_BOOT_COMPLETED))
    assertTrue(permissions.contains(android.Manifest.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING))

    val appInfo = pm.getApplicationInfo(context.packageName, android.content.pm.PackageManager.GET_META_DATA)
    val meta = appInfo.metaData
    assertNotNull(meta)
    assertEquals("famichat_messages", meta.getString("com.google.firebase.messaging.default_notification_channel_id"))
    assertEquals(R.drawable.ic_stat_famichat, meta.getInt("com.google.firebase.messaging.default_notification_icon"))
    assertTrue(meta.getBoolean("firebase_messaging_auto_init_enabled"))

    val messagingIntent = android.content.Intent("com.google.firebase.MESSAGING_EVENT").setPackage(context.packageName)
    val resolvedServices = pm.queryIntentServices(messagingIntent, 0)
    assertTrue(resolvedServices.any { it.serviceInfo.name == com.example.push.FamiChatMessagingService::class.java.name })

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    assertNotNull(nm.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_MESSAGES))
    assertNotNull(nm.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_CALLS))
    assertNotNull(nm.getNotificationChannel(com.example.util.FamiChatNotificationHelper.CHANNEL_REALTIME_SYNC))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `chat room groups messages chronologically with Hoy, Ayer, weekday, and short date section headers`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val mama = sampleMember(id = "m_mama", name = "Tila del Carmen")
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_mama",
        type = com.example.data.model.ChatType.DIRECT,
        title = mama.name,
        avatarColorHex = mama.avatarColorHex,
        avatarEmoji = mama.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      displayTitle = mama.name,
      displayEmoji = mama.avatarEmoji,
      displayColorHex = mama.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "ahorita me voy volando",
      lastMessageTime = "06:44",
      unreadCount = 1,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, mama)
    )

    val calNow = java.util.Calendar.getInstance()
    fun daysAgoMillis(daysAgo: Int, hour: Int, minute: Int): Long {
      return (calNow.clone() as java.util.Calendar).apply {
        add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
        set(java.util.Calendar.HOUR_OF_DAY, hour)
        set(java.util.Calendar.MINUTE, minute)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val tsOld = daysAgoMillis(daysAgo = 10, hour = 11, minute = 15)
    val tsWeekday = daysAgoMillis(daysAgo = 3, hour = 14, minute = 20)
    val tsYesterday = daysAgoMillis(daysAgo = 1, hour = 19, minute = 26)
    val tsToday1 = daysAgoMillis(daysAgo = 0, hour = 6, minute = 6)
    val tsToday2 = daysAgoMillis(daysAgo = 0, hour = 6, minute = 44)

    val expectedOldHeader = com.example.util.TimeFormatters.formatChatDateSectionHeader(tsOld)
    val expectedWeekdayHeader = com.example.util.TimeFormatters.formatChatDateSectionHeader(tsWeekday)
    val expectedOldKey = com.example.util.TimeFormatters.chatDayKey(tsOld)
    val expectedWeekdayKey = com.example.util.TimeFormatters.chatDayKey(tsWeekday)
    val expectedYesterdayKey = com.example.util.TimeFormatters.chatDayKey(tsYesterday)
    val expectedTodayKey = com.example.util.TimeFormatters.chatDayKey(tsToday1)

    // Intentionally supply messages out of order to verify chronological sorting
    val unsortedMessages = listOf(
      com.example.data.model.ChatMessageEntity(
        id = "msg_today_unread", chatId = "direct_mama", senderId = mama.id,
        text = "ahorita me voy volando", timestamp = tsToday2,
        readByMemberIdsJson = "[\"${mama.id}\"]"
      ),
      com.example.data.model.ChatMessageEntity(
        id = "msg_yesterday", chatId = "direct_mama", senderId = mama.id,
        text = "mensaje de ayer", timestamp = tsYesterday,
        readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      com.example.data.model.ChatMessageEntity(
        id = "msg_old", chatId = "direct_mama", senderId = me.id,
        text = "mensaje antiguo", timestamp = tsOld,
        readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      com.example.data.model.ChatMessageEntity(
        id = "msg_today_read", chatId = "direct_mama", senderId = me.id,
        text = "buen dia", timestamp = tsToday1,
        readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      com.example.data.model.ChatMessageEntity(
        id = "msg_weekday", chatId = "direct_mama", senderId = mama.id,
        text = "mensaje de la semana", timestamp = tsWeekday,
        readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      )
    )

    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, mama),
        messages = unsortedMessages,
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = {},
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = {},
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // Initially ChatRoomScreen scrolls to the unread message; unread divider and "Hoy" should be visible
    composeTestRule.onNodeWithTag("unread_messages_divider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_date_header_$expectedTodayKey").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hoy").assertIsDisplayed()

    // Scroll to the top of the conversation to verify older date headers and exact chronological order
    composeTestRule.onNodeWithTag("chat_messages_list").performScrollToIndex(0)
    composeTestRule.waitForIdle()
    // Let the temporary floating scroll date pill auto-hide so onNodeWithText uniquely matches inline headers
    composeTestRule.mainClock.advanceTimeBy(2_200L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("chat_date_header_$expectedOldKey").assertIsDisplayed()
    composeTestRule.onNodeWithText(expectedOldHeader).assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_date_header_$expectedWeekdayKey").assertIsDisplayed()
    composeTestRule.onNodeWithText(expectedWeekdayHeader).assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_date_header_$expectedYesterdayKey").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ayer").assertIsDisplayed()

    val oldBounds = composeTestRule.onNodeWithTag("chat_date_header_$expectedOldKey").fetchSemanticsNode().boundsInRoot
    val weekdayBounds = composeTestRule.onNodeWithTag("chat_date_header_$expectedWeekdayKey").fetchSemanticsNode().boundsInRoot
    val yesterdayBounds = composeTestRule.onNodeWithTag("chat_date_header_$expectedYesterdayKey").fetchSemanticsNode().boundsInRoot

    assertTrue(oldBounds.bottom <= weekdayBounds.top + 2f)
    assertTrue(weekdayBounds.bottom <= yesterdayBounds.top + 2f)

    // Scroll back to Today section and verify "Hoy" appears above "1 mensaje sin leer"
    composeTestRule.onNodeWithTag("chat_messages_list").performScrollToIndex(4)
    composeTestRule.waitForIdle()
    val todayBounds = composeTestRule.onNodeWithTag("chat_date_header_$expectedTodayKey").fetchSemanticsNode().boundsInRoot
    val unreadBounds = composeTestRule.onNodeWithTag("unread_messages_divider").fetchSemanticsNode().boundsInRoot
    assertTrue(yesterdayBounds.bottom <= todayBounds.top + 2f || todayBounds.top >= 0f)
    assertTrue(todayBounds.bottom <= unreadBounds.top + 2f)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `floating scroll date pill updates across days while scrolling and auto hides after timeout`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val mama = sampleMember(id = "m_mama", name = "Tila del Carmen")
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_mama",
        type = com.example.data.model.ChatType.DIRECT,
        title = mama.name,
        avatarColorHex = mama.avatarColorHex,
        avatarEmoji = mama.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
      ),
      displayTitle = mama.name,
      displayEmoji = mama.avatarEmoji,
      displayColorHex = mama.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "último hoy",
      lastMessageTime = "10:00",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = true,
      participants = listOf(me, mama)
    )

    val calNow = java.util.Calendar.getInstance()
    fun daysAgoMillis(daysAgo: Int, idx: Int): Long {
      return (calNow.clone() as java.util.Calendar).apply {
        add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
        set(java.util.Calendar.HOUR_OF_DAY, 10)
        set(java.util.Calendar.MINUTE, idx)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val tsOldBase = daysAgoMillis(daysAgo = 12, idx = 0)
    val expectedOldHeader = com.example.util.TimeFormatters.formatChatDateSectionHeader(tsOldBase)

    val longHistory = buildList {
      repeat(10) { i ->
        add(
          com.example.data.model.ChatMessageEntity(
            id = "old_$i",
            chatId = "direct_mama",
            senderId = if (i % 2 == 0) me.id else mama.id,
            text = "Mensaje antiguo $i con varias palabras para ocupar espacio vertical",
            timestamp = daysAgoMillis(daysAgo = 12, idx = i),
            readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
          )
        )
      }
      repeat(10) { i ->
        add(
          com.example.data.model.ChatMessageEntity(
            id = "yest_$i",
            chatId = "direct_mama",
            senderId = if (i % 2 == 0) mama.id else me.id,
            text = "Mensaje de ayer $i con varias palabras para ocupar espacio vertical",
            timestamp = daysAgoMillis(daysAgo = 1, idx = i),
            readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
          )
        )
      }
      repeat(10) { i ->
        add(
          com.example.data.model.ChatMessageEntity(
            id = "today_$i",
            chatId = "direct_mama",
            senderId = if (i % 2 == 0) me.id else mama.id,
            text = "Mensaje de hoy $i con varias palabras para ocupar espacio vertical",
            timestamp = daysAgoMillis(daysAgo = 0, idx = i),
            readByMemberIdsJson = "[\"${me.id}\",\"${mama.id}\"]"
          )
        )
      }
    }

    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, mama),
        messages = longHistory,
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = {},
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = {},
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // Initial open at bottom should NOT show the floating scroll date pill
    composeTestRule.onNodeWithTag("chat_floating_scroll_date_pill").assertDoesNotExist()

    // Scroll up into yesterday's messages -> floating pill shows "Ayer"
    composeTestRule.onNodeWithTag("chat_messages_list").performScrollToIndex(12)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_floating_scroll_date_pill").assertIsDisplayed()
    val pillYesterdayText = composeTestRule.onNode(
      androidx.compose.ui.test.hasParent(androidx.compose.ui.test.hasTestTag("chat_floating_scroll_date_pill")),
      useUnmergedTree = true
    ).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
      .joinToString("") { it.text }
    assertEquals("Ayer", pillYesterdayText)

    // Scroll further up into older messages -> floating pill updates to older date
    composeTestRule.onNodeWithTag("chat_messages_list").performScrollToIndex(1)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_floating_scroll_date_pill").assertIsDisplayed()
    val pillOldText = composeTestRule.onNode(
      androidx.compose.ui.test.hasParent(androidx.compose.ui.test.hasTestTag("chat_floating_scroll_date_pill")),
      useUnmergedTree = true
    ).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
      .joinToString("") { it.text }
    assertEquals(expectedOldHeader, pillOldText)

    // After ~2 seconds without scrolling, floating pill automatically hides
    composeTestRule.mainClock.advanceTimeBy(2_200L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_floating_scroll_date_pill").assertDoesNotExist()
  }

  @Test
  fun `notification settings shows battery optimization card and admin diagnostics validates and saves custom turn config`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    val batteryIntent = com.example.util.BatteryOptimizationHelper.buildRequestIgnoreBatteryOptimizationsIntent(context)
    assertEquals(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, batteryIntent.action)
    assertEquals("package:${context.packageName}", batteryIntent.dataString)

    val showNotifications = androidx.compose.runtime.mutableStateOf(true)
    var savedUrl = ""
    var savedUser = ""
    var savedCred = ""

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        if (showNotifications.value) {
          com.example.ui.screens.NotificationSettingsScreen(
            notificationsEnabled = true,
            realtimeBackgroundEnabled = false,
            snackbarMessage = null,
            onClearSnackbar = {},
            onToggleNotifications = {},
            onToggleRealtimeBackground = {},
            onSendTestNotification = {},
            onBack = {}
          )
        } else {
          com.example.ui.screens.AdminDiagnosticsScreen(
            isAdmin = true,
            familyId = "fam_test_1",
            memberName = "José",
            notificationsEnabled = true,
            fcmToken = "fcm_token_test",
            turnUrl = com.example.data.local.PreferencesManager.DEFAULT_TURN_URL,
            turnUsername = com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME,
            turnCredential = com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL,
            snackbarMessage = null,
            onClearSnackbar = {},
            onSendTestNotification = {},
            onSaveTurnConfig = { url, user, cred ->
              savedUrl = url
              savedUser = user
              savedCred = cred
            },
            onBack = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("notifications_battery_card").performScrollTo().assertIsDisplayed()

    // Switch to AdminDiagnosticsScreen and test TURN guide, Metered preset, validation, and save
    showNotifications.value = false
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("turn_status_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("turn_guide_toggle_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("turn_guide_card").performScrollTo().assertIsDisplayed()

    // Apply Metered preset -> fills valid preset URLs & credentials
    composeTestRule.onNodeWithTag("turn_preset_metered_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("turn_user_input").performScrollTo().performTextInput(com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME)
    composeTestRule.onNodeWithTag("turn_cred_input").performScrollTo().performTextInput(com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL)
    composeTestRule.onNodeWithTag("save_turn_config_button").performScrollTo().performClick()

    val expectedNorm = com.example.calls.TurnServerHelper.validateTurnConfig(
        com.example.calls.TurnServerHelper.PRESET_METERED_URLS,
        com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME,
        com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL
    ).normalizedUrl
    assertEquals(expectedNorm, savedUrl)
    assertEquals(com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME, savedUser)
    assertEquals(com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL, savedCred)
  }

  @Test
  fun `mainActivity cold launch initializes splash theme prefs and compose root without crashing`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
    com.example.util.StartupTimelineTracker.resetForTest(context)
    if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
      com.google.firebase.FirebaseApp.initializeApp(
        context,
        com.google.firebase.FirebaseOptions.Builder()
          .setApplicationId("com.aistudio.nidofamiliar.mrxqkp")
          .setProjectId("studio-5138141273-4196b")
          .setApiKey("test-api-key")
          .build()
      )
    }

    val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
    val activity = controller.setup().get()
    assertFalse(activity.isFinishing)
    assertFalse(activity.isDestroyed)

    val snapshot = com.example.util.StartupTimelineTracker.readSnapshot(context)
    assertEquals(1, snapshot.onCreateCount)
    assertTrue(snapshot.events.any { it.label.startsWith("onCreate") })
    assertTrue(snapshot.events.any { it.label == "Tema aplicado" })

    controller.pause().stop().destroy()
  }

  @Test
  fun `chat room composer uses slightly larger 17sp text size and sends message cleanly with sound`() {
    val me = FamilyMemberEntity(
      id = "m_me",
      name = "José",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👨🏽"
    )
    val mama = FamilyMemberEntity(
      id = "m_mama",
      name = "Ana",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#E91E63",
      avatarEmoji = "👩🏽"
    )
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_mama",
        type = com.example.data.model.ChatType.DIRECT,
        title = mama.name,
        avatarColorHex = mama.avatarColorHex,
        avatarEmoji = mama.avatarEmoji,
        participantIdsJson = "[\"m_me\",\"m_mama\"]",
        updatedAt = System.currentTimeMillis()
      ),
      displayTitle = mama.name,
      displayEmoji = mama.avatarEmoji,
      displayColorHex = mama.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Hola",
      lastMessageTime = "10:00",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = true,
      participants = listOf(me, mama)
    )

    var sentText: String? = null
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.ChatRoomScreen(
          chatUi = chatUi,
          activeMember = me,
          allMembers = listOf(me, mama),
          messages = emptyList(),
          voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
          playingVoiceMessageId = null,
          playingVoiceProgress = 0f,
          snackbarMessage = null,
          onClearSnackbar = {},
          onBack = {},
          onSendText = { txt, _ -> sentText = txt },
          onSendImage = { _, _, _ -> },
          onSendLocation = { _, _, _, _, _, _ -> },
          onSendPoll = { _, _ -> },
          onVotePoll = { _, _ -> },
          onEditMessage = { _, _ -> },
          onToggleReaction = { _, _ -> },
          onTogglePin = {},
          onDeleteForMe = {},
          onDeleteForEveryone = {},
          onStartVoiceRecording = {},
          onCancelVoiceRecording = {},
          onSendVoiceRecording = {},
          onToggleVoicePlay = {},
          onStartCall = {},
          onTypingChange = {},
          onToggleTheme = {},
          onGoToHomePanel = {},
          onSwitchProfile = {}
        )
      }
    }

    val placeholderLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
    composeTestRule.onNodeWithText("Mensaje").fetchSemanticsNode()
      .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
      .action?.invoke(placeholderLayoutResults)
    assertEquals(17f, placeholderLayoutResults.first().layoutInput.style.fontSize.value, 0.01f)

    composeTestRule.onNodeWithTag("chat_message_input").performTextInput("Hola familia")
    val inputLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
    composeTestRule.onNodeWithTag("chat_message_input").fetchSemanticsNode()
      .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
      .action?.invoke(inputLayoutResults)
    assertEquals(17f, inputLayoutResults.first().layoutInput.style.fontSize.value, 0.01f)

    composeTestRule.onNodeWithTag("send_message_button").performClick()
    assertEquals("Hola familia", sentText)

    val rawHeader = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
      .resources.openRawResource(R.raw.send_message_pop).use { stream ->
        ByteArray(4).also { stream.read(it) }
      }
    assertEquals("RIFF", String(rawHeader, Charsets.US_ASCII))
  }

  @Test
  fun `isolated member visibility filters chats calls and statuses and admin panel binds restriction to selected admin`() {
    val joseManuel = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val otherAdmin = FamilyMemberEntity(
      id = "m_otro_admin",
      name = "Tila del Carmen",
      roleLabel = "Mamá",
      isAdmin = true,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽"
    )
    val normalMember = FamilyMemberEntity(
      id = "m_hijo",
      name = "Cristopher",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#C94521",
      avatarEmoji = "🧑🏽"
    )
    val isolatedMember = FamilyMemberEntity(
      id = "m_aislado",
      name = "Abuela",
      roleLabel = "Invitado",
      isAdmin = false,
      avatarColorHex = "#0D7377",
      avatarEmoji = "👵🏽",
      restrictedToMemberId = "m_jose"
    )
    val members = listOf(joseManuel, otherAdmin, normalMember, isolatedMember)
    val membersById = members.associateBy { it.id }

    val generalGroup = com.example.data.model.ChatThreadEntity(
      id = "chat_general",
      type = com.example.data.model.ChatType.GROUP,
      title = "Familia",
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨‍👩‍👧‍👦",
      participantIdsJson = com.example.data.model.JsonHelpers.encodeStringList(members.map { it.id })
    )
    val directIsolatedJose = com.example.data.model.ChatThreadEntity(
      id = "chat_dm_aislado_jose",
      type = com.example.data.model.ChatType.DIRECT,
      title = "José Manuel",
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽",
      participantIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_aislado", "m_jose"))
    )
    val directIsolatedHijo = directIsolatedJose.copy(
      id = "chat_dm_aislado_hijo",
      participantIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_aislado", "m_hijo"))
    )

    assertFalse(com.example.util.MemberVisibilityHelper.isChatAllowedForMember(generalGroup, isolatedMember, membersById))
    assertTrue(com.example.util.MemberVisibilityHelper.isChatAllowedForMember(directIsolatedJose, isolatedMember, membersById))
    assertTrue(com.example.util.MemberVisibilityHelper.isChatAllowedForMember(directIsolatedJose, joseManuel, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isChatAllowedForMember(directIsolatedHijo, isolatedMember, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isChatAllowedForMember(directIsolatedHijo, normalMember, membersById))

    val allowedCall = com.example.data.model.CallRecordEntity(
      id = "call_ok",
      chatId = "chat_dm_aislado_jose",
      title = "José Manuel",
      callerId = "m_aislado",
      targetMemberIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_jose")),
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽",
      callType = com.example.data.model.CallType.VOICE,
      callStatus = com.example.data.model.CallSignalStatus.RINGING,
      direction = com.example.data.model.CallDirection.OUTGOING,
      durationSec = 0,
      timestamp = 1_700_000_000_000L
    )
    val blockedCallFromHijo = allowedCall.copy(
      id = "call_blocked",
      callerId = "m_hijo",
      targetMemberIdsJson = com.example.data.model.JsonHelpers.encodeStringList(listOf("m_aislado"))
    )
    assertTrue(com.example.util.MemberVisibilityHelper.isCallAllowedForMember(allowedCall, isolatedMember, membersById))
    assertTrue(com.example.util.MemberVisibilityHelper.isCallAllowedForMember(allowedCall, joseManuel, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isCallAllowedForMember(allowedCall, otherAdmin, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isCallAllowedForMember(blockedCallFromHijo, isolatedMember, membersById))

    val josePublicStatus = com.example.data.model.FamilyStatusEntity(
      id = "st_jose",
      memberId = "m_jose",
      text = "Hola",
      backgroundHex = "#1A5FD4",
      createdAt = 1_700_000_000_000L,
      expiresAt = 1_700_086_400_000L
    )
    val hijoPublicStatus = josePublicStatus.copy(id = "st_hijo", memberId = "m_hijo")
    val isolatedPrivateStatus = josePublicStatus.copy(
      id = "st_aislado",
      memberId = "m_aislado",
      visibleToMemberIds = listOf("m_jose")
    )
    assertTrue(com.example.util.MemberVisibilityHelper.isStatusAllowedForMember(josePublicStatus, isolatedMember, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isStatusAllowedForMember(hijoPublicStatus, isolatedMember, membersById))
    assertTrue(com.example.util.MemberVisibilityHelper.isStatusAllowedForMember(isolatedPrivateStatus, joseManuel, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isStatusAllowedForMember(isolatedPrivateStatus, normalMember, membersById))
    assertFalse(com.example.util.MemberVisibilityHelper.isStatusAllowedForMember(isolatedPrivateStatus, otherAdmin, membersById))

    var savedName = ""
    var savedRestriction = ""
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.AdminPanelScreen(
          members = listOf(isolatedMember, otherAdmin, joseManuel),
          chats = emptyList(),
          currentMemberId = joseManuel.id,
          familyName = "Familia Martínez",
          inviteCode = "FAM123",
          currentMasterPin = "7525",
          currentSwitchPin = "2580",
          currentUpdateRepo = "",
          onBack = {},
          onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
          onSaveMemberWithRestriction = { _, name, _, _, _, _, _, _, _, _, restrictedTo ->
            savedName = name
            savedRestriction = restrictedTo
          },
          onDeleteMember = {},
          onSaveGroup = { _, _, _, _, _ -> },
          onDeleteGroup = {},
          onUpdateMasterPin = {},
          onUpdateSwitchPin = {},
          onUpdateRepoSlug = {},
          onChangeFamilySpace = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Perfil aislado · Solo con José Manuel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_add_member_fab").performClick()
    composeTestRule.onNodeWithTag("member_name_input").performTextInput("Tío Carlos")
    composeTestRule.onNodeWithTag("member_role_input").performTextInput("Tío")
    composeTestRule.onNodeWithTag("member_isolated_switch").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("save_member_button").performClick()

    assertEquals("Tío Carlos", savedName)
    assertEquals("m_jose", savedRestriction)
  }

  @Test
  fun `secondary admin does not see isolated profile or isolated toggle in admin panel`() {
    val joseManuel = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val otherAdmin = FamilyMemberEntity(
      id = "m_otro_admin",
      name = "Tila del Carmen",
      roleLabel = "Mamá",
      isAdmin = true,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽"
    )
    val isolatedMember = FamilyMemberEntity(
      id = "m_aislado",
      name = "Abuela",
      roleLabel = "Invitado",
      isAdmin = false,
      avatarColorHex = "#0D7377",
      avatarEmoji = "👵🏽",
      restrictedToMemberId = "m_jose"
    )
    val visibleToSecondaryAdmin = listOf(isolatedMember, otherAdmin, joseManuel).filter {
      com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(
        caller = otherAdmin,
        target = it,
        isCallerFamilyOwner = false
      )
    }
    assertFalse(visibleToSecondaryAdmin.any { it.id == isolatedMember.id })

    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.AdminPanelScreen(
          members = visibleToSecondaryAdmin,
          chats = emptyList(),
          currentMemberId = otherAdmin.id,
          familyName = "Familia Martínez",
          inviteCode = "FAM123",
          currentMasterPin = "7525",
          currentSwitchPin = "2580",
          currentUpdateRepo = "",
          onBack = {},
          onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteMember = {},
          onSaveGroup = { _, _, _, _, _ -> },
          onDeleteGroup = {},
          onUpdateMasterPin = {},
          onUpdateSwitchPin = {},
          onUpdateRepoSlug = {},
          onChangeFamilySpace = {},
          canManageIsolatedProfiles = false
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Abuela").assertDoesNotExist()
    composeTestRule.onNodeWithText("Miembros (2)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_add_member_fab").performClick()
    composeTestRule.onNodeWithTag("member_isolated_switch").assertDoesNotExist()
  }

  @Test
  fun `option 3 public selector hides isolated profile and accepts private access code`() {
    val joseManuel = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val normalHijo = FamilyMemberEntity(
      id = "m_hijo",
      name = "Tadeo",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#0E7C66",
      avatarEmoji = "🧑🏽‍🎓"
    )
    val isolatedMarcos = FamilyMemberEntity(
      id = "m_marcos",
      name = "Marcos",
      roleLabel = "Contacto",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "🧑🏽",
      restrictedToMemberId = "m_jose"
    )
    val famId = "fam_test_option3"
    val expectedCode = com.example.util.MemberVisibilityHelper.computeIsolatedAccessCode(
      familyId = famId,
      memberId = isolatedMarcos.id,
      restrictedToMemberId = isolatedMarcos.restrictedToMemberId
    )
    val publicSelectorMembers = listOf(joseManuel, normalHijo, isolatedMarcos)
      .filter { com.example.util.MemberVisibilityHelper.isMemberEligibleForPublicSelector(it) }

    var enteredCode: String? = null
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.ProfileSelectorScreen(
          members = publicSelectorMembers,
          isMembersLoading = false,
          snackbarMessage = null,
          onClearSnackbar = {},
          onSelectMember = {},
          onRetryLoad = {},
          isDeviceLockedToIsolated = false,
          onEnterIsolatedCode = { code, cb ->
            enteredCode = code
            cb(
              com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode(famId, isolatedMarcos, code),
              null
            )
          }
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_card_m_jose").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_card_m_hijo").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_card_m_marcos").assertDoesNotExist()

    composeTestRule.onNodeWithTag("selector_private_access_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("private_access_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_access_code_input").performTextInput(expectedCode)
    composeTestRule.onNodeWithTag("private_access_submit_button").performClick()
    assertEquals(expectedCode, enteredCode)
  }

  @Test
  fun `option 3 locked isolated device selector shows private prompt only`() {
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.ProfileSelectorScreen(
          members = emptyList(),
          isMembersLoading = false,
          snackbarMessage = null,
          onClearSnackbar = {},
          onSelectMember = {},
          onRetryLoad = {},
          isDeviceLockedToIsolated = true,
          onEnterIsolatedCode = { _, cb -> cb(true, null) }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("selector_isolated_locked_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("selector_private_access_button").assertIsDisplayed()
  }

  @Test
  fun `option 3 isolated home screen hides groups tab and switch profile menu`() {
    val joseManuel = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val isolatedMarcos = FamilyMemberEntity(
      id = "m_marcos",
      name = "Marcos",
      roleLabel = "Contacto",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "🧑🏽",
      restrictedToMemberId = "m_jose"
    )
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.MainHomeScreen(
          activeMember = isolatedMarcos,
          allMembers = listOf(isolatedMarcos, joseManuel),
          userGroupsCount = 0,
          isDarkTheme = false,
          notificationsEnabled = true,
          updateRepoSlug = "",
          updateState = com.example.util.AppUpdateUiState.Idle,
          selectedTab = com.example.ui.viewmodel.MainTab.CHATS,
          searchQuery = "",
          chatPreviews = emptyList(),
          statuses = emptyList(),
          calls = emptyList(),
          shoppingItems = emptyList(),
          events = emptyList(),
          notes = emptyList(),
          snackbarMessage = null,
          onClearSnackbar = {},
          onToggleTheme = {},
          onToggleNotifications = {},
          onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
          onPublishTextStatus = { _, _ -> },
          onPublishPhotoStatus = { _, _ -> },
          onPublishVideoStatus = { _, _ -> },
          onMarkStatusViewed = {},
          onDeleteStatus = {},
          onReplyToStatus = { _, _ -> },
          onCheckForUpdate = {},
          onSaveUpdateRepoSlug = {},
          onDownloadUpdate = {},
          onResetUpdateState = {},
          onSelectTab = {},
          onSearchChange = {},
          onOpenChat = {},
          onStartDirectChat = {},
          onSwitchProfile = {},
          onOpenAdminPanel = {},
          onStartCall = { _, _, _, _, _ -> },
          onAddShoppingItem = { _, _, _ -> },
          onToggleShoppingItem = {},
          onDeleteShoppingItem = {},
          onClearCheckedShopping = {},
          onAddEvent = { _, _, _, _, _, _ -> },
          onDeleteEvent = {},
          onSaveNote = { _, _, _, _, _ -> },
          onDeleteNote = {},
          onOpenSettings = {},
          onOpenNotifications = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_chats").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_groups").assertDoesNotExist()
    composeTestRule.onNodeWithTag("nav_calls").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_updates").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.onNodeWithTag("menu_profile_options").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile").assertDoesNotExist()
  }

  @Test
  fun `option 3 admin panel shows private access code copy action and visibility labels`() {
    val joseManuel = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val normalHijo = FamilyMemberEntity(
      id = "m_hijo",
      name = "Tadeo",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#0E7C66",
      avatarEmoji = "🧑🏽‍🎓"
    )
    val isolatedMarcos = FamilyMemberEntity(
      id = "m_marcos",
      name = "Marcos",
      roleLabel = "Contacto",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "🧑🏽",
      restrictedToMemberId = "m_jose"
    )
    composeTestRule.setContent {
      com.example.ui.theme.FamiChatTheme(darkTheme = false) {
        com.example.ui.screens.AdminPanelScreen(
          members = listOf(isolatedMarcos, normalHijo, joseManuel),
          chats = emptyList(),
          currentMemberId = joseManuel.id,
          familyName = "Familia Martínez",
          inviteCode = "FAM123",
          currentMasterPin = "7525",
          currentSwitchPin = "2580",
          currentUpdateRepo = "",
          onBack = {},
          onSaveMember = { _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteMember = {},
          onSaveGroup = { _, _, _, _, _ -> },
          onDeleteGroup = {},
          onUpdateMasterPin = {},
          onUpdateSwitchPin = {},
          onUpdateRepoSlug = {},
          onChangeFamilySpace = {},
          familyId = "fam_test_option3"
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("isolated_access_code_${isolatedMarcos.id}").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("copy_isolated_code_${isolatedMarcos.id}").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Perfil familiar · visible para todos").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `message notification exposes Responder with RemoteInput, Marcar como leido, and Silenciar actions`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    val receiverInfo = app.packageManager.getReceiverInfo(
      android.content.ComponentName(app, com.example.push.FamiChatNotificationActionReceiver::class.java),
      android.content.pm.PackageManager.GET_META_DATA
    )
    assertFalse(receiverInfo.exported)

    val chatId = "chat_notif_actions_test"
    com.example.util.FamiChatNotificationHelper.cancelChatNotifications(app, chatId)
    com.example.util.FamiChatNotificationHelper.notifyNewMessage(
      context = app,
      chatId = chatId,
      chatTitle = "Mamá",
      senderName = "Mamá",
      body = "¿Ya llegaste?",
      isGroup = false
    )

    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val posted = org.robolectric.Shadows.shadowOf(nm).getNotification(chatId.hashCode())
    assertNotNull(posted)

    val actions = posted!!.actions.orEmpty()
    assertEquals(3, actions.size)
    assertEquals("Responder", actions[0].title.toString())
    assertEquals("Marcar como leído", actions[1].title.toString())
    assertEquals("Silenciar", actions[2].title.toString())

    val replyInputs = actions[0].remoteInputs.orEmpty()
    assertEquals(1, replyInputs.size)
    assertEquals(com.example.util.FamiChatNotificationHelper.KEY_REMOTE_REPLY_TEXT, replyInputs[0].resultKey)

    val replyIntent = org.robolectric.Shadows.shadowOf(actions[0].actionIntent).savedIntent
    val markReadIntent = org.robolectric.Shadows.shadowOf(actions[1].actionIntent).savedIntent
    val muteIntent = org.robolectric.Shadows.shadowOf(actions[2].actionIntent).savedIntent
    assertEquals(com.example.util.FamiChatNotificationHelper.ACTION_NOTIFICATION_REPLY, replyIntent.action)
    assertEquals(com.example.util.FamiChatNotificationHelper.ACTION_NOTIFICATION_MARK_READ, markReadIntent.action)
    assertEquals(com.example.util.FamiChatNotificationHelper.ACTION_NOTIFICATION_MUTE, muteIntent.action)
    assertEquals(chatId, replyIntent.getStringExtra(com.example.util.FamiChatNotificationHelper.EXTRA_CHAT_ID))
    assertEquals(chatId, markReadIntent.getStringExtra(com.example.util.FamiChatNotificationHelper.EXTRA_CHAT_ID))
    assertEquals(chatId, muteIntent.getStringExtra(com.example.util.FamiChatNotificationHelper.EXTRA_CHAT_ID))

    com.example.util.FamiChatNotificationHelper.appendOutgoingReplyAndNotify(
      context = app,
      chatId = chatId,
      chatTitle = "Mamá",
      isGroup = false,
      replyText = "Sí, ya voy llegando"
    )
    val updated = org.robolectric.Shadows.shadowOf(nm).getNotification(chatId.hashCode())
    assertNotNull(updated)
    val style = androidx.core.app.NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(updated!!)
    assertNotNull(style)
    assertEquals(2, style!!.messages.size)
    assertEquals("¿Ya llegaste?", style.messages[0].text.toString())
    assertEquals("Sí, ya voy llegando", style.messages[1].text.toString())

    com.example.util.FamiChatNotificationHelper.cancelChatNotifications(app, chatId)
    assertNull(org.robolectric.Shadows.shadowOf(nm).getNotification(chatId.hashCode()))
  }

  @Test
  fun `preferences manager setChatMuted is idempotent across DataStore and boot sync prefs`() = kotlinx.coroutines.test.runTest {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(app)
    val chatId = "chat_mute_test_2919"

    assertTrue(prefs.setChatMuted(chatId, true))
    assertTrue(prefs.setChatMuted(chatId, true))
    assertTrue(prefs.mutedChatIdsFlow.first().contains(chatId))
    assertTrue(prefs.getMutedChatIdsSync()?.contains(chatId) == true)

    assertFalse(prefs.setChatMuted(chatId, false))
    assertFalse(prefs.mutedChatIdsFlow.first().contains(chatId))
    assertFalse(prefs.getMutedChatIdsSync()?.contains(chatId) == true)
  }

  @Test
  fun `preferences manager persists biometric lock, lockscreen privacy, and ephemeral chat TTL`() = kotlinx.coroutines.test.runTest {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.PreferencesManager(app)

    prefs.setHideLockscreenNotifContent(true)
    assertTrue(prefs.hideLockscreenNotifContentFlow.first())
    assertTrue(prefs.getHideLockscreenNotifContentSync())
    prefs.setHideLockscreenNotifContent(false)
    assertFalse(prefs.getHideLockscreenNotifContentSync())

    prefs.setBiometricLockEnabled(true)
    assertTrue(prefs.biometricLockEnabledFlow.first())
    assertTrue(prefs.getBiometricLockEnabledSync())
    prefs.setBiometricLockEnabled(false)
    assertFalse(prefs.getBiometricLockEnabledSync())

    prefs.setChatEphemeralTtlHours("chat_eph_1", 24)
    assertEquals(24, prefs.ephemeralChatTtlMapFlow.first()["chat_eph_1"])
    prefs.setChatEphemeralTtlHours("chat_eph_1", 168)
    assertEquals(168, prefs.ephemeralChatTtlMapFlow.first()["chat_eph_1"])
    prefs.setChatEphemeralTtlHours("chat_eph_1", 0)
    assertNull(prefs.ephemeralChatTtlMapFlow.first()["chat_eph_1"])
  }

  @Test
  fun `incoming call notification adds Contestar and Rechazar actions and message notification honors lockscreen privacy`() = kotlinx.coroutines.test.runTest {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val prefs = com.example.data.local.PreferencesManager(app)
    prefs.setHideLockscreenNotifContent(true)

    val callId = "call_notif_test_2920"
    val chatId = "chat_call_test_2920"
    com.example.util.FamiChatNotificationHelper.notifyIncomingCall(
      context = app,
      callId = callId,
      chatId = chatId,
      callerName = "Mamá",
      isVideo = true
    )
    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val callNotif = org.robolectric.Shadows.shadowOf(nm).getNotification(("call_$callId").hashCode())
    assertNotNull(callNotif)
    assertEquals(android.app.Notification.VISIBILITY_PRIVATE, callNotif!!.visibility)
    assertNotNull(callNotif.publicVersion)
    val callActions = callNotif.actions.orEmpty()
    assertEquals(2, callActions.size)
    assertEquals("Contestar", callActions[0].title.toString())
    assertEquals("Rechazar", callActions[1].title.toString())

    val answerIntent = org.robolectric.Shadows.shadowOf(callActions[0].actionIntent).savedIntent
    val declineIntent = org.robolectric.Shadows.shadowOf(callActions[1].actionIntent).savedIntent
    assertEquals(com.example.util.FamiChatNotificationHelper.ACTION_NOTIFICATION_ANSWER_CALL, answerIntent.action)
    assertEquals(callId, answerIntent.getStringExtra(com.example.util.FamiChatNotificationHelper.EXTRA_CALL_ID))
    assertTrue(answerIntent.getBooleanExtra(com.example.util.FamiChatNotificationHelper.EXTRA_IS_VIDEO, false))
    assertEquals(com.example.util.FamiChatNotificationHelper.ACTION_NOTIFICATION_DECLINE_CALL, declineIntent.action)
    assertEquals(callId, declineIntent.getStringExtra(com.example.util.FamiChatNotificationHelper.EXTRA_CALL_ID))

    com.example.util.FamiChatNotificationHelper.notifyNewMessage(
      context = app,
      chatId = chatId,
      chatTitle = "Mamá",
      senderName = "Mamá",
      body = "Secreto privado",
      isGroup = false
    )
    val msgNotif = org.robolectric.Shadows.shadowOf(nm).getNotification(chatId.hashCode())
    assertNotNull(msgNotif)
    assertEquals(android.app.Notification.VISIBILITY_PRIVATE, msgNotif!!.visibility)
    assertNotNull(msgNotif.publicVersion)

    prefs.setHideLockscreenNotifContent(false)
    com.example.util.FamiChatNotificationHelper.cancelCallNotification(app, callId)
    com.example.util.FamiChatNotificationHelper.cancelChatNotifications(app, chatId)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `call overlay screen renders screen share control on video calls`() {
    var stopped = false
    val sharingState = androidx.compose.runtime.mutableStateOf(false)
    composeTestRule.setContent {
      CallOverlayScreen(
        callState = ActiveCallUiState(
          callId = "call_ss_1",
          chatId = "chat_1",
          title = "Mamá",
          avatarEmoji = "👩🏽",
          avatarColorHex = "#1A5FD4",
          callType = CallType.VIDEO,
          isConnected = true,
          isCameraOn = false,
          isScreenSharing = sharingState.value
        ),
        webRtcCallManager = null,
        onToggleMute = {},
        onToggleSpeaker = {},
        onToggleCamera = {},
        onRequestStartScreenShare = { _, _ -> },
        onStopScreenShare = { stopped = true },
        onEndCall = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("call_screen_share_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pantalla").assertIsDisplayed()

    composeTestRule.runOnUiThread { sharingState.value = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Dejar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("call_screen_share_button").performClick()
    assertTrue(stopped)
  }

  @Test
  fun `global message search strips status reply metadata from matching and preview`() {
    val encoded = com.example.util.StatusReplyCodec.encode(
      payload = com.example.util.StatusReplyPayload(
        statusId = "st_abc",
        ownerMemberId = "m_mama",
        ownerName = "Mamá",
        kind = com.example.util.StatusReplyKind.TEXT,
        snippet = "Paseo dominical"
      ),
      replyText = "Qué buena foto!"
    )
    val msg = com.example.data.model.ChatMessageEntity(
      id = "msg_st_reply_1",
      chatId = "chat_1",
      senderId = "m_papa",
      text = encoded,
      timestamp = 1_700_000_000_000L
    )
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesGlobalSearchQuery(msg, "fstatusreply"))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesGlobalSearchQuery(msg, "Paseo"))
    assertTrue(com.example.ui.viewmodel.FamilyViewModel.matchesGlobalSearchQuery(msg, "buena foto"))
    assertEquals("Qué buena foto!", com.example.ui.viewmodel.FamilyViewModel.formatSearchableMessagePreview(msg))
  }

  @Test
  fun `notifyNewMessage deduplicates repeated notifications with same messageId`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val chatId = "chat_dedup_2924"
    com.example.util.FamiChatNotificationHelper.cancelChatNotifications(app, chatId)

    com.example.util.FamiChatNotificationHelper.notifyNewMessage(
      context = app,
      chatId = chatId,
      chatTitle = "Cristopher",
      senderName = "Cristopher",
      body = "Hola familia",
      isGroup = false,
      messageId = "msg_dedup_1"
    )
    com.example.util.FamiChatNotificationHelper.notifyNewMessage(
      context = app,
      chatId = chatId,
      chatTitle = "Cristopher",
      senderName = "Cristopher",
      body = "Hola familia",
      isGroup = false,
      messageId = "msg_dedup_1"
    )
    com.example.util.FamiChatNotificationHelper.notifyNewMessage(
      context = app,
      chatId = chatId,
      chatTitle = "Cristopher",
      senderName = "Cristopher",
      body = "¿Cómo están?",
      isGroup = false,
      messageId = "msg_dedup_2"
    )

    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val notif = org.robolectric.Shadows.shadowOf(nm).getNotification(chatId.hashCode())
    assertNotNull(notif)
    val style = androidx.core.app.NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notif!!)
    assertNotNull(style)
    assertEquals(listOf("Hola familia", "¿Cómo están?"), style!!.messages.map { it.text.toString() })
    assertTrue(com.example.util.FamiChatNotificationHelper.hasNotifiedMessage(app, "msg_dedup_1"))
    assertTrue(com.example.util.FamiChatNotificationHelper.hasNotifiedMessage(app, "msg_dedup_2"))

    com.example.util.FamiChatNotificationHelper.cancelChatNotifications(app, chatId)
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `contact info avatar opens fullscreen image when photo is present and custom wallpaper shows gallery controls`() {
    val me = sampleMember(id = "m_me", name = "José", isAdmin = true)
    val partner = sampleMember(id = "m_chris", name = "Cristopher").copy(
      avatarPhotoData = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AVN//2Q=="
    )
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "chat_chris",
        type = com.example.data.model.ChatType.DIRECT,
        title = "Cristopher",
        avatarColorHex = partner.avatarColorHex,
        avatarEmoji = partner.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${partner.id}\"]"
      ),
      displayTitle = "Cristopher",
      displayEmoji = partner.avatarEmoji,
      displayColorHex = partner.avatarColorHex,
      displayPhotoData = partner.avatarPhotoData,
      partnerBioText = "",
      isOnline = false,
      subtitleStatus = "Últ. vez hace un momento",
      lastMessagePreview = "",
      lastMessageTime = "",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, partner),
      rightStatusText = ""
    )

    var openedImage: String? = null
    var selectedWallpaper: String? = null
    composeTestRule.setContent {
      com.example.ui.screens.ContactInfoScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, partner),
        visibleMessages = emptyList(),
        calls = emptyList(),
        selectedWallpaperKey = "image:/tmp/custom_chat_bg.jpg",
        selectedNotificationToneUri = "",
        isContactBlocked = false,
        onSelectWallpaper = { selectedWallpaper = it },
        onSelectNotificationTone = {},
        onTogglePinChat = {},
        onToggleMuteChat = {},
        onStartCall = {},
        onSearchInChat = {},
        onOpenImage = { openedImage = it },
        onOpenDocument = {},
        onRequestClearChat = {},
        onRequestToggleBlockContact = {},
        onBack = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_info_avatar").performClick()
    assertEquals(partner.avatarPhotoData, openedImage)

    composeTestRule.onNodeWithTag("contact_setting_wallpaper").performScrollTo()
    composeTestRule.onNodeWithTag("contact_setting_wallpaper_value", useUnmergedTree = true).assertTextEquals("Imagen propia")
    composeTestRule.onNodeWithTag("contact_setting_wallpaper").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_wallpaper_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_wallpaper_custom_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_wallpaper_pick_image").assertIsDisplayed()
    composeTestRule.onNodeWithTag("contact_wallpaper_clear_image").performClick()
    assertEquals("default", selectedWallpaper)
  }

  @Test
  fun `chat wallpaper picker dialog exposes gallery button and cleans up replaced custom file`() = kotlinx.coroutines.test.runTest {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val tempWallpaper = java.io.File(app.filesDir, "wp_test_cleanup.jpg").apply {
      writeBytes(byteArrayOf(1, 2, 3))
    }
    assertTrue(tempWallpaper.exists())

    val prefs = com.example.data.local.PreferencesManager(app)
    prefs.setChatWallpaper("chat_wp_cleanup", "image:${tempWallpaper.absolutePath}")
    assertEquals("image:${tempWallpaper.absolutePath}", prefs.chatWallpapersFlow.first()["chat_wp_cleanup"])
    prefs.setChatWallpaper("chat_wp_cleanup", "default")
    assertFalse(tempWallpaper.exists())
    assertNull(prefs.chatWallpapersFlow.first()["chat_wp_cleanup"])

    var pickClicked = false
    var clearedKey: String? = null
    composeTestRule.setContent {
      com.example.ui.components.ChatWallpaperPickerDialog(
        selectedWallpaperKey = "image:/tmp/fake.jpg",
        onSelectWallpaper = { clearedKey = it },
        onDismiss = {},
        onPickCustomImage = { pickClicked = true }
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dialog_wallpaper_custom_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dialog_wallpaper_pick_image").performClick()
    assertTrue(pickClicked)
    composeTestRule.onNodeWithTag("dialog_wallpaper_clear_image").performClick()
    assertEquals("default", clearedKey)
  }

  @Test
  fun `firestore non-retryable error classification stops retryable loops on terminal codes`() {
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
      )
    )
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
      )
    )
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAUTHENTICATED
      )
    )
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.INVALID_ARGUMENT
      )
    )
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND
      )
    )
    assertFalse(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE
      )
    )
    assertFalse(
      com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(
        com.google.firebase.firestore.FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
      )
    )
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.isNonRetryableFirestoreCode(null))
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun `opening emoji drawer and sending an emoji keeps bottom messages visible above composer pill`() {
    com.example.util.TelegramAnimatedEmojiSession.clearForTest()
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val contact = sampleMember(id = "m_other", name = "Cristopher")
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_cris",
        type = com.example.data.model.ChatType.DIRECT,
        title = contact.name,
        avatarColorHex = contact.avatarColorHex,
        avatarEmoji = contact.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${contact.id}\"]"
      ),
      displayTitle = contact.name,
      displayEmoji = contact.avatarEmoji,
      displayColorHex = contact.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Último mensaje",
      lastMessageTime = "08:45",
      unreadCount = 0,
      lastMessageStatus = com.example.data.model.MessageStatus.READ,
      isLastMessageFromMe = true,
      participants = listOf(me, contact)
    )
    val baseTs = 1_765_440_000_000L
    val initialMessages = (0 until 20).map { i ->
      com.example.data.model.ChatMessageEntity(
        id = "msg_$i",
        chatId = "direct_cris",
        senderId = if (i % 2 == 0) contact.id else me.id,
        text = if (i == 19) "Mensaje final visible" else "Mensaje largo de prueba número $i para llenar pantalla",
        type = com.example.data.model.MessageType.TEXT,
        status = com.example.data.model.MessageStatus.READ,
        readByMemberIdsJson = "[\"${me.id}\"]",
        timestamp = baseTs + i * 60_000L
      )
    }
    val messagesState = androidx.compose.runtime.mutableStateOf(initialMessages)

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        com.example.ui.components.LocalTelegramEmojiLoaderOverride provides { _, _ ->
          com.example.util.TelegramEmojiLoadResult.NotAnimated
        }
      ) {
        com.example.ui.screens.ChatRoomScreen(
          chatUi = chatUi,
          activeMember = me,
          allMembers = listOf(me, contact),
          messages = messagesState.value,
          voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
          playingVoiceMessageId = null,
          playingVoiceProgress = 0f,
          snackbarMessage = null,
          onClearSnackbar = {},
          onBack = {},
          onSendText = { text, _ ->
            messagesState.value = messagesState.value + com.example.data.model.ChatMessageEntity(
              id = "msg_sent_emoji",
              chatId = "direct_cris",
              senderId = me.id,
              text = text,
              type = com.example.data.model.MessageType.TEXT,
              status = com.example.data.model.MessageStatus.SENT,
              timestamp = baseTs + 2_000_000L
            )
          },
          onSendImage = { _, _, _ -> },
          onSendLocation = { _, _, _, _, _, _ -> },
          onSendPoll = { _, _ -> },
          onVotePoll = { _, _ -> },
          onEditMessage = { _, _ -> },
          onToggleReaction = { _, _ -> },
          onTogglePin = {},
          onDeleteForMe = {},
          onDeleteForEveryone = {},
          onStartVoiceRecording = {},
          onCancelVoiceRecording = {},
          onSendVoiceRecording = {},
          onToggleVoicePlay = {},
          onStartCall = {},
          onTypingChange = {},
          onToggleTheme = {},
          onGoToHomePanel = {},
          onSwitchProfile = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Last existing message starts visible above the composer pill
    val initialLastBounds = composeTestRule.onNodeWithTag("message_bubble_msg_19").assertIsDisplayed().getUnclippedBoundsInRoot()
    val initialPillBounds = composeTestRule.onNodeWithTag("chat_composer_pill").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(
      "El último mensaje debe iniciar arriba del cuadro de escritura",
      initialLastBounds.bottom <= initialPillBounds.top + 2.dp
    )

    // 2. Tap emoji toggle without tapping the text box -> emoji drawer opens and last message stays above the pill
    composeTestRule.onNodeWithTag("toggle_emoji_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_emoji_drawer").assertIsDisplayed()

    val openDrawerLastBounds = composeTestRule.onNodeWithTag("message_bubble_msg_19").assertIsDisplayed().getUnclippedBoundsInRoot()
    val raisedPillBounds = composeTestRule.onNodeWithTag("chat_composer_pill").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(
      "Al abrir el selector de emojis, el último mensaje no debe quedar oculto debajo del cuadro",
      openDrawerLastBounds.bottom <= raisedPillBounds.top + 2.dp
    )

    // 3. Pick an emoji and send it -> sent emoji message renders above the composer pill (never hidden underneath)
    composeTestRule.onNodeWithTag("emoji_picker_item_🎉").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("send_message_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()

    val sentEmojiBounds = composeTestRule.onNodeWithTag("emoji_only_message_msg_sent_emoji").assertIsDisplayed().getUnclippedBoundsInRoot()
    val finalPillBounds = composeTestRule.onNodeWithTag("chat_composer_pill").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(
      "El emoji enviado debe quedar completamente visible arriba del cuadro de escritura",
      sentEmojiBounds.bottom <= finalPillBounds.top + 2.dp
    )
  }

  @Test
  @Config(sdk = [36])
  fun `telegram animated emoji loader prioritizes rlottie WebP on Android 9 plus and falls back cleanly from Lottie error`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cacheDir = java.io.File(context.cacheDir, "telegram_animated_emoji_v6").apply {
      deleteRecursively()
      mkdirs()
    }
    com.example.util.TelegramAnimatedEmojiLoader.clearSessionFailuresForTest()

    val validLottie = """{"v":"5.5.2","fr":60,"ip":0,"op":60,"w":512,"h":512,"layers":[]}"""
    val fakeWebp = byteArrayOf(
      'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
      0x20, 0x00, 0x00, 0x00,
      'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
      'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'X'.code.toByte()
    )

    val lottieFile = java.io.File(cacheDir, "U+1F60E.json").apply { writeText(validLottie) }
    val webpFile = java.io.File(cacheDir, "U+1F60E.webp").apply { writeBytes(fakeWebp) }

    // 1. On Android 16 (API 36 >= P), pre-rendered Telegram WebP takes priority for exact rlottie gestures & layers
    val firstResult = com.example.util.TelegramAnimatedEmojiLoader.loadAnimatedEmoji(context, "😎")
    assertTrue(
      "Telegram Animated WebP should be prioritized over Lottie on Android 9+",
      firstResult is com.example.util.TelegramEmojiLoadResult.WebpReady
    )
    assertEquals(webpFile.absolutePath, (firstResult as com.example.util.TelegramEmojiLoadResult.WebpReady).file.absolutePath)

    // 2. When only Lottie is cached, loadAnimatedEmoji returns LottieReady, and parse failure cleans broken JSON + serves WebP
    webpFile.delete()
    val lottieResult = com.example.util.TelegramAnimatedEmojiLoader.loadAnimatedEmoji(context, "😎")
    assertTrue(lottieResult is com.example.util.TelegramEmojiLoadResult.LottieReady)
    assertEquals(validLottie, (lottieResult as com.example.util.TelegramEmojiLoadResult.LottieReady).json)

    webpFile.writeBytes(fakeWebp)
    val fallbackResult = com.example.util.TelegramAnimatedEmojiLoader.loadAnimatedWebpFallback(context, "😎")
    assertTrue(
      "Fallback should return WebpReady when WebP is available",
      fallbackResult is com.example.util.TelegramEmojiLoadResult.WebpReady
    )
    assertEquals(webpFile.absolutePath, (fallbackResult as com.example.util.TelegramEmojiLoadResult.WebpReady).file.absolutePath)
    assertFalse("Broken cached JSON should be removed after fallback", lottieFile.exists())

    com.example.util.TelegramAnimatedEmojiLoader.clearSessionFailuresForTest()
    cacheDir.deleteRecursively()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp")
  fun `telegram emoji drawer displays category tabs filters by search inserts and deletes with backspace`() {
    val me = sampleMember(id = "m_me", name = "José", isAdmin = true)
    val contact = sampleMember(id = "m_other", name = "Cristopher")
    val chatUi = com.example.ui.viewmodel.ChatThreadUi(
      chat = com.example.data.model.ChatThreadEntity(
        id = "direct_cris",
        type = com.example.data.model.ChatType.DIRECT,
        title = contact.name,
        avatarColorHex = contact.avatarColorHex,
        avatarEmoji = contact.avatarEmoji,
        participantIdsJson = "[\"${me.id}\",\"${contact.id}\"]"
      ),
      displayTitle = contact.name,
      displayEmoji = contact.avatarEmoji,
      displayColorHex = contact.avatarColorHex,
      isOnline = true,
      subtitleStatus = "En línea",
      lastMessagePreview = "Hola",
      lastMessageTime = "08:45",
      unreadCount = 0,
      lastMessageStatus = com.example.data.model.MessageStatus.READ,
      isLastMessageFromMe = true,
      participants = listOf(me, contact)
    )

    composeTestRule.setContent {
      com.example.ui.screens.ChatRoomScreen(
        chatUi = chatUi,
        activeMember = me,
        allMembers = listOf(me, contact),
        messages = emptyList(),
        voiceRecording = com.example.ui.viewmodel.VoiceRecordingState(),
        playingVoiceMessageId = null,
        playingVoiceProgress = 0f,
        snackbarMessage = null,
        onClearSnackbar = {},
        onBack = {},
        onSendText = { _, _ -> },
        onSendImage = { _, _, _ -> },
        onSendLocation = { _, _, _, _, _, _ -> },
        onSendPoll = { _, _ -> },
        onVotePoll = { _, _ -> },
        onEditMessage = { _, _ -> },
        onToggleReaction = { _, _ -> },
        onTogglePin = {},
        onDeleteForMe = {},
        onDeleteForEveryone = {},
        onStartVoiceRecording = {},
        onCancelVoiceRecording = {},
        onSendVoiceRecording = {},
        onToggleVoicePlay = {},
        onStartCall = {},
        onTypingChange = {},
        onToggleTheme = {},
        onGoToHomePanel = {},
        onSwitchProfile = {}
      )
    }
    composeTestRule.waitForIdle()

    // Open Telegram-style emoji drawer
    composeTestRule.onNodeWithTag("toggle_emoji_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_emoji_drawer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_category_tab_recents").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_category_tab_smileys_people").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_category_tab_flags").assertIsDisplayed()

    // Jump to Flags category
    composeTestRule.onNodeWithTag("emoji_category_tab_flags").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_picker_item_🇲🇽").assertIsDisplayed()

    // Search by Spanish keyword "pizza"
    composeTestRule.onNodeWithTag("emoji_search_input").performTextInput("pizza")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_picker_item_🍕").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Inserted emoji enables send button; backspace removes it cleanly
    composeTestRule.onNodeWithTag("send_message_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_drawer_backspace_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("record_voice_button").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h800dp")
  fun `video call overlay aligns switch camera and hangup buttons without overlap on 360dp width`() {
    val activeVideoCall = com.example.ui.viewmodel.ActiveCallUiState(
      callId = "call_vid_compact",
      chatId = "chat_cris",
      title = "Cristopher",
      avatarEmoji = "🧑🏽",
      avatarColorHex = "#C94521",
      callType = com.example.data.model.CallType.VIDEO,
      isOutgoing = true,
      isAccepted = true,
      isConnected = false,
      isSpeakerOn = true,
      isCameraOn = true
    )

    composeTestRule.setContent {
      com.example.ui.screens.CallOverlayScreen(
        callState = activeVideoCall,
        webRtcCallManager = null,
        onToggleMute = {},
        onToggleSpeaker = {},
        onToggleCamera = {},
        onSwitchCamera = {},
        onRequestStartScreenShare = { _, _ -> },
        onEndCall = {}
      )
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Cristopher").assertIsDisplayed()
    composeTestRule.onNodeWithText("Conectando audio/video...").assertIsDisplayed()
    composeTestRule.onNodeWithText("Colgar").assertIsDisplayed()

    val cameraBounds = composeTestRule.onNodeWithTag("call_camera_button").assertIsDisplayed().getUnclippedBoundsInRoot()
    val switchBounds = composeTestRule.onNodeWithTag("call_switch_camera_button").assertIsDisplayed().getUnclippedBoundsInRoot()
    val hangupBounds = composeTestRule.onNodeWithTag("call_hangup_button").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(
      "El botón Girar no debe encimarse con el botón Colgar (switchRight=${switchBounds.right}, hangupLeft=${hangupBounds.left})",
      switchBounds.right <= hangupBounds.left + 1.dp || switchBounds.bottom <= hangupBounds.top + 1.dp
    )
    assertTrue(
      "En videollamada de 6 botones los controles deben distribuirse en 2 filas limpias (cameraBottom=${cameraBounds.bottom}, hangupTop=${hangupBounds.top})",
      cameraBounds.bottom <= hangupBounds.top + 1.dp
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp")
  fun `tab specific overflow menu shows call options in Llamadas and group options in Grupos`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val esposa = sampleMember(id = "m_esposa", name = "Tila del Carmen", isAdmin = false)
    val groupChat = com.example.data.model.ChatThreadEntity(
      id = "chat_familia",
      type = com.example.data.model.ChatType.GROUP,
      title = "Casa",
      avatarColorHex = "#0E7C66",
      avatarEmoji = "🏠",
      participantIdsJson = "[\"${me.id}\",\"${esposa.id}\"]"
    )
    val groupPreview = com.example.ui.viewmodel.ChatThreadUi(
      chat = groupChat,
      displayTitle = "Casa",
      displayEmoji = "🏠",
      displayColorHex = "#0E7C66",
      isOnline = true,
      subtitleStatus = "Grupo",
      lastMessagePreview = "Hola",
      lastMessageTime = "10:00",
      unreadCount = 0,
      lastMessageStatus = null,
      isLastMessageFromMe = false,
      participants = listOf(me, esposa),
      isMuted = false
    )
    val tabState = androidx.compose.runtime.mutableStateOf(MainTab.CHATS)
    val privacyState = androidx.compose.runtime.mutableStateOf(com.example.calls.CallPrivacyPolicy())
    val scheduledState = androidx.compose.runtime.mutableStateOf<List<com.example.calls.ScheduledCallItem>>(emptyList())
    var clearCallsCount = 0
    var settingsOpened = 0

    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me, esposa),
        userGroupsCount = 1,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = com.example.util.AppUpdateUiState.Idle,
        selectedTab = tabState.value,
        searchQuery = "",
        chatPreviews = listOf(groupPreview),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = { tabState.value = it },
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {},
        onOpenSettings = { settingsOpened++ },
        callPrivacyPolicy = privacyState.value,
        scheduledCalls = scheduledState.value,
        onUpdateCallPrivacy = { mode, ids ->
          privacyState.value = com.example.calls.CallPrivacyPolicy(mode, ids)
        },
        onClearCallHistory = { clearCallsCount++ },
        onScheduleCall = { chatId, title, emoji, color, type, atMs, note ->
          scheduledState.value = scheduledState.value + com.example.calls.ScheduledCallItem(
            id = "sched_test_${scheduledState.value.size + 1}",
            ownerMemberId = me.id,
            targetChatId = chatId,
            targetTitle = title,
            targetEmoji = emoji,
            targetColorHex = color,
            callType = type,
            scheduledAtMs = atMs,
            note = note
          )
        },
        onDeleteScheduledCall = { id ->
          scheduledState.value = scheduledState.value.filterNot { it.id == id }
        }
      )
    }
    composeTestRule.waitForIdle()

    // 1. In Chats tab: main profile menu appears
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_profile_options").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_admin_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_more_menu_backdrop").performTouchInput {
      click(androidx.compose.ui.geometry.Offset(24f, 200f))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu").assertDoesNotExist()

    // 2. In Calls tab: call-specific menu options appear and work end-to-end
    composeTestRule.onNodeWithTag("nav_calls").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_calls_clear_history").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_calls_scheduled").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile").assertDoesNotExist()
    composeTestRule.onNodeWithTag("menu_admin_panel").assertDoesNotExist()

    // Test "Who can call me" dialog
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("who_can_call_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("who_can_call_admins").performClick()
    composeTestRule.onNodeWithTag("who_can_call_save").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.calls.CallPrivacyMode.ADMINS_ONLY, privacyState.value.mode)

    // Verify reopening "Who can call me" with empty SELECTED_MEMBERS stays empty
    privacyState.value = com.example.calls.CallPrivacyPolicy(
      mode = com.example.calls.CallPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = emptySet()
    )
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("who_can_call_save").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.calls.CallPrivacyMode.SELECTED_MEMBERS, privacyState.value.mode)
    assertTrue(privacyState.value.allowedMemberIds.isEmpty())

    // Test "Clear call log" dialog
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_calls_clear_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("clear_call_log_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("clear_call_log_confirm").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, clearCallsCount)

    // Test "Scheduled calls" dialog
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_calls_scheduled").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scheduled_calls_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scheduled_calls_empty_add_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("schedule_note_input").performTextInput("Llamada dominical")
    composeTestRule.onNodeWithTag("schedule_save_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, scheduledState.value.size)
    assertEquals("Llamada dominical", scheduledState.value.first().note)
    composeTestRule.onNodeWithText("Cerrar").performClick()
    composeTestRule.waitForIdle()

    // 3. In Groups tab: group-specific menu options appear and work end-to-end
    composeTestRule.onNodeWithTag("nav_groups").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_groups_create").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_groups_muted").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_profile_options").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").assertDoesNotExist()

    // Test "Muted groups" dialog
    composeTestRule.onNodeWithTag("menu_groups_muted").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("muted_groups_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("muted_group_row_chat_familia").assertIsDisplayed()
    composeTestRule.onNodeWithText("Listo").performClick()
    composeTestRule.waitForIdle()

    // Test "Settings" from overflow menu
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_settings").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, settingsOpened)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp")
  fun `tab specific overflow menu shows moments options in Momentos and manages privacy statuses and mutes`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    val esposa = sampleMember(id = "m_esposa", name = "Tila del Carmen", isAdmin = false)
    val now = System.currentTimeMillis()
    val statusesState = androidx.compose.runtime.mutableStateOf(
      listOf(
        com.example.data.model.FamilyStatusEntity(
          id = "st_me_1",
          memberId = me.id,
          text = "Paseo familiar",
          createdAt = now - 60_000L,
          expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS
        ),
        com.example.data.model.FamilyStatusEntity(
          id = "st_esposa_1",
          memberId = esposa.id,
          text = "Café de tarde",
          createdAt = now - 30_000L,
          expiresAt = now + com.example.data.model.FamilyStatusEntity.STATUS_TTL_MS
        )
      )
    )
    val momentsPrivacyState = androidx.compose.runtime.mutableStateOf(com.example.util.MomentsPrivacyPolicy())
    val mutedAuthorsState = androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
    var deletedStatusId: String? = null
    var markAllViewedCalls = 0
    var settingsOpened = 0

    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me, esposa),
        userGroupsCount = 0,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = com.example.util.AppUpdateUiState.Idle,
        selectedTab = MainTab.UPDATES,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = statusesState.value,
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = { id ->
          deletedStatusId = id
          statusesState.value = statusesState.value.filterNot { it.id == id }
        },
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = {},
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {},
        onOpenSettings = { settingsOpened++ },
        momentsPrivacyPolicy = momentsPrivacyState.value,
        mutedStatusMemberIds = mutedAuthorsState.value,
        onUpdateMomentsPrivacy = { mode, ids ->
          momentsPrivacyState.value = com.example.util.MomentsPrivacyPolicy(mode, ids)
        },
        onToggleMuteMemberMoments = { targetId ->
          val cur = mutedAuthorsState.value
          mutedAuthorsState.value = if (cur.contains(targetId)) cur - targetId else cur + targetId
        },
        onMarkAllStatusesViewed = { markAllViewedCalls++ }
      )
    }
    composeTestRule.waitForIdle()

    // Momentos TopAppBar shows 3-dot button and unmuted status
    composeTestRule.onNodeWithTag("home_more_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("updates_recent_row_m_esposa").assertIsDisplayed()

    // Open Momentos overflow menu and verify tab-specific items
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_moments_privacy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_moments_my_statuses").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_moments_muted").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_moments_mark_all_viewed").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("menu_switch_profile").assertDoesNotExist()
    composeTestRule.onNodeWithTag("menu_calls_who_can_call").assertDoesNotExist()

    // 1. Test "Privacidad de mis momentos"
    composeTestRule.onNodeWithTag("menu_moments_privacy").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("moments_privacy_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("moments_privacy_selected").performClick()
    composeTestRule.onNodeWithTag("moments_privacy_save").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS, momentsPrivacyState.value.mode)

    // Verify reopening "Privacidad de mis momentos" with empty SELECTED_MEMBERS stays empty
    momentsPrivacyState.value = com.example.util.MomentsPrivacyPolicy(
      mode = com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = emptySet()
    )
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_moments_privacy").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("moments_privacy_save").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS, momentsPrivacyState.value.mode)
    assertTrue(momentsPrivacyState.value.allowedMemberIds.isEmpty())

    // 2. Test "Mis momentos publicados" + delete confirmation
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_moments_my_statuses").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("my_published_moments_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_moment_card_st_me_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_moment_delete_st_me_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedStatusId)
    composeTestRule.onNodeWithTag("my_moment_delete_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_moment_delete_confirm").performClick()
    composeTestRule.waitForIdle()
    assertEquals("st_me_1", deletedStatusId)
    composeTestRule.onNodeWithTag("my_moments_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cerrar").performClick()
    composeTestRule.waitForIdle()

    // 3. Test "Momentos silenciados" hides muted member from feed
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_moments_muted").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("muted_moments_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("muted_moment_row_m_esposa").performClick()
    composeTestRule.waitForIdle()
    assertTrue(mutedAuthorsState.value.contains(esposa.id))
    composeTestRule.onNodeWithText("Listo").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("updates_recent_row_m_esposa").assertDoesNotExist()

    // 4. Test "Marcar todos como vistos" & "Ajustes"
    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_moments_mark_all_viewed").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, markAllViewedCalls)

    composeTestRule.onNodeWithTag("home_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_settings").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, settingsOpened)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h891dp")
  fun `empty groups tab instructs admin to use overflow menu create group`() {
    val me = sampleMember(id = "m_me", name = "José Manuel", isAdmin = true)
    composeTestRule.setContent {
      MainHomeScreen(
        activeMember = me,
        allMembers = listOf(me),
        userGroupsCount = 0,
        isDarkTheme = false,
        notificationsEnabled = true,
        updateRepoSlug = "",
        updateState = com.example.util.AppUpdateUiState.Idle,
        selectedTab = MainTab.GROUPS,
        searchQuery = "",
        chatPreviews = emptyList(),
        statuses = emptyList(),
        calls = emptyList(),
        shoppingItems = emptyList(),
        events = emptyList(),
        notes = emptyList(),
        snackbarMessage = null,
        onClearSnackbar = {},
        onToggleTheme = {},
        onToggleNotifications = {},
        onUpdateOwnProfile = { _, _, _, _, _, _, _ -> },
        onPublishTextStatus = { _, _ -> },
        onPublishPhotoStatus = { _, _ -> },
        onMarkStatusViewed = {},
        onDeleteStatus = {},
        onReplyToStatus = { _, _ -> },
        onCheckForUpdate = {},
        onSaveUpdateRepoSlug = {},
        onDownloadUpdate = {},
        onResetUpdateState = {},
        onSelectTab = {},
        onSearchChange = {},
        onOpenChat = {},
        onStartDirectChat = {},
        onSwitchProfile = {},
        onOpenAdminPanel = {},
        onStartCall = { _, _, _, _, _ -> },
        onAddShoppingItem = { _, _, _ -> },
        onToggleShoppingItem = {},
        onDeleteShoppingItem = {},
        onClearCheckedShopping = {},
        onAddEvent = { _, _, _, _, _, _ -> },
        onDeleteEvent = {},
        onSaveNote = { _, _, _, _, _ -> },
        onDeleteNote = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithText("No hay grupos. Toca el menú ⋮ arriba y elige Crear grupo.")
      .assertIsDisplayed()
  }
}



