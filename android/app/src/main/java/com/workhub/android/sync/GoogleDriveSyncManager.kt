package com.workhub.android.sync

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.DriveSyncStatus
import com.workhub.android.model.WorkspaceData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

class GoogleDriveSyncManager(
    private val context: Context,
    private val repository: LocalRepository
) {
    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val DRIVE_FOLDER_NAME = "WorkHub"
        private const val DAILY_LOGS_FOLDER_NAME = "daily-logs"
        private const val WORKSPACE_FILE_NAME = "workspace.json"
    }

    private val client = OkHttpClient()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    private data class DriveFileMeta(val id: String, val name: String)

    @Serializable
    private data class DriveListResponse(val files: List<DriveFileMeta> = emptyList())

    @Serializable
    private data class DriveCreateResponse(val id: String)

    fun getSignInClient(): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_FILE_SCOPE))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun getSignedInAccount(): GoogleSignInAccount? =
        GoogleSignIn.getLastSignedInAccount(context)

    suspend fun syncNow(): Pair<WorkspaceData, DriveSyncStatus> = withContext(Dispatchers.IO) {
        val account = getSignedInAccount()
        if (account?.account == null) {
            return@withContext repository.readWorkspace() to DriveSyncStatus(
                connected = false,
                error = "Chưa đăng nhập tài khoản Google."
            )
        }

        try {
            val token = fetchAccessToken(account.account!!)
            val rootFolderId = ensureFolder(token, DRIVE_FOLDER_NAME, null)
            val logsFolderId = ensureFolder(token, DAILY_LOGS_FOLDER_NAME, rootFolderId)

            // 1. Sync workspace.json
            val localWs = repository.readWorkspace()
            val remoteWsMeta = findFile(token, WORKSPACE_FILE_NAME, rootFolderId)
            val mergedWs = if (remoteWsMeta != null) {
                val remoteText = downloadFile(token, remoteWsMeta.id)
                val remoteWs = json.decodeFromString<WorkspaceData>(remoteText)
                SyncEngine.mergeWorkspaces(localWs, remoteWs)
            } else {
                localWs
            }
            repository.writeWorkspace(mergedWs)
            uploadTextFile(
                token = token,
                name = WORKSPACE_FILE_NAME,
                mimeType = "application/json",
                content = json.encodeToString(mergedWs),
                parentId = rootFolderId,
                existingFileId = remoteWsMeta?.id
            )

            // 2. Sync daily-logs/*.md
            val remoteFiles = listFilesInFolder(token, logsFolderId)
            val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}\\.md$")
            val remoteByDate = remoteFiles
                .filter { dateRegex.matches(it.name) }
                .associateBy { it.name.removeSuffix(".md") }

            val allDates = (repository.listDailyLogDates() + remoteByDate.keys).toSet()
            for (date in allDates) {
                val localLog = repository.readDailyLog(date)
                val remoteMeta = remoteByDate[date]
                val remoteLog = remoteMeta?.let {
                    SyncEngine.parseDailyLogMarkdown(date, downloadFile(token, it.id))
                }
                val winner = SyncEngine.mergeDailyLogs(localLog, remoteLog) ?: continue
                repository.writeDailyLog(winner)
                if (remoteLog == null || winner.updatedAt != remoteLog.updatedAt) {
                    uploadTextFile(
                        token = token,
                        name = "$date.md",
                        mimeType = "text/markdown",
                        content = SyncEngine.serializeDailyLogMarkdown(winner),
                        parentId = logsFolderId,
                        existingFileId = remoteMeta?.id
                    )
                }
            }

            mergedWs to DriveSyncStatus(
                connected = true,
                accountEmail = account.email,
                lastSyncedAt = SyncEngine.nowIsoInstant(),
                syncing = false,
                error = null
            )
        } catch (e: Exception) {
            repository.readWorkspace() to DriveSyncStatus(
                connected = true,
                accountEmail = account.email,
                syncing = false,
                error = e.message ?: "Lỗi đồng bộ Google Drive"
            )
        }
    }

    private fun fetchAccessToken(account: Account): String =
        GoogleAuthUtil.getToken(context, account, "oauth2:$DRIVE_FILE_SCOPE")

    private fun ensureFolder(token: String, name: String, parentId: String?): String {
        val existing = findFile(token, name, parentId, "application/vnd.google-apps.folder")
        if (existing != null) return existing.id

        val parentsJson = if (parentId != null) ",\"parents\":[\"$parentId\"]" else ""
        val body = "{\"name\":\"$name\",\"mimeType\":\"application/vnd.google-apps.folder\"$parentsJson}"
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Không thể tạo thư mục $name trên Drive (${res.code})")
            val text = res.body?.string().orEmpty()
            return json.decodeFromString<DriveCreateResponse>(text).id
        }
    }

    private fun findFile(
        token: String,
        name: String,
        parentId: String?,
        mimeType: String? = null
    ): DriveFileMeta? {
        val clauses = mutableListOf("name = '${name.replace("'", "\\'")}'", "trashed = false")
        if (parentId != null) clauses += "'$parentId' in parents"
        if (mimeType != null) clauses += "mimeType = '$mimeType'"

        val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
            .addQueryParameter("q", clauses.joinToString(" and "))
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("pageSize", "1")
            .build()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Lỗi tìm file $name trên Drive (${res.code})")
            val text = res.body?.string().orEmpty()
            return json.decodeFromString<DriveListResponse>(text).files.firstOrNull()
        }
    }

    private fun listFilesInFolder(token: String, folderId: String): List<DriveFileMeta> {
        val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
            .addQueryParameter("q", "'$folderId' in parents and trashed = false")
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("pageSize", "200")
            .build()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Lỗi đọc danh sách nhật ký trên Drive (${res.code})")
            val text = res.body?.string().orEmpty()
            return json.decodeFromString<DriveListResponse>(text).files
        }
    }

    private fun downloadFile(token: String, fileId: String): String {
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Lỗi tải file từ Drive (${res.code})")
            return res.body?.string().orEmpty()
        }
    }

    private fun uploadTextFile(
        token: String,
        name: String,
        mimeType: String,
        content: String,
        parentId: String,
        existingFileId: String?
    ) {
        if (existingFileId != null) {
            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=media")
                .header("Authorization", "Bearer $token")
                .patch(content.toRequestBody("$mimeType; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Lỗi cập nhật $name lên Drive (${res.code})")
            }
            return
        }

        val boundary = "workhub_${UUID.randomUUID().toString().replace("-", "")}"
        val metadata = "{\"name\":\"$name\",\"parents\":[\"$parentId\"]}"
        val multipart = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata)
            append("\r\n--$boundary\r\n")
            append("Content-Type: $mimeType; charset=UTF-8\r\n\r\n")
            append(content)
            append("\r\n--$boundary--")
        }

        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .header("Authorization", "Bearer $token")
            .post(multipart.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Lỗi tạo file $name trên Drive (${res.code})")
        }
    }
}
