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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    var searchQuery by remember { mutableStateOf("") }
    var taskStatusFilter by remember { mutableStateOf("all") }
    var selectedProjectFilter by remember { mutableStateOf("all") }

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
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        label = { NavLabel("Thống kê") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "tasks",
                        onClick = { activeTab = "tasks" },
                        icon = { Icon(Icons.Default.CheckCircle, null) },
                        label = { NavLabel("Việc") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "projects",
                        onClick = { activeTab = "projects" },
                        icon = { Icon(Icons.Default.Folder, null) },
                        label = { NavLabel("Dự án") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "journal",
                        onClick = { activeTab = "journal" },
                        icon = { Icon(Icons.Default.Book, null) },
                        label = { NavLabel("Nhật ký") }
                    )
                    NavigationBarItem(
                        selected = activeTab == "settings",
                        onClick = { activeTab = "settings" },
                        icon = { Icon(Icons.Default.Settings, null) },
                        label = { NavLabel("Thiết lập") }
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
                            placeholder = { Text("Tìm kiếm công việc, ghi chú...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                                    label = { Text(label, maxLines = 1, softWrap = false) }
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
                                label = { Text("Mọi dự án", maxLines = 1, softWrap = false) }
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
                                    label = { Text(proj.name, maxLines = 1, softWrap = false) }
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
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(accent)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                proj.name,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            SmallBadge(if (proj.category == "personal") "Cá nhân" else "Dự án", accent)
                                            SmallBadge(projectStatusLabel(proj.status), BrandSlate)
                                            SmallBadge("$done/${projTasks.size} việc • $avgPct%", BrandBlue)
                                        }
                                        if (proj.description.isNotBlank()) {
                                            Text(
                                                proj.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { avgPct / 100f },
                                            color = accent,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = { editingProject = proj },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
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
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, null, tint = BrandRed, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Xóa", color = BrandRed, maxLines = 1, softWrap = false)
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    selectedProjectFilter = proj.id
                                                    taskStatusFilter = "all"
                                                    activeTab = "tasks"
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Xem việc →", maxLines = 1, softWrap = false)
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
                                        Text(
                                            "1. Chốt việc hôm nay (${pendingReviewTasks.size} chưa xong)",
                                            fontWeight = FontWeight.Bold
                                        )
                                        OutlinedButton(
                                            onClick = {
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
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Tổng hợp tự động từ việc hôm nay", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                        Text("2. Nhật ký công việc ($activeLogDate.md)", fontWeight = FontWeight.Bold)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            (listOf(today) + logDates).distinct().take(10).forEach { d ->
                                                FilterChip(
                                                    selected = activeLogDate == d,
                                                    onClick = { activeLogDate = d },
                                                    label = { Text(d, maxLines = 1, softWrap = false) }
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
                                            Text("Lưu nhật ký ($activeLogDate.md)", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Chế độ nền tối (Dark Mode)", modifier = Modifier.weight(1f))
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
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Bật nhắc chốt ngày cuối ngày", modifier = Modifier.weight(1f))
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
                                            label = { Text("Giờ nhắc hàng ngày (HH:mm)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    val updated = workspace.copy(
                                                        settings = workspace.settings.copy(
                                                            dailyReviewTime = reviewTimeInput.trim(),
                                                            updatedAt = SyncEngine.nowIsoInstant()
                                                        )
                                                    )
                                                    saveWorkspace(updated)
                                                    onUpdateReminderSchedule(updated.settings.dailyReviewTime, updated.settings.dailyReviewEnabled)
                                                    scope.launch { snackbarHostState.showSnackbar("Đã lưu giờ nhắc lúc $reviewTimeInput") }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Lưu giờ nhắc", maxLines = 1, softWrap = false)
                                            }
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
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Đồng bộ Google Drive tự động (OAuth 2.0)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Dùng chung 1 bộ Client ID & Client Secret (Desktop app) với máy tính Windows — không cần SHA-1.",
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
                                                label = { Text("Google OAuth Client ID") },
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
                                                Text(
                                                    if (authBusy) "Đang chờ xác nhận trên trình duyệt..." else "Đăng nhập Google qua trình duyệt",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = { triggerSync() },
                                                enabled = !driveStatus.syncing,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(if (driveStatus.syncing) "Đang đồng bộ..." else "Đồng bộ Drive ngay")
                                            }
                                            OutlinedButton(
                                                onClick = { driveStatus = driveSyncManager.signOut() },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Đăng xuất Google Drive")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Đồng bộ nhanh qua tệp Google Drive (Không cần API)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Mở hoặc lưu trực tiếp workspace.json vào thư mục WorkHub trên Google Drive bằng trình chọn tệp Android.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(onClick = onExportWorkspaceToDrivePicker, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Lưu workspace.json lên Google Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(onClick = onImportWorkspaceFromDrivePicker, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Mở & Gộp workspace.json từ Google Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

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
                                            Text("Dọn các công việc đã hoàn thành", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        rescheduleTarget?.let { target ->
            var newDate by remember(target.id) { mutableStateOf(SyncEngine.addDays(today, 1)) }
            var reason by remember(target.id) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { rescheduleTarget = null },
                title = { Text("Lên lịch lại công việc") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(target.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { newDate = SyncEngine.addDays(today, 1) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("Ngày mai", maxLines = 1, softWrap = false) }
                            OutlinedButton(
                                onClick = { newDate = SyncEngine.addDays(today, 3) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("+3 ngày", maxLines = 1, softWrap = false) }
                            OutlinedButton(
                                onClick = { newDate = SyncEngine.addDays(today, 7) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("+1 tuần", maxLines = 1, softWrap = false) }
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
private fun NavLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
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
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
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
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (isOverdue) BrandRed else projColor)
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Full width for Checkbox + Title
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

                // Row 2: Wrapping FlowRow of badges (never squished!)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    SmallBadge(project?.name ?: "Cá nhân", projColor)
                    SmallBadge(priorityLabel(task.priority), priorityColor(task.priority))
                    SmallBadge(statusLabel(task.status), statusColor(task.status))
                    if (task.subtasks.isNotEmpty()) {
                        SmallBadge(
                            "Checklist ${task.subtasks.count { it.done }}/${task.subtasks.size}",
                            BrandPurple
                        )
                    }
                    if (task.rescheduleHistory.isNotEmpty()) {
                        SmallBadge("Dời ${task.rescheduleHistory.size}x", BrandAmber)
                    }
                }

                if (task.notes.isNotBlank()) {
                    Text(
                        task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                Text(
                    text = "Lịch: ${task.scheduledDate ?: "Chưa xếp"}" +
                        (if (task.dueDate != null) " • Hạn: ${task.dueDate}" else "") +
                        (if (isOverdue) " (Quá lịch)" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )

                // Progress slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        "Tiến độ ${task.progress}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Slider(
                        value = task.progress.toFloat(),
                        onValueChange = { onProgressChange((it / 10f).roundToInt() * 10) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f).padding(start = 8.dp)
                    )
                }

                // Clean bottom action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sửa", maxLines = 1, softWrap = false)
                    }
                    TextButton(
                        onClick = onReschedule,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, null, tint = BrandAmber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dời lịch", color = BrandAmber, maxLines = 1, softWrap = false)
                    }
                    TextButton(
                        onClick = onDelete,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Delete, null, tint = BrandRed, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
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
                            label = { Text(p.name, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("Mức độ ưu tiên", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("urgent", "high", "medium", "low").forEach { pr ->
                        FilterChip(
                            selected = priority == pr,
                            onClick = { priority = pr },
                            label = { Text(priorityLabel(pr), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("Trạng thái", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("todo", "in_progress", "blocked", "done").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(statusLabel(st), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = scheduledDate,
                    onValueChange = { scheduledDate = it },
                    label = { Text("Ngày dự kiến làm (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Hạn chót (tùy chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                        placeholder = { Text("Thêm mục checklist...", maxLines = 1) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newSubtaskTitle.isNotBlank()) {
                                subtasks = subtasks + SubtaskItem("sub-${System.currentTimeMillis()}", newSubtaskTitle.trim(), false)
                                newSubtaskTitle = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text("+") }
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
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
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
                    FilterChip(selected = category == "project", onClick = { category = "project" }, label = { Text("Dự án", maxLines = 1, softWrap = false) })
                    FilterChip(selected = category == "personal", onClick = { category = "personal" }, label = { Text("Cá nhân", maxLines = 1, softWrap = false) })
                }
                Text("Trạng thái dự án", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("active", "on_hold", "completed", "archived").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(projectStatusLabel(st), maxLines = 1, softWrap = false) })
                    }
                }
                Text("Màu nhận diện", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PROJECT_COLOR_PALETTE.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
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
