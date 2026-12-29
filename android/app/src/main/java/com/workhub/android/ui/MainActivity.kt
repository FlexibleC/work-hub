package com.workhub.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.workhub.android.data.LocalRepository
import com.workhub.android.notifications.DailyReminderScheduler
import com.workhub.android.sync.GoogleDriveSyncManager

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    private lateinit var repository: LocalRepository
    private lateinit var driveSyncManager: GoogleDriveSyncManager
    private val requestedTab = mutableStateOf("today")
    private val signInRevision = mutableStateOf(0)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    private val googleSignInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            runCatching { task.result }
            signInRevision.value += 1
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = LocalRepository(applicationContext)
        driveSyncManager = GoogleDriveSyncManager(applicationContext, repository)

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

        handleIntentTab(intent)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                WorkHubApp(
                    repository = repository,
                    driveSyncManager = driveSyncManager,
                    requestedTab = requestedTab.value,
                    signInRevision = signInRevision.value,
                    onLaunchGoogleSignIn = {
                        googleSignInLauncher.launch(driveSyncManager.getSignInClient().signInIntent)
                    },
                    onSignOutGoogle = {
                        driveSyncManager.getSignInClient().signOut().addOnCompleteListener {
                            signInRevision.value += 1
                        }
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentTab(intent)
    }

    private fun handleIntentTab(intent: Intent?) {
        val tab = intent?.getStringExtra(EXTRA_OPEN_TAB)
        if (!tab.isNullOrBlank()) {
            requestedTab.value = tab
        }
    }
}
