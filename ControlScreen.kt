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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ApiSource
import com.example.core.model.BannerItem
import com.example.core.model.CategoryItem
import com.example.core.model.HomeSection
import com.example.core.model.PlayerConfigState
import com.example.core.model.UiState
import com.example.ui.components.AdminTextField
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun ControlScreen(viewModel: AdminViewModel) {
    val homeState by viewModel.homeSectionsState.collectAsStateWithLifecycle()
    val apiState by viewModel.apiSourcesState.collectAsStateWithLifecycle()
    val bannerState by viewModel.bannersState.collectAsStateWithLifecycle()
    val catState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val configState by viewModel.configDocsState.collectAsStateWithLifecycle()
    val probingId by viewModel.isProbingSourceId.collectAsStateWithLifecycle()

    val canContent = viewModel.activeRole.canManageContent
    val canAdminOps = viewModel.activeRole.canManageAdminOps

    val tabs = listOf("Home", "APIs", "Player", "Banners", "Genres")
    var selectedTab by remember { mutableIntStateOf(0) }

    var showSectionDialog by remember { mutableStateOf(false) }
    var editingSection by remember { mutableStateOf<HomeSection?>(null) }
    var showApiDialog by remember { mutableStateOf(false) }
    var editingApi by remember { mutableStateOf<ApiSource?>(null) }
    var showBannerDialog by remember { mutableStateOf(false) }
    var editingBanner by remember { mutableStateOf<BannerItem?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }

    val sections = (homeState as? UiState.Success)?.data.orEmpty()
    val sources = (apiState as? UiState.Success)?.data.orEmpty()
    val banners = (bannerState as? UiState.Success)?.data.orEmpty()
    val categories = (catState as? UiState.Success)?.data.orEmpty()
    val configs = (configState as? UiState.Success)?.data.orEmpty()
    val (playerVersion, savedPlayer) = viewModel.parsePlayerConfig(configs)

    var playerDraft by remember { mutableStateOf(savedPlayer) }
    LaunchedEffect(playerVersion) { playerDraft = savedPlayer }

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
                Text("Remote Control", style = MaterialTheme.typography.headlineLarge)
                Text("Zero-rebuild orchestration for MovieBox", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val showAdd = (selectedTab == 0 && canContent) ||
                (selectedTab == 1 && canAdminOps) ||
                (selectedTab == 3 && canContent) ||
                (selectedTab == 4 && canContent)
            if (showAdd) {
                Button(
                    onClick = {
                        when (selectedTab) {
                            0 -> { editingSection = null; showSectionDialog = true }
                            1 -> { editingApi = null; showApiDialog = true }
                            3 -> { editingBanner = null; showBannerDialog = true }
                            4 -> { editingCategory = null; showCategoryDialog = true }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text("Add")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(tabs[idx]) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinemaRed.copy(alpha = 0.22f),
                        selectedLabelColor = CinemaRed
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (sections.isEmpty()) {
                        item {
                            MovieBoxEmptyState(
                                Icons.Outlined.ViewCarousel,
                                "No home sections configured",
                                "Add hero sliders, trending rows, continue watching toggles, or custom sections synced to MovieBox.",
                                actionLabel = if (canContent) "Add Section" else null,
                                onAction = if (canContent) ({ editingSection = null; showSectionDialog = true }) else null
                            )
                        }
                    } else items(sections, key = { it.id }) { sec ->
                        ObsidianCard {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("#${sec.displayOrder} ${sec.title}", style = MaterialTheme.typography.titleMedium)
                                    Text("${sec.sectionType} • ${sec.layoutStyle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (canContent) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(checked = sec.enabled, onCheckedChange = { viewModel.saveHomeSection(sec.copy(enabled = it)) })
                                        IconButton(onClick = { editingSection = sec; showSectionDialog = true }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit section")
                                        }
                                        IconButton(onClick = { viewModel.deleteHomeSection(sec) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete section", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (sources.isEmpty()) {
                        item {
                            MovieBoxEmptyState(
                                Icons.Outlined.Api,
                                "No API sources registered",
                                "Register HTTPS API sources using server secret reference names (never raw API keys in the APK).",
                                actionLabel = if (canAdminOps) "Add API Source" else null,
                                onAction = if (canAdminOps) ({ editingApi = null; showApiDialog = true }) else null
                            )
                        }
                    } else items(sources, key = { it.id }) { src ->
                        ObsidianCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(src.name, style = MaterialTheme.typography.titleMedium)
                                        Text(src.baseUrl + src.endpointPath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    val tone = when (src.lastStatus) {
                                        "HEALTHY" -> PillTone.SUCCESS
                                        "DEGRADED" -> PillTone.WARNING
                                        "DOWN" -> PillTone.ERROR
                                        else -> PillTone.NEUTRAL
                                    }
                                    StatusPill("${src.lastStatus} ${if (src.lastLatencyMs > 0) "${src.lastLatencyMs}ms" else ""}", tone)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "P${src.priority} • Retry ${src.retryCount} • Cache ${src.cacheMinutes}m • Secret: ${src.secretRefName.ifBlank { "none" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row {
                                        IconButton(onClick = { viewModel.probeApiSource(src) }) {
                                            if (probingId == src.id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                            else Icon(Icons.Outlined.NetworkCheck, contentDescription = "Test API health")
                                        }
                                        if (canAdminOps) {
                                            IconButton(onClick = { editingApi = src; showApiDialog = true }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Edit source")
                                            }
                                            IconButton(onClick = { viewModel.deleteApiSource(src) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete source", tint = StatusError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        ObsidianCard {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = CinemaRed)
                                        Text("Player Control Config", style = MaterialTheme.typography.titleMedium)
                                    }
                                    StatusPill("v$playerVersion", PillTone.INFO)
                                }
                                AdminTextField(playerDraft.preferredSourceOrder, { playerDraft = playerDraft.copy(preferredSourceOrder = it) }, "Preferred Source Order (CSV)")
                                AdminTextField(playerDraft.defaultQuality, { playerDraft = playerDraft.copy(defaultQuality = it) }, "Default Quality")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminTextField(playerDraft.bufferMs.toString(), { playerDraft = playerDraft.copy(bufferMs = it.toIntOrNull() ?: 15000) }, "Buffer (ms)", modifier = Modifier.weight(1f))
                                    AdminTextField(playerDraft.playbackTimeoutMs.toString(), { playerDraft = playerDraft.copy(playbackTimeoutMs = it.toIntOrNull() ?: 20000) }, "Timeout (ms)", modifier = Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminTextField(playerDraft.defaultSubtitleLang, { playerDraft = playerDraft.copy(defaultSubtitleLang = it) }, "Subtitle Lang", modifier = Modifier.weight(1f))
                                    AdminTextField(playerDraft.defaultAudioLang, { playerDraft = playerDraft.copy(defaultAudioLang = it) }, "Audio Lang", modifier = Modifier.weight(1f))
                                }
                                AdminTextField(playerDraft.speedOptions, { playerDraft = playerDraft.copy(speedOptions = it) }, "Playback Speed Options")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminTextField(playerDraft.introSkipSeconds.toString(), { playerDraft = playerDraft.copy(introSkipSeconds = it.toIntOrNull() ?: 0) }, "Intro Skip (s)", modifier = Modifier.weight(1f))
                                    AdminTextField(playerDraft.outroSkipSeconds.toString(), { playerDraft = playerDraft.copy(outroSkipSeconds = it.toIntOrNull() ?: 0) }, "Outro Skip (s)", modifier = Modifier.weight(1f))
                                }
                                FlagCheckRow("Automatic Source Fallback", playerDraft.autoFallback) { playerDraft = playerDraft.copy(autoFallback = it) }
                                FlagCheckRow("Auto-Next Episode", playerDraft.autoNextEpisode) { playerDraft = playerDraft.copy(autoNextEpisode = it) }
                                if (canAdminOps) {
                                    Button(
                                        onClick = { viewModel.savePlayerConfig(playerDraft, playerVersion) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                                    ) { Text("Sync Player Config") }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    if (banners.isEmpty()) {
                        item {
                            MovieBoxEmptyState(
                                Icons.Outlined.Campaign,
                                "No banners or popups",
                                "Configure hero sliders, startup notices, target versions, and display frequency rules.",
                                actionLabel = if (canContent) "Create Banner" else null,
                                onAction = if (canContent) ({ editingBanner = null; showBannerDialog = true }) else null
                            )
                        }
                    } else items(banners, key = { it.id }) { b ->
                        ObsidianCard {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${b.placement} • ${b.frequency} • P${b.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (canContent) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(checked = b.enabled, onCheckedChange = { viewModel.saveBanner(b.copy(enabled = it)) })
                                        IconButton(onClick = { editingBanner = b; showBannerDialog = true }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { viewModel.deleteBanner(b) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = StatusError) }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    if (categories.isEmpty()) {
                        item {
                            MovieBoxEmptyState(
                                Icons.Outlined.Category,
                                "No categories yet",
                                "Create genres, languages, and country categories for MovieBox browsing.",
                                actionLabel = if (canContent) "Add Category" else null,
                                onAction = if (canContent) ({ editingCategory = null; showCategoryDialog = true }) else null
                            )
                        }
                    } else items(categories, key = { it.id }) { cat ->
                        ObsidianCard {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${cat.categoryType} • /${cat.slug} • #${cat.displayOrder}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (canContent) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(checked = cat.visible, onCheckedChange = { viewModel.saveCategory(cat.copy(visible = it)) })
                                        IconButton(onClick = { editingCategory = cat; showCategoryDialog = true }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { viewModel.deleteCategory(cat) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = StatusError) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSectionDialog) HomeSectionEditorDialog(editingSection, { viewModel.saveHomeSection(it); showSectionDialog = false }, { showSectionDialog = false })
    if (showApiDialog) ApiSourceEditorDialog(editingApi, { viewModel.saveApiSource(it); showApiDialog = false }, { showApiDialog = false })
    if (showBannerDialog) BannerEditorDialog(editingBanner, { viewModel.saveBanner(it); showBannerDialog = false }, { showBannerDialog = false })
    if (showCategoryDialog) CategoryEditorDialog(editingCategory, { viewModel.saveCategory(it); showCategoryDialog = false }, { showCategoryDialog = false })
}
