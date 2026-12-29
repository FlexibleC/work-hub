package com.workhub.android.sync

import com.workhub.android.model.DailyLog
import com.workhub.android.model.Project
import com.workhub.android.model.RescheduleEntry
import com.workhub.android.model.TaskItem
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
            projects = listOf(
                Project(
                    id = "personal",
                    name = "Công việc cá nhân",
                    description = "Các đầu việc cá nhân, tài chính, sức khỏe và gia đình",
                    color = "#10B981",
                    category = "personal",
                    status = "active",
                    updatedAt = now,
                    deleted = false
                ),
                Project(
                    id = "proj-sample-1",
                    name = "Dự án mẫu #1",
                    description = "Ví dụ một dự án bạn đang tham gia — có thể đổi tên hoặc xóa",
                    color = "#3B82F6",
                    category = "project",
                    status = "active",
                    updatedAt = now,
                    deleted = false
                )
            ),
            tasks = listOf(
                TaskItem(
                    id = "task-welcome-1",
                    projectId = "proj-sample-1",
                    title = "Thiết lập kết nối Google Drive để đồng bộ Windows & Android",
                    notes = "Vào tab Cài đặt -> Đăng nhập Google để bắt đầu đồng bộ thư mục WorkHub/.",
                    status = "in_progress",
                    priority = "high",
                    progress = 30,
                    scheduledDate = today,
                    dueDate = today,
                    rescheduleHistory = emptyList(),
                    createdAt = now,
                    updatedAt = now,
                    deleted = false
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
        val projects = LinkedHashMap<String, Project>()
        local.projects.forEach { projects[it.id] = it }
        remote.projects.forEach { p ->
            val existing = projects[p.id]
            if (existing == null || isNewer(p.updatedAt, existing.updatedAt)) {
                projects[p.id] = p
            }
        }

        val tasks = LinkedHashMap<String, TaskItem>()
        local.tasks.forEach { tasks[it.id] = it }
        remote.tasks.forEach { t ->
            val existing = tasks[t.id]
            if (existing == null) {
                tasks[t.id] = t
            } else {
                val winner = if (isNewer(t.updatedAt, existing.updatedAt)) t else existing
                tasks[t.id] = winner.copy(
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
            projects = projects.values.toList(),
            tasks = tasks.values.toList(),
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
