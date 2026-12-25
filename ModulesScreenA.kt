package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.core.model.AppNotification
import com.example.core.model.AppRelease
import com.example.core.model.UiState
import com.example.core.update.UpdateDownloadState
import com.example.core.util.formatFileSize
import com.example.ui.components.AdminTextField
import com.example.ui.components.BarTelemetryChart
import com.example.ui.components.ChartBarData
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryStatCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun AnalyticsModule(viewModel: AdminViewModel) {
    val movies = (viewModel.moviesState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val series = (viewModel.seriesState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val users = (viewModel.managedUsersState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val reports = (viewModel.reportsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val downloadStats = (viewModel.downloadStatsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val exportPath by viewModel.lastExportPath.collectAsStateWithLifecycle()

    val playbackErrors = reports.count { it.category == "PLAYBACK_ERROR" || it.category == "BROKEN_LINK" }.toLong()
    val totalViews = movies.sumOf { it.watchCount } + series.sumOf { it.watchCount }
    val totalMinutes = users.sumOf { it.watchMinutes }
    val totalDownloads = downloadStats.firstOrNull { it.id == "summary" }?.totalDownloads ?: 0L

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryStatCard("Total Downloads", totalDownloads.toString(), "Live clicks", Icons.Outlined.Download, StatusGreen, Modifier.weight(1f))
                TelemetryStatCard("Content Views", totalViews.toString(), "${totalMinutes / 60}h watch", Icons.Outlined.PlayArrow, CinemaRed, Modifier.weight(1f))
            }
        }
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Platform Metrics Breakdown", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    BarTelemetryChart(
                        bars = listOf(
                            ChartBarData("Downloads", totalDownloads, StatusGreen),
                            ChartBarData("Movies", movies.size.toLong(), CinemaRed),
                            ChartBarData("Series", series.size.toLong(), StatusBlue),
                            ChartBarData("Users", users.size.toLong(), StatusAmber),
                            ChartBarData("Play Err", playbackErrors, StatusError)
                        )
                    )
                }
            }
        }
        item {
            Button(
                onClick = { viewModel.exportCatalog("CSV") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Text(" Export Analytics CSV")
            }
            exportPath?.let { path ->
                Spacer(modifier = Modifier.height(6.dp))
                Text("Saved: $path", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
            }
        }
    }
}

@Composable
fun AppUpdatesModule(viewModel: AdminViewModel) {
    val releases = (viewModel.releasesState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val downloadStats = (viewModel.downloadStatsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val downloadSummary = downloadStats.firstOrNull { it.id == "summary" }
    val totalDownloads = downloadSummary?.totalDownloads ?: 0L
    val dlState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val isSuper = viewModel.activeRole.canManageSuperControls
    val canAdmin = viewModel.activeRole.canManageAdminOps
    var showDialog by remember { mutableStateOf(false) }

    val currentVersionName = viewModel.updateManager.currentAppVersionName()
    val currentVersionCode = viewModel.updateManager.currentAppVersionCode()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ObsidianCard(borderColor = StatusGreen.copy(alpha = 0.6f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total Downloads", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(totalDownloads.toString(), style = MaterialTheme.typography.displayLarge, color = StatusGreen)
                        }
                        StatusPill("REAL-TIME", PillTone.SUCCESS)
                    }
                    Text(
                        "Last source: ${downloadSummary?.lastSource?.ifBlank { "No clicks yet" } ?: "No clicks yet"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Connect your download page backend to increment Firestore doc `download_stats/summary` field `totalDownloads` (+1) on every download click.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canAdmin) {
                        OutlinedButton(onClick = { viewModel.recordDownloadClick("download_page_test") }) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(" Record Test Download Click (+1)")
                        }
                    }
                }
            }
        }
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Installed Version: v$currentVersionName ($currentVersionCode)", style = MaterialTheme.typography.titleMedium)
                        StatusPill("SAFE STORAGE", PillTone.SUCCESS)
                    }
                    Text(
                        "Updates download to persistent external-files/updates/, verify SHA-256 checksums before install, and never clear downloaded movies, subtitles, or Room records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isSuper) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = { showDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(" Publish Release")
                        }
                    }
                }
            }
        }

        if (dlState !is UpdateDownloadState.Idle) {
            item {
                ObsidianCard(borderColor = StatusBlue) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (val s = dlState) {
                            is UpdateDownloadState.Downloading -> {
                                Text("Downloading update: ${s.progressPct}% (${formatFileSize(s.downloadedBytes)} / ${formatFileSize(s.totalBytes)})", style = MaterialTheme.typography.titleSmall)
                                LinearProgressIndicator(progress = { s.progressPct / 100f }, modifier = Modifier.fillMaxWidth(), color = CinemaRed)
                                OutlinedButton(onClick = { viewModel.pauseUpdateDownload() }) {
                                    Icon(Icons.Outlined.Pause, contentDescription = null)
                                    Text(" Pause")
                                }
                            }
                            is UpdateDownloadState.Paused -> {
                                Text("Paused at ${s.progressPct}%", style = MaterialTheme.typography.titleSmall)
                                LinearProgressIndicator(progress = { s.progressPct / 100f }, modifier = Modifier.fillMaxWidth(), color = StatusAmber)
                                releases.firstOrNull { it.active }?.let { rel ->
                                    Button(onClick = { viewModel.startUpdateDownload(rel, resume = true) }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                        Text(" Resume Download")
                                    }
                                }
                            }
                            is UpdateDownloadState.Verifying -> {
                                Text("Verifying SHA-256 integrity checksum...", style = MaterialTheme.typography.titleSmall)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = StatusBlue)
                            }
                            is UpdateDownloadState.ReadyToInstall -> {
                                Text("Verified! Ready to install.", style = MaterialTheme.typography.titleSmall, color = StatusGreen)
                                Text("SHA-256: ${s.sha256Verified.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                Button(onClick = {
                                    val res = viewModel.updateManager.launchInstaller(s.file)
                                    res.onFailure { viewModel.showFeedback(it.localizedMessage ?: "Installer blocked") }
                                }, colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)) {
                                    Text("Install Verified APK")
                                }
                            }
                            is UpdateDownloadState.Failed -> {
                                Text(s.message, style = MaterialTheme.typography.titleSmall, color = StatusError)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    releases.firstOrNull { it.active }?.let { rel ->
                                        Button(onClick = { viewModel.startUpdateDownload(rel, resume = s.canResume) }) {
                                            Text(if (s.canResume) "Resume" else "Retry")
                                        }
                                    }
                                    TextButton(onClick = { viewModel.resetUpdateState() }) { Text("Dismiss") }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        if (releases.isEmpty()) {
            item {
                MovieBoxEmptyState(
                    Icons.Outlined.SystemUpdate,
                    "No releases published yet",
                    "Publish an HTTPS APK release with a 64-character SHA-256 checksum to enable smart online updates."
                )
            }
        } else items(releases, key = { it.id }) { rel ->
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("v${rel.versionName} (code ${rel.versionCode})", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("${rel.downloadCount} dl", PillTone.SUCCESS)
                            StatusPill(rel.updateType, if (rel.updateType == "MANDATORY") PillTone.ERROR else PillTone.INFO)
                        }
                    }
                    Text("Min supported: ${rel.minSupportedCode} • Size: ${formatFileSize(rel.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(rel.changelog, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("SHA-256: ${rel.sha256Checksum.take(20)}...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { viewModel.startUpdateDownload(rel, resume = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Text(" Download & Install Update")
                    }
                }
            }
        }
    }

    if (showDialog) {
        ReleaseEditorDialog(
            onSave = { viewModel.saveRelease(it); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
private fun ReleaseEditorDialog(onSave: (AppRelease) -> Unit, onDismiss: () -> Unit) {
    var vName by remember { mutableStateOf("1.1.0") }
    var vCode by remember { mutableStateOf("2") }
    var minCode by remember { mutableStateOf("1") }
    var url by remember { mutableStateOf("https://") }
    var sha by remember { mutableStateOf("") }
    var sizeMb by remember { mutableStateOf("35") }
    var changelog by remember { mutableStateOf("") }
    var mandatory by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Publish APK Release") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(vName, { vName = it }, "Version Name", modifier = Modifier.weight(1f))
                    AdminTextField(vCode, { vCode = it }, "Code", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(minCode, { minCode = it }, "Min Code", modifier = Modifier.weight(1f))
                    AdminTextField(sizeMb, { sizeMb = it }, "Size (MB)", modifier = Modifier.weight(1f))
                }
                AdminTextField(url, { url = it }, "HTTPS APK Download URL *")
                AdminTextField(sha, { sha = it }, "SHA-256 Checksum (64 hex chars) *")
                AdminTextField(changelog, { changelog = it }, "Changelog", singleLine = false, maxLines = 3)
                FlagCheckRow("Mandatory security update", mandatory) { mandatory = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bytes = ((sizeMb.toLongOrNull() ?: 0L) * 1024L * 1024L)
                    onSave(
                        AppRelease(
                            versionName = vName,
                            versionCode = vCode.toLongOrNull() ?: 2L,
                            minSupportedCode = minCode.toLongOrNull() ?: 1L,
                            downloadUrl = url,
                            sha256Checksum = sha,
                            sizeBytes = bytes,
                            changelog = changelog,
                            updateType = if (mandatory) "MANDATORY" else "OPTIONAL",
                            active = true
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NotificationsModule(viewModel: AdminViewModel) {
    val notes = (viewModel.notificationsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val canSupport = viewModel.activeRole.canManageSupport
    var showDialog by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canSupport) {
            item {
                Button(onClick = { showDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(" Create In-App Announcement")
                }
            }
        }
        if (notes.isEmpty()) {
            item {
                MovieBoxEmptyState(
                    Icons.Outlined.NotificationsActive,
                    "No announcements yet",
                    "Create in-app updates, maintenance alerts, or new content announcements. Push delivery stays disabled until explicitly enabled with FCM."
                )
            }
        } else items(notes, key = { it.id }) { n ->
            ObsidianCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(n.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusPill(n.status, if (n.status == "SENT") PillTone.SUCCESS else PillTone.WARNING)
                    }
                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${n.notificationType} • Target: ${n.targetAudience} • Push: ${if (n.pushEnabled) "Requested" else "Off"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("IN_APP") }
        var push by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("New Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(title, { title = it }, "Title *")
                    AdminTextField(body, { body = it }, "Message *", singleLine = false, maxLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("IN_APP", "UPDATE", "MAINTENANCE").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    FlagCheckRow("Queue optional push notification (FCM)", push) { push = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveNotification(AppNotification(title = title, body = body, notificationType = type, pushEnabled = push, status = "SENT"))
                        showDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) { Text("Save & Queue") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AppSettingsModule(viewModel: AdminViewModel) {
    val configs = (viewModel.configDocsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val (ver, saved) = viewModel.parseAppSettings(configs)
    var draft by remember { mutableStateOf(saved) }
    LaunchedEffect(ver) { draft = saved }
    val canAdmin = viewModel.activeRole.canManageAdminOps

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Remote App Settings", style = MaterialTheme.typography.titleMedium)
                        StatusPill("v$ver", PillTone.INFO)
                    }
                    AdminTextField(draft.appName, { draft = draft.copy(appName = it) }, "App Name")
                    AdminTextField(draft.targetPackage, { draft = draft.copy(targetPackage = it) }, "Target Package")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminTextField(draft.primaryHex, { draft = draft.copy(primaryHex = it) }, "Primary Hex", modifier = Modifier.weight(1f))
                        AdminTextField(draft.defaultLanguage, { draft = draft.copy(defaultLanguage = it) }, "Language", modifier = Modifier.weight(1f))
                    }
                    AdminTextField(draft.defaultHomeTab, { draft = draft.copy(defaultHomeTab = it) }, "Default Home Tab")
                    AdminTextField(draft.visibleTabsCsv, { draft = draft.copy(visibleTabsCsv = it) }, "Visible Navigation Tabs (CSV)")
                    AdminTextField(draft.privacyPolicyUrl, { draft = draft.copy(privacyPolicyUrl = it) }, "Privacy Policy URL")
                    AdminTextField(draft.termsUrl, { draft = draft.copy(termsUrl = it) }, "Terms URL")
                    AdminTextField(draft.contactEmail, { draft = draft.copy(contactEmail = it) }, "Contact Email")
                    AdminTextField(draft.featureFlagsCsv, { draft = draft.copy(featureFlagsCsv = it) }, "Feature Flags (CSV)")
                    FlagCheckRow("Search Enabled", draft.searchEnabled) { draft = draft.copy(searchEnabled = it) }
                    if (canAdmin) {
                        Button(onClick = { viewModel.saveAppSettings(draft, ver) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                            Text("Sync App Settings")
                        }
                    }
                }
            }
        }
    }
}
