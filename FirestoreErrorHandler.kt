package com.example.core.util

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

private val REDACT_REGEX = Regex(
    """(?i)(api[_-]?key|token|secret|password|authorization|bearer|cookie|session)([=:\s]+)([^\s,&"']+)"""
)

fun redactSensitiveData(raw: String): String =
    REDACT_REGEX.replace(raw) { match ->
        "${match.groupValues[1]}${match.groupValues[2]}[REDACTED]"
    }

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", redactSensitiveData(rootError.message ?: rootError.toString()))
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun isValidHttpsUrl(url: String, allowBlank: Boolean = false): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return allowBlank
    return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length in 10..1000 && !trimmed.contains(" ")
}

fun isValidSha256(checksum: String): Boolean =
    checksum.trim().matches(Regex("^[a-fA-F0-9]{64}$"))

fun computeFileSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val buffer = ByteArray(8192)
        var read = input.read(buffer)
        while (read > 0) {
            digest.update(buffer, 0, read)
            read = input.read(buffer)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

fun formatTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Pending"
    val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
    return sdf.format(timestamp.toDate())
}

fun formatEpochMillis(epochMillis: Long): String {
    val sdf = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US)
    return sdf.format(Date(epochMillis))
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun sanitizeSlug(input: String): String =
    input.trim().lowercase(Locale.US)
        .replace(Regex("[^a-z0-9\\-_]+"), "-")
        .trim('-')
        .take(60)
        .ifBlank { "item-${System.currentTimeMillis()}" }

fun parseCsvList(csv: String, maxItems: Int = 20): List<String> =
    csv.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(maxItems)

fun safeMapString(map: Map<String, Any>, key: String, fallback: String = ""): String =
    (map[key] as? String) ?: fallback

fun safeMapInt(map: Map<String, Any>, key: String, fallback: Int = 0): Int =
    (map[key] as? Number)?.toInt() ?: fallback

fun safeMapBool(map: Map<String, Any>, key: String, fallback: Boolean = false): Boolean =
    (map[key] as? Boolean) ?: fallback
