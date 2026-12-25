package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AdminRepository
import com.example.core.local.PreservedDownloadEntity
import com.example.core.model.AdminMember
import com.example.core.model.AdminRole
import com.example.core.model.ApiSource
import com.example.core.model.AppNotification
import com.example.core.model.AppRelease
import com.example.core.model.AppSettingsState
import com.example.core.model.AuditLogItem
import com.example.core.model.AutomationRule
import com.example.core.model.BannerItem
import com.example.core.model.CategoryItem
import com.example.core.model.ConfigDoc
import com.example.core.model.ConfigHistoryItem
import com.example.core.model.DevLogEntry
import com.example.core.model.DownloadStat
import com.example.core.model.EpisodeItem
import com.example.core.model.HomeSection
import com.example.core.model.MaintenanceState
import com.example.core.model.ManagedUser
import com.example.core.model.Movie
import com.example.core.model.PlayerConfigState
import com.example.core.model.SeriesItem
import com.example.core.model.SupportReport
import com.example.core.model.UiState
import com.example.core.update.AppUpdateManager
import com.example.core.update.UpdateDownloadState
import com.example.core.util.formatEpochMillis
import com.example.core.util.redactSensitiveData
import com.example.core.util.safeMapBool
import com.example.core.util.safeMapInt
import com.example.core.util.safeMapString
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository,
    val updateManager: AppUpdateManager,
    val databaseId: String,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String
) : ViewModel() {

    private val _roleState = MutableStateFlow<UiState<AdminRole>>(UiState.Loading)
    val roleState: StateFlow<UiState<AdminRole>> = _roleState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _dateFilter = MutableStateFlow("30D")
    val dateFilter: StateFlow<String> = _dateFilter.asStateFlow()

    private val _showTelemetryBanner = MutableStateFlow(true)
    val showTelemetryBanner: StateFlow<Boolean> = _showTelemetryBanner.asStateFlow()

    private val _devLogs = MutableStateFlow<List<DevLogEntry>>(emptyList())
    val devLogs: StateFlow<List<DevLogEntry>> = _devLogs.asStateFlow()

    private val _lastExportPath = MutableStateFlow<String?>(null)
    val lastExportPath: StateFlow<String?> = _lastExportPath.asStateFlow()

    private val _isProbingSourceId = MutableStateFlow<String?>(null)
    val isProbingSourceId: StateFlow<String?> = _isProbingSourceId.asStateFlow()

    private val _activeSeriesEpisodes = MutableStateFlow<List<EpisodeItem>>(emptyList())
    val activeSeriesEpisodes: StateFlow<List<EpisodeItem>> = _activeSeriesEpisodes.asStateFlow()

    val updateDownloadState: StateFlow<UpdateDownloadState> = updateManager.state

    val moviesState: StateFlow<UiState<List<Movie>>> = repository.observeMovies().asUiStateFlow("movies")
    val seriesState: StateFlow<UiState<List<SeriesItem>>> = repository.observeSeries().asUiStateFlow("series")
    val homeSectionsState: StateFlow<UiState<List<HomeSection>>> = repository.observeHomeSections().asUiStateFlow("home sections")
    val apiSourcesState: StateFlow<UiState<List<ApiSource>>> = repository.observeApiSources().asUiStateFlow("API sources")
    val bannersState: StateFlow<UiState<List<BannerItem>>> = repository.observeBanners().asUiStateFlow("banners")
    val categoriesState: StateFlow<UiState<List<CategoryItem>>> = repository.observeCategories().asUiStateFlow("categories")
    val managedUsersState: StateFlow<UiState<List<ManagedUser>>> = repository.observeManagedUsers().asUiStateFlow("users")
    val reportsState: StateFlow<UiState<List<SupportReport>>> = repository.observeReports().asUiStateFlow("reports")
    val notificationsState: StateFlow<UiState<List<AppNotification>>> = repository.observeNotifications().asUiStateFlow("notifications")
    val releasesState: StateFlow<UiState<List<AppRelease>>> = repository.observeReleases().asUiStateFlow("releases")
    val configDocsState: StateFlow<UiState<List<ConfigDoc>>> = repository.observeConfigDocs().asUiStateFlow("config docs")
    val configHistoryState: StateFlow<UiState<List<ConfigHistoryItem>>> = repository.observeConfigHistory().asUiStateFlow("config history")
    val automationState: StateFlow<UiState<List<AutomationRule>>> = repository.observeAutomationRules().asUiStateFlow("automation rules")
    val adminsState: StateFlow<UiState<List<AdminMember>>> = repository.observeAdmins().asUiStateFlow("admins")
    val auditLogsState: StateFlow<UiState<List<AuditLogItem>>> = repository.observeAuditLogs().asUiStateFlow("audit logs")
    val downloadStatsState: StateFlow<UiState<List<DownloadStat>>> = repository.observeDownloadStats().asUiStateFlow("download stats")

    val preservedDownloads: StateFlow<List<PreservedDownloadEntity>> = repository.observePreservedDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeRole: AdminRole
        get() = (_roleState.value as? UiState.Success)?.data ?: AdminRole.UNAUTHORIZED

    init {
        refreshRole()
        addLog("INFO", "Boot", "Initialized MovieBox Admin Control Center (DB: ${databaseId.take(28)}...)")
    }

    private fun <T> Flow<T>.asUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                addLog("WARN", "Firestore", "Failed observing $label: ${root.message ?: "unknown"}")
                emit(UiState.Error(root.message ?: "Unable to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun refreshRole() {
        viewModelScope.launch {
            _roleState.value = UiState.Loading
            val role = repository.resolveCurrentAdminRole()
            _roleState.value = UiState.Success(role)
            addLog("INFO", "RBAC", "Resolved operator role: ${role.label}")
        }
    }

    fun setDateFilter(filter: String) {
        _dateFilter.value = filter
    }

    fun toggleTelemetryBanner() {
        _showTelemetryBanner.value = !_showTelemetryBanner.value
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    private fun addLog(level: String, tag: String, message: String) {
        val entry = DevLogEntry(
            timestampLabel = formatEpochMillis(System.currentTimeMillis()),
            level = level,
            tag = tag,
            message = redactSensitiveData(message)
        )
        _devLogs.value = (listOf(entry) + _devLogs.value).take(80)
    }

    private fun handleResult(result: Result<String>, successMsg: String, tag: String) {
        result.onSuccess {
            addLog("INFO", tag, successMsg)
            _feedbackMessage.value = successMsg
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Operation failed"
            addLog("ERROR", tag, msg)
            _feedbackMessage.value = msg
        }
    }

    // --- Content Actions ---
    fun saveMovie(movie: Movie) = viewModelScope.launch {
        val res = repository.saveMovie(movie, activeRole)
        handleResult(res, if (movie.id.isBlank()) "Movie added to catalog." else "Movie updated.", "Movies")
    }

    fun toggleMoviePublish(movie: Movie) = viewModelScope.launch {
        val next = !movie.published
        val res = repository.toggleMoviePublish(movie.id, next, movie.title, activeRole)
        handleResult(res, if (next) "Published ${movie.title}." else "Unpublished ${movie.title}.", "Movies")
    }

    fun deleteMovie(movie: Movie) = viewModelScope.launch {
        val res = repository.deleteMovie(movie.id, movie.title, activeRole)
        handleResult(res, "Deleted ${movie.title}.", "Movies")
    }

    fun saveSeries(series: SeriesItem) = viewModelScope.launch {
        val res = repository.saveSeries(series, activeRole)
        handleResult(res, if (series.id.isBlank()) "Series added." else "Series updated.", "Series")
    }

    fun deleteSeries(series: SeriesItem) = viewModelScope.launch {
        val res = repository.deleteSeries(series.id, series.title, activeRole)
        handleResult(res, "Deleted series ${series.title}.", "Series")
    }

    fun observeEpisodesFor(seriesId: String) = viewModelScope.launch {
        try {
            repository.observeEpisodes(seriesId).collect { list ->
                _activeSeriesEpisodes.value = list
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            addLog("WARN", "Episodes", e.localizedMessage ?: "Episode load failed")
        }
    }

    fun addEpisode(seriesId: String, ep: EpisodeItem) = viewModelScope.launch {
        val res = repository.addEpisode(seriesId, ep, activeRole)
        handleResult(res, "Added S${ep.seasonNumber}E${ep.episodeNumber}.", "Episodes")
    }

    // --- Control Actions ---
    fun saveHomeSection(section: HomeSection) = viewModelScope.launch {
        handleResult(repository.saveHomeSection(section, activeRole), "Home section synced.", "Home")
    }

    fun deleteHomeSection(section: HomeSection) = viewModelScope.launch {
        handleResult(repository.deleteHomeSection(section.id, section.title, activeRole), "Removed section.", "Home")
    }

    fun saveApiSource(source: ApiSource) = viewModelScope.launch {
        handleResult(repository.saveApiSource(source, activeRole), "API source saved.", "API")
    }

    fun deleteApiSource(source: ApiSource) = viewModelScope.launch {
        handleResult(repository.deleteApiSource(source.id, source.name, activeRole), "API source removed.", "API")
    }

    fun probeApiSource(source: ApiSource) = viewModelScope.launch {
        _isProbingSourceId.value = source.id
        val res = repository.runApiHealthProbe(source, activeRole)
        _isProbingSourceId.value = null
        res.onSuccess { hc ->
            val msg = "${source.name}: ${hc.status} (${hc.message})"
            addLog(if (hc.status == "DOWN") "WARN" else "INFO", "Health", msg)
            _feedbackMessage.value = msg
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Probe failed"
            addLog("ERROR", "Health", msg)
            _feedbackMessage.value = msg
        }
    }

    fun saveBanner(banner: BannerItem) = viewModelScope.launch {
        handleResult(repository.saveBanner(banner, activeRole), "Banner saved.", "Banners")
    }

    fun deleteBanner(banner: BannerItem) = viewModelScope.launch {
        handleResult(repository.deleteBanner(banner.id, banner.title, activeRole), "Banner deleted.", "Banners")
    }

    fun saveCategory(cat: CategoryItem) = viewModelScope.launch {
        handleResult(repository.saveCategory(cat, activeRole), "Category saved.", "Categories")
    }

    fun deleteCategory(cat: CategoryItem) = viewModelScope.launch {
        handleResult(repository.deleteCategory(cat.id, cat.name, activeRole), "Category deleted.", "Categories")
    }

    // --- Users & Reports ---
    fun saveManagedUser(user: ManagedUser) = viewModelScope.launch {
        handleResult(repository.saveManagedUser(user, activeRole), "User record saved.", "Users")
    }

    fun toggleUserBlock(user: ManagedUser) = viewModelScope.launch {
        val nextBlock = user.status != "BLOCKED"
        handleResult(repository.toggleUserBlock(user, nextBlock, activeRole), if (nextBlock) "User blocked." else "User unblocked.", "Users")
    }

    fun deleteManagedUser(user: ManagedUser) = viewModelScope.launch {
        handleResult(repository.deleteManagedUser(user.id, user.displayName, activeRole), "User removed.", "Users")
    }

    fun saveReport(report: SupportReport) = viewModelScope.launch {
        handleResult(repository.saveReport(report, activeRole), "Report saved.", "Reports")
    }

    // --- Notifications & Releases ---
    fun saveNotification(note: AppNotification) = viewModelScope.launch {
        handleResult(repository.saveNotification(note, activeRole), "Notification saved.", "Notifications")
    }

    fun saveRelease(release: AppRelease) = viewModelScope.launch {
        handleResult(repository.saveRelease(release, activeRole), "Release v${release.versionName} published.", "Updates")
    }

    fun recordDownloadClick(sourceLabel: String, releaseId: String? = null) = viewModelScope.launch {
        handleResult(
            repository.recordDownloadClick(sourceLabel, releaseId, activeRole),
            "Download click recorded ($sourceLabel).",
            "Downloads"
        )
    }

    fun startUpdateDownload(release: AppRelease, resume: Boolean = false) = viewModelScope.launch {
        if (!resume) {
            repository.recordDownloadClick("release_v${release.versionName}", release.id, activeRole)
        }
        addLog("INFO", "Updater", "${if (resume) "Resuming" else "Downloading"} v${release.versionName}")
        updateManager.downloadAndVerify(release, resume)
    }

    fun pauseUpdateDownload() {
        updateManager.pauseDownload()
        addLog("INFO", "Updater", "Download paused.")
    }

    fun resetUpdateState() = updateManager.resetState()

    // --- Configs, Automation & RBAC ---
    fun savePlayerConfig(state: PlayerConfigState, currentVersion: Long) = viewModelScope.launch {
        val payload = mapOf<String, Any>(
            "preferredSourceOrder" to state.preferredSourceOrder,
            "autoFallback" to state.autoFallback,
            "maxRetries" to state.maxRetries.toLong(),
            "bufferMs" to state.bufferMs.toLong(),
            "playbackTimeoutMs" to state.playbackTimeoutMs.toLong(),
            "defaultQuality" to state.defaultQuality,
            "defaultSubtitleLang" to state.defaultSubtitleLang,
            "defaultAudioLang" to state.defaultAudioLang,
            "speedOptions" to state.speedOptions,
            "autoNextEpisode" to state.autoNextEpisode,
            "introSkipSeconds" to state.introSkipSeconds.toLong(),
            "outroSkipSeconds" to state.outroSkipSeconds.toLong()
        )
        handleResult(
            repository.saveConfigDoc("player_config", "PLAYER", currentVersion, "Updated player playback settings", payload, activeRole),
            "Player config synced (v${currentVersion + 1}).",
            "Player"
        )
    }

    fun saveAppSettings(state: AppSettingsState, currentVersion: Long) = viewModelScope.launch {
        val payload = mapOf<String, Any>(
            "appName" to state.appName,
            "targetPackage" to state.targetPackage,
            "themeMode" to state.themeMode,
            "primaryHex" to state.primaryHex,
            "defaultLanguage" to state.defaultLanguage,
            "defaultHomeTab" to state.defaultHomeTab,
            "visibleTabsCsv" to state.visibleTabsCsv,
            "searchEnabled" to state.searchEnabled,
            "privacyPolicyUrl" to state.privacyPolicyUrl,
            "termsUrl" to state.termsUrl,
            "contactEmail" to state.contactEmail,
            "socialLinks" to state.socialLinks,
            "featureFlagsCsv" to state.featureFlagsCsv
        )
        handleResult(
            repository.saveConfigDoc("app_settings", "APP_SETTINGS", currentVersion, "Updated app branding & feature flags", payload, activeRole),
            "App settings synced (v${currentVersion + 1}).",
            "Settings"
        )
    }

    fun saveMaintenanceConfig(state: MaintenanceState, currentVersion: Long) = viewModelScope.launch {
        val payload = mapOf<String, Any>(
            "maintenanceMode" to state.maintenanceMode,
            "message" to state.message,
            "scheduledWindow" to state.scheduledWindow,
            "targetVersions" to state.targetVersions,
            "playbackDisabled" to state.playbackDisabled,
            "disabledSourcesCsv" to state.disabledSourcesCsv,
            "emergencyNotice" to state.emergencyNotice,
            "emergencyLock" to state.emergencyLock
        )
        handleResult(
            repository.saveConfigDoc("maintenance_config", "MAINTENANCE", currentVersion, if (state.emergencyLock) "EMERGENCY LOCK ENABLED" else "Updated maintenance state", payload, activeRole),
            "Maintenance control updated (v${currentVersion + 1}).",
            "Emergency"
        )
    }

    fun rollbackConfig(history: ConfigHistoryItem, currentVersion: Long) = viewModelScope.launch {
        handleResult(
            repository.saveConfigDoc(history.configId, history.configType, currentVersion, "Rollback to v${history.version}", history.payload, activeRole),
            "Rolled back ${history.configId} to v${history.version}.",
            "RemoteCfg"
        )
    }

    fun saveAutomationRule(rule: AutomationRule) = viewModelScope.launch {
        handleResult(repository.saveAutomationRule(rule, activeRole), "Automation rule saved.", "Automation")
    }

    fun saveAdminMember(member: AdminMember) = viewModelScope.launch {
        handleResult(repository.saveAdminMember(member, activeRole), "Admin role saved.", "RBAC")
    }

    // --- Export & Preserved Downloads ---
    fun exportCatalog(format: String) = viewModelScope.launch {
        val movies = (moviesState.value as? UiState.Success)?.data.orEmpty()
        val series = (seriesState.value as? UiState.Success)?.data.orEmpty()
        val sources = (apiSourcesState.value as? UiState.Success)?.data.orEmpty()
        repository.exportCatalogToFile(format, movies, series, sources)
            .onSuccess { file ->
                _lastExportPath.value = file.absolutePath
                addLog("INFO", "Export", "Exported $format to ${file.name}")
                _feedbackMessage.value = "Exported ${file.name}"
            }
            .onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Export failed"
            }
    }

    fun registerPreservedDownload(entity: PreservedDownloadEntity) = viewModelScope.launch {
        repository.upsertPreservedDownload(entity).onSuccess {
            addLog("INFO", "Storage", "Protected download record: ${entity.title}")
            _feedbackMessage.value = "Added protected download record."
        }
    }

    fun removePreservedDownload(id: String) = viewModelScope.launch {
        repository.removePreservedDownload(id)
    }

    fun downloadsDirPath(): String = repository.downloadsDirectoryPath()

    fun parsePlayerConfig(docs: List<ConfigDoc>): Pair<Long, PlayerConfigState> {
        val doc = docs.firstOrNull { it.id == "player_config" } ?: return 0L to PlayerConfigState()
        val p = doc.payload
        return doc.version to PlayerConfigState(
            preferredSourceOrder = safeMapString(p, "preferredSourceOrder", "primary,backup_1,hls_edge"),
            autoFallback = safeMapBool(p, "autoFallback", true),
            maxRetries = safeMapInt(p, "maxRetries", 3),
            bufferMs = safeMapInt(p, "bufferMs", 15000),
            playbackTimeoutMs = safeMapInt(p, "playbackTimeoutMs", 20000),
            defaultQuality = safeMapString(p, "defaultQuality", "1080p"),
            defaultSubtitleLang = safeMapString(p, "defaultSubtitleLang", "en"),
            defaultAudioLang = safeMapString(p, "defaultAudioLang", "en"),
            speedOptions = safeMapString(p, "speedOptions", "0.75x,1.0x,1.25x,1.5x,2.0x"),
            autoNextEpisode = safeMapBool(p, "autoNextEpisode", true),
            introSkipSeconds = safeMapInt(p, "introSkipSeconds", 85),
            outroSkipSeconds = safeMapInt(p, "outroSkipSeconds", 90)
        )
    }

    fun parseAppSettings(docs: List<ConfigDoc>): Pair<Long, AppSettingsState> {
        val doc = docs.firstOrNull { it.id == "app_settings" } ?: return 0L to AppSettingsState()
        val p = doc.payload
        return doc.version to AppSettingsState(
            appName = safeMapString(p, "appName", "MovieBox"),
            targetPackage = safeMapString(p, "targetPackage", "com.moviebox.hridoy1"),
            themeMode = safeMapString(p, "themeMode", "DARK"),
            primaryHex = safeMapString(p, "primaryHex", "#E50914"),
            defaultLanguage = safeMapString(p, "defaultLanguage", "en"),
            defaultHomeTab = safeMapString(p, "defaultHomeTab", "Home"),
            visibleTabsCsv = safeMapString(p, "visibleTabsCsv", "Home,Movies,Series,Downloads,Profile"),
            searchEnabled = safeMapBool(p, "searchEnabled", true),
            privacyPolicyUrl = safeMapString(p, "privacyPolicyUrl", ""),
            termsUrl = safeMapString(p, "termsUrl", ""),
            contactEmail = safeMapString(p, "contactEmail", ""),
            socialLinks = safeMapString(p, "socialLinks", ""),
            featureFlagsCsv = safeMapString(p, "featureFlagsCsv", "in_app_updates,smart_fallback,continue_watching")
        )
    }

    fun parseMaintenance(docs: List<ConfigDoc>): Pair<Long, MaintenanceState> {
        val doc = docs.firstOrNull { it.id == "maintenance_config" } ?: return 0L to MaintenanceState()
        val p = doc.payload
        return doc.version to MaintenanceState(
            maintenanceMode = safeMapBool(p, "maintenanceMode", false),
            message = safeMapString(p, "message", "MovieBox is undergoing scheduled maintenance."),
            scheduledWindow = safeMapString(p, "scheduledWindow", ""),
            targetVersions = safeMapString(p, "targetVersions", "all"),
            playbackDisabled = safeMapBool(p, "playbackDisabled", false),
            disabledSourcesCsv = safeMapString(p, "disabledSourcesCsv", ""),
            emergencyNotice = safeMapString(p, "emergencyNotice", ""),
            emergencyLock = safeMapBool(p, "emergencyLock", false)
        )
    }
}
