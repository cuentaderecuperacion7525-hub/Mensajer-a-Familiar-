package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.AppFontScale
import com.example.data.local.AppThemeMode
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlin.math.roundToInt

private val SettingsAccentBlue = Color(0xFF1A5FD4)
private val SettingsInkPrimary = Color(0xFF1B1F2A)
private val SettingsInkSecondary = Color(0xFF5B6270)
private val SettingsHairlineLight = Color(0xFFECEFF4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSubPageScaffold(
    title: String,
    isDarkTheme: Boolean,
    backTestTag: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val surfaceBg = if (isDarkTheme) MaterialTheme.colorScheme.background else Color.White
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary

    Scaffold(
        containerColor = surfaceBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 20.sp
                        ),
                        color = textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag(backTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Volver",
                            tint = textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = surfaceBg,
                    titleContentColor = textPrimary,
                    navigationIconContentColor = textPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 650.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                content()
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    selectedMode: AppThemeMode,
    isDarkTheme: Boolean,
    onSelectMode: (AppThemeMode) -> Unit,
    onBack: () -> Unit
) {
    val accentBlue = if (isDarkTheme) MaterialTheme.colorScheme.primary else SettingsAccentBlue
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val dividerColor = if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.18f) else SettingsHairlineLight

    val options = listOf(
        Triple(AppThemeMode.LIGHT, "Claro", "appearance_option_light"),
        Triple(AppThemeMode.DARK, "Oscuro", "appearance_option_dark"),
        Triple(AppThemeMode.SYSTEM, "Automático (igual que el teléfono)", "appearance_option_system")
    )

    SettingsSubPageScaffold(
        title = "Apariencia",
        isDarkTheme = isDarkTheme,
        backTestTag = "appearance_back_button",
        onBack = onBack
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        options.forEachIndexed { index, (mode, label, tag) ->
            val isSelected = selectedMode == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag(tag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (isSelected) accentBlue else textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (isSelected) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Seleccionado",
                        tint = accentBlue,
                        modifier = Modifier
                            .size(20.dp)
                            .testTag("${tag}_selected")
                    )
                }
            }
            if (index < options.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.75.dp,
                    color = dividerColor
                )
            }
        }
    }
}

@Composable
fun FontSizeSettingsScreen(
    selectedScale: AppFontScale,
    isDarkTheme: Boolean,
    onSelectScale: (AppFontScale) -> Unit,
    onBack: () -> Unit
) {
    val accentBlue = if (isDarkTheme) MaterialTheme.colorScheme.primary else SettingsAccentBlue
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val textSecondary = if (isDarkTheme) MaterialTheme.colorScheme.onSurfaceVariant else SettingsInkSecondary
    val previewCardBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else Color(0xFFF5F7FB)
    val bubbleBg = if (isDarkTheme) MaterialTheme.colorScheme.primaryContainer else Color(0xFFE4EDFC)

    SettingsSubPageScaffold(
        title = "Tamaño de letra",
        isDarkTheme = isDarkTheme,
        backTestTag = "font_size_back_button",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Live preview card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = previewCardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("font_size_preview_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "VISTA PREVIA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = accentBlue
                    )
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = 4.dp,
                            bottomEnd = 16.dp
                        ),
                        color = bubbleBg
                    ) {
                        Text(
                            text = "Así se verá el texto de tus mensajes.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 15.sp,
                                lineHeight = 22.sp
                            ),
                            color = textPrimary,
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("font_size_preview_text")
                        )
                    }
                }
            }

            // 3-step Slider with small "A" and large "A"
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "A",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = textSecondary
                    )
                    Slider(
                        value = selectedScale.stepIndex.toFloat(),
                        onValueChange = { raw ->
                            val snapped = AppFontScale.fromStep(raw.roundToInt())
                            if (snapped != selectedScale) {
                                onSelectScale(snapped)
                            }
                        },
                        valueRange = 0f..2f,
                        steps = 1,
                        colors = SliderDefaults.colors(
                            thumbColor = accentBlue,
                            activeTrackColor = accentBlue,
                            inactiveTrackColor = accentBlue.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("font_size_slider")
                    )
                    Text(
                        text = "A",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = textPrimary
                    )
                }

                // Tappable step labels aligned under the 3 steps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        AppFontScale.SMALL to "font_size_option_small",
                        AppFontScale.NORMAL to "font_size_option_normal",
                        AppFontScale.LARGE to "font_size_option_large"
                    ).forEach { (scale, tag) ->
                        val isSelected = selectedScale == scale
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onSelectScale(scale) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .testTag(tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = scale.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (isSelected) accentBlue else textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WhatsNewScreen(
    installedVersionName: String = BuildConfig.VERSION_NAME,
    versionReleaseNotes: String = "",
    isDarkTheme: Boolean,
    onBack: () -> Unit
) {
    val accentBlue = if (isDarkTheme) MaterialTheme.colorScheme.primary else SettingsAccentBlue
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val textSecondary = if (isDarkTheme) MaterialTheme.colorScheme.onSurfaceVariant else SettingsInkSecondary
    val cardBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color(0xFFF5F7FB)

    val changeItems = versionReleaseNotes
        .lines()
        .map { line ->
            line.trim()
                .removePrefix("-")
                .removePrefix("•")
                .removePrefix("*")
                .trim()
        }
        .filter { it.isNotBlank() }

    SettingsSubPageScaffold(
        title = "Novedades de esta versión",
        isDarkTheme = isDarkTheme,
        backTestTag = "whats_new_back_button",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("whats_new_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Versión $installedVersionName",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = accentBlue,
                modifier = Modifier.testTag("whats_new_version_text")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (changeItems.isEmpty()) {
                    Text(
                        text = "No hay novedades para esta versión.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp
                        ),
                        color = textSecondary,
                        modifier = Modifier
                            .padding(18.dp)
                            .testTag("whats_new_empty_text")
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        changeItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = accentBlue
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class LicenseEntry(
    val title: String,
    val detail: String,
    val testTag: String? = null
)

@Composable
fun LicensesScreen(
    isDarkTheme: Boolean,
    onBack: () -> Unit
) {
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val textSecondary = if (isDarkTheme) MaterialTheme.colorScheme.onSurfaceVariant else SettingsInkSecondary
    val dividerColor = if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.18f) else SettingsHairlineLight

    val entries = listOf(
        LicenseEntry(
            title = "Emojis animados estilo Telegram (Telemoji) y efectos interactivos",
            detail = "Colección abierta basada en animaciones vectoriales TGS / Lottie",
            testTag = "license_telegram_emoji"
        ),
        LicenseEntry(
            title = "Lottie Compose — Airbnb",
            detail = "Licencia Apache 2.0",
            testTag = "license_lottie_compose"
        ),
        LicenseEntry(
            title = "Material Icons (Core y Extended) — Google / AndroidX",
            detail = "Licencia Apache 2.0",
            testTag = "license_material_icons"
        ),
        LicenseEntry(
            title = "Tipografía Inter — Rasmus Andersson",
            detail = "SIL Open Font License 1.1"
        ),
        LicenseEntry(
            title = "Tipografía Plus Jakarta Sans — Tokotype",
            detail = "SIL Open Font License 1.1"
        ),
        LicenseEntry(
            title = "Jetpack Compose y librerías AndroidX (Core, Activity, Lifecycle, Navigation, DataStore, WorkManager, Credentials)",
            detail = "Licencia Apache 2.0"
        ),
        LicenseEntry(
            title = "Kotlin Coroutines — JetBrains",
            detail = "Licencia Apache 2.0"
        ),
        LicenseEntry(
            title = "Firebase Android SDK (Authentication, Cloud Firestore, Cloud Messaging) — Google",
            detail = "Licencia Apache 2.0"
        ),
        LicenseEntry(
            title = "Google Play Services (Location e Identity)",
            detail = "Google APIs Terms of Service"
        ),
        LicenseEntry(
            title = "Coil (Carga de imágenes)",
            detail = "Licencia Apache 2.0"
        ),
        LicenseEntry(
            title = "OkHttp — Square",
            detail = "Licencia Apache 2.0"
        ),
        LicenseEntry(
            title = "Stream WebRTC Android",
            detail = "Licencia Apache 2.0 y BSD-3-Clause (WebRTC)"
        )
    )

    SettingsSubPageScaffold(
        title = "Licencias",
        isDarkTheme = isDarkTheme,
        backTestTag = "licenses_back_button",
        onBack = onBack
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        entries.forEachIndexed { index, entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .then(if (entry.testTag != null) Modifier.testTag(entry.testTag) else Modifier),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp
                    ),
                    color = textPrimary
                )
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp
                    ),
                    color = textSecondary
                )
            }
            if (index < entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.75.dp,
                    color = dividerColor
                )
            }
        }
    }
}

private const val DEVELOPER_NAME = "José Manuel Martínez Ayala"
private const val DEVELOPER_EMAIL = "josemanuel5121@gmail.com"
private const val ABOUT_YEAR = "2026"

@Composable
fun AboutScreen(
    installedVersionName: String = BuildConfig.VERSION_NAME,
    isDarkTheme: Boolean,
    onOpenLicenses: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var contactFeedback by remember { mutableStateOf<String?>(null) }

    val accentBlue = if (isDarkTheme) MaterialTheme.colorScheme.primary else SettingsAccentBlue
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val textSecondary = if (isDarkTheme) MaterialTheme.colorScheme.onSurfaceVariant else SettingsInkSecondary
    val cardBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f) else Color(0xFFF6F8FC)
    val cardBorder = if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.28f) else Color(0xFFE4E9F2)
    val dividerColor = if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.2f) else SettingsHairlineLight
    val heroGradient = if (isDarkTheme) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF15243A),
                Color(0xFF1A202C)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFEAF2FF),
                Color(0xFFF4F8FF)
            )
        )
    }

    SettingsSubPageScaffold(
        title = "Acerca de FamiChat",
        isDarkTheme = isDarkTheme,
        backTestTag = "about_back_button",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("about_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Cabecera de identidad
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, cardBorder),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_header_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_famichat_logo),
                        contentDescription = "Logo de FamiChat",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Text(
                        text = "FamiChat",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp
                        ),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Nuestro espacio privado en familia",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp
                        ),
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentBlue.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        modifier = Modifier.testTag("about_version_badge")
                    ) {
                        Text(
                            text = "Versión $installedVersionName • $ABOUT_YEAR",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = accentBlue,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 2. Sobre el desarrollador
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_developer_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentBlue.copy(alpha = if (isDarkTheme) 0.2f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "DESARROLLADO POR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = accentBlue
                            )
                            Text(
                                text = DEVELOPER_NAME,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = textPrimary,
                                modifier = Modifier.testTag("about_developer_name")
                            )
                        }
                    }

                    Text(
                        text = "Creador y desarrollador independiente",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = textSecondary
                    )

                    Text(
                        text = "FamiChat nació con el propósito de ofrecer a la familia un rincón cercano, rápido y confiable para platicar, compartir estados, hacer videollamadas y organizar el día a día juntos, sin complicaciones ni distracciones externas.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        ),
                        color = textPrimary
                    )
                }
            }

            // 3. Privacidad y compromiso
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_privacy_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PRIVACIDAD Y COMPROMISO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = accentBlue
                    )

                    AboutCommitmentRow(
                        icon = Icons.Outlined.Lock,
                        iconTint = OnlineGreen,
                        title = "Acceso privado por invitación",
                        subtitle = "Solo quienes cuentan con el código y perfil de tu familia pueden entrar.",
                        titleColor = textPrimary,
                        subtitleColor = textSecondary
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
                    AboutCommitmentRow(
                        icon = Icons.Outlined.Block,
                        iconTint = accentBlue,
                        title = "Sin anuncios ni rastreo comercial",
                        subtitle = "Libre de publicidad, algoritmos invasivos o venta de datos personales.",
                        titleColor = textPrimary,
                        subtitleColor = textSecondary
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
                    AboutCommitmentRow(
                        icon = Icons.Outlined.VerifiedUser,
                        iconTint = accentBlue,
                        title = "Pensada para toda la familia",
                        subtitle = "Funciona de forma sencilla y directa para cada integrante, desde los más jóvenes hasta los abuelos.",
                        titleColor = textPrimary,
                        subtitleColor = textSecondary
                    )
                }
            }

            // 4. Contacto y enlaces rápidos
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_contact_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "CONTACTO Y LICENCIAS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = accentBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Correo de contacto",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = textSecondary
                            )
                            Text(
                                text = DEVELOPER_EMAIL,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                ),
                                color = textPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(DEVELOPER_EMAIL))
                                contactFeedback = "Correo copiado al portapapeles"
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("about_copy_email_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copiar correo del desarrollador",
                                tint = accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val mailUri = Uri.parse(
                                "mailto:$DEVELOPER_EMAIL?subject=${Uri.encode("Comentarios sobre FamiChat v$installedVersionName")}"
                            )
                            val emailIntent = Intent(Intent.ACTION_SENDTO, mailUri)
                            val opened = runCatching {
                                if (emailIntent.resolveActivity(context.packageManager) != null) {
                                    com.example.util.SystemPromptSuppression.suppressNextBiometricRelock()
                                    context.startActivity(emailIntent)
                                    true
                                } else {
                                    false
                                }
                            }.getOrDefault(false)
                            if (!opened) {
                                clipboardManager.setText(AnnotatedString(DEVELOPER_EMAIL))
                                contactFeedback = "No hay app de correo configurada; correo copiado: $DEVELOPER_EMAIL"
                            } else {
                                contactFeedback = null
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("about_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Escribir al desarrollador",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        )
                    }

                    AnimatedVisibility(visible = !contactFeedback.isNullOrBlank()) {
                        Text(
                            text = contactFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp
                            ),
                            color = OnlineGreen,
                            modifier = Modifier.testTag("about_contact_feedback")
                        )
                    }

                    HorizontalDivider(thickness = 0.75.dp, color = dividerColor)

                    AboutQuickLinkRow(
                        icon = Icons.Outlined.Description,
                        title = "Licencias de código abierto",
                        subtitle = "Componentes y créditos de terceros",
                        accentColor = accentBlue,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        testTag = "about_licenses_row",
                        onClick = onOpenLicenses
                    )
                }
            }

            // Pie de atribución
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Hecho para la familia • © $ABOUT_YEAR $DEVELOPER_NAME",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp
                    ),
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AboutCommitmentRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    titleColor: Color,
    subtitleColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                ),
                color = subtitleColor
            )
        }
    }
}

@Composable
private fun AboutQuickLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                ),
                color = textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp
                ),
                color = textSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

private data class FamilyHelpFaqItem(
    val icon: ImageVector,
    val question: String,
    val answer: String
)

@Composable
fun FamilyHelpScreen(
    isDarkTheme: Boolean,
    onBack: () -> Unit
) {
    val accentBlue = if (isDarkTheme) MaterialTheme.colorScheme.primary else SettingsAccentBlue
    val textPrimary = if (isDarkTheme) MaterialTheme.colorScheme.onSurface else SettingsInkPrimary
    val textSecondary = if (isDarkTheme) MaterialTheme.colorScheme.onSurfaceVariant else SettingsInkSecondary
    val cardBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f) else Color(0xFFF6F8FC)
    val cardBorder = if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.28f) else Color(0xFFE4E9F2)
    val bannerBg = if (isDarkTheme) Color(0xFF15243A) else Color(0xFFEAF2FF)

    val faqs = remember {
        listOf(
            FamilyHelpFaqItem(
                icon = Icons.Outlined.Notifications,
                question = "¿Cómo aseguro que lleguen las notificaciones?",
                answer = "Entra a Ajustes → Notificaciones y verifica que estén activadas y con permiso del sistema. En teléfonos con ahorro de batería estricto, permite que FamiChat funcione sin restricciones en segundo plano para recibir mensajes y llamadas al instante."
            ),
            FamilyHelpFaqItem(
                icon = Icons.Outlined.Group,
                question = "¿Cómo me uno o cambio de perfil familiar?",
                answer = "Al abrir la app por primera vez, ingresa el código de invitación que te compartió el administrador de tu familia y toca tu perfil. Para cambiar de perfil después, usa «Cambiar perfil» desde el menú superior (puede solicitar clave si el administrador la activó)."
            ),
            FamilyHelpFaqItem(
                icon = Icons.Outlined.AutoAwesome,
                question = "¿Cómo publico un momento con foto, video o música?",
                answer = "Abre la pestaña Momentos y toca el botón para crear un momento. Puedes escribir un texto, elegir una foto o video de hasta 30 segundos, añadir stickers y seleccionar una canción antes de publicarlo. Tus momentos se ven durante 24 horas."
            ),
            FamilyHelpFaqItem(
                icon = Icons.Outlined.Call,
                question = "¿Cómo hago llamadas o envío fotos y ubicación?",
                answer = "Entra a cualquier chat familiar: en la barra superior encontrarás los botones de llamada y videollamada. Con el botón de adjuntar puedes enviar fotos, videos, documentos, notas de voz, encuestas o tu ubicación en tiempo real."
            ),
            FamilyHelpFaqItem(
                icon = Icons.Outlined.SystemUpdate,
                question = "¿Cómo actualizo FamiChat a la última versión?",
                answer = "Ve a Ajustes → Actualizaciones y toca «Buscar actualizaciones». Si hay una versión nueva disponible, podrás descargarla e instalarla directamente desde la app, y ahí mismo consultar «Novedades de esta versión»."
            ),
            FamilyHelpFaqItem(
                icon = Icons.Outlined.Email,
                question = "¿Cómo contacto al desarrollador si tengo dudas?",
                answer = "En Ajustes → Acerca de FamiChat encontrarás la opción «Escribir al desarrollador» para enviar comentarios por correo a José Manuel Martínez Ayala o copiar su dirección con un toque."
            )
        )
    }

    var expandedIndex by remember { mutableStateOf<Int?>(0) }

    SettingsSubPageScaffold(
        title = "Guía rápida para la familia",
        isDarkTheme = isDarkTheme,
        backTestTag = "help_back_button",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("family_help_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bannerBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("help_intro_banner")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentBlue.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Ayuda sencilla paso a paso",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = textPrimary
                        )
                        Text(
                            text = "Toca cualquier pregunta para ver la respuesta completa.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            ),
                            color = textSecondary
                        )
                    }
                }
            }

            faqs.forEachIndexed { index, item ->
                val isExpanded = expandedIndex == index
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(
                        1.dp,
                        if (isExpanded) accentBlue.copy(alpha = 0.45f) else cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("help_faq_item_$index")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedIndex = if (isExpanded) null else index
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = item.question,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp
                                ),
                                color = textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "Contraer respuesta" else "Ver respuesta",
                                tint = textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Text(
                                text = item.answer,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = textSecondary,
                                modifier = Modifier
                                    .padding(start = 32.dp, top = 6.dp, bottom = 2.dp)
                                    .testTag("help_faq_answer_$index")
                            )
                        }
                    }
                }
            }
        }
    }
}
