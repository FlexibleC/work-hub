package com.workhub.android.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.CloudAuthSession
import com.workhub.android.model.DailyLog
import com.workhub.android.model.DriveSyncStatus
import com.workhub.android.model.WorkspaceData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket

/**
 * 1-Click Google Sign-In (Firebase Auth) + Cloud Firestore REST API v1 sync manager.
 * Connects directly to Google Cloud Starter Tier project `galvanized-agility-73zd3`
 * and named database `workhub-db` (asia-southeast1) — zero Client ID / SHA-1 setup required!
 */
class FirebaseCloudSyncManager(
    private val context: Context,
    private val repository: LocalRepository
) {
    companion object {
        const val PROJECT_ID = "galvanized-agility-73zd3"
        const val DATABASE_ID = "workhub-db"
        const val API_KEY = "AIzaSyAFlaQcSWJ7UNXfeomMQ3Oja6cbqYRUYPI"
        const val AUTH_RELAY_URL = "https://workhub-auth-1009756038728.asia-southeast1.run.app/?platform=android"
        private const val FIRESTORE_BASE =
            "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$DATABASE_ID/documents"
    }

    private val client = OkHttpClient()
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Serializable
    private data class SecureTokenResponse(
        @SerialName("id_token") val idToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        @SerialName("expires_in") val expiresIn: String = "3600",
        @SerialName("user_id") val userId: String? = null
    )

    fun getStatus(): DriveSyncStatus {
        val session = repository.readCloudSession()
        return DriveSyncStatus(
            connected = session != null && session.idToken.isNotBlank(),
            accountEmail = session?.email,
            pendingSync = repository.hasPendingSync()
        )
    }

    fun signOut(): DriveSyncStatus {
        repository.clearCloudSession()
        repository.setPendingSync(false)
        return DriveSyncStatus(connected = false)
    }

    /**
     * Opens the official HTTPS Auth Relay on Cloud Run in Chrome.
     * Upon Google Sign-In success, the page redirects back via `workhub://auth-callback#...`.
     */
    fun launchBrowserSignIn() {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(AUTH_RELAY_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browserIntent)
    }

    fun handleAuthCallbackUri(uri: Uri): DriveSyncStatus {
        return runCatching {
            val rawParams = uri.fragment?.takeIf { it.isNotBlank() } ?: uri.encodedQuery.orEmpty()
            val params = rawParams.split("&")
                .mapNotNull { kv ->
                    val idx = kv.indexOf('=')
                    if (idx <= 0) null
                    else Uri.decode(kv.substring(0, idx)) to Uri.decode(kv.substring(idx + 1))
                }
                .toMap()

            val uid = params["uid"].orEmpty()
            val email = params["email"].orEmpty().ifBlank { null }
            val idToken = params["idToken"].orEmpty()
            val refreshToken = params["refreshToken"].orEmpty()

            if (uid.isBlank() || idToken.isBlank()) {
                error("Thiếu thông tin xác thực từ Google.")
            }

            repository.writeCloudSession(
                CloudAuthSession(
                    uid = uid,
                    email = email,
                    idToken = idToken,
                    refreshToken = refreshToken,
                    expiryDateMillis = System.currentTimeMillis() + 55 * 60_000L
                )
            )
            DriveSyncStatus(connected = true, accountEmail = email, pendingSync = repository.hasPendingSync())
        }.getOrElse { e ->
            DriveSyncStatus(connected = false, error = "Lỗi xác thực Google: ${e.message}")
        }
    }

    private fun getValidSession(): CloudAuthSession {
        val current = repository.readCloudSession() ?: error("Chưa đăng nhập Google Cloud.")
        if (System.currentTimeMillis() < current.expiryDateMillis) {
            return current
        }
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", current.refreshToken)
            .build()
        val req = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=$API_KEY")
            .post(form)
            .build()
        val refreshed = client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Phiên Google Cloud đã hết hạn (${res.code}). Vui lòng đăng nhập lại.")
            json.decodeFromString<SecureTokenResponse>(body)
        }
        val expiresSec = refreshed.expiresIn.toLongOrNull() ?: 3600L
        val updated = current.copy(
            idToken = refreshed.idToken,
            refreshToken = refreshed.refreshToken,
            expiryDateMillis = System.currentTimeMillis() + (expiresSec - 120) * 1000L
        )
        repository.writeCloudSession(updated)
        return updated
    }

    suspend fun saveWorkspaceCloudFirst(ws: WorkspaceData): Pair<WorkspaceData, DriveSyncStatus> =
        withContext(Dispatchers.IO) {
            val stamped = ws.copy(updatedAt = ws.updatedAt.ifBlank { SyncEngine.nowIsoInstant() })
            repository.writeWorkspace(stamped)
            repository.setPendingSync(true)
            val existing = repository.readCloudSession() ?: return@withContext stamped to getStatus()
            try {
                val session = getValidSession()
                val wsUrl = "$FIRESTORE_BASE/users/${session.uid}/workspaces/main"
                writeWorkspaceDoc(wsUrl, session.idToken, session.uid, stamped)
                repository.setPendingSync(false)
                stamped to DriveSyncStatus(
                    connected = true,
                    accountEmail = session.email,
                    lastSyncedAt = SyncEngine.nowIsoInstant(),
                    pendingSync = false
                )
            } catch (e: Exception) {
                repository.setPendingSync(true)
                stamped to DriveSyncStatus(
                    connected = true,
                    accountEmail = existing.email,
                    pendingSync = true,
                    error = e.message ?: "Offline — đã lưu tạm vào bộ nhớ đệm"
                )
            }
        }

    suspend fun saveDailyLogCloudFirst(log: DailyLog): Pair<DailyLog, DriveSyncStatus> =
        withContext(Dispatchers.IO) {
            val saved = repository.writeDailyLog(
                log.copy(updatedAt = log.updatedAt.ifBlank { SyncEngine.nowIsoInstant() })
            )
            repository.setPendingSync(true)
            val existing = repository.readCloudSession() ?: return@withContext saved to getStatus()
            try {
                val session = getValidSession()
                writeDailyLogDoc(
                    "$FIRESTORE_BASE/users/${session.uid}/daily_logs/${saved.date}",
                    session.idToken,
                    session.uid,
                    saved
                )
                repository.setPendingSync(false)
                saved to DriveSyncStatus(
                    connected = true,
                    accountEmail = session.email,
                    lastSyncedAt = SyncEngine.nowIsoInstant(),
                    pendingSync = false
                )
            } catch (e: Exception) {
                repository.setPendingSync(true)
                saved to DriveSyncStatus(
                    connected = true,
                    accountEmail = existing.email,
                    pendingSync = true,
                    error = e.message ?: "Offline — đã lưu nhật ký tạm"
                )
            }
        }

    suspend fun syncNow(): Pair<WorkspaceData, DriveSyncStatus> = withContext(Dispatchers.IO) {
        val existing = repository.readCloudSession()
        if (existing == null) {
            return@withContext repository.readWorkspace() to DriveSyncStatus(
                connected = false,
                error = "Chưa đăng nhập Google Cloud."
            )
        }
        try {
            val session = getValidSession()
            val uid = session.uid
            val token = session.idToken
            val hasPending = repository.hasPendingSync()

            val wsUrl = "$FIRESTORE_BASE/users/$uid/workspaces/main"
            val localWs = repository.readWorkspace()
            val remoteWs = fetchWorkspaceDoc(wsUrl, token)
            val localEpoch = runCatching { java.time.Instant.parse(localWs.updatedAt).toEpochMilli() }.getOrDefault(0L)
            val remoteEpoch = runCatching { java.time.Instant.parse(remoteWs?.updatedAt.orEmpty()).toEpochMilli() }.getOrDefault(0L)
            val shouldMergeAndPush = remoteWs == null || hasPending || localEpoch > remoteEpoch

            val authoritativeWs = when {
                remoteWs == null -> localWs
                shouldMergeAndPush -> SyncEngine.mergeWorkspaces(localWs, remoteWs)
                else -> remoteWs
            }
            repository.writeWorkspace(authoritativeWs)
            if (shouldMergeAndPush) {
                writeWorkspaceDoc(wsUrl, token, uid, authoritativeWs)
            }

            val remoteLogs = fetchDailyLogDocs(uid, token).associateBy { it.date }
            val allDates = (repository.listDailyLogDates() + remoteLogs.keys).toSet()

            for (date in allDates) {
                val localLog = repository.readDailyLog(date)
                val remoteLog = remoteLogs[date]
                val winner = SyncEngine.mergeDailyLogs(localLog, remoteLog) ?: continue
                val safeWinner = winner.copy(updatedAt = winner.updatedAt.ifBlank { SyncEngine.nowIsoInstant() })
                repository.writeDailyLog(safeWinner)
                if (remoteLog == null || safeWinner.updatedAt != remoteLog.updatedAt) {
                    writeDailyLogDoc("$FIRESTORE_BASE/users/$uid/daily_logs/$date", token, uid, safeWinner)
                }
            }

            repository.setPendingSync(false)
            authoritativeWs to DriveSyncStatus(
                connected = true,
                accountEmail = session.email,
                lastSyncedAt = SyncEngine.nowIsoInstant(),
                syncing = false,
                pendingSync = false,
                error = null
            )
        } catch (e: Exception) {
            repository.readWorkspace() to DriveSyncStatus(
                connected = true,
                accountEmail = existing.email,
                syncing = false,
                pendingSync = repository.hasPendingSync(),
                error = e.message ?: "Lỗi đồng bộ Google Cloud Firestore"
            )
        }
    }

    private fun fetchWorkspaceDoc(url: String, token: String): WorkspaceData? {
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        client.newCall(req).execute().use { res ->
            if (res.code == 404) return null
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Lỗi đọc dữ liệu Firestore (${res.code}): $body")
            val doc = json.parseToJsonElement(body).jsonObject
            val payloadJson = doc["fields"]?.jsonObject?.get("payloadJson")?.jsonObject?.get("stringValue")?.jsonPrimitive?.content
                ?: return null
            return json.decodeFromString<WorkspaceData>(payloadJson)
        }
    }

    private fun writeWorkspaceDoc(url: String, token: String, uid: String, ws: WorkspaceData) {
        val payload = json.encodeToString(ws)
        val docBody = buildJsonObject {
            put("fields", buildJsonObject {
                put("ownerUid", buildJsonObject { put("stringValue", uid) })
                put("schemaVersion", buildJsonObject { put("integerValue", "1") })
                put("updatedAt", buildJsonObject { put("stringValue", ws.updatedAt) })
                put("payloadJson", buildJsonObject { put("stringValue", payload) })
            })
        }.toString()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .patch(docBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                error("Lỗi lưu dữ liệu lên Firestore (${res.code}): ${res.body?.string().orEmpty()}")
            }
        }
    }

    private fun fetchDailyLogDocs(uid: String, token: String): List<DailyLog> {
        val queryUrl = "$FIRESTORE_BASE/users/$uid:runQuery"
        val queryBody = """{"structuredQuery":{"from":[{"collectionId":"daily_logs"}],"limit":200}}"""
        val req = Request.Builder()
            .url(queryUrl)
            .header("Authorization", "Bearer $token")
            .post(queryBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { res ->
            if (res.code == 404) return emptyList()
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Lỗi đọc nhật ký từ Firestore (${res.code}): $body")
            val rows = json.parseToJsonElement(body).jsonArray
            return rows.mapNotNull { elem ->
                val fields = elem.jsonObject["document"]?.jsonObject?.get("fields")?.jsonObject
                    ?: return@mapNotNull null
                fun str(key: String) = fields[key]?.jsonObject?.get("stringValue")?.jsonPrimitive?.content.orEmpty()
                val date = str("date")
                if (date.isBlank()) return@mapNotNull null
                DailyLog(
                    date = date,
                    updatedAt = str("updatedAt"),
                    device = str("device"),
                    doneSection = str("doneSection"),
                    statusSection = str("statusSection"),
                    planSection = str("planSection")
                )
            }
        }
    }

    private fun writeDailyLogDoc(url: String, token: String, uid: String, log: DailyLog) {
        val docBody = buildJsonObject {
            put("fields", buildJsonObject {
                put("ownerUid", buildJsonObject { put("stringValue", uid) })
                put("date", buildJsonObject { put("stringValue", log.date) })
                put("updatedAt", buildJsonObject { put("stringValue", log.updatedAt) })
                put("device", buildJsonObject { put("stringValue", log.device.ifBlank { "android" }) })
                put("doneSection", buildJsonObject { put("stringValue", log.doneSection) })
                put("statusSection", buildJsonObject { put("stringValue", log.statusSection) })
                put("planSection", buildJsonObject { put("stringValue", log.planSection) })
            })
        }.toString()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .patch(docBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                error("Lỗi lưu nhật ký ${log.date} lên Firestore (${res.code})")
            }
        }
    }
}
