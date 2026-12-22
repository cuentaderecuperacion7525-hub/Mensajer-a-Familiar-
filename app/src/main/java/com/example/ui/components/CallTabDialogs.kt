package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calls.CallPrivacyMode
import com.example.calls.CallPrivacyPolicy
import com.example.calls.ScheduledCallItem
import com.example.data.model.CallType
import com.example.data.model.ChatThreadEntity
import com.example.data.model.ChatType
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.JsonHelpers
import com.example.ui.viewmodel.ChatThreadUi
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduleCallTargetOption(
    val chatId: String,
    val title: String,
    val emoji: String,
    val colorHex: String,
    val subtitle: String
)

@Composable
fun WhoCanCallMeDialog(
    currentPolicy: CallPrivacyPolicy,
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    onSave: (CallPrivacyMode, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember(currentPolicy) { mutableStateOf(currentPolicy.mode) }
    var selectedMemberIds by remember(currentPolicy) {
        mutableStateOf(
            if (currentPolicy.mode == CallPrivacyMode.SELECTED_MEMBERS) {
                currentPolicy.allowedMemberIds
            } else {
                allMembers.filter { it.id != activeMemberId }.map { it.id }.toSet()
            }
        )
    }
    val candidateMembers = remember(allMembers, activeMemberId) {
        allMembers.filter { it.id != activeMemberId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("who_can_call_dialog"),
        title = { Text("¿Quién puede llamarme?") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Elige quiénes pueden hacer sonar tu teléfono en llamadas de voz y videollamadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PrivacyModeOptionCard(
                    title = "Todos en la familia",
                    subtitle = "Cualquier integrante de tu familia puede llamarte.",
                    selected = selectedMode == CallPrivacyMode.EVERYONE,
                    tag = "who_can_call_everyone",
                    onClick = { selectedMode = CallPrivacyMode.EVERYONE }
                )

                PrivacyModeOptionCard(
                    title = "Solo administradores",
                    subtitle = "Únicamente los administradores podrán llamarte.",
                    selected = selectedMode == CallPrivacyMode.ADMINS_ONLY,
                    tag = "who_can_call_admins",
                    onClick = { selectedMode = CallPrivacyMode.ADMINS_ONLY }
                )

                PrivacyModeOptionCard(
                    title = "Familiares elegidos",
                    subtitle = "Solo las personas que marques en esta lista.",
                    selected = selectedMode == CallPrivacyMode.SELECTED_MEMBERS,
                    tag = "who_can_call_selected",
                    onClick = { selectedMode = CallPrivacyMode.SELECTED_MEMBERS }
                )

                if (selectedMode == CallPrivacyMode.SELECTED_MEMBERS) {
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedMemberIds = if (checked) {
                                            selectedMemberIds - member.id
                                        } else {
                                            selectedMemberIds + member.id
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("who_can_call_member_${member.id}"),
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedMode, selectedMemberIds)
                    onDismiss()
                },
                modifier = Modifier.testTag("who_can_call_save")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun PrivacyModeOptionCard(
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(modifier = Modifier.width(6.dp))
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
fun ClearCallLogConfirmDialog(
    onConfirmClear: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("clear_call_log_dialog"),
        title = { Text("¿Borrar registro de llamadas?") },
        text = {
            Text(
                text = "Se limpiará todo tu historial de llamadas visible en este perfil. Los demás familiares conservarán su propio historial.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmClear()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("clear_call_log_confirm")
            ) {
                Text("Borrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun ScheduledCallsDialog(
    scheduledCalls: List<ScheduledCallItem>,
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    chats: List<ChatThreadEntity>,
    onScheduleCall: (targetChatId: String, targetTitle: String, targetEmoji: String, targetColorHex: String, callType: CallType, scheduledAtMs: Long, note: String) -> Unit,
    onDeleteScheduledCall: (String) -> Unit,
    onStartCall: (chatId: String, title: String, emoji: String, colorHex: String, callType: CallType) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val targetOptions = remember(activeMemberId, allMembers, chats) {
        buildList {
            allMembers.filter { it.id != activeMemberId }.forEach { m ->
                val directChat = chats.find { c ->
                    c.type == ChatType.DIRECT && JsonHelpers.decodeStringList(c.participantIdsJson).let {
                        activeMemberId in it && m.id in it
                    }
                }
                add(
                    ScheduleCallTargetOption(
                        chatId = directChat?.id ?: "virtual_direct_${m.id}",
                        title = m.name,
                        emoji = m.avatarEmoji,
                        colorHex = m.avatarColorHex,
                        subtitle = m.roleLabel
                    )
                )
            }
            chats.filter { it.type == ChatType.GROUP }.forEach { g ->
                add(
                    ScheduleCallTargetOption(
                        chatId = g.id,
                        title = g.title,
                        emoji = g.avatarEmoji,
                        colorHex = g.avatarColorHex,
                        subtitle = "Grupo familiar"
                    )
                )
            }
        }
    }

    var showCreateForm by remember { mutableStateOf(false) }
    var selectedTarget by remember(targetOptions) { mutableStateOf(targetOptions.firstOrNull()) }
    var selectedCallType by remember { mutableStateOf(CallType.VOICE) }
    var scheduledAtMs by remember {
        mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L)
    }
    var note by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("EEE dd MMM · h:mm a", Locale.forLanguageTag("es-MX")) }

    if (showCreateForm) {
        Dialog(
            onDismissRequest = { showCreateForm = false },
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
                    .testTag("scheduled_calls_dialog")
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Programar llamada",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "¿Con quién deseas hablar?",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            targetOptions.forEach { option ->
                                val isSelected = selectedTarget?.chatId == option.chatId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedTarget = option }
                                        .testTag("schedule_target_${option.chatId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${option.emoji} ${option.title}",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Tipo de llamada",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(CallType.VOICE, "Voz", "schedule_type_voice"),
                                Triple(CallType.VIDEO, "Video", "schedule_type_video")
                            ).forEach { (type, label, tag) ->
                                val isSelected = selectedCallType == type
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedCallType = type }
                                        .testTag(tag)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (type == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Fecha y hora del recordatorio",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val cal = Calendar.getInstance().apply { timeInMillis = scheduledAtMs }
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, day ->
                                            cal.set(Calendar.YEAR, year)
                                            cal.set(Calendar.MONTH, month)
                                            cal.set(Calendar.DAY_OF_MONTH, day)
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute ->
                                                    cal.set(Calendar.HOUR_OF_DAY, hour)
                                                    cal.set(Calendar.MINUTE, minute)
                                                    cal.set(Calendar.SECOND, 0)
                                                    scheduledAtMs = maxOf(cal.timeInMillis, System.currentTimeMillis() + 60_000L)
                                                },
                                                cal.get(Calendar.HOUR_OF_DAY),
                                                cal.get(Calendar.MINUTE),
                                                false
                                            ).show()
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).apply {
                                        datePicker.minDate = System.currentTimeMillis() - 60_000L
                                    }.show()
                                }
                                .testTag("schedule_datetime_picker")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = dateFormat.format(Date(scheduledAtMs)),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { scheduledAtMs = System.currentTimeMillis() + 60 * 60 * 1000L },
                                modifier = Modifier.weight(1f)
                            ) { Text("En 1 hora", maxLines = 1) }
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply {
                                        add(Calendar.DAY_OF_YEAR, 1)
                                        set(Calendar.HOUR_OF_DAY, 10)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                    }
                                    scheduledAtMs = cal.timeInMillis
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Mañana 10h", maxLines = 1) }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(120) },
                            label = { Text("Nota opcional") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("schedule_note_input")
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showCreateForm = false }) {
                            Text("Volver")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = selectedTarget != null,
                            onClick = {
                                val target = selectedTarget ?: return@Button
                                onScheduleCall(
                                    target.chatId,
                                    target.title,
                                    target.emoji,
                                    target.colorHex,
                                    selectedCallType,
                                    scheduledAtMs,
                                    note
                                )
                                showCreateForm = false
                            },
                            modifier = Modifier.testTag("schedule_save_button")
                        ) {
                            Text("Guardar")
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
                .testTag("scheduled_calls_dialog")
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Llamadas programadas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (targetOptions.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                scheduledAtMs = System.currentTimeMillis() + 60 * 60 * 1000L
                                note = ""
                                showCreateForm = true
                            },
                            modifier = Modifier.testTag("scheduled_calls_add_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Nueva llamada programada",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (scheduledCalls.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Event,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "No hay llamadas programadas aún.",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Agenda un recordatorio de voz o videollamada con algún familiar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (targetOptions.isNotEmpty()) {
                                Button(
                                    onClick = { showCreateForm = true },
                                    modifier = Modifier.testTag("scheduled_calls_empty_add_button")
                                ) {
                                    Text("Programar llamada")
                                }
                            }
                        }
                    } else {
                        scheduledCalls.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scheduled_call_item_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatar(
                                        emoji = item.targetEmoji,
                                        colorHex = item.targetColorHex,
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.targetTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val isPast = item.scheduledAtMs < System.currentTimeMillis()
                                        Text(
                                            text = if (isPast) {
                                                "${dateFormat.format(Date(item.scheduledAtMs))} · Vencida"
                                            } else {
                                                dateFormat.format(Date(item.scheduledAtMs))
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isPast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = item.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            onDismiss()
                                            onStartCall(
                                                item.targetChatId,
                                                item.targetTitle,
                                                item.targetEmoji,
                                                item.targetColorHex,
                                                item.callType
                                            )
                                        },
                                        modifier = Modifier.testTag("scheduled_call_start_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (item.callType == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                                            contentDescription = "Llamar ahora",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteScheduledCall(item.id) },
                                        modifier = Modifier.testTag("scheduled_call_delete_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Eliminar",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }
}

@Composable
fun MutedGroupsDialog(
    groupChats: List<ChatThreadUi>,
    onToggleMuteGroup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("muted_groups_dialog"),
        title = { Text("Grupos silenciados") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (groupChats.isEmpty()) {
                    Text(
                        text = "No perteneces a ningún grupo familiar todavía.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Activa o silencia las notificaciones de cada grupo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    groupChats.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleMuteGroup(item.chat.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("muted_group_row_${item.chat.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.isMuted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = if (item.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (item.isMuted) "Silenciado" else "Alertas activas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = item.isMuted,
                                onCheckedChange = { onToggleMuteGroup(item.chat.id) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        }
    )
}

@Composable
fun QuickCreateGroupDialog(
    activeMemberId: String,
    allMembers: List<FamilyMemberEntity>,
    onCreateGroup: (title: String, colorHex: String, emoji: String, participantIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    val emojis = listOf("🏠", "👨‍👩‍👧‍👦", "🎉", "🏖️", "🛒", "⚽")
    val colors = listOf("#1A5FD4", "#0E7C66", "#6B4FD8", "#C94521")
    var selectedEmoji by remember { mutableStateOf(emojis.first()) }
    var selectedColor by remember { mutableStateOf(colors.first()) }
    val eligibleMembers = remember(allMembers) {
        allMembers.filter { it.restrictedToMemberId.isBlank() }
    }
    var selectedMemberIds by remember(eligibleMembers, activeMemberId) {
        mutableStateOf(
            eligibleMembers.map { it.id }.toSet().ifEmpty { setOf(activeMemberId) }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("quick_create_group_dialog"),
        title = { Text("Crear grupo familiar") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it.take(40) },
                    label = { Text("Nombre del grupo") },
                    placeholder = { Text("Ej. Primos, Viaje, Casa") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_create_group_name_input")
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    emojis.chunked(3).forEach { rowEmojis ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowEmojis.forEach { emoji ->
                                val isSelected = selectedEmoji == emoji
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedEmoji = emoji }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                    ) {
                                        Text(text = emoji)
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Integrantes (mínimo 2)",
                    style = MaterialTheme.typography.labelLarge
                )
                eligibleMembers.forEach { member ->
                    val isChecked = selectedMemberIds.contains(member.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedMemberIds = if (isChecked) {
                                    selectedMemberIds - member.id
                                } else {
                                    selectedMemberIds + member.id
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedMemberIds = if (checked) {
                                    selectedMemberIds + member.id
                                } else {
                                    selectedMemberIds - member.id
                                }
                            }
                        )
                        Text(
                            text = "${member.avatarEmoji} ${member.name}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = groupName.trim().isNotEmpty() && selectedMemberIds.size >= 2,
                onClick = {
                    onCreateGroup(
                        groupName.trim(),
                        selectedColor,
                        selectedEmoji,
                        selectedMemberIds.toList()
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("quick_create_group_confirm")
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
