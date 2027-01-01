package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkspaceInvite
import com.example.data.WorkspaceRole
import com.example.util.appStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedAccessSheet(
    signedInUserId: String,
    signedInEmail: String?,
    activeWorkspaceId: String,
    propertyName: String,
    ownedInvites: List<WorkspaceInvite>,
    sharedWorkspaces: List<WorkspaceInvite>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onGrantAccess: (String, String, () -> Unit) -> Unit,
    onUpdateRole: (WorkspaceInvite, String) -> Unit,
    onRevokeInvite: (WorkspaceInvite) -> Unit,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var emailInput by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(WorkspaceRole.VIEWER) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = s.sharedAccessTitle,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            Text(
                text = s.sharedAccessHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Workspace switcher if user has shared access to other accounts or is viewing one
            if (sharedWorkspaces.isNotEmpty() || activeWorkspaceId != signedInUserId) {
                Text(
                    text = s.sharedWorkspacesHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )

                val isOwnActive = activeWorkspaceId == signedInUserId
                WorkspaceRowCard(
                    title = s.ownWorkspaceTitle,
                    subtitle = signedInEmail?.takeIf { it.isNotBlank() } ?: propertyName,
                    isActive = isOwnActive,
                    activeLabel = s.activeWorkspaceBadge,
                    switchLabel = s.switchWorkspaceBtn,
                    onSelect = {
                        onSelectWorkspace(signedInUserId)
                        onDismiss()
                    },
                    selectTag = "select_own_workspace_button",
                )

                sharedWorkspaces.forEach { invite ->
                    val isActive = activeWorkspaceId == invite.ownerId
                    val roleText = if (invite.canEdit) s.roleManager else s.roleViewer
                    WorkspaceRowCard(
                        title = invite.ownerName.ifBlank { "Kazi Villa" },
                        subtitle = "${invite.ownerEmail.ifBlank { invite.ownerId }} • $roleText",
                        isActive = isActive,
                        activeLabel = s.activeWorkspaceBadge,
                        switchLabel = s.switchWorkspaceBtn,
                        leaveLabel = s.leaveWorkspaceBtn,
                        onSelect = {
                            onSelectWorkspace(invite.ownerId)
                            onDismiss()
                        },
                        onLeave = { onRevokeInvite(invite) },
                        selectTag = "select_shared_workspace_${invite.ownerId}",
                        leaveTag = "leave_shared_workspace_${invite.ownerId}",
                    )
                }

                HorizontalDivider()
            }

            // Invite family / manager to own workspace
            Text(
                text = s.sharedMembersHeader,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            OutlinedTextField(
                value = emailInput,
                onValueChange = {
                    emailInput = it
                    localError = null
                },
                label = { Text(s.addMemberEmailLabel) },
                placeholder = { Text("family.member@gmail.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                isError = localError != null,
                supportingText = localError?.let { err -> { Text(err) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shared_member_email_input"),
            )

            Text(
                text = s.inviteRoleLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedRole == WorkspaceRole.VIEWER,
                    onClick = { selectedRole = WorkspaceRole.VIEWER },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(s.roleViewer, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("invite_role_viewer_chip"),
                )
                FilterChip(
                    selected = selectedRole == WorkspaceRole.MANAGER,
                    onClick = { selectedRole = WorkspaceRole.MANAGER },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(s.roleManager, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("invite_role_manager_chip"),
                )
            }
            Text(
                text = if (selectedRole == WorkspaceRole.VIEWER) s.roleViewerDesc else s.roleManagerDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = {
                    val cleaned = emailInput.trim().lowercase()
                    when {
                        !cleaned.contains("@") || !cleaned.contains(".") -> {
                            localError = "সঠিক Gmail ঠিকানা লিখুন / Enter a valid email."
                        }
                        signedInEmail != null && cleaned == signedInEmail.trim().lowercase() -> {
                            localError = "নিজের ইমেইল যোগ করার প্রয়োজন নেই।"
                        }
                        else -> {
                            onGrantAccess(cleaned, selectedRole.name) {
                                emailInput = ""
                                localError = null
                            }
                        }
                    }
                },
                enabled = !isBusy && emailInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("grant_shared_access_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(s.addMemberBtn)
            }

            if (ownedInvites.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = s.noSharedMembersHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                ownedInvites.forEach { invite ->
                    val isManager = invite.canEdit
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = invite.memberEmail,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isManager) s.roleManager else s.roleViewer,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isManager) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                IconButton(
                                    onClick = { onRevokeInvite(invite) },
                                    modifier = Modifier.testTag("revoke_shared_access_${invite.memberEmail}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = s.revokeAccessBtn,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = !isManager,
                                    onClick = {
                                        if (isManager && !isBusy) {
                                            onUpdateRole(invite, WorkspaceRole.VIEWER.name)
                                        }
                                    },
                                    enabled = !isBusy,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    label = { Text(s.roleViewer, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("member_role_viewer_${invite.memberEmail}"),
                                )
                                FilterChip(
                                    selected = isManager,
                                    onClick = {
                                        if (!isManager && !isBusy) {
                                            onUpdateRole(invite, WorkspaceRole.MANAGER.name)
                                        }
                                    },
                                    enabled = !isBusy,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    label = { Text(s.roleManager, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("member_role_manager_${invite.memberEmail}"),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_shared_access_button"),
                ) {
                    Text(s.close)
                }
            }
        }
    }
}

@Composable
private fun WorkspaceRowCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    activeLabel: String,
    switchLabel: String,
    selectTag: String,
    onSelect: () -> Unit,
    leaveLabel: String? = null,
    leaveTag: String? = null,
    onLeave: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.background
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Home,
                contentDescription = null,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isActive) {
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            } else {
                TextButton(
                    onClick = onSelect,
                    modifier = Modifier.testTag(selectTag),
                ) {
                    Text(switchLabel)
                }
            }
            if (onLeave != null && leaveLabel != null && leaveTag != null) {
                TextButton(
                    onClick = onLeave,
                    modifier = Modifier.testTag(leaveTag),
                ) {
                    Text(leaveLabel, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
