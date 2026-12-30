package com.workhub.android.data

import android.content.Context
import com.workhub.android.model.DailyLog
import com.workhub.android.model.OAuthConfig
import com.workhub.android.model.StoredTokens
import com.workhub.android.model.WorkspaceData
import com.workhub.android.sync.SyncEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class LocalRepository(context: Context) {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val rootDir = File(context.filesDir, "workhub-data").apply { mkdirs() }
    private val logsDir = File(rootDir, "daily-logs").apply { mkdirs() }
    private val workspaceFile = File(rootDir, "workspace.json")
    private val oauthConfigFile = File(rootDir, "oauth-config.json")
    private val tokensFile = File(rootDir, "oauth-tokens.json")
    private val cloudSessionFile = File(rootDir, "cloud-session.json")
    private val pendingSyncFile = File(rootDir, "pending-sync.flag")

    fun hasPendingSync(): Boolean = pendingSyncFile.exists()

    fun setPendingSync(pending: Boolean) {
        if (pending) {
            pendingSyncFile.writeText(SyncEngine.nowIsoInstant(), Charsets.UTF_8)
        } else if (pendingSyncFile.exists()) {
            pendingSyncFile.delete()
        }
    }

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

    fun exportWorkspaceJson(): String = json.encodeToString(readWorkspace())

    fun importAndMergeWorkspaceJson(rawJson: String): WorkspaceData {
        val remote = json.decodeFromString<WorkspaceData>(rawJson)
        val merged = SyncEngine.mergeWorkspaces(readWorkspace(), remote)
        return writeWorkspace(merged)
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

    fun readOAuthConfig(): OAuthConfig? {
        if (!oauthConfigFile.exists()) return null
        return runCatching {
            json.decodeFromString<OAuthConfig>(oauthConfigFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun writeOAuthConfig(config: OAuthConfig) {
        oauthConfigFile.writeText(json.encodeToString(config), Charsets.UTF_8)
    }

    fun readTokens(): StoredTokens? {
        if (!tokensFile.exists()) return null
        return runCatching {
            json.decodeFromString<StoredTokens>(tokensFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun writeTokens(tokens: StoredTokens) {
        tokensFile.writeText(json.encodeToString(tokens), Charsets.UTF_8)
    }

    fun clearTokens() {
        if (tokensFile.exists()) tokensFile.delete()
    }

    fun readCloudSession(): com.workhub.android.model.CloudAuthSession? {
        if (!cloudSessionFile.exists()) return null
        return runCatching {
            json.decodeFromString<com.workhub.android.model.CloudAuthSession>(cloudSessionFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun writeCloudSession(session: com.workhub.android.model.CloudAuthSession) {
        cloudSessionFile.writeText(json.encodeToString(session), Charsets.UTF_8)
    }

    fun clearCloudSession() {
        if (cloudSessionFile.exists()) cloudSessionFile.delete()
    }
}
