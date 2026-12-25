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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.Movie
import com.example.core.model.SeriesItem
import com.example.core.model.UiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MovieBoxEmptyState
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PillTone
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun ContentScreen(viewModel: AdminViewModel) {
    val moviesState by viewModel.moviesState.collectAsStateWithLifecycle()
    val seriesState by viewModel.seriesState.collectAsStateWithLifecycle()
    val episodes by viewModel.activeSeriesEpisodes.collectAsStateWithLifecycle()
    val canEdit = viewModel.activeRole.canManageContent

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var filterChip by remember { mutableStateOf("ALL") }

    var editingMovie by remember { mutableStateOf<Movie?>(null) }
    var showMovieDialog by remember { mutableStateOf(false) }
    var deleteMovieTarget by remember { mutableStateOf<Movie?>(null) }

    var editingSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var showSeriesDialog by remember { mutableStateOf(false) }
    var deleteSeriesTarget by remember { mutableStateOf<SeriesItem?>(null) }
    var episodesSeriesTarget by remember { mutableStateOf<SeriesItem?>(null) }

    LaunchedEffect(episodesSeriesTarget?.id) {
        episodesSeriesTarget?.id?.let { viewModel.observeEpisodesFor(it) }
    }

    val movies = (moviesState as? UiState.Success)?.data.orEmpty()
    val series = (seriesState as? UiState.Success)?.data.orEmpty()

    val duplicateMovieTitles = remember(movies) {
        movies.groupBy { it.title.trim().lowercase() }.filterValues { it.size > 1 }.keys
    }

    val filteredMovies = movies.filter { m ->
        val matchesQuery = searchQuery.isBlank() ||
            m.title.contains(searchQuery, ignoreCase = true) ||
            m.tmdbId.contains(searchQuery, ignoreCase = true) ||
            m.genres.any { it.contains(searchQuery, ignoreCase = true) }
        val matchesFilter = when (filterChip) {
            "LIVE" -> m.published
            "DRAFT" -> !m.published
            "FEATURED" -> m.featured
            "TRENDING" -> m.trending
            else -> true
        }
        matchesQuery && matchesFilter
    }

    val filteredSeries = series.filter { s ->
        val matchesQuery = searchQuery.isBlank() ||
            s.title.contains(searchQuery, ignoreCase = true) ||
            s.tmdbId.contains(searchQuery, ignoreCase = true)
        val matchesFilter = when (filterChip) {
            "LIVE" -> s.published
            "DRAFT" -> !s.published
            "FEATURED" -> s.featured
            "TRENDING" -> s.trending
            else -> true
        }
        matchesQuery && matchesFilter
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
                Text("Content Catalog", style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = "Synced directly to MovieBox home sections",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canEdit) {
                Button(
                    onClick = {
                        if (selectedTab == 0) {
                            editingMovie = null
                            showMovieDialog = true
                        } else {
                            editingSeries = null
                            showSeriesDialog = true
                        }
                    },
                    modifier = Modifier.testTag("add_content_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(if (selectedTab == 0) "Movie" else "Series")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Movies (${movies.size})", "Series (${series.size})").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 2)
                ) { Text(label) }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SearchFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search title, TMDB ID, or genre...",
            testTag = "content_search_input"
        )

        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("ALL", "LIVE", "DRAFT", "FEATURED", "TRENDING")) { chip ->
                FilterChip(
                    selected = filterChip == chip,
                    onClick = { filterChip = chip },
                    label = { Text(chip) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinemaRed.copy(alpha = 0.22f),
                        selectedLabelColor = CinemaRed
                    )
                )
            }
        }

        if (selectedTab == 0 && duplicateMovieTitles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusAmber)
                Text(
                    text = "Duplicate title detected (${duplicateMovieTitles.joinToString(", ")})",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAmber
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 0) {
                if (filteredMovies.isEmpty()) {
                    item {
                        MovieBoxEmptyState(
                            icon = Icons.Outlined.Movie,
                            title = "No movies found",
                            description = "Create a movie entry with metadata, poster URL, streaming sources, and subtitles.",
                            actionLabel = if (canEdit) "Add Movie" else null,
                            onAction = if (canEdit) ({ editingMovie = null; showMovieDialog = true }) else null
                        )
                    }
                } else {
                    items(filteredMovies, key = { it.id }) { movie ->
                        ObsidianCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(movie.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${movie.releaseYear} • ${movie.language} • ${movie.runtimeMinutes}m • ★ ${movie.rating}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (canEdit) {
                                        Switch(
                                            checked = movie.published,
                                            onCheckedChange = { viewModel.toggleMoviePublish(movie) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(if (movie.published) "LIVE" else "DRAFT", if (movie.published) PillTone.SUCCESS else PillTone.NEUTRAL)
                                        if (movie.featured) StatusPill("HERO", PillTone.ERROR)
                                        if (movie.trending) StatusPill("TREND", PillTone.WARNING)
                                        StatusPill("${movie.streamSources.size} src", PillTone.INFO)
                                    }
                                    if (canEdit) {
                                        Row {
                                            IconButton(onClick = { editingMovie = movie; showMovieDialog = true }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Edit movie")
                                            }
                                            IconButton(onClick = { deleteMovieTarget = movie }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete movie", tint = StatusError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredSeries.isEmpty()) {
                    item {
                        MovieBoxEmptyState(
                            icon = Icons.Outlined.Tv,
                            title = "No series found",
                            description = "Add TV series and manage seasons, episodes, thumbnails, and streaming sources.",
                            actionLabel = if (canEdit) "Add Series" else null,
                            onAction = if (canEdit) ({ editingSeries = null; showSeriesDialog = true }) else null
                        )
                    }
                } else {
                    items(filteredSeries, key = { it.id }) { s ->
                        ObsidianCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${s.releaseYear} • ${s.seasonCount} Seasons • ${s.episodeCount} Episodes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(s.status, if (s.status == "COMPLETED") PillTone.INFO else PillTone.SUCCESS)
                                        StatusPill(if (s.published) "LIVE" else "DRAFT", if (s.published) PillTone.SUCCESS else PillTone.NEUTRAL)
                                    }
                                    Row {
                                        IconButton(onClick = { episodesSeriesTarget = s }) {
                                            Icon(Icons.Outlined.PlaylistPlay, contentDescription = "Manage episodes")
                                        }
                                        if (canEdit) {
                                            IconButton(onClick = { editingSeries = s; showSeriesDialog = true }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Edit series")
                                            }
                                            IconButton(onClick = { deleteSeriesTarget = s }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete series", tint = StatusError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMovieDialog) {
        MovieEditorDialog(
            initial = editingMovie,
            onSave = {
                viewModel.saveMovie(it)
                showMovieDialog = false
            },
            onDismiss = { showMovieDialog = false }
        )
    }

    if (showSeriesDialog) {
        SeriesEditorDialog(
            initial = editingSeries,
            onSave = {
                viewModel.saveSeries(it)
                showSeriesDialog = false
            },
            onDismiss = { showSeriesDialog = false }
        )
    }

    episodesSeriesTarget?.let { target ->
        EpisodesManagerDialog(
            series = target,
            episodes = episodes,
            canEdit = canEdit,
            onAddEpisode = { viewModel.addEpisode(target.id, it) },
            onDismiss = { episodesSeriesTarget = null }
        )
    }

    deleteMovieTarget?.let { m ->
        ConfirmActionDialog(
            title = "Delete Movie",
            message = "Permanently remove \"${m.title}\" from MovieBox?",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteMovie(m)
                deleteMovieTarget = null
            },
            onDismiss = { deleteMovieTarget = null }
        )
    }

    deleteSeriesTarget?.let { s ->
        ConfirmActionDialog(
            title = "Delete Series",
            message = "Permanently remove \"${s.title}\" from MovieBox?",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteSeries(s)
                deleteSeriesTarget = null
            },
            onDismiss = { deleteSeriesTarget = null }
        )
    }
}
