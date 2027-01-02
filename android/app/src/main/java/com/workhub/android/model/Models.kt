package com.workhub.android.model

import kotlinx.serialization.Serializable

@Serializable
data class Space(
    val id: String,
    val name: String,
    val icon: String = "🚀",
    val color: String = "#2563EB",
    val description: String = "",
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class CustomFieldDef(
    val id: String,
    val name: String,
    val type: String = "text", // "text" | "number" | "currency" | "dropdown" | "checkbox" | "url"
    val options: List<String> = emptyList(),
    val projectId: String? = null,
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class GoalTarget(
    val id: String,
    val title: String,
    val type: String = "number", // "number" | "currency" | "boolean" | "tasks"
    val currentValue: Double = 0.0,
    val targetValue: Double = 100.0,
    val unit: String = "",
    val linkedTaskIds: List<String> = emptyList()
)

@Serializable
data class Goal(
    val id: String,
    val title: String,
    val description: String = "",
    val spaceId: String? = null,
    val dueDate: String? = null,
    val color: String = "#7C3AED",
    val targets: List<GoalTarget> = emptyList(),
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class DocPage(
    val id: String,
    val title: String,
    val content: String = "",
    val spaceId: String? = null,
    val projectId: String? = null,
    val pinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class Sprint(
    val id: String,
    val name: String,
    val goal: String = "",
    val startDate: String,
    val endDate: String,
    val status: String = "planned", // "planned" | "active" | "completed"
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class TaskTemplate(
    val id: String,
    val name: String,
    val defaultTitle: String,
    val defaultNotes: String = "",
    val defaultPriority: String = "medium",
    val defaultEstimatedMinutes: Int = 30,
    val defaultStoryPoints: Int = 0,
    val defaultTags: List<String> = emptyList(),
    val defaultSubtasks: List<String> = emptyList(),
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: String = "status_changed", // "status_changed" | "priority_changed" | "all_subtasks_done" | "task_created"
    val triggerValue: String = "",
    val action: String = "set_priority",    // "add_tag" | "set_priority" | "set_status" | "add_comment"
    val actionValue: String = "",
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class TimeEntry(
    val id: String,
    val taskId: String,
    val date: String,
    val minutes: Int,
    val note: String = "",
    val createdAt: String
)

@Serializable
data class TaskComment(
    val id: String,
    val text: String,
    val author: String = "Tôi",
    val createdAt: String,
    val isSystem: Boolean = false
)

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
    val spaceId: String? = null,
    val name: String,
    val description: String = "",
    val color: String = "#2563EB",
    val category: String = "project", // "project" | "personal"
    val status: String = "active",    // "active" | "on_hold" | "completed" | "archived"
    val lists: List<String> = emptyList(),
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
    val listName: String? = null,
    val sprintId: String? = null,
    val title: String,
    val notes: String = "",
    val status: String = "todo",       // "todo" | "in_progress" | "blocked" | "done"
    val priority: String = "medium",   // "low" | "medium" | "high" | "urgent"
    val progress: Int = 0,
    val startDate: String? = null,
    val scheduledDate: String? = null,
    val dueDate: String? = null,
    val isInbox: Boolean = false,
    val estimatedMinutes: Int = 30,
    val actualMinutes: Int = 0,
    val storyPoints: Int = 0,
    val timeBlockStart: String? = null, // HH:mm
    val reminderAt: String? = null,     // YYYY-MM-DDTHH:mm
    val recurrence: String = "none",    // "none" | "daily" | "weekly" | "monthly"
    val tags: List<String> = emptyList(),
    val eisenhower: String = "schedule", // "do_now" | "schedule" | "delegate" | "eliminate"
    val links: List<String> = emptyList(),
    val subtasks: List<SubtaskItem> = emptyList(),
    val blockedBy: List<String> = emptyList(),
    val customFields: Map<String, String> = emptyMap(),
    val comments: List<TaskComment> = emptyList(),
    val assigneeEmail: String? = null,
    val assigneeName: String? = null,
    val googleCalendarEventId: String? = null,
    val completedAt: String? = null,
    val rescheduleHistory: List<RescheduleEntry> = emptyList(),
    val createdAt: String,
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class CalendarEventItem(
    val id: String,
    val title: String,
    val date: String,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val description: String = "",
    val source: String = "google", // "google" | "workhub"
    val externalId: String? = null,
    val linkedTaskId: String? = null,
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class TeamMember(
    val id: String,
    val name: String,
    val email: String,
    val role: String = "editor", // "owner" | "editor" | "viewer"
    val color: String = "#2563EB",
    val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class WhiteboardNode(
    val id: String,
    val label: String,
    val x: Float = 120f,
    val y: Float = 120f,
    val color: String = "#7C3AED",
    val parentId: String? = null,
    val linkedTaskId: String? = null,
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
    val geminiApiKey: String = "",
    val googleCalendarIcalUrl: String = "",
    val googleCalendarAccessToken: String = "",
    val updatedAt: String
)

@Serializable
data class WorkspaceData(
    val schemaVersion: Int = 1,
    val updatedAt: String,
    val spaces: List<Space> = emptyList(),
    val projects: List<Project> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val customFields: List<CustomFieldDef> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val docs: List<DocPage> = emptyList(),
    val sprints: List<Sprint> = emptyList(),
    val templates: List<TaskTemplate> = emptyList(),
    val automations: List<AutomationRule> = emptyList(),
    val timeEntries: List<TimeEntry> = emptyList(),
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val teamMembers: List<TeamMember> = emptyList(),
    val whiteboardNodes: List<WhiteboardNode> = emptyList(),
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
