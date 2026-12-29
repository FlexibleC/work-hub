package com.workhub.android.sync

import com.workhub.android.model.DailyLog
import com.workhub.android.model.RescheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncEngineTest {
    @Test
    fun mergeWorkspacesKeepsNewerUpdatesAndMergesRescheduleHistory() {
        val base = SyncEngine.createDefaultWorkspace()
        val local = base.copy(
            tasks = base.tasks.map {
                it.copy(
                    progress = 40,
                    updatedAt = "2026-12-28T10:00:00Z",
                    rescheduleHistory = listOf(
                        RescheduleEntry("2026-12-27", "2026-12-28", "Lý do 1", "2026-12-27T17:00:00Z")
                    )
                )
            }
        )
        val remote = base.copy(
            tasks = base.tasks.map {
                it.copy(
                    progress = 90,
                    updatedAt = "2026-12-28T12:00:00Z",
                    rescheduleHistory = listOf(
                        RescheduleEntry("2026-12-28", "2026-12-29", "Lý do 2", "2026-12-28T11:30:00Z")
                    )
                )
            }
        )

        val merged = SyncEngine.mergeWorkspaces(local, remote)
        val task = merged.tasks.first()
        assertEquals(90, task.progress)
        assertEquals(2, task.rescheduleHistory.size)
    }

    @Test
    fun dailyLogMarkdownRoundtripPreservesSections() {
        val log = DailyLog(
            date = "2026-12-28",
            updatedAt = "2026-12-28T17:30:00Z",
            device = "android",
            doneSection = "- Hoàn thành module đồng bộ",
            statusSection = "- Đang kiểm thử thông báo",
            planSection = "- Cài lên máy thật"
        )
        val md = SyncEngine.serializeDailyLogMarkdown(log)
        val parsed = SyncEngine.parseDailyLogMarkdown("2026-12-28", md)
        assertEquals(log.doneSection, parsed.doneSection)
        assertEquals(log.statusSection, parsed.statusSection)
        assertEquals(log.planSection, parsed.planSection)
        assertEquals(log.updatedAt, parsed.updatedAt)
    }
}
