package com.workhub.android.model

import kotlinx.serialization.Serializable

@Serializable
data class Project(
    val id: String,
    val name: String,
    val description: String = "",
    val color: String = "#3B82F6",
    val category: String = "project", // "project" | "personal"
    val status: String = "active",    // "active" | "on_hold" | "completed" | "archived"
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
    val rescheduleHistory: List<RescheduleEntry> = emptyList(),
    val createdAt: String,
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class WorkspaceSettings(
    val dailyReviewEnabled: Boolean = true,
    val dailyReviewTime: String = "17:30",
    val autoSyncIntervalMinutes: Int = 5,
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
    val error: String? = null
)
