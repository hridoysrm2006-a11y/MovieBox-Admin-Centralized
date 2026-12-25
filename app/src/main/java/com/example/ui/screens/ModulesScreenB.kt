package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.local.PreservedDownloadEntity
import com.example.core.model.AdminMember
import com.example.core.model.AdminRole
import com.example.core.model.AutomationRule
import com.example.core.model.UiState
import com.example.core.util.formatTimestamp
import com.example.ui.components.AdminTextField
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun SecurityRbacModule(viewModel: AdminViewModel) {
    val admins = (viewModel.adminsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val isSuper = viewModel.activeRole.canManageSuperControls
    var showDialog by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Zero-Trust RBAC Active", style = MaterialTheme.typography.titleMedium)
                    Text("No hardcoded passwords or Admin SDK secrets in this APK. Roles are verified strictly in Firestore security rules against verified Google emails.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (isSuper) {
                        Button(onClick = { showDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(" Add / Update Admin")
                        }
                    }
                }
            }
        }
        if (admins.isEmpty()) {
            item {
                MovieBoxEmptyState(Icons.Outlined.Security, "No additional admins yet", "Bootstrap Super Admin has full access. Add Content Managers, Moderators, Analysts, or Support Managers by UID.")
            }
        } else items(admins, key = { it.id }) { a ->
            ObsidianCard {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(a.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("UID: ${a.id.take(18)}...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(a.parsedRole.label, if (a.active) PillTone.INFO else PillTone.ERROR)
                        if (isSuper) {
                            Switch(checked = a.active, onCheckedChange = { viewModel.saveAdminMember(a.copy(active = it)) })
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var uid by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(AdminRole.CONTENT_MANAGER.name) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Assign Admin Role") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(uid, { uid = it }, "Firebase Auth UID *")
                    AdminTextField(email, { email = it }, "Verified Google Email *")
                    AdminTextField(name, { name = it }, "Display Name *")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ADMIN", "CONTENT_MANAGER", "MODERATOR").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.take(7), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ANALYST", "SUPPORT_MANAGER").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.take(7), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAdminMember(AdminMember(id = uid.trim(), email = email, displayName = name, role = role, active = true, permissions = listOf(role)))
                        showDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) { Text("Assign") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MaintenanceModule(viewModel: AdminViewModel) {
    val configs = (viewModel.configDocsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val (ver, saved) = viewModel.parseMaintenance(configs)
    var draft by remember { mutableStateOf(saved) }
    LaunchedEffect(ver) { draft = saved }
    val isSuper = viewModel.activeRole.canManageSuperControls

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard(borderColor = if (draft.emergencyLock) StatusError else com.example.ui.theme.CharcoalBorder) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance & Emergency", style = MaterialTheme.typography.titleMedium)
                        StatusPill(if (draft.emergencyLock) "LOCKED" else if (draft.maintenanceMode) "MAINT" else "NORMAL", if (draft.emergencyLock || draft.maintenanceMode) PillTone.ERROR else PillTone.SUCCESS)
                    }
                    FlagCheckRow("Maintenance Mode", draft.maintenanceMode) { draft = draft.copy(maintenanceMode = it) }
                    FlagCheckRow("Disable Playback Globally", draft.playbackDisabled) { draft = draft.copy(playbackDisabled = it) }
                    FlagCheckRow("Emergency App Lock", draft.emergencyLock) { draft = draft.copy(emergencyLock = it) }
                    AdminTextField(draft.message, { draft = draft.copy(message = it) }, "Maintenance Message", singleLine = false, maxLines = 3)
                    AdminTextField(draft.scheduledWindow, { draft = draft.copy(scheduledWindow = it) }, "Scheduled Window")
                    AdminTextField(draft.targetVersions, { draft = draft.copy(targetVersions = it) }, "Target App Versions")
                    AdminTextField(draft.disabledSourcesCsv, { draft = draft.copy(disabledSourcesCsv = it) }, "Disabled API Sources (CSV)")
                    AdminTextField(draft.emergencyNotice, { draft = draft.copy(emergencyNotice = it) }, "Emergency Notice")
                    if (isSuper) {
                        Button(onClick = { viewModel.saveMaintenanceConfig(draft, ver) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = if (draft.emergencyLock) StatusError else CinemaRed)) {
                            Text(if (draft.emergencyLock) "Apply Emergency Lock" else "Save Maintenance Config")
                        }
                        OutlinedButton(onClick = {
                            val normal = draft.copy(maintenanceMode = false, playbackDisabled = false, emergencyLock = false, emergencyNotice = "")
                            draft = normal
                            viewModel.saveMaintenanceConfig(normal, ver)
                        }, modifier = Modifier.fillMaxWidth()) { Text("Restore Normal Operation") }
                    }
                }
            }
        }
    }
}

@Composable
fun DatabaseBackupModule(viewModel: AdminViewModel) {
    val movies = (viewModel.moviesState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val series = (viewModel.seriesState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val configs = (viewModel.configDocsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val history = (viewModel.configHistoryState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = StatusGreen)
                        Text("Firestore Database Status", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Database ID: ${viewModel.databaseId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Collections Live: ${movies.size} movies • ${series.size} series • ${configs.size} configs • ${history.size} snapshots", style = MaterialTheme.typography.bodySmall)
                    Text("Server-side automated backups & point-in-time recovery are managed via Google Cloud / Firebase Console for security.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { viewModel.exportCatalog("JSON") }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed), modifier = Modifier.fillMaxWidth()) {
                        Text("Export Local JSON Backup Snapshot")
                    }
                }
            }
        }
    }
}

@Composable
fun AutomationModule(viewModel: AdminViewModel) {
    val rules = (viewModel.automationState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val canAdmin = viewModel.activeRole.canManageAdminOps
    var showDialog by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canAdmin) {
            item {
                Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(" Add Automation Rule")
                }
            }
        }
        if (rules.isEmpty()) {
            item { MovieBoxEmptyState(Icons.Outlined.AutoMode, "No automation rules", "Configure non-destructive schedules for API health checks, publishing, and backups.") }
        } else items(rules, key = { it.id }) { rule ->
            ObsidianCard {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.name, style = MaterialTheme.typography.titleMedium)
                        Text("${rule.triggerType} • ${rule.cadence}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdmin) Switch(checked = rule.enabled, onCheckedChange = { viewModel.saveAutomationRule(rule.copy(enabled = it)) })
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf("") }
        var cadence by remember { mutableStateOf("Every 30 min") }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("New Automation Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(name, { name = it }, "Rule Name *")
                    AdminTextField(cadence, { cadence = it }, "Schedule / Cadence")
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAutomationRule(AutomationRule(name = name, cadence = cadence, enabled = true, lastRunStatus = "Scheduled"))
                    showDialog = false
                }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ImportExportModule(viewModel: AdminViewModel) {
    val exportPath by viewModel.lastExportPath.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Catalog Export & Validation", style = MaterialTheme.typography.titleMedium)
                    Text("Exports sanitized movies, series, and API source metadata (never private keys).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { viewModel.exportCatalog("JSON") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) { Text("Export JSON") }
                        OutlinedButton(onClick = { viewModel.exportCatalog("CSV") }, modifier = Modifier.weight(1f)) { Text("Export CSV") }
                    }
                    exportPath?.let { Text("Last file: $it", style = MaterialTheme.typography.labelSmall, color = StatusGreen) }
                }
            }
        }
    }
}

@Composable
fun DeveloperToolsModule(viewModel: AdminViewModel) {
    val logs by viewModel.devLogs.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.DeveloperMode, contentDescription = null, tint = CinemaRed)
                        Text("Runtime Diagnostics", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("App Version: ${viewModel.updateManager.currentAppVersionName()} (${viewModel.updateManager.currentAppVersionCode()})", style = MaterialTheme.typography.labelSmall)
                    Text("Named DB: ${viewModel.databaseId}", style = MaterialTheme.typography.labelSmall)
                    Text("Credential redaction active on all logs.", style = MaterialTheme.typography.bodySmall, color = StatusGreen)
                }
            }
        }
        items(logs) { log ->
            ObsidianCard {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("[${log.level}] ${log.tag} • ${log.timestampLabel}", style = MaterialTheme.typography.labelSmall, color = CinemaRed)
                    Text(log.message, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun RemoteConfigModule(viewModel: AdminViewModel) {
    val configs = (viewModel.configDocsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val history = (viewModel.configHistoryState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val canAdmin = viewModel.activeRole.canManageAdminOps

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (configs.isEmpty()) {
            item { MovieBoxEmptyState(Icons.Outlined.CloudSync, "No config docs synced yet", "Save Player Config, App Settings, or Maintenance controls to publish versioned remote configuration.") }
        } else items(configs, key = { it.id }) { doc ->
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(doc.id, style = MaterialTheme.typography.titleMedium)
                        StatusPill("v${doc.version}", PillTone.INFO)
                    }
                    Text(doc.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Updated by ${doc.updatedByEmail} • ${formatTimestamp(doc.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Version History & Rollback", style = MaterialTheme.typography.titleMedium)
        }
        items(history.take(15), key = { it.id }) { h ->
            ObsidianCard {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${h.configId} • v${h.version}", style = MaterialTheme.typography.titleSmall)
                        Text("${h.summary} • ${formatTimestamp(h.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdmin) {
                        val curVer = configs.firstOrNull { it.id == h.configId }?.version ?: h.version
                        OutlinedButton(onClick = { viewModel.rollbackConfig(h, curVer) }) {
                            Icon(Icons.Outlined.Restore, contentDescription = null)
                            Text(" Rollback")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuditLogModule(viewModel: AdminViewModel) {
    val logs = (viewModel.auditLogsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (logs.isEmpty()) {
            item { MovieBoxEmptyState(Icons.Outlined.History, "No audit events", "Every create, update, delete, role assignment, and config rollback writes an immutable entry here.") }
        } else items(logs, key = { it.id }) { log ->
            ObsidianCard {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, color = CinemaRed)
                        Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    Text("${log.actorEmail} (${log.actorRole}) • ${log.targetCollection}/${log.targetId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PreservedDownloadsModule(viewModel: AdminViewModel) {
    val records by viewModel.preservedDownloads.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.DownloadForOffline, contentDescription = null, tint = StatusGreen)
                        Text("Upgrade-Safe Local Storage", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Persistent dir: ${viewModel.downloadsDirPath()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Room DB v2 uses non-destructive MIGRATION_1_2. Downloaded movies, series, subtitles, playback positions, and bookmarks are preserved across APK updates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        viewModel.registerPreservedDownload(
                            PreservedDownloadEntity(
                                stableMediaId = "verify_${System.currentTimeMillis()}",
                                title = "Storage Integrity Record",
                                mediaType = "CHECK",
                                relativeFilePath = "metadata/integrity_marker.json"
                            )
                        )
                    }) { Text("Test Non-Destructive Record Write") }
                }
            }
        }
        items(records, key = { it.stableMediaId }) { r ->
            ObsidianCard {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall)
                        Text("${r.relativeFilePath} • schema v${r.schemaVersionAdded}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill("PROTECTED", PillTone.SUCCESS)
                }
            }
        }
    }
}
