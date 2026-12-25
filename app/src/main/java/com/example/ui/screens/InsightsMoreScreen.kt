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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.AdminViewModel

private data class ModuleEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun InsightsMoreScreen(
    viewModel: AdminViewModel,
    onOpenModule: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val modules = listOf(
        ModuleEntry("analytics", "Analytics", "Active users, watch duration, completion & CSV export", Icons.Outlined.Analytics, StatusBlue),
        ModuleEntry("updates", "App Updates & Self-Update", "HTTPS releases, SHA-256 checksum & pause/resume downloader", Icons.Outlined.SystemUpdate, StatusGreen),
        ModuleEntry("downloads", "Preserved Downloads Vault", "Persistent external storage & Room v2 migration status", Icons.Outlined.DownloadForOffline, StatusGreen),
        ModuleEntry("notifications", "Notifications", "In-app announcements, scheduling & optional push queue", Icons.Outlined.NotificationsActive, StatusAmber),
        ModuleEntry("settings", "App Settings", "Branding, theme hex, nav tabs, legal links & feature flags", Icons.Outlined.Settings, Color(0xFFB3B8C8)),
        ModuleEntry("remote_config", "Remote Configuration", "Versioned config docs, schema guard & instant rollback", Icons.Outlined.CloudSync, StatusBlue),
        ModuleEntry("security", "Security & Admin Roles", "RBAC assignments, suspension & role policies", Icons.Outlined.Security, CinemaRed),
        ModuleEntry("maintenance", "Maintenance & Emergency", "Maintenance mode, playback kill-switch & app lock", Icons.Outlined.WarningAmber, StatusError),
        ModuleEntry("database", "Database & Backup", "Firestore health, storage status & backup policy notes", Icons.Outlined.Storage, StatusBlue),
        ModuleEntry("automation", "Automation", "Scheduled publishing, health monitors & backup triggers", Icons.Outlined.AutoMode, StatusAmber),
        ModuleEntry("import_export", "Import & Export", "Validated JSON/CSV export & bulk operations", Icons.Outlined.ImportExport, StatusGreen),
        ModuleEntry("developer", "Developer Tools", "Redacted app logs, DB inspector & runtime diagnostics", Icons.Outlined.DeveloperMode, Color(0xFFB3B8C8)),
        ModuleEntry("audit", "Audit Log", "Immutable record of every privileged admin mutation", Icons.Outlined.History, CinemaRed)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Insights & More", style = MaterialTheme.typography.headlineLarge)
            Spacer(modifier = Modifier.height(6.dp))
            ObsidianCard {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(viewModel.currentUserDisplayName.ifBlank { "Admin Operator" }, style = MaterialTheme.typography.titleMedium)
                        Text(viewModel.currentUserEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(viewModel.activeRole.label, PillTone.ERROR)
                }
            }
        }

        items(modules, key = { it.key }) { mod ->
            ObsidianCard(onClick = { onOpenModule(mod.key) }) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(mod.icon, contentDescription = null, tint = mod.tint, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mod.title, style = MaterialTheme.typography.titleSmall)
                        Text(mod.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = StatusError)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign Out", color = StatusError)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
