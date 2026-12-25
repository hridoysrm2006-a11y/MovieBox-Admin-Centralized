package com.example.core.data

import com.example.core.local.MovieBoxLocalDatabase
import com.example.core.local.PersistentStorageHelper
import com.example.core.local.PreservedDownloadEntity
import com.example.core.model.AdminMember
import com.example.core.model.AdminRole
import com.example.core.model.ApiSource
import com.example.core.model.AppNotification
import com.example.core.model.AppRelease
import com.example.core.model.AuditLogItem
import com.example.core.model.AutomationRule
import com.example.core.model.BOOTSTRAP_SUPER_ADMIN_EMAILS
import com.example.core.model.BannerItem
import com.example.core.model.CategoryItem
import com.example.core.model.ConfigDoc
import com.example.core.model.ConfigHistoryItem
import com.example.core.model.DownloadStat
import com.example.core.model.EpisodeItem
import com.example.core.model.HomeSection
import com.example.core.model.ManagedUser
import com.example.core.model.Movie
import com.example.core.model.SeriesItem
import com.example.core.model.SupportReport
import com.example.core.util.OperationType
import com.example.core.util.handleFirestoreError
import com.example.core.util.isValidHttpsUrl
import com.example.core.util.isValidSha256
import com.example.core.util.redactSensitiveData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class HealthCheckResult(
    val status: String,
    val httpCode: Int,
    val latencyMs: Long,
    val message: String
)

class AdminRepository(
    private val db: FirebaseFirestore,
    private val localDatabase: MovieBoxLocalDatabase,
    private val storageHelper: PersistentStorageHelper,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must be signed in with Google.")

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private inline fun <reified T> observeCollection(
        collectionPath: String,
        orderField: String = "updatedAt",
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val query: Query = db.collection(collectionPath)
            .orderBy(orderField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collectionPath)
                    }
                    throw error
                }
        )
    }

    // --- Real-Time Streams ---
    fun observeMovies(): Flow<List<Movie>> = observeCollection("movies", "createdAt", true)
    fun observeSeries(): Flow<List<SeriesItem>> = observeCollection("series", "createdAt", true)
    fun observeHomeSections(): Flow<List<HomeSection>> = observeCollection("home_sections", "displayOrder", false)
    fun observeApiSources(): Flow<List<ApiSource>> = observeCollection("api_sources", "priority", false)
    fun observeBanners(): Flow<List<BannerItem>> = observeCollection("banners", "priority", false)
    fun observeCategories(): Flow<List<CategoryItem>> = observeCollection("categories", "displayOrder", false)
    fun observeManagedUsers(): Flow<List<ManagedUser>> = observeCollection("app_users", "createdAt", true)
    fun observeReports(): Flow<List<SupportReport>> = observeCollection("reports", "createdAt", true)
    fun observeNotifications(): Flow<List<AppNotification>> = observeCollection("notifications", "createdAt", true)
    fun observeReleases(): Flow<List<AppRelease>> = observeCollection("app_releases", "versionCode", true)
    fun observeConfigDocs(): Flow<List<ConfigDoc>> = observeCollection("config_docs", "updatedAt", true)
    fun observeConfigHistory(): Flow<List<ConfigHistoryItem>> = observeCollection("config_history", "createdAt", true)
    fun observeAutomationRules(): Flow<List<AutomationRule>> = observeCollection("automation_rules", "createdAt", true)
    fun observeAdmins(): Flow<List<AdminMember>> = observeCollection("admins", "createdAt", true)
    fun observeAuditLogs(): Flow<List<AuditLogItem>> = observeCollection("audit_logs", "createdAt", true)
    fun observeDownloadStats(): Flow<List<DownloadStat>> = observeCollection("download_stats", "updatedAt", true)
    fun observePreservedDownloads(): Flow<List<PreservedDownloadEntity>> = localDatabase.preservedDownloadDao().observeAll()

    fun observeEpisodes(seriesId: String): Flow<List<EpisodeItem>> = flow {
        val uid = requireUserId()
        require(seriesId.isNotBlank()) { "Series ID is required." }
        val path = "series/$seriesId/episodes"
        emitAll(
            db.collection("series").document(seriesId).collection("episodes")
                .orderBy("seasonNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(EpisodeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun resolveCurrentAdminRole(): AdminRole {
        val user = auth.currentUser ?: return AdminRole.UNAUTHORIZED
        // Explicitly trusted Firebase Auth UIDs are Super Admins even before an
        // /admins/{uid} role document has been provisioned.
        if (user.uid in setOf(
                "V9EbuFPvliTRGO0VjPcSV87LMUF2",
                "95klikqzcVgjNJaURWyiyGHrXEp2"
            )
        ) {
            return AdminRole.SUPER_ADMIN
        }
        val email = user.email?.lowercase()
        if (email != null && email in BOOTSTRAP_SUPER_ADMIN_EMAILS && user.isEmailVerified) {
            return AdminRole.SUPER_ADMIN
        }
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            if (!snap.exists()) return AdminRole.UNAUTHORIZED
            val active = snap.getBoolean("active") ?: false
            if (!active) return AdminRole.UNAUTHORIZED
            AdminRole.fromRaw(snap.getString("role"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            AdminRole.UNAUTHORIZED
        }
    }

    private suspend fun logAudit(
        role: AdminRole,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val payload = mapOf(
                "actorUid" to uid,
                "actorEmail" to currentEmail().ifBlank { "unknown" }.take(160),
                "actorRole" to role.name,
                "action" to action.take(80),
                "targetCollection" to targetCollection.take(80),
                "targetId" to targetId.take(128),
                "summary" to redactSensitiveData(summary).take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("audit_logs").document().set(payload).await()
        }
    }

    private suspend fun runMutation(
        op: OperationType,
        path: String,
        block: suspend (uid: String) -> String
    ): Result<String> = try {
        val uid = requireUserId()
        Result.success(block(uid))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    // --- Movies CRUD ---
    suspend fun saveMovie(movie: Movie, role: AdminRole): Result<String> {
        val isNew = movie.id.isBlank()
        val path = if (isNew) "movies" else "movies/${movie.id}"
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, path) { uid ->
            require(movie.title.trim().isNotEmpty()) { "Movie title is required." }
            require(isValidHttpsUrl(movie.posterUrl, allowBlank = true)) { "Poster URL must start with https://" }
            require(isValidHttpsUrl(movie.backdropUrl, allowBlank = true)) { "Backdrop URL must start with https://" }
            require(movie.releaseYear in 1888..2100) { "Release year must be between 1888 and 2100." }
            require(movie.rating in 0.0..10.0) { "Rating must be between 0.0 and 10.0." }

            val col = db.collection("movies")
            val docRef = if (isNew) col.document() else col.document(movie.id)
            if (isNew) {
                val payload = mapOf(
                    "title" to movie.title.trim().take(200),
                    "description" to movie.description.trim().take(4000),
                    "releaseYear" to movie.releaseYear,
                    "tmdbId" to movie.tmdbId.trim().take(40),
                    "genres" to movie.genres.take(15),
                    "language" to movie.language.trim().take(60),
                    "country" to movie.country.trim().take(80),
                    "castSummary" to movie.castSummary.trim().take(1000),
                    "rating" to movie.rating,
                    "runtimeMinutes" to movie.runtimeMinutes.coerceIn(0L, 1200L),
                    "trailerUrl" to movie.trailerUrl.trim().take(1000),
                    "posterUrl" to movie.posterUrl.trim().take(1000),
                    "backdropUrl" to movie.backdropUrl.trim().take(1000),
                    "streamSources" to movie.streamSources.take(20),
                    "subtitles" to movie.subtitles.take(20),
                    "featured" to movie.featured,
                    "trending" to movie.trending,
                    "recommended" to movie.recommended,
                    "published" to movie.published,
                    "scheduledPublishLabel" to movie.scheduledPublishLabel.trim().take(80),
                    "watchCount" to movie.watchCount.coerceAtLeast(0L),
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                logAudit(role, "CREATE_MOVIE", "movies", docRef.id, "Added movie: ${movie.title.trim()}")
            } else {
                val updates = mapOf(
                    "title" to movie.title.trim().take(200),
                    "description" to movie.description.trim().take(4000),
                    "releaseYear" to movie.releaseYear,
                    "tmdbId" to movie.tmdbId.trim().take(40),
                    "genres" to movie.genres.take(15),
                    "language" to movie.language.trim().take(60),
                    "country" to movie.country.trim().take(80),
                    "castSummary" to movie.castSummary.trim().take(1000),
                    "rating" to movie.rating,
                    "runtimeMinutes" to movie.runtimeMinutes.coerceIn(0L, 1200L),
                    "trailerUrl" to movie.trailerUrl.trim().take(1000),
                    "posterUrl" to movie.posterUrl.trim().take(1000),
                    "backdropUrl" to movie.backdropUrl.trim().take(1000),
                    "streamSources" to movie.streamSources.take(20),
                    "subtitles" to movie.subtitles.take(20),
                    "featured" to movie.featured,
                    "trending" to movie.trending,
                    "recommended" to movie.recommended,
                    "published" to movie.published,
                    "scheduledPublishLabel" to movie.scheduledPublishLabel.trim().take(80),
                    "watchCount" to movie.watchCount.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                logAudit(role, "UPDATE_MOVIE", "movies", docRef.id, "Updated movie: ${movie.title.trim()}")
            }
            docRef.id
        }
    }

    suspend fun toggleMoviePublish(movieId: String, published: Boolean, title: String, role: AdminRole): Result<String> =
        runMutation(OperationType.UPDATE, "movies/$movieId") {
            db.collection("movies").document(movieId)
                .update(mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            logAudit(role, if (published) "PUBLISH_MOVIE" else "UNPUBLISH_MOVIE", "movies", movieId, "$title -> published=$published")
            movieId
        }

    suspend fun deleteMovie(movieId: String, title: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "movies/$movieId") {
            db.collection("movies").document(movieId).delete().await()
            logAudit(role, "DELETE_MOVIE", "movies", movieId, "Deleted movie: $title")
            movieId
        }

    // --- Series & Episodes CRUD ---
    suspend fun saveSeries(series: SeriesItem, role: AdminRole): Result<String> {
        val isNew = series.id.isBlank()
        val path = if (isNew) "series" else "series/${series.id}"
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, path) { uid ->
            require(series.title.trim().isNotEmpty()) { "Series title is required." }
            require(isValidHttpsUrl(series.posterUrl, allowBlank = true)) { "Poster URL must start with https://" }
            require(isValidHttpsUrl(series.backdropUrl, allowBlank = true)) { "Backdrop URL must start with https://" }
            val col = db.collection("series")
            val docRef = if (isNew) col.document() else col.document(series.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to series.title.trim().take(200),
                        "description" to series.description.trim().take(4000),
                        "releaseYear" to series.releaseYear.coerceIn(1888L, 2100L),
                        "tmdbId" to series.tmdbId.trim().take(40),
                        "genres" to series.genres.take(15),
                        "language" to series.language.trim().take(60),
                        "country" to series.country.trim().take(80),
                        "status" to if (series.status == "COMPLETED") "COMPLETED" else "ONGOING",
                        "posterUrl" to series.posterUrl.trim().take(1000),
                        "backdropUrl" to series.backdropUrl.trim().take(1000),
                        "seasonCount" to series.seasonCount.coerceIn(0L, 200L),
                        "episodeCount" to series.episodeCount.coerceIn(0L, 10000L),
                        "featured" to series.featured,
                        "trending" to series.trending,
                        "recommended" to series.recommended,
                        "published" to series.published,
                        "watchCount" to series.watchCount.coerceAtLeast(0L),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAudit(role, "CREATE_SERIES", "series", docRef.id, "Added series: ${series.title.trim()}")
            } else {
                docRef.update(
                    mapOf(
                        "title" to series.title.trim().take(200),
                        "description" to series.description.trim().take(4000),
                        "releaseYear" to series.releaseYear.coerceIn(1888L, 2100L),
                        "tmdbId" to series.tmdbId.trim().take(40),
                        "genres" to series.genres.take(15),
                        "language" to series.language.trim().take(60),
                        "country" to series.country.trim().take(80),
                        "status" to if (series.status == "COMPLETED") "COMPLETED" else "ONGOING",
                        "posterUrl" to series.posterUrl.trim().take(1000),
                        "backdropUrl" to series.backdropUrl.trim().take(1000),
                        "seasonCount" to series.seasonCount.coerceIn(0L, 200L),
                        "episodeCount" to series.episodeCount.coerceIn(0L, 10000L),
                        "featured" to series.featured,
                        "trending" to series.trending,
                        "recommended" to series.recommended,
                        "published" to series.published,
                        "watchCount" to series.watchCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAudit(role, "UPDATE_SERIES", "series", docRef.id, "Updated series: ${series.title.trim()}")
            }
            docRef.id
        }
    }

    suspend fun deleteSeries(seriesId: String, title: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "series/$seriesId") {
            db.collection("series").document(seriesId).delete().await()
            logAudit(role, "DELETE_SERIES", "series", seriesId, "Deleted series: $title")
            seriesId
        }

    suspend fun addEpisode(seriesId: String, episode: EpisodeItem, role: AdminRole): Result<String> =
        runMutation(OperationType.CREATE, "series/$seriesId/episodes") { uid ->
            require(episode.title.trim().isNotEmpty()) { "Episode title is required." }
            val epRef = db.collection("series").document(seriesId).collection("episodes").document()
            epRef.set(
                mapOf(
                    "seasonNumber" to episode.seasonNumber.coerceIn(1L, 200L),
                    "episodeNumber" to episode.episodeNumber.coerceIn(1L, 5000L),
                    "title" to episode.title.trim().take(200),
                    "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                    "streamSources" to episode.streamSources.take(20),
                    "subtitles" to episode.subtitles.take(20),
                    "durationMinutes" to episode.durationMinutes.coerceIn(0L, 600L),
                    "published" to episode.published,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("series").document(seriesId)
                .update(
                    mapOf(
                        "episodeCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAudit(role, "CREATE_EPISODE", "series/$seriesId/episodes", epRef.id, "S${episode.seasonNumber}E${episode.episodeNumber} ${episode.title.trim()}")
            epRef.id
        }

    // --- Home Screen Sections ---
    suspend fun saveHomeSection(section: HomeSection, role: AdminRole): Result<String> {
        val isNew = section.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "home_sections") { uid ->
            require(section.title.trim().isNotEmpty()) { "Section title is required." }
            val col = db.collection("home_sections")
            val docRef = if (isNew) col.document() else col.document(section.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to section.title.trim().take(120),
                        "sectionType" to section.sectionType,
                        "displayOrder" to section.displayOrder.coerceIn(0L, 200L),
                        "enabled" to section.enabled,
                        "layoutStyle" to section.layoutStyle,
                        "targetFilter" to section.targetFilter.trim().take(200),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to section.title.trim().take(120),
                        "sectionType" to section.sectionType,
                        "displayOrder" to section.displayOrder.coerceIn(0L, 200L),
                        "enabled" to section.enabled,
                        "layoutStyle" to section.layoutStyle,
                        "targetFilter" to section.targetFilter.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_HOME_SECTION" else "UPDATE_HOME_SECTION", "home_sections", docRef.id, section.title.trim())
            docRef.id
        }
    }

    suspend fun deleteHomeSection(id: String, title: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "home_sections/$id") {
            db.collection("home_sections").document(id).delete().await()
            logAudit(role, "DELETE_HOME_SECTION", "home_sections", id, title)
            id
        }

    // --- API Sources & Live Health Probe ---
    suspend fun saveApiSource(source: ApiSource, role: AdminRole): Result<String> {
        val isNew = source.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "api_sources") { uid ->
            require(source.name.trim().isNotEmpty()) { "Source name is required." }
            require(isValidHttpsUrl(source.baseUrl)) { "Base URL must use HTTPS (e.g., https://api.example.com)." }
            val col = db.collection("api_sources")
            val docRef = if (isNew) col.document() else col.document(source.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "name" to source.name.trim().take(120),
                        "baseUrl" to source.baseUrl.trim().take(1000),
                        "endpointPath" to source.endpointPath.trim().take(300),
                        "authHeaderName" to source.authHeaderName.trim().take(80),
                        "secretRefName" to source.secretRefName.trim().take(100),
                        "priority" to source.priority.coerceIn(1L, 100L),
                        "enabled" to source.enabled,
                        "timeoutMs" to source.timeoutMs.coerceIn(1000L, 60000L),
                        "retryCount" to source.retryCount.coerceIn(0L, 10L),
                        "cacheMinutes" to source.cacheMinutes.coerceIn(0L, 10080L),
                        "fallbackSourceId" to source.fallbackSourceId.trim().take(128),
                        "lastStatus" to source.lastStatus,
                        "lastLatencyMs" to source.lastLatencyMs.coerceIn(0L, 60000L),
                        "errorRatePct" to source.errorRatePct.coerceIn(0.0, 100.0),
                        "requestCount" to source.requestCount.coerceAtLeast(0L),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to source.name.trim().take(120),
                        "baseUrl" to source.baseUrl.trim().take(1000),
                        "endpointPath" to source.endpointPath.trim().take(300),
                        "authHeaderName" to source.authHeaderName.trim().take(80),
                        "secretRefName" to source.secretRefName.trim().take(100),
                        "priority" to source.priority.coerceIn(1L, 100L),
                        "enabled" to source.enabled,
                        "timeoutMs" to source.timeoutMs.coerceIn(1000L, 60000L),
                        "retryCount" to source.retryCount.coerceIn(0L, 10L),
                        "cacheMinutes" to source.cacheMinutes.coerceIn(0L, 10080L),
                        "fallbackSourceId" to source.fallbackSourceId.trim().take(128),
                        "lastStatus" to source.lastStatus,
                        "lastLatencyMs" to source.lastLatencyMs.coerceIn(0L, 60000L),
                        "errorRatePct" to source.errorRatePct.coerceIn(0.0, 100.0),
                        "requestCount" to source.requestCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_API_SOURCE" else "UPDATE_API_SOURCE", "api_sources", docRef.id, source.name.trim())
            docRef.id
        }
    }

    suspend fun deleteApiSource(id: String, name: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "api_sources/$id") {
            db.collection("api_sources").document(id).delete().await()
            logAudit(role, "DELETE_API_SOURCE", "api_sources", id, name)
            id
        }

    suspend fun runApiHealthProbe(source: ApiSource, role: AdminRole): Result<HealthCheckResult> =
        withContext(Dispatchers.IO) {
            try {
                val url = source.baseUrl.trimEnd('/') + source.endpointPath.let {
                    if (it.isBlank()) "" else if (it.startsWith("/")) it else "/$it"
                }
                if (!isValidHttpsUrl(url)) {
                    return@withContext Result.failure(IllegalArgumentException("Only valid HTTPS endpoints can be probed."))
                }
                val start = System.currentTimeMillis()
                val req = Request.Builder().url(url).get().build()
                val result = probeClient.newCall(req).execute().use { resp ->
                    val latency = (System.currentTimeMillis() - start).coerceIn(0L, 60000L)
                    val status = when {
                        resp.isSuccessful && latency < 2000L -> "HEALTHY"
                        resp.isSuccessful || resp.code in 401..403 -> "DEGRADED"
                        else -> "DOWN"
                    }
                    HealthCheckResult(
                        status = status,
                        httpCode = resp.code,
                        latencyMs = latency,
                        message = "HTTP ${resp.code} in ${latency}ms"
                    )
                }
                if (source.id.isNotBlank() && role.canManageAdminOps) {
                    val newErrRate = if (result.status == "DOWN") 100.0 else if (result.status == "DEGRADED") 10.0 else 0.0
                    db.collection("api_sources").document(source.id).update(
                        mapOf(
                            "lastStatus" to result.status,
                            "lastLatencyMs" to result.latencyMs,
                            "errorRatePct" to newErrRate,
                            "requestCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = redactSensitiveData(e.localizedMessage ?: "Connection failed")
                Result.success(HealthCheckResult("DOWN", 0, 0L, msg))
            }
        }

    // --- Banners ---
    suspend fun saveBanner(banner: BannerItem, role: AdminRole): Result<String> {
        val isNew = banner.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "banners") { uid ->
            require(banner.title.trim().isNotEmpty()) { "Banner title is required." }
            val col = db.collection("banners")
            val docRef = if (isNew) col.document() else col.document(banner.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to banner.title.trim().take(160),
                        "message" to banner.message.trim().take(1000),
                        "imageUrl" to banner.imageUrl.trim().take(1000),
                        "linkUrl" to banner.linkUrl.trim().take(1000),
                        "linkType" to banner.linkType,
                        "placement" to banner.placement,
                        "frequency" to banner.frequency,
                        "priority" to banner.priority.coerceIn(0L, 100L),
                        "enabled" to banner.enabled,
                        "targetVersions" to banner.targetVersions.trim().take(120),
                        "targetGroups" to banner.targetGroups.trim().take(120),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to banner.title.trim().take(160),
                        "message" to banner.message.trim().take(1000),
                        "imageUrl" to banner.imageUrl.trim().take(1000),
                        "linkUrl" to banner.linkUrl.trim().take(1000),
                        "linkType" to banner.linkType,
                        "placement" to banner.placement,
                        "frequency" to banner.frequency,
                        "priority" to banner.priority.coerceIn(0L, 100L),
                        "enabled" to banner.enabled,
                        "targetVersions" to banner.targetVersions.trim().take(120),
                        "targetGroups" to banner.targetGroups.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_BANNER" else "UPDATE_BANNER", "banners", docRef.id, banner.title.trim())
            docRef.id
        }
    }

    suspend fun deleteBanner(id: String, title: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "banners/$id") {
            db.collection("banners").document(id).delete().await()
            logAudit(role, "DELETE_BANNER", "banners", id, title)
            id
        }

    // --- Categories ---
    suspend fun saveCategory(cat: CategoryItem, role: AdminRole): Result<String> {
        val isNew = cat.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "categories") { uid ->
            require(cat.name.trim().isNotEmpty()) { "Category name is required." }
            val col = db.collection("categories")
            val docRef = if (isNew) col.document() else col.document(cat.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "name" to cat.name.trim().take(80),
                        "slug" to cat.slug.trim().take(80).ifBlank { cat.name.trim().lowercase().replace(" ", "-") },
                        "categoryType" to cat.categoryType,
                        "iconName" to cat.iconName.trim().take(60),
                        "bannerUrl" to cat.bannerUrl.trim().take(1000),
                        "displayOrder" to cat.displayOrder.coerceIn(0L, 500L),
                        "featured" to cat.featured,
                        "visible" to cat.visible,
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to cat.name.trim().take(80),
                        "slug" to cat.slug.trim().take(80),
                        "categoryType" to cat.categoryType,
                        "iconName" to cat.iconName.trim().take(60),
                        "bannerUrl" to cat.bannerUrl.trim().take(1000),
                        "displayOrder" to cat.displayOrder.coerceIn(0L, 500L),
                        "featured" to cat.featured,
                        "visible" to cat.visible,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_CATEGORY" else "UPDATE_CATEGORY", "categories", docRef.id, cat.name.trim())
            docRef.id
        }
    }

    suspend fun deleteCategory(id: String, name: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "categories/$id") {
            db.collection("categories").document(id).delete().await()
            logAudit(role, "DELETE_CATEGORY", "categories", id, name)
            id
        }

    // --- Managed Users ---
    suspend fun saveManagedUser(user: ManagedUser, role: AdminRole): Result<String> {
        val isNew = user.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "app_users") { uid ->
            require(user.displayName.trim().isNotEmpty()) { "Display name is required." }
            require(user.email.trim().contains("@")) { "Valid email is required." }
            val col = db.collection("app_users")
            val docRef = if (isNew) col.document() else col.document(user.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "displayName" to user.displayName.trim().take(100),
                        "email" to user.email.trim().take(160),
                        "status" to if (user.status == "BLOCKED") "BLOCKED" else "ACTIVE",
                        "appVersion" to user.appVersion.trim().take(40),
                        "deviceModel" to user.deviceModel.trim().take(100),
                        "watchMinutes" to user.watchMinutes.coerceAtLeast(0L),
                        "sessionCount" to user.sessionCount.coerceAtLeast(0L),
                        "announcementNote" to user.announcementNote.trim().take(500),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to user.displayName.trim().take(100),
                        "status" to if (user.status == "BLOCKED") "BLOCKED" else "ACTIVE",
                        "appVersion" to user.appVersion.trim().take(40),
                        "deviceModel" to user.deviceModel.trim().take(100),
                        "watchMinutes" to user.watchMinutes.coerceAtLeast(0L),
                        "sessionCount" to user.sessionCount.coerceAtLeast(0L),
                        "announcementNote" to user.announcementNote.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "ADD_USER" else "UPDATE_USER", "app_users", docRef.id, "${user.displayName.trim()} (${user.status})")
            docRef.id
        }
    }

    suspend fun toggleUserBlock(user: ManagedUser, block: Boolean, role: AdminRole): Result<String> =
        runMutation(OperationType.UPDATE, "app_users/${user.id}") {
            val status = if (block) "BLOCKED" else "ACTIVE"
            db.collection("app_users").document(user.id)
                .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            logAudit(role, if (block) "BLOCK_USER" else "UNBLOCK_USER", "app_users", user.id, "${user.displayName} -> $status")
            user.id
        }

    suspend fun deleteManagedUser(userId: String, name: String, role: AdminRole): Result<String> =
        runMutation(OperationType.DELETE, "app_users/$userId") {
            db.collection("app_users").document(userId).delete().await()
            logAudit(role, "DELETE_USER", "app_users", userId, "Removed user: $name")
            userId
        }

    // --- Reports ---
    suspend fun saveReport(report: SupportReport, role: AdminRole): Result<String> {
        val isNew = report.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "reports") { uid ->
            require(report.title.trim().isNotEmpty()) { "Report title is required." }
            val col = db.collection("reports")
            val docRef = if (isNew) col.document() else col.document(report.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to report.title.trim().take(160),
                        "category" to report.category,
                        "status" to report.status,
                        "message" to report.message.trim().take(3000),
                        "mediaTitle" to report.mediaTitle.trim().take(200),
                        "reporterRef" to report.reporterRef.trim().take(160),
                        "adminReply" to report.adminReply.trim().take(2000),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to report.title.trim().take(160),
                        "category" to report.category,
                        "status" to report.status,
                        "message" to report.message.trim().take(3000),
                        "mediaTitle" to report.mediaTitle.trim().take(200),
                        "reporterRef" to report.reporterRef.trim().take(160),
                        "adminReply" to report.adminReply.trim().take(2000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_REPORT" else "UPDATE_REPORT", "reports", docRef.id, "${report.title.trim()} -> ${report.status}")
            docRef.id
        }
    }

    // --- Notifications ---
    suspend fun saveNotification(note: AppNotification, role: AdminRole): Result<String> {
        val isNew = note.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "notifications") { uid ->
            require(note.title.trim().isNotEmpty()) { "Notification title is required." }
            require(note.body.trim().isNotEmpty()) { "Notification message is required." }
            val col = db.collection("notifications")
            val docRef = if (isNew) col.document() else col.document(note.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to note.title.trim().take(160),
                        "body" to note.body.trim().take(1500),
                        "notificationType" to note.notificationType,
                        "targetAudience" to note.targetAudience.trim().take(120),
                        "pushEnabled" to note.pushEnabled,
                        "status" to note.status,
                        "deliveryCount" to note.deliveryCount.coerceAtLeast(0L),
                        "clickCount" to note.clickCount.coerceAtLeast(0L),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to note.title.trim().take(160),
                        "body" to note.body.trim().take(1500),
                        "notificationType" to note.notificationType,
                        "targetAudience" to note.targetAudience.trim().take(120),
                        "pushEnabled" to note.pushEnabled,
                        "status" to note.status,
                        "deliveryCount" to note.deliveryCount.coerceAtLeast(0L),
                        "clickCount" to note.clickCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_NOTIFICATION" else "UPDATE_NOTIFICATION", "notifications", docRef.id, note.title.trim())
            docRef.id
        }
    }

    // --- App Releases ---
    suspend fun saveRelease(release: AppRelease, role: AdminRole): Result<String> {
        val isNew = release.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "app_releases") { uid ->
            require(release.versionName.trim().isNotEmpty()) { "Version name is required." }
            require(release.versionCode >= 1L) { "Version code must be >= 1." }
            require(release.minSupportedCode in 1L..release.versionCode) { "Min supported code must be between 1 and versionCode." }
            require(isValidHttpsUrl(release.downloadUrl)) { "APK download URL must use HTTPS." }
            require(isValidSha256(release.sha256Checksum)) { "SHA-256 checksum must be exactly 64 hex characters." }
            val col = db.collection("app_releases")
            val docRef = if (isNew) col.document() else col.document(release.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "versionName" to release.versionName.trim().take(40),
                        "versionCode" to release.versionCode,
                        "minSupportedCode" to release.minSupportedCode,
                        "downloadUrl" to release.downloadUrl.trim().take(1000),
                        "sha256Checksum" to release.sha256Checksum.trim().lowercase(),
                        "sizeBytes" to release.sizeBytes.coerceAtLeast(0L),
                        "changelog" to release.changelog.trim().take(4000),
                        "updateType" to if (release.updateType == "MANDATORY") "MANDATORY" else "OPTIONAL",
                        "active" to release.active,
                        "downloadCount" to release.downloadCount.coerceAtLeast(0L),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "versionName" to release.versionName.trim().take(40),
                        "versionCode" to release.versionCode,
                        "minSupportedCode" to release.minSupportedCode,
                        "downloadUrl" to release.downloadUrl.trim().take(1000),
                        "sha256Checksum" to release.sha256Checksum.trim().lowercase(),
                        "sizeBytes" to release.sizeBytes.coerceAtLeast(0L),
                        "changelog" to release.changelog.trim().take(4000),
                        "updateType" to if (release.updateType == "MANDATORY") "MANDATORY" else "OPTIONAL",
                        "active" to release.active,
                        "downloadCount" to release.downloadCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "PUBLISH_RELEASE" else "UPDATE_RELEASE", "app_releases", docRef.id, "v${release.versionName} (${release.updateType})")
            docRef.id
        }
    }

    // --- Total Download Click Tracking ---
    suspend fun recordDownloadClick(sourceLabel: String, releaseId: String?, role: AdminRole): Result<String> =
        runMutation(OperationType.WRITE, "download_stats/summary") { uid ->
            val safeSource = sourceLabel.trim().ifBlank { "download_page" }.take(120)
            val summaryRef = db.collection("download_stats").document("summary")
            val snap = summaryRef.get().await()
            if (!snap.exists()) {
                summaryRef.set(
                    mapOf(
                        "totalDownloads" to 1L,
                        "lastSource" to safeSource,
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                summaryRef.update(
                    mapOf(
                        "totalDownloads" to FieldValue.increment(1L),
                        "lastSource" to safeSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (!releaseId.isNullOrBlank()) {
                db.collection("app_releases").document(releaseId)
                    .update(
                        mapOf(
                            "downloadCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            logAudit(role, "DOWNLOAD_CLICK", "download_stats", "summary", "Download click recorded: $safeSource")
            "summary"
        }

    // --- Versioned Remote Configuration ---
    suspend fun saveConfigDoc(
        configId: String,
        configType: String,
        currentVersion: Long,
        summary: String,
        payloadMap: Map<String, Any>,
        role: AdminRole
    ): Result<String> = runMutation(OperationType.WRITE, "config_docs/$configId") { uid ->
        val nextVersion = currentVersion + 1L
        val docRef = db.collection("config_docs").document(configId)
        val snap = docRef.get().await()
        val email = currentEmail().ifBlank { "admin" }
        val filteredMap = payloadMap.filterValues { true }
        if (!snap.exists()) {
            docRef.set(
                mapOf(
                    "configType" to configType,
                    "version" to nextVersion,
                    "schemaVersion" to 1L,
                    "summary" to summary.trim().take(500),
                    "payload" to filteredMap,
                    "updatedByEmail" to email.take(160),
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.update(
                mapOf(
                    "configType" to configType,
                    "version" to nextVersion,
                    "schemaVersion" to 1L,
                    "summary" to summary.trim().take(500),
                    "payload" to filteredMap,
                    "updatedByEmail" to email.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        // Immutable version snapshot for rollback
        db.collection("config_history").document().set(
            mapOf(
                "configId" to configId,
                "configType" to configType,
                "version" to nextVersion,
                "summary" to summary.trim().take(500),
                "payload" to filteredMap,
                "actorUid" to uid,
                "actorEmail" to email.take(160),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit(role, "UPDATE_CONFIG", "config_docs", configId, "$configId v$nextVersion: $summary")
        configId
    }

    // --- Automation Rules ---
    suspend fun saveAutomationRule(rule: AutomationRule, role: AdminRole): Result<String> {
        val isNew = rule.id.isBlank()
        return runMutation(if (isNew) OperationType.CREATE else OperationType.UPDATE, "automation_rules") { uid ->
            require(rule.name.trim().isNotEmpty()) { "Rule name is required." }
            val col = db.collection("automation_rules")
            val docRef = if (isNew) col.document() else col.document(rule.id)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "name" to rule.name.trim().take(140),
                        "triggerType" to rule.triggerType,
                        "cadence" to rule.cadence.trim().take(80),
                        "enabled" to rule.enabled,
                        "lastRunStatus" to rule.lastRunStatus.trim().take(120),
                        "notes" to rule.notes.trim().take(500),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to rule.name.trim().take(140),
                        "triggerType" to rule.triggerType,
                        "cadence" to rule.cadence.trim().take(80),
                        "enabled" to rule.enabled,
                        "lastRunStatus" to rule.lastRunStatus.trim().take(120),
                        "notes" to rule.notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (isNew) "CREATE_AUTOMATION" else "UPDATE_AUTOMATION", "automation_rules", docRef.id, rule.name.trim())
            docRef.id
        }
    }

    // --- Admin RBAC ---
    suspend fun saveAdminMember(member: AdminMember, role: AdminRole): Result<String> {
        require(member.id.isNotBlank()) { "Admin UID is required." }
        return runMutation(OperationType.WRITE, "admins/${member.id}") { uid ->
            require(member.email.trim().contains("@")) { "Valid email is required." }
            val docRef = db.collection("admins").document(member.id.trim())
            val exists = docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    mapOf(
                        "email" to member.email.trim().take(160),
                        "displayName" to member.displayName.trim().take(80),
                        "role" to member.role,
                        "active" to member.active,
                        "permissions" to member.permissions.take(30),
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "email" to member.email.trim().take(160),
                        "displayName" to member.displayName.trim().take(80),
                        "role" to member.role,
                        "active" to member.active,
                        "permissions" to member.permissions.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(role, if (!exists) "CREATE_ADMIN" else "UPDATE_ADMIN", "admins", member.id, "${member.email} -> ${member.role} (active=${member.active})")
            member.id
        }
    }

    // --- Local Persistent Downloads Registry (Room) ---
    suspend fun upsertPreservedDownload(entity: PreservedDownloadEntity): Result<Unit> = runCatching {
        localDatabase.preservedDownloadDao().upsert(entity)
    }

    suspend fun removePreservedDownload(id: String): Result<Unit> = runCatching {
        localDatabase.preservedDownloadDao().deleteById(id)
    }

    fun exportDirectoryPath(): String = storageHelper.exportsDir().absolutePath
    fun downloadsDirectoryPath(): String = storageHelper.downloadsDir().absolutePath

    suspend fun exportCatalogToFile(
        format: String,
        movies: List<Movie>,
        series: List<SeriesItem>,
        sources: List<ApiSource>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = storageHelper.exportsDir()
            val file = File(outDir, "moviebox_export_${System.currentTimeMillis()}.${format.lowercase()}")
            if (format.equals("JSON", ignoreCase = true)) {
                val root = JSONObject()
                root.put("targetPackage", "com.moviebox.hridoy1")
                root.put("exportedAt", System.currentTimeMillis())
                val moviesArr = JSONArray()
                movies.forEach { m ->
                    moviesArr.put(JSONObject().apply {
                        put("title", m.title)
                        put("releaseYear", m.releaseYear)
                        put("tmdbId", m.tmdbId)
                        put("rating", m.rating)
                        put("published", m.published)
                        put("watchCount", m.watchCount)
                    })
                }
                val seriesArr = JSONArray()
                series.forEach { s ->
                    seriesArr.put(JSONObject().apply {
                        put("title", s.title)
                        put("releaseYear", s.releaseYear)
                        put("status", s.status)
                        put("seasonCount", s.seasonCount)
                        put("episodeCount", s.episodeCount)
                    })
                }
                val sourcesArr = JSONArray()
                sources.forEach { src ->
                    sourcesArr.put(JSONObject().apply {
                        put("name", src.name)
                        put("baseUrl", src.baseUrl)
                        put("secretRefName", src.secretRefName)
                        put("priority", src.priority)
                        put("lastStatus", src.lastStatus)
                    })
                }
                root.put("movies", moviesArr)
                root.put("series", seriesArr)
                root.put("apiSources", sourcesArr)
                file.writeText(root.toString(2))
            } else {
                val sb = StringBuilder()
                sb.appendLine("type,title,year,status,rating,watchCount")
                movies.forEach { m ->
                    sb.appendLine("MOVIE,\"${m.title.replace("\"", "\"\"")}\",${m.releaseYear},${if (m.published) "PUBLISHED" else "DRAFT"},${m.rating},${m.watchCount}")
                }
                series.forEach { s ->
                    sb.appendLine("SERIES,\"${s.title.replace("\"", "\"\"")}\",${s.releaseYear},${s.status},0,${s.watchCount}")
                }
                file.writeText(sb.toString())
            }
            file
        }
    }
}
