package com.example

import com.example.data.model.CallIceCandidateEntity
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.PresenceStatus
import com.example.push.PushRegistrationManager
import com.example.ui.components.extractAvatarInitials
import com.example.ui.screens.applyFormatToSelection
import com.example.ui.screens.formatShortProfileName
import com.example.ui.screens.resolveProfileSelectorColors
import com.example.ui.viewmodel.isDuplicateLegacyPapaProfile
import com.example.ui.viewmodel.validateMemberBeforeSave
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateUiState
import com.example.util.DocumentMediaHelper
import com.example.util.EmojiMessageHelper
import com.example.util.LinkPreviewHelper
import com.example.util.MessageFormatter
import com.example.util.PresenceResolver
import com.example.util.TelegramAnimatedEmojiLoader
import com.example.util.TelegramAnimatedEmojiSession
import com.example.util.TimeFormatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Local pure-JVM unit tests (do not require Robolectric SDK artifacts).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `message formatter strips markdown delimiters`() {
    val formatted = MessageFormatter.formatRichText("*Hola* _familia_ ~ayer~")
    assertEquals("Hola familia ayer", formatted.text)
  }

  @Test
  fun `chat format helper wraps and toggles selected text only`() {
    val initial = androidx.compose.ui.text.input.TextFieldValue(
      text = "Hola familia",
      selection = androidx.compose.ui.text.TextRange(5, 12)
    )
    val bolded = applyFormatToSelection(initial, "*")
    assertEquals("Hola *familia*", bolded.text)
    assertEquals(androidx.compose.ui.text.TextRange(6, 13), bolded.selection)

    val unbolded = applyFormatToSelection(bolded, "*")
    assertEquals("Hola familia", unbolded.text)
    assertEquals(androidx.compose.ui.text.TextRange(5, 12), unbolded.selection)
  }

  @Test
  fun `app update checker parses versions and normalizes repo url`() {
    assertEquals(
      "miusuario/Mensajer-a-Familiar-",
      AppUpdateChecker.normalizeRepoSlug("https://github.com/miusuario/Mensajer-a-Familiar-/releases")
    )
    assertEquals(
      "miusuario/FamiChat",
      AppUpdateChecker.normalizeRepoSlug("https://github.com/miusuario/FamiChat.git")
    )
    val (name, code) = AppUpdateChecker.parseReleaseVersion("v1.2-c3", "FamiChat v1.2 (Build 3)")
    assertEquals("1.2", name)
    assertEquals(3, code)
    assertTrue(AppUpdateChecker.isRemoteNewer(2, "1.1", 3, "1.2"))
    assertFalse(AppUpdateChecker.isRemoteNewer(2, "1.1", 2, "1.1"))
    val sampleHtml = """
      <a href="/miusuario/Mensajer-a-Familiar-/releases/download/v2.0.1-c6/FamiChat-v2.0.1-c6-debug.apk">APK</a>
    """.trimIndent()
    assertEquals(
      "https://github.com/miusuario/Mensajer-a-Familiar-/releases/download/v2.0.1-c6/FamiChat-v2.0.1-c6-debug.apk",
      AppUpdateChecker.extractApkUrlFromHtml(sampleHtml, "miusuario/Mensajer-a-Familiar-")
    )
    val fullUrlHtml = """
      <a href='https://github.com/miusuario/FamiChat/releases/download/v2.1.1-c12/FamiChat-v2.1.1-c12-debug.apk?raw=1'>APK</a>
    """.trimIndent()
    assertEquals(
      "https://github.com/miusuario/FamiChat/releases/download/v2.1.1-c12/FamiChat-v2.1.1-c12-debug.apk?raw=1",
      AppUpdateChecker.extractApkUrlFromHtml(fullUrlHtml, "miusuario/FamiChat")
    )
  }

  @Test
  fun `app update checker returns NotConfigured when repo slug is blank`() = runTest {
    val result = AppUpdateChecker.checkLatestRelease("", "2.1.0", 11)
    assertTrue(result is AppUpdateUiState.NotConfigured)
  }

  @Test
  fun `presence resolver reports never connected for members without device session`() {
    val neverConnectedLegacy = FamilyMemberEntity(
      id = "m_mama",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👩🏽",
      isOnline = true,
      lastSeenText = "En línea",
      liveStatus = PresenceStatus.ONLINE,
      liveStatusAt = 0L,
      linkedAuthUid = ""
    )

    val resolved = PresenceResolver.resolve(neverConnectedLegacy, nowMs = 1_700_000_000_000L)
    assertFalse(resolved.isOnline)
    assertEquals("No se ha conectado", resolved.statusText)
  }

  @Test
  fun `presence resolver reflects active heartbeat and expires stale heartbeat to last seen`() {
    val now = 1_700_000_000_000L
    val connectedMember = FamilyMemberEntity(
      id = "m_hijo",
      name = "Hijo",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "🧑🏽",
      isOnline = true,
      lastSeenText = "En línea",
      liveStatus = PresenceStatus.ONLINE,
      liveStatusAt = now - 20_000L,
      linkedAuthUid = "uid_hijo"
    )

    val active = PresenceResolver.resolve(connectedMember, nowMs = now)
    assertTrue(active.isOnline)
    assertEquals("En línea", active.statusText)

    val stale = PresenceResolver.resolve(
      connectedMember,
      nowMs = now + PresenceResolver.ONLINE_TTL_MS + 10_000L
    )
    assertFalse(stale.isOnline)
    assertTrue(stale.statusText.startsWith("Últ. vez"))

    val explicitOffline = connectedMember.copy(
      isOnline = false,
      liveStatus = PresenceStatus.LAST_SEEN,
      lastSeenText = "Ocupado",
      liveStatusAt = now - 120_000L
    )
    val away = PresenceResolver.resolve(explicitOffline, nowMs = now)
    assertFalse(away.isOnline)
    assertTrue(away.statusText.startsWith("Ocupado · Últ. vez"))
    assertEquals("Últ. vez hace 2 min", TimeFormatters.formatLastSeen(now - 120_000L, now))
  }

  @Test
  fun `presence resolver hides online and last seen when showLastSeen is false`() {
    val now = 1_700_000_000_000L
    val hiddenDefault = FamilyMemberEntity(
      id = "m_priv",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#B0306A",
      avatarEmoji = "👩🏽",
      isOnline = true,
      showLastSeen = false,
      lastSeenText = "En línea",
      liveStatus = PresenceStatus.ONLINE,
      liveStatusAt = now - 5_000L,
      linkedAuthUid = "uid_mama"
    )
    val resolvedHidden = PresenceResolver.resolve(hiddenDefault, nowMs = now)
    assertFalse(resolvedHidden.isOnline)
    assertEquals("", resolvedHidden.statusText)

    val hiddenWithCustomStatus = hiddenDefault.copy(lastSeenText = "En el trabajo")
    val resolvedCustom = PresenceResolver.resolve(hiddenWithCustomStatus, nowMs = now)
    assertFalse(resolvedCustom.isOnline)
    assertEquals("En el trabajo", resolvedCustom.statusText)

    // Local active user in foreground with showLastSeen=true is online even if cached isOnline was false
    val localReopened = hiddenDefault.copy(isOnline = false, showLastSeen = true, lastSeenText = "Desconectado")
    val resolvedLocal = PresenceResolver.resolve(localReopened, nowMs = now, isLocalActiveInForeground = true)
    assertTrue(resolvedLocal.isOnline)
    assertEquals("En línea", resolvedLocal.statusText)
  }

  @Test
  fun `push registration manager builds valid FCM topic and member stores fcmTokens`() {
    val topic = PushRegistrationManager.topicForFamily("fam-123/abc")
    assertEquals("famichat_fam-123_abc", topic)
    val member = FamilyMemberEntity(
      id = "m1",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "👩🏽",
      fcmTokens = listOf("token_1", "token_2")
    )
    assertEquals(2, member.fcmTokens.size)
  }

  @Test
  fun `link preview helper extracts urls and document media helper formats file sizes`() {
    val url = LinkPreviewHelper.extractFirstUrl("Mira esta receta https://cocina.ejemplo.com/receta?id=42!).")
    assertEquals("https://cocina.ejemplo.com/receta?id=42", url)
    assertNull(LinkPreviewHelper.extractFirstUrl("Mensaje sin enlace web"))

    assertEquals("512 B", DocumentMediaHelper.formatFileSize(512L))
    assertEquals("2.0 KB", DocumentMediaHelper.formatFileSize(2048L))

    val candidate = CallIceCandidateEntity(
      id = "cand_1",
      senderMemberId = "m_papa",
      sdpMid = "0",
      sdpMLineIndex = 0,
      candidate = "candidate:1 1 UDP 2122252543 192.168.1.10 54321 typ host"
    )
    assertEquals("m_papa", candidate.senderMemberId)
  }

  @Test
  fun `extractAvatarInitials computes expected initials for Spanish family names`() {
    assertEquals("JM", extractAvatarInitials("José Manuel", "👨🏽"))
    assertEquals("TC", extractAvatarInitials("Tila del Carmen", "👩🏽"))
    assertEquals("CF", extractAvatarInitials("Cristian Fernando", "🧑🏽"))
    assertEquals("C", extractAvatarInitials("Cristopher", "🧑🏽"))
    assertEquals("AJ", extractAvatarInitials("Ángel de Jesús", "🧑🏽"))
  }

  @Test
  fun `profile selector formats short names and assigns non repeating colors`() {
    assertEquals("José Manuel", formatShortProfileName("José Manuel Martínez"))
    assertEquals("Tila del Carmen", formatShortProfileName("Tila del Carmen"))
    assertEquals("Ángel de Jesús", formatShortProfileName("Ángel de Jesús"))
    assertEquals("Cristian Fernando", formatShortProfileName("Cristian Fernando"))
    assertEquals("Cristopher", formatShortProfileName("Cristopher"))

    val members = listOf(
      FamilyMemberEntity("m1", "José Manuel Martínez", "Papá", true, "#1A73E8", "👨🏽"),
      FamilyMemberEntity("m2", "Mama", "Mamá", false, "#1A73E8", "👩🏽"),
      FamilyMemberEntity("m3", "Cristopher", "Hijo", false, "", "🧑🏽"),
      FamilyMemberEntity("m4", "Cristian Fernando", "Hijo", false, "#1A73E8", "🧑🏽")
    )
    val resolved = resolveProfileSelectorColors(members)
    assertEquals(4, resolved.values.toSet().size)
    assertEquals("#6B4FD8", resolved["m2"])
    assertEquals("#C94521", resolved["m3"])
    assertEquals("#B0306A", resolved["m4"])
  }

  @Test
  fun `duplicate legacy papa detector and member validator enforce rules accurately`() {
    val admin = FamilyMemberEntity("m_admin", "José Manuel Martínez", "Papá", true, "#1A5FD4", "👨🏽")
    val dupPapa = FamilyMemberEntity("m_dup", "Papa", "Familiar", false, "#1A73E8", "👨🏽")
    val mama = FamilyMemberEntity("m_mama", "Mama", "Mamá", false, "#6B4FD8", "👩🏽")
    val cristopher = FamilyMemberEntity("m_cris1", "Cristopher", "Hijo", false, "#C94521", "🧑🏽")
    val cristian = FamilyMemberEntity("m_cris2", "Cristian Fernando", "Hijo mayor", false, "#B0306A", "🧑🏽")
    val all = listOf(admin, dupPapa, mama, cristopher, cristian)

    assertTrue(isDuplicateLegacyPapaProfile(dupPapa, all))
    assertFalse(isDuplicateLegacyPapaProfile(admin, all))
    assertFalse(isDuplicateLegacyPapaProfile(mama, all))
    assertFalse(isDuplicateLegacyPapaProfile(cristopher, all))
    assertFalse(isDuplicateLegacyPapaProfile(cristian, all))

    // Non-admin blocked
    assertTrue(validateMemberBeforeSave(all, null, "Abuela", "Abuela", isCallerAdmin = false) != null)
    // Blank role blocked
    assertTrue(validateMemberBeforeSave(all, null, "Abuela", "  ", isCallerAdmin = true) != null)
    // Duplicate name blocked (accent/case insensitive)
    assertTrue(validateMemberBeforeSave(all, null, "Mamá", "Tía", isCallerAdmin = true) != null)
    // Repeated role (e.g. multiple profiles with "Hijo") is allowed when name is unique
    assertNull(validateMemberBeforeSave(all, null, "Carlos", "Hijo", isCallerAdmin = true))
    assertNull(validateMemberBeforeSave(all, null, "Ángel de Jesús", "Hijo", isCallerAdmin = true))
    // Editing same member keeps passing
    assertTrue(validateMemberBeforeSave(all, "m_mama", "Mamá", "Mamá", isCallerAdmin = true) == null)
  }

  @Test
  fun `formatLastSeen shows short Spanish day and month when older than yesterday`() {
    val calNow = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 18, 15, 10, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calSameYearOlder = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 15, 14, 30, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calPrevYear = java.util.Calendar.getInstance().apply {
      set(2025, java.util.Calendar.OCTOBER, 9, 8, 5, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }

    assertEquals(
      "Últ. vez 15 nov 14:30",
      TimeFormatters.formatLastSeen(calSameYearOlder.timeInMillis, calNow.timeInMillis)
    )
    assertEquals(
      "Últ. vez 9 oct 2025",
      TimeFormatters.formatLastSeen(calPrevYear.timeInMillis, calNow.timeInMillis)
    )
    assertEquals(
      "No se ha conectado",
      TimeFormatters.formatLastSeen(0L, calNow.timeInMillis)
    )
  }

  @Test
  fun `contact info formatters and status resolvers match Spanish specs`() {
    val calNow = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 18, 18, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calMemberSince = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 10, 9, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calYesterdayCall = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 17, 17, 40, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertEquals("10 nov 2026", TimeFormatters.formatDayMonthYear(calMemberSince.timeInMillis))
    assertEquals("Ayer 5:40 pm", TimeFormatters.formatCallDateTime(calYesterdayCall.timeInMillis, calNow.timeInMillis))
    assertEquals("12 min", TimeFormatters.formatCallDurationShort(720))
    assertEquals("45 seg", TimeFormatters.formatCallDurationShort(45))
    assertEquals("", TimeFormatters.formatCallDurationShort(0))

    val atHomeMember = FamilyMemberEntity(
      id = "m_1",
      name = "Tila del Carmen",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽",
      isOnline = true,
      lastSeenText = "En casa",
      liveStatusAt = calNow.timeInMillis
    )
    assertEquals("En casa", com.example.ui.screens.resolveContactStatusPill(atHomeMember))

    val offlineNoStatus = atHomeMember.copy(
      isOnline = false,
      lastSeenText = "Últ. vez 16 nov 18:52",
      liveStatusAt = calYesterdayCall.timeInMillis
    )
    assertNull(com.example.ui.screens.resolveContactStatusPill(offlineNoStatus))
  }

  @Test
  fun `emoji message helper detects 1 to 3 emojis including compound sequences and rejects text or 4+`() {
    // 1 emoji cases (single, VS16, skin tone, flag, ZWJ family, ZWJ heart on fire, ZWJ woman technologist, keycap, rainbow flag)
    assertEquals(listOf("😎"), EmojiMessageHelper.parseEmojiOnlyMessage("😎"))
    assertEquals(listOf("❤️"), EmojiMessageHelper.parseEmojiOnlyMessage("  ❤️  "))
    assertEquals(listOf("👍🏽"), EmojiMessageHelper.parseEmojiOnlyMessage("👍🏽"))
    assertEquals(listOf("🇲🇽"), EmojiMessageHelper.parseEmojiOnlyMessage("🇲🇽"))
    assertEquals(listOf("👨‍👩‍👧‍👦"), EmojiMessageHelper.parseEmojiOnlyMessage("👨‍👩‍👧‍👦"))
    assertEquals(listOf("❤️‍🔥"), EmojiMessageHelper.parseEmojiOnlyMessage("❤️‍🔥"))
    assertEquals(listOf("👩🏽‍💻"), EmojiMessageHelper.parseEmojiOnlyMessage("👩🏽‍💻"))
    assertEquals(listOf("1️⃣"), EmojiMessageHelper.parseEmojiOnlyMessage("1️⃣"))
    assertEquals(listOf("🏳️‍🌈"), EmojiMessageHelper.parseEmojiOnlyMessage("🏳️‍🌈"))

    // 2 and 3 emoji cases (with and without spaces)
    assertEquals(listOf("😎", "😎"), EmojiMessageHelper.parseEmojiOnlyMessage("😎😎"))
    assertEquals(listOf("👍🏽", "🇲🇽"), EmojiMessageHelper.parseEmojiOnlyMessage("👍🏽  🇲🇽"))
    assertEquals(listOf("😎", "❤️", "🔥"), EmojiMessageHelper.parseEmojiOnlyMessage("😎❤️🔥"))
    assertEquals(listOf("👨‍👩‍👧‍👦", "👍🏽", "🇲🇽"), EmojiMessageHelper.parseEmojiOnlyMessage("👨‍👩‍👧‍👦 👍🏽 🇲🇽"))

    // 4+ emojis or mixed text / plain digits / blank must return empty (normal bubble)
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("😎😎😎😎").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("hola 😎").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("😎!").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("123").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("#*").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("").isEmpty())
    assertTrue(EmojiMessageHelper.parseEmojiOnlyMessage("   ").isEmpty())

    // Display sizing (Telegram standalone proportions)
    assertEquals(96, EmojiMessageHelper.emojiDisplaySizeDp(1))
    assertEquals(64, EmojiMessageHelper.emojiDisplaySizeDp(2))
    assertEquals(48, EmojiMessageHelper.emojiDisplaySizeDp(3))

    // Telegram Animated Emoji codepoint & CDN URL formatting
    assertEquals("1f60e", EmojiMessageHelper.emojiToCodepointSequence("😎"))
    assertEquals("U+1F60E", EmojiMessageHelper.emojiToTelegramUnicodeId("😎"))
    assertEquals("U+2764", EmojiMessageHelper.emojiToTelegramUnicodeId("❤️", includeVs16 = false))
    assertEquals("U+2764-U+FE0F", EmojiMessageHelper.emojiToTelegramUnicodeId("❤️", includeVs16 = true))
    assertEquals("U+1F44D-U+1F3FD", EmojiMessageHelper.emojiToTelegramUnicodeId("👍🏽", includeVs16 = false))
    assertEquals("U+1F44D", EmojiMessageHelper.emojiToTelegramUnicodeId("👍🏽", includeVs16 = false, stripSkinTone = true))
    assertEquals(
      "https://saeedtahmtan.github.io/telemoji/lottie/animated/U+1F60E.json",
      EmojiMessageHelper.buildTelegramLottieUrl("😎")
    )
    assertEquals(
      "https://saeedtahmtan.github.io/telemoji/webp/animated/U+1F60E.webp",
      EmojiMessageHelper.buildTelegramWebpUrl("😎")
    )
    assertTrue(EmojiMessageHelper.hasInteractiveEffect("❤️"))
    assertTrue(EmojiMessageHelper.hasInteractiveEffect("🎉"))
    assertFalse(EmojiMessageHelper.hasInteractiveEffect("🚗"))
    assertEquals(
      "https://raw.githubusercontent.com/ilyhalight/telegram-emoji-effects/master/lottie/U+1F389/0.json",
      EmojiMessageHelper.buildTelegramEffectLottieUrl("🎉")
    )
    assertNull(EmojiMessageHelper.buildTelegramEffectLottieUrl("🚗"))

    val directWebpUrls = TelegramAnimatedEmojiLoader.buildDirectWebpCandidateUrls("😎")
    assertEquals(
      "https://media.githubusercontent.com/media/saeedtahmtan/telemoji/main/webp/animated/U+1F60E_1.webp",
      directWebpUrls.first()
    )
    assertTrue(directWebpUrls.any { it.contains("webp/animated/U+1F60E.webp") })
    val directLottieUrls = TelegramAnimatedEmojiLoader.buildDirectLottieCandidateUrls("😎")
    assertEquals(
      "https://raw.githubusercontent.com/saeedtahmtan/telemoji/main/lottie/animated/U+1F60E_1.json",
      directLottieUrls.first()
    )
    assertTrue(directLottieUrls.any { it.contains("cdn.jsdelivr.net/gh/saeedtahmtan/telemoji@main/lottie/animated/U+1F60E_1.json") })

    // TGS gzip decompression & Lottie validation (rejects Git LFS pointers / HTML)
    val sampleLottie = """{"v":"5.5.2","fr":60,"ip":0,"op":60,"w":512,"h":512,"layers":[]}"""
    val bos = java.io.ByteArrayOutputStream()
    java.util.zip.GZIPOutputStream(bos).use { it.write(sampleLottie.toByteArray(Charsets.UTF_8)) }
    assertEquals(sampleLottie, TelegramAnimatedEmojiLoader.decodeLottieOrTgs(bos.toByteArray()))
    assertEquals(sampleLottie, TelegramAnimatedEmojiLoader.decodeLottieOrTgs(sampleLottie.toByteArray(Charsets.UTF_8)))
    assertNull(TelegramAnimatedEmojiLoader.decodeLottieOrTgs("version https://git-lfs.github.com/spec/v1\n".toByteArray()))

    // Session play-once tracker & interactive effect lookup
    TelegramAnimatedEmojiSession.clearForTest()
    assertTrue(TelegramAnimatedEmojiSession.shouldAutoPlay("msg_emoji_deferred"))
    assertTrue(TelegramAnimatedEmojiSession.shouldAutoPlay("msg_emoji_deferred"))
    TelegramAnimatedEmojiSession.markPlayed("msg_emoji_deferred")
    assertFalse(TelegramAnimatedEmojiSession.shouldAutoPlay("msg_emoji_deferred"))
    assertTrue(TelegramAnimatedEmojiSession.consumeShouldAutoPlay("msg_emoji_1"))
    assertFalse(TelegramAnimatedEmojiSession.consumeShouldAutoPlay("msg_emoji_1"))
    assertTrue(TelegramAnimatedEmojiSession.consumeShouldAutoPlay("msg_emoji_2"))
    TelegramAnimatedEmojiLoader.clearMemoryCacheForTest()
    assertTrue(TelegramAnimatedEmojiLoader.hasAnyInteractiveEffect("❤️"))
    assertEquals(1, TelegramAnimatedEmojiLoader.resolveEffectVariantCount("🎉"))
    assertEquals(
      "https://fonts.gstatic.com/s/e/notoemoji/latest/1f914/lottie.json",
      TelegramAnimatedEmojiLoader.buildNotoLottieCandidateUrls("🤔").first()
    )
    assertEquals(
      "https://fonts.gstatic.com/s/e/notoemoji/latest/2764/lottie.json",
      TelegramAnimatedEmojiLoader.buildNotoLottieCandidateUrls("❤️").first()
    )
    assertEquals(
      "https://fonts.gstatic.com/s/e/notoemoji/latest/1f914/512.webp",
      TelegramAnimatedEmojiLoader.buildNotoWebpCandidateUrls("🤔").first()
    )
  }


  @Test
  fun `status time formatter matches Novedades spec`() {
    val calNow = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 18, 18, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calTodayPm = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 18, 16, 51, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calYesterdayPm = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 17, 17, 58, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }

    assertEquals("16:51", TimeFormatters.formatStatusTime(calTodayPm.timeInMillis, calNow.timeInMillis))
    assertEquals("Ayer 17:58", TimeFormatters.formatStatusTime(calYesterdayPm.timeInMillis, calNow.timeInMillis))
  }

  @Test
  fun `webrtc hd call tuning picks 720p with graceful fallback and enables opus fec`() {
    val hdProfile = com.example.calls.WebRtcCallManager.selectOptimalCaptureProfile(
      listOf(320 to 240, 640 to 480, 1280 to 720, 1920 to 1080)
    )
    assertEquals(1280, hdProfile.width)
    assertEquals(720, hdProfile.height)
    assertEquals(30, hdProfile.fps)

    val fallbackProfile = com.example.calls.WebRtcCallManager.selectOptimalCaptureProfile(
      listOf(320 to 240, 640 to 480, 960 to 540)
    )
    assertEquals(960, fallbackProfile.width)
    assertEquals(540, fallbackProfile.height)

    val rawSdp = listOf(
      "v=0",
      "m=audio 9 UDP/TLS/RTP/SAVPF 111",
      "a=rtpmap:111 opus/48000/2",
      "a=fmtp:111 minptime=10;useinbandfec=0"
    ).joinToString("\r\n")
    val tuned = com.example.calls.WebRtcCallManager.tuneSdpForHdQuality(rawSdp)
    assertTrue(tuned.contains("useinbandfec=1"))
    assertTrue(tuned.contains("usedtx=1"))
    assertTrue(tuned.contains("maxaveragebitrate=48000"))

    val noFmtpSdp = listOf(
      "v=0",
      "a=rtpmap:111 opus/48000/2"
    ).joinToString("\r\n")
    val tunedInserted = com.example.calls.WebRtcCallManager.tuneSdpForHdQuality(noFmtpSdp)
    assertTrue(tunedInserted.contains("a=fmtp:111 "))
    assertTrue(tunedInserted.contains("useinbandfec=1"))
  }

  @Test
  fun `app update checker enforces trusted HTTPS GitHub URLs daily throttling and friendly last checked labels`() {
    assertTrue(
      AppUpdateChecker.isTrustedDownloadUrl(
        "https://github.com/owner/repo/releases/download/v2.8.23/FamiChat.apk"
      )
    )
    assertTrue(
      AppUpdateChecker.isTrustedDownloadUrl(
        "https://objects.githubusercontent.com/github-production-release-asset/123/FamiChat.apk"
      )
    )
    assertFalse(
      AppUpdateChecker.isTrustedDownloadUrl(
        "http://github.com/owner/repo/releases/download/v2.8.23/FamiChat.apk"
      )
    )
    assertFalse(AppUpdateChecker.isTrustedDownloadUrl("https://evil.example.com/FamiChat.apk"))
    assertFalse(AppUpdateChecker.isTrustedDownloadUrl("https://github.com.evil.com/FamiChat.apk"))
    assertFalse(AppUpdateChecker.isTrustedDownloadUrl(""))

    val calNow = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 20, 14, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calToday913 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 20, 9, 13, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val calYesterday1805 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 19, 18, 5, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }

    assertTrue(AppUpdateChecker.shouldAutoCheckForUpdate(0L, calNow.timeInMillis))
    assertFalse(AppUpdateChecker.shouldAutoCheckForUpdate(calToday913.timeInMillis, calNow.timeInMillis))
    assertTrue(
      AppUpdateChecker.shouldAutoCheckForUpdate(
        calNow.timeInMillis - AppUpdateChecker.DAILY_CHECK_INTERVAL_MS - 1_000L,
        calNow.timeInMillis
      )
    )

    assertEquals("", AppUpdateChecker.formatLastCheckedLabel(0L, calNow.timeInMillis))
    assertEquals(
      "Última búsqueda: hoy 9:13",
      AppUpdateChecker.formatLastCheckedLabel(calToday913.timeInMillis, calNow.timeInMillis)
    )
    assertEquals(
      "Última búsqueda: ayer 18:05",
      AppUpdateChecker.formatLastCheckedLabel(calYesterday1805.timeInMillis, calNow.timeInMillis)
    )
  }

  @Test
  fun `release notes bullet parser extracts up to 5 plain text items strips links images code and preserves empty notes`() {
    val markdownNotes = """
      ## Novedades
      - Audio más claro en llamadas ![foto](https://example.com/a.png)
      * Menor uso de batería [detalles](https://github.com/owner/repo)
      • Corrección en el envío de fotos `sendPhoto()`
      - Mejora de inicio https://example.com/info
      - Punto cinco limpio
      - Punto seis que no debe salir
      ```kotlin
      val secret = "ignore me"
      ```
    """.trimIndent()

    val bullets = AppUpdateChecker.parseReleaseNotesBullets(markdownNotes)
    assertEquals(5, bullets.size)
    assertEquals("Audio más claro en llamadas", bullets[0])
    assertEquals("Menor uso de batería", bullets[1])
    assertEquals("Corrección en el envío de fotos", bullets[2])
    assertEquals("Mejora de inicio", bullets[3])
    assertEquals("Punto cinco limpio", bullets[4])
    assertTrue(bullets.none { it.contains("https://") || it.contains("sendPhoto") || it.contains("secret") })

    val plainFallback = """
      Primera línea de mejora
      Segunda línea útil
      https://solo-enlace.example.com
      ![solo imagen](https://example.com/x.png)
      Tercera línea útil
    """.trimIndent()
    assertEquals(
      listOf("Primera línea de mejora", "Segunda línea útil", "Tercera línea útil"),
      AppUpdateChecker.parseReleaseNotesBullets(plainFallback)
    )

    assertTrue(AppUpdateChecker.parseReleaseNotesBullets("").isEmpty())
    assertTrue(AppUpdateChecker.parseReleaseNotesBullets("   \n![img](https://a.com/b.png)\n```code```").isEmpty())

    assertEquals("Sin conexión", AppUpdateChecker.simplifyUpdateErrorMessage("Sin conexión a internet.", false))
    assertEquals("No se pudo descargar", AppUpdateChecker.simplifyUpdateErrorMessage("HTTP 502 error", true))

    val now = 1_700_000_000_000L
    assertTrue(AppUpdateChecker.isUpdatePromptSnoozed(now + AppUpdateChecker.DAILY_CHECK_INTERVAL_MS, now))
    assertFalse(AppUpdateChecker.isUpdatePromptSnoozed(now - 1_000L, now))

    // 10-minute manual check cache reuse
    val upToDate = com.example.util.AppUpdateUiState.UpToDate("2.8.41", 83)
    assertTrue(AppUpdateChecker.shouldReuseRecentManualCheck(now - 5 * 60_000L, upToDate, now))
    assertFalse(AppUpdateChecker.shouldReuseRecentManualCheck(now - 10 * 60_000L, upToDate, now))
    assertFalse(AppUpdateChecker.shouldReuseRecentManualCheck(now - 1_000L, com.example.util.AppUpdateUiState.Idle, now))
    assertFalse(AppUpdateChecker.shouldReuseRecentManualCheck(now - 1_000L, com.example.util.AppUpdateUiState.Error("Sin conexión"), now))
  }

  @Test
  fun `app share helper builds clean FamiChat apk filename without package id`() {
    assertEquals("FamiChat-2.8.40.apk", com.example.util.AppShareHelper.buildShareApkFileName("2.8.40"))
    assertEquals("FamiChat-2.8.40.apk", com.example.util.AppShareHelper.buildShareApkFileName("v2.8.40"))
    assertEquals("FamiChat.apk", com.example.util.AppShareHelper.buildShareApkFileName("   "))
    val generated = com.example.util.AppShareHelper.buildShareApkFileName("2.8.40")
    assertFalse(generated.contains("aistudio", ignoreCase = true))
    assertFalse(generated.contains("nidofamiliar", ignoreCase = true))
  }

  @Test
  fun `switch key verification accepts only switchPin and rejects admin masterPin`() {
    assertTrue(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "2802", activeSwitchPin = "2802"))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "7525", activeSwitchPin = "2802"))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "", activeSwitchPin = "2802"))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "2802", activeSwitchPin = ""))
  }

  @Test
  fun `status photo viewport mapping preserves overlay position and scale across Fit and Crop`() {
    val bundle = com.example.util.StatusOverlayBundle(
      texts = listOf(
        com.example.util.StatusTextOverlay(
          id = "t1",
          text = "Familia",
          xNorm = 0.5f,
          yNorm = 0.3f,
          scale = 1.0f
        )
      ),
      strokes = listOf(
        com.example.util.StatusDrawingStroke(
          id = "s1",
          points = listOf(com.example.util.StatusDrawingPoint(0.5f, 0.35f)),
          strokeWidthNorm = 0.012f
        )
      )
    )

    // 16:9 landscape photo inside 9:16 portrait viewport (ContentScale.Fit with blur)
    val mappedFit = com.example.util.StatusPhotoCanvasRenderer.mapViewportOverlayToPhoto(
      bundle = bundle,
      photoWidth = 1600,
      photoHeight = 900,
      viewportAspectRatio = 9f / 16f,
      useContainWithBlur = true
    )
    // y=0.3 in viewport is near top of letterboxed 16:9 image -> clamped near top (~0.03), scale scaled up (~1.778x)
    assertTrue(mappedFit.texts.first().yNorm < 0.1f)
    assertTrue(mappedFit.texts.first().scale > 1.5f)
    assertTrue(mappedFit.strokes.first().strokeWidthNorm > 0.018f)

    // 3:4 portrait photo inside 9:16 portrait viewport (ContentScale.Crop)
    val mappedCrop = com.example.util.StatusPhotoCanvasRenderer.mapViewportOverlayToPhoto(
      bundle = bundle.copy(
        texts = listOf(
          com.example.util.StatusTextOverlay(
            id = "t2",
            text = "Borde",
            xNorm = 0.9f,
            yNorm = 0.5f,
            scale = 1.0f
          )
        )
      ),
      photoWidth = 1200,
      photoHeight = 1600,
      viewportAspectRatio = 9f / 16f,
      useContainWithBlur = false
    )
    // x=0.9 in viewport maps inward to 0.8 on uncropped 3:4 image and scale shrinks to 0.75
    assertEquals(0.8f, mappedCrop.texts.first().xNorm, 0.02f)
    assertEquals(0.75f, mappedCrop.texts.first().scale, 0.02f)
  }

  @Test
  fun `status batch retry deduplication skips already published draftIds and keeps failed items`() {
    val req1 = com.example.ui.viewmodel.StatusPublishRequest(
      mode = com.example.ui.viewmodel.StatusComposerMode.PHOTO,
      draftId = "draft_a"
    )
    val req2 = com.example.ui.viewmodel.StatusPublishRequest(
      mode = com.example.ui.viewmodel.StatusComposerMode.VIDEO,
      draftId = "draft_b"
    )
    val reqBlank = com.example.ui.viewmodel.StatusPublishRequest(
      mode = com.example.ui.viewmodel.StatusComposerMode.TEXT,
      text = "Hola",
      draftId = ""
    )
    val pending = com.example.ui.viewmodel.FamilyViewModel.filterPendingStatusBatchRequests(
      requests = listOf(req1, req2, reqBlank),
      alreadyPublishedDraftIds = setOf("draft_a")
    )
    assertEquals(listOf(req2, reqBlank), pending)
  }

  @Test
  fun `non video music status duration follows trimmed track length while silent or video keeps default`() {
    val track22s = com.example.util.StatusMusicTrack(
      trackId = "m1",
      title = "Canción",
      artist = "Artista",
      previewUrl = "https://example.com/a.m4a",
      trimDurationSec = 22
    )
    val trackShort = track22s.copy(trimDurationSec = 2)
    assertEquals(22_000L, com.example.ui.components.resolveStatusDisplayDurationMs(isVideo = false, attachedMusic = track22s))
    assertEquals(6_000L, com.example.ui.components.resolveStatusDisplayDurationMs(isVideo = false, attachedMusic = trackShort))
    assertEquals(6_000L, com.example.ui.components.resolveStatusDisplayDurationMs(isVideo = false, attachedMusic = null))
    assertEquals(6_000L, com.example.ui.components.resolveStatusDisplayDurationMs(isVideo = true, attachedMusic = track22s))
    val overTrimTrack = track22s.copy(trimDurationSec = 45)
    assertEquals(30_000L, com.example.ui.components.resolveStatusDisplayDurationMs(isVideo = false, attachedMusic = overTrimTrack))
  }

  @Test
  fun `status video duration and viewer playback strictly enforce 30 second cap`() {
    assertTrue(com.example.util.VideoMediaHelper.isStatusVideoDurationAllowed(1))
    assertTrue(com.example.util.VideoMediaHelper.isStatusVideoDurationAllowed(30))
    assertFalse(com.example.util.VideoMediaHelper.isStatusVideoDurationAllowed(31))
    assertEquals(1.0f, com.example.ui.components.resolveVideoPlaybackProgress(positionMs = 30_000, durationMs = 45_000), 0.001f)
    assertEquals(0.5f, com.example.ui.components.resolveVideoPlaybackProgress(positionMs = 15_000, durationMs = 45_000), 0.001f)
    assertEquals("0:09" to "0:30", com.example.ui.components.resolveStatusTimeLabels(progress = 0.3f, totalDurationMs = 30_000L))
    assertEquals("0:03" to "0:06", com.example.ui.components.resolveStatusTimeLabels(progress = 0.5f, totalDurationMs = 6_000L))
  }

  @Test
  fun `music trimmer window range moves across full waveform width from start to end`() {
    val (left0, right0) = com.example.ui.components.computeTrimmerWindowRange(
      totalWidthPx = 400f,
      strokePadPx = 2f,
      trimStartSec = 0f,
      trimDurationSec = 15,
      totalDurationSec = 30
    )
    assertEquals(2f, left0, 0.01f)
    assertEquals(200f, right0, 0.01f)

    val (leftMid, rightMid) = com.example.ui.components.computeTrimmerWindowRange(
      totalWidthPx = 400f,
      strokePadPx = 2f,
      trimStartSec = 7.5f,
      trimDurationSec = 15,
      totalDurationSec = 30
    )
    assertEquals(101f, leftMid, 0.01f)
    assertEquals(299f, rightMid, 0.01f)

    val (leftEnd, rightEnd) = com.example.ui.components.computeTrimmerWindowRange(
      totalWidthPx = 400f,
      strokePadPx = 2f,
      trimStartSec = 15f,
      trimDurationSec = 15,
      totalDurationSec = 30
    )
    assertEquals(200f, leftEnd, 0.01f)
    assertEquals(398f, rightEnd, 0.01f)
  }

  @Test
  fun `status reply codec formats owner vs responder headers, duration subtitles, and plain text passthrough`() {
    val videoPayload = com.example.util.StatusReplyPayload(
      statusId = "st_42",
      ownerMemberId = "m_hermano",
      ownerName = "Hermano Número Personal",
      kind = com.example.util.StatusReplyKind.VIDEO,
      snippet = "",
      backgroundHex = "#0B141A",
      videoDurationSec = 15
    )
    assertEquals(
      "Tú • Momento",
      com.example.util.StatusReplyCodec.formatQuoteHeaderTitle(videoPayload, activeMemberId = "m_hermano")
    )
    assertEquals(
      "Hermano Número Personal • Momento",
      com.example.util.StatusReplyCodec.formatQuoteHeaderTitle(videoPayload, activeMemberId = "m_yo")
    )
    assertEquals("Video (0:15)", com.example.util.StatusReplyCodec.formatQuoteSubtitle(videoPayload))

    val photoPayload = videoPayload.copy(kind = com.example.util.StatusReplyKind.PHOTO, videoDurationSec = 0)
    assertEquals("Foto", com.example.util.StatusReplyCodec.formatQuoteSubtitle(photoPayload))

    val textPayload = videoPayload.copy(
      kind = com.example.util.StatusReplyKind.TEXT,
      snippet = "Nos vemos a las 6",
      videoDurationSec = 0
    )
    assertEquals("Nos vemos a las 6", com.example.util.StatusReplyCodec.formatQuoteSubtitle(textPayload))
    assertEquals("Mensaje normal", com.example.util.StatusReplyCodec.extractDisplayText("Mensaje normal"))
  }

  @Test
  fun `single device binding detects other phones for members while allowing own device and admin recovery`() {
    val myDevice = "dev_phone_a"
    val otherDevice = "dev_phone_b"

    val freeMember = FamilyMemberEntity(
      id = "m_esposa",
      name = "Tila del Carmen",
      roleLabel = "Esposa",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽",
      activeDeviceId = ""
    )
    assertFalse(com.example.ui.viewmodel.isMemberOccupiedByOtherDevice(freeMember, myDevice))

    val sameDeviceMember = freeMember.copy(activeDeviceId = myDevice, activeDeviceLabel = "Pixel")
    assertFalse(com.example.ui.viewmodel.isMemberOccupiedByOtherDevice(sameDeviceMember, myDevice))

    val otherDeviceMember = freeMember.copy(activeDeviceId = otherDevice, activeDeviceLabel = "Galaxy A54")
    assertTrue(com.example.ui.viewmodel.isMemberOccupiedByOtherDevice(otherDeviceMember, myDevice))

    // Admin profile can always recover via Master PIN regardless of bound device
    val adminOtherDevice = otherDeviceMember.copy(id = "m_papa", isAdmin = true)
    assertFalse(com.example.ui.viewmodel.isMemberOccupiedByOtherDevice(adminOtherDevice, myDevice))
  }

  @Test
  fun `chat date header formatter and chronological grouper format Hoy, Ayer, weekday, and short dates`() {
    val tz = java.util.TimeZone.getTimeZone("America/Mexico_City")
    fun calAt(year: Int, month: Int, day: Int, hour: Int = 12, min: Int = 0): Long {
      return java.util.Calendar.getInstance(tz).apply {
        set(year, month, day, hour, min, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    // Monday 2026-11-30
    val nowMs = calAt(2026, java.util.Calendar.NOVEMBER, 30, 8, 55)
    val todayMorning = calAt(2026, java.util.Calendar.NOVEMBER, 30, 6, 44)
    val yesterdayNight = calAt(2026, java.util.Calendar.NOVEMBER, 29, 19, 26)
    val fridayLastWeek = calAt(2026, java.util.Calendar.NOVEMBER, 27, 15, 0) // 3 days ago -> Viernes
    val tuesdaySixDaysAgo = calAt(2026, java.util.Calendar.NOVEMBER, 24, 11, 20) // 6 days ago -> Martes
    val mondaySevenDaysAgo = calAt(2026, java.util.Calendar.NOVEMBER, 23, 9, 10) // 7 days ago -> 23 nov
    val octPrevYear = calAt(2025, java.util.Calendar.OCTOBER, 14, 18, 0) // prev year -> 14 oct 2025

    assertEquals("Hoy", TimeFormatters.formatChatDateSectionHeader(todayMorning, nowMs, tz))
    assertEquals("Ayer", TimeFormatters.formatChatDateSectionHeader(yesterdayNight, nowMs, tz))
    assertEquals("Viernes", TimeFormatters.formatChatDateSectionHeader(fridayLastWeek, nowMs, tz))
    assertEquals("Martes", TimeFormatters.formatChatDateSectionHeader(tuesdaySixDaysAgo, nowMs, tz))
    assertEquals("23 nov", TimeFormatters.formatChatDateSectionHeader(mondaySevenDaysAgo, nowMs, tz))
    assertEquals("14 oct 2025", TimeFormatters.formatChatDateSectionHeader(octPrevYear, nowMs, tz))
    assertEquals("", TimeFormatters.formatChatDateSectionHeader(0L, nowMs, tz))

    // Unsorted messages across days must be sorted chronologically and grouped into sections
    val mToday2 = com.example.data.model.ChatMessageEntity(
      id = "m4", chatId = "c1", senderId = "u1", text = "buen dia", timestamp = todayMorning
    )
    val mToday1 = com.example.data.model.ChatMessageEntity(
      id = "m3", chatId = "c1", senderId = "u1", text = "en el trabajo", timestamp = calAt(2026, java.util.Calendar.NOVEMBER, 30, 6, 6)
    )
    val mYesterday = com.example.data.model.ChatMessageEntity(
      id = "m2", chatId = "c1", senderId = "u2", text = "ayer noche", timestamp = yesterdayNight
    )
    val mFriday = com.example.data.model.ChatMessageEntity(
      id = "m1", chatId = "c1", senderId = "u1", text = "viernes", timestamp = fridayLastWeek
    )
    val mOld = com.example.data.model.ChatMessageEntity(
      id = "m0", chatId = "c1", senderId = "u2", text = "noviembre", timestamp = mondaySevenDaysAgo
    )

    val sections = com.example.util.ChatDateGrouper.groupByDate(
      messages = listOf(mToday2, mYesterday, mOld, mToday1, mFriday),
      nowMs = nowMs,
      timeZone = tz
    )

    assertEquals(4, sections.size)
    assertEquals(listOf("23 nov", "Viernes", "Ayer", "Hoy"), sections.map { it.headerLabel })
    assertEquals(listOf("m0"), sections[0].messages.map { it.id })
    assertEquals(listOf("m1"), sections[1].messages.map { it.id })
    assertEquals(listOf("m2"), sections[2].messages.map { it.id })
    assertEquals(listOf("m3", "m4"), sections[3].messages.map { it.id })
  }

  @Test
  fun `turn server helper normalizes urls validates credentials and detects custom vs openrelay`() {
    val normalized = com.example.calls.TurnServerHelper.normalizeTurnUrls(
      "global.relay.metered.ca:80\nturns:global.relay.metered.ca:443?transport=tcp ; global.relay.metered.ca:80"
    )
    assertEquals(
      listOf(
        "turn:global.relay.metered.ca:80",
        "turns:global.relay.metered.ca:443?transport=tcp"
      ),
      normalized
    )

    // Default OpenRelay passes with default credentials
    val defaultCheck = com.example.calls.TurnServerHelper.validateTurnConfig(
      com.example.data.local.PreferencesManager.DEFAULT_TURN_URL,
      com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME,
      com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL
    )
    assertTrue(defaultCheck.isValid)
    assertFalse(defaultCheck.isCustomServer)

    // Custom server rejects blank or OpenRelay sample credentials
    val missingCreds = com.example.calls.TurnServerHelper.validateTurnConfig(
      "turn:global.relay.metered.ca:80",
      "",
      ""
    )
    assertFalse(missingCreds.isValid)
    assertTrue(missingCreds.isCustomServer)

    val placeholderCreds = com.example.calls.TurnServerHelper.validateTurnConfig(
      "turn:global.relay.metered.ca:80",
      com.example.data.local.PreferencesManager.DEFAULT_TURN_USERNAME,
      com.example.data.local.PreferencesManager.DEFAULT_TURN_CREDENTIAL
    )
    assertFalse(placeholderCreds.isValid)

    val placeholderDomain = com.example.calls.TurnServerHelper.validateTurnConfig(
      com.example.calls.TurnServerHelper.PRESET_COTURN_URLS,
      "familia_user",
      "clave_segura"
    )
    assertFalse(placeholderDomain.isValid)

    val validCustom = com.example.calls.TurnServerHelper.validateTurnConfig(
      "global.relay.metered.ca:80, turns:global.relay.metered.ca:443?transport=tcp",
      "mi_usuario_metered",
      "mi_clave_secreta"
    )
    assertTrue(validCustom.isValid)
    assertTrue(validCustom.isCustomServer)
    assertEquals(
      "turn:global.relay.metered.ca:80, turns:global.relay.metered.ca:443?transport=tcp",
      validCustom.normalizedUrl
    )
    assertTrue(
      com.example.calls.TurnServerHelper.isUsingCustomTurn(
        validCustom.normalizedUrl,
        "mi_usuario_metered",
        "mi_clave_secreta"
      )
    )
  }

  @Test
  fun `battery optimization helper returns manufacturer specific guidance`() {
    assertTrue(com.example.util.BatteryOptimizationHelper.oemBatteryGuidance("Xiaomi").contains("Inicio automático"))
    assertTrue(com.example.util.BatteryOptimizationHelper.oemBatteryGuidance("samsung").contains("No restringido"))
    assertTrue(com.example.util.BatteryOptimizationHelper.oemBatteryGuidance("motorola").contains("Sin restricciones"))
    assertTrue(com.example.util.BatteryOptimizationHelper.oemBatteryGuidance("HUAWEI").contains("Huawei"))
    assertTrue(com.example.util.BatteryOptimizationHelper.oemBatteryGuidance("Pixel").contains("Sin restricciones"))
  }

  @Test
  fun `webrtc ice restart signal detection and call accepted vs connected flags behave properly`() {
    assertTrue(
      com.example.calls.WebRtcCallManager.isIceRestartRequestSignal(
        com.example.calls.WebRtcCallManager.ICE_RESTART_SIGNAL_MID,
        "${com.example.calls.WebRtcCallManager.ICE_RESTART_SIGNAL_CMD}:1700000000"
      )
    )
    assertFalse(
      com.example.calls.WebRtcCallManager.isIceRestartRequestSignal(
        "0",
        "candidate:1 1 UDP 2122252543 192.168.1.5 54321 typ host"
      )
    )

    val answeredNegotiating = com.example.ui.viewmodel.ActiveCallUiState(
      callId = "c1",
      chatId = "ch1",
      title = "Mamá",
      avatarEmoji = "👩🏽",
      avatarColorHex = "#1A73E8",
      callType = com.example.data.model.CallType.VIDEO,
      isOutgoing = false,
      isAccepted = true,
      isConnected = false
    )
    assertTrue(answeredNegotiating.isAccepted)
    assertFalse(answeredNegotiating.isConnected)
    assertEquals(0, answeredNegotiating.durationSec)
  }

  @Test
  fun `salted SHA-256 PIN verification validates matches rejects mismatches and constantTimePinEquals works`() {
    val saltedHash = com.example.data.local.PreferencesManager.hashPinWithSalt("7525")
    assertTrue(saltedHash.contains(":"))
    assertTrue(com.example.data.local.PreferencesManager.verifyPinAgainstSaltedHash("7525", saltedHash))
    assertFalse(com.example.data.local.PreferencesManager.verifyPinAgainstSaltedHash("2580", saltedHash))
    assertFalse(com.example.data.local.PreferencesManager.verifyPinAgainstSaltedHash("752", saltedHash))
    assertFalse(com.example.data.local.PreferencesManager.verifyPinAgainstSaltedHash("7525", "invalid-hash"))
    assertFalse(com.example.data.local.PreferencesManager.verifyPinAgainstSaltedHash("7525", null))

    assertTrue(com.example.data.local.PreferencesManager.constantTimePinEquals("2580", "2580"))
    assertFalse(com.example.data.local.PreferencesManager.constantTimePinEquals("2580", "2581"))
    assertFalse(com.example.data.local.PreferencesManager.constantTimePinEquals("258", "258"))
  }

  @Test
  fun `link preview helper strictly requires https and ignores cleartext http links`() {
    assertNull(LinkPreviewHelper.extractFirstUrl("Visita http://inseguro.ejemplo.com/ruta"))
    assertEquals(
      "https://seguro.ejemplo.com/familia",
      LinkPreviewHelper.extractFirstUrl("Mira http://inseguro.com o mejor https://seguro.ejemplo.com/familia.")
    )
  }

  @Test
  fun `salted switch pin matches valid code rejects wrong pin and ignores masked placeholder`() {
    val saltedSwitch = com.example.data.local.PreferencesManager.hashPinWithSalt("4913")
    assertTrue(com.example.data.local.PreferencesManager.isSaltedPinHash(saltedSwitch))
    assertTrue(com.example.data.local.PreferencesManager.isValidCloudPinOrHash(saltedSwitch))
    assertTrue(com.example.data.local.PreferencesManager.isValidCloudPinOrHash("4913"))
    assertFalse(com.example.data.local.PreferencesManager.isValidCloudPinOrHash("••••"))
    assertFalse(com.example.data.local.PreferencesManager.isValidCloudPinOrHash("123"))

    assertTrue(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "4913", activeSwitchPin = saltedSwitch))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "0000", activeSwitchPin = saltedSwitch))
    assertFalse(com.example.ui.viewmodel.FamilyViewModel.matchesSwitchKey(entered = "••••", activeSwitchPin = "••••"))
  }

  @Test
  fun `chat sound helper selects audible stream and respects silent vibrate or active call modes`() {
    assertEquals(
      com.example.util.SendSoundStream.MEDIA,
      com.example.util.ChatSoundHelper.selectSendSoundStream(
        ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL,
        audioMode = android.media.AudioManager.MODE_NORMAL,
        mediaVolume = 8,
        notificationVolume = 5
      )
    )
    assertEquals(
      com.example.util.SendSoundStream.NOTIFICATION,
      com.example.util.ChatSoundHelper.selectSendSoundStream(
        ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL,
        audioMode = android.media.AudioManager.MODE_NORMAL,
        mediaVolume = 0,
        notificationVolume = 6
      )
    )
    assertEquals(
      com.example.util.SendSoundStream.NONE,
      com.example.util.ChatSoundHelper.selectSendSoundStream(
        ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL,
        audioMode = android.media.AudioManager.MODE_NORMAL,
        mediaVolume = 0,
        notificationVolume = 0
      )
    )
    assertFalse(
      com.example.util.ChatSoundHelper.shouldPlaySendSound(
        ringerMode = android.media.AudioManager.RINGER_MODE_VIBRATE,
        audioMode = android.media.AudioManager.MODE_NORMAL,
        mediaVolume = 10,
        notificationVolume = 10
      )
    )
    assertFalse(
      com.example.util.ChatSoundHelper.shouldPlaySendSound(
        ringerMode = android.media.AudioManager.RINGER_MODE_SILENT,
        audioMode = android.media.AudioManager.MODE_NORMAL,
        mediaVolume = 10,
        notificationVolume = 10
      )
    )
    assertFalse(
      com.example.util.ChatSoundHelper.shouldPlaySendSound(
        ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL,
        audioMode = android.media.AudioManager.MODE_IN_COMMUNICATION,
        mediaVolume = 10,
        notificationVolume = 10
      )
    )
  }

  @Test
  fun `member visibility helper enforces mutual isolation between restricted profile and assigned admin only`() {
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

    // Symmetric member visibility (Option A: only self + assigned admin José Manuel)
    assertTrue(com.example.util.MemberVisibilityHelper.canMembersInteract(isolatedMember, isolatedMember))
    assertTrue(com.example.util.MemberVisibilityHelper.canMembersInteract(isolatedMember, joseManuel))
    assertFalse(com.example.util.MemberVisibilityHelper.canMembersInteract(isolatedMember, otherAdmin))
    assertFalse(com.example.util.MemberVisibilityHelper.canMembersInteract(isolatedMember, normalMember))

    assertTrue(com.example.util.MemberVisibilityHelper.canMembersInteract(joseManuel, isolatedMember))
    assertFalse(com.example.util.MemberVisibilityHelper.canMembersInteract(otherAdmin, isolatedMember))
    assertFalse(com.example.util.MemberVisibilityHelper.canMembersInteract(normalMember, isolatedMember))
    assertTrue(com.example.util.MemberVisibilityHelper.canMembersInteract(normalMember, otherAdmin))

    // Admin panel visibility & management: secondary admins cannot see/edit/delete isolated profiles
    assertTrue(com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(joseManuel, isolatedMember, isCallerFamilyOwner = true))
    assertTrue(com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(joseManuel, isolatedMember, isCallerFamilyOwner = false))
    assertFalse(com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(otherAdmin, isolatedMember, isCallerFamilyOwner = false))
    assertTrue(com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(otherAdmin, normalMember, isCallerFamilyOwner = false))
    assertFalse(com.example.util.MemberVisibilityHelper.canManageMemberInAdmin(normalMember, normalMember, isCallerFamilyOwner = false))

    // Forced status audience for isolated profiles
    assertEquals(
      listOf("m_jose"),
      com.example.util.MemberVisibilityHelper.effectiveStatusAudienceForMember(isolatedMember, null)
    )
    assertEquals(
      listOf("m_jose"),
      com.example.util.MemberVisibilityHelper.effectiveStatusAudienceForMember(isolatedMember, listOf("m_hijo", "m_otro_admin"))
    )
    assertNull(
      com.example.util.MemberVisibilityHelper.effectiveStatusAudienceForMember(normalMember, null)
    )
  }

  @Test
  fun `memberToMap omits restrictedToMemberId for normal profiles and deletes only when clearing`() {
    val normal = FamilyMemberEntity(
      id = "member_marcos",
      name = "Marcos",
      roleLabel = "Hijo",
      isAdmin = false,
      avatarColorHex = "#1A73E8",
      avatarEmoji = "🧑🏽",
      restrictedToMemberId = ""
    )
    val createNormalMap = com.example.data.remote.FirestoreMappers.memberToMap(
      member = normal,
      memberUids = listOf("uid_owner"),
      authorUid = "uid_owner",
      isCreate = true
    )
    assertFalse(createNormalMap.containsKey("restrictedToMemberId"))

    val updateNormalMap = com.example.data.remote.FirestoreMappers.memberToMap(
      member = normal,
      memberUids = listOf("uid_owner"),
      authorUid = "uid_owner",
      isCreate = false,
      clearRestrictedTo = false
    )
    assertFalse(updateNormalMap.containsKey("restrictedToMemberId"))

    val isolated = normal.copy(restrictedToMemberId = "m_jose")
    val createIsolatedMap = com.example.data.remote.FirestoreMappers.memberToMap(
      member = isolated,
      memberUids = listOf("uid_owner"),
      authorUid = "uid_owner",
      isCreate = true
    )
    assertEquals("m_jose", createIsolatedMap["restrictedToMemberId"])

    val clearMap = com.example.data.remote.FirestoreMappers.memberToMap(
      member = normal,
      memberUids = listOf("uid_owner"),
      authorUid = "uid_owner",
      isCreate = false,
      clearRestrictedTo = true
    )
    assertTrue(clearMap.containsKey("restrictedToMemberId"))
  }

  @Test
  fun `turn server helper filters RFC 6666 discard IPv6 addresses prioritizes IPv4 and prefers port 443`() {
    val discardAddr = java.net.InetAddress.getByName("100::1")
    val validV6 = java.net.InetAddress.getByName("2606:4700:4700::1111")
    val validV4 = java.net.InetAddress.getByName("159.203.10.20")

    assertTrue(com.example.calls.TurnServerHelper.isDiscardIpv6(discardAddr))
    assertFalse(com.example.calls.TurnServerHelper.isDiscardIpv6(validV6))
    assertFalse(com.example.calls.TurnServerHelper.isDiscardIpv6(validV4))

    val prioritizedAddrs = com.example.calls.TurnServerHelper.prioritizeUsableAddresses(
      listOf(discardAddr, validV6, validV4)
    )
    assertEquals(listOf(validV4, validV6), prioritizedAddrs)

    val endpoints = com.example.calls.TurnServerHelper.normalizeTurnUrls(
      "turn:openrelay.metered.ca:80, turn:openrelay.metered.ca:443, turns:openrelay.metered.ca:443?transport=tcp"
    ).mapNotNull(com.example.calls.TurnServerHelper::parseTurnEndpoint)
    val ordered = com.example.calls.TurnServerHelper.prioritizeEndpointsForProbe(endpoints)
    assertEquals(443, ordered.first().port)
    assertTrue(ordered.first().isTls)
    assertEquals(80, ordered.last().port)
  }

  @Test
  fun `isolated access code is deterministic, hides isolated profiles from public selector, and matches normalized input`() {
    val jose = FamilyMemberEntity(
      id = "m_jose",
      name = "José Manuel",
      roleLabel = "Papá",
      isAdmin = true,
      avatarColorHex = "#1A5FD4",
      avatarEmoji = "👨🏽"
    )
    val normal = FamilyMemberEntity(
      id = "m_elena",
      name = "Elena",
      roleLabel = "Hija",
      isAdmin = false,
      avatarColorHex = "#0E7C66",
      avatarEmoji = "👧🏽",
      restrictedToMemberId = ""
    )
    val isolated = FamilyMemberEntity(
      id = "m_marcos",
      name = "Marcos",
      roleLabel = "Contacto",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "🧑🏽",
      restrictedToMemberId = "m_jose"
    )

    assertTrue(com.example.util.MemberVisibilityHelper.isMemberEligibleForPublicSelector(jose))
    assertTrue(com.example.util.MemberVisibilityHelper.isMemberEligibleForPublicSelector(normal))
    assertFalse(com.example.util.MemberVisibilityHelper.isMemberEligibleForPublicSelector(isolated))

    val code = com.example.util.MemberVisibilityHelper.computeIsolatedAccessCode(
      familyId = "fam_abc123",
      memberId = isolated.id,
      restrictedToMemberId = isolated.restrictedToMemberId
    )
    assertEquals(6, code.length)
    assertEquals(
      code,
      com.example.util.MemberVisibilityHelper.computeIsolatedAccessCode(
        familyId = "fam_abc123",
        memberId = isolated.id,
        restrictedToMemberId = isolated.restrictedToMemberId
      )
    )
    assertEquals(
      "",
      com.example.util.MemberVisibilityHelper.computeIsolatedAccessCode("fam_abc123", normal.id, normal.restrictedToMemberId)
    )

    assertTrue(com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode("fam_abc123", isolated, code))
    assertTrue(
      com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode(
        "fam_abc123",
        isolated,
        " ${code.lowercase().take(3)}-${code.lowercase().drop(3)} "
      )
    )
    assertFalse(com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode("fam_abc123", isolated, "ZZZZZZ"))
    assertFalse(com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode("fam_other", isolated, code))
    assertFalse(com.example.util.MemberVisibilityHelper.matchesIsolatedAccessCode("fam_abc123", normal, code))
  }

  @Test
  fun `ephemeral message visibility respects disabled 24h and 7d deadlines`() {
    val now = 1_750_000_000_000L
    val hourMs = 3_600_000L
    val freshMsg = com.example.data.model.ChatMessageEntity(
      id = "msg_fresh",
      chatId = "chat_ephemeral",
      senderId = "m_papa",
      text = "Hola",
      timestamp = now - 2L * hourMs
    )
    val expired24Msg = freshMsg.copy(
      id = "msg_old_25h",
      timestamp = now - 25L * hourMs
    )
    val old6DaysMsg = freshMsg.copy(
      id = "msg_old_6d",
      timestamp = now - 144L * hourMs
    )
    val expired8DaysMsg = freshMsg.copy(
      id = "msg_old_8d",
      timestamp = now - 192L * hourMs
    )
    val deletedExpiredMsg = expired8DaysMsg.copy(
      id = "msg_deleted_8d",
      type = com.example.data.model.MessageType.DELETED
    )

    // TTL = 0 (disabled): all visible
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        expired8DaysMsg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 0, nowMs = now
      )
    )
    // TTL = 24h
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        freshMsg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 24, nowMs = now
      )
    )
    assertFalse(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        expired24Msg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 24, nowMs = now
      )
    )
    // TTL = 168h (7 days)
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        old6DaysMsg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 168, nowMs = now
      )
    )
    assertFalse(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        expired8DaysMsg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 168, nowMs = now
      )
    )
    // Deleted tombstone messages stay unaffected
    assertTrue(
      com.example.ui.viewmodel.FamilyViewModel.isMessageVisibleForMember(
        deletedExpiredMsg, "m_mama", emptyMap(), emptySet(), ephemeralTtlHours = 24, nowMs = now
      )
    )
  }

  @Test
  fun `member claim and write guards block cross-UID hijacks and non-retryable Firestore errors stop retries`() {
    val myUid = "uid_mama"
    val otherUid = "uid_hermano"
    val myDevice = "dev_mama"
    val otherDevice = "dev_hermano"

    val unclaimed = FamilyMemberEntity(
      id = "member_680cc9bf",
      name = "Mamá",
      roleLabel = "Mamá",
      isAdmin = false,
      avatarColorHex = "#6B4FD8",
      avatarEmoji = "👩🏽"
    )
    assertFalse(
      com.example.ui.viewmodel.isMemberOccupiedOrClaimedByOther(
        member = unclaimed,
        currentDeviceId = myDevice,
        currentUserId = myUid,
        isCallerAdmin = false
      )
    )

    // Same device or cleared activeDeviceId, but linked to another auth UID -> blocked for non-admin
    val claimedByOtherUid = unclaimed.copy(
      linkedAuthUid = otherUid,
      activeDeviceId = ""
    )
    assertTrue(
      com.example.ui.viewmodel.isMemberOccupiedOrClaimedByOther(
        member = claimedByOtherUid,
        currentDeviceId = myDevice,
        currentUserId = myUid,
        isCallerAdmin = false
      )
    )
    // Own UID on same or cleared device is allowed
    val claimedBySelf = unclaimed.copy(linkedAuthUid = myUid, activeDeviceId = "")
    assertFalse(
      com.example.ui.viewmodel.isMemberOccupiedOrClaimedByOther(
        member = claimedBySelf,
        currentDeviceId = myDevice,
        currentUserId = myUid,
        isCallerAdmin = false
      )
    )
    // Admin profile / caller admin is exempt unless occupied on another device
    assertFalse(
      com.example.ui.viewmodel.isMemberOccupiedOrClaimedByOther(
        member = claimedByOtherUid,
        currentDeviceId = myDevice,
        currentUserId = myUid,
        isCallerAdmin = true
      )
    )
    assertTrue(
      com.example.ui.viewmodel.isMemberOccupiedOrClaimedByOther(
        member = claimedByOtherUid.copy(activeDeviceId = otherDevice),
        currentDeviceId = myDevice,
        currentUserId = myUid,
        isCallerAdmin = true
      )
    )

    val family = com.example.data.model.FamilySpace(
      id = "fam_1a14a486df58",
      name = "Familia",
      inviteCode = "FAM123",
      ownerUid = "uid_owner",
      adminUids = listOf("uid_owner"),
      memberUids = listOf("uid_owner", myUid),
      masterPin = "1234",
      switchPin = "5678"
    )
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(unclaimed, family, myUid))
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(claimedBySelf, family, myUid))
    assertFalse(com.example.ui.viewmodel.canWriteMemberProfileDoc(claimedByOtherUid, family, myUid))
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(claimedByOtherUid, family, "uid_owner"))
    // Non-member UID in family cannot write even if unclaimed
    assertFalse(com.example.ui.viewmodel.canWriteMemberProfileDoc(unclaimed, family, "uid_stranger"))

    // Normal member claimed by otherUid allows second admin, while restricted profile claimed by otherUid blocks ordinary admin (only owner or linked owner can write)
    val familyWithSecondAdmin = family.copy(
      adminUids = listOf("uid_owner", myUid),
      memberUids = listOf("uid_owner", myUid, otherUid)
    )
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(claimedByOtherUid, familyWithSecondAdmin, myUid))
    val restrictedClaimedByOther = claimedByOtherUid.copy(restrictedToMemberId = "m_papa")
    assertFalse(com.example.ui.viewmodel.canWriteMemberProfileDoc(restrictedClaimedByOther, familyWithSecondAdmin, myUid))
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(restrictedClaimedByOther, familyWithSecondAdmin, otherUid))
    assertTrue(com.example.ui.viewmodel.canWriteMemberProfileDoc(restrictedClaimedByOther, familyWithSecondAdmin, "uid_owner"))
    // Unloaded family (null) must block member profile writes until family membership is verified
    assertFalse(com.example.ui.viewmodel.canWriteMemberProfileDoc(unclaimed, null, myUid))
    assertFalse(com.example.ui.viewmodel.canWriteMemberProfileDoc(claimedBySelf, null, myUid))
  }

  @Test
  fun `emoji catalog covers all standard categories searches bilingual tags and deletes grapheme clusters cleanly`() {
    assertTrue("Catalog must contain hundreds of emojis", com.example.util.EmojiCatalog.totalCount >= 700)
    assertEquals(8, com.example.util.EmojiCatalog.sections.size)
    assertTrue(com.example.util.EmojiCatalog.sections.all { it.items.isNotEmpty() })

    val heartResults = com.example.util.EmojiCatalog.search("corazon").map { it.emoji }
    assertTrue("Accent-insensitive search for corazon must find ❤️", "❤️" in heartResults)

    val flagResults = com.example.util.EmojiCatalog.search("mexico").map { it.emoji }
    assertTrue("Search for mexico must find 🇲🇽", "🇲🇽" in flagResults)

    val familyText = "Hola 👨‍👩‍👧‍👦"
    val (afterFamilyDelete, nextCursor) = com.example.util.EmojiCatalog.deleteGraphemeBeforeCursor(
      text = familyText,
      selectionStart = familyText.length,
      selectionEnd = familyText.length
    )
    assertEquals("Hola ", afterFamilyDelete)
    assertEquals(5, nextCursor)

    val merged = com.example.util.RecentEmojiStore.mergeRecent(listOf("😂", "❤️", "🎉"), "🎉")
    assertEquals(listOf("🎉", "😂", "❤️"), merged)
  }

  @Test
  fun `webrtc openrelay turn builder prioritizes port 80 and tcp 443 while preserving custom turn servers`() {
    val openRelayUris = com.example.calls.WebRtcCallManager.buildTurnServerUris(
      com.example.data.local.PreferencesManager.DEFAULT_TURN_URL
    )
    assertTrue(openRelayUris.contains("turn:openrelay.metered.ca:80"))
    assertTrue(openRelayUris.contains("turn:openrelay.metered.ca:80?transport=tcp"))
    assertTrue(openRelayUris.contains("turn:openrelay.metered.ca:443?transport=tcp"))
    assertTrue(openRelayUris.contains("turns:openrelay.metered.ca:443?transport=tcp"))
    assertEquals("turn:openrelay.metered.ca:80", openRelayUris.first())

    val customUris = com.example.calls.WebRtcCallManager.buildTurnServerUris(
      "global.relay.metered.ca:80, turns:global.relay.metered.ca:443?transport=tcp"
    )
    assertEquals(
      listOf("turn:global.relay.metered.ca:80", "turns:global.relay.metered.ca:443?transport=tcp"),
      customUris
    )
  }

  @Test
  fun `resolveCallTargetMemberIds isolates virtual direct chats instead of ringing entire family`() {
    val papa = FamilyMemberEntity("m_papa", "Papá", "Papá", true, "#1A73E8", "👨🏽")
    val mama = FamilyMemberEntity("m_mama", "Mamá", "Mamá", false, "#6B4FD8", "👩🏽")
    val hijo1 = FamilyMemberEntity("m_hijo1", "Cristopher", "Hijo", false, "#C94521", "🧑🏽")
    val hijo2 = FamilyMemberEntity("m_hijo2", "Mateo", "Hijo", false, "#0E7C66", "👦🏽")
    val all = listOf(papa, mama, hijo1, hijo2)

    val targets = com.example.ui.viewmodel.FamilyViewModel.resolveCallTargetMemberIds(
      chatId = "virtual_direct_m_mama",
      meId = "m_hijo1",
      chat = null,
      allMembers = all
    )
    assertEquals(listOf("m_mama"), targets)

    val familyCloudTurn = com.example.data.model.FamilySpace(
      id = "fam_1",
      turnUrl = "turn:global.relay.metered.ca:80",
      turnUsername = "u_fam",
      turnCredential = "p_fam"
    )
    assertEquals("turn:global.relay.metered.ca:80", familyCloudTurn.turnUrl)
    assertEquals("u_fam", familyCloudTurn.turnUsername)
    assertEquals("p_fam", familyCloudTurn.turnCredential)
  }

  @Test
  fun `resolveCallBackTarget resolves real remote member instead of calling self or whole family`() {
    val papa = FamilyMemberEntity("m_papa", "Papá", "Papá", true, "#1A73E8", "👨🏽")
    val mama = FamilyMemberEntity("m_mama", "Mamá", "Mamá", false, "#6B4FD8", "👩🏽")
    val hijo1 = FamilyMemberEntity("m_hijo1", "Cristopher", "Hijo", false, "#C94521", "🧑🏽")
    val all = listOf(papa, mama, hijo1)

    // When Papá called Cristopher using Cristopher's virtual_direct chatId,
    // Cristopher calling back from Calls tab must resolve Papá, not self!
    val incomingFromPapa = com.example.data.model.CallRecordEntity(
      id = "call_1",
      chatId = "virtual_direct_m_hijo1",
      title = "Cristopher",
      callerId = "m_papa",
      avatarColorHex = "#C94521",
      avatarEmoji = "🧑🏽",
      callType = com.example.data.model.CallType.VIDEO,
      direction = com.example.data.model.CallDirection.INCOMING,
      durationSec = 0,
      timestamp = 1_700_000_000_000L,
      targetMemberIdsJson = "[\"m_hijo1\"]"
    )
    val backToPapa = com.example.ui.viewmodel.FamilyViewModel.resolveCallBackTarget(
      call = incomingFromPapa,
      meId = "m_hijo1",
      chats = emptyList(),
      allMembers = all
    )
    assertEquals("virtual_direct_m_papa", backToPapa.chatId)
    assertEquals("Papá", backToPapa.title)

    // Guard: dialing a virtual_direct pointing to self must return emptyList instead of entire family
    val selfVirtual = com.example.ui.viewmodel.FamilyViewModel.resolveCallTargetMemberIds(
      chatId = "virtual_direct_m_hijo1",
      meId = "m_hijo1",
      chat = null,
      allMembers = all
    )
    assertEquals(emptyList<String>(), selfVirtual)
  }

  @Test
  fun `webrtc validates positive remote video frame dimensions before dismissing placeholder`() {
    assertFalse(com.example.calls.WebRtcCallManager.isValidRemoteVideoFrameSize(0, 0))
    assertFalse(com.example.calls.WebRtcCallManager.isValidRemoteVideoFrameSize(1280, 0))
    assertFalse(com.example.calls.WebRtcCallManager.isValidRemoteVideoFrameSize(0, 720))
    assertTrue(com.example.calls.WebRtcCallManager.isValidRemoteVideoFrameSize(1280, 720))
  }

  @Test
  fun `call privacy policy enforces everyone, admins only, and selected members and roundtrips via codec`() {
    val everyone = com.example.calls.CallPrivacyPolicy(mode = com.example.calls.CallPrivacyMode.EVERYONE)
    assertTrue(everyone.isCallerAllowed("m_hijo", callerIsAdmin = false))
    assertTrue(everyone.isCallerAllowed("m_papa", callerIsAdmin = true))
    assertEquals("Todos en la familia", everyone.summaryLabel())

    val adminsOnly = com.example.calls.CallPrivacyPolicy(mode = com.example.calls.CallPrivacyMode.ADMINS_ONLY)
    assertFalse(adminsOnly.isCallerAllowed("m_hijo", callerIsAdmin = false))
    assertTrue(adminsOnly.isCallerAllowed("m_papa", callerIsAdmin = true))
    assertEquals("Solo administradores", adminsOnly.summaryLabel())

    val selected = com.example.calls.CallPrivacyPolicy(
      mode = com.example.calls.CallPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = setOf("m_mama", "m_papa")
    )
    assertTrue(selected.isCallerAllowed("m_mama", callerIsAdmin = false))
    assertFalse(selected.isCallerAllowed("m_hijo", callerIsAdmin = false))
    assertEquals("2 familiares elegidos", selected.summaryLabel())

    val mapEncoded = com.example.calls.CallPrivacyAndScheduleCodec.encodePrivacyMap(
      mapOf("m_cris" to adminsOnly, "m_mama" to selected)
    )
    val mapDecoded = com.example.calls.CallPrivacyAndScheduleCodec.decodePrivacyMap(mapEncoded)
    assertEquals(com.example.calls.CallPrivacyMode.ADMINS_ONLY, mapDecoded["m_cris"]?.mode)
    assertEquals(setOf("m_mama", "m_papa"), mapDecoded["m_mama"]?.allowedMemberIds)

    val scheduleItem = com.example.calls.ScheduledCallItem(
      id = "sched_1",
      ownerMemberId = "m_cris",
      targetChatId = "virtual_direct_m_mama",
      targetTitle = "Mamá",
      targetEmoji = "👩🏽",
      targetColorHex = "#6B4FD8",
      callType = com.example.data.model.CallType.VIDEO,
      scheduledAtMs = 1_800_000_000_000L,
      note = "Avisar llegada"
    )
    val schedJson = com.example.calls.CallPrivacyAndScheduleCodec.encodeScheduledCalls(listOf(scheduleItem))
    val schedDecoded = com.example.calls.CallPrivacyAndScheduleCodec.decodeScheduledCalls(schedJson)
    assertEquals(listOf(scheduleItem), schedDecoded)
  }

  @Test
  fun `moments privacy policy and muted members codec roundtrip and filter unviewed statuses`() {
    val everyone = com.example.util.MomentsPrivacyPolicy(mode = com.example.util.MomentsPrivacyMode.EVERYONE)
    assertEquals(null, everyone.toAudienceMemberIdsOrNull("m_me"))
    assertEquals("Toda la familia", everyone.summaryLabel())

    val selected = com.example.util.MomentsPrivacyPolicy(
      mode = com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = setOf("m_mama", "m_me", "m_hijo")
    )
    assertEquals(listOf("m_hijo", "m_mama"), selected.toAudienceMemberIdsOrNull("m_me"))

    val onlyOne = com.example.util.MomentsPrivacyPolicy(
      mode = com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = setOf("m_mama")
    )
    assertEquals("1 familiar elegido", onlyOne.summaryLabel())

    val solo = com.example.util.MomentsPrivacyPolicy(
      mode = com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS,
      allowedMemberIds = emptySet()
    )
    assertEquals("Solo yo", solo.summaryLabel())

    val encodedPrivacy = com.example.util.MomentsPreferencesCodec.encodePrivacyMap(
      mapOf("m_me" to selected, "m_mama" to everyone)
    )
    val decodedPrivacy = com.example.util.MomentsPreferencesCodec.decodePrivacyMap(encodedPrivacy)
    assertEquals(com.example.util.MomentsPrivacyMode.SELECTED_MEMBERS, decodedPrivacy["m_me"]?.mode)
    assertEquals(setOf("m_mama", "m_me", "m_hijo"), decodedPrivacy["m_me"]?.allowedMemberIds)
    assertEquals(com.example.util.MomentsPrivacyMode.EVERYONE, decodedPrivacy["m_mama"]?.mode)

    val encodedMuted = com.example.util.MomentsPreferencesCodec.encodeMutedMembersMap(
      mapOf("m_me" to setOf("m_papa", "m_hijo"))
    )
    val decodedMuted = com.example.util.MomentsPreferencesCodec.decodeMutedMembersMap(encodedMuted)
    assertEquals(setOf("m_papa", "m_hijo"), decodedMuted["m_me"])

    val now = 1_700_000_000_000L
    val statuses = listOf(
      com.example.data.model.FamilyStatusEntity(
        id = "st_mine",
        memberId = "m_me",
        text = "Mio",
        createdAt = now,
        expiresAt = now + 86_400_000L
      ),
      com.example.data.model.FamilyStatusEntity(
        id = "st_mama",
        memberId = "m_mama",
        text = "Hola",
        createdAt = now,
        expiresAt = now + 86_400_000L
      ),
      com.example.data.model.FamilyStatusEntity(
        id = "st_papa_muted",
        memberId = "m_papa",
        text = "Silenciado",
        createdAt = now,
        expiresAt = now + 86_400_000L
      )
    )
    assertEquals(
      2,
      com.example.util.MomentsPreferencesCodec.countUnviewedFamilyStatuses(
        statuses = statuses,
        activeMemberId = "m_me",
        mutedAuthorIds = emptySet()
      )
    )
    assertEquals(
      1,
      com.example.util.MomentsPreferencesCodec.countUnviewedFamilyStatuses(
        statuses = statuses,
        activeMemberId = "m_me",
        mutedAuthorIds = setOf("m_papa")
      )
    )
  }
}

