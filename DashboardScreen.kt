package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.model.TARGET_MAIN_APP_PACKAGE
import com.example.core.model.UiState
import com.example.core.util.formatTimestamp
import com.example.ui.components.BarTelemetryChart
import com.example.ui.components.BundledBannerImage
import com.example.ui.components.ChartBarData
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryStatCard
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun DashboardScreen(
    viewModel: AdminViewModel,
    onNavigateTab: (Int) -> Unit,
    onOpenModule: (String) -> Unit
) {
    val moviesState by viewModel.moviesState.collectAsStateWithLifecycle()
    val seriesState by viewModel.seriesState.collectAsStateWithLifecycle()
    val usersState by viewModel.managedUsersState.collectAsStateWithLifecycle()
    val sourcesState by viewModel.apiSourcesState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val releasesState by viewModel.releasesState.collectAsStateWithLifecycle()
    val configsState by viewModel.configDocsState.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val downloadStatsState by viewModel.downloadStatsState.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val showBanner by viewModel.showTelemetryBanner.collectAsStateWithLifecycle()

    val movies = (moviesState as? UiState.Success)?.data.orEmpty()
    val series = (seriesState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val sources = (sourcesState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val releases = (releasesState as? UiState.Success)?.data.orEmpty()
    val configs = (configsState as? UiState.Success)?.data.orEmpty()
    val audits = (auditState as? UiState.Success)?.data.orEmpty()
    val downloadSummary = (downloadStatsState as? UiState.Success)?.data?.firstOrNull { it.id == "summary" }
    val totalDownloads = downloadSummary?.totalDownloads ?: 0L

    val maintenance = viewModel.parseMaintenance(configs).second
    val totalEpisodes = series.sumOf { it.episodeCount }
    val totalSeasons = series.sumOf { it.seasonCount }
    val openReports = reports.count { it.status == "OPEN" || it.status == "IN_REVIEW" }
    val healthySources = sources.count { it.lastStatus == "HEALTHY" }
    val downSources = sources.count { it.lastStatus == "DOWN" }
    val totalWatchMinutes = users.sumOf { it.watchMinutes }
    val activeUsers = users.count { it.status == "ACTIVE" }
    val latestRelease = releases.firstOrNull { it.active }

    val topContent = (movies.map { it.title to it.watchCount } + series.map { it.title to it.watchCount })
        .sortedByDescending { it.second }
        .take(5)

    val isBackendHealthy = moviesState !is UiState.Error && seriesState !is UiState.Error

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Control Center",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$TARGET_MAIN_APP_PACKAGE • ${viewModel.activeRole.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    IconButton(
                        onClick = { viewModel.toggleTelemetryBanner() },
                        modifier = Modifier.testTag("toggle_dashboard_banner")
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Toggle hero widget")
                    }
                    IconButton(
                        onClick = {
                            viewModel.refreshRole()
                            viewModel.showFeedback("Synced live Firestore streams.")
                        },
                        modifier = Modifier.testTag("refresh_dashboard_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh dashboard")
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = showBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    BundledBannerImage(
                        drawableRes = R.drawable.img_dashboard_header_1798181221619,
                        contentDescription = "Broadcast control header",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianBlack.copy(alpha = 0.90f),
                                        ObsidianBlack.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = if (isBackendHealthy) "FIRESTORE LIVE" else "BACKEND ALERT",
                                tone = if (isBackendHealthy) PillTone.SUCCESS else PillTone.ERROR
                            )
                            if (maintenance.maintenanceMode || maintenance.emergencyLock) {
                                StatusPill(
                                    label = if (maintenance.emergencyLock) "LOCK ACTIVE" else "MAINTENANCE",
                                    tone = PillTone.ERROR
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Release ${latestRelease?.let { "v${it.versionName}" } ?: "v${viewModel.updateManager.currentAppVersionName()}"}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Live telemetry from cloud records • No placeholder metrics",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("24H", "7D", "30D", "ALL")) { range ->
                    FilterChip(
                        selected = dateFilter == range,
                        onClick = { viewModel.setDateFilter(range) },
                        label = { Text(range) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CinemaRed.copy(alpha = 0.22f),
                            selectedLabelColor = CinemaRed
                        )
                    )
                }
            }
        }

        if (maintenance.emergencyLock || maintenance.maintenanceMode || downSources > 0 || openReports > 0) {
            item {
                ObsidianCard(
                    borderColor = if (maintenance.emergencyLock || downSources > 0) StatusError else StatusAmber,
                    onClick = {
                        if (maintenance.emergencyLock || maintenance.maintenanceMode) onOpenModule("maintenance")
                        else if (downSources > 0) onNavigateTab(2)
                        else onNavigateTab(3)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "System alert",
                            tint = if (maintenance.emergencyLock || downSources > 0) StatusError else StatusAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    maintenance.emergencyLock -> "Emergency App Lock Active"
                                    maintenance.maintenanceMode -> "Maintenance Mode Active"
                                    downSources > 0 -> "$downSources API source(s) reporting DOWN"
                                    else -> "$openReports pending user report(s)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to inspect and take action.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryStatCard(
                        title = "Total Downloads",
                        value = totalDownloads.toString(),
                        subtitle = downloadSummary?.lastSource?.ifBlank { "live" } ?: "clicks",
                        icon = Icons.Outlined.Download,
                        accentColor = StatusGreen,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenModule("updates") }
                    )
                    TelemetryStatCard(
                        title = "Total Movies",
                        value = movies.size.toString(),
                        subtitle = "${movies.count { it.published }} live",
                        icon = Icons.Outlined.Movie,
                        accentColor = CinemaRed,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryStatCard(
                        title = "Series & Episodes",
                        value = series.size.toString(),
                        subtitle = "${totalSeasons}S • ${totalEpisodes}E",
                        icon = Icons.Outlined.Tv,
                        accentColor = StatusBlue,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatCard(
                        title = "Registered Users",
                        value = users.size.toString(),
                        subtitle = "$activeUsers active",
                        icon = Icons.Outlined.Group,
                        accentColor = StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryStatCard(
                        title = "API Sources",
                        value = sources.size.toString(),
                        subtitle = "$healthySources healthy",
                        icon = Icons.Outlined.Api,
                        accentColor = if (downSources > 0) StatusError else StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatCard(
                        title = "Pending Reports",
                        value = openReports.toString(),
                        subtitle = "${totalWatchMinutes / 60}h watch",
                        icon = Icons.Outlined.BugReport,
                        accentColor = if (openReports > 0) StatusAmber else StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Live Distribution ($dateFilter)", actionLabel = "Analytics", onAction = { onOpenModule("analytics") })
            Spacer(modifier = Modifier.height(8.dp))
            ObsidianCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    BarTelemetryChart(
                        bars = listOf(
                            ChartBarData("Downloads", totalDownloads, StatusGreen),
                            ChartBarData("Movies", movies.size.toLong(), CinemaRed),
                            ChartBarData("Series", series.size.toLong(), StatusBlue),
                            ChartBarData("Users", users.size.toLong(), StatusAmber),
                            ChartBarData("Reports", reports.size.toLong(), StatusError)
                        )
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Most Watched Content", actionLabel = "Catalog", onAction = { onNavigateTab(1) })
            Spacer(modifier = Modifier.height(6.dp))
            if (topContent.isEmpty()) {
                MovieBoxEmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "No catalog items yet",
                    description = "Add movies or series in the Content tab to start syncing with MovieBox.",
                    actionLabel = "Open Content",
                    onAction = { onNavigateTab(1) }
                )
            } else {
                ObsidianCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topContent.forEachIndexed { idx, (title, views) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "0${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CinemaRed
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(label = "$views views", tone = PillTone.NEUTRAL)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Recent Admin Activity", actionLabel = "Audit Log", onAction = { onOpenModule("audit") })
            Spacer(modifier = Modifier.height(6.dp))
            if (audits.isEmpty()) {
                ObsidianCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = StatusGreen)
                        Text(
                            text = "Connected cleanly. Every mutation will appear here in an immutable audit log.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                ObsidianCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        audits.take(6).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenModule("audit") },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.action,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = log.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatTimestamp(log.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}
