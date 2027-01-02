package com.workhub.android.sync

import com.workhub.android.model.AutomationRule
import com.workhub.android.model.CustomFieldDef
import com.workhub.android.model.DailyLog
import com.workhub.android.model.DocPage
import com.workhub.android.model.Goal
import com.workhub.android.model.Project
import com.workhub.android.model.RescheduleEntry
import com.workhub.android.model.Space
import com.workhub.android.model.Sprint
import com.workhub.android.model.TaskComment
import com.workhub.android.model.TaskItem
import com.workhub.android.model.TaskTemplate
import com.workhub.android.model.TimeEntry
import com.workhub.android.model.WorkspaceData
import com.workhub.android.model.WorkspaceSettings
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object SyncEngine {
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayIsoDate(): String = LocalDate.now().format(isoDateFormatter)

    fun nowIsoInstant(): String = Instant.now().toString()

    fun addDays(baseIso: String, days: Long): String =
        LocalDate.parse(baseIso, isoDateFormatter).plusDays(days).format(isoDateFormatter)

    fun createDefaultWorkspace(): WorkspaceData {
        val now = nowIsoInstant()
        val today = todayIsoDate()
        return WorkspaceData(
            schemaVersion = 1,
            updatedAt = now,
            spaces = listOf(
                Space(
                    id = "space-work",
                    name = "Công việc & Dự án",
                    icon = "🚀",
                    color = "#2563EB",
                    description = "Không gian quản lý các dự án chuyên môn và khách hàng",
                    updatedAt = now
                ),
                Space(
                    id = "space-personal",
                    name = "Cá nhân & Gia đình",
                    icon = "🏠",
                    color = "#10B981",
                    description = "Mục tiêu cá nhân, sức khỏe, tài chính và học tập",
                    updatedAt = now
                )
            ),
            projects = listOf(
                Project(
                    id = "personal",
                    spaceId = "space-personal",
                    name = "Công việc cá nhân",
                    description = "Các đầu việc cá nhân, tài chính, sức khỏe và gia đình",
                    color = "#10B981",
                    category = "personal",
                    status = "active",
                    lists = listOf("Chung", "Tài chính", "Sức khỏe"),
                    updatedAt = now,
                    deleted = false
                ),
                Project(
                    id = "proj-sample-1",
                    spaceId = "space-work",
                    name = "Dự án mẫu #1",
                    description = "Ví dụ một dự án bạn đang tham gia — có thể đổi tên hoặc xóa",
                    color = "#3B82F6",
                    category = "project",
                    status = "active",
                    lists = listOf("Backlog", "Đang triển khai", "Nghiệm thu"),
                    updatedAt = now,
                    deleted = false
                )
            ),
            tasks = listOf(
                TaskItem(
                    id = "task-welcome-1",
                    projectId = "proj-sample-1",
                    listName = "Đang triển khai",
                    title = "Thiết lập kết nối Cloud-First để đồng bộ Windows & Android",
                    notes = "Vào tab Cài đặt -> Đăng nhập Google Cloud để bắt đầu đồng bộ tức thời.",
                    status = "in_progress",
                    priority = "high",
                    progress = 30,
                    startDate = today,
                    scheduledDate = today,
                    dueDate = today,
                    storyPoints = 3,
                    rescheduleHistory = emptyList(),
                    createdAt = now,
                    updatedAt = now,
                    deleted = false
                )
            ),
            customFields = listOf(
                CustomFieldDef(
                    id = "cf-client",
                    name = "Khách hàng / Đối tác",
                    type = "text",
                    updatedAt = now
                ),
                CustomFieldDef(
                    id = "cf-budget",
                    name = "Ngân sách (VNĐ)",
                    type = "currency",
                    updatedAt = now
                )
            ),
            templates = listOf(
                TaskTemplate(
                    id = "tpl-meeting-followup",
                    name = "Biên bản & Hành động sau họp",
                    defaultTitle = "Tổng hợp biên bản họp & phân rã đầu việc",
                    defaultNotes = "Ghi nhận quyết định chính, đầu mối phụ trách và hạn chót.",
                    defaultPriority = "high",
                    defaultEstimatedMinutes = 30,
                    defaultStoryPoints = 2,
                    defaultTags = listOf("họp", "follow-up"),
                    defaultSubtasks = listOf("Gửi tóm tắt biên bản", "Cập nhật deadline các đầu việc", "Nhắc lịch review"),
                    updatedAt = now
                )
            ),
            automations = listOf(
                AutomationRule(
                    id = "auto-blocked-urgent",
                    name = "Khi việc bị vướng → nâng ưu tiên Khẩn cấp",
                    enabled = true,
                    trigger = "status_changed",
                    triggerValue = "blocked",
                    action = "set_priority",
                    actionValue = "urgent",
                    updatedAt = now
                ),
                AutomationRule(
                    id = "auto-subtasks-done",
                    name = "Khi xong toàn bộ việc con → tự hoàn thành Task",
                    enabled = true,
                    trigger = "all_subtasks_done",
                    triggerValue = "true",
                    action = "set_status",
                    actionValue = "done",
                    updatedAt = now
                )
            ),
            settings = WorkspaceSettings(
                dailyReviewEnabled = true,
                dailyReviewTime = "17:30",
                autoSyncIntervalMinutes = 5,
                updatedAt = now
            )
        )
    }

    private fun parseEpochMillis(iso: String): Long =
        runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)

    private fun isNewer(a: String, b: String): Boolean =
        parseEpochMillis(a) > parseEpochMillis(b)

    private fun <T> mergeLww(
        local: List<T>,
        remote: List<T>,
        idSelector: (T) -> String,
        updatedAtSelector: (T) -> String
    ): List<T> {
        val map = LinkedHashMap<String, T>()
        local.forEach { map[idSelector(it)] = it }
        remote.forEach { item ->
            val id = idSelector(item)
            val existing = map[id]
            if (existing == null || isNewer(updatedAtSelector(item), updatedAtSelector(existing))) {
                map[id] = item
            }
        }
        return map.values.toList()
    }

    private fun mergeComments(a: List<TaskComment>, b: List<TaskComment>): List<TaskComment> {
        val map = LinkedHashMap<String, TaskComment>()
        for (c in a + b) map.putIfAbsent(c.id, c)
        return map.values.sortedBy { parseEpochMillis(it.createdAt) }
    }

    private fun mergeTimeEntries(a: List<TimeEntry>, b: List<TimeEntry>): List<TimeEntry> {
        val map = LinkedHashMap<String, TimeEntry>()
        for (e in a + b) map.putIfAbsent(e.id, e)
        return map.values.sortedByDescending { parseEpochMillis(it.createdAt) }
    }

    private fun mergeRescheduleHistory(
        a: List<RescheduleEntry>,
        b: List<RescheduleEntry>
    ): List<RescheduleEntry> {
        val map = LinkedHashMap<String, RescheduleEntry>()
        for (item in a + b) {
            val key = "${item.at}|${item.fromDate.orEmpty()}|${item.toDate}"
            map.putIfAbsent(key, item)
        }
        return map.values.sortedBy { parseEpochMillis(it.at) }
    }

    fun mergeWorkspaces(local: WorkspaceData, remote: WorkspaceData): WorkspaceData {
        val spaces = mergeLww(local.spaces, remote.spaces, { it.id }, { it.updatedAt })
        val projects = mergeLww(local.projects, remote.projects, { it.id }, { it.updatedAt })
        val customFields = mergeLww(local.customFields, remote.customFields, { it.id }, { it.updatedAt })
        val goals = mergeLww(local.goals, remote.goals, { it.id }, { it.updatedAt })
        val docs = mergeLww(local.docs, remote.docs, { it.id }, { it.updatedAt })
        val sprints = mergeLww(local.sprints, remote.sprints, { it.id }, { it.updatedAt })
        val templates = mergeLww(local.templates, remote.templates, { it.id }, { it.updatedAt })
        val automations = mergeLww(local.automations, remote.automations, { it.id }, { it.updatedAt })
        val timeEntries = mergeTimeEntries(local.timeEntries, remote.timeEntries)
        val calendarEvents = mergeLww(local.calendarEvents, remote.calendarEvents, { it.id }, { it.updatedAt })
        val teamMembers = mergeLww(local.teamMembers, remote.teamMembers, { it.id }, { it.updatedAt })
        val whiteboardNodes = mergeLww(local.whiteboardNodes, remote.whiteboardNodes, { it.id }, { it.updatedAt })

        val tasks = LinkedHashMap<String, TaskItem>()
        local.tasks.forEach { tasks[it.id] = it }
        remote.tasks.forEach { t ->
            val existing = tasks[t.id]
            if (existing == null) {
                tasks[t.id] = t
            } else {
                val winner = if (isNewer(t.updatedAt, existing.updatedAt)) t else existing
                tasks[t.id] = winner.copy(
                    comments = mergeComments(existing.comments, t.comments),
                    rescheduleHistory = mergeRescheduleHistory(
                        existing.rescheduleHistory,
                        t.rescheduleHistory
                    )
                )
            }
        }

        val settings = if (isNewer(remote.settings.updatedAt, local.settings.updatedAt)) {
            remote.settings
        } else {
            local.settings
        }

        val updatedAt = if (isNewer(remote.updatedAt, local.updatedAt)) {
            remote.updatedAt
        } else {
            local.updatedAt
        }

        return WorkspaceData(
            schemaVersion = 1,
            updatedAt = updatedAt,
            spaces = spaces,
            projects = projects,
            tasks = tasks.values.toList(),
            customFields = customFields,
            goals = goals,
            docs = docs,
            sprints = sprints,
            templates = templates,
            automations = automations,
            timeEntries = timeEntries,
            calendarEvents = calendarEvents,
            teamMembers = teamMembers,
            whiteboardNodes = whiteboardNodes,
            settings = settings
        )
    }

    fun serializeDailyLogMarkdown(log: DailyLog): String {
        val done = log.doneSection.trim().ifEmpty { "- (Chưa ghi chú)" }
        val status = log.statusSection.trim().ifEmpty { "- (Không có vướng mắc)" }
        val plan = log.planSection.trim().ifEmpty { "- (Chưa lên kế hoạch)" }
        return buildString {
            appendLine("---")
            appendLine("date: ${log.date}")
            appendLine("updatedAt: ${log.updatedAt}")
            appendLine("device: ${log.device.ifBlank { "android" }}")
            appendLine("---")
            appendLine()
            appendLine("# Nhật ký công việc - ${log.date}")
            appendLine()
            appendLine("## Nội dung đã thực hiện")
            appendLine(done)
            appendLine()
            appendLine("## Thực trạng & Vướng mắc")
            appendLine(status)
            appendLine()
            appendLine("## Kế hoạch & Lịch ngày mai")
            appendLine(plan)
        }
    }

    fun parseDailyLogMarkdown(dateFallback: String, markdown: String): DailyLog {
        var date = dateFallback
        var updatedAt = Instant.EPOCH.toString()
        var device = "unknown"
        var body = markdown

        val fmRegex = Regex("^---\\r?\\n([\\s\\S]*?)\\r?\\n---\\r?\\n?([\\s\\S]*)$")
        val fmMatch = fmRegex.find(markdown)
        if (fmMatch != null) {
            fmMatch.groupValues[1].lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx != -1) {
                    val key = line.substring(0, idx).trim()
                    val value = line.substring(idx + 1).trim()
                    when (key) {
                        "date" -> if (value.isNotEmpty()) date = value
                        "updatedAt" -> if (value.isNotEmpty()) updatedAt = value
                        "device" -> if (value.isNotEmpty()) device = value
                    }
                }
            }
            body = fmMatch.groupValues[2]
        }

        fun extractSection(heading: String): String {
            val escaped = Regex.escape(heading)
            val regex = Regex("##\\s+$escaped\\r?\\n([\\s\\S]*?)(?=\\r?\\n##\\s+|$)")
            return regex.find(body)?.groupValues?.get(1)?.trim().orEmpty()
        }

        return DailyLog(
            date = date,
            updatedAt = updatedAt,
            device = device,
            doneSection = extractSection("Nội dung đã thực hiện"),
            statusSection = extractSection("Thực trạng & Vướng mắc"),
            planSection = extractSection("Kế hoạch & Lịch ngày mai")
        )
    }

    fun mergeDailyLogs(local: DailyLog?, remote: DailyLog?): DailyLog? {
        if (local == null) return remote
        if (remote == null) return local
        return if (isNewer(remote.updatedAt, local.updatedAt)) remote else local
    }
}
