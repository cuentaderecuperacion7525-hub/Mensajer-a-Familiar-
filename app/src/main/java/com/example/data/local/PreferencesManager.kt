package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.FamilyMemberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nidofamiliar_prefs")

enum class AppThemeMode(val key: String, val label: String) {
    LIGHT("light", "Claro"),
    DARK("dark", "Oscuro"),
    SYSTEM("system", "Automático");

    companion object {
        fun fromKey(raw: String?): AppThemeMode? = entries.find { it.key == raw }
    }
}

enum class AppFontScale(val key: String, val label: String, val multiplier: Float) {
    SMALL("small", "Pequeño", 0.90f),
    NORMAL("normal", "Normal", 1.00f),
    LARGE("large", "Grande", 1.15f);

    companion object {
        fun fromKey(raw: String?): AppFontScale = entries.find { it.key == raw } ?: NORMAL
        fun fromStep(step: Int): AppFontScale = when (step.coerceIn(0, 2)) {
            0 -> SMALL
            2 -> LARGE
            else -> NORMAL
        }
    }

    val stepIndex: Int
        get() = when (this) {
            SMALL -> 0
            NORMAL -> 1
            LARGE -> 2
        }
}

data class BootDisplayPrefs(
    val themeMode: AppThemeMode,
    val fontScale: AppFontScale,
    val fromFastCache: Boolean
)

data class InitialSessionSnapshot(
    val activeFamilyId: String?,
    val activeMemberId: String?,
    val cachedFamilyId: String?,
    val cachedMembers: List<FamilyMemberEntity>
)

class PreferencesManager(private val context: Context) {
    companion object {
        private const val BOOT_DISPLAY_PREFS_NAME = "famichat_boot_display_prefs"
        private const val BOOT_KEY_THEME_MODE = "theme_mode"
        private const val BOOT_KEY_FONT_SCALE = "font_scale"

        private const val BOOT_SESSION_PREFS_NAME = "famichat_boot_session_prefs"
        private const val BOOT_SESSION_KEY_INITIALIZED = "initialized"
        private const val BOOT_SESSION_KEY_FAMILY_ID = "active_family_id"
        private const val BOOT_SESSION_KEY_MEMBER_ID = "active_member_id"
        private const val BOOT_SESSION_KEY_CACHED_MEMBERS_JSON = "cached_members_json"
        private const val BOOT_SESSION_KEY_BLOCKED_MAP_JSON = "blocked_members_map_json"
        private const val BOOT_SESSION_KEY_NOTIF_ENABLED = "notifications_enabled"
        private const val BOOT_SESSION_KEY_MUTED_CHATS_JSON = "muted_chat_ids_json"
        private const val BOOT_SESSION_KEY_HIDE_LOCKSCREEN_NOTIF = "hide_lockscreen_notif_content"
        private const val BOOT_SESSION_KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val BOOT_SESSION_KEY_CALL_PRIVACY_MAP_JSON = "call_privacy_map_json"

        private const val DEVICE_PREFS_NAME = "famichat_device_prefs"
        private const val DEVICE_KEY_INSTALLATION_ID = "device_installation_id"
        private const val DEVICE_KEY_BOUND_FAMILY_PREFIX = "bound_flag_"
        private const val DEVICE_KEY_ISOLATED_LOCK_PREFIX = "isolated_lock_"
        private const val DEVICE_KEY_PIN_FAILED_ATTEMPTS = "pin_failed_attempts"
        private const val DEVICE_KEY_PIN_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"

        private val KEY_MASTER_PIN = stringPreferencesKey("master_pin")
        private val KEY_SWITCH_PIN = stringPreferencesKey("switch_pin")
        private val KEY_MASTER_PIN_HASH = stringPreferencesKey("master_pin_hash")
        private val KEY_SWITCH_PIN_HASH = stringPreferencesKey("switch_pin_hash")
        private val KEY_ACTIVE_MEMBER_ID = stringPreferencesKey("active_member_id")
        private val KEY_ACTIVE_FAMILY_ID = stringPreferencesKey("active_family_id")
        private val KEY_IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        private val KEY_UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_CHAT_WALLPAPERS_JSON = stringPreferencesKey("chat_wallpapers_json")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
        private val KEY_LAST_NOTIFIED_MSG_TS = longPreferencesKey("last_notified_msg_ts")
        private val KEY_PINNED_CHAT_IDS_JSON = stringPreferencesKey("pinned_chat_ids_json")
        private val KEY_MUTED_CHAT_IDS_JSON = stringPreferencesKey("muted_chat_ids_json")
        private val KEY_CHAT_NOTIFICATION_TONES_JSON = stringPreferencesKey("chat_notification_tones_json")
        private val KEY_TURN_URL = stringPreferencesKey("turn_server_url")
        private val KEY_TURN_USERNAME = stringPreferencesKey("turn_server_username")
        private val KEY_TURN_CREDENTIAL = stringPreferencesKey("turn_server_credential")
        private val KEY_LAST_SYNCED_UIDS_HASH = stringPreferencesKey("last_synced_uids_hash")
        private val KEY_CHAT_CLEARED_AT_JSON = stringPreferencesKey("chat_cleared_at_json")
        private val KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON = stringPreferencesKey("locally_hidden_message_keys_json")
        private val KEY_CACHED_MEMBERS_JSON = stringPreferencesKey("cached_members_json")
        private val KEY_SHOW_LAST_SEEN_MAP_JSON = stringPreferencesKey("show_last_seen_map_json")
        private val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        private val KEY_UPDATE_SNOOZED_UNTIL = longPreferencesKey("update_snoozed_until")
        private val KEY_VERSION_HISTORY_CACHE_JSON = stringPreferencesKey("version_history_cache_json")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_FONT_SCALE = stringPreferencesKey("font_scale")
        private val KEY_REALTIME_BACKGROUND_SERVICE = booleanPreferencesKey("realtime_background_service_enabled")
        private val KEY_FAVORITE_STATUS_MUSIC_JSON = stringPreferencesKey("favorite_status_music_json")
        private val KEY_BLOCKED_MEMBERS_MAP_JSON = stringPreferencesKey("blocked_members_map_json")
        private val KEY_HIDE_LOCKSCREEN_NOTIF_CONTENT = booleanPreferencesKey("hide_lockscreen_notif_content")
        private val KEY_BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        private val KEY_EPHEMERAL_CHAT_TTL_JSON = stringPreferencesKey("ephemeral_chat_ttl_json")
        private val KEY_CALL_PRIVACY_MAP_JSON = stringPreferencesKey("call_privacy_map_json")
        private val KEY_CALL_LOG_CLEARED_AT_JSON = stringPreferencesKey("call_log_cleared_at_json")
        private val KEY_SCHEDULED_CALLS_JSON = stringPreferencesKey("scheduled_calls_json")
        private val KEY_MOMENTS_PRIVACY_MAP_JSON = stringPreferencesKey("moments_privacy_map_json")
        private val KEY_MUTED_MOMENTS_MEMBERS_MAP_JSON = stringPreferencesKey("muted_moments_members_map_json")
        const val DEFAULT_PIN = "7525"
        const val DEFAULT_SWITCH_PIN = "2580"
        const val MAX_PIN_ATTEMPTS = 5
        const val PIN_LOCKOUT_DURATION_MS = 30_000L
        const val DEFAULT_TURN_URL = "turn:openrelay.metered.ca:443, turns:openrelay.metered.ca:443?transport=tcp"
        const val DEFAULT_TURN_USERNAME = "openrelayproject"
        const val DEFAULT_TURN_CREDENTIAL = "openrelayproject"

        fun chatClearedAtKey(memberId: String, chatId: String): String = "$memberId::$chatId"
        fun hiddenMessageKey(memberId: String, messageId: String): String = "$memberId::$messageId"

        fun hashPinWithSalt(
            pin: String,
            saltBytes: ByteArray = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        ): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256").apply {
                update(saltBytes)
                update(pin.toByteArray(Charsets.UTF_8))
            }.digest()
            val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
            val hashHex = digest.joinToString("") { "%02x".format(it) }
            return "$saltHex:$hashHex"
        }

        fun verifyPinAgainstSaltedHash(enteredPin: String, storedHash: String?): Boolean {
            if (enteredPin.length != 4 || !enteredPin.all(Char::isDigit) || storedHash.isNullOrBlank()) {
                return false
            }
            val parts = storedHash.split(':')
            if (parts.size != 2 || parts[0].length != 32 || parts[1].length != 64) return false
            val salt = runCatching {
                parts[0].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            }.getOrNull() ?: return false
            val candidate = hashPinWithSalt(enteredPin, salt).toByteArray(Charsets.UTF_8)
            val expected = storedHash.toByteArray(Charsets.UTF_8)
            return java.security.MessageDigest.isEqual(candidate, expected)
        }

        fun constantTimePinEquals(a: String, b: String): Boolean {
            if (a.length != 4 || b.length != 4) return false
            return java.security.MessageDigest.isEqual(
                a.toByteArray(Charsets.UTF_8),
                b.toByteArray(Charsets.UTF_8)
            )
        }

        private val SALTED_PIN_REGEX = Regex("^[0-9a-f]{32}:[0-9a-f]{64}$")

        fun isSaltedPinHash(value: String?): Boolean =
            !value.isNullOrBlank() && SALTED_PIN_REGEX.matches(value)

        fun isValidCloudPinOrHash(value: String?): Boolean =
            !value.isNullOrBlank() && ((value.length == 4 && value.all(Char::isDigit)) || isSaltedPinHash(value))
    }

    val masterPinHashFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_MASTER_PIN_HASH]?.takeIf { it.isNotBlank() }
    }

    val switchPinHashFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_SWITCH_PIN_HASH]?.takeIf { it.isNotBlank() }
    }

    val masterPinFlow: Flow<String> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_MASTER_PIN]
        if (saved != null && saved.length == 4 && saved.all(Char::isDigit)) saved else DEFAULT_PIN
    }

    val switchPinFlow: Flow<String> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_SWITCH_PIN]
        if (saved != null && saved.length == 4 && saved.all(Char::isDigit)) saved else DEFAULT_SWITCH_PIN
    }

    val activeMemberIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_MEMBER_ID]
    }

    val activeFamilyIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_FAMILY_ID]
    }

    val isDarkThemeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        when (AppThemeMode.fromKey(prefs[KEY_THEME_MODE])) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            else -> prefs[KEY_IS_DARK_THEME] ?: false
        }
    }

    val themeModeFlow: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        AppThemeMode.fromKey(prefs[KEY_THEME_MODE])
            ?: when (prefs[KEY_IS_DARK_THEME]) {
                true -> AppThemeMode.DARK
                false -> AppThemeMode.LIGHT
                null -> AppThemeMode.SYSTEM
            }
    }

    val fontScaleFlow: Flow<AppFontScale> = context.dataStore.data.map { prefs ->
        AppFontScale.fromKey(prefs[KEY_FONT_SCALE])
    }

    private fun bootDisplayPrefs() =
        context.applicationContext.getSharedPreferences(BOOT_DISPLAY_PREFS_NAME, Context.MODE_PRIVATE)

    private fun bootSessionPrefs() =
        context.applicationContext.getSharedPreferences(BOOT_SESSION_PREFS_NAME, Context.MODE_PRIVATE)

    private fun devicePrefs() =
        context.applicationContext.getSharedPreferences(DEVICE_PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getOrCreateDeviceInstallationId(): String {
        val sp = devicePrefs()
        val existing = sp.getString(DEVICE_KEY_INSTALLATION_ID, null)?.trim()
        if (!existing.isNullOrBlank()) return existing
        val created = "dev_${java.util.UUID.randomUUID().toString().replace("-", "").take(24)}"
        sp.edit().putString(DEVICE_KEY_INSTALLATION_ID, created).apply()
        return created
    }

    fun currentDeviceLabel(): String {
        val manufacturer = android.os.Build.MANUFACTURER.orEmpty().trim()
        val model = android.os.Build.MODEL.orEmpty().trim()
        val combined = when {
            model.isBlank() && manufacturer.isBlank() -> "Teléfono Android"
            model.isBlank() -> manufacturer
            manufacturer.isBlank() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
        return combined.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString()
        }.take(80)
    }

    fun isDeviceBoundLocally(familyId: String, memberId: String): Boolean {
        if (familyId.isBlank() || memberId.isBlank()) return false
        return devicePrefs().getBoolean("${DEVICE_KEY_BOUND_FAMILY_PREFIX}${familyId}_$memberId", false)
    }

    fun setDeviceBoundLocally(familyId: String, memberId: String, bound: Boolean) {
        if (familyId.isBlank() || memberId.isBlank()) return
        val key = "${DEVICE_KEY_BOUND_FAMILY_PREFIX}${familyId}_$memberId"
        devicePrefs().edit().apply {
            if (bound) putBoolean(key, true) else remove(key)
        }.apply()
    }

    fun clearDeviceBindingFlags() {
        val sp = devicePrefs()
        val keys = sp.all.keys.filter {
            it.startsWith(DEVICE_KEY_BOUND_FAMILY_PREFIX) || it.startsWith(DEVICE_KEY_ISOLATED_LOCK_PREFIX)
        }
        if (keys.isEmpty()) return
        sp.edit().apply {
            keys.forEach { remove(it) }
        }.apply()
    }

    fun getIsolatedDeviceLockedMemberId(familyId: String): String? {
        val fid = familyId.trim()
        if (fid.isBlank()) return null
        return devicePrefs()
            .getString("${DEVICE_KEY_ISOLATED_LOCK_PREFIX}$fid", null)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    fun setIsolatedDeviceLockedMemberId(familyId: String, memberId: String?) {
        val fid = familyId.trim()
        if (fid.isBlank()) return
        val key = "${DEVICE_KEY_ISOLATED_LOCK_PREFIX}$fid"
        val cleanMemberId = memberId?.trim().orEmpty()
        devicePrefs().edit().apply {
            if (cleanMemberId.isNotBlank()) putString(key, cleanMemberId) else remove(key)
        }.apply()
    }

    @Synchronized
    fun getPinLockoutRemainingMs(nowMs: Long = System.currentTimeMillis()): Long {
        val sp = devicePrefs()
        val untilMs = sp.getLong(DEVICE_KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
        if (untilMs <= 0L) return 0L
        val remaining = untilMs - nowMs
        if (remaining <= 0L) {
            sp.edit()
                .remove(DEVICE_KEY_PIN_LOCKOUT_UNTIL_MS)
                .putInt(DEVICE_KEY_PIN_FAILED_ATTEMPTS, 0)
                .apply()
            return 0L
        }
        return remaining
    }

    @Synchronized
    fun recordFailedPinAttempt(nowMs: Long = System.currentTimeMillis()): Long {
        val currentLockout = getPinLockoutRemainingMs(nowMs)
        if (currentLockout > 0L) return currentLockout
        val sp = devicePrefs()
        val attempts = sp.getInt(DEVICE_KEY_PIN_FAILED_ATTEMPTS, 0) + 1
        return if (attempts >= MAX_PIN_ATTEMPTS) {
            val untilMs = nowMs + PIN_LOCKOUT_DURATION_MS
            sp.edit()
                .putInt(DEVICE_KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(DEVICE_KEY_PIN_LOCKOUT_UNTIL_MS, untilMs)
                .apply()
            PIN_LOCKOUT_DURATION_MS
        } else {
            sp.edit().putInt(DEVICE_KEY_PIN_FAILED_ATTEMPTS, attempts).apply()
            0L
        }
    }

    @Synchronized
    fun resetPinAttempts() {
        devicePrefs().edit()
            .remove(DEVICE_KEY_PIN_FAILED_ATTEMPTS)
            .remove(DEVICE_KEY_PIN_LOCKOUT_UNTIL_MS)
            .apply()
    }

    private fun mirrorBootDisplayPrefs(
        themeMode: AppThemeMode? = null,
        fontScale: AppFontScale? = null
    ) {
        val editor = bootDisplayPrefs().edit()
        if (themeMode != null) editor.putString(BOOT_KEY_THEME_MODE, themeMode.key)
        if (fontScale != null) editor.putString(BOOT_KEY_FONT_SCALE, fontScale.key)
        editor.apply()
    }

    /**
     * Reads activeFamilyId, activeMemberId, and cached family members synchronously from a
     * lightweight SharedPreferences mirror so FamilyViewModel can open Chats on Frame 1 without
     * waiting for DataStore disk parsing. On the very first launch after upgrading from an older
     * version, falls back once to DataStore (bounded to 450 ms) and backfills the mirror so even
     * the first open avoids flashing a second loading screen.
     */
    fun readInitialSessionSnapshotSync(): InitialSessionSnapshot? {
        val sp = bootSessionPrefs()
        if (sp.getBoolean(BOOT_SESSION_KEY_INITIALIZED, false)) {
            val cachedPair = decodeCachedMembers(sp.getString(BOOT_SESSION_KEY_CACHED_MEMBERS_JSON, null))
            return InitialSessionSnapshot(
                activeFamilyId = sp.getString(BOOT_SESSION_KEY_FAMILY_ID, null),
                activeMemberId = sp.getString(BOOT_SESSION_KEY_MEMBER_ID, null),
                cachedFamilyId = cachedPair?.first,
                cachedMembers = cachedPair?.second.orEmpty()
            )
        }
        return runCatching {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(450L) {
                    readInitialSessionSnapshot()
                }
            }
        }.getOrNull()
    }

    fun mirrorSessionSnapshot(snapshot: InitialSessionSnapshot) {
        val editor = bootSessionPrefs().edit()
            .putBoolean(BOOT_SESSION_KEY_INITIALIZED, true)
        if (snapshot.activeFamilyId.isNullOrBlank()) {
            editor.remove(BOOT_SESSION_KEY_FAMILY_ID)
        } else {
            editor.putString(BOOT_SESSION_KEY_FAMILY_ID, snapshot.activeFamilyId)
        }
        if (snapshot.activeMemberId.isNullOrBlank()) {
            editor.remove(BOOT_SESSION_KEY_MEMBER_ID)
        } else {
            editor.putString(BOOT_SESSION_KEY_MEMBER_ID, snapshot.activeMemberId)
        }
        val famId = snapshot.cachedFamilyId
        if (!famId.isNullOrBlank() && snapshot.cachedMembers.isNotEmpty()) {
            editor.putString(
                BOOT_SESSION_KEY_CACHED_MEMBERS_JSON,
                encodeCachedMembers(famId, snapshot.cachedMembers)
            )
        } else {
            editor.remove(BOOT_SESSION_KEY_CACHED_MEMBERS_JSON)
        }
        editor.apply()
    }

    /**
     * Reads themeMode and fontScale synchronously before MainActivity draws its first frame.
     * Uses the lightweight SharedPreferences mirror when available, falling back once to
     * DataStore (and backfilling the mirror) on devices upgrading from older versions.
     */
    fun readBootDisplayPrefsSync(): BootDisplayPrefs {
        val sp = bootDisplayPrefs()
        val cachedTheme = AppThemeMode.fromKey(sp.getString(BOOT_KEY_THEME_MODE, null))
        val cachedScaleRaw = sp.getString(BOOT_KEY_FONT_SCALE, null)
        if (cachedTheme != null && cachedScaleRaw != null) {
            return BootDisplayPrefs(
                themeMode = cachedTheme,
                fontScale = AppFontScale.fromKey(cachedScaleRaw),
                fromFastCache = true
            )
        }
        val fallback = runCatching {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(500L) {
                    val prefs = context.dataStore.data.first()
                    val resolvedTheme = AppThemeMode.fromKey(prefs[KEY_THEME_MODE])
                        ?: when (prefs[KEY_IS_DARK_THEME]) {
                            true -> AppThemeMode.DARK
                            false -> AppThemeMode.LIGHT
                            null -> AppThemeMode.SYSTEM
                        }
                    val resolvedScale = AppFontScale.fromKey(prefs[KEY_FONT_SCALE])
                    resolvedTheme to resolvedScale
                }
            }
        }.getOrNull()
        val finalTheme = cachedTheme ?: fallback?.first ?: AppThemeMode.SYSTEM
        val finalScale = if (cachedScaleRaw != null) {
            AppFontScale.fromKey(cachedScaleRaw)
        } else {
            fallback?.second ?: AppFontScale.NORMAL
        }
        mirrorBootDisplayPrefs(themeMode = finalTheme, fontScale = finalScale)
        return BootDisplayPrefs(
            themeMode = finalTheme,
            fontScale = finalScale,
            fromFastCache = false
        )
    }

    val updateRepoSlugFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_UPDATE_REPO_SLUG] ?: ""
    }

    val lastUpdateCheckAtFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_UPDATE_CHECK_AT] ?: 0L
    }

    val updateSnoozedUntilFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_UPDATE_SNOOZED_UNTIL] ?: 0L
    }

    val notificationsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATIONS_ENABLED] ?: true
    }

    val realtimeBackgroundServiceEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_REALTIME_BACKGROUND_SERVICE] ?: false
    }

    val chatWallpapersFlow: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_CHAT_WALLPAPERS_JSON] ?: "{}"
        com.example.data.model.JsonHelpers.decodeReactions(raw)
    }

    val chatNotificationTonesFlow: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_CHAT_NOTIFICATION_TONES_JSON] ?: "{}"
        com.example.data.model.JsonHelpers.decodeReactions(raw)
    }

    val favoriteMusicTracksFlow: Flow<List<com.example.util.StatusMusicTrack>> = context.dataStore.data.map { prefs ->
        com.example.util.StatusMusicCodec.decodeTrackList(prefs[KEY_FAVORITE_STATUS_MUSIC_JSON])
    }

    val fcmTokenFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_FCM_TOKEN]
    }

    val lastNotifiedTimestampFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_NOTIFIED_MSG_TS] ?: 0L
    }

    val pinnedChatIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_PINNED_CHAT_IDS_JSON] ?: "[]"
        com.example.data.model.JsonHelpers.decodeStringList(raw).toSet()
    }

    val mutedChatIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_MUTED_CHAT_IDS_JSON] ?: "[]"
        com.example.data.model.JsonHelpers.decodeStringList(raw).toSet()
    }

    val turnUrlFlow: Flow<String> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_TURN_URL]?.trim().orEmpty()
        when {
            saved.isBlank() -> DEFAULT_TURN_URL
            saved.equals("turn:openrelay.metered.ca:80", ignoreCase = true) -> DEFAULT_TURN_URL
            else -> saved
        }
    }

    val turnUsernameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_TURN_USERNAME]?.ifBlank { DEFAULT_TURN_USERNAME } ?: DEFAULT_TURN_USERNAME
    }

    val turnCredentialFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_TURN_CREDENTIAL]?.ifBlank { DEFAULT_TURN_CREDENTIAL } ?: DEFAULT_TURN_CREDENTIAL
    }

    val lastSyncedUidsHashFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_SYNCED_UIDS_HASH]
    }

    val memberShowLastSeenMapFlow: Flow<Map<String, Boolean>> = context.dataStore.data.map { prefs ->
        decodeBooleanMap(prefs[KEY_SHOW_LAST_SEEN_MAP_JSON] ?: "{}")
    }

    val blockedMemberIdsMapFlow: Flow<Map<String, Set<String>>> = context.dataStore.data.map { prefs ->
        decodeStringSetMap(prefs[KEY_BLOCKED_MEMBERS_MAP_JSON] ?: "{}")
    }

    fun getBlockedMemberIdsSync(ownerMemberId: String): Set<String> {
        if (ownerMemberId.isBlank()) return emptySet()
        val cached = bootSessionPrefs().getString(BOOT_SESSION_KEY_BLOCKED_MAP_JSON, null)
        if (!cached.isNullOrBlank()) {
            return decodeStringSetMap(cached)[ownerMemberId].orEmpty()
        }
        return emptySet()
    }

    fun getNotificationsEnabledSync(): Boolean? {
        val sp = bootSessionPrefs()
        return if (sp.contains(BOOT_SESSION_KEY_NOTIF_ENABLED)) {
            sp.getBoolean(BOOT_SESSION_KEY_NOTIF_ENABLED, true)
        } else {
            null
        }
    }

    fun getMutedChatIdsSync(): Set<String>? {
        val raw = bootSessionPrefs().getString(BOOT_SESSION_KEY_MUTED_CHATS_JSON, null) ?: return null
        return com.example.data.model.JsonHelpers.decodeStringList(raw).toSet()
    }

    val hideLockscreenNotifContentFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_HIDE_LOCKSCREEN_NOTIF_CONTENT] ?: false
    }

    val biometricLockEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BIOMETRIC_LOCK_ENABLED] ?: false
    }

    val ephemeralChatTtlMapFlow: Flow<Map<String, Int>> = context.dataStore.data.map { prefs ->
        decodeIntMap(prefs[KEY_EPHEMERAL_CHAT_TTL_JSON] ?: "{}")
    }

    fun getHideLockscreenNotifContentSync(): Boolean =
        bootSessionPrefs().getBoolean(BOOT_SESSION_KEY_HIDE_LOCKSCREEN_NOTIF, false)

    fun getBiometricLockEnabledSync(): Boolean =
        bootSessionPrefs().getBoolean(BOOT_SESSION_KEY_BIOMETRIC_LOCK, false)

    suspend fun setMemberBlocked(
        ownerMemberId: String,
        targetMemberId: String,
        blocked: Boolean
    ): Boolean {
        if (ownerMemberId.isBlank() || targetMemberId.isBlank() || ownerMemberId == targetMemberId) {
            return false
        }
        var resultBlocked = blocked
        var serialized = "{}"
        context.dataStore.edit { prefs ->
            val current = decodeStringSetMap(prefs[KEY_BLOCKED_MEMBERS_MAP_JSON] ?: "{}")
                .mapValues { it.value.toMutableSet() }
                .toMutableMap()
            val set = current.getOrPut(ownerMemberId) { mutableSetOf() }
            if (blocked) {
                set.add(targetMemberId)
                resultBlocked = true
            } else {
                set.remove(targetMemberId)
                if (set.isEmpty()) current.remove(ownerMemberId)
                resultBlocked = false
            }
            serialized = encodeStringSetMap(current)
            prefs[KEY_BLOCKED_MEMBERS_MAP_JSON] = serialized
        }
        bootSessionPrefs().edit().putString(BOOT_SESSION_KEY_BLOCKED_MAP_JSON, serialized).apply()
        return resultBlocked
    }

    suspend fun setMemberShowLastSeen(memberId: String, showLastSeen: Boolean) {
        if (memberId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeBooleanMap(prefs[KEY_SHOW_LAST_SEEN_MAP_JSON] ?: "{}").toMutableMap()
            current[memberId] = showLastSeen
            prefs[KEY_SHOW_LAST_SEEN_MAP_JSON] = encodeBooleanMap(current)
        }
    }

    val chatClearedAtFlow: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        decodeLongMap(prefs[KEY_CHAT_CLEARED_AT_JSON] ?: "{}")
    }

    val locallyHiddenMessageKeysFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON] ?: "[]"
        com.example.data.model.JsonHelpers.decodeStringList(raw).toSet()
    }

    val callPrivacyMapFlow: Flow<Map<String, com.example.calls.CallPrivacyPolicy>> = context.dataStore.data.map { prefs ->
        com.example.calls.CallPrivacyAndScheduleCodec.decodePrivacyMap(prefs[KEY_CALL_PRIVACY_MAP_JSON])
    }

    fun getCallPrivacyPolicySync(memberId: String): com.example.calls.CallPrivacyPolicy {
        if (memberId.isBlank()) return com.example.calls.CallPrivacyPolicy()
        val cached = bootSessionPrefs().getString(BOOT_SESSION_KEY_CALL_PRIVACY_MAP_JSON, null)
        return com.example.calls.CallPrivacyAndScheduleCodec.decodePrivacyMap(cached)[memberId]
            ?: com.example.calls.CallPrivacyPolicy()
    }

    suspend fun setCallPrivacyPolicy(
        memberId: String,
        policy: com.example.calls.CallPrivacyPolicy
    ) {
        if (memberId.isBlank()) return
        var serialized = "{}"
        context.dataStore.edit { prefs ->
            val current = com.example.calls.CallPrivacyAndScheduleCodec
                .decodePrivacyMap(prefs[KEY_CALL_PRIVACY_MAP_JSON])
                .toMutableMap()
            current[memberId] = policy
            serialized = com.example.calls.CallPrivacyAndScheduleCodec.encodePrivacyMap(current)
            prefs[KEY_CALL_PRIVACY_MAP_JSON] = serialized
        }
        bootSessionPrefs().edit().putString(BOOT_SESSION_KEY_CALL_PRIVACY_MAP_JSON, serialized).apply()
    }

    val callLogClearedAtFlow: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        decodeLongMap(prefs[KEY_CALL_LOG_CLEARED_AT_JSON] ?: "{}")
    }

    suspend fun setCallLogClearedAt(memberId: String, timestampMs: Long) {
        if (memberId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeLongMap(prefs[KEY_CALL_LOG_CLEARED_AT_JSON] ?: "{}").toMutableMap()
            current[memberId] = timestampMs
            prefs[KEY_CALL_LOG_CLEARED_AT_JSON] = encodeLongMap(current)
        }
    }

    val scheduledCallsFlow: Flow<List<com.example.calls.ScheduledCallItem>> = context.dataStore.data.map { prefs ->
        com.example.calls.CallPrivacyAndScheduleCodec.decodeScheduledCalls(prefs[KEY_SCHEDULED_CALLS_JSON])
    }

    suspend fun saveScheduledCall(item: com.example.calls.ScheduledCallItem) {
        context.dataStore.edit { prefs ->
            val current = com.example.calls.CallPrivacyAndScheduleCodec
                .decodeScheduledCalls(prefs[KEY_SCHEDULED_CALLS_JSON])
                .filterNot { it.id == item.id }
                .toMutableList()
            current.add(item)
            val trimmed = current.sortedBy { it.scheduledAtMs }.takeLast(60)
            prefs[KEY_SCHEDULED_CALLS_JSON] =
                com.example.calls.CallPrivacyAndScheduleCodec.encodeScheduledCalls(trimmed)
        }
    }

    suspend fun deleteScheduledCall(scheduleId: String) {
        if (scheduleId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = com.example.calls.CallPrivacyAndScheduleCodec
                .decodeScheduledCalls(prefs[KEY_SCHEDULED_CALLS_JSON])
                .filterNot { it.id == scheduleId }
            prefs[KEY_SCHEDULED_CALLS_JSON] =
                com.example.calls.CallPrivacyAndScheduleCodec.encodeScheduledCalls(current)
        }
    }

    val momentsPrivacyMapFlow: Flow<Map<String, com.example.util.MomentsPrivacyPolicy>> = context.dataStore.data.map { prefs ->
        com.example.util.MomentsPreferencesCodec.decodePrivacyMap(prefs[KEY_MOMENTS_PRIVACY_MAP_JSON])
    }

    suspend fun setMomentsPrivacyPolicy(
        memberId: String,
        policy: com.example.util.MomentsPrivacyPolicy
    ) {
        if (memberId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = com.example.util.MomentsPreferencesCodec
                .decodePrivacyMap(prefs[KEY_MOMENTS_PRIVACY_MAP_JSON])
                .toMutableMap()
            current[memberId] = policy
            prefs[KEY_MOMENTS_PRIVACY_MAP_JSON] =
                com.example.util.MomentsPreferencesCodec.encodePrivacyMap(current)
        }
    }

    val mutedMomentsMembersMapFlow: Flow<Map<String, Set<String>>> = context.dataStore.data.map { prefs ->
        com.example.util.MomentsPreferencesCodec.decodeMutedMembersMap(prefs[KEY_MUTED_MOMENTS_MEMBERS_MAP_JSON])
    }

    suspend fun setMemberMomentsMuted(
        ownerMemberId: String,
        targetMemberId: String,
        muted: Boolean
    ): Boolean {
        if (ownerMemberId.isBlank() || targetMemberId.isBlank() || ownerMemberId == targetMemberId) {
            return false
        }
        var resultMuted = muted
        context.dataStore.edit { prefs ->
            val current = com.example.util.MomentsPreferencesCodec
                .decodeMutedMembersMap(prefs[KEY_MUTED_MOMENTS_MEMBERS_MAP_JSON])
                .mapValues { it.value.toMutableSet() }
                .toMutableMap()
            val set = current.getOrPut(ownerMemberId) { mutableSetOf() }
            if (muted) {
                set.add(targetMemberId)
                resultMuted = true
            } else {
                set.remove(targetMemberId)
                if (set.isEmpty()) current.remove(ownerMemberId)
                resultMuted = false
            }
            prefs[KEY_MUTED_MOMENTS_MEMBERS_MAP_JSON] =
                com.example.util.MomentsPreferencesCodec.encodeMutedMembersMap(current)
        }
        return resultMuted
    }

    suspend fun migrateLegacyPlaintextPinsIfNeeded() {
        context.dataStore.edit { prefs ->
            val legacyMaster = prefs[KEY_MASTER_PIN]
            if (!legacyMaster.isNullOrBlank()) {
                if (legacyMaster.length == 4 && legacyMaster.all(Char::isDigit) && prefs[KEY_MASTER_PIN_HASH].isNullOrBlank()) {
                    prefs[KEY_MASTER_PIN_HASH] = hashPinWithSalt(legacyMaster)
                }
                prefs.remove(KEY_MASTER_PIN)
            }
            val legacySwitch = prefs[KEY_SWITCH_PIN]
            if (!legacySwitch.isNullOrBlank()) {
                if (legacySwitch.length == 4 && legacySwitch.all(Char::isDigit) && prefs[KEY_SWITCH_PIN_HASH].isNullOrBlank()) {
                    prefs[KEY_SWITCH_PIN_HASH] = hashPinWithSalt(legacySwitch)
                }
                prefs.remove(KEY_SWITCH_PIN)
            }
        }
    }

    suspend fun updateMasterPin(newPin: String) {
        if (newPin.length != 4 || !newPin.all(Char::isDigit)) return
        val hashed = hashPinWithSalt(newPin)
        context.dataStore.edit { prefs ->
            prefs[KEY_MASTER_PIN_HASH] = hashed
            prefs.remove(KEY_MASTER_PIN)
        }
    }

    suspend fun updateSwitchPin(newPin: String) {
        if (newPin.length != 4 || !newPin.all(Char::isDigit)) return
        val hashed = hashPinWithSalt(newPin)
        context.dataStore.edit { prefs ->
            prefs[KEY_SWITCH_PIN_HASH] = hashed
            prefs.remove(KEY_SWITCH_PIN)
        }
    }

    suspend fun setActiveMemberId(memberId: String?) {
        bootSessionPrefs().edit().apply {
            putBoolean(BOOT_SESSION_KEY_INITIALIZED, true)
            if (memberId == null) remove(BOOT_SESSION_KEY_MEMBER_ID) else putString(BOOT_SESSION_KEY_MEMBER_ID, memberId)
        }.apply()
        context.dataStore.edit { prefs ->
            if (memberId == null) {
                prefs.remove(KEY_ACTIVE_MEMBER_ID)
            } else {
                prefs[KEY_ACTIVE_MEMBER_ID] = memberId
            }
        }
    }

    suspend fun setActiveFamilyId(familyId: String?) {
        bootSessionPrefs().edit().apply {
            putBoolean(BOOT_SESSION_KEY_INITIALIZED, true)
            if (familyId == null) remove(BOOT_SESSION_KEY_FAMILY_ID) else putString(BOOT_SESSION_KEY_FAMILY_ID, familyId)
        }.apply()
        context.dataStore.edit { prefs ->
            if (familyId == null) {
                prefs.remove(KEY_ACTIVE_FAMILY_ID)
            } else {
                prefs[KEY_ACTIVE_FAMILY_ID] = familyId
            }
        }
    }

    suspend fun readInitialSessionSnapshot(): InitialSessionSnapshot {
        val prefs = context.dataStore.data.first()
        val cachedPair = decodeCachedMembers(prefs[KEY_CACHED_MEMBERS_JSON])
        val snapshot = InitialSessionSnapshot(
            activeFamilyId = prefs[KEY_ACTIVE_FAMILY_ID],
            activeMemberId = prefs[KEY_ACTIVE_MEMBER_ID],
            cachedFamilyId = cachedPair?.first,
            cachedMembers = cachedPair?.second.orEmpty()
        )
        mirrorSessionSnapshot(snapshot)
        return snapshot
    }

    suspend fun saveSelectedSession(
        familyId: String,
        memberId: String,
        members: List<FamilyMemberEntity>
    ) {
        if (memberId.isBlank()) return
        var mirroredEncodedMembers: String? = null
        context.dataStore.edit { prefs ->
            if (familyId.isNotBlank()) {
                prefs[KEY_ACTIVE_FAMILY_ID] = familyId
            }
            prefs[KEY_ACTIVE_MEMBER_ID] = memberId
            if (familyId.isNotBlank() && members.isNotEmpty()) {
                val merged = mergePreservingMember(
                    existingJson = prefs[KEY_CACHED_MEMBERS_JSON],
                    familyId = familyId,
                    incoming = members,
                    preserveMemberId = memberId
                )
                val encoded = encodeCachedMembers(familyId, merged)
                mirroredEncodedMembers = encoded
                if (prefs[KEY_CACHED_MEMBERS_JSON] != encoded) {
                    prefs[KEY_CACHED_MEMBERS_JSON] = encoded
                }
            }
        }
        bootSessionPrefs().edit().apply {
            putBoolean(BOOT_SESSION_KEY_INITIALIZED, true)
            if (familyId.isNotBlank()) {
                putString(BOOT_SESSION_KEY_FAMILY_ID, familyId)
            }
            putString(BOOT_SESSION_KEY_MEMBER_ID, memberId)
            if (mirroredEncodedMembers != null) {
                putString(BOOT_SESSION_KEY_CACHED_MEMBERS_JSON, mirroredEncodedMembers)
            }
        }.apply()
    }

    suspend fun saveCachedFamilyMembers(
        familyId: String,
        members: List<FamilyMemberEntity>,
        preserveMemberId: String? = null
    ) {
        if (familyId.isBlank() || members.isEmpty()) return
        var mirroredEncodedMembers: String? = null
        context.dataStore.edit { prefs ->
            val merged = mergePreservingMember(
                existingJson = prefs[KEY_CACHED_MEMBERS_JSON],
                familyId = familyId,
                incoming = members,
                preserveMemberId = preserveMemberId
            )
            val encoded = encodeCachedMembers(familyId, merged)
            mirroredEncodedMembers = encoded
            if (prefs[KEY_CACHED_MEMBERS_JSON] != encoded) {
                prefs[KEY_CACHED_MEMBERS_JSON] = encoded
            }
        }
        if (mirroredEncodedMembers != null) {
            bootSessionPrefs().edit()
                .putBoolean(BOOT_SESSION_KEY_INITIALIZED, true)
                .putString(BOOT_SESSION_KEY_CACHED_MEMBERS_JSON, mirroredEncodedMembers)
                .apply()
        }
    }

    private fun mergePreservingMember(
        existingJson: String?,
        familyId: String,
        incoming: List<FamilyMemberEntity>,
        preserveMemberId: String?
    ): List<FamilyMemberEntity> {
        if (preserveMemberId.isNullOrBlank() || incoming.any { it.id == preserveMemberId }) {
            return incoming
        }
        val prev = decodeCachedMembers(existingJson)
        val preserved = if (prev != null && prev.first == familyId) {
            prev.second.find { it.id == preserveMemberId }
        } else {
            null
        }
        return if (preserved != null) incoming + preserved else incoming
    }

    suspend fun clearCachedFamilyMembers() {
        bootSessionPrefs().edit()
            .remove(BOOT_SESSION_KEY_CACHED_MEMBERS_JSON)
            .apply()
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_CACHED_MEMBERS_JSON)
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        val mode = if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        mirrorBootDisplayPrefs(themeMode = mode)
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_DARK_THEME] = isDark
            prefs[KEY_THEME_MODE] = mode.key
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        mirrorBootDisplayPrefs(themeMode = mode)
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.key
            when (mode) {
                AppThemeMode.DARK -> prefs[KEY_IS_DARK_THEME] = true
                AppThemeMode.LIGHT -> prefs[KEY_IS_DARK_THEME] = false
                AppThemeMode.SYSTEM -> prefs.remove(KEY_IS_DARK_THEME)
            }
        }
    }

    suspend fun setFontScale(scale: AppFontScale) {
        mirrorBootDisplayPrefs(fontScale = scale)
        context.dataStore.edit { prefs ->
            prefs[KEY_FONT_SCALE] = scale.key
        }
    }

    suspend fun setUpdateRepoSlug(slug: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_UPDATE_REPO_SLUG] = slug
        }
    }

    suspend fun setLastUpdateCheckAt(timestampMs: Long) {
        if (timestampMs <= 0L) return
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_UPDATE_CHECK_AT] = timestampMs
        }
    }

    suspend fun setUpdateSnoozedUntil(untilMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[KEY_UPDATE_SNOOZED_UNTIL] = untilMs.coerceAtLeast(0L)
        }
    }

    suspend fun getCachedVersionHistoryJson(): String {
        return context.dataStore.data.first()[KEY_VERSION_HISTORY_CACHE_JSON] ?: ""
    }

    suspend fun setCachedVersionHistoryJson(json: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_VERSION_HISTORY_CACHE_JSON] = json
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        bootSessionPrefs().edit().putBoolean(BOOT_SESSION_KEY_NOTIF_ENABLED, enabled).apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setRealtimeBackgroundServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_REALTIME_BACKGROUND_SERVICE] = enabled
        }
    }

    suspend fun setHideLockscreenNotifContent(enabled: Boolean) {
        bootSessionPrefs().edit().putBoolean(BOOT_SESSION_KEY_HIDE_LOCKSCREEN_NOTIF, enabled).apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_HIDE_LOCKSCREEN_NOTIF_CONTENT] = enabled
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        bootSessionPrefs().edit().putBoolean(BOOT_SESSION_KEY_BIOMETRIC_LOCK, enabled).apply()
        context.dataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setChatEphemeralTtlHours(chatId: String, ttlHours: Int) {
        val cleanChatId = chatId.trim()
        if (cleanChatId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeIntMap(prefs[KEY_EPHEMERAL_CHAT_TTL_JSON] ?: "{}").toMutableMap()
            if (ttlHours <= 0) {
                current.remove(cleanChatId)
            } else {
                current[cleanChatId] = ttlHours
            }
            prefs[KEY_EPHEMERAL_CHAT_TTL_JSON] = encodeIntMap(current)
        }
    }

    suspend fun setChatWallpaper(chatId: String, wallpaperKey: String) {
        var fileToDelete: String? = null
        context.dataStore.edit { prefs ->
            val current = com.example.data.model.JsonHelpers.decodeReactions(
                prefs[KEY_CHAT_WALLPAPERS_JSON] ?: "{}"
            ).toMutableMap()
            val previous = current[chatId]
            if (previous != null && previous != wallpaperKey && previous.startsWith("image:")) {
                fileToDelete = previous.removePrefix("image:")
            }
            if (wallpaperKey == "default" || wallpaperKey.isBlank()) {
                current.remove(chatId)
            } else {
                current[chatId] = wallpaperKey
            }
            prefs[KEY_CHAT_WALLPAPERS_JSON] = com.example.data.model.JsonHelpers.encodeReactions(current)
        }
        val stalePath = fileToDelete
        if (!stalePath.isNullOrBlank()) {
            runCatching { java.io.File(stalePath).delete() }
        }
    }

    suspend fun setChatNotificationTone(chatId: String, toneUri: String) {
        context.dataStore.edit { prefs ->
            val current = com.example.data.model.JsonHelpers.decodeReactions(
                prefs[KEY_CHAT_NOTIFICATION_TONES_JSON] ?: "{}"
            ).toMutableMap()
            if (toneUri.isBlank()) {
                current.remove(chatId)
            } else {
                current[chatId] = toneUri
            }
            prefs[KEY_CHAT_NOTIFICATION_TONES_JSON] = com.example.data.model.JsonHelpers.encodeReactions(current)
        }
    }

    suspend fun setFcmToken(token: String?) {
        context.dataStore.edit { prefs ->
            if (token.isNullOrBlank()) {
                prefs.remove(KEY_FCM_TOKEN)
            } else {
                prefs[KEY_FCM_TOKEN] = token
            }
        }
    }

    suspend fun updateLastNotifiedTimestampIfNewer(ts: Long) {
        if (ts <= 0L) return
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_LAST_NOTIFIED_MSG_TS] ?: 0L
            if (ts > current) {
                prefs[KEY_LAST_NOTIFIED_MSG_TS] = ts
            }
        }
    }

    suspend fun togglePinnedChat(chatId: String): Boolean {
        var nowPinned = false
        context.dataStore.edit { prefs ->
            val current = com.example.data.model.JsonHelpers.decodeStringList(
                prefs[KEY_PINNED_CHAT_IDS_JSON] ?: "[]"
            ).toMutableList()
            if (current.contains(chatId)) {
                current.remove(chatId)
                nowPinned = false
            } else {
                current.add(chatId)
                nowPinned = true
            }
            prefs[KEY_PINNED_CHAT_IDS_JSON] = com.example.data.model.JsonHelpers.encodeStringList(current)
        }
        return nowPinned
    }

    suspend fun toggleMutedChat(chatId: String): Boolean {
        var nowMuted = false
        var encoded = "[]"
        context.dataStore.edit { prefs ->
            val current = com.example.data.model.JsonHelpers.decodeStringList(
                prefs[KEY_MUTED_CHAT_IDS_JSON] ?: "[]"
            ).toMutableList()
            if (current.contains(chatId)) {
                current.remove(chatId)
                nowMuted = false
            } else {
                current.add(chatId)
                nowMuted = true
            }
            encoded = com.example.data.model.JsonHelpers.encodeStringList(current)
            prefs[KEY_MUTED_CHAT_IDS_JSON] = encoded
        }
        bootSessionPrefs().edit().putString(BOOT_SESSION_KEY_MUTED_CHATS_JSON, encoded).apply()
        return nowMuted
    }

    suspend fun setChatMuted(chatId: String, muted: Boolean): Boolean {
        val cleanChatId = chatId.trim()
        if (cleanChatId.isBlank()) return false
        var encoded = "[]"
        context.dataStore.edit { prefs ->
            val current = com.example.data.model.JsonHelpers.decodeStringList(
                prefs[KEY_MUTED_CHAT_IDS_JSON] ?: "[]"
            ).toMutableList()
            if (muted) {
                if (!current.contains(cleanChatId)) {
                    current.add(cleanChatId)
                }
            } else {
                current.removeAll { it == cleanChatId }
            }
            encoded = com.example.data.model.JsonHelpers.encodeStringList(current)
            prefs[KEY_MUTED_CHAT_IDS_JSON] = encoded
        }
        bootSessionPrefs().edit().putString(BOOT_SESSION_KEY_MUTED_CHATS_JSON, encoded).apply()
        return muted
    }

    suspend fun saveTurnConfig(url: String, username: String, credential: String) {
        val normalizedUrl = com.example.calls.TurnServerHelper.normalizeTurnUrls(url)
            .joinToString(", ")
            .ifBlank { DEFAULT_TURN_URL }
        context.dataStore.edit { prefs ->
            prefs[KEY_TURN_URL] = normalizedUrl
            prefs[KEY_TURN_USERNAME] = username.trim().ifBlank { DEFAULT_TURN_USERNAME }
            prefs[KEY_TURN_CREDENTIAL] = credential.trim().ifBlank { DEFAULT_TURN_CREDENTIAL }
        }
    }

    suspend fun setLastSyncedUidsHash(hash: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_SYNCED_UIDS_HASH] = hash
        }
    }

    suspend fun setChatClearedAt(
        memberId: String,
        chatId: String,
        clearedAtMs: Long,
        extraHiddenMessageIds: Collection<String> = emptyList()
    ) {
        if (memberId.isBlank() || chatId.isBlank() || clearedAtMs <= 0L) return
        context.dataStore.edit { prefs ->
            val currentMap = decodeLongMap(prefs[KEY_CHAT_CLEARED_AT_JSON] ?: "{}").toMutableMap()
            val key = chatClearedAtKey(memberId, chatId)
            val prev = currentMap[key] ?: 0L
            currentMap[key] = maxOf(prev, clearedAtMs)
            prefs[KEY_CHAT_CLEARED_AT_JSON] = encodeLongMap(currentMap)

            if (extraHiddenMessageIds.isNotEmpty()) {
                val hiddenList = com.example.data.model.JsonHelpers.decodeStringList(
                    prefs[KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON] ?: "[]"
                ).toMutableList()
                val hiddenSet = hiddenList.toMutableSet()
                extraHiddenMessageIds.forEach { msgId ->
                    if (msgId.isNotBlank()) {
                        val hKey = hiddenMessageKey(memberId, msgId)
                        if (hiddenSet.add(hKey)) hiddenList.add(hKey)
                    }
                }
                val trimmed = if (hiddenList.size > 2000) hiddenList.takeLast(2000) else hiddenList
                prefs[KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON] =
                    com.example.data.model.JsonHelpers.encodeStringList(trimmed)
            }
        }
    }

    suspend fun addLocallyHiddenMessages(memberId: String, messageIds: Collection<String>) {
        if (memberId.isBlank() || messageIds.isEmpty()) return
        context.dataStore.edit { prefs ->
            val hiddenList = com.example.data.model.JsonHelpers.decodeStringList(
                prefs[KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON] ?: "[]"
            ).toMutableList()
            val hiddenSet = hiddenList.toMutableSet()
            messageIds.forEach { msgId ->
                if (msgId.isNotBlank()) {
                    val hKey = hiddenMessageKey(memberId, msgId)
                    if (hiddenSet.add(hKey)) hiddenList.add(hKey)
                }
            }
            val trimmed = if (hiddenList.size > 2000) hiddenList.takeLast(2000) else hiddenList
            prefs[KEY_LOCALLY_HIDDEN_MESSAGE_KEYS_JSON] =
                com.example.data.model.JsonHelpers.encodeStringList(trimmed)
        }
    }

    suspend fun toggleFavoriteMusicTrack(track: com.example.util.StatusMusicTrack) {
        if (track.trackId.isBlank() || track.previewUrl.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = com.example.util.StatusMusicCodec
                .decodeTrackList(prefs[KEY_FAVORITE_STATUS_MUSIC_JSON])
                .toMutableList()
            val existingIdx = current.indexOfFirst { it.trackId == track.trackId }
            if (existingIdx >= 0) {
                current.removeAt(existingIdx)
            } else {
                current.add(0, track.copy(muteOriginalVideo = false))
            }
            prefs[KEY_FAVORITE_STATUS_MUSIC_JSON] =
                com.example.util.StatusMusicCodec.encodeTrackList(current.take(40))
        }
    }

    private fun decodeLongMap(json: String): Map<String, Long> = runCatching {
        val obj = org.json.JSONObject(json)
        val result = mutableMapOf<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = obj.optLong(k, 0L)
        }
        result
    }.getOrDefault(emptyMap())

    private fun encodeLongMap(map: Map<String, Long>): String {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeIntMap(json: String): Map<String, Int> = runCatching {
        val obj = org.json.JSONObject(json)
        val result = mutableMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optInt(k, 0)
            if (v > 0) result[k] = v
        }
        result
    }.getOrDefault(emptyMap())

    private fun encodeIntMap(map: Map<String, Int>): String {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> if (v > 0) obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeBooleanMap(json: String): Map<String, Boolean> = runCatching {
        val obj = org.json.JSONObject(json)
        val result = mutableMapOf<String, Boolean>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = obj.optBoolean(k, true)
        }
        result
    }.getOrDefault(emptyMap())

    private fun encodeBooleanMap(map: Map<String, Boolean>): String {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeStringSetMap(json: String): Map<String, Set<String>> = runCatching {
        val obj = org.json.JSONObject(json)
        val result = mutableMapOf<String, Set<String>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val arr = obj.optJSONArray(k) ?: continue
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotBlank()) set.add(item)
            }
            if (set.isNotEmpty()) result[k] = set
        }
        result
    }.getOrDefault(emptyMap())

    private fun encodeStringSetMap(map: Map<String, Set<String>>): String {
        val obj = org.json.JSONObject()
        map.forEach { (ownerId, blockedSet) ->
            if (ownerId.isNotBlank() && blockedSet.isNotEmpty()) {
                val arr = org.json.JSONArray()
                blockedSet.filter { it.isNotBlank() }.forEach { arr.put(it) }
                if (arr.length() > 0) obj.put(ownerId, arr)
            }
        }
        return obj.toString()
    }

    private fun encodeCachedMembers(familyId: String, members: List<FamilyMemberEntity>): String {
        val root = org.json.JSONObject()
        root.put("familyId", familyId)
        val arr = org.json.JSONArray()
        members.forEach { m ->
            val obj = org.json.JSONObject()
            obj.put("id", m.id)
            obj.put("name", m.name)
            obj.put("roleLabel", m.roleLabel)
            obj.put("isAdmin", m.isAdmin)
            obj.put("avatarColorHex", m.avatarColorHex)
            obj.put("avatarEmoji", m.avatarEmoji)
            obj.put("bioText", m.bioText)
            obj.put("phoneNumber", m.phoneNumber)
            obj.put("showLastSeen", m.showLastSeen)
            obj.put("lastSeenText", m.lastSeenText)
            obj.put("liveStatusAt", m.liveStatusAt)
            obj.put("linkedAuthUid", m.linkedAuthUid)
            obj.put("activeDeviceId", m.activeDeviceId)
            obj.put("activeDeviceLabel", m.activeDeviceLabel)
            obj.put("createdAt", m.createdAt)
            obj.put("authorUid", m.authorUid)
            obj.put("restrictedToMemberId", m.restrictedToMemberId)
            arr.put(obj)
        }
        root.put("members", arr)
        return root.toString()
    }

    private fun decodeCachedMembers(json: String?): Pair<String, List<FamilyMemberEntity>>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val root = org.json.JSONObject(json)
            val familyId = root.optString("familyId", "").trim()
            if (familyId.isBlank()) return null
            val arr = root.optJSONArray("members") ?: return null
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        FamilyMemberEntity(
                            id = id,
                            name = name,
                            roleLabel = obj.optString("roleLabel", "Familiar"),
                            isAdmin = obj.optBoolean("isAdmin", false),
                            avatarColorHex = obj.optString("avatarColorHex", "#1A73E8"),
                            avatarEmoji = obj.optString("avatarEmoji", "👤"),
                            bioText = obj.optString("bioText", ""),
                            phoneNumber = obj.optString("phoneNumber", ""),
                            showLastSeen = obj.optBoolean("showLastSeen", true),
                            lastSeenText = obj.optString("lastSeenText", "No se ha conectado"),
                            liveStatusAt = obj.optLong("liveStatusAt", 0L),
                            linkedAuthUid = obj.optString("linkedAuthUid", ""),
                            activeDeviceId = obj.optString("activeDeviceId", ""),
                            activeDeviceLabel = obj.optString("activeDeviceLabel", ""),
                            createdAt = obj.optLong("createdAt", 0L),
                            authorUid = obj.optString("authorUid", ""),
                            restrictedToMemberId = obj.optString("restrictedToMemberId", "")
                        )
                    )
                }
            }
            familyId to list
        }.getOrNull()
    }
}
