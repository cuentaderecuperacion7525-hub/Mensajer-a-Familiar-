package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.FamilyStatusEntity
import com.example.data.model.JsonHelpers
import com.example.util.ImageCompressionHelper
import com.example.util.MomentsPrivacyMode
import com.example.util.MomentsPrivacyPolicy
import com.example.util.TimeFormatters
import com.example.util.parseHexColor

@Composable
fun MomentsPrivacyDialog(
    currentPolicy: MomentsPrivacyPolicy,
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    onSave: (MomentsPrivacyMode, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember(currentPolicy) { mutableStateOf(currentPolicy.mode) }
    var selectedMemberIds by remember(currentPolicy) {
        mutableStateOf(
            if (currentPolicy.mode == MomentsPrivacyMode.SELECTED_MEMBERS) {
                currentPolicy.allowedMemberIds
            } else {
                allMembers.filter { it.id != activeMemberId }.map { it.id }.toSet()
            }
        )
    }
    val candidateMembers = remember(allMembers, activeMemberId) {
        allMembers.filter { it.id != activeMemberId }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .testTag("moments_privacy_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Privacidad de mis momentos",
                    style = MaterialTheme.typography.headlineSmall
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Elige quiénes podrán ver por defecto los nuevos momentos que publiques.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    MomentsPrivacyOptionCard(
                        title = "Toda la familia",
                        subtitle = "Todos los integrantes de tu familia podrán ver tus momentos.",
                        selected = selectedMode == MomentsPrivacyMode.EVERYONE,
                        tag = "moments_privacy_everyone",
                        onClick = { selectedMode = MomentsPrivacyMode.EVERYONE }
                    )

                    MomentsPrivacyOptionCard(
                        title = "Familiares elegidos",
                        subtitle = if (selectedMode == MomentsPrivacyMode.SELECTED_MEMBERS && selectedMemberIds.isEmpty()) {
                            "Si no marcas a nadie, solo tú podrás verlos."
                        } else {
                            "Solo las personas marcadas en esta lista podrán verlos."
                        },
                        selected = selectedMode == MomentsPrivacyMode.SELECTED_MEMBERS,
                        tag = "moments_privacy_selected",
                        onClick = { selectedMode = MomentsPrivacyMode.SELECTED_MEMBERS }
                    )

                    if (selectedMode == MomentsPrivacyMode.SELECTED_MEMBERS) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        if (candidateMembers.isEmpty()) {
                            Text(
                                text = "No hay otros familiares disponibles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            candidateMembers.forEach { member ->
                                val checked = selectedMemberIds.contains(member.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedMemberIds = if (checked) {
                                                selectedMemberIds - member.id
                                            } else {
                                                selectedMemberIds + member.id
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("moments_privacy_member_${member.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedMemberIds = if (isChecked) {
                                                selectedMemberIds + member.id
                                            } else {
                                                selectedMemberIds - member.id
                                            }
                                        }
                                    )
                                    MemberAvatar(
                                        emoji = member.avatarEmoji,
                                        colorHex = member.avatarColorHex,
                                        photoData = member.avatarPhotoData,
                                        nameForInitials = member.name,
                                        size = 34.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = member.roleLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(selectedMode, selectedMemberIds)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("moments_privacy_save")
                    ) {
                        Text("Guardar")
                    }
                }
            }
        }
    }
}

@Composable
private fun MomentsPrivacyOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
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
fun MyPublishedMomentsDialog(
    myStatuses: List<FamilyStatusEntity>,
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    onOpenMyStatuses: () -> Unit,
    onDeleteStatus: (String) -> Unit,
    onAddStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    val membersMap = remember(allMembers) { allMembers.associateBy { it.id } }
    val ordered = remember(myStatuses) { myStatuses.sortedByDescending { it.createdAt } }
    var pendingDeleteStatus by remember { mutableStateOf<FamilyStatusEntity?>(null) }

    pendingDeleteStatus?.let { toDelete ->
        Dialog(
            onDismissRequest = { pendingDeleteStatus = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .testTag("my_moment_delete_confirm_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "¿Eliminar este momento?",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Dejará de estar visible para toda tu familia y no podrás recuperarlo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { pendingDeleteStatus = null }) {
                            Text("Cancelar")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onDeleteStatus(toDelete.id)
                                pendingDeleteStatus = null
                            },
                            modifier = Modifier.testTag("my_moment_delete_confirm")
                        ) {
                            Text("Eliminar")
                        }
                    }
                }
            }
        }
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .testTag("my_published_moments_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Mis momentos publicados",
                    style = MaterialTheme.typography.headlineSmall
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (ordered.isEmpty()) {
                        Text(
                            text = "No tienes momentos activos en las últimas 24 horas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(vertical = 8.dp)
                                .testTag("my_moments_empty_state")
                        )
                    } else {
                        ordered.forEach { st ->
                            val viewerCount = JsonHelpers.decodeStringList(st.viewedByMemberIdsJson)
                                .distinct()
                                .count { it.isNotBlank() && it != activeMemberId }
                            val viewsText = if (viewerCount == 1) "1 vista" else "$viewerCount vistas"
                            val audienceIds = st.visibleToMemberIds ?: st.overlayBundle?.audienceMemberIds
                            val audienceText = when {
                                audienceIds == null -> "Toda la familia"
                                audienceIds.isEmpty() -> "Solo tú"
                                audienceIds.size == 1 -> membersMap[audienceIds.first()]?.name ?: "1 familiar"
                                else -> "${audienceIds.size} familiares"
                            }
                            val labelText = when {
                                st.text.isNotBlank() -> st.text
                                st.isVideo -> "Video (${st.videoDurationSec}s)"
                                !st.mediaUri.isNullOrBlank() -> "Foto compartida"
                                else -> "Momento"
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenMyStatuses()
                                    }
                                    .testTag("my_moment_card_${st.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (st.isVideo) Color(0xFF111827)
                                                else parseHexColor(st.backgroundHex, Color(0xFF128C7E))
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            st.isVideo -> {
                                                val thumb = st.videoThumbnailData?.takeIf { it.isNotBlank() }
                                                    ?.let { ImageCompressionHelper.resolveCoilModel(it) }
                                                if (thumb != null) {
                                                    AsyncImage(
                                                        model = thumb,
                                                        contentDescription = "Video",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(44.dp)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Video",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            !st.mediaUri.isNullOrBlank() -> {
                                                AsyncImage(
                                                    model = ImageCompressionHelper.resolveCoilModel(st.mediaUri),
                                                    contentDescription = "Foto de momento",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(44.dp)
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = st.text.ifBlank { "✨" },
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    lineHeight = 11.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = labelText,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${TimeFormatters.formatStatusTime(st.createdAt)} · $viewsText · $audienceText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenMyStatuses()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("my_moment_view_${st.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Visibility,
                                            contentDescription = "Ver momento",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    IconButton(
                                        onClick = { pendingDeleteStatus = st },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("my_moment_delete_${st.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Eliminar momento",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onDismiss()
                            onAddStatus()
                        },
                        modifier = Modifier.testTag("my_moments_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Publicar")
                    }
                }
            }
        }
    }
}

@Composable
fun MutedMomentsDialog(
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    mutedMemberIds: Set<String>,
    onToggleMuteMember: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val candidates = remember(allMembers, activeMemberId) {
        allMembers.filter { it.id != activeMemberId }.sortedBy { it.name.lowercase() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .testTag("muted_moments_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Momentos silenciados",
                    style = MaterialTheme.typography.headlineSmall
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Los familiares silenciados quedarán ocultos en Momentos y no encenderán el punto de novedades.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (candidates.isEmpty()) {
                        Text(
                            text = "No hay otros familiares en la lista.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        candidates.forEach { member ->
                            val isMuted = mutedMemberIds.contains(member.id)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onToggleMuteMember(member.id) }
                                    .testTag("muted_moment_row_${member.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatar(
                                        emoji = member.avatarEmoji,
                                        colorHex = member.avatarColorHex,
                                        photoData = member.avatarPhotoData,
                                        nameForInitials = member.name,
                                        size = 38.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isMuted) "Silenciado" else "Visible en Momentos",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isMuted,
                                        onCheckedChange = { onToggleMuteMember(member.id) },
                                        modifier = Modifier.testTag("muted_moment_switch_${member.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Listo")
                    }
                }
            }
        }
    }
}
