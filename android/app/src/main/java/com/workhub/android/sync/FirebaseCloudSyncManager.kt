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
        const val AUTH_DOMAIN = "galvanized-agility-73zd3.firebaseapp.com"
        const val APP_ID = "1:1009756038728:web:548832bb61f65e61491a7d"
        private const val FIRESTORE_BASE =
            "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$DATABASE_ID/documents"
    }

    private val client = OkHttpClient()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Serializable
    private data class CallbackPayload(
        val uid: String,
        val email: String? = null,
        val idToken: String,
        val refreshToken: String
    )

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
            accountEmail = session?.email
        )
    }

    fun signOut(): DriveSyncStatus {
        repository.clearCloudSession()
        return DriveSyncStatus(connected = false)
    }

    /**
     * Opens a temporary http://localhost:<port>/login page in Chrome using Firebase Web Auth
     * (localhost is authorized in Firebase Auth), completing Google Sign-In in 1 tap.
     */
    suspend fun signInWithGoogle(): DriveSyncStatus = withContext(Dispatchers.IO) {
        try {
            val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
            server.soTimeout = 180_000
            val port = server.localPort
            val loginUrl = "http://localhost:$port/login"

            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(loginUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)

            var session: CloudAuthSession? = null
            val deadline = System.currentTimeMillis() + 180_000L

            server.use { ss ->
                while (session == null && System.currentTimeMillis() < deadline) {
                    ss.accept().use { socket ->
                        socket.soTimeout = 15_000
                        val input = BufferedInputStream(socket.getInputStream())
                        val reqBytes = readHttpRequest(input)
                        val reqText = String(reqBytes, Charsets.UTF_8)
                        val headerPart = reqText.substringBefore("\r\n\r\n")
                        val bodyPart = reqText.substringAfter("\r\n\r\n", "")
                        val requestLine = headerPart.lines().firstOrNull().orEmpty()
                        val parts = requestLine.split(" ")
                        val method = parts.getOrNull(0).orEmpty()
                        val path = parts.getOrNull(1).orEmpty().substringBefore("?")

                        when {
                            method == "POST" && path == "/done" -> {
                                val payload = json.decodeFromString<CallbackPayload>(bodyPart.trim())
                                session = CloudAuthSession(
                                    uid = payload.uid,
                                    email = payload.email,
                                    idToken = payload.idToken,
                                    refreshToken = payload.refreshToken,
                                    expiryDateMillis = System.currentTimeMillis() + 55 * 60_000L
                                )
                                val okJson = "{\"ok\":true}"
                                val resp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${okJson.length}\r\nConnection: close\r\n\r\n$okJson"
                                socket.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                                socket.getOutputStream().flush()
                            }
                            method == "GET" && (path == "/login" || path == "/") -> {
                                val html = buildLoginHtml()
                                val bytes = html.toByteArray(Charsets.UTF_8)
                                val resp = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                socket.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                                socket.getOutputStream().write(bytes)
                                socket.getOutputStream().flush()
                            }
                            else -> {
                                val resp = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                socket.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                                socket.getOutputStream().flush()
                            }
                        }
                    }
                }
            }

            val saved = session ?: error("Hết thời gian chờ đăng nhập Google (3 phút).")
            repository.writeCloudSession(saved)
            DriveSyncStatus(connected = true, accountEmail = saved.email)
        } catch (e: Exception) {
            DriveSyncStatus(
                connected = false,
                error = "Lỗi đăng nhập Google Cloud: ${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun readHttpRequest(input: BufferedInputStream): ByteArray {
        val buffer = mutableListOf<Byte>()
        val temp = ByteArray(4096)
        var headerEnd = -1
        var contentLength = 0

        while (true) {
            val read = input.read(temp)
            if (read <= 0) break
            for (i in 0 until read) buffer.add(temp[i])
            if (headerEnd == -1) {
                val str = String(buffer.toByteArray(), Charsets.ISO_8859_1)
                val idx = str.indexOf("\r\n\r\n")
                if (idx != -1) {
                    headerEnd = idx + 4
                    val clLine = str.substring(0, idx).lines()
                        .firstOrNull { it.lowercase().startsWith("content-length:") }
                    contentLength = clLine?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
                }
            }
            if (headerEnd != -1 && buffer.size >= headerEnd + contentLength) break
        }
        return buffer.toByteArray()
    }

    private fun buildLoginHtml(): String = """
        <!DOCTYPE html>
        <html lang="vi">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>WorkHub — Đăng nhập Google Cloud</title>
          <style>
            body { font-family: system-ui, sans-serif; background: #f4f6fa; color: #0f172a; display: grid; place-items: center; min-height: 100vh; margin: 0; padding: 20px; }
            .card { background: #fff; border-radius: 16px; padding: 28px; max-width: 420px; width: 100%; box-shadow: 0 6px 24px rgba(15,23,42,0.08); text-align: center; }
            h2 { margin: 0 0 8px; }
            p { color: #475569; font-size: 14px; }
            button { margin-top: 16px; width: 100%; background: #2563eb; color: #fff; border: none; border-radius: 10px; padding: 13px 16px; font-size: 15px; font-weight: 600; cursor: pointer; }
            .ok { color: #10b981; font-weight: 700; }
            .err { color: #ef4444; font-size: 13px; margin-top: 10px; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>WorkHub • Google Cloud</h2>
            <p id="status">Đang kiểm tra phiên đăng nhập Google...</p>
            <button id="loginBtn" style="display:none">Đăng nhập bằng tài khoản Google</button>
            <div id="err" class="err"></div>
          </div>
          <script type="module">
            import { initializeApp } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js';
            import { getAuth, GoogleAuthProvider, signInWithRedirect, getRedirectResult, onAuthStateChanged } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js';

            const app = initializeApp({
              apiKey: '$API_KEY',
              authDomain: '$AUTH_DOMAIN',
              projectId: '$PROJECT_ID',
              appId: '$APP_ID'
            });
            const auth = getAuth(app);
            const provider = new GoogleAuthProvider();
            const statusEl = document.getElementById('status');
            const btn = document.getElementById('loginBtn');
            const errEl = document.getElementById('err');

            async function finishSignIn(user) {
              statusEl.textContent = 'Đang đồng bộ phiên về ứng dụng WorkHub...';
              const idToken = await user.getIdToken(true);
              await fetch('/done', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                  uid: user.uid,
                  email: user.email || '',
                  idToken,
                  refreshToken: user.refreshToken || ''
                })
              });
              statusEl.innerHTML = '<span class="ok">Đăng nhập thành công (' + (user.email || '') + ')!</span><br/><br/>Bạn có thể đóng tab này và quay lại ứng dụng WorkHub.';
              btn.style.display = 'none';
            }

            btn.onclick = () => {
              errEl.textContent = '';
              statusEl.textContent = 'Đang chuyển sang trang đăng nhập Google...';
              signInWithRedirect(auth, provider);
            };

            try {
              const res = await getRedirectResult(auth);
              if (res && res.user) {
                await finishSignIn(res.user);
              } else {
                onAuthStateChanged(auth, async (user) => {
                  if (user) {
                    await finishSignIn(user);
                  } else {
                    statusEl.textContent = 'Nhấn nút bên dưới để kết nối tài khoản Google với WorkHub (đồng bộ Cloud Firestore miễn phí).';
                    btn.style.display = 'block';
                  }
                });
              }
            } catch (e) {
              errEl.textContent = e.message || String(e);
              btn.style.display = 'block';
            }
          </script>
        </body>
        </html>
    """.trimIndent()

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

            // 1. Sync workspace document: users/{uid}/workspaces/main
            val wsUrl = "$FIRESTORE_BASE/users/$uid/workspaces/main"
            val localWs = repository.readWorkspace()
            val remoteWs = fetchWorkspaceDoc(wsUrl, token)
            val mergedWs = if (remoteWs != null) SyncEngine.mergeWorkspaces(localWs, remoteWs) else localWs
            repository.writeWorkspace(mergedWs)
            writeWorkspaceDoc(wsUrl, token, uid, mergedWs)

            // 2. Sync daily logs collection: users/{uid}/daily_logs/{date}
            val logsUrl = "$FIRESTORE_BASE/users/$uid/daily_logs?pageSize=200"
            val remoteLogs = fetchDailyLogDocs(logsUrl, token).associateBy { it.date }
            val allDates = (repository.listDailyLogDates() + remoteLogs.keys).toSet()

            for (date in allDates) {
                val localLog = repository.readDailyLog(date)
                val remoteLog = remoteLogs[date]
                val winner = SyncEngine.mergeDailyLogs(localLog, remoteLog) ?: continue
                repository.writeDailyLog(winner)
                if (remoteLog == null || winner.updatedAt != remoteLog.updatedAt) {
                    writeDailyLogDoc("$FIRESTORE_BASE/users/$uid/daily_logs/$date", token, uid, winner)
                }
            }

            mergedWs to DriveSyncStatus(
                connected = true,
                accountEmail = session.email,
                lastSyncedAt = SyncEngine.nowIsoInstant(),
                syncing = false,
                error = null
            )
        } catch (e: Exception) {
            repository.readWorkspace() to DriveSyncStatus(
                connected = true,
                accountEmail = existing.email,
                syncing = false,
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

    private fun fetchDailyLogDocs(url: String, token: String): List<DailyLog> {
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        client.newCall(req).execute().use { res ->
            if (res.code == 404) return emptyList()
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Lỗi đọc nhật ký từ Firestore (${res.code})")
            val root = json.parseToJsonElement(body).jsonObject
            val docs = root["documents"]?.jsonArray ?: return emptyList()
            return docs.mapNotNull { elem ->
                val fields = elem.jsonObject["fields"]?.jsonObject ?: return@mapNotNull null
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
