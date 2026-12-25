package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.EpisodeItem
import com.example.core.model.Movie
import com.example.core.model.SeriesItem
import com.example.core.util.parseCsvList
import com.example.ui.components.AdminTextField
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CinemaRed

@Composable
fun MovieEditorDialog(
    initial: Movie?,
    onSave: (Movie) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var year by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var tmdbId by remember { mutableStateOf(initial?.tmdbId.orEmpty()) }
    var genres by remember { mutableStateOf(initial?.genres?.joinToString(", ").orEmpty()) }
    var language by remember { mutableStateOf(initial?.language ?: "English") }
    var country by remember { mutableStateOf(initial?.country ?: "USA") }
    var castSummary by remember { mutableStateOf(initial?.castSummary.orEmpty()) }
    var rating by remember { mutableStateOf((initial?.rating ?: 7.5).toString()) }
    var runtime by remember { mutableStateOf((initial?.runtimeMinutes ?: 120L).toString()) }
    var trailerUrl by remember { mutableStateOf(initial?.trailerUrl.orEmpty()) }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl.orEmpty()) }
    var backdropUrl by remember { mutableStateOf(initial?.backdropUrl.orEmpty()) }
    var sourcesCsv by remember { mutableStateOf(initial?.streamSources?.joinToString(", ").orEmpty()) }
    var subtitlesCsv by remember { mutableStateOf(initial?.subtitles?.joinToString(", ").orEmpty()) }
    var scheduleLabel by remember { mutableStateOf(initial?.scheduledPublishLabel.orEmpty()) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }
    var trending by remember { mutableStateOf(initial?.trending ?: false) }
    var recommended by remember { mutableStateOf(initial?.recommended ?: false) }
    var published by remember { mutableStateOf(initial?.published ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add Movie" else "Edit Movie") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminTextField(title, { title = it }, "Title *")
                AdminTextField(description, { description = it }, "Description", singleLine = false, maxLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(year, { year = it }, "Year", modifier = Modifier.weight(1f))
                    AdminTextField(tmdbId, { tmdbId = it }, "TMDB ID", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(rating, { rating = it }, "Rating (0-10)", modifier = Modifier.weight(1f))
                    AdminTextField(runtime, { runtime = it }, "Runtime (min)", modifier = Modifier.weight(1f))
                }
                AdminTextField(genres, { genres = it }, "Genres (comma-separated)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(language, { language = it }, "Language", modifier = Modifier.weight(1f))
                    AdminTextField(country, { country = it }, "Country", modifier = Modifier.weight(1f))
                }
                AdminTextField(castSummary, { castSummary = it }, "Cast & Crew")
                AdminTextField(posterUrl, { posterUrl = it }, "Poster URL (https://...)")
                AdminTextField(backdropUrl, { backdropUrl = it }, "Backdrop URL (https://...)")
                AdminTextField(trailerUrl, { trailerUrl = it }, "Trailer URL")
                AdminTextField(sourcesCsv, { sourcesCsv = it }, "Stream Sources (CSV URLs)")
                AdminTextField(subtitlesCsv, { subtitlesCsv = it }, "Subtitles (e.g., en, bn, es)")
                AdminTextField(scheduleLabel, { scheduleLabel = it }, "Scheduled Publish (optional)")

                FlagCheckRow("Featured Hero", featured) { featured = it }
                FlagCheckRow("Trending", trending) { trending = it }
                FlagCheckRow("Recommended", recommended) { recommended = it }
                FlagCheckRow("Published (visible in MovieBox)", published) { published = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: Movie()).copy(
                            title = title,
                            description = description,
                            releaseYear = year.toLongOrNull() ?: 2025L,
                            tmdbId = tmdbId,
                            genres = parseCsvList(genres, 15),
                            language = language,
                            country = country,
                            castSummary = castSummary,
                            rating = (rating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 10.0),
                            runtimeMinutes = runtime.toLongOrNull() ?: 0L,
                            trailerUrl = trailerUrl,
                            posterUrl = posterUrl,
                            backdropUrl = backdropUrl,
                            streamSources = parseCsvList(sourcesCsv, 20),
                            subtitles = parseCsvList(subtitlesCsv, 20),
                            scheduledPublishLabel = scheduleLabel,
                            featured = featured,
                            trending = trending,
                            recommended = recommended,
                            published = published
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) {
                Text("Save Movie")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SeriesEditorDialog(
    initial: SeriesItem?,
    onSave: (SeriesItem) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var year by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var tmdbId by remember { mutableStateOf(initial?.tmdbId.orEmpty()) }
    var genres by remember { mutableStateOf(initial?.genres?.joinToString(", ").orEmpty()) }
    var language by remember { mutableStateOf(initial?.language ?: "English") }
    var country by remember { mutableStateOf(initial?.country ?: "USA") }
    var seasons by remember { mutableStateOf((initial?.seasonCount ?: 1L).toString()) }
    var completed by remember { mutableStateOf(initial?.status == "COMPLETED") }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl.orEmpty()) }
    var backdropUrl by remember { mutableStateOf(initial?.backdropUrl.orEmpty()) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }
    var trending by remember { mutableStateOf(initial?.trending ?: false) }
    var published by remember { mutableStateOf(initial?.published ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add Series" else "Edit Series") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminTextField(title, { title = it }, "Series Title *")
                AdminTextField(description, { description = it }, "Description", singleLine = false, maxLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(year, { year = it }, "Year", modifier = Modifier.weight(1f))
                    AdminTextField(seasons, { seasons = it }, "Seasons", modifier = Modifier.weight(1f))
                }
                AdminTextField(tmdbId, { tmdbId = it }, "TMDB ID")
                AdminTextField(genres, { genres = it }, "Genres (CSV)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(language, { language = it }, "Language", modifier = Modifier.weight(1f))
                    AdminTextField(country, { country = it }, "Country", modifier = Modifier.weight(1f))
                }
                AdminTextField(posterUrl, { posterUrl = it }, "Poster URL (https://...)")
                AdminTextField(backdropUrl, { backdropUrl = it }, "Backdrop URL (https://...)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Completed Status", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = completed, onCheckedChange = { completed = it })
                }
                FlagCheckRow("Featured", featured) { featured = it }
                FlagCheckRow("Trending", trending) { trending = it }
                FlagCheckRow("Published", published) { published = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: SeriesItem()).copy(
                            title = title,
                            description = description,
                            releaseYear = year.toLongOrNull() ?: 2025L,
                            tmdbId = tmdbId,
                            genres = parseCsvList(genres, 15),
                            language = language,
                            country = country,
                            seasonCount = seasons.toLongOrNull() ?: 1L,
                            status = if (completed) "COMPLETED" else "ONGOING",
                            posterUrl = posterUrl,
                            backdropUrl = backdropUrl,
                            featured = featured,
                            trending = trending,
                            published = published
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) {
                Text("Save Series")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EpisodesManagerDialog(
    series: SeriesItem,
    episodes: List<EpisodeItem>,
    canEdit: Boolean,
    onAddEpisode: (EpisodeItem) -> Unit,
    onDismiss: () -> Unit
) {
    var seasonNum by remember { mutableStateOf("1") }
    var epNum by remember { mutableStateOf(((episodes.maxOfOrNull { it.episodeNumber } ?: 0L) + 1L).toString()) }
    var epTitle by remember { mutableStateOf("") }
    var thumb by remember { mutableStateOf("") }
    var sourcesCsv by remember { mutableStateOf("") }
    var subsCsv by remember { mutableStateOf("en") }
    var duration by remember { mutableStateOf("45") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("${series.title} • Episodes") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (episodes.isEmpty()) {
                    Text("No episodes added yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    episodes.forEach { ep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("S${ep.seasonNumber}E${ep.episodeNumber} • ${ep.title}", style = MaterialTheme.typography.titleSmall)
                                Text("${ep.durationMinutes} min • ${ep.streamSources.size} source(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(if (ep.published) "LIVE" else "DRAFT", if (ep.published) PillTone.SUCCESS else PillTone.NEUTRAL)
                        }
                    }
                }
                if (canEdit) {
                    HorizontalDivider()
                    Text("Add New Episode", style = MaterialTheme.typography.titleSmall, color = CinemaRed)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminTextField(seasonNum, { seasonNum = it }, "Season #", modifier = Modifier.weight(1f))
                        AdminTextField(epNum, { epNum = it }, "Episode #", modifier = Modifier.weight(1f))
                    }
                    AdminTextField(epTitle, { epTitle = it }, "Episode Title *")
                    AdminTextField(duration, { duration = it }, "Duration (min)")
                    AdminTextField(thumb, { thumb = it }, "Thumbnail URL")
                    AdminTextField(sourcesCsv, { sourcesCsv = it }, "Stream URLs (CSV)")
                    AdminTextField(subsCsv, { subsCsv = it }, "Subtitles (CSV)")
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            onAddEpisode(
                                EpisodeItem(
                                    seasonNumber = seasonNum.toLongOrNull() ?: 1L,
                                    episodeNumber = epNum.toLongOrNull() ?: 1L,
                                    title = epTitle,
                                    thumbnailUrl = thumb,
                                    streamSources = parseCsvList(sourcesCsv),
                                    subtitles = parseCsvList(subsCsv),
                                    durationMinutes = duration.toLongOrNull() ?: 0L,
                                    published = true
                                )
                            )
                            epTitle = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                    ) { Text("Add Episode") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun FlagCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}
