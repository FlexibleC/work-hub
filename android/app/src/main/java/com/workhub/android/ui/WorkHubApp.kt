package com.workhub.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.DailyLog
import com.workhub.android.model.OAuthConfig
import com.workhub.android.model.Project
import com.workhub.android.model.RescheduleEntry
import com.workhub.android.model.SubtaskItem
import com.workhub.android.model.TaskItem
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.GoogleDriveSyncManager
import com.workhub.android.sync.SyncEngine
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkHubApp(
    repository: LocalRepository,
    driveSyncManager: GoogleDriveSyncManager,
    requestedTab: String,
    workspaceReloadTick: Int,
    externalSyncMessage: String?,
    onConsumeExternalMessage: () -> Unit,
    onExportWorkspaceToDrivePicker: () -> Unit,
    onImportWorkspaceFromDrivePicker: () -> Unit,
    onTestNotification: () -> Unit,
    onUpdateReminderSchedule: (String, Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val today = remember { SyncEngine.todayIsoDate() }

    var activeTab by remember { mutableStateOf(requestedTab) }
    var workspace by remember { mutableStateOf(repository.readWorkspace()) }
    var driveStatus by remember { mutableStateOf(driveSyncManager.getCurrentStatus()) }
    var logDates by remember { mutableStateOf(repository.listDailyLogDates()) }

    // Search & Filters on Tasks tab
    var searchQuery by remember { mutableStateOf("") }
    var taskStatusFilter by remember { mutableStateOf("all") } // all | today | overdue | blocked | done
    var selectedProjectFilter by remember { mutableStateOf("all") }

    // Dialogs
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var isCreatingTask by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    var isCreatingProject by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<TaskItem?>(null) }

    // Daily log state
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

    // OAuth form state
    val initialOAuth = remember { repository.readOAuthConfig() }
    var clientIdInput by remember { mutableStateOf(initialOAuth?.clientId.orEmpty()) }
    var clientSecretInput by remember { mutableStateOf(initialOAuth?.clientSecret.orEmpty()) }
    var authBusy by remember { mutableStateOf(false) }

    val isDarkTheme = workspace.settings.theme == "dark"

    LaunchedEffect(requestedTab) { activeTab = requestedTab }

    LaunchedEffect(workspaceReloadTick) {
        if (workspaceReloadTick > 0) {
            workspace = repository.readWorkspace()
            logDates = repository.listDailyLogDates()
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

    fun saveWorkspace(next: WorkspaceData) {
        val stamped = next.copy(updatedAt = SyncEngine.nowIsoInstant())
        workspace = repository.writeWorkspace(stamped)
    }

    fun updateTask(id: String, transform: (TaskItem) -> TaskItem) {
        val now = SyncEngine.nowIsoInstant()
        saveWorkspace(
            workspace.copy(
                tasks = workspace.tasks.map { if (it.id == id) transform(it).copy(updatedAt = now) else it }
            )
        )
    }

    fun triggerSync() {
        scope.launch {
            driveStatus = driveStatus.copy(syncing = true, error = null)
            val (merged, status) = driveSyncManager.syncNow()
            workspace = merged
            driveStatus = status
            logDates = repository.listDailyLogDates()
            onUpdateReminderSchedule(merged.settings.dailyReviewTime, merged.settings.dailyReviewEnabled)
            logDraft = repository.readDailyLog(activeLogDate) ?: logDraft
            snackbarHostState.showSnackbar(
                status.error?.let { "Lỗi đồng bộ: $it" } ?: "Đã đồng bộ hai chiều với Google Drive (WorkHub/)!"
            )
        }
    }

    val activeProjects = workspace.projects.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted }
    val projectById = activeProjects.associateBy { it.id }
    val pendingReviewTasks = activeTasks.filter {
        it.status != "done" && (it.scheduledDate == null || it.scheduledDate <= today)
    }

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
                                "dashboard" -> "WorkHub • Tổng quan"
                                "tasks" -> "Quản lý công việc"
                                "projects" -> "Quản trị dự án"
                                "journal" -> "Chốt ngày & Nhật ký"
                                else -> "Thiết lập & Đồng bộ"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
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
                                contentDescription = "Đồng bộ Google Drive",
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
                    NavigationBarItem(
                        selected = activeTab == "dashboard",
                        onClick = { activeTab = "dashboard" },
                        icon = { Icon(Icons.Default.BarChart, null) },
                        label = { Text("Thống kê") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "tasks",
                        onClick = { activeTab = "tasks" },
                        icon = { Icon(Icons.Default.CheckCircle, null) },
                        label = { Text("Công việc") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "projects",
                        onClick = { activeTab = "projects" },
                        icon = { Icon(Icons.Default.Folder, null) },
                        label = { Text("Dự án") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "journal",
                        onClick = { activeTab = "journal" },
                        icon = { Icon(Icons.Default.Book, null) },
                        label = { Text("Nhật ký") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "settings",
                        onClick = { activeTab = "settings" },
                        icon = { Icon(Icons.Default.Settings, null) },
                        label = { Text("Thiết lập") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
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

                    "tasks" -> {
                        val filteredTasks = activeTasks.filter { t ->
                            val matchesQuery = searchQuery.isBlank() ||
                                t.title.contains(searchQuery, ignoreCase = true) ||
                                t.notes.contains(searchQuery, ignoreCase = true)
                            val matchesProject = selectedProjectFilter == "all" || t.projectId == selectedProjectFilter
                            val matchesStatus = when (taskStatusFilter) {
                                "today" -> t.status != "done" && (t.scheduledDate == null || t.scheduledDate <= today)
                                "overdue" -> t.status != "done" && t.scheduledDate != null && t.scheduledDate < today
                                "blocked" -> t.status == "blocked"
                                "done" -> t.status == "done"
                                else -> true
                            }
                            matchesQuery && matchesProject && matchesStatus
                        }.sortedWith(compareBy<TaskItem> { it.status == "done" }.thenBy { it.scheduledDate ?: "9999-99-99" })

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Tìm kiếm công việc, ghi chú...") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "all" to "Tất cả (${activeTasks.size})",
                                "today" to "Hôm nay (${pendingReviewTasks.size})",
                                "overdue" to "Quá hạn",
                                "blocked" to "Đang vướng",
                                "done" to "Hoàn thành"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = taskStatusFilter == key,
                                    onClick = { taskStatusFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = selectedProjectFilter == "all",
                                onClick = { selectedProjectFilter = "all" },
                                label = { Text("Mọi dự án") }
                            )
                            activeProjects.forEach { proj ->
                                FilterChip(
                                    selected = selectedProjectFilter == proj.id,
                                    onClick = { selectedProjectFilter = proj.id },
                                    leadingIcon = {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(proj.color))
                                        )
                                    },
                                    label = { Text(proj.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (filteredTasks.isEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            "Không có công việc nào khớp bộ lọc. Nhấn nút + để thêm công việc mới.",
                                            modifier = Modifier.padding(20.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            items(filteredTasks, key = { it.id }) { task ->
                                val proj = projectById[task.projectId]
                                EnhancedTaskCard(
                                    task = task,
                                    project = proj,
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
                                    onEdit = { editingTask = task },
                                    onReschedule = { rescheduleTarget = task },
                                    onDelete = { updateTask(task.id) { it.copy(deleted = true) } }
                                )
                            }
                            item { Spacer(Modifier.height(76.dp)) }
                        }
                    }

                    "projects" -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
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
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(accent)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(proj.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    SmallBadge(
                                                        if (proj.category == "personal") "Cá nhân" else "Dự án",
                                                        accent
                                                    )
                                                    SmallBadge(projectStatusLabel(proj.status), BrandSlate)
                                                }
                                            }
                                            IconButton(onClick = { editingProject = proj }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Sửa dự án")
                                            }
                                            if (proj.id != "personal") {
                                                IconButton(onClick = {
                                                    saveWorkspace(
                                                        workspace.copy(
                                                            projects = workspace.projects.map {
                                                                if (it.id == proj.id) it.copy(deleted = true, updatedAt = SyncEngine.nowIsoInstant()) else it
                                                            }
                                                        )
                                                    )
                                                }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Xóa dự án", tint = BrandRed)
                                                }
                                            }
                                        }
                                        if (proj.description.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                proj.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { avgPct / 100f },
                                            color = accent,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "$done/${projTasks.size} việc xong • Trung bình $avgPct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = {
                                                selectedProjectFilter = proj.id
                                                taskStatusFilter = "all"
                                                activeTab = "tasks"
                                            }) {
                                                Text("Xem công việc →")
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(76.dp)) }
                        }
                    }

                    "journal" -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("1. Chốt việc hôm nay (${pendingReviewTasks.size} chưa xong)", fontWeight = FontWeight.Bold)
                                            TextButton(onClick = {
                                                val doneToday = activeTasks.filter { it.status == "done" && it.updatedAt.startsWith(today) }
                                                val inProg = activeTasks.filter { it.status == "in_progress" || it.status == "blocked" }
                                                val tomorrow = SyncEngine.addDays(today, 1)
                                                val tmrTasks = activeTasks.filter { it.status != "done" && it.scheduledDate == tomorrow }
                                                activeLogDate = today
                                                logDraft = logDraft.copy(
                                                    date = today,
                                                    doneSection = doneToday.joinToString("\n") { "- [x] ${it.title}" }.ifBlank { "- " },
                                                    statusSection = inProg.joinToString("\n") {
                                                        "- [${statusLabel(it.status)} ${it.progress}%] ${it.title}"
                                                    }.ifBlank { "- " },
                                                    planSection = tmrTasks.joinToString("\n") { "- [ ] ${it.title}" }.ifBlank { "- " }
                                                )
                                                scope.launch { snackbarHostState.showSnackbar("Đã tổng hợp tự động vào mẫu nhật ký!") }
                                            }) {
                                                Text("Tổng hợp tự động")
                                            }
                                        }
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
                                            it.copy(
                                                status = if (checked) "done" else "in_progress",
                                                progress = if (checked) 100 else it.progress.coerceAtMost(90)
                                            )
                                        }
                                    },
                                    onProgressChange = { pct -> updateTask(task.id) { it.copy(progress = pct) } },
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
                                        Text("2. Nhật ký công việc Markdown ($activeLogDate.md)", fontWeight = FontWeight.Bold)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            (listOf(today) + logDates).distinct().take(10).forEach { d ->
                                                FilterChip(
                                                    selected = activeLogDate == d,
                                                    onClick = { activeLogDate = d },
                                                    label = { Text(d) }
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = logDraft.doneSection,
                                            onValueChange = { logDraft = logDraft.copy(doneSection = it) },
                                            label = { Text("Nội dung đã thực hiện") },
                                            minLines = 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = logDraft.statusSection,
                                            onValueChange = { logDraft = logDraft.copy(statusSection = it) },
                                            label = { Text("Thực trạng & Vướng mắc") },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = logDraft.planSection,
                                            onValueChange = { logDraft = logDraft.copy(planSection = it) },
                                            label = { Text("Kế hoạch & Lịch ngày mai") },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                logDraft = repository.writeDailyLog(
                                                    logDraft.copy(
                                                        date = activeLogDate,
                                                        updatedAt = SyncEngine.nowIsoInstant(),
                                                        device = "android"
                                                    )
                                                )
                                                logDates = repository.listDailyLogDates()
                                                scope.launch { snackbarHostState.showSnackbar("Đã lưu nhật ký $activeLogDate.md!") }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Lưu nhật ký ($activeLogDate.md)")
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }

                    else -> {
                        var reviewTimeInput by remember(workspace.settings.dailyReviewTime) {
                            mutableStateOf(workspace.settings.dailyReviewTime)
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // 1. Appearance & Notification Settings
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Giao diện & Thông báo tức thời", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Chế độ nền tối (Dark Mode)")
                                            Switch(
                                                checked = isDarkTheme,
                                                onCheckedChange = { dark ->
                                                    saveWorkspace(
                                                        workspace.copy(
                                                            settings = workspace.settings.copy(
                                                                theme = if (dark) "dark" else "light",
                                                                updatedAt = SyncEngine.nowIsoInstant()
                                                            )
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                        HorizontalDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Bật nhắc chốt ngày cuối ngày")
                                            Switch(
                                                checked = workspace.settings.dailyReviewEnabled,
                                                onCheckedChange = { enabled ->
                                                    val updated = workspace.copy(
                                                        settings = workspace.settings.copy(
                                                            dailyReviewEnabled = enabled,
                                                            updatedAt = SyncEngine.nowIsoInstant()
                                                        )
                                                    )
                                                    saveWorkspace(updated)
                                                    onUpdateReminderSchedule(updated.settings.dailyReviewTime, enabled)
                                                }
                                            )
                                        }
                                        OutlinedTextField(
                                            value = reviewTimeInput,
                                            onValueChange = { reviewTimeInput = it },
                                            label = { Text("Giờ nhắc hàng ngày (HH:mm, ví dụ 17:30)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = {
                                                val updated = workspace.copy(
                                                    settings = workspace.settings.copy(
                                                        dailyReviewTime = reviewTimeInput.trim(),
                                                        updatedAt = SyncEngine.nowIsoInstant()
                                                    )
                                                )
                                                saveWorkspace(updated)
                                                onUpdateReminderSchedule(updated.settings.dailyReviewTime, updated.settings.dailyReviewEnabled)
                                                scope.launch { snackbarHostState.showSnackbar("Đã lưu giờ nhắc lúc $reviewTimeInput") }
                                            }) {
                                                Text("Lưu giờ nhắc")
                                            }
                                            OutlinedButton(onClick = onTestNotification) {
                                                Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Thử thông báo")
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Method 1: OAuth 2.0 PKCE Auto Sync (Same Client ID as Windows, NO SHA-1)
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Đồng bộ Google Drive tự động (OAuth 2.0 PKCE)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Dùng chung đúng 1 bộ Client ID & Client Secret (loại Desktop app) với máy tính Windows — không cần cấu hình SHA-1.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (driveStatus.connected) {
                                            Text(
                                                "Đang kết nối: ${driveStatus.accountEmail ?: "Đã đăng nhập"}",
                                                color = BrandEmerald,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            driveStatus.lastSyncedAt?.let {
                                                Text("Đồng bộ gần nhất: $it", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        driveStatus.error?.let {
                                            Text(it, color = BrandRed, style = MaterialTheme.typography.bodySmall)
                                        }

                                        if (!driveStatus.connected) {
                                            OutlinedTextField(
                                                value = clientIdInput,
                                                onValueChange = { clientIdInput = it },
                                                label = { Text("Google OAuth Client ID (Desktop app)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = clientSecretInput,
                                                onValueChange = { clientSecretInput = it },
                                                label = { Text("Google OAuth Client Secret") },
                                                visualTransformation = PasswordVisualTransformation(),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Button(
                                                enabled = !authBusy,
                                                onClick = {
                                                    scope.launch {
                                                        authBusy = true
                                                        val status = driveSyncManager.signInWithBrowser(
                                                            OAuthConfig(clientIdInput.trim(), clientSecretInput.trim())
                                                        )
                                                        driveStatus = status
                                                        authBusy = false
                                                        if (status.connected) {
                                                            triggerSync()
                                                        } else {
                                                            snackbarHostState.showSnackbar(status.error ?: "Đăng nhập thất bại")
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(if (authBusy) "Đang chờ xác nhận trên trình duyệt..." else "Đăng nhập Google qua trình duyệt")
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(onClick = { triggerSync() }, enabled = !driveStatus.syncing, modifier = Modifier.weight(1f)) {
                                                    Text(if (driveStatus.syncing) "Đang đồng bộ..." else "Đồng bộ Drive ngay")
                                                }
                                                OutlinedButton(onClick = { driveStatus = driveSyncManager.signOut() }) {
                                                    Text("Đăng xuất")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Method 2: Instant SAF Google Drive File Sync (Zero API Setup!)
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Đồng bộ nhanh qua tệp Google Drive (Không cần API Key)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Sử dụng trực tiếp trình chọn tệp hệ thống Android để mở hoặc lưu workspace.json thẳng vào thư mục WorkHub trên Google Drive của bạn.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = onExportWorkspaceToDrivePicker, modifier = Modifier.weight(1f)) {
                                                Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Lưu lên Drive")
                                            }
                                            OutlinedButton(onClick = onImportWorkspaceFromDrivePicker, modifier = Modifier.weight(1f)) {
                                                Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Mở & Gộp từ Drive")
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Data Governance
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Quản trị dữ liệu cục bộ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Hiện có ${activeProjects.size} dự án, ${activeTasks.size} công việc và ${logDates.size} tệp nhật ký.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val now = SyncEngine.nowIsoInstant()
                                                saveWorkspace(
                                                    workspace.copy(
                                                        tasks = workspace.tasks.map {
                                                            if (it.status == "done") it.copy(deleted = true, updatedAt = now) else it
                                                        }
                                                    )
                                                )
                                                scope.launch { snackbarHostState.showSnackbar("Đã dọn các công việc đã hoàn thành.") }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Dọn các công việc đã hoàn thành")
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

        // Full Create / Edit Task Dialog
        if (isCreatingTask || editingTask != null) {
            TaskEditorDialog(
                initialTask = editingTask,
                projects = activeProjects,
                today = today,
                onDismiss = {
                    isCreatingTask = false
                    editingTask = null
                },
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

        // Full Create / Edit Project Dialog
        if (isCreatingProject || editingProject != null) {
            ProjectEditorDialog(
                initialProject = editingProject,
                onDismiss = {
                    isCreatingProject = false
                    editingProject = null
                },
                onSave = { savedProj ->
                    if (editingProject != null) {
                        saveWorkspace(
                            workspace.copy(
                                projects = workspace.projects.map { if (it.id == savedProj.id) savedProj else it }
                            )
                        )
                    } else {
                        saveWorkspace(workspace.copy(projects = workspace.projects + savedProj))
                    }
                    isCreatingProject = false
                    editingProject = null
                }
            )
        }

        // Reschedule Dialog
        rescheduleTarget?.let { target ->
            var newDate by remember(target.id) { mutableStateOf(SyncEngine.addDays(today, 1)) }
            var reason by remember(target.id) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { rescheduleTarget = null },
                title = { Text("Lên lịch lại công việc") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(target.title, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 1) }) { Text("Ngày mai") }
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 3) }) { Text("+3 ngày") }
                            OutlinedButton(onClick = { newDate = SyncEngine.addDays(today, 7) }) { Text("+1 tuần") }
                        }
                        OutlinedTextField(
                            value = newDate,
                            onValueChange = { newDate = it },
                            label = { Text("Ngày mới (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Lý do dời lịch") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val entry = RescheduleEntry(
                            fromDate = target.scheduledDate,
                            toDate = newDate.trim(),
                            reason = reason.trim().ifEmpty { "Cập nhật lịch cuối ngày" },
                            at = SyncEngine.nowIsoInstant()
                        )
                        updateTask(target.id) {
                            it.copy(
                                scheduledDate = newDate.trim(),
                                rescheduleHistory = it.rescheduleHistory + entry
                            )
                        }
                        rescheduleTarget = null
                    }) { Text("Xác nhận") }
                },
                dismissButton = {
                    TextButton(onClick = { rescheduleTarget = null }) { Text("Hủy") }
                }
            )
        }
    }
}

@Composable
private fun SmallBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EnhancedTaskCard(
    task: TaskItem,
    project: Project?,
    today: String,
    onToggleDone: (Boolean) -> Unit,
    onProgressChange: (Int) -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val isOverdue = task.status != "done" && task.scheduledDate != null && task.scheduledDate < today
    val projColor = parseHexColor(project?.color ?: "#10B981")

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(110.dp)
                    .background(if (isOverdue) BrandRed else projColor)
            )
            Column(modifier = Modifier.padding(12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.status == "done", onCheckedChange = onToggleDone)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (task.status == "done") TextDecoration.LineThrough else null
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallBadge(project?.name ?: "Cá nhân", projColor)
                            SmallBadge(priorityLabel(task.priority), priorityColor(task.priority))
                            SmallBadge(statusLabel(task.status), statusColor(task.status))
                        }
                    }
                    IconButton(onClick = onReschedule) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = "Dời lịch", tint = BrandAmber)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = BrandRed)
                    }
                }
                if (task.notes.isNotBlank()) {
                    Text(
                        task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                ) {
                    Text(
                        "Lịch: ${task.scheduledDate ?: "Chưa xếp"}" + if (isOverdue) " (Quá lịch)" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (task.subtasks.isNotEmpty()) {
                        Text(
                            "Checklist: ${task.subtasks.count { it.done }}/${task.subtasks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandBlue
                        )
                    }
                    if (task.rescheduleHistory.isNotEmpty()) {
                        Text(
                            "Dời ${task.rescheduleHistory.size}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandAmber
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp)
                ) {
                    Text("${task.progress}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Slider(
                        value = task.progress.toFloat(),
                        onValueChange = { onProgressChange((it / 10f).roundToInt() * 10) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f).padding(start = 8.dp)
                    )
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
    var scheduledDate by remember { mutableStateOf(initialTask?.scheduledDate ?: today) }
    var dueDate by remember { mutableStateOf(initialTask?.dueDate.orEmpty()) }
    var subtasks by remember { mutableStateOf(initialTask?.subtasks.orEmpty()) }
    var newSubtaskTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask == null) "Thêm công việc mới" else "Chi tiết & Sửa công việc") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên công việc") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Dự án / Nhóm việc", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    projects.forEach { p ->
                        FilterChip(
                            selected = projectId == p.id,
                            onClick = { projectId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
                Text("Mức độ ưu tiên", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("urgent", "high", "medium", "low").forEach { pr ->
                        FilterChip(
                            selected = priority == pr,
                            onClick = { priority = pr },
                            label = { Text(priorityLabel(pr)) }
                        )
                    }
                }
                Text("Trạng thái", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("todo", "in_progress", "blocked", "done").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(statusLabel(st)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scheduledDate,
                        onValueChange = { scheduledDate = it },
                        label = { Text("Ngày làm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Hạn chót") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Ghi chú chi tiết") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                Text("Checklist đầu việc con (${subtasks.count { it.done }}/${subtasks.size})", style = MaterialTheme.typography.labelMedium)
                subtasks.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sub.done,
                            onCheckedChange = { c ->
                                subtasks = subtasks.map { if (it.id == sub.id) it.copy(done = c) else it }
                            }
                        )
                        Text(sub.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { subtasks = subtasks.filterNot { it.id == sub.id } }) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newSubtaskTitle,
                        onValueChange = { newSubtaskTitle = it },
                        placeholder = { Text("Thêm mục checklist...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (newSubtaskTitle.isNotBlank()) {
                            subtasks = subtasks + SubtaskItem("sub-${System.currentTimeMillis()}", newSubtaskTitle.trim(), false)
                            newSubtaskTitle = ""
                        }
                    }) { Text("+") }
                }
                if (initialTask != null && initialTask.rescheduleHistory.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Lịch sử dời lịch:", style = MaterialTheme.typography.labelMedium)
                    initialTask.rescheduleHistory.forEach { h ->
                        Text(
                            "• ${h.fromDate ?: "?"} → ${h.toDate}: ${h.reason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    val now = SyncEngine.nowIsoInstant()
                    val computedProgress = if (status == "done") 100
                    else if (subtasks.isNotEmpty()) (subtasks.count { it.done } * 100) / subtasks.size
                    else initialTask?.progress ?: 0
                    val result = (initialTask ?: TaskItem(
                        id = "task-${System.currentTimeMillis()}",
                        title = title.trim(),
                        createdAt = now,
                        updatedAt = now
                    )).copy(
                        title = title.trim(),
                        notes = notes.trim(),
                        projectId = projectId,
                        priority = priority,
                        status = status,
                        progress = computedProgress,
                        scheduledDate = scheduledDate.trim().ifBlank { null },
                        dueDate = dueDate.trim().ifBlank { null },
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên dự án") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mô tả ngắn") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Phân loại", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == "project", onClick = { category = "project" }, label = { Text("Dự án") })
                    FilterChip(selected = category == "personal", onClick = { category = "personal" }, label = { Text("Cá nhân") })
                }
                Text("Trạng thái dự án", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("active", "on_hold", "completed", "archived").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(projectStatusLabel(st)) })
                    }
                }
                Text("Màu nhận diện", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PROJECT_COLOR_PALETTE.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (colorHex == hex) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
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
                    val proj = (initialProject ?: Project(
                        id = "proj-${System.currentTimeMillis()}",
                        name = name.trim(),
                        updatedAt = now
                    )).copy(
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
