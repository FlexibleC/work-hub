package com.workhub.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.DailyLog
import com.workhub.android.model.Project
import com.workhub.android.model.RescheduleEntry
import com.workhub.android.model.SubtaskItem
import com.workhub.android.model.TaskItem
import com.workhub.android.model.TimeEntry
import com.workhub.android.model.WorkspaceData
import com.workhub.android.notifications.DailyReminderScheduler
import com.workhub.android.sync.FirebaseCloudSyncManager
import com.workhub.android.sync.SyncEngine
import com.workhub.android.widget.WorkHubWidgetProvider
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PROJECT_COLOR_PALETTE = listOf(
    "#2563EB", "#10B981", "#F59E0B", "#EF4444", "#7C3AED", "#EC4899", "#0891B2", "#475569"
)

private fun statusLabel(status: String): String = when (status) {
    "todo" -> "Chưa làm"
    "in_progress" -> "Đang làm"
    "blocked" -> "Đang vướng"
    "done" -> "Hoàn thành"
    else -> status
}

private fun statusColor(status: String): Color = when (status) {
    "done" -> BrandEmerald
    "in_progress" -> BrandBlue
    "blocked" -> BrandRed
    else -> BrandSlate
}

private fun priorityLabel(priority: String): String = when (priority) {
    "urgent" -> "Khẩn cấp"
    "high" -> "Cao"
    "medium" -> "Trung bình"
    else -> "Thấp"
}

private fun priorityColor(priority: String): Color = when (priority) {
    "urgent" -> BrandRed
    "high" -> BrandAmber
    "medium" -> BrandBlue
    else -> BrandSlate
}

private fun projectStatusLabel(status: String): String = when (status) {
    "active" -> "Đang chạy"
    "on_hold" -> "Tạm dừng"
    "completed" -> "Hoàn thành"
    "archived" -> "Lưu trữ"
    else -> status
}

private fun recurrenceLabel(rec: String): String = when (rec) {
    "daily" -> "Hàng ngày"
    "weekly" -> "Hàng tuần"
    "monthly" -> "Hàng tháng"
    else -> "Không lặp"
}

private fun eisenhowerLabel(quad: String): String = when (quad) {
    "do_now" -> "1. Làm ngay"
    "schedule" -> "2. Lên lịch"
    "delegate" -> "3. Phối hợp"
    else -> "4. Để sau"
}

private fun nextRecurrenceIso(base: String, rec: String): String = when (rec) {
    "daily" -> SyncEngine.addDays(base, 1)
    "weekly" -> SyncEngine.addDays(base, 7)
    "monthly" -> SyncEngine.addDays(base, 30)
    else -> base
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkHubApp(
    repository: LocalRepository,
    cloudSyncManager: FirebaseCloudSyncManager,
    requestedTab: String,
    workspaceReloadTick: Int,
    cloudSignInTick: Int,
    externalSyncMessage: String?,
    onConsumeExternalMessage: () -> Unit,
    onExportWorkspaceToDrivePicker: () -> Unit,
    onImportWorkspaceFromDrivePicker: () -> Unit,
    onTestNotification: () -> Unit,
    onUpdateReminderSchedule: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val today = remember { SyncEngine.todayIsoDate() }

    var activeTab by remember { mutableStateOf(requestedTab) }
    var taskViewMode by remember { mutableStateOf("list") } // list | kanban | eisenhower | weekly
    var workspace by remember { mutableStateOf(repository.readWorkspace()) }
    var driveStatus by remember { mutableStateOf(cloudSyncManager.getStatus()) }
    var logDates by remember { mutableStateOf(repository.listDailyLogDates()) }

    // v3 features state
    var inboxInput by remember { mutableStateOf("") }
    var focusTask by remember { mutableStateOf<TaskItem?>(null) }
    var showWeeklyReport by remember { mutableStateOf(false) }
    var detailProject by remember { mutableStateOf<Project?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var taskStatusFilter by remember { mutableStateOf("all") }
    var selectedProjectFilter by remember { mutableStateOf("all") }
    var selectedTagFilter by remember { mutableStateOf("all") }

    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var isCreatingTask by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    var isCreatingProject by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<TaskItem?>(null) }

    var activeLogDate by remember { mutableStateOf(today) }
    var logDraft by remember {
        mutableStateOf(
            repository.readDailyLog(today) ?: DailyLog(
                date = today,
                updatedAt = SyncEngine.nowIsoInstant(),
                device = "android"
            )
        )
    }

    val isDarkTheme = workspace.settings.theme == "dark"

    LaunchedEffect(requestedTab) { activeTab = requestedTab }

    LaunchedEffect(workspaceReloadTick) {
        if (workspaceReloadTick > 0) {
            workspace = repository.readWorkspace()
            logDates = repository.listDailyLogDates()
            WorkHubWidgetProvider.refreshAll(context)
        }
    }

    LaunchedEffect(externalSyncMessage) {
        if (externalSyncMessage != null) {
            snackbarHostState.showSnackbar(externalSyncMessage)
            onConsumeExternalMessage()
        }
    }

    LaunchedEffect(activeLogDate) {
        logDraft = repository.readDailyLog(activeLogDate) ?: DailyLog(
            date = activeLogDate,
            updatedAt = SyncEngine.nowIsoInstant(),
            device = "android"
        )
    }

    fun triggerSync(silent: Boolean = false) {
        if (!driveStatus.connected && silent) return
        scope.launch {
            driveStatus = driveStatus.copy(syncing = true, error = null)
            val (merged, status) = cloudSyncManager.syncNow()
            workspace = merged
            driveStatus = status
            logDates = repository.listDailyLogDates()
            onUpdateReminderSchedule(merged.settings.dailyReviewTime, merged.settings.dailyReviewEnabled)
            DailyReminderScheduler.scheduleTaskReminders(context, merged.tasks)
            WorkHubWidgetProvider.refreshAll(context)
            logDraft = repository.readDailyLog(activeLogDate) ?: logDraft
            if (!silent || status.error != null) {
                snackbarHostState.showSnackbar(
                    status.error?.let { "Lỗi đồng bộ: $it" } ?: "Đã đồng bộ hai chiều với Google Cloud Firestore!"
                )
            }
        }
    }

    LaunchedEffect(cloudSignInTick) {
        if (cloudSignInTick > 0) {
            driveStatus = cloudSyncManager.getStatus()
            if (driveStatus.connected) {
                triggerSync(silent = true)
            }
        }
    }

    // Cloud-First: pull authoritative state on startup & poll every 15 seconds while active
    LaunchedEffect(driveStatus.connected) {
        if (driveStatus.connected) {
            triggerSync(silent = true)
            while (true) {
                kotlinx.coroutines.delay(15_000L)
                triggerSync(silent = true)
            }
        }
    }

    fun saveWorkspace(next: WorkspaceData) {
        val stamped = next.copy(updatedAt = SyncEngine.nowIsoInstant())
        workspace = stamped
        DailyReminderScheduler.scheduleTaskReminders(context, stamped.tasks)
        WorkHubWidgetProvider.refreshAll(context)
        scope.launch {
            val (_, status) = cloudSyncManager.saveWorkspaceCloudFirst(stamped)
            driveStatus = status
        }
    }

    fun updateTask(id: String, transform: (TaskItem) -> TaskItem) {
        val now = SyncEngine.nowIsoInstant()
        val old = workspace.tasks.find { it.id == id }
        val rawUpdated = old?.let {
            val next = transform(it)
            next.copy(
                completedAt = if (next.status == "done") next.completedAt ?: today else null,
                updatedAt = now
            )
        }
        val autoPair = if (rawUpdated != null) {
            applyAutomationRulesAndroid(old, rawUpdated, workspace.automations)
        } else null
        val updated = autoPair?.first
        val triggeredNames = autoPair?.second.orEmpty()
        var spawnedNext: TaskItem? = null

        if (old != null && updated != null && old.status != "done" && updated.status == "done" && old.recurrence != "none") {
            val nextDate = nextRecurrenceIso(old.scheduledDate ?: today, old.recurrence)
            spawnedNext = old.copy(
                id = "task-${System.currentTimeMillis()}-rec",
                status = "todo",
                progress = 0,
                actualMinutes = 0,
                scheduledDate = nextDate,
                dueDate = old.dueDate?.let { nextRecurrenceIso(it, old.recurrence) },
                reminderAt = null,
                subtasks = old.subtasks.map { it.copy(done = false) },
                rescheduleHistory = emptyList(),
                createdAt = now,
                updatedAt = now
            )
        }

        val mapped = workspace.tasks.map { if (it.id == id && updated != null) updated else it }
        saveWorkspace(workspace.copy(tasks = if (spawnedNext != null) listOf(spawnedNext) + mapped else mapped))
        if (spawnedNext != null) {
            scope.launch {
                snackbarHostState.showSnackbar("Đã hoàn thành & tự tạo kỳ lặp tiếp theo ngày ${spawnedNext.scheduledDate}!")
            }
        } else if (triggeredNames.isNotEmpty()) {
            scope.launch {
                snackbarHostState.showSnackbar("⚡ Automation: ${triggeredNames.joinToString(", ")}")
            }
        }
    }

    val activeProjects = workspace.projects.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted }
    val projectById = activeProjects.associateBy { it.id }
    val allTags = activeTasks.flatMap { it.tags }.distinct().sorted()
    val inboxCount = activeTasks.count { it.isInbox && it.status != "done" }
    val pendingReviewTasks = activeTasks.filter {
        it.status != "done" && !it.isInbox && (it.scheduledDate == null || it.scheduledDate <= today)
    }
    val todayLoadMin = activeTasks.filter { it.status != "done" && it.scheduledDate == today }.sumOf { it.estimatedMinutes }
    val dailyCapMin = workspace.settings.dailyCapacityMinutes.coerceAtLeast(60)
    val isOverloaded = todayLoadMin > dailyCapMin

    WorkHubTheme(darkTheme = isDarkTheme) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Text(
                            text = when (activeTab) {
                                "dashboard" -> "WorkHub v5 • Thống kê"
                                "tasks" -> "Công việc & Góc nhìn"
                                "projects" -> "Dự án & Milestones"
                                "clickup" -> "ClickUp • AI • Team • Cal"
                                "journal" -> "Chốt ngày & Nhật ký"
                                else -> "Thiết lập & Cloud"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = { activeTab = if (activeTab == "clickup") "tasks" else "clickup" }) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "ClickUp Hub (OKRs, Docs, Sprints, Tự động hóa)",
                                tint = if (activeTab == "clickup") BrandPurple else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeTab == "dashboard") {
                            IconButton(onClick = { showWeeklyReport = true }) {
                                Icon(Icons.Default.Description, contentDescription = "Báo cáo tuần")
                            }
                        }
                        IconButton(onClick = {
                            val nextTheme = if (isDarkTheme) "light" else "dark"
                            saveWorkspace(
                                workspace.copy(
                                    settings = workspace.settings.copy(
                                        theme = nextTheme,
                                        updatedAt = SyncEngine.nowIsoInstant()
                                    )
                                )
                            )
                        }) {
                            Icon(
                                if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Đổi giao diện Sáng/Tối"
                            )
                        }
                        IconButton(onClick = { triggerSync() }, enabled = !driveStatus.syncing) {
                            Icon(
                                Icons.Default.CloudSync,
                                contentDescription = "Đồng bộ Google Cloud",
                                tint = if (driveStatus.connected) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                if (activeTab == "tasks") {
                    FloatingActionButton(
                        onClick = { isCreatingTask = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Thêm công việc")
                    }
                } else if (activeTab == "projects") {
                    FloatingActionButton(
                        onClick = { isCreatingProject = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tạo dự án mới")
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(selected = activeTab == "dashboard", onClick = { activeTab = "dashboard" }, icon = { Icon(Icons.Default.BarChart, null) }, label = { NavLabel("Thống kê") })
                    NavigationBarItem(selected = activeTab == "tasks", onClick = { activeTab = "tasks" }, icon = { Icon(Icons.Default.CheckCircle, null) }, label = { NavLabel("Việc") })
                    NavigationBarItem(selected = activeTab == "projects", onClick = { activeTab = "projects" }, icon = { Icon(Icons.Default.Folder, null) }, label = { NavLabel("Dự án") })
                    NavigationBarItem(selected = activeTab == "journal", onClick = { activeTab = "journal" }, icon = { Icon(Icons.Default.Book, null) }, label = { NavLabel("Nhật ký") })
                    NavigationBarItem(selected = activeTab == "settings", onClick = { activeTab = "settings" }, icon = { Icon(Icons.Default.Settings, null) }, label = { NavLabel("Thiết lập") })
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (!driveStatus.connected) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { activeTab = "settings" }
                    ) {
                        Text(
                            "Chế độ Cloud-First: Chạm để đăng nhập Google Cloud & đồng bộ dữ liệu thời gian thực (hiện đang lưu tạm trên máy).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else if (driveStatus.pendingSync) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BrandRed.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Text(
                            "Offline: Có thay đổi tạm trên máy chưa đẩy lên Cloud. Hệ thống sẽ tự đẩy lại khi có mạng.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandRed,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                focusTask?.let { ft ->
                    PomodoroFocusBar(
                        task = ft,
                        defaultMinutes = workspace.settings.pomodoroMinutes.coerceAtLeast(5),
                        onCompleteSession = { taskId, logged ->
                            val now = SyncEngine.nowIsoInstant()
                            val entry = TimeEntry(
                                id = "te-pomo-${System.currentTimeMillis()}",
                                taskId = taskId,
                                date = today,
                                minutes = logged,
                                note = "Phiên tập trung Pomodoro",
                                createdAt = now
                            )
                            saveWorkspace(
                                workspace.copy(
                                    timeEntries = listOf(entry) + workspace.timeEntries,
                                    tasks = workspace.tasks.map {
                                        if (it.id == taskId) it.copy(
                                            actualMinutes = it.actualMinutes + logged,
                                            status = if (it.status == "todo") "in_progress" else it.status,
                                            updatedAt = now
                                        ) else it
                                    }
                                )
                            )
                            focusTask = null
                            scope.launch { snackbarHostState.showSnackbar("Đã ghi nhận ${logged}p vào Timesheet!") }
                        },
                        onClose = { focusTask = null }
                    )
                }

                // Quick Inbox + Daily Capacity bar on Tasks tab
                if (activeTab == "tasks") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = inboxInput,
                            onValueChange = { inboxInput = it },
                            placeholder = { Text("Ghi nhanh vào Inbox...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (inboxInput.isNotBlank()) {
                                    val now = SyncEngine.nowIsoInstant()
                                    val t = TaskItem(
                                        id = "task-${System.currentTimeMillis()}",
                                        projectId = "personal",
                                        title = inboxInput.trim(),
                                        isInbox = true,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                    saveWorkspace(workspace.copy(tasks = listOf(t) + workspace.tasks))
                                    inboxInput = ""
                                    scope.launch { snackbarHostState.showSnackbar("Đã lưu vào Inbox!") }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Text("+ Inbox", maxLines = 1, softWrap = false)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOverloaded) BrandRed.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Quỹ giờ hôm nay: ${formatMinutesVi(todayLoadMin)} / ${formatMinutesVi(dailyCapMin)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (isOverloaded) "Quá tải!" else "Còn ${formatMinutesVi(dailyCapMin - todayLoadMin)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverloaded) BrandRed else BrandEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (todayLoadMin.toFloat() / dailyCapMin.toFloat()).coerceIn(0f, 1f) },
                                color = if (isOverloaded) BrandRed else BrandBlue,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                when (activeTab) {
                    "dashboard" -> {
                        AnalyticsDashboardScreen(
                            today = today,
                            projects = activeProjects,
                            tasks = activeTasks,
                            dailyLogCount = logDates.size,
                            onOpenDailyReview = { activeTab = "journal" },
                            onAddTask = {
                                activeTab = "tasks"
                                isCreatingTask = true
                            },
                            onSyncNow = {
                                if (driveStatus.connected) triggerSync() else activeTab = "settings"
                            }
                        )
                    }

                    "clickup" -> {
                        ClickUpSuiteScreen(
                            today = today,
                            workspace = workspace,
                            onSaveWorkspace = { saveWorkspace(it) },
                            onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }

                    "tasks" -> {
                        // View mode switcher: List | Kanban | Table | Gantt | Calendar | Eisenhower | Weekly
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "list" to "Danh sách",
                                "kanban" to "Kanban",
                                "table" to "Bảng tính",
                                "gantt" to "Gantt",
                                "calendar" to "Lịch tháng",
                                "eisenhower" to "Ma trận 4 ô",
                                "weekly" to "Lịch tuần"
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = taskViewMode == mode,
                                    onClick = { taskViewMode = mode },
                                    label = { Text(label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        val filteredTasks = activeTasks.filter { t ->
                            val matchesQuery = searchQuery.isBlank() ||
                                t.title.contains(searchQuery, ignoreCase = true) ||
                                t.notes.contains(searchQuery, ignoreCase = true) ||
                                t.tags.any { it.contains(searchQuery, ignoreCase = true) }
                            val matchesProject = selectedProjectFilter == "all" || t.projectId == selectedProjectFilter
                            val matchesTag = selectedTagFilter == "all" || t.tags.contains(selectedTagFilter)
                            val matchesStatus = when (taskStatusFilter) {
                                "inbox" -> t.isInbox && t.status != "done"
                                "today" -> t.status != "done" && (!t.isInbox) && (t.scheduledDate == null || t.scheduledDate <= today)
                                "overdue" -> t.status != "done" && t.scheduledDate != null && t.scheduledDate < today
                                "blocked" -> t.status == "blocked"
                                "done" -> t.status == "done"
                                else -> true
                            }
                            matchesQuery && matchesProject && matchesTag && matchesStatus
                        }.sortedWith(compareBy<TaskItem> { it.status == "done" }.thenBy { it.scheduledDate ?: "9999-99-99" })

                        when (taskViewMode) {
                            "kanban" -> KanbanBoardMobile(
                                tasks = filteredTasks,
                                projectById = projectById,
                                onMoveStatus = { id, st -> updateTask(id) { it.copy(status = st, progress = if (st == "done") 100 else it.progress) } },
                                onEditTask = { editingTask = it },
                                onStartFocus = { focusTask = it }
                            )

                            "table" -> TableViewMobile(
                                tasks = filteredTasks,
                                allTasks = activeTasks,
                                projectById = projectById,
                                onEditTask = { editingTask = it }
                            )

                            "gantt" -> GanttTimelineMobile(
                                today = today,
                                tasks = filteredTasks,
                                allTasks = activeTasks,
                                projectById = projectById,
                                onEditTask = { editingTask = it }
                            )

                            "calendar" -> CalendarMonthMobile(
                                today = today,
                                tasks = filteredTasks,
                                projectById = projectById,
                                onEditTask = { editingTask = it }
                            )

                            "eisenhower" -> EisenhowerMatrixMobile(
                                tasks = filteredTasks,
                                projectById = projectById,
                                onEditTask = { editingTask = it },
                                onToggleDone = { t -> updateTask(t.id) { it.copy(status = "done", progress = 100) } }
                            )

                            "weekly" -> WeeklyPlannerMobile(
                                today = today,
                                tasks = filteredTasks,
                                projectById = projectById,
                                dailyCapacityMinutes = dailyCapMin,
                                onEditTask = { editingTask = it }
                            )

                            else -> {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Tìm việc, ghi chú, #tag...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Default.Search, null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    listOf(
                                        "all" to "Tất cả (${activeTasks.size})",
                                        "inbox" to "Inbox ($inboxCount)",
                                        "today" to "Hôm nay (${pendingReviewTasks.size})",
                                        "overdue" to "Quá hạn",
                                        "blocked" to "Vướng",
                                        "done" to "Xong"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = taskStatusFilter == key,
                                            onClick = { taskStatusFilter = key },
                                            label = { Text(label, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    FilterChip(selected = selectedProjectFilter == "all", onClick = { selectedProjectFilter = "all" }, label = { Text("Mọi dự án", maxLines = 1, softWrap = false) })
                                    activeProjects.forEach { proj ->
                                        FilterChip(
                                            selected = selectedProjectFilter == proj.id,
                                            onClick = { selectedProjectFilter = proj.id },
                                            leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(parseHexColor(proj.color))) },
                                            label = { Text(proj.name, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                    if (allTags.isNotEmpty()) {
                                        allTags.forEach { tg ->
                                            FilterChip(
                                                selected = selectedTagFilter == tg,
                                                onClick = { selectedTagFilter = if (selectedTagFilter == tg) "all" else tg },
                                                label = { Text(tg, maxLines = 1, softWrap = false) }
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                                    if (filteredTasks.isEmpty()) {
                                        item {
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                                                Text("Không có công việc nào khớp bộ lọc.", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    items(filteredTasks, key = { it.id }) { task ->
                                        EnhancedTaskCard(
                                            task = task,
                                            project = projectById[task.projectId],
                                            today = today,
                                            onToggleDone = { checked ->
                                                updateTask(task.id) {
                                                    it.copy(
                                                        status = if (checked) "done" else "in_progress",
                                                        progress = if (checked) 100 else it.progress.coerceAtMost(90)
                                                    )
                                                }
                                            },
                                            onProgressChange = { pct ->
                                                updateTask(task.id) {
                                                    it.copy(
                                                        progress = pct,
                                                        status = if (pct == 100) "done" else if (it.status == "done") "in_progress" else it.status
                                                    )
                                                }
                                            },
                                            onStartFocus = { focusTask = task },
                                            onEdit = { editingTask = task },
                                            onReschedule = { rescheduleTarget = task },
                                            onDelete = { updateTask(task.id) { it.copy(deleted = true) } }
                                        )
                                    }
                                    item { Spacer(Modifier.height(76.dp)) }
                                }
                            }
                        }
                    }

                    "projects" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                            items(activeProjects, key = { it.id }) { proj ->
                                val projTasks = activeTasks.filter { it.projectId == proj.id }
                                val done = projTasks.count { it.status == "done" }
                                val avgPct = if (projTasks.isEmpty()) 0 else projTasks.sumOf { it.progress } / projTasks.size
                                val accent = parseHexColor(proj.color)

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
                                            Spacer(Modifier.width(10.dp))
                                            Text(proj.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SmallBadge(if (proj.category == "personal") "Cá nhân" else "Dự án", accent)
                                            SmallBadge(projectStatusLabel(proj.status), BrandSlate)
                                            SmallBadge("$done/${projTasks.size} việc • $avgPct%", BrandBlue)
                                            SmallBadge("${proj.milestones.size} mốc • ${proj.meetingNotes.size} họp", BrandPurple)
                                        }
                                        if (proj.description.isNotBlank()) {
                                            Text(proj.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        }
                                        LinearProgressIndicator(
                                            progress = { avgPct / 100f },
                                            color = accent,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = { detailProject = proj },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Flag, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Mốc & Họp", maxLines = 1, softWrap = false)
                                            }
                                            TextButton(onClick = { editingProject = proj }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                                Text("Sửa", maxLines = 1, softWrap = false)
                                            }
                                            if (proj.id != "personal") {
                                                TextButton(
                                                    onClick = {
                                                        saveWorkspace(
                                                            workspace.copy(
                                                                projects = workspace.projects.map {
                                                                    if (it.id == proj.id) it.copy(deleted = true, updatedAt = SyncEngine.nowIsoInstant()) else it
                                                                }
                                                            )
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) { Text("Xóa", color = BrandRed, maxLines = 1, softWrap = false) }
                                            }
                                            TextButton(
                                                onClick = {
                                                    selectedProjectFilter = proj.id
                                                    taskStatusFilter = "all"
                                                    activeTab = "tasks"
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) { Text("Xem việc →", maxLines = 1, softWrap = false) }
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(76.dp)) }
                        }
                    }

                    "journal" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("1. Chốt việc hôm nay (${pendingReviewTasks.size} chưa xong)", fontWeight = FontWeight.Bold)
                                        OutlinedButton(
                                            onClick = {
                                                val doneToday = activeTasks.filter { it.status == "done" && it.updatedAt.startsWith(today) }
                                                val inProg = activeTasks.filter { it.status == "in_progress" || it.status == "blocked" }
                                                val tomorrow = SyncEngine.addDays(today, 1)
                                                val tmrTasks = activeTasks.filter { it.status != "done" && it.scheduledDate == tomorrow }
                                                activeLogDate = today
                                                logDraft = logDraft.copy(
                                                    date = today,
                                                    doneSection = doneToday.joinToString("\n") { "- [x] ${it.title} (${formatMinutesVi(it.actualMinutes)})" }.ifBlank { "- " },
                                                    statusSection = inProg.joinToString("\n") { "- [${statusLabel(it.status)} ${it.progress}%] ${it.title}" }.ifBlank { "- " },
                                                    planSection = tmrTasks.joinToString("\n") { "- [ ] ${it.title}" }.ifBlank { "- " }
                                                )
                                                scope.launch { snackbarHostState.showSnackbar("Đã tổng hợp tự động vào mẫu nhật ký!") }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Tổng hợp tự động từ việc hôm nay", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        if (pendingReviewTasks.isEmpty()) {
                                            Text("Tuyệt vời! Bạn đã xử lý xong toàn bộ việc hôm nay.", color = BrandEmerald)
                                        }
                                    }
                                }
                            }
                            items(pendingReviewTasks, key = { it.id }) { task ->
                                EnhancedTaskCard(
                                    task = task,
                                    project = projectById[task.projectId],
                                    today = today,
                                    onToggleDone = { checked ->
                                        updateTask(task.id) {
                                            it.copy(status = if (checked) "done" else "in_progress", progress = if (checked) 100 else it.progress.coerceAtMost(90))
                                        }
                                    },
                                    onProgressChange = { pct -> updateTask(task.id) { it.copy(progress = pct) } },
                                    onStartFocus = { focusTask = task },
                                    onEdit = { editingTask = task },
                                    onReschedule = { rescheduleTarget = task },
                                    onDelete = { updateTask(task.id) { it.copy(deleted = true) } }
                                )
                            }
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("2. Nhật ký công việc ($activeLogDate.md)", fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                            (listOf(today) + logDates).distinct().take(10).forEach { d ->
                                                FilterChip(selected = activeLogDate == d, onClick = { activeLogDate = d }, label = { Text(d, maxLines = 1, softWrap = false) })
                                            }
                                        }
                                        OutlinedTextField(value = logDraft.doneSection, onValueChange = { logDraft = logDraft.copy(doneSection = it) }, label = { Text("Nội dung đã thực hiện") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = logDraft.statusSection, onValueChange = { logDraft = logDraft.copy(statusSection = it) }, label = { Text("Thực trạng & Vướng mắc") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = logDraft.planSection, onValueChange = { logDraft = logDraft.copy(planSection = it) }, label = { Text("Kế hoạch & Lịch ngày mai") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val (saved, status) = cloudSyncManager.saveDailyLogCloudFirst(
                                                        logDraft.copy(date = activeLogDate, updatedAt = SyncEngine.nowIsoInstant(), device = "android")
                                                    )
                                                    logDraft = saved
                                                    driveStatus = status
                                                    logDates = repository.listDailyLogDates()
                                                    snackbarHostState.showSnackbar(
                                                        if (status.pendingSync) "Offline: Đã lưu nhật ký tạm $activeLogDate.md!"
                                                        else "Đã lưu nhật ký $activeLogDate.md lên Cloud!"
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Lưu nhật ký ($activeLogDate.md)", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }

                    else -> {
                        var reviewTimeInput by remember(workspace.settings.dailyReviewTime) { mutableStateOf(workspace.settings.dailyReviewTime) }
                        var capInput by remember(workspace.settings.dailyCapacityMinutes) { mutableStateOf(workspace.settings.dailyCapacityMinutes.toString()) }
                        var pomoInput by remember(workspace.settings.pomodoroMinutes) { mutableStateOf(workspace.settings.pomodoroMinutes.toString()) }

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Giao diện, Quỹ giờ & Thông báo", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Chế độ nền tối (Dark Mode)", modifier = Modifier.weight(1f))
                                            Switch(checked = isDarkTheme, onCheckedChange = { dark ->
                                                saveWorkspace(workspace.copy(settings = workspace.settings.copy(theme = if (dark) "dark" else "light", updatedAt = SyncEngine.nowIsoInstant())))
                                            })
                                        }
                                        HorizontalDivider()
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Bật nhắc chốt ngày cuối ngày", modifier = Modifier.weight(1f))
                                            Switch(checked = workspace.settings.dailyReviewEnabled, onCheckedChange = { enabled ->
                                                val updated = workspace.copy(settings = workspace.settings.copy(dailyReviewEnabled = enabled, updatedAt = SyncEngine.nowIsoInstant()))
                                                saveWorkspace(updated)
                                                onUpdateReminderSchedule(updated.settings.dailyReviewTime, enabled)
                                            })
                                        }
                                        OutlinedTextField(value = reviewTimeInput, onValueChange = { reviewTimeInput = it }, label = { Text("Giờ nhắc chốt ngày (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(value = capInput, onValueChange = { capInput = it }, label = { Text("Quỹ giờ/ngày (phút)") }, singleLine = true, modifier = Modifier.weight(1f))
                                            OutlinedTextField(value = pomoInput, onValueChange = { pomoInput = it }, label = { Text("Pomodoro (phút)") }, singleLine = true, modifier = Modifier.weight(1f))
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    val updated = workspace.copy(
                                                        settings = workspace.settings.copy(
                                                            dailyReviewTime = reviewTimeInput.trim(),
                                                            dailyCapacityMinutes = capInput.toIntOrNull()?.coerceIn(60, 960) ?: 480,
                                                            pomodoroMinutes = pomoInput.toIntOrNull()?.coerceIn(5, 90) ?: 25,
                                                            updatedAt = SyncEngine.nowIsoInstant()
                                                        )
                                                    )
                                                    saveWorkspace(updated)
                                                    onUpdateReminderSchedule(updated.settings.dailyReviewTime, updated.settings.dailyReviewEnabled)
                                                    scope.launch { snackbarHostState.showSnackbar("Đã lưu thiết lập!") }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Lưu thiết lập", maxLines = 1, softWrap = false) }
                                            OutlinedButton(
                                                onClick = onTestNotification,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Thử báo", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Đồng bộ Google Cloud (Miễn phí • 1 chạm)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text("Đồng bộ trực tiếp với Cloud Firestore (${FirebaseCloudSyncManager.DATABASE_ID}) giữa Android và Windows.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (driveStatus.connected) {
                                            Text("Đang kết nối: ${driveStatus.accountEmail ?: "Đã đăng nhập"}", color = BrandEmerald, fontWeight = FontWeight.SemiBold)
                                            driveStatus.lastSyncedAt?.let { Text("Đồng bộ gần nhất: $it", style = MaterialTheme.typography.labelSmall) }
                                        }
                                        driveStatus.error?.let { Text(it, color = BrandRed, style = MaterialTheme.typography.bodySmall) }

                                        if (!driveStatus.connected) {
                                            Button(onClick = { cloudSyncManager.launchBrowserSignIn() }, modifier = Modifier.fillMaxWidth()) {
                                                Text("Đăng nhập Google (Google Cloud)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        } else {
                                            Button(onClick = { triggerSync() }, enabled = !driveStatus.syncing, modifier = Modifier.fillMaxWidth()) {
                                                Text(if (driveStatus.syncing) "Đang đồng bộ..." else "Đồng bộ Google Cloud ngay")
                                            }
                                            OutlinedButton(onClick = { driveStatus = cloudSyncManager.signOut() }, modifier = Modifier.fillMaxWidth()) {
                                                Text("Đăng xuất Google Cloud")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Sao lưu tệp JSON & Báo cáo tuần", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        OutlinedButton(onClick = { showWeeklyReport = true }, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.Description, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Xem & Chia sẻ Báo cáo tuần (.md)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(onClick = onExportWorkspaceToDrivePicker, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Lưu sao lưu workspace.json", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(onClick = onImportWorkspaceFromDrivePicker, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Mở & Gộp tệp workspace.json", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        if (showWeeklyReport) {
            WeeklyReportDialog(
                today = today,
                projects = activeProjects,
                tasks = activeTasks,
                onDismiss = { showWeeklyReport = false },
                onCopied = { scope.launch { snackbarHostState.showSnackbar("Đã sao chép Báo cáo tuần!") } }
            )
        }

        detailProject?.let { dp ->
            ProjectDetailsDialog(
                project = dp,
                today = today,
                onSave = { updated ->
                    saveWorkspace(workspace.copy(projects = workspace.projects.map { if (it.id == updated.id) updated else it }))
                    detailProject = updated
                },
                onDismiss = { detailProject = null }
            )
        }

        if (isCreatingTask || editingTask != null) {
            TaskEditorDialog(
                initialTask = editingTask,
                projects = activeProjects,
                today = today,
                onDismiss = { isCreatingTask = false; editingTask = null },
                onSave = { savedTask ->
                    if (editingTask != null) {
                        updateTask(savedTask.id) { savedTask }
                    } else {
                        saveWorkspace(workspace.copy(tasks = listOf(savedTask) + workspace.tasks))
                    }
                    isCreatingTask = false
                    editingTask = null
                }
            )
        }

        if (isCreatingProject || editingProject != null) {
            ProjectEditorDialog(
                initialProject = editingProject,
                onDismiss = { isCreatingProject = false; editingProject = null },
                onSave = { savedProj ->
                    if (editingProject != null) {
                        saveWorkspace(workspace.copy(projects = workspace.projects.map { if (it.id == savedProj.id) savedProj else it }))
                    } else {
                        saveWorkspace(workspace.copy(projects = workspace.projects + savedProj))
                    }
                    isCreatingProject = false
                    editingProject = null
                }
            )
        }

        rescheduleTarget?.let { target ->
            var newDate by remember(target.id) { mutableStateOf(SyncEngine.addDays(today, 1)) }
            var reason by remember(target.id) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { rescheduleTarget = null },
                title = { Text("Lên lịch lại công việc") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(target.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 1) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text("Ngày mai", maxLines = 1, softWrap = false) }
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 3) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text("+3 ngày", maxLines = 1, softWrap = false) }
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 7) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text("+1 tuần", maxLines = 1, softWrap = false) }
                        }
                        OutlinedTextField(value = newDate, onValueChange = { newDate = it }, label = { Text("Ngày mới (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Lý do dời lịch") }, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val entry = RescheduleEntry(target.scheduledDate, newDate.trim(), reason.trim().ifEmpty { "Cập nhật lịch cuối ngày" }, SyncEngine.nowIsoInstant())
                        updateTask(target.id) { it.copy(scheduledDate = newDate.trim(), isInbox = false, rescheduleHistory = it.rescheduleHistory + entry) }
                        rescheduleTarget = null
                    }) { Text("Xác nhận") }
                },
                dismissButton = { TextButton(onClick = { rescheduleTarget = null }) { Text("Hủy") } }
            )
        }
    }
}

@Composable
private fun NavLabel(text: String) {
    Text(text = text, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun SmallBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
        Text(text = text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnhancedTaskCard(
    task: TaskItem,
    project: Project?,
    today: String,
    onToggleDone: (Boolean) -> Unit,
    onProgressChange: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isOverdue = task.status != "done" && task.scheduledDate != null && task.scheduledDate < today
    val projColor = parseHexColor(project?.color ?: "#10B981")

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable { onEdit() }
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(modifier = Modifier.width(5.dp).fillMaxHeight().background(if (isOverdue) BrandRed else projColor))
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.status == "done", onCheckedChange = onToggleDone)
                    Text(
                        text = task.title,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (task.status == "done") TextDecoration.LineThrough else null,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 8.dp)) {
                    if (task.isInbox) SmallBadge("Inbox", BrandPurple)
                    SmallBadge((project?.name ?: "Cá nhân") + (if (!task.listName.isNullOrBlank()) " / ${task.listName}" else ""), projColor)
                    SmallBadge(priorityLabel(task.priority), priorityColor(task.priority))
                    SmallBadge(statusLabel(task.status), statusColor(task.status))
                    if (task.storyPoints > 0) SmallBadge("⚡ ${task.storyPoints} pts", BrandPurple)
                    if (task.blockedBy.isNotEmpty()) SmallBadge("🔒 Phụ thuộc (${task.blockedBy.size})", BrandRed)
                    if (task.recurrence != "none") SmallBadge(recurrenceLabel(task.recurrence), BrandBlue)
                    task.tags.forEach { tg -> SmallBadge(tg, BrandBlue) }
                    if (task.subtasks.isNotEmpty()) SmallBadge("Checklist ${task.subtasks.count { it.done }}/${task.subtasks.size}", BrandPurple)
                }

                if (task.notes.isNotBlank()) {
                    Text(task.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                }

                if (task.links.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 8.dp)) {
                        task.links.forEach { url ->
                            Surface(
                                color = BrandBlueSoft,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                }
                            ) {
                                Text("🔗 ${url.removePrefix("https://").removePrefix("http://").take(26)}", color = BrandBlue, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                    }
                }

                Text(
                    text = "Lịch: ${task.scheduledDate ?: "Inbox"}" +
                        (if (!task.timeBlockStart.isNullOrBlank()) " • ${task.timeBlockStart}" else "") +
                        " • ${formatMinutesVi(task.actualMinutes)}/${formatMinutesVi(task.estimatedMinutes)}" +
                        (if (isOverdue) " (Quá lịch)" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Tiến độ ${task.progress}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    Slider(value = task.progress.toFloat(), onValueChange = { onProgressChange((it / 10f).roundToInt() * 10) }, valueRange = 0f..100f, modifier = Modifier.weight(1f).padding(start = 8.dp))
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    if (task.status != "done") {
                        TextButton(onClick = onStartFocus, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Icon(Icons.Default.PlayArrow, null, tint = BrandBlue, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Pomodoro", color = BrandBlue, maxLines = 1, softWrap = false)
                        }
                    }
                    TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Sửa", maxLines = 1, softWrap = false)
                    }
                    TextButton(onClick = onReschedule, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.CalendarMonth, null, tint = BrandAmber, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Dời", color = BrandAmber, maxLines = 1, softWrap = false)
                    }
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Delete, null, tint = BrandRed, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Xóa", color = BrandRed, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    initialTask: TaskItem?,
    projects: List<Project>,
    today: String,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var notes by remember { mutableStateOf(initialTask?.notes.orEmpty()) }
    var projectId by remember { mutableStateOf(initialTask?.projectId ?: projects.firstOrNull()?.id ?: "personal") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: "medium") }
    var status by remember { mutableStateOf(initialTask?.status ?: "todo") }
    var eisenhower by remember { mutableStateOf(initialTask?.eisenhower ?: "schedule") }
    var recurrence by remember { mutableStateOf(initialTask?.recurrence ?: "none") }
    var startDate by remember { mutableStateOf(initialTask?.startDate ?: today) }
    var scheduledDate by remember { mutableStateOf(initialTask?.scheduledDate ?: today) }
    var dueDate by remember { mutableStateOf(initialTask?.dueDate.orEmpty()) }
    var listName by remember { mutableStateOf(initialTask?.listName.orEmpty()) }
    var storyPoints by remember { mutableStateOf((initialTask?.storyPoints ?: 0).toString()) }
    var estimatedMin by remember { mutableStateOf((initialTask?.estimatedMinutes ?: 30).toString()) }
    var timeBlockStart by remember { mutableStateOf(initialTask?.timeBlockStart.orEmpty()) }
    var reminderAt by remember { mutableStateOf(initialTask?.reminderAt.orEmpty()) }
    var tagsText by remember { mutableStateOf(initialTask?.tags?.joinToString(", ").orEmpty()) }
    var linksText by remember { mutableStateOf(initialTask?.links?.joinToString("\n").orEmpty()) }
    var subtasks by remember { mutableStateOf(initialTask?.subtasks.orEmpty()) }
    var newSubtaskTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask == null) "Thêm công việc mới" else "Chi tiết & Sửa công việc") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên công việc") }, modifier = Modifier.fillMaxWidth())
                Text("Dự án / Nhóm việc", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    projects.forEach { p -> FilterChip(selected = projectId == p.id, onClick = { projectId = p.id }, label = { Text(p.name, maxLines = 1, softWrap = false) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = listName, onValueChange = { listName = it }, label = { Text("List / Nhóm") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = storyPoints, onValueChange = { storyPoints = it.filter { c -> c.isDigit() } }, label = { Text("Story Pts") }, singleLine = true, modifier = Modifier.width(96.dp))
                }
                Text("Ưu tiên", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("urgent", "high", "medium", "low").forEach { pr -> FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(priorityLabel(pr), maxLines = 1, softWrap = false) }) }
                }
                Text("Ma trận Eisenhower", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("do_now", "schedule", "delegate", "eliminate").forEach { q -> FilterChip(selected = eisenhower == q, onClick = { eisenhower = q }, label = { Text(eisenhowerLabel(q), maxLines = 1, softWrap = false) }) }
                }
                Text("Lặp lại định kỳ", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("none", "daily", "weekly", "monthly").forEach { r -> FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(recurrenceLabel(r), maxLines = 1, softWrap = false) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Bắt đầu") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = scheduledDate, onValueChange = { scheduledDate = it }, label = { Text("Ngày làm") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = estimatedMin, onValueChange = { estimatedMin = it }, label = { Text("Dự kiến (phút)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = timeBlockStart, onValueChange = { timeBlockStart = it }, label = { Text("Giờ (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = reminderAt, onValueChange = { reminderAt = it }, label = { Text("Nhắc việc (YYYY-MM-DDTHH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Hạn chót (tùy chọn)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tagsText, onValueChange = { tagsText = it }, label = { Text("Thẻ (#họp, #chờ-khách)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = linksText, onValueChange = { linksText = it }, label = { Text("Link tài liệu (mỗi dòng 1 link https://...)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Ghi chú") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                HorizontalDivider()
                Text("Checklist con (${subtasks.count { it.done }}/${subtasks.size})", style = MaterialTheme.typography.labelMedium)
                subtasks.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sub.done, onCheckedChange = { c -> subtasks = subtasks.map { if (it.id == sub.id) it.copy(done = c) else it } })
                        Text(sub.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { subtasks = subtasks.filterNot { it.id == sub.id } }) { Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = newSubtaskTitle, onValueChange = { newSubtaskTitle = it }, placeholder = { Text("Thêm mục checklist...", maxLines = 1) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (newSubtaskTitle.isNotBlank()) {
                            subtasks = subtasks + SubtaskItem("sub-${System.currentTimeMillis()}", newSubtaskTitle.trim(), false)
                            newSubtaskTitle = ""
                        }
                    }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("+") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    val now = SyncEngine.nowIsoInstant()
                    val parsedTags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.map { if (it.startsWith("#")) it else "#$it" }
                    val parsedLinks = linksText.lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }
                    val computedProgress = if (status == "done") 100
                    else if (subtasks.isNotEmpty()) (subtasks.count { it.done } * 100) / subtasks.size
                    else initialTask?.progress ?: 0
                    val result = (initialTask ?: TaskItem(id = "task-${System.currentTimeMillis()}", title = title.trim(), createdAt = now, updatedAt = now)).copy(
                        title = title.trim(),
                        notes = notes.trim(),
                        projectId = projectId,
                        listName = listName.trim().ifBlank { null },
                        priority = priority,
                        status = status,
                        eisenhower = eisenhower,
                        recurrence = recurrence,
                        isInbox = false,
                        progress = computedProgress,
                        estimatedMinutes = estimatedMin.toIntOrNull()?.coerceAtLeast(5) ?: 30,
                        storyPoints = storyPoints.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        timeBlockStart = timeBlockStart.trim().ifBlank { null },
                        reminderAt = reminderAt.trim().ifBlank { null },
                        startDate = startDate.trim().ifBlank { null },
                        scheduledDate = scheduledDate.trim().ifBlank { null },
                        dueDate = dueDate.trim().ifBlank { null },
                        tags = parsedTags,
                        links = parsedLinks,
                        subtasks = subtasks,
                        updatedAt = now
                    )
                    onSave(result)
                }
            }) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectEditorDialog(
    initialProject: Project?,
    onDismiss: () -> Unit,
    onSave: (Project) -> Unit
) {
    var name by remember { mutableStateOf(initialProject?.name.orEmpty()) }
    var desc by remember { mutableStateOf(initialProject?.description.orEmpty()) }
    var colorHex by remember { mutableStateOf(initialProject?.color ?: "#2563EB") }
    var category by remember { mutableStateOf(initialProject?.category ?: "project") }
    var status by remember { mutableStateOf(initialProject?.status ?: "active") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProject == null) "Tạo dự án mới" else "Sửa dự án") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên dự án") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả ngắn") }, modifier = Modifier.fillMaxWidth())
                Text("Phân loại", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == "project", onClick = { category = "project" }, label = { Text("Dự án", maxLines = 1, softWrap = false) })
                    FilterChip(selected = category == "personal", onClick = { category = "personal" }, label = { Text("Cá nhân", maxLines = 1, softWrap = false) })
                }
                Text("Trạng thái dự án", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("active", "on_hold", "completed", "archived").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(projectStatusLabel(st), maxLines = 1, softWrap = false) })
                    }
                }
                Text("Màu nhận diện", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PROJECT_COLOR_PALETTE.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(if (colorHex == hex) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    val now = SyncEngine.nowIsoInstant()
                    val proj = (initialProject ?: Project(id = "proj-${System.currentTimeMillis()}", name = name.trim(), updatedAt = now)).copy(
                        name = name.trim(),
                        description = desc.trim(),
                        color = colorHex,
                        category = category,
                        status = status,
                        updatedAt = now
                    )
                    onSave(proj)
                }
            }) { Text("Lưu dự án") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
