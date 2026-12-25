package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.ApiSource
import com.example.core.model.BannerItem
import com.example.core.model.CategoryItem
import com.example.core.model.HomeSection
import com.example.core.model.HomeSectionType
import com.example.ui.components.AdminTextField
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CinemaRed

@Composable
fun HomeSectionEditorDialog(
    initial: HomeSection?,
    onSave: (HomeSection) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var sectionType by remember { mutableStateOf(initial?.sectionType ?: HomeSectionType.TRENDING_MOVIES.name) }
    var layoutStyle by remember { mutableStateOf(initial?.layoutStyle ?: "CAROUSEL") }
    var order by remember { mutableStateOf((initial?.displayOrder ?: 1L).toString()) }
    var targetFilter by remember { mutableStateOf(initial?.targetFilter.orEmpty()) }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add Home Section" else "Edit Home Section") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminTextField(title, { title = it }, "Section Title *")
                AdminTextField(order, { order = it }, "Display Order (0-200)")
                AdminTextField(targetFilter, { targetFilter = it }, "Target Filter (genre/tag/id)")
                Text("Section Type", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HomeSectionType.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { t ->
                                FilterChip(
                                    selected = sectionType == t.name,
                                    onClick = { sectionType = t.name },
                                    label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Text("Layout Style", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CAROUSEL", "GRID", "BANNER").forEach { style ->
                        FilterChip(
                            selected = layoutStyle == style,
                            onClick = { layoutStyle = style },
                            label = { Text(style, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                FlagCheckRow("Enabled on MovieBox home", enabled) { enabled = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: HomeSection()).copy(
                            title = title,
                            sectionType = sectionType,
                            displayOrder = order.toLongOrNull() ?: 0L,
                            layoutStyle = layoutStyle,
                            targetFilter = targetFilter,
                            enabled = enabled
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save Section") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ApiSourceEditorDialog(
    initial: ApiSource?,
    onSave: (ApiSource) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: "https://") }
    var endpoint by remember { mutableStateOf(initial?.endpointPath.orEmpty()) }
    var authHeader by remember { mutableStateOf(initial?.authHeaderName.orEmpty()) }
    var secretRef by remember { mutableStateOf(initial?.secretRefName.orEmpty()) }
    var priority by remember { mutableStateOf((initial?.priority ?: 1L).toString()) }
    var timeout by remember { mutableStateOf((initial?.timeoutMs ?: 10000L).toString()) }
    var retries by remember { mutableStateOf((initial?.retryCount ?: 2L).toString()) }
    var cacheMin by remember { mutableStateOf((initial?.cacheMinutes ?: 30L).toString()) }
    var fallbackId by remember { mutableStateOf(initial?.fallbackSourceId.orEmpty()) }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add API Source" else "Edit API Source") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminTextField(name, { name = it }, "Source Name *")
                AdminTextField(baseUrl, { baseUrl = it }, "Base URL (HTTPS required) *")
                AdminTextField(endpoint, { endpoint = it }, "Health / Endpoint Path")
                AdminTextField(authHeader, { authHeader = it }, "Auth Header Name (optional)")
                AdminTextField(
                    secretRef,
                    { secretRef = it },
                    "Server Secret Reference Name",
                    supportingText = "Store the actual API key on your backend server, never in the APK."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(priority, { priority = it }, "Priority", modifier = Modifier.weight(1f))
                    AdminTextField(retries, { retries = it }, "Retries", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(timeout, { timeout = it }, "Timeout (ms)", modifier = Modifier.weight(1f))
                    AdminTextField(cacheMin, { cacheMin = it }, "Cache (min)", modifier = Modifier.weight(1f))
                }
                AdminTextField(fallbackId, { fallbackId = it }, "Fallback Source ID")
                FlagCheckRow("Enabled", enabled) { enabled = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: ApiSource()).copy(
                            name = name,
                            baseUrl = baseUrl,
                            endpointPath = endpoint,
                            authHeaderName = authHeader,
                            secretRefName = secretRef,
                            priority = priority.toLongOrNull() ?: 1L,
                            timeoutMs = timeout.toLongOrNull() ?: 10000L,
                            retryCount = retries.toLongOrNull() ?: 2L,
                            cacheMinutes = cacheMin.toLongOrNull() ?: 30L,
                            fallbackSourceId = fallbackId,
                            enabled = enabled
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save Source") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BannerEditorDialog(
    initial: BannerItem?,
    onSave: (BannerItem) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var message by remember { mutableStateOf(initial?.message.orEmpty()) }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var linkUrl by remember { mutableStateOf(initial?.linkUrl.orEmpty()) }
    var placement by remember { mutableStateOf(initial?.placement ?: "HOME_HERO") }
    var frequency by remember { mutableStateOf(initial?.frequency ?: "ONCE_PER_DAY") }
    var priority by remember { mutableStateOf((initial?.priority ?: 1L).toString()) }
    var targetVersions by remember { mutableStateOf(initial?.targetVersions ?: "all") }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add Banner / Popup" else "Edit Banner") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminTextField(title, { title = it }, "Title *")
                AdminTextField(message, { message = it }, "Message", singleLine = false, maxLines = 3)
                AdminTextField(imageUrl, { imageUrl = it }, "Image URL (https://...)")
                AdminTextField(linkUrl, { linkUrl = it }, "Target Link URL")
                AdminTextField(priority, { priority = it }, "Priority")
                AdminTextField(targetVersions, { targetVersions = it }, "Target Versions")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HOME_HERO", "STARTUP_POPUP", "INLINE").forEach { p ->
                        FilterChip(selected = placement == p, onClick = { placement = p }, label = { Text(p.take(7), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("EVERY_LAUNCH", "ONCE_PER_SESSION", "ONCE_PER_DAY").forEach { f ->
                        FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.replace("_", " ").take(9), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                FlagCheckRow("Enabled", enabled) { enabled = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: BannerItem()).copy(
                            title = title,
                            message = message,
                            imageUrl = imageUrl,
                            linkUrl = linkUrl,
                            linkType = if (linkUrl.startsWith("https://")) "EXTERNAL" else if (linkUrl.isBlank()) "NONE" else "INTERNAL",
                            placement = placement,
                            frequency = frequency,
                            priority = priority.toLongOrNull() ?: 1L,
                            targetVersions = targetVersions,
                            enabled = enabled
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save Banner") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CategoryEditorDialog(
    initial: CategoryItem?,
    onSave: (CategoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var slug by remember { mutableStateOf(initial?.slug.orEmpty()) }
    var catType by remember { mutableStateOf(initial?.categoryType ?: "GENRE") }
    var order by remember { mutableStateOf((initial?.displayOrder ?: 0L).toString()) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }
    var visible by remember { mutableStateOf(initial?.visible ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(if (initial == null) "Add Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminTextField(name, { name = it }, "Name *")
                AdminTextField(slug, { slug = it }, "Slug")
                AdminTextField(order, { order = it }, "Display Order")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GENRE", "LANGUAGE", "COUNTRY").forEach { t ->
                        FilterChip(selected = catType == t, onClick = { catType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                FlagCheckRow("Featured", featured) { featured = it }
                FlagCheckRow("Visible", visible) { visible = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: CategoryItem()).copy(
                            name = name,
                            slug = slug,
                            categoryType = catType,
                            displayOrder = order.toLongOrNull() ?: 0L,
                            featured = featured,
                            visible = visible
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
