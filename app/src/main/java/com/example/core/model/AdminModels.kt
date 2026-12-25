package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val TARGET_MAIN_APP_PACKAGE = "com.aistudio.cinebox.rqvmkt"
val BOOTSTRAP_SUPER_ADMIN_EMAILS = setOf(
    "hredoy20004@gmail.com"
)

enum class AdminRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    ADMIN("Admin"),
    CONTENT_MANAGER("Content Manager"),
    MODERATOR("Moderator"),
    ANALYST("Analyst"),
    SUPPORT_MANAGER("Support Manager"),
    UNAUTHORIZED("Unauthorized");

    val canManageContent: Boolean
        get() = this == SUPER_ADMIN || this == ADMIN || this == CONTENT_MANAGER

    val canManageAdminOps: Boolean
        get() = this == SUPER_ADMIN || this == ADMIN

    val canModerate: Boolean
        get() = this == SUPER_ADMIN || this == ADMIN || this == MODERATOR

    val canManageSupport: Boolean
        get() = this == SUPER_ADMIN || this == ADMIN || this == MODERATOR || this == SUPPORT_MANAGER

    val canManageSuperControls: Boolean
        get() = this == SUPER_ADMIN

    companion object {
        fun fromRaw(raw: String?): AdminRole =
            entries.firstOrNull { it.name == raw } ?: ANALYST
    }
}

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = AdminRole.ANALYST.name,
    val active: Boolean = true,
    val permissions: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: AdminRole get() = AdminRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Movie(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val releaseYear: Long = 2025L,
    val tmdbId: String = "",
    val genres: List<String> = emptyList(),
    val language: String = "English",
    val country: String = "USA",
    val castSummary: String = "",
    val rating: Double = 0.0,
    val runtimeMinutes: Long = 0L,
    val trailerUrl: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val streamSources: List<String> = emptyList(),
    val subtitles: List<String> = emptyList(),
    val featured: Boolean = false,
    val trending: Boolean = false,
    val recommended: Boolean = false,
    val published: Boolean = true,
    val scheduledPublishLabel: String = "",
    val watchCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SeriesItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val releaseYear: Long = 2025L,
    val tmdbId: String = "",
    val genres: List<String> = emptyList(),
    val language: String = "English",
    val country: String = "USA",
    val status: String = "ONGOING",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val seasonCount: Long = 1L,
    val episodeCount: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val recommended: Boolean = false,
    val published: Boolean = true,
    val watchCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EpisodeItem(
    @DocumentId val id: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val thumbnailUrl: String = "",
    val streamSources: List<String> = emptyList(),
    val subtitles: List<String> = emptyList(),
    val durationMinutes: Long = 0L,
    val published: Boolean = true,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class HomeSectionType(val label: String) {
    HERO_SLIDER("Hero Banner Slider"),
    TRENDING_MOVIES("Trending Movies"),
    POPULAR_MOVIES("Popular Movies"),
    LATEST_MOVIES("Latest Movies"),
    TOP_RATED("Top Rated"),
    RECOMMENDED("Recommended"),
    LATEST_SERIES("Latest Series"),
    CONTINUE_WATCHING("Continue Watching"),
    CUSTOM("Custom Section");

    companion object {
        fun fromRaw(raw: String?): HomeSectionType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

@Keep
@IgnoreExtraProperties
data class HomeSection(
    @DocumentId val id: String = "",
    val title: String = "",
    val sectionType: String = HomeSectionType.TRENDING_MOVIES.name,
    val displayOrder: Long = 0L,
    val enabled: Boolean = true,
    val layoutStyle: String = "CAROUSEL",
    val targetFilter: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApiSource(
    @DocumentId val id: String = "",
    val name: String = "",
    val baseUrl: String = "",
    val endpointPath: String = "",
    val authHeaderName: String = "",
    val secretRefName: String = "",
    val priority: Long = 1L,
    val enabled: Boolean = true,
    val timeoutMs: Long = 10000L,
    val retryCount: Long = 2L,
    val cacheMinutes: Long = 30L,
    val fallbackSourceId: String = "",
    val lastStatus: String = "UNKNOWN",
    val lastLatencyMs: Long = 0L,
    val errorRatePct: Double = 0.0,
    val requestCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BannerItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val imageUrl: String = "",
    val linkUrl: String = "",
    val linkType: String = "INTERNAL",
    val placement: String = "HOME_HERO",
    val frequency: String = "ONCE_PER_DAY",
    val priority: Long = 1L,
    val enabled: Boolean = true,
    val targetVersions: String = "all",
    val targetGroups: String = "all",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val categoryType: String = "GENRE",
    val iconName: String = "movie",
    val bannerUrl: String = "",
    val displayOrder: Long = 0L,
    val featured: Boolean = false,
    val visible: Boolean = true,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ManagedUser(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    val status: String = "ACTIVE",
    val appVersion: String = "",
    val deviceModel: String = "",
    val watchMinutes: Long = 0L,
    val sessionCount: Long = 0L,
    val announcementNote: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportReport(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "PLAYBACK_ERROR",
    val status: String = "OPEN",
    val message: String = "",
    val mediaTitle: String = "",
    val reporterRef: String = "",
    val adminReply: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val notificationType: String = "IN_APP",
    val targetAudience: String = "All Users",
    val pushEnabled: Boolean = false,
    val status: String = "DRAFT",
    val deliveryCount: Long = 0L,
    val clickCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppRelease(
    @DocumentId val id: String = "",
    val versionName: String = "",
    val versionCode: Long = 1L,
    val minSupportedCode: Long = 1L,
    val downloadUrl: String = "",
    val sha256Checksum: String = "",
    val sizeBytes: Long = 0L,
    val changelog: String = "",
    val updateType: String = "OPTIONAL",
    val active: Boolean = true,
    val downloadCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadStat(
    @DocumentId val id: String = "",
    val totalDownloads: Long = 0L,
    val lastSource: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConfigDoc(
    @DocumentId val id: String = "",
    val configType: String = "REMOTE_ACTIVE",
    val version: Long = 1L,
    val schemaVersion: Long = 1L,
    val summary: String = "",
    val payload: Map<String, Any> = emptyMap(),
    val updatedByEmail: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConfigHistoryItem(
    @DocumentId val id: String = "",
    val configId: String = "",
    val configType: String = "",
    val version: Long = 1L,
    val summary: String = "",
    val payload: Map<String, Any> = emptyMap(),
    val actorUid: String = "",
    val actorEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val name: String = "",
    val triggerType: String = "API_HEALTH_CHECK",
    val cadence: String = "Every 30 min",
    val enabled: Boolean = true,
    val lastRunStatus: String = "Never run",
    val notes: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogItem(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DevLogEntry(
    val timestampLabel: String,
    val level: String,
    val tag: String,
    val message: String
)

data class PlayerConfigState(
    val preferredSourceOrder: String = "primary,backup_1,hls_edge",
    val autoFallback: Boolean = true,
    val maxRetries: Int = 3,
    val bufferMs: Int = 15000,
    val playbackTimeoutMs: Int = 20000,
    val defaultQuality: String = "1080p",
    val defaultSubtitleLang: String = "en",
    val defaultAudioLang: String = "en",
    val speedOptions: String = "0.75x,1.0x,1.25x,1.5x,2.0x",
    val autoNextEpisode: Boolean = true,
    val introSkipSeconds: Int = 85,
    val outroSkipSeconds: Int = 90
)

data class AppSettingsState(
    val appName: String = "MovieBox",
    val targetPackage: String = TARGET_MAIN_APP_PACKAGE,
    val themeMode: String = "DARK",
    val primaryHex: String = "#E50914",
    val defaultLanguage: String = "en",
    val defaultHomeTab: String = "Home",
    val visibleTabsCsv: String = "Home,Movies,Series,Downloads,Profile",
    val searchEnabled: Boolean = true,
    val privacyPolicyUrl: String = "",
    val termsUrl: String = "",
    val contactEmail: String = "",
    val socialLinks: String = "",
    val featureFlagsCsv: String = "in_app_updates,smart_fallback,continue_watching"
)

data class MaintenanceState(
    val maintenanceMode: Boolean = false,
    val message: String = "MovieBox is undergoing scheduled maintenance. Please check back soon.",
    val scheduledWindow: String = "",
    val targetVersions: String = "all",
    val playbackDisabled: Boolean = false,
    val disabledSourcesCsv: String = "",
    val emergencyNotice: String = "",
    val emergencyLock: Boolean = false
)
