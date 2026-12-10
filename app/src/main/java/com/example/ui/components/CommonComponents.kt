package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.MessageStatus
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadBlue
import com.example.util.ImageCompressionHelper
import com.example.util.parseHexColor
import java.text.Normalizer

private val INITIALS_SKIP_WORDS = setOf("de", "del", "la", "las", "los", "y")

private fun firstPlainAlnumUpper(word: String): Char? {
    val normalized = Normalizer.normalize(word, Normalizer.Form.NFD)
    for (ch in normalized) {
        if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
        if (ch.isLetterOrDigit()) return ch.uppercaseChar()
    }
    return null
}

fun extractAvatarInitials(name: String?, fallbackEmoji: String): String {
    val cleanName = name?.trim().orEmpty()
    if (cleanName.isNotEmpty()) {
        val rawParts = cleanName.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val significantParts = if (rawParts.size > 2) {
            val filtered = rawParts.filterIndexed { index, part ->
                index == 0 || part.lowercase() !in INITIALS_SKIP_WORDS
            }
            if (filtered.size >= 2) filtered else rawParts
        } else {
            rawParts
        }
        if (significantParts.size >= 2) {
            val first = firstPlainAlnumUpper(significantParts[0])
            val second = firstPlainAlnumUpper(significantParts[1])
            if (first != null && second != null) return "$first$second"
        }
        val single = significantParts.firstOrNull()?.let { firstPlainAlnumUpper(it) }
        if (single != null) return single.toString()
    }
    val cleanFallback = fallbackEmoji.trim()
    if (cleanFallback.isNotEmpty() && cleanFallback.all { it.isLetterOrDigit() }) {
        return cleanFallback.take(2).uppercase()
    }
    return ""
}

@Composable
fun MemberAvatar(
    emoji: String,
    colorHex: String,
    size: Dp = 48.dp,
    isOnline: Boolean = false,
    showOnlineDot: Boolean = false,
    showOfflineDot: Boolean = false,
    statusDotColor: Color? = null,
    photoData: String? = null,
    nameForInitials: String? = null,
    isGroupAvatar: Boolean = false,
    useHomeGroupIcon: Boolean = false,
    cornerRadius: Dp? = null,
    modifier: Modifier = Modifier
) {
    val bgColor = parseHexColor(colorHex)
    val initials = remember(nameForInitials, emoji) {
        extractAvatarInitials(nameForInitials, emoji)
    }
    val treatAsGroup = isGroupAvatar || useHomeGroupIcon || emoji == "🏠" || emoji == "👨‍👩‍👧‍👦"
    val resolvedCorner = cornerRadius ?: (size.value * 0.28f).coerceIn(10f, 22f).dp
    val avatarShape = RoundedCornerShape(resolvedCorner)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(avatarShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            when {
                !photoData.isNullOrBlank() -> {
                    AsyncImage(
                        model = ImageCompressionHelper.resolveCoilModel(photoData),
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                useHomeGroupIcon || (treatAsGroup && emoji == "🏠") -> {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = "Mi Familia",
                        tint = Color.White,
                        modifier = Modifier.size((size.value * 0.52f).dp)
                    )
                }
                treatAsGroup -> {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = "Grupo familiar",
                        tint = Color.White,
                        modifier = Modifier.size((size.value * 0.52f).dp)
                    )
                }
                initials.isNotEmpty() -> {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * if (initials.length > 1) 0.36f else 0.42f).sp,
                        textAlign = TextAlign.Center
                    )
                }
                else -> {
                    Text(
                        text = emoji.ifBlank { "👤" },
                        color = Color.White,
                        fontSize = (size.value * 0.44f).sp
                    )
                }
            }
        }
        val effectiveDotColor = when {
            statusDotColor != null && (showOnlineDot || showOfflineDot) -> statusDotColor
            showOnlineDot && isOnline -> OnlineGreen
            showOfflineDot && !isOnline -> Color(0xFF9AA0A6)
            else -> null
        }
        if (effectiveDotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.30f).coerceIn(11f, 15f).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(effectiveDotColor)
            )
        }
    }
}

@Composable
fun MessageStatusIcon(
    status: MessageStatus,
    tintDefault: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    val (icon, tint, desc) = when (status) {
        MessageStatus.SENDING -> Triple(Icons.Filled.Schedule, tintDefault, "Enviando")
        MessageStatus.SENT -> Triple(Icons.Filled.Check, tintDefault, "Enviado")
        MessageStatus.DELIVERED -> Triple(Icons.Filled.DoneAll, tintDefault, "Entregado")
        MessageStatus.READ -> Triple(Icons.Filled.DoneAll, ReadBlue, "Leído")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(15.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun UserProfileOptionsDialog(
    member: FamilyMemberEntity,
    onUpdateProfile: (
        nickname: String,
        avatarColorHex: String,
        isOnline: Boolean,
        statusText: String,
        bioText: String,
        newPhotoUri: Uri?,
        removePhoto: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    com.example.ui.screens.MyProfileScreen(
        member = member,
        onUpdateProfile = onUpdateProfile,
        onDismiss = onDismiss
    )
}

@Composable
fun PinVerificationDialog(
    title: String = "Contraseña de Papá",
    subtitle: String = "Ingresa el PIN de 4 dígitos para entrar",
    pinLength: Int = 4,
    lockoutSecondsRemaining: Int = 0,
    onVerify: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val isLockedOut = lockoutSecondsRemaining > 0

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Seguridad de perfil",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))

                // PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pinLength) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isLockedOut || isError -> MaterialTheme.colorScheme.error
                                        filled -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isLockedOut || isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                if (isLockedOut) {
                    Text(
                        text = "Demasiados intentos. Espera ${lockoutSecondsRemaining}s.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                } else if (isError) {
                    Text(
                        text = "Clave incorrecta. Intenta de nuevo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Spacer(modifier = Modifier.height(12.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "" -> Spacer(modifier = Modifier.size(58.dp))
                                    "DEL" -> Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .minimumInteractiveComponentSize()
                                            .clickable(enabled = !isLockedOut) {
                                                if (entered.isNotEmpty()) {
                                                    entered = entered.dropLast(1)
                                                    isError = false
                                                }
                                            }
                                            .testTag("pin_backspace"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Borrar dígito",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                            alpha = if (isLockedOut) 0.35f else 0.7f
                                        ),
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = !isLockedOut) {
                                                if (entered.length < pinLength) {
                                                    isError = false
                                                    val next = entered + key
                                                    entered = next
                                                    if (next.length == pinLength) {
                                                        if (onVerify(next)) {
                                                            onSuccess()
                                                        } else {
                                                            isError = true
                                                            entered = ""
                                                        }
                                                    }
                                                }
                                            }
                                            .testTag("pin_key_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isLockedOut) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pin_cancel_button")
                    ) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}
