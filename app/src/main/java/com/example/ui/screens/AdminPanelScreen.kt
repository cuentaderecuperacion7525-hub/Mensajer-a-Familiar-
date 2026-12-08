package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.ChatThreadEntity
import com.example.data.model.ChatType
import com.example.data.model.FamilyMemberEntity
import com.example.data.model.JsonHelpers
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.AvatarColors
import com.example.util.MemberVisibilityHelper
import com.example.util.parseHexColor

private val MemberEmojis = listOf("👨🏽", "👩🏽", "🧑🏽‍🎓", "👧🏽", "👴🏽", "👵🏽", "🧑🏽", "🐶")
private val GroupEmojis = listOf("🏡", "⚽", "🛒", "🎉", "✈️", "📚", "🍽️", "❤️")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    members: List<FamilyMemberEntity>,
    chats: List<ChatThreadEntity>,
    currentMemberId: String?,
    familyName: String,
    inviteCode: String,
    currentMasterPin: String,
    currentSwitchPin: String,
    currentUpdateRepo: String,
    onBack: () -> Unit,
    onSaveMember: (id: String?, name: String, role: String, isAdmin: Boolean, color: String, emoji: String, phoneNumber: String, bioText: String, newPhotoUri: Uri?, removePhoto: Boolean) -> Unit,
    onDeleteMember: (String) -> Unit,
    onSaveGroup: (id: String?, title: String, color: String, emoji: String, participantIds: List<String>) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onUpdateMasterPin: (String) -> Unit,
    onUpdateSwitchPin: (String) -> Unit,
    onUpdateRepoSlug: (String) -> Unit,
    onChangeFamilySpace: () -> Unit,
    onReleaseMemberDevice: (String) -> Unit = {},
    onVerifyMasterPin: (String) -> Boolean = { it == currentMasterPin },
    onSaveMemberWithRestriction: ((id: String?, name: String, role: String, isAdmin: Boolean, color: String, emoji: String, phoneNumber: String, bioText: String, newPhotoUri: Uri?, removePhoto: Boolean, restrictedToMemberId: String) -> Unit)? = null,
    canManageIsolatedProfiles: Boolean = true,
    isCloudAdminAuthorized: Boolean = true,
    currentAuthUid: String = "",
    familyId: String = "",
    onOpenDiagnostics: (() -> Unit)? = null
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isImeVisible = WindowInsets.isImeVisible

    BackHandler(enabled = isImeVisible) {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    var selectedSection by remember { mutableIntStateOf(0) }
    var editingMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var showMemberDialog by remember { mutableStateOf(false) }

    var editingGroup by remember { mutableStateOf<ChatThreadEntity?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }

    val groups = remember(chats) { chats.filter { it.type == ChatType.GROUP } }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Panel de Administración", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = familyName.ifBlank { "Control familiar" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            if (selectedSection == 0) {
                FloatingActionButton(
                    onClick = {
                        editingMember = null
                        showMemberDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("admin_add_member_fab")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "Crear miembro")
                }
            } else if (selectedSection == 1) {
                FloatingActionButton(
                    onClick = {
                        editingGroup = null
                        showGroupDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("admin_add_group_fab")
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = "Crear grupo")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 650.dp)) {
                if (!isCloudAdminAuthorized) {
                    val clipboard = LocalClipboardManager.current
                    var uidCopied by remember { mutableStateOf(false) }
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("admin_cloud_permission_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Permiso en la nube pendiente para este dispositivo",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = if (currentAuthUid.isNotBlank()) {
                                    "Tu UID actual (${currentAuthUid.take(10)}…) no está en ownerUid/adminUids en Firestore (famichat-prod). Copia tu UID y actualiza el documento familiar."
                                } else {
                                    "Tu sesión actual aún no coincide con ownerUid/adminUids en Firestore (famichat-prod)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (currentAuthUid.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(currentAuthUid))
                                            uidCopied = true
                                        },
                                        modifier = Modifier.testTag("admin_banner_copy_uid_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (uidCopied) "UID copiado" else "Copiar UID")
                                    }
                                }
                                if (onOpenDiagnostics != null) {
                                    Button(
                                        onClick = onOpenDiagnostics,
                                        modifier = Modifier.testTag("admin_banner_open_diagnostics_button")
                                    ) {
                                        Text("Ir a Diagnóstico")
                                    }
                                }
                            }
                        }
                    }
                }
                TabRow(selectedTabIndex = selectedSection) {
                    Tab(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        text = { Text("Miembros (${members.size})") },
                        modifier = Modifier.testTag("admin_tab_members")
                    )
                    Tab(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        text = { Text("Grupos (${groups.size})") },
                        modifier = Modifier.testTag("admin_tab_groups")
                    )
                    Tab(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        text = { Text("Seguridad") },
                        modifier = Modifier.testTag("admin_tab_pin")
                    )
                }

                when (selectedSection) {
                    0 -> AdminMembersList(
                        members = members,
                        currentMemberId = currentMemberId,
                        familyId = familyId,
                        onEdit = {
                            editingMember = it
                            showMemberDialog = true
                        },
                        onDelete = onDeleteMember,
                        onReleaseDevice = onReleaseMemberDevice
                    )
                    1 -> AdminGroupsList(
                        groups = groups,
                        members = members,
                        onEdit = {
                            editingGroup = it
                            showGroupDialog = true
                        },
                        onDelete = onDeleteGroup
                    )
                    2 -> AdminPinSettings(
                        currentSwitchPin = currentSwitchPin,
                        onUpdateMasterPin = onUpdateMasterPin,
                        onUpdateSwitchPin = onUpdateSwitchPin,
                        onVerifyMasterPin = onVerifyMasterPin
                    )
                }
            }
        }
    }

    if (showMemberDialog) {
        MemberEditorDialog(
            initial = editingMember,
            allMembers = members,
            canManageIsolatedProfiles = canManageIsolatedProfiles,
            onDismiss = { showMemberDialog = false },
            onSave = { name, role, isAdmin, color, emoji, phoneNumber, bio, newPhotoUri, removePhoto, restrictedToMemberId ->
                val withRestriction = onSaveMemberWithRestriction
                if (withRestriction != null) {
                    withRestriction(
                        editingMember?.id,
                        name,
                        role,
                        isAdmin,
                        color,
                        emoji,
                        phoneNumber,
                        bio,
                        newPhotoUri,
                        removePhoto,
                        restrictedToMemberId
                    )
                } else {
                    onSaveMember(editingMember?.id, name, role, isAdmin, color, emoji, phoneNumber, bio, newPhotoUri, removePhoto)
                }
                showMemberDialog = false
            }
        )
    }

    if (showGroupDialog) {
        GroupEditorDialog(
            initial = editingGroup,
            members = members,
            onDismiss = { showGroupDialog = false },
            onSave = { title, color, emoji, participantIds ->
                onSaveGroup(editingGroup?.id, title, color, emoji, participantIds)
                showGroupDialog = false
            }
        )
    }
}

@Composable
private fun AdminMembersList(
    members: List<FamilyMemberEntity>,
    currentMemberId: String?,
    familyId: String = "",
    onEdit: (FamilyMemberEntity) -> Unit,
    onDelete: (String) -> Unit,
    onReleaseDevice: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var pendingReleaseMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var copiedCodeMemberId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(members, key = { it.id }) { member ->
            val hasBoundDevice = member.activeDeviceId.isNotBlank()
            val hasLinkedAccountOnly = !hasBoundDevice && member.linkedAuthUid.isNotBlank()
            val canRelease = (hasBoundDevice || hasLinkedAccountOnly) && member.id != currentMemberId
            val deviceStatusLabel = when {
                hasBoundDevice -> "En uso en: ${member.activeDeviceLabel.ifBlank { "Teléfono vinculado" }}"
                hasLinkedAccountOnly -> "Cuenta vinculada (sin teléfono)"
                else -> "Sin dispositivo vinculado"
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MemberAvatar(
                            emoji = member.avatarEmoji,
                            colorHex = member.avatarColorHex,
                            photoData = member.avatarPhotoData,
                            size = 48.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(member.name, style = MaterialTheme.typography.titleMedium)
                                if (member.isAdmin) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.Filled.Shield,
                                        contentDescription = "Administrador",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                member.roleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (member.restrictedToMemberId.isNotBlank()) {
                                val targetAdminName = members.find { it.id == member.restrictedToMemberId }?.name ?: "administrador"
                                Text(
                                    text = "Perfil aislado · Solo con $targetAdminName",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (!member.isAdmin) {
                                Text(
                                    text = "Perfil familiar · visible para todos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onEdit(member) },
                            modifier = Modifier.testTag("edit_member_${member.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar miembro")
                        }
                        if (member.id != currentMemberId) {
                            IconButton(
                                onClick = { onDelete(member.id) },
                                modifier = Modifier.testTag("delete_member_${member.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Eliminar miembro",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (member.restrictedToMemberId.isNotBlank() && familyId.isNotBlank()) {
                        val privateCode = remember(familyId, member.id, member.restrictedToMemberId) {
                            MemberVisibilityHelper.computeIsolatedAccessCode(
                                familyId = familyId,
                                memberId = member.id,
                                restrictedToMemberId = member.restrictedToMemberId
                            )
                        }
                        if (privateCode.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Clave privada: $privateCode",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("isolated_access_code_${member.id}")
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(privateCode))
                                            copiedCodeMemberId = member.id
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("copy_isolated_code_${member.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (copiedCodeMemberId == member.id) "Copiada" else "Copiar")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasBoundDevice) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhoneAndroid,
                                contentDescription = null,
                                tint = if (hasBoundDevice) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = deviceStatusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasBoundDevice) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("member_device_status_${member.id}")
                            )
                            if (canRelease) {
                                TextButton(
                                    onClick = { pendingReleaseMember = member },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("release_member_device_${member.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LinkOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Liberar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingReleaseMember?.let { target ->
        val deviceLabel = if (target.activeDeviceId.isNotBlank()) {
            target.activeDeviceLabel.ifBlank { "su dispositivo actual" }
        } else {
            "la cuenta vinculada anteriormente"
        }
        AlertDialog(
            onDismissRequest = { pendingReleaseMember = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.LinkOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text("¿Liberar dispositivo de ${target.name}?")
            },
            text = {
                Text(
                    "Se cerrará la sesión en $deviceLabel y este perfil quedará libre para abrirse en otro teléfono."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReleaseDevice(target.id)
                        pendingReleaseMember = null
                    },
                    modifier = Modifier.testTag("confirm_release_device_button")
                ) {
                    Text("Liberar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingReleaseMember = null },
                    modifier = Modifier.testTag("cancel_release_device_button")
                ) {
                    Text("Cancelar")
                }
            },
            modifier = Modifier.testTag("release_device_confirm_dialog")
        )
    }
}

@Composable
private fun AdminGroupsList(
    groups: List<ChatThreadEntity>,
    members: List<FamilyMemberEntity>,
    onEdit: (ChatThreadEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    val membersMap = remember(members) { members.associateBy { it.id } }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(groups, key = { it.id }) { group ->
            val pIds = JsonHelpers.decodeStringList(group.participantIdsJson)
            val participantNames = pIds.mapNotNull { membersMap[it]?.name }.joinToString(", ")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemberAvatar(
                        emoji = group.avatarEmoji,
                        colorHex = group.avatarColorHex,
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(group.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${pIds.size} miembros: $participantNames",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onEdit(group) },
                        modifier = Modifier.testTag("edit_group_${group.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar grupo")
                    }
                    IconButton(
                        onClick = { onDelete(group.id) },
                        modifier = Modifier.testTag("delete_group_${group.id}")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Eliminar grupo",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPinSettings(
    currentSwitchPin: String,
    onUpdateMasterPin: (String) -> Unit,
    onUpdateSwitchPin: (String) -> Unit,
    onVerifyMasterPin: (String) -> Boolean
) {
    var currentInput by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    var newSwitchPin by remember { mutableStateOf("") }
    var switchFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = "Clave de Switch",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Clave de Switch (Salir de perfil)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    "Si alguien entra por error a otro perfil, necesitará esta clave de 4 dígitos autorizada por Papá para usar la opción Switch y volver al selector.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clave activa actual:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = currentSwitchPin,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("admin_active_switch_pin")
                        )
                    }
                }

                OutlinedTextField(
                    value = newSwitchPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newSwitchPin = it },
                    label = { Text("Nueva clave de Switch (4 dígitos)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_new_switch_pin_input")
                )

                if (switchFeedback != null) {
                    Text(
                        text = switchFeedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        if (newSwitchPin.length != 4) {
                            switchFeedback = "La clave de Switch debe tener exactamente 4 dígitos."
                        } else {
                            switchFeedback = null
                            onUpdateSwitchPin(newSwitchPin)
                            newSwitchPin = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_save_switch_pin_button")
                ) {
                    Text("Guardar clave de Switch")
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Key,
                        contentDescription = "Contraseña de Papá",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Contraseña de acceso de Papá",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    "Protege el ingreso al perfil administrador de Papá y el control familiar (PIN de 4 dígitos).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = currentInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) currentInput = it },
                    label = { Text("PIN actual (4 dígitos)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_current_pin_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Nuevo PIN (4 dígitos)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirmar nuevo PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_confirm_pin_input")
                )

                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        when {
                            !onVerifyMasterPin(currentInput) -> feedback = "El PIN actual no coincide."
                            newPin.length != 4 -> feedback = "El nuevo PIN debe tener exactamente 4 dígitos."
                            newPin != confirmPin -> feedback = "Los nuevos PIN no coinciden."
                            else -> {
                                feedback = null
                                onUpdateMasterPin(newPin)
                                currentInput = ""
                                newPin = ""
                                confirmPin = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_pin_button")
                ) {
                    Text("Guardar nuevo PIN")
                }
            }
        }
    }
}

@Composable
private fun MemberEditorDialog(
    initial: FamilyMemberEntity?,
    allMembers: List<FamilyMemberEntity>,
    canManageIsolatedProfiles: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (name: String, role: String, isAdmin: Boolean, color: String, emoji: String, phoneNumber: String, bioText: String, newPhotoUri: Uri?, removePhoto: Boolean, restrictedToMemberId: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(initial?.roleLabel ?: "") }
    var phone by remember { mutableStateOf(initial?.phoneNumber ?: "") }
    var bioText by remember { mutableStateOf(initial?.bioText ?: "") }
    var isAdmin by remember { mutableStateOf(initial?.isAdmin ?: false) }
    val adminCandidates = remember(allMembers, initial?.id) {
        allMembers.filter { it.isAdmin && it.id != initial?.id }
    }
    val defaultAdmin = remember(adminCandidates) {
        adminCandidates.firstOrNull {
            it.name.contains("José", ignoreCase = true) || it.name.contains("Jose", ignoreCase = true)
        } ?: adminCandidates.firstOrNull()
    }
    var isIsolated by remember {
        mutableStateOf(
            !(initial?.isAdmin ?: false) &&
                initial?.restrictedToMemberId?.isNotBlank() == true
        )
    }
    var restrictedTargetId by remember(initial?.id) {
        mutableStateOf(
            initial?.restrictedToMemberId
                ?.takeIf { savedId -> adminCandidates.any { it.id == savedId } }
                ?: defaultAdmin?.id.orEmpty()
        )
    }
    val adminCandidateIds = remember(adminCandidates) { adminCandidates.map { it.id } }
    LaunchedEffect(adminCandidateIds) {
        if (restrictedTargetId.isNotBlank() && restrictedTargetId !in adminCandidateIds) {
            restrictedTargetId = adminCandidates.firstOrNull {
                it.name.contains("José", ignoreCase = true) || it.name.contains("Jose", ignoreCase = true)
            }?.id ?: adminCandidateIds.firstOrNull().orEmpty()
        } else if (restrictedTargetId.isBlank() && adminCandidateIds.isNotEmpty()) {
            restrictedTargetId = adminCandidates.firstOrNull {
                it.name.contains("José", ignoreCase = true) || it.name.contains("Jose", ignoreCase = true)
            }?.id ?: adminCandidateIds.first()
        }
    }
    var selectedColor by remember { mutableStateOf(initial?.avatarColorHex ?: AvatarColors.first()) }
    var selectedEmoji by remember { mutableStateOf(initial?.avatarEmoji ?: MemberEmojis.first()) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pendingPhotoUri = uri
                removePhoto = false
            }
        }
    )

    val previewPhoto = when {
        pendingPhotoUri != null -> pendingPhotoUri.toString()
        removePhoto -> ""
        else -> initial?.avatarPhotoData.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo miembro" else "Editar miembro") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(
                        emoji = selectedEmoji,
                        colorHex = selectedColor,
                        photoData = previewPhoto,
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                com.example.util.SystemPromptSuppression.suppressNextBiometricRelock()
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (previewPhoto.isBlank()) "Foto de galería" else "Cambiar foto")
                        }
                        if (previewPhoto.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    pendingPhotoUri = null
                                    removePhoto = true
                                }
                            ) {
                                Text("Usar solo emoji", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. Abuela, Hermana)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Rol familiar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("member_role_input")
                )
                if (!isAdmin && canManageIsolatedProfiles && adminCandidates.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isIsolated) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isIsolated) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = if (isIsolated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Perfil aislado (solo un administrador)",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "Oculto para los demás; entra solo con clave privada y únicamente habla con el administrador elegido.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = isIsolated,
                                    onCheckedChange = { checked ->
                                        isIsolated = checked
                                        if (checked && restrictedTargetId.isBlank()) {
                                            restrictedTargetId = defaultAdmin?.id.orEmpty()
                                        }
                                    },
                                    modifier = Modifier.testTag("member_isolated_switch")
                                )
                            }
                            if (isIsolated) {
                                Text(
                                    text = "Administrador autorizado",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    adminCandidates.forEach { admin ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { restrictedTargetId = admin.id }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = restrictedTargetId == admin.id,
                                                onClick = { restrictedTargetId = admin.id }
                                            )
                                            Text(
                                                text = "${admin.avatarEmoji} ${admin.name}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = bioText,
                    onValueChange = { if (it.length <= 120) bioText = it },
                    label = { Text("Bio o frase personal (opcional)") },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("member_bio_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Teléfono (opcional para marcar)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )
                Text("Avatar", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MemberEmojis) { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = if (selectedEmoji == emoji) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { selectedEmoji = emoji }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
                Text("Color de perfil", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AvatarColors) { hex ->
                        val color = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = if (selectedColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Permisos de Administrador", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isAdmin,
                        onCheckedChange = { checked ->
                            isAdmin = checked
                            if (checked) isIsolated = false
                        }
                    )
                }
            }
        },
        confirmButton = {
            val resolvedRestriction = if (!isAdmin && isIsolated) restrictedTargetId else ""
            Button(
                onClick = {
                    onSave(
                        name,
                        role,
                        isAdmin,
                        selectedColor,
                        selectedEmoji,
                        phone,
                        bioText,
                        pendingPhotoUri,
                        removePhoto,
                        resolvedRestriction
                    )
                },
                enabled = name.isNotBlank() && role.isNotBlank() && (!isIsolated || resolvedRestriction.isNotBlank()),
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun GroupEditorDialog(
    initial: ChatThreadEntity?,
    members: List<FamilyMemberEntity>,
    onDismiss: () -> Unit,
    onSave: (title: String, color: String, emoji: String, participantIds: List<String>) -> Unit
) {
    val eligibleMembers = remember(members) {
        members.filter { !MemberVisibilityHelper.isMemberRestricted(it) }
    }
    val eligibleIds = remember(eligibleMembers) { eligibleMembers.map { it.id } }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var selectedColor by remember { mutableStateOf(initial?.avatarColorHex ?: AvatarColors.first()) }
    var selectedEmoji by remember { mutableStateOf(initial?.avatarEmoji ?: GroupEmojis.first()) }
    val selectedParticipants = remember(initial?.id) {
        mutableStateListOf<String>().apply {
            val validIds = eligibleIds.toSet()
            if (initial != null) {
                addAll(JsonHelpers.decodeStringList(initial.participantIdsJson).filter { it in validIds })
            } else {
                addAll(eligibleIds)
            }
        }
    }
    LaunchedEffect(eligibleIds) {
        val validIds = eligibleIds.toSet()
        selectedParticipants.retainAll(validIds)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo grupo familiar" else "Editar grupo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre del grupo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("group_title_input")
                )
                Text("Ícono del grupo", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GroupEmojis) { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = if (selectedEmoji == emoji) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { selectedEmoji = emoji }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AvatarColors) { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = if (selectedColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                Text("Participantes (${selectedParticipants.size})", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    eligibleMembers.forEach { member ->
                        val checked = selectedParticipants.contains(member.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) selectedParticipants.remove(member.id)
                                    else selectedParticipants.add(member.id)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (!selectedParticipants.contains(member.id)) selectedParticipants.add(member.id)
                                    } else {
                                        selectedParticipants.remove(member.id)
                                    }
                                }
                            )
                            Text("${member.avatarEmoji} ${member.name}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, selectedColor, selectedEmoji, selectedParticipants.toList()) },
                enabled = title.isNotBlank() && selectedParticipants.size >= 2,
                modifier = Modifier.testTag("save_group_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
