package com.workhub.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workhub.android.model.CalendarEventItem
import com.workhub.android.model.Sprint
import com.workhub.android.model.SubtaskItem
import com.workhub.android.model.TaskItem
import com.workhub.android.model.TeamMember
import com.workhub.android.model.WhiteboardNode
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.SyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val v5HttpClient = OkHttpClient()

// ============================================================================
// 1. SPRINT BURNDOWN CHART (COMPOSE CANVAS)
// ============================================================================
@Composable
fun SprintBurndownChartMobile(
    sprint: Sprint,
    tasks: List<TaskItem>
) {
    val spTasks = remember(sprint.id, tasks) { tasks.filter { !it.deleted && it.sprintId == sprint.id } }
    if (spTasks.isEmpty()) return

    val totalPts = spTasks.sumOf { it.storyPoints.coerceAtLeast(1) }
    val days = remember(sprint.startDate, sprint.endDate) {
        val s = runCatching { LocalDate.parse(sprint.startDate) }.getOrDefault(LocalDate.now())
        val e = runCatching { LocalDate.parse(sprint.endDate) }.getOrDefault(s)
        val count = ChronoUnit.DAYS.between(s, e).coerceIn(1L, 30L).toInt()
        (0..count).map { s.plusDays(it.toLong()).toString() }
    }

    val actualRemaining = remember(days, spTasks) {
        days.map { d ->
            val donePts = spTasks.filter {
                it.status == "done" && (it.completedAt ?: it.updatedAt.take(10)) <= d
            }.sumOf { it.storyPoints.coerceAtLeast(1) }
            (totalPts - donePts).coerceAtLeast(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Biểu đồ Burndown ($totalPts pts)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("--- Lý tưởng  |  ━ Thực tế", style = MaterialTheme.typography.labelSmall, color = BrandBlue)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
            val padL = 12f
            val padR = 12f
            val padT = 10f
            val padB = 14f
            val plotW = size.width - padL - padR
            val plotH = size.height - padT - padB
            val n = (days.size - 1).coerceAtLeast(1)

            // Axes
            drawLine(Color.Gray.copy(alpha = 0.4f), Offset(padL, padT), Offset(padL, size.height - padB), 2f)
            drawLine(Color.Gray.copy(alpha = 0.4f), Offset(padL, size.height - padB), Offset(size.width - padR, size.height - padB), 2f)

            // Ideal dashed line
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(padL, padT),
                end = Offset(size.width - padR, size.height - padB),
                strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            )

            // Actual remaining line
            val path = Path()
            actualRemaining.forEachIndexed { idx, rem ->
                val x = padL + (idx.toFloat() / n.toFloat()) * plotW
                val y = padT + (1f - rem.toFloat() / totalPts.coerceAtLeast(1).toFloat()) * plotH
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = BrandBlue, style = Stroke(width = 6f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(days.first().takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(days.last().takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================
// 2. GOOGLE CALENDAR TWO-WAY SYNC (MOBILE)
// ============================================================================
@Composable
fun GoogleCalendarMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var icalUrl by remember { mutableStateOf(workspace.settings.googleCalendarIcalUrl) }
    var accessToken by remember { mutableStateOf(workspace.settings.googleCalendarAccessToken) }
    var evTitle by remember { mutableStateOf("") }
    var evStart by remember { mutableStateOf("09:00") }
    var evEnd by remember { mutableStateOf("10:00") }
    var busy by remember { mutableStateOf(false) }

    val activeEvents = workspace.calendarEvents.filter { !it.deleted }.sortedBy { "${it.date} ${it.startTime}" }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Đồng bộ 2 chiều Google Calendar", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = icalUrl, onValueChange = { icalUrl = it }, label = { Text("Link iCal (.ics) Google Calendar") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accessToken, onValueChange = { accessToken = it }, label = { Text("Google Calendar OAuth Access Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val now = SyncEngine.nowIsoInstant()
                                onSaveWorkspace(workspace.copy(settings = workspace.settings.copy(googleCalendarIcalUrl = icalUrl.trim(), googleCalendarAccessToken = accessToken.trim(), updatedAt = now)))
                                onMessage("Đã lưu cấu hình Calendar!")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Lưu cấu hình", maxLines = 1, softWrap = false) }
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val now = SyncEngine.nowIsoInstant()
                                        if (accessToken.isNotBlank()) {
                                            val pulled = withContext(Dispatchers.IO) {
                                                val url = "https://www.googleapis.com/calendar/v3/calendars/primary/events?singleEvents=true&orderBy=startTime&maxResults=40"
                                                val req = Request.Builder().url(url).header("Authorization", "Bearer ${accessToken.trim()}").build()
                                                v5HttpClient.newCall(req).execute().use { resp ->
                                                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                                                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: JSONArray()
                                                    (0 until arr.length()).map { i ->
                                                        val o = arr.getJSONObject(i)
                                                        val sObj = o.optJSONObject("start")
                                                        val eObj = o.optJSONObject("end")
                                                        val sIso = sObj?.optString("dateTime").orEmpty().ifBlank { sObj?.optString("date").orEmpty().ifBlank { today } }
                                                        val eIso = eObj?.optString("dateTime").orEmpty().ifBlank { eObj?.optString("date").orEmpty().ifBlank { sIso } }
                                                        CalendarEventItem(
                                                            id = "gcal-${o.optString("id")}",
                                                            title = o.optString("summary", "(Không tiêu đề)"),
                                                            date = sIso.take(10),
                                                            startTime = if (sIso.length >= 16) sIso.substring(11, 16) else "09:00",
                                                            endTime = if (eIso.length >= 16) eIso.substring(11, 16) else "10:00",
                                                            source = "google",
                                                            externalId = o.optString("id"),
                                                            updatedAt = now
                                                        )
                                                    }
                                                }
                                            }
                                            val map = LinkedHashMap<String, CalendarEventItem>()
                                            workspace.calendarEvents.forEach { map[it.id] = it }
                                            pulled.forEach { map[it.id] = it }
                                            onSaveWorkspace(workspace.copy(calendarEvents = map.values.toList()))
                                            onMessage("Đã đồng bộ ${pulled.size} sự kiện từ Google Calendar!")
                                        } else {
                                            onMessage("Nhập Access Token hoặc thêm lịch họp thủ công bên dưới.")
                                        }
                                    } catch (e: Exception) {
                                        onMessage("Lỗi Calendar: ${e.message}")
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (busy) "Đang chạy..." else "Đồng bộ ngay", maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Thêm lịch họp hôm nay ($today)", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("Tên lịch họp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = evStart, onValueChange = { evStart = it }, label = { Text("Bắt đầu") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = evEnd, onValueChange = { evEnd = it }, label = { Text("Kết thúc") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            if (evTitle.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val ev = CalendarEventItem(id = "ev-${System.currentTimeMillis()}", title = evTitle.trim(), date = today, startTime = evStart.ifBlank { "09:00" }, endTime = evEnd.ifBlank { "10:00" }, source = "workhub", updatedAt = now)
                                onSaveWorkspace(workspace.copy(calendarEvents = listOf(ev) + workspace.calendarEvents))
                                evTitle = ""
                                onMessage("Đã thêm sự kiện lịch họp!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Thêm lịch họp", maxLines = 1, softWrap = false) }
                }
            }
        }
        items(activeEvents, key = { it.id }) { ev ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(10.dp)) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (ev.source == "google") "📅" else "🗓"} ${ev.title}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${ev.date} • ${ev.startTime}–${ev.endTime}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        val now = SyncEngine.nowIsoInstant()
                        onSaveWorkspace(workspace.copy(calendarEvents = workspace.calendarEvents.map { if (it.id == ev.id) it.copy(deleted = true, updatedAt = now) else it }))
                    }) { Icon(Icons.Default.Delete, null, tint = BrandRed) }
                }
            }
        }
    }
}

// ============================================================================
// 3. AI ASSISTANT (GEMINI + SMART FALLBACK ENGINE)
// ============================================================================
@Composable
fun AiAssistantMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(workspace.settings.geminiApiKey) }
    val openTasks = workspace.tasks.filter { !it.deleted && it.status != "done" }
    var selectedTaskId by remember(openTasks) { mutableStateOf(openTasks.firstOrNull()?.id ?: "") }
    var aiOutput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    suspend fun callGemini(prompt: String): String? {
        val key = apiKey.trim()
        if (key.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${URLEncoder.encode(key, "UTF-8")}"
            val payload = JSONObject().put(
                "contents",
                JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
            )
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            v5HttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Gemini HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                    ?.optJSONObject(0)?.optString("text")
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trợ lý AI (Gemini / Smart Engine)", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("Gemini API Key (để trống dùng Smart Engine)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            val now = SyncEngine.nowIsoInstant()
                            onSaveWorkspace(workspace.copy(settings = workspace.settings.copy(geminiApiKey = apiKey.trim(), updatedAt = now)))
                            onMessage("Đã lưu Gemini API Key!")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Lưu API Key", maxLines = 1, softWrap = false) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. AI Phân rã công việc con", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        openTasks.take(8).forEach { t ->
                            FilterChip(selected = selectedTaskId == t.id, onClick = { selectedTaskId = t.id }, label = { Text(t.title.take(18), maxLines = 1, softWrap = false) })
                        }
                    }
                    Button(
                        enabled = !busy && selectedTaskId.isNotBlank(),
                        onClick = {
                            val target = openTasks.find { it.id == selectedTaskId } ?: return@Button
                            scope.launch {
                                busy = true
                                try {
                                    val aiText = callGemini("Phân rã công việc sau thành 5 việc con ngắn gọn tiếng Việt, mỗi dòng 1 việc, không đánh số:\n${target.title}")
                                    val lines = (aiText?.lines()?.map { it.replace(Regex("^[-*•\\d.)\\s]+"), "").trim() }?.filter { it.isNotBlank() }?.take(5))
                                        ?.ifEmpty { null }
                                        ?: listOf(
                                            "Xác định yêu cầu đầu ra cho \"${target.title}\"",
                                            "Chuẩn bị dữ liệu & tài liệu liên quan",
                                            "Triển khai thực hiện phần lõi",
                                            "Kiểm tra chất lượng & rà soát lỗi",
                                            "Bàn giao và cập nhật tiến độ"
                                        )
                                    val now = SyncEngine.nowIsoInstant()
                                    val subs = lines.mapIndexed { idx, s -> SubtaskItem("sub-ai-${System.currentTimeMillis()}-$idx", s, false) }
                                    onSaveWorkspace(workspace.copy(tasks = workspace.tasks.map { if (it.id == target.id) it.copy(subtasks = it.subtasks + subs, updatedAt = now) else it }))
                                    aiOutput = "✨ Đã thêm ${subs.size} việc con vào \"${target.title}\":\n" + lines.joinToString("\n") { "• $it" }
                                    onMessage("AI đã phân rã & lưu việc con!")
                                } catch (e: Exception) {
                                    onMessage("Lỗi AI: ${e.message}")
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "Đang xử lý..." else "✨ Phân rã & Chèn vào Task", maxLines = 1, softWrap = false) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. AI Tự động lên lịch ngày & Tóm tắt tuần", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val prioRank = mapOf("urgent" to 0, "high" to 1, "medium" to 2, "low" to 3)
                                val sorted = openTasks.sortedBy { prioRank[it.priority] ?: 2 }.take(6)
                                var cursor = 8 * 60 + 30
                                val updates = mutableMapOf<String, String>()
                                sorted.forEach { t ->
                                    if (cursor in (12 * 60)..(13 * 60 + 29)) cursor = 13 * 60 + 30
                                    if (cursor < 17 * 60 + 30) {
                                        updates[t.id] = String.format("%02d:%02d", cursor / 60, cursor % 60)
                                        cursor += t.estimatedMinutes.coerceAtLeast(20) + 10
                                    }
                                }
                                val now = SyncEngine.nowIsoInstant()
                                onSaveWorkspace(workspace.copy(tasks = workspace.tasks.map { t ->
                                    updates[t.id]?.let { tb -> t.copy(scheduledDate = today, timeBlockStart = tb, isInbox = false, updatedAt = now) } ?: t
                                }))
                                aiOutput = "🗓 AI đã tự xếp lịch ${updates.size} công việc hôm nay ($today)!"
                                onMessage("Đã áp dụng lịch trình AI!")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Xếp lịch ngày", maxLines = 1, softWrap = false) }
                        OutlinedButton(
                            onClick = {
                                val active = workspace.tasks.filter { !it.deleted }
                                val done = active.count { it.status == "done" }
                                val blocked = active.count { it.status == "blocked" }
                                val pct = if (active.isEmpty()) 0 else done * 100 / active.size
                                aiOutput = "📊 Tóm tắt tuần ($today):\n• Hoàn thành: $done/${active.size} ($pct%)\n• Việc đang vướng: $blocked\n• Khuyến nghị: Ưu tiên xử lý việc Khẩn cấp trước 11h sáng và chốt ngày đều đặn lúc 17:30."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Tóm tắt tuần", maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
        if (aiOutput.isNotBlank()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(12.dp)) {
                    Text(aiOutput, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// ============================================================================
// 4. TEAM COLLABORATION & WORKLOAD (MOBILE)
// ============================================================================
@Composable
fun TeamWorkloadMobileSection(
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    val members = workspace.teamMembers.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted && it.status != "done" }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Thêm thành viên nhóm", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Họ tên") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Google") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (name.isNotBlank() && email.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val m = TeamMember(id = "mem-${System.currentTimeMillis()}", name = name.trim(), email = email.trim().lowercase(), updatedAt = now)
                                onSaveWorkspace(workspace.copy(teamMembers = workspace.teamMembers + m))
                                name = ""
                                email = ""
                                onMessage("Đã thêm thành viên ${m.name}!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Thêm thành viên", maxLines = 1, softWrap = false) }
                }
            }
        }
        items(members, key = { it.id }) { m ->
            val assigned = activeTasks.filter { it.assigneeEmail == m.email }
            val totalMin = assigned.sumOf { it.estimatedMinutes }
            val overload = totalMin > 480
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.Bold)
                            Text("${m.email} • ${assigned.size} việc • ${formatMinutesVi(totalMin)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            val now = SyncEngine.nowIsoInstant()
                            onSaveWorkspace(workspace.copy(teamMembers = workspace.teamMembers.map { if (it.id == m.id) it.copy(deleted = true, updatedAt = now) else it }))
                        }) { Icon(Icons.Default.Delete, null, tint = BrandRed) }
                    }
                    LinearProgressIndicator(
                        progress = { (totalMin.toFloat() / 480f).coerceIn(0f, 1f) },
                        color = if (overload) BrandRed else BrandBlue,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

// ============================================================================
// 5. MIND MAP & WHITEBOARD (MOBILE)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindMapWhiteboardMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var ideaText by remember { mutableStateOf("") }
    val activeProjects = workspace.projects.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted }
    val nodes = workspace.whiteboardNodes.filter { !it.deleted }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bảng trắng ý tưởng (Whiteboard)", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = ideaText, onValueChange = { ideaText = it }, placeholder = { Text("Thêm nhánh ý tưởng...") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (ideaText.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val n = WhiteboardNode(id = "wb-${System.currentTimeMillis()}", label = ideaText.trim(), updatedAt = now)
                                onSaveWorkspace(workspace.copy(whiteboardNodes = workspace.whiteboardNodes + n))
                                ideaText = ""
                                onMessage("Đã thêm ý tưởng lên Bảng trắng!")
                            }
                        }) { Text("+", maxLines = 1) }
                    }
                    nodes.forEach { n ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("💡 ${n.label}", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (n.linkedTaskId == null) {
                                OutlinedButton(
                                    onClick = {
                                        val now = SyncEngine.nowIsoInstant()
                                        val t = TaskItem(id = "task-wb-${System.currentTimeMillis()}", projectId = activeProjects.firstOrNull()?.id ?: "personal", title = n.label, startDate = today, scheduledDate = today, createdAt = now, updatedAt = now)
                                        onSaveWorkspace(workspace.copy(
                                            tasks = listOf(t) + workspace.tasks,
                                            whiteboardNodes = workspace.whiteboardNodes.map { if (it.id == n.id) it.copy(linkedTaskId = t.id, updatedAt = now) else it }
                                        ))
                                        onMessage("Đã chuyển thành công việc mới!")
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text("→ Task", maxLines = 1, softWrap = false) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("🌳 Mind Map cây Dự án → Công việc", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(activeProjects, key = { it.id }) { p ->
            val pTasks = activeTasks.filter { it.projectId == p.id }.take(6)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(parseHexColor(p.color)))
                        Spacer(Modifier.width(8.dp))
                        Text("${p.name} (${pTasks.size})", fontWeight = FontWeight.Bold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pTasks.forEach { t ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    "${if (t.status == "done") "✅" else "○"} ${t.title.take(24)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
