package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ManagedUser
import com.example.core.model.SupportReport
import com.example.core.model.UiState
import com.example.core.util.formatTimestamp
import com.example.ui.components.AdminTextField
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun UsersScreen(viewModel: AdminViewModel) {
    val usersState by viewModel.managedUsersState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()

    val canAdminOps = viewModel.activeRole.canManageAdminOps
    val canModerate = viewModel.activeRole.canModerate
    val canSupport = viewModel.activeRole.canManageSupport
    val isSuper = viewModel.activeRole.canManageSuperControls

    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    var showUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<ManagedUser?>(null) }
    var deleteTarget by remember { mutableStateOf<ManagedUser?>(null) }

    var showReportDialog by remember { mutableStateOf(false) }
    var editingReport by remember { mutableStateOf<SupportReport?>(null) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()

    val filteredUsers = users.filter {
        search.isBlank() || it.displayName.contains(search, true) || it.email.contains(search, true) || it.deviceModel.contains(search, true)
    }
    val filteredReports = reports.filter {
        search.isBlank() || it.title.contains(search, true) || it.category.contains(search, true) || it.mediaTitle.contains(search, true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Users & Support", style = MaterialTheme.typography.headlineLarge)
                Text("RBAC-protected directory & playback reports", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if ((selectedTab == 0 && canAdminOps) || (selectedTab == 1 && canSupport)) {
                Button(
                    onClick = {
                        if (selectedTab == 0) { editingUser = null; showUserDialog = true }
                        else { editingReport = null; showReportDialog = true }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(if (selectedTab == 0) "User" else "Report")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Users (${users.size})", "Reports (${reports.size})").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 2)
                ) { Text(label) }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        SearchFilterBar(query = search, onQueryChange = { search = it }, placeholder = "Search users, emails, or reports...")
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 0) {
                if (filteredUsers.isEmpty()) {
                    item {
                        MovieBoxEmptyState(
                            Icons.Outlined.Group,
                            "No user records yet",
                            "Synced MovieBox user profiles will appear here for moderation, device checks, and announcements.",
                            actionLabel = if (canAdminOps) "Register User" else null,
                            onAction = if (canAdminOps) ({ editingUser = null; showUserDialog = true }) else null
                        )
                    }
                } else items(filteredUsers, key = { it.id }) { u ->
                    ObsidianCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("v${u.appVersion.ifBlank { "-" }} • ${u.deviceModel.ifBlank { "Unknown device" }} • ${u.watchMinutes}m watched", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(u.status, if (u.status == "ACTIVE") PillTone.SUCCESS else PillTone.ERROR)
                            }
                            if (u.announcementNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Note: ${u.announcementNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (canModerate) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { viewModel.toggleUserBlock(u) }) {
                                        Icon(
                                            if (u.status == "BLOCKED") Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                                            contentDescription = if (u.status == "BLOCKED") "Unblock user" else "Block user",
                                            tint = if (u.status == "BLOCKED") StatusGreen else StatusError
                                        )
                                    }
                                    IconButton(onClick = { editingUser = u; showUserDialog = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit user")
                                    }
                                    if (isSuper) {
                                        IconButton(onClick = { deleteTarget = u }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete user", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredReports.isEmpty()) {
                    item {
                        MovieBoxEmptyState(
                            Icons.Outlined.BugReport,
                            "No reports or tickets",
                            "Playback errors, broken links, feature requests, and user feedback appear here.",
                            actionLabel = if (canSupport) "Log Report" else null,
                            onAction = if (canSupport) ({ editingReport = null; showReportDialog = true }) else null
                        )
                    }
                } else items(filteredReports, key = { it.id }) { r ->
                    ObsidianCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${r.category} • ${formatTimestamp(r.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val tone = when (r.status) {
                                    "RESOLVED" -> PillTone.SUCCESS
                                    "IN_REVIEW" -> PillTone.INFO
                                    "OPEN" -> PillTone.WARNING
                                    else -> PillTone.NEUTRAL
                                }
                                StatusPill(r.status, tone)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(r.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (r.adminReply.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Admin Reply: ${r.adminReply}", style = MaterialTheme.typography.bodySmall, color = StatusGreen)
                            }
                            if (canSupport) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { editingReport = r; showReportDialog = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Reply or update status")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUserDialog) {
        UserEditorDialog(editingUser, { viewModel.saveManagedUser(it); showUserDialog = false }, { showUserDialog = false })
    }
    if (showReportDialog) {
        ReportEditorDialog(editingReport, { viewModel.saveReport(it); showReportDialog = false }, { showReportDialog = false })
    }
    deleteTarget?.let { u ->
        ConfirmActionDialog(
            title = "Delete User Record",
            message = "Remove \"${u.displayName}\" (${u.email}) from the managed directory?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteManagedUser(u); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun UserEditorDialog(initial: ManagedUser?, onSave: (ManagedUser) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.displayName.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var version by remember { mutableStateOf(initial?.appVersion ?: "1.0") }
    var device by remember { mutableStateOf(initial?.deviceModel.orEmpty()) }
    var note by remember { mutableStateOf(initial?.announcementNote.orEmpty()) }
    var blocked by remember { mutableStateOf(initial?.status == "BLOCKED") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Register User" else "Edit User") },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminTextField(name, { name = it }, "Display Name *")
                AdminTextField(email, { email = it }, "Email *")
                AdminTextField(version, { version = it }, "App Version")
                AdminTextField(device, { device = it }, "Device Model")
                AdminTextField(note, { note = it }, "User-Specific Announcement", singleLine = false, maxLines = 2)
                FlagCheckRow("Blocked Account", blocked) { blocked = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave((initial ?: ManagedUser()).copy(displayName = name, email = email, appVersion = version, deviceModel = device, announcementNote = note, status = if (blocked) "BLOCKED" else "ACTIVE"))
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReportEditorDialog(initial: SupportReport?, onSave: (SupportReport) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var message by remember { mutableStateOf(initial?.message.orEmpty()) }
    var media by remember { mutableStateOf(initial?.mediaTitle.orEmpty()) }
    var reply by remember { mutableStateOf(initial?.adminReply.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "PLAYBACK_ERROR") }
    var status by remember { mutableStateOf(initial?.status ?: "OPEN") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Log Report" else "Update Report") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminTextField(title, { title = it }, "Title *")
                AdminTextField(media, { media = it }, "Related Movie / Series")
                AdminTextField(message, { message = it }, "Details", singleLine = false, maxLines = 3)
                AdminTextField(reply, { reply = it }, "Admin Reply", singleLine = false, maxLines = 3)
                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("OPEN", "IN_REVIEW", "RESOLVED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PLAYBACK_ERROR", "BROKEN_LINK", "BUG").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.take(8), style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave((initial ?: SupportReport()).copy(title = title, message = message, mediaTitle = media, adminReply = reply, category = category, status = status))
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
