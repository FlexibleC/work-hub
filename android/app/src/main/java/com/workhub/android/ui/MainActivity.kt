package com.workhub.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.workhub.android.data.LocalRepository
import com.workhub.android.notifications.DailyReminderScheduler
import com.workhub.android.sync.FirebaseCloudSyncManager

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    private lateinit var repository: LocalRepository
    private lateinit var cloudSyncManager: FirebaseCloudSyncManager
    private val requestedTab = mutableStateOf("dashboard")
    private val externalSyncMessage = mutableStateOf<String?>(null)
    private val workspaceReloadTick = mutableStateOf(0)
    private val cloudSignInTick = mutableStateOf(0)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    // Storage Access Framework: Save workspace.json directly to Google Drive or local storage (optional backup)
    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(repository.exportWorkspaceJson().toByteArray(Charsets.UTF_8))
                }
                externalSyncMessage.value = "Đã lưu tệp sao lưu workspace.json thành công!"
            }.onFailure { err ->
                externalSyncMessage.value = "Lỗi lưu tệp: ${err.message}"
            }
        }

    // Storage Access Framework: Open & conflict-free merge workspace.json
    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Không đọc được nội dung tệp.")
                repository.importAndMergeWorkspaceJson(raw)
                workspaceReloadTick.value += 1
                externalSyncMessage.value = "Đã nhập & gộp dữ liệu thành công!"
            }.onFailure { err ->
                externalSyncMessage.value = "Lỗi nhập tệp JSON: ${err.message}"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = LocalRepository(applicationContext)
        cloudSyncManager = FirebaseCloudSyncManager(applicationContext, repository)

        DailyReminderScheduler.ensureChannel(this)
        val settings = repository.readWorkspace().settings
        DailyReminderScheduler.scheduleDaily(this, settings.dailyReviewTime, settings.dailyReviewEnabled)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleIntent(intent)

        setContent {
            WorkHubApp(
                repository = repository,
                cloudSyncManager = cloudSyncManager,
                requestedTab = requestedTab.value,
                workspaceReloadTick = workspaceReloadTick.value,
                cloudSignInTick = cloudSignInTick.value,
                externalSyncMessage = externalSyncMessage.value,
                onConsumeExternalMessage = { externalSyncMessage.value = null },
                onExportWorkspaceToDrivePicker = {
                    exportBackupLauncher.launch("workspace.json")
                },
                onImportWorkspaceFromDrivePicker = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onTestNotification = {
                    DailyReminderScheduler.showDailyReviewNotificationNow(this)
                },
                onUpdateReminderSchedule = { timeHHmm, enabled ->
                    DailyReminderScheduler.scheduleDaily(this, timeHHmm, enabled)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (cloudSyncManager.getStatus().connected) {
            cloudSignInTick.value += 1
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data
        if (data != null && data.scheme == "workhub" && data.host == "auth-callback") {
            val status = cloudSyncManager.handleAuthCallbackUri(data)
            if (status.connected) {
                cloudSignInTick.value += 1
                requestedTab.value = "settings"
                externalSyncMessage.value = "Đăng nhập Google thành công (${status.accountEmail.orEmpty()})! Đang đồng bộ..."
            } else {
                externalSyncMessage.value = status.error ?: "Đăng nhập Google thất bại."
            }
            return
        }
        val tab = intent?.getStringExtra(EXTRA_OPEN_TAB)
        if (!tab.isNullOrBlank()) {
            requestedTab.value = if (tab == "review") "journal" else tab
        }
    }
}
