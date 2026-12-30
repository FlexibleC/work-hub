package com.workhub.android.model

import kotlinx.serialization.Serializable

@Serializable
data class SubtaskItem(
    val id: String,
    val title: String,
    val done: Boolean = false
)

@Serializable
data class MilestoneItem(
    val id: String,
    val title: String,
    val targetDate: String, // YYYY-MM-DD
    val done: Boolean = false
)

@Serializable
data class MeetingNoteItem(
    val id: String,
    val date: String, // YYYY-MM-DD
    val title: String,
    val content: String = ""
)

@Serializable
data class Project(
    val id: String,
    val name: String,
    val description: String = "",
    val color: String = "#2563EB",
    val category: String = "project", // "project" | "personal"
    val status: String = "active",    // "active" | "on_hold" | "completed" | "archived"
    val milestones: List<MilestoneItem> = emptyList(),
    val meetingNotes: List<MeetingNoteItem> = emptyList(),
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class RescheduleEntry(
    val fromDate: String? = null,
    val toDate: String,
    val reason: String = "",
    val at: String
)

@Serializable
data class TaskItem(
    val id: String,
    val projectId: String? = "personal",
    val title: String,
    val notes: String = "",
    val status: String = "todo",       // "todo" | "in_progress" | "blocked" | "done"
    val priority: String = "medium",   // "low" | "medium" | "high" | "urgent"
    val progress: Int = 0,
    val scheduledDate: String? = null,
    val dueDate: String? = null,
    val isInbox: Boolean = false,
    val estimatedMinutes: Int = 30,
    val actualMinutes: Int = 0,
    val timeBlockStart: String? = null, // HH:mm
    val reminderAt: String? = null,     // YYYY-MM-DDTHH:mm
    val recurrence: String = "none",    // "none" | "daily" | "weekly" | "monthly"
    val tags: List<String> = emptyList(),
    val eisenhower: String = "schedule", // "do_now" | "schedule" | "delegate" | "eliminate"
    val links: List<String> = emptyList(),
    val subtasks: List<SubtaskItem> = emptyList(),
    val rescheduleHistory: List<RescheduleEntry> = emptyList(),
    val createdAt: String,
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class WorkspaceSettings(
    val dailyReviewEnabled: Boolean = true,
    val dailyReviewTime: String = "17:30",
    val morningPlanTime: String = "08:30",
    val dailyCapacityMinutes: Int = 480,
    val pomodoroMinutes: Int = 25,
    val autoSyncIntervalMinutes: Int = 5,
    val theme: String = "light", // "light" | "dark"
    val updatedAt: String
)

@Serializable
data class WorkspaceData(
    val schemaVersion: Int = 1,
    val updatedAt: String,
    val projects: List<Project> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val settings: WorkspaceSettings
)

@Serializable
data class OAuthConfig(
    val clientId: String,
    val clientSecret: String
)

@Serializable
data class StoredTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiryDateMillis: Long = 0L,
    val email: String? = null
)

@Serializable
data class CloudAuthSession(
    val uid: String,
    val email: String? = null,
    val idToken: String,
    val refreshToken: String,
    val expiryDateMillis: Long = 0L
)

data class DailyLog(
    val date: String,
    val updatedAt: String,
    val device: String = "android",
    val doneSection: String = "",
    val statusSection: String = "",
    val planSection: String = ""
)

data class DriveSyncStatus(
    val connected: Boolean = false,
    val accountEmail: String? = null,
    val lastSyncedAt: String? = null,
    val syncing: Boolean = false,
    val pendingSync: Boolean = false,
    val error: String? = null
)
