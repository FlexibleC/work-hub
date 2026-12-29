package com.workhub.android.data

import android.content.Context
import com.workhub.android.model.DailyLog
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.SyncEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class LocalRepository(context: Context) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val rootDir = File(context.filesDir, "workhub-data").apply { mkdirs() }
    private val logsDir = File(rootDir, "daily-logs").apply { mkdirs() }
    private val workspaceFile = File(rootDir, "workspace.json")

    fun readWorkspace(): WorkspaceData {
        if (!workspaceFile.exists()) {
            val initial = SyncEngine.createDefaultWorkspace()
            writeWorkspace(initial)
            return initial
        }
        return runCatching {
            json.decodeFromString<WorkspaceData>(workspaceFile.readText(Charsets.UTF_8))
        }.getOrElse {
            val fallback = SyncEngine.createDefaultWorkspace()
            writeWorkspace(fallback)
            fallback
        }
    }

    fun writeWorkspace(data: WorkspaceData): WorkspaceData {
        workspaceFile.writeText(json.encodeToString(data), Charsets.UTF_8)
        return data
    }

    fun listDailyLogDates(): List<String> {
        val pattern = Regex("^\\d{4}-\\d{2}-\\d{2}\\.md$")
        return logsDir.listFiles()
            ?.map { it.name }
            ?.filter { pattern.matches(it) }
            ?.map { it.removeSuffix(".md") }
            ?.sortedDescending()
            .orEmpty()
    }

    fun readDailyLog(date: String): DailyLog? {
        val file = File(logsDir, "$date.md")
        if (!file.exists()) return null
        return SyncEngine.parseDailyLogMarkdown(date, file.readText(Charsets.UTF_8))
    }

    fun writeDailyLog(log: DailyLog): DailyLog {
        val normalized = log.copy(
            updatedAt = log.updatedAt.ifBlank { SyncEngine.nowIsoInstant() },
            device = log.device.ifBlank { "android" }
        )
        val file = File(logsDir, "${normalized.date}.md")
        file.writeText(SyncEngine.serializeDailyLogMarkdown(normalized), Charsets.UTF_8)
        return normalized
    }
}
