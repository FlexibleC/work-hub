package com.workhub.android.ui

import android.content.Intent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.workhub.android.model.MeetingNoteItem
import com.workhub.android.model.MilestoneItem
import com.workhub.android.model.Project
import com.workhub.android.model.TaskItem
import com.workhub.android.sync.SyncEngine
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit

fun formatMinutesVi(mins: Int): String {
    if (mins < 60) return "${mins}p"
    val h = mins / 60
    val m = mins % 60
    return if (m == 0) "${h}h" else "${h}h${m}p"
}

@Composable
fun PomodoroFocusBar(
    task: TaskItem,
    defaultMinutes: Int,
    onCompleteSession: (String, Int) -> Unit,
    onClose: () -> Unit
) {
    val totalSeconds = (defaultMinutes.coerceAtLeast(1)) * 60
    var remaining by remember(task.id) { mutableIntStateOf(totalSeconds) }
    var running by remember(task.id) { mutableStateOf(true) }

    LaunchedEffect(running, remaining) {
        if (running && remaining > 0) {
            delay(1000L)
            remaining -= 1
            if (remaining == 0) {
                running = false
                onCompleteSession(task.id, defaultMinutes)
            }
        }
    }

    val mins = remaining / 60
    val secs = remaining % 60
    val elapsedMins = ((totalSeconds - remaining) / 60).coerceAtLeast(1)

    Card(
        colors = CardDefaults.cardColors(containerColor = BrandBlue),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    task.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "%02d:%02d".format(mins, secs),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { running = !running },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (running) "Tạm dừng" else "Tiếp tục", color = Color.White, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { onCompleteSession(task.id, elapsedMins) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Stop, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chốt ${elapsedMins}p", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanbanBoardMobile(
    tasks: List<TaskItem>,
    projectById: Map<String, Project>,
    onMoveStatus: (String, String) -> Unit,
    onEditTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit
) {
    val columns = listOf(
        Triple("todo", "Chưa làm", BrandSlate),
        Triple("in_progress", "Đang làm", BrandBlue),
        Triple("blocked", "Đang vướng", BrandRed),
        Triple("done", "Hoàn thành", BrandEmerald)
    )
    var activeCol by remember { mutableStateOf("in_progress") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            columns.forEach { (key, label, _) ->
                val cnt = tasks.count { it.status == key }
                FilterChip(
                    selected = activeCol == key,
                    onClick = { activeCol = key },
                    label = { Text("$label ($cnt)", maxLines = 1, softWrap = false) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val colTasks = tasks.filter { it.status == activeCol }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            if (colTasks.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Text("Không có công việc trong cột này.", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(colTasks, key = { it.id }) { task ->
                val proj = projectById[task.projectId]
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onEditTask(task) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(task.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = parseHexColor(proj?.color ?: "#2563EB").copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    proj?.name ?: "Cá nhân",
                                    color = parseHexColor(proj?.color ?: "#2563EB"),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                "${formatMinutesVi(task.actualMinutes)}/${formatMinutesVi(task.estimatedMinutes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            columns.filter { it.first != task.status }.forEach { (k, lbl, _) ->
                                OutlinedButton(
                                    onClick = { onMoveStatus(task.id, k) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("→ $lbl", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                            }
                            if (task.status != "done") {
                                Button(
                                    onClick = { onStartFocus(task) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text("Pomodoro", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
fun EisenhowerMatrixMobile(
    tasks: List<TaskItem>,
    projectById: Map<String, Project>,
    onEditTask: (TaskItem) -> Unit,
    onToggleDone: (TaskItem) -> Unit
) {
    val quads = listOf(
        Triple("do_now", "1. Làm ngay (Quan trọng & Gấp)", BrandRed),
        Triple("schedule", "2. Lên lịch (Quan trọng)", BrandBlue),
        Triple("delegate", "3. Phối hợp / Ủy quyền (Gấp)", BrandAmber),
        Triple("eliminate", "4. Để sau", BrandSlate)
    )
    fun infer(t: TaskItem): String = t.eisenhower.ifBlank {
        when (t.priority) {
            "urgent" -> "do_now"
            "high" -> "schedule"
            "medium" -> "delegate"
            else -> "eliminate"
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        items(quads) { (key, title, color) ->
            val qTasks = tasks.filter { it.status != "done" && infer(it) == key }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(8.dp))
                        Text(title, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.weight(1f))
                        Text("${qTasks.size}", fontWeight = FontWeight.Bold, color = color)
                    }
                    if (qTasks.isEmpty()) {
                        Text("Trống", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        qTasks.forEach { t ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { onEditTask(t) }
                            ) {
                                Checkbox(checked = false, onCheckedChange = { onToggleDone(t) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${projectById[t.projectId]?.name ?: "Cá nhân"} • ${t.scheduledDate ?: "Chưa xếp"} • ${formatMinutesVi(t.estimatedMinutes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun WeeklyPlannerMobile(
    today: String,
    tasks: List<TaskItem>,
    projectById: Map<String, Project>,
    dailyCapacityMinutes: Int,
    onEditTask: (TaskItem) -> Unit
) {
    val days = remember(today) { (0L..6L).map { SyncEngine.addDays(today, it) } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        items(days) { dateStr ->
            val dayTasks = tasks.filter { it.scheduledDate == dateStr }
                .sortedBy { it.timeBlockStart ?: "99:99" }
            val loadMin = dayTasks.filter { it.status != "done" }.sumOf { it.estimatedMinutes }
            val overloaded = loadMin > dailyCapacityMinutes
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (dateStr == today) "Hôm nay ($dateStr)" else dateStr,
                            fontWeight = FontWeight.Bold,
                            color = if (dateStr == today) BrandBlue else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${formatMinutesVi(loadMin)} / ${formatMinutesVi(dailyCapacityMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overloaded) BrandRed else BrandEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (dayTasks.isEmpty()) {
                        Text("Chưa xếp việc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        dayTasks.forEach { t ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { onEditTask(t) }.padding(vertical = 3.dp)
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(parseHexColor(projectById[t.projectId]?.color ?: "#2563EB")))
                                Spacer(Modifier.width(8.dp))
                                if (!t.timeBlockStart.isNullOrBlank()) {
                                    Text(
                                        "${t.timeBlockStart} ",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    t.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (t.status == "done") TextDecoration.LineThrough else null,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    formatMinutesVi(t.estimatedMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun WeeklyReportDialog(
    today: String,
    projects: List<Project>,
    tasks: List<TaskItem>,
    onDismiss: () -> Unit,
    onCopied: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val weekStart = SyncEngine.addDays(today, -6)
    val doneTasks = tasks.filter { it.status == "done" }
    val totalEst = tasks.sumOf { it.estimatedMinutes }
    val totalAct = tasks.sumOf { it.actualMinutes }
    val totalResched = tasks.sumOf { it.rescheduleHistory.size }

    val report = buildString {
        appendLine("# Báo cáo Tổng kết tuần ($weekStart → $today)")
        appendLine()
        appendLine("## 1. Tổng quan")
        appendLine("- Tổng đầu việc: ${tasks.size}")
        appendLine("- Hoàn thành: ${doneTasks.size} (${if (tasks.isEmpty()) 0 else (doneTasks.size * 100) / tasks.size}%)")
        appendLine("- Thời gian thực tế / dự kiến: ${formatMinutesVi(totalAct)} / ${formatMinutesVi(totalEst)}")
        appendLine("- Số lượt dời lịch: $totalResched")
        appendLine()
        appendLine("## 2. Tiến độ từng dự án")
        projects.forEach { p ->
            val pt = tasks.filter { it.projectId == p.id }
            val pd = pt.count { it.status == "done" }
            val pAct = pt.sumOf { it.actualMinutes }
            appendLine("- ${p.name}: $pd/${pt.size} xong • Thực tế ${formatMinutesVi(pAct)}")
        }
        appendLine()
        appendLine("## 3. Đã hoàn thành")
        if (doneTasks.isEmpty()) appendLine("- (Chưa có)")
        else doneTasks.forEach { appendLine("- [x] ${it.title}") }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Báo cáo Tổng kết tuần") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(report, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(report))
                        onCopied()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo tuần WorkHub ($today)")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(send, "Chia sẻ báo cáo tuần"))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chia sẻ", maxLines = 1, softWrap = false)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
fun ProjectDetailsDialog(
    project: Project,
    today: String,
    onSave: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    var milestones by remember(project.id) { mutableStateOf(project.milestones) }
    var notes by remember(project.id) { mutableStateOf(project.meetingNotes) }
    var msTitle by remember { mutableStateOf("") }
    var msDate by remember { mutableStateOf(SyncEngine.addDays(today, 7)) }
    var mnTitle by remember { mutableStateOf("") }
    var mnContent by remember { mutableStateOf("") }

    fun saveNow(nextMs: List<MilestoneItem>, nextMn: List<MeetingNoteItem>) {
        milestones = nextMs
        notes = nextMn
        onSave(project.copy(milestones = nextMs, meetingNotes = nextMn, updatedAt = SyncEngine.nowIsoInstant()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${project.name} • Mốc & Họp", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Cột mốc dự án (${milestones.size})", fontWeight = FontWeight.Bold)
                milestones.forEach { m ->
                    val diff = runCatching {
                        ChronoUnit.DAYS.between(LocalDate.parse(today), LocalDate.parse(m.targetDate))
                    }.getOrDefault(0L)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = m.done,
                            onCheckedChange = { c ->
                                saveNow(milestones.map { if (it.id == m.id) it.copy(done = c) else it }, notes)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.bodySmall, textDecoration = if (m.done) TextDecoration.LineThrough else null)
                            Text("${m.targetDate} (${if (diff >= 0) "còn $diff ngày" else "trễ ${-diff} ngày"})", style = MaterialTheme.typography.labelSmall, color = BrandBlue)
                        }
                        IconButton(onClick = { saveNow(milestones.filterNot { it.id == m.id }, notes) }) {
                            Icon(Icons.Default.Delete, null, tint = BrandRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                OutlinedTextField(value = msTitle, onValueChange = { msTitle = it }, label = { Text("Tên cột mốc mới") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = msDate, onValueChange = { msDate = it }, label = { Text("Ngày mốc") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (msTitle.isNotBlank()) {
                                saveNow(milestones + MilestoneItem("ms-${System.currentTimeMillis()}", msTitle.trim(), msDate.trim(), false), notes)
                                msTitle = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text("+ Mốc") }
                }

                HorizontalDivider()
                Text("Biên bản họp & Ghi chú (${notes.size})", fontWeight = FontWeight.Bold)
                notes.forEach { n ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${n.date} • ${n.title}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = { saveNow(milestones, notes.filterNot { it.id == n.id }) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, null, tint = BrandRed, modifier = Modifier.size(15.dp))
                                }
                            }
                            if (n.content.isNotBlank()) {
                                Text(n.content, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                OutlinedTextField(value = mnTitle, onValueChange = { mnTitle = it }, label = { Text("Tiêu đề cuộc họp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mnContent, onValueChange = { mnContent = it }, label = { Text("Nội dung chốt") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        if (mnTitle.isNotBlank()) {
                            saveNow(milestones, listOf(MeetingNoteItem("mn-${System.currentTimeMillis()}", today, mnTitle.trim(), mnContent.trim())) + notes)
                            mnTitle = ""
                            mnContent = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ Lưu biên bản họp") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}
