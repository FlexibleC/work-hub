package com.workhub.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.workhub.android.data.LocalRepository
import com.workhub.android.model.DailyLog
import com.workhub.android.model.DriveSyncStatus
import com.workhub.android.model.Project
import com.workhub.android.model.RescheduleEntry
import com.workhub.android.model.TaskItem
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.GoogleDriveSyncManager
import com.workhub.android.sync.SyncEngine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkHubApp(
    repository: LocalRepository,
    driveSyncManager: GoogleDriveSyncManager,
    requestedTab: String,
    signInRevision: Int,
    onLaunchGoogleSignIn: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onTestNotification: () -> Unit,
    onUpdateReminderSchedule: (String, Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val today = remember { SyncEngine.todayIsoDate() }

    var activeTab by remember { mutableStateOf(requestedTab) }
    var workspace by remember { mutableStateOf(repository.readWorkspace()) }
    var driveStatus by remember {
        mutableStateOf(
            driveSyncManager.getSignedInAccount()?.let {
                DriveSyncStatus(connected = true, accountEmail = it.email)
            } ?: DriveSyncStatus(connected = false)
        )
    }

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddProjectDialog by remember { mutableStateOf(false) }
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

    LaunchedEffect(requestedTab) {
        activeTab = requestedTab
    }

    LaunchedEffect(signInRevision) {
        val account = driveSyncManager.getSignedInAccount()
        driveStatus = if (account != null) {
            driveStatus.copy(connected = true, accountEmail = account.email, error = null)
        } else {
            DriveSyncStatus(connected = false)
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
            onUpdateReminderSchedule(merged.settings.dailyReviewTime, merged.settings.dailyReviewEnabled)
            logDraft = repository.readDailyLog(activeLogDate) ?: logDraft
            snackbarHostState.showSnackbar(
                status.error?.let { "Lỗi đồng bộ: $it" } ?: "Đã đồng bộ hai chiều với Google Drive (WorkHub/)"
            )
        }
    }

    val activeProjects = workspace.projects.filter { !it.deleted }
    val activeTasks = workspace.tasks.filter { !it.deleted }
    val projectNames = activeProjects.associate { it.id to it.name }
    val pendingReviewTasks = activeTasks.filter {
        it.status != "done" && (it.scheduledDate == null || it.scheduledDate <= today)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (activeTab) {
                            "today" -> "WorkHub • Hôm nay"
                            "projects" -> "Dự án & Việc cá nhân"
                            "review" -> "Chốt ngày & Nhật ký"
                            "logs" -> "Nhật ký hàng ngày"
                            else -> "Cài đặt & Google Drive"
                        }
                    )
                },
                actions = {
                    IconButton(onClick = { triggerSync() }, enabled = !driveStatus.syncing) {
                        Icon(Icons.Default.CloudSync, contentDescription = "Đồng bộ Google Drive")
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeTab == "today" || activeTab == "projects") {
                FloatingActionButton(onClick = { showAddTaskDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm công việc")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeTab == "today",
                    onClick = { activeTab = "today" },
                    icon = { Icon(Icons.Default.CheckCircle, null) },
                    label = { Text("Hôm nay") }
                )
                NavigationBarItem(
                    selected = activeTab == "projects",
                    onClick = { activeTab = "projects" },
                    icon = { Icon(Icons.Default.Folder, null) },
                    label = { Text("Dự án") }
                )
                NavigationBarItem(
                    selected = activeTab == "review",
                    onClick = { activeTab = "review" },
                    icon = { Icon(Icons.Default.FactCheck, null) },
                    label = { Text("Chốt ngày") }
                )
                NavigationBarItem(
                    selected = activeTab == "logs",
                    onClick = { activeTab = "logs" },
                    icon = { Icon(Icons.Default.Book, null) },
                    label = { Text("Nhật ký") }
                )
                NavigationBarItem(
                    selected = activeTab == "settings",
                    onClick = { activeTab = "settings" },
                    icon = { Icon(Icons.Default.Settings, null) },
                    label = { Text("Cài đặt") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            when (activeTab) {
                "today" -> {
                    val todayTasks = activeTasks.filter {
                        it.scheduledDate == null || it.scheduledDate <= today
                    }.sortedBy { it.status == "done" }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                "Ngày $today • Còn ${pendingReviewTasks.size} việc chưa xong",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(todayTasks, key = { it.id }) { task ->
                            TaskCard(
                                task = task,
                                projectName = projectNames[task.projectId] ?: "Cá nhân",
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
                                onReschedule = { rescheduleTarget = task },
                                onDelete = { updateTask(task.id) { it.copy(deleted = true) } }
                            )
                        }
                        item { Spacer(Modifier.height(72.dp)) }
                    }
                }

                "projects" -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            OutlinedButton(
                                onClick = { showAddProjectDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, null)
                                Text(" Tạo dự án / nhóm việc mới")
                            }
                        }
                        items(activeProjects, key = { it.id }) { proj ->
                            val projTasks = activeTasks.filter { it.projectId == proj.id }
                            val done = projTasks.count { it.status == "done" }
                            val ratio = if (projTasks.isEmpty()) 0f else done.toFloat() / projTasks.size
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(proj.name, fontWeight = FontWeight.Bold)
                                    if (proj.description.isNotBlank()) {
                                        Text(
                                            proj.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "$done / ${projTasks.size} công việc hoàn thành",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(72.dp)) }
                    }
                }

                "review" -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                "1. Rà soát việc chưa xong (${pendingReviewTasks.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(pendingReviewTasks, key = { it.id }) { task ->
                            TaskCard(
                                task = task,
                                projectName = projectNames[task.projectId] ?: "Cá nhân",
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
                                    updateTask(task.id) { it.copy(progress = pct) }
                                },
                                onReschedule = { rescheduleTarget = task },
                                onDelete = { updateTask(task.id) { it.copy(deleted = true) } }
                            )
                        }
                        item {
                            Text(
                                "2. Ghi nhật ký ngày $today",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            DailyLogEditor(
                                log = logDraft,
                                onChange = { logDraft = it },
                                onSave = {
                                    logDraft = repository.writeDailyLog(
                                        logDraft.copy(
                                            date = today,
                                            updatedAt = SyncEngine.nowIsoInstant(),
                                            device = "android"
                                        )
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Đã lưu nhật ký $today.md")
                                    }
                                }
                            )
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }

                "logs" -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            OutlinedTextField(
                                value = activeLogDate,
                                onValueChange = { activeLogDate = it },
                                label = { Text("Ngày nhật ký (YYYY-MM-DD)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            DailyLogEditor(
                                log = logDraft,
                                onChange = { logDraft = it },
                                onSave = {
                                    logDraft = repository.writeDailyLog(
                                        logDraft.copy(
                                            date = activeLogDate,
                                            updatedAt = SyncEngine.nowIsoInstant(),
                                            device = "android"
                                        )
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Đã lưu file $activeLogDate.md")
                                    }
                                }
                            )
                        }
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
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Thông báo cuối ngày trên Android", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Bật nhắc chốt ngày & ghi nhật ký")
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
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = reviewTimeInput,
                                        onValueChange = { reviewTimeInput = it },
                                        label = { Text("Giờ nhắc hàng ngày (HH:mm, ví dụ 17:30)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val updated = workspace.copy(
                                                settings = workspace.settings.copy(
                                                    dailyReviewTime = reviewTimeInput.trim(),
                                                    updatedAt = SyncEngine.nowIsoInstant()
                                                )
                                            )
                                            saveWorkspace(updated)
                                            onUpdateReminderSchedule(
                                                updated.settings.dailyReviewTime,
                                                updated.settings.dailyReviewEnabled
                                            )
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Đã lưu lịch nhắc lúc $reviewTimeInput")
                                            }
                                        }) {
                                            Text("Lưu giờ nhắc")
                                        }
                                        OutlinedButton(onClick = onTestNotification) {
                                            Icon(Icons.Default.NotificationsActive, null)
                                            Text(" Thử thông báo")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Đồng bộ Google Drive (My Drive/WorkHub/)", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        if (driveStatus.connected) {
                                            "Đã kết nối: ${driveStatus.accountEmail.orEmpty()}"
                                        } else {
                                            "Chưa đăng nhập Google Drive."
                                        }
                                    )
                                    driveStatus.error?.let {
                                        Text(it, color = MaterialTheme.colorScheme.error)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!driveStatus.connected) {
                                            Button(onClick = onLaunchGoogleSignIn) {
                                                Text("Đăng nhập Google")
                                            }
                                        } else {
                                            Button(onClick = { triggerSync() }, enabled = !driveStatus.syncing) {
                                                Text(if (driveStatus.syncing) "Đang đồng bộ..." else "Đồng bộ ngay")
                                            }
                                            OutlinedButton(onClick = onSignOutGoogle) {
                                                Text("Đăng xuất")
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
    }

    if (showAddTaskDialog) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var projectId by remember { mutableStateOf(activeProjects.firstOrNull()?.id ?: "personal") }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Thêm công việc mới") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Tên công việc") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Ghi chú") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = projectId,
                        onValueChange = { projectId = it },
                        label = { Text("Mã dự án (mặc định: personal)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        val now = SyncEngine.nowIsoInstant()
                        val newTask = TaskItem(
                            id = "task-${System.currentTimeMillis()}",
                            projectId = projectId.ifBlank { "personal" },
                            title = title.trim(),
                            notes = notes.trim(),
                            status = "todo",
                            priority = "medium",
                            progress = 0,
                            scheduledDate = today,
                            createdAt = now,
                            updatedAt = now
                        )
                        saveWorkspace(workspace.copy(tasks = listOf(newTask) + workspace.tasks))
                        showAddTaskDialog = false
                    }
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showAddProjectDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddProjectDialog = false },
            title = { Text("Tạo dự án mới") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên dự án") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Mô tả") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val proj = Project(
                            id = "proj-${System.currentTimeMillis()}",
                            name = name.trim(),
                            description = desc.trim(),
                            updatedAt = SyncEngine.nowIsoInstant()
                        )
                        saveWorkspace(workspace.copy(projects = workspace.projects + proj))
                        showAddProjectDialog = false
                    }
                }) { Text("Tạo") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProjectDialog = false }) { Text("Hủy") }
            }
        )
    }

    rescheduleTarget?.let { target ->
        var newDate by remember(target.id) { mutableStateOf(SyncEngine.addDays(today, 1)) }
        var reason by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Dời lịch công việc") },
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

@Composable
private fun TaskCard(
    task: TaskItem,
    projectName: String,
    today: String,
    onToggleDone: (Boolean) -> Unit,
    onProgressChange: (Int) -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val isOverdue = task.status != "done" && task.scheduledDate != null && task.scheduledDate < today
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = task.status == "done", onCheckedChange = onToggleDone)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (task.status == "done") TextDecoration.LineThrough else null
                    )
                    Text(
                        text = "$projectName • Lịch: ${task.scheduledDate ?: "Chưa xếp"}" +
                            if (isOverdue) " (Quá lịch)" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onReschedule) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Dời lịch")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Xóa")
                }
            }
            if (task.notes.isNotBlank()) {
                Text(
                    task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text("Tiến độ: ${task.progress}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = task.progress.toFloat(),
                    onValueChange = { onProgressChange((it / 10f).roundToInt() * 10) },
                    valueRange = 0f..100f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun DailyLogEditor(
    log: DailyLog,
    onChange: (DailyLog) -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = log.doneSection,
            onValueChange = { onChange(log.copy(doneSection = it)) },
            label = { Text("Nội dung đã thực hiện") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = log.statusSection,
            onValueChange = { onChange(log.copy(statusSection = it)) },
            label = { Text("Thực trạng & Vướng mắc") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = log.planSection,
            onValueChange = { onChange(log.copy(planSection = it)) },
            label = { Text("Kế hoạch & Lịch ngày mai") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
            Text("Lưu nhật ký (${log.date}.md)")
        }
    }
}
