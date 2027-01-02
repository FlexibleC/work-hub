package com.workhub.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workhub.android.model.AutomationRule
import com.workhub.android.model.CustomFieldDef
import com.workhub.android.model.DocPage
import com.workhub.android.model.Goal
import com.workhub.android.model.GoalTarget
import com.workhub.android.model.Project
import com.workhub.android.model.Space
import com.workhub.android.model.Sprint
import com.workhub.android.model.SubtaskItem
import com.workhub.android.model.TaskComment
import com.workhub.android.model.TaskItem
import com.workhub.android.model.TaskTemplate
import com.workhub.android.model.TimeEntry
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.SyncEngine
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

// ============================================================================
// 1. CLICKUP AUTOMATION ENGINE (ANDROID)
// ============================================================================
fun applyAutomationRulesAndroid(
    prevTask: TaskItem?,
    nextTask: TaskItem,
    rules: List<AutomationRule>
): Pair<TaskItem, List<String>> {
    if (rules.isEmpty()) return nextTask to emptyList()
    var task = nextTask
    val triggered = mutableListOf<String>()
    val now = SyncEngine.nowIsoInstant()

    for (rule in rules) {
        if (rule.deleted || !rule.enabled) continue
        val matched = when (rule.trigger) {
            "task_created" -> prevTask == null
            "status_changed" -> prevTask != null && prevTask.status != task.status && task.status == rule.triggerValue
            "priority_changed" -> prevTask != null && prevTask.priority != task.priority && task.priority == rule.triggerValue
            "all_subtasks_done" -> {
                val nowAll = task.subtasks.isNotEmpty() && task.subtasks.all { it.done }
                val prevAll = prevTask != null && prevTask.subtasks.isNotEmpty() && prevTask.subtasks.all { it.done }
                nowAll && !prevAll && task.status != "done"
            }
            else -> false
        }
        if (!matched) continue
        triggered.add(rule.name)
        when (rule.action) {
            "set_priority" -> if (rule.actionValue in listOf("low", "medium", "high", "urgent")) {
                task = task.copy(priority = rule.actionValue)
            }
            "set_status" -> if (rule.actionValue in listOf("todo", "in_progress", "blocked", "done")) {
                task = task.copy(
                    status = rule.actionValue,
                    progress = if (rule.actionValue == "done") 100 else task.progress
                )
            }
            "add_tag" -> if (rule.actionValue.isNotBlank()) {
                val tag = if (rule.actionValue.trim().startsWith("#")) rule.actionValue.trim() else "#${rule.actionValue.trim()}"
                if (tag !in task.tags) task = task.copy(tags = task.tags + tag)
            }
            "add_comment" -> if (rule.actionValue.isNotBlank()) {
                task = task.copy(
                    comments = task.comments + TaskComment(
                        id = "cmt-auto-${System.currentTimeMillis()}",
                        text = "[Automation] ${rule.actionValue.trim()}",
                        author = "Hệ thống",
                        createdAt = now,
                        isSystem = true
                    )
                )
            }
        }
    }
    return task to triggered
}

// ============================================================================
// 2. TABLE VIEW (MOBILE SPREADSHEET)
// ============================================================================
@Composable
fun TableViewMobile(
    tasks: List<TaskItem>,
    allTasks: List<TaskItem>,
    projectById: Map<String, Project>,
    onEditTask: (TaskItem) -> Unit
) {
    val taskById = remember(allTasks) { allTasks.associateBy { it.id } }
    val scrollH = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.horizontalScroll(scrollH).padding(10.dp)) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Công việc", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(190.dp), maxLines = 1)
                    Text("Dự án", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(110.dp), maxLines = 1)
                    Text("Trạng thái", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(86.dp), maxLines = 1)
                    Text("Hạn chót", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(86.dp), maxLines = 1)
                    Text("Pts", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(38.dp), maxLines = 1)
                    Text("Phụ thuộc", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(80.dp), maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxSize()) {
                    if (tasks.isEmpty()) {
                        item {
                            Text("Không có công việc nào.", modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(tasks, key = { it.id }) { t ->
                        val proj = projectById[t.projectId]
                        val openBlockers = t.blockedBy.count { bid ->
                            val bt = taskById[bid]
                            bt != null && !bt.deleted && bt.status != "done"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clickable { onEditTask(t) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                t.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = if (t.status == "done") TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(190.dp)
                            )
                            Text(
                                proj?.name ?: "Cá nhân",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                when (t.status) {
                                    "done" -> "Xong"
                                    "in_progress" -> "Đang làm"
                                    "blocked" -> "Vướng"
                                    else -> "Chưa làm"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when (t.status) {
                                    "done" -> BrandEmerald
                                    "blocked" -> BrandRed
                                    "in_progress" -> BrandBlue
                                    else -> BrandSlate
                                },
                                maxLines = 1,
                                modifier = Modifier.width(86.dp)
                            )
                            Text(
                                t.dueDate ?: t.scheduledDate ?: "—",
                                fontSize = 12.sp,
                                maxLines = 1,
                                modifier = Modifier.width(86.dp)
                            )
                            Text(
                                "${t.storyPoints}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.width(38.dp)
                            )
                            Text(
                                if (openBlockers > 0) "🔒 $openBlockers" else "—",
                                fontSize = 12.sp,
                                color = if (openBlockers > 0) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.width(80.dp)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. GANTT / TIMELINE VIEW (MOBILE)
// ============================================================================
@Composable
fun GanttTimelineMobile(
    today: String,
    tasks: List<TaskItem>,
    allTasks: List<TaskItem>,
    projectById: Map<String, Project>,
    onEditTask: (TaskItem) -> Unit
) {
    val taskById = remember(allTasks) { allTasks.associateBy { it.id } }
    val scheduled = remember(tasks) {
        tasks.filter { it.startDate != null || it.scheduledDate != null || it.dueDate != null }
            .sortedBy { it.startDate ?: it.scheduledDate ?: it.dueDate ?: "9999-99-99" }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        if (scheduled.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Chưa có công việc nào được gán ngày bắt đầu hoặc hạn chót để hiển thị trên biểu đồ Gantt.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(scheduled, key = { it.id }) { t ->
            val proj = projectById[t.projectId]
            val start = t.startDate ?: t.scheduledDate ?: t.dueDate ?: today
            val end = t.dueDate ?: t.scheduledDate ?: start
            val isBlocked = t.blockedBy.any { bid ->
                val bt = taskById[bid]
                bt != null && !bt.deleted && bt.status != "done"
            }
            val barColor = when {
                t.status == "done" -> BrandEmerald
                isBlocked || t.status == "blocked" -> BrandRed
                else -> parseHexColor(proj?.color ?: "#2563EB")
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().clickable { onEditTask(t) }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${if (isBlocked) "🔒 " else ""}${t.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${t.progress}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                    Text(
                        "📅 $start → $end  •  ${proj?.name ?: "Cá nhân"}${if (t.storyPoints > 0) " • ${t.storyPoints} pts" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LinearProgressIndicator(
                        progress = { (t.progress / 100f).coerceIn(0.05f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

// ============================================================================
// 4. CALENDAR MONTH VIEW (MOBILE)
// ============================================================================
@Composable
fun CalendarMonthMobile(
    today: String,
    tasks: List<TaskItem>,
    projectById: Map<String, Project>,
    onEditTask: (TaskItem) -> Unit
) {
    var monthOffset by remember { mutableStateOf(0L) }
    val baseYm = remember(today, monthOffset) {
        val dt = runCatching { LocalDate.parse(today) }.getOrDefault(LocalDate.now())
        YearMonth.of(dt.year, dt.monthValue).plusMonths(monthOffset)
    }
    var selectedDate by remember(today) { mutableStateOf(today) }

    val daysInMonth = baseYm.lengthOfMonth()
    val firstWeekday = baseYm.atDay(1).dayOfWeek.value - 1 // Mon=0..Sun=6
    val dayTasks = tasks.filter { it.dueDate == selectedDate || it.scheduledDate == selectedDate }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { monthOffset -= 1 }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("←", maxLines = 1)
                        }
                        Text(
                            "Tháng ${baseYm.monthValue}/${baseYm.year}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { monthOffset += 1 }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("→", maxLines = 1)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { d ->
                            Text(
                                d,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    val totalCells = firstWeekday + daysInMonth
                    val rows = (totalCells + 6) / 7
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - firstWeekday + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(Modifier.weight(1f).height(40.dp))
                                } else {
                                    val iso = baseYm.atDay(dayNum).toString()
                                    val count = tasks.count { it.dueDate == iso || it.scheduledDate == iso }
                                    val isSel = iso == selectedDate
                                    val isToday = iso == today
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isSel -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { selectedDate = iso }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                "$dayNum",
                                                fontSize = 12.sp,
                                                fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (count > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSel) MaterialTheme.colorScheme.onPrimary else BrandBlue)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Công việc ngày $selectedDate (${dayTasks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        if (dayTasks.isEmpty()) {
            item {
                Text("Không có việc nào trong ngày này.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(dayTasks, key = { it.id }) { t ->
            val proj = projectById[t.projectId]
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().clickable { onEditTask(t) }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(parseHexColor(proj?.color ?: "#2563EB")))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${proj?.name ?: "Cá nhân"} • ${t.progress}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. CLICKUP SUITE SCREEN (OKRs, DOCS, SPRINTS, AUTOMATIONS, TEMPLATES, SPACES, TIMESHEET)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClickUpSuiteScreen(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var section by remember { mutableStateOf("goals") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp)
        ) {
            listOf(
                "ai" to "🤖 Trợ lý AI",
                "gcal" to "📅 Google Cal",
                "team" to "👥 Đội nhóm",
                "mindmap" to "🌳 Mind Map",
                "goals" to "🎯 OKRs",
                "docs" to "📄 Docs",
                "sprints" to "⚡ Sprints",
                "auto" to "⚙️ Tự động",
                "templates" to "📋 Mẫu",
                "spaces" to "🗂 Spaces/Trường",
                "timesheet" to "⏱ Chấm công"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = section == key,
                    onClick = { section = key },
                    label = { Text(label, maxLines = 1, softWrap = false) }
                )
            }
        }

        when (section) {
            "ai" -> AiAssistantMobileSection(today, workspace, onSaveWorkspace, onMessage)
            "gcal" -> GoogleCalendarMobileSection(today, workspace, onSaveWorkspace, onMessage)
            "team" -> TeamWorkloadMobileSection(workspace, onSaveWorkspace, onMessage)
            "mindmap" -> MindMapWhiteboardMobileSection(today, workspace, onSaveWorkspace, onMessage)
            "goals" -> GoalsMobileSection(workspace, onSaveWorkspace, onMessage)
            "docs" -> DocsMobileSection(workspace, onSaveWorkspace, onMessage)
            "sprints" -> SprintsMobileSection(today, workspace, onSaveWorkspace, onMessage)
            "auto" -> AutomationsMobileSection(workspace, onSaveWorkspace, onMessage)
            "templates" -> TemplatesMobileSection(today, workspace, onSaveWorkspace, onMessage)
            "spaces" -> SpacesAndFieldsMobileSection(workspace, onSaveWorkspace, onMessage)
            "timesheet" -> TimesheetMobileSection(today, workspace, onSaveWorkspace, onMessage)
        }
    }
}

@Composable
private fun GoalsMobileSection(
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    val activeGoals = workspace.goals.filter { !it.deleted }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tạo Mục tiêu OKR mới", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên mục tiêu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Hạn (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val g = Goal(
                                    id = "goal-${System.currentTimeMillis()}",
                                    title = title.trim(),
                                    dueDate = due.trim().ifBlank { null },
                                    targets = listOf(GoalTarget(id = "kr-${System.currentTimeMillis()}", title = "Tiến độ chung", currentValue = 0.0, targetValue = 100.0, unit = "%")),
                                    updatedAt = now
                                )
                                onSaveWorkspace(workspace.copy(goals = listOf(g) + workspace.goals))
                                title = ""
                                due = ""
                                onMessage("Đã tạo Mục tiêu OKR!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Thêm Mục tiêu", maxLines = 1, softWrap = false) }
                }
            }
        }
        items(activeGoals, key = { it.id }) { g ->
            val avgPct = if (g.targets.isEmpty()) 0 else g.targets.map { tg ->
                if (tg.type == "boolean") (if (tg.currentValue >= 1.0) 100 else 0)
                else ((tg.currentValue / tg.targetValue.coerceAtLeast(1.0)) * 100).roundToInt().coerceIn(0, 100)
            }.average().roundToInt()
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("$avgPct%", fontWeight = FontWeight.Bold, color = BrandBlue)
                        IconButton(onClick = {
                            val now = SyncEngine.nowIsoInstant()
                            onSaveWorkspace(workspace.copy(goals = workspace.goals.map { if (it.id == g.id) it.copy(deleted = true, updatedAt = now) else it }))
                        }) { Icon(Icons.Default.Delete, null, tint = BrandRed) }
                    }
                    LinearProgressIndicator(progress = { avgPct / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)))
                    g.targets.forEach { tg ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${tg.title}: ${tg.currentValue.toInt()}/${tg.targetValue.toInt()} ${tg.unit}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            OutlinedButton(
                                onClick = {
                                    val now = SyncEngine.nowIsoInstant()
                                    val nextVal = (tg.currentValue + (tg.targetValue * 0.1).coerceAtLeast(1.0)).coerceAtMost(tg.targetValue)
                                    onSaveWorkspace(workspace.copy(goals = workspace.goals.map { item ->
                                        if (item.id != g.id) item else item.copy(
                                            targets = item.targets.map { if (it.id == tg.id) it.copy(currentValue = nextVal) else it },
                                            updatedAt = now
                                        )
                                    }))
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("+10%", maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocsMobileSection(
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val activeDocs = workspace.docs.filter { !it.deleted }.sortedByDescending { it.updatedAt }
    var editingDoc by remember { mutableStateOf<DocPage?>(null) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    if (editingDoc != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tiêu đề tài liệu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Nội dung Markdown") }, minLines = 10, modifier = Modifier.fillMaxWidth().weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { editingDoc = null }, modifier = Modifier.weight(1f)) { Text("Đóng", maxLines = 1) }
                Button(
                    onClick = {
                        val now = SyncEngine.nowIsoInstant()
                        val d = editingDoc!!
                        val exists = workspace.docs.any { it.id == d.id }
                        val nextDocs = if (exists) {
                            workspace.docs.map { if (it.id == d.id) it.copy(title = title.trim().ifBlank { "Tài liệu" }, content = content, updatedAt = now) else it }
                        } else {
                            listOf(d.copy(title = title.trim().ifBlank { "Tài liệu" }, content = content, updatedAt = now)) + workspace.docs
                        }
                        onSaveWorkspace(workspace.copy(docs = nextDocs))
                        editingDoc = null
                        onMessage("Đã lưu tài liệu Wiki!")
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Lưu", maxLines = 1) }
            }
        }
        return
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Button(
                onClick = {
                    val now = SyncEngine.nowIsoInstant()
                    val fresh = DocPage(id = "doc-${System.currentTimeMillis()}", title = "Tài liệu SOP mới", content = "# Tiêu đề\n\n- Nội dung:", updatedAt = now)
                    editingDoc = fresh
                    title = fresh.title
                    content = fresh.content
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("Tạo tài liệu Wiki mới", maxLines = 1, softWrap = false)
            }
        }
        items(activeDocs, key = { it.id }) { d ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().clickable {
                    editingDoc = d
                    title = d.title
                    content = d.content
                }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (d.pinned) "📌 " else ""}${d.title}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(d.content.take(80).replace("\n", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        val now = SyncEngine.nowIsoInstant()
                        onSaveWorkspace(workspace.copy(docs = workspace.docs.map { if (it.id == d.id) it.copy(deleted = true, updatedAt = now) else it }))
                    }) { Icon(Icons.Default.Delete, null, tint = BrandRed) }
                }
            }
        }
    }
}

@Composable
private fun SprintsMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf(SyncEngine.addDays(today, 14)) }
    val activeSprints = workspace.sprints.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tạo Sprint mới", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên Sprint") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("Ngày kết thúc (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val sp = Sprint(id = "sprint-${System.currentTimeMillis()}", name = name.trim(), startDate = today, endDate = endDate.trim().ifBlank { today }, status = "active", updatedAt = now)
                                onSaveWorkspace(workspace.copy(sprints = listOf(sp) + workspace.sprints))
                                name = ""
                                onMessage("Đã tạo Sprint mới!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Tạo Sprint", maxLines = 1, softWrap = false) }
                }
            }
        }
        items(activeSprints, key = { it.id }) { sp ->
            val spTasks = activeTasks.filter { it.sprintId == sp.id }
            val totalPts = spTasks.sumOf { it.storyPoints }
            val donePts = spTasks.filter { it.status == "done" }.sumOf { it.storyPoints }
            val pct = if (totalPts > 0) (donePts * 100 / totalPts) else if (spTasks.isNotEmpty()) (spTasks.count { it.status == "done" } * 100 / spTasks.size) else 0
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(sp.name, fontWeight = FontWeight.Bold)
                        Text("⚡ $donePts/$totalPts pts ($pct%)", color = BrandBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Text("${sp.startDate} → ${sp.endDate} • ${spTasks.size} công việc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)))
                    SprintBurndownChartMobile(sprint = sp, tasks = activeTasks)
                }
            }
        }
    }
}

@Composable
private fun AutomationsMobileSection(
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val activeRules = workspace.automations.filter { !it.deleted }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(activeRules, key = { it.id }) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("IF ${r.trigger}=${r.triggerValue} → ${r.action}(${r.actionValue})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = r.enabled,
                        onCheckedChange = { checked ->
                            val now = SyncEngine.nowIsoInstant()
                            onSaveWorkspace(workspace.copy(automations = workspace.automations.map { if (it.id == r.id) it.copy(enabled = checked, updatedAt = now) else it }))
                            onMessage(if (checked) "Đã bật Automation" else "Đã tắt Automation")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplatesMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val activeTemplates = workspace.templates.filter { !it.deleted }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(activeTemplates, key = { it.id }) { tpl ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tpl.name, fontWeight = FontWeight.Bold)
                        Text("${tpl.defaultTitle} • ${tpl.defaultSubtasks.size} việc con", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            val now = SyncEngine.nowIsoInstant()
                            val task = TaskItem(
                                id = "task-${System.currentTimeMillis()}",
                                projectId = workspace.projects.firstOrNull { !it.deleted }?.id ?: "personal",
                                title = tpl.defaultTitle,
                                notes = tpl.defaultNotes,
                                priority = tpl.defaultPriority,
                                startDate = today,
                                scheduledDate = today,
                                estimatedMinutes = tpl.defaultEstimatedMinutes,
                                storyPoints = tpl.defaultStoryPoints,
                                tags = tpl.defaultTags,
                                subtasks = tpl.defaultSubtasks.mapIndexed { idx, s -> SubtaskItem("sub-${System.currentTimeMillis()}-$idx", s, false) },
                                createdAt = now,
                                updatedAt = now
                            )
                            onSaveWorkspace(workspace.copy(tasks = listOf(task) + workspace.tasks))
                            onMessage("Đã tạo việc từ mẫu \"${tpl.name}\"!")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("Dùng mẫu", maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

@Composable
private fun SpacesAndFieldsMobileSection(
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    var spaceName by remember { mutableStateOf("") }
    var fieldName by remember { mutableStateOf("") }
    val activeSpaces = workspace.spaces.filter { !it.deleted }
    val activeFields = workspace.customFields.filter { !it.deleted }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Không gian làm việc (Spaces: ${activeSpaces.size})", fontWeight = FontWeight.Bold)
                    activeSpaces.forEach { s ->
                        Text("${s.icon} ${s.name}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = spaceName, onValueChange = { spaceName = it }, placeholder = { Text("Thêm Space...") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (spaceName.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val sp = Space(id = "space-${System.currentTimeMillis()}", name = spaceName.trim(), updatedAt = now)
                                onSaveWorkspace(workspace.copy(spaces = workspace.spaces + sp))
                                spaceName = ""
                                onMessage("Đã tạo Space mới!")
                            }
                        }) { Text("+", maxLines = 1) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trường tùy chỉnh (Custom Fields: ${activeFields.size})", fontWeight = FontWeight.Bold)
                    activeFields.forEach { f ->
                        Text("• ${f.name} (${f.type})", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = fieldName, onValueChange = { fieldName = it }, placeholder = { Text("Thêm trường tùy chỉnh...") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (fieldName.isNotBlank()) {
                                val now = SyncEngine.nowIsoInstant()
                                val cf = CustomFieldDef(id = "cf-${System.currentTimeMillis()}", name = fieldName.trim(), type = "text", updatedAt = now)
                                onSaveWorkspace(workspace.copy(customFields = workspace.customFields + cf))
                                fieldName = ""
                                onMessage("Đã thêm Trường tùy chỉnh!")
                            }
                        }) { Text("+", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimesheetMobileSection(
    today: String,
    workspace: WorkspaceData,
    onSaveWorkspace: (WorkspaceData) -> Unit,
    onMessage: (String) -> Unit
) {
    val activeTasks = workspace.tasks.filter { !it.deleted }
    var selectedTaskId by remember(activeTasks) { mutableStateOf(activeTasks.firstOrNull()?.id ?: "") }
    var minutesText by remember { mutableStateOf("30") }
    var note by remember { mutableStateOf("") }
    val totalMin = workspace.timeEntries.sumOf { it.minutes }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chấm công nhanh (Tổng: ${formatMinutesVi(totalMin)})", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        activeTasks.take(10).forEach { t ->
                            FilterChip(
                                selected = selectedTaskId == t.id,
                                onClick = { selectedTaskId = t.id },
                                label = { Text(t.title.take(18), maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minutesText, onValueChange = { minutesText = it.filter { c -> c.isDigit() } }, label = { Text("Phút") }, singleLine = true, modifier = Modifier.width(90.dp))
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Ghi chú") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            val min = minutesText.toIntOrNull() ?: 0
                            if (selectedTaskId.isNotBlank() && min > 0) {
                                val now = SyncEngine.nowIsoInstant()
                                val entry = TimeEntry(id = "te-${System.currentTimeMillis()}", taskId = selectedTaskId, date = today, minutes = min, note = note.trim(), createdAt = now)
                                onSaveWorkspace(workspace.copy(
                                    timeEntries = listOf(entry) + workspace.timeEntries,
                                    tasks = workspace.tasks.map { if (it.id == selectedTaskId) it.copy(actualMinutes = it.actualMinutes + min, updatedAt = now) else it }
                                ))
                                note = ""
                                onMessage("Đã ghi nhận ${min} phút!")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Ghi nhận thời gian", maxLines = 1, softWrap = false) }
                }
            }
        }
        items(workspace.timeEntries, key = { it.id }) { te ->
            val tName = activeTasks.find { it.id == te.taskId }?.title ?: te.taskId
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(10.dp)) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${te.date}${if (te.note.isNotBlank()) " • ${te.note}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatMinutesVi(te.minutes), fontWeight = FontWeight.Bold, color = BrandBlue)
                }
            }
        }
    }
}
