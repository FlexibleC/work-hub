package com.workhub.android.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.DriveSyncStatus
import com.workhub.android.model.OAuthConfig
import com.workhub.android.model.StoredTokens
import com.workhub.android.model.WorkspaceData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Standard OAuth 2.0 PKCE + localhost loopback client for Google Drive REST API v3.
 * Uses the exact same "Desktop App" OAuth Client ID & Secret as the Windows app —
 * no SHA-1 keystore registration or Play Services ApiException 10 errors!
 */
class GoogleDriveSyncManager(
    private val context: Context,
    private val repository: LocalRepository
) {
    companion object {
        private const val DRIVE_SCOPE =
            "https://www.googleapis.com/auth/drive.file https://www.googleapis.com/auth/userinfo.email"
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
    private data class TokenResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long = 3600L
    )

    @Serializable
    private data class UserInfoResponse(val email: String? = null)

    @Serializable
    private data class DriveFileMeta(val id: String, val name: String)

    @Serializable
    private data class DriveListResponse(val files: List<DriveFileMeta> = emptyList())

    @Serializable
    private data class DriveCreateResponse(val id: String)

    fun getCurrentStatus(): DriveSyncStatus {
        val tokens = repository.readTokens()
        return DriveSyncStatus(
            connected = tokens != null && tokens.accessToken.isNotBlank(),
            accountEmail = tokens?.email
        )
    }

    fun signOut(): DriveSyncStatus {
        repository.clearTokens()
        return DriveSyncStatus(connected = false)
    }

    suspend fun signInWithBrowser(config: OAuthConfig): DriveSyncStatus = withContext(Dispatchers.IO) {
        if (config.clientId.isBlank() || config.clientSecret.isBlank()) {
            return@withContext DriveSyncStatus(
                connected = false,
                error = "Vui lòng nhập đầy đủ OAuth Client ID và Client Secret (loại Desktop app)."
            )
        }
        repository.writeOAuthConfig(config)

        val random = SecureRandom()
        val verifierBytes = ByteArray(32).also { random.nextBytes(it) }
        val codeVerifier = Base64.encodeToString(
            verifierBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val challengeBytes = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = Base64.encodeToString(
            challengeBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val expectedState = UUID.randomUUID().toString().replace("-", "")

        try {
            val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
            serverSocket.soTimeout = 180_000
            val port = serverSocket.localPort
            val redirectUri = "http://127.0.0.1:$port/oauth2callback"

            val authUrl = "https://accounts.google.com/o/oauth2/v2/auth".toHttpUrl().newBuilder()
                .addQueryParameter("client_id", config.clientId.trim())
                .addQueryParameter("redirect_uri", redirectUri)
                .addQueryParameter("response_type", "code")
                .addQueryParameter("scope", DRIVE_SCOPE)
                .addQueryParameter("access_type", "offline")
                .addQueryParameter("prompt", "consent")
                .addQueryParameter("state", expectedState)
                .addQueryParameter("code_challenge", codeChallenge)
                .addQueryParameter("code_challenge_method", "S256")
                .build()
                .toString()

            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)

            val authCode = serverSocket.use { ss ->
                ss.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val requestLine = reader.readLine().orEmpty()
                    val pathPart = requestLine.split(" ").getOrNull(1).orEmpty()
                    val query = pathPart.substringAfter("?", "")
                    val params = query.split("&")
                        .mapNotNull { kv ->
                            val idx = kv.indexOf('=')
                            if (idx <= 0) null
                            else URLDecoder.decode(kv.substring(0, idx), "UTF-8") to
                                URLDecoder.decode(kv.substring(idx + 1), "UTF-8")
                        }
                        .toMap()

                    val error = params["error"]
                    val state = params["state"]
                    val code = params["code"]

                    val html = if (error != null || code.isNullOrBlank() || state != expectedState) {
                        "<html><body style='font-family:sans-serif;padding:24px'><h2>Đăng nhập thất bại</h2><p>Vui lòng quay lại ứng dụng WorkHub để thử lại.</p></body></html>"
                    } else {
                        "<html><body style='font-family:sans-serif;padding:24px'><h2>Đã kết nối Google Drive thành công!</h2><p>Bạn có thể đóng tab này và quay lại ứng dụng WorkHub.</p></body></html>"
                    }
                    val resp = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nConnection: close\r\n\r\n$html"
                    socket.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                    socket.getOutputStream().flush()

                    if (error != null) error("Google từ chối đăng nhập: $error")
                    if (state != expectedState) error("Mã bảo mật OAuth (state) không khớp.")
                    code ?: error("Không nhận được mã xác thực từ Google.")
                }
            }

            val tokenForm = FormBody.Builder()
                .add("code", authCode)
                .add("client_id", config.clientId.trim())
                .add("client_secret", config.clientSecret.trim())
                .add("redirect_uri", redirectUri)
                .add("grant_type", "authorization_code")
                .add("code_verifier", codeVerifier)
                .build()

            val tokenReq = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(tokenForm)
                .build()

            val tokenJson = client.newCall(tokenReq).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("Đổi mã OAuth thất bại (${res.code}): $bodyStr")
                json.decodeFromString<TokenResponse>(bodyStr)
            }

            val email = fetchUserEmail(tokenJson.accessToken)
            repository.writeTokens(
                StoredTokens(
                    accessToken = tokenJson.accessToken,
                    refreshToken = tokenJson.refreshToken,
                    expiryDateMillis = System.currentTimeMillis() + (tokenJson.expiresIn - 60) * 1000L,
                    email = email
                )
            )
            DriveSyncStatus(connected = true, accountEmail = email)
        } catch (e: Exception) {
            DriveSyncStatus(
                connected = false,
                error = "Lỗi đăng nhập Google: ${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun fetchUserEmail(accessToken: String): String? {
        val req = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v2/userinfo")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                json.decodeFromString<UserInfoResponse>(res.body?.string().orEmpty()).email
            }
        }.getOrNull()
    }

    private fun getValidAccessToken(): String {
        val tokens = repository.readTokens() ?: error("Chưa kết nối tài khoản Google Drive.")
        if (System.currentTimeMillis() < tokens.expiryDateMillis) {
            return tokens.accessToken
        }
        val config = repository.readOAuthConfig()
            ?: error("Thiếu cấu hình OAuth Client ID/Secret. Vui lòng đăng nhập lại.")
        val refreshToken = tokens.refreshToken
            ?: error("Phiên đăng nhập Google đã hết hạn. Vui lòng đăng nhập lại.")

        val form = FormBody.Builder()
            .add("client_id", config.clientId.trim())
            .add("client_secret", config.clientSecret.trim())
            .add("refresh_token", refreshToken)
            .add("grant_type", "refresh_token")
            .build()

        val req = Request.Builder()
            .url("https://oauth2.googleapis.com/token")
            .post(form)
            .build()

        val refreshed = client.newCall(req).execute().use { res ->
            val bodyStr = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Không thể làm mới token Google (${res.code}). Vui lòng đăng nhập lại.")
            json.decodeFromString<TokenResponse>(bodyStr)
        }

        val updated = tokens.copy(
            accessToken = refreshed.accessToken,
            expiryDateMillis = System.currentTimeMillis() + (refreshed.expiresIn - 60) * 1000L
        )
        repository.writeTokens(updated)
        return updated.accessToken
    }

    suspend fun syncNow(): Pair<WorkspaceData, DriveSyncStatus> = withContext(Dispatchers.IO) {
        val currentTokens = repository.readTokens()
        if (currentTokens == null) {
            return@withContext repository.readWorkspace() to DriveSyncStatus(
                connected = false,
                error = "Chưa đăng nhập tài khoản Google Drive."
            )
        }

        try {
            val token = getValidAccessToken()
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
                accountEmail = currentTokens.email,
                lastSyncedAt = SyncEngine.nowIsoInstant(),
                syncing = false,
                error = null
            )
        } catch (e: Exception) {
            repository.readWorkspace() to DriveSyncStatus(
                connected = true,
                accountEmail = currentTokens.email,
                syncing = false,
                error = e.message ?: "Lỗi đồng bộ Google Drive"
            )
        }
    }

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
            return json.decodeFromString<DriveCreateResponse>(res.body?.string().orEmpty()).id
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
            return json.decodeFromString<DriveListResponse>(res.body?.string().orEmpty()).files.firstOrNull()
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
            return json.decodeFromString<DriveListResponse>(res.body?.string().orEmpty()).files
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
