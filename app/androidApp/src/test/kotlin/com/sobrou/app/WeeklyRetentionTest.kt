package com.sobrou.app

import com.sobrou.app.data.backup.WeeklyRetention
import com.sobrou.app.data.backup.WeeklyRetention.Copy
import org.junit.Assert.*
import org.junit.Test

class WeeklyRetentionTest {
    private val history = (1..15).map { Copy("file-$it", "hash-$it") }

    @Test fun onlyApprovedLimitsDeleteVerifiedOlderFiles() {
        for (limit in listOf(4, 8, 12)) {
            val deleted = mutableListOf<Copy>()
            val kept = WeeklyRetention.prune(history, limit, { true }, deleted::add)
            assertEquals(history.takeLast(limit), kept)
            assertEquals(history.dropLast(limit), deleted)
        }
    }

    @Test fun defaultInvalidDuplicateAndShortHistoryDoNothing() {
        for ((records, limit) in listOf(history to 0, history to -1, history to 7,
            history.take(4) to 4, (history + history.first()) to 8)) {
            assertEquals(records, WeeklyRetention.prune(records, limit, { error("read") }, { error("delete") }))
        }
    }

    @Test fun changedFilesAndMissingRecentBackupStopCleanup() {
        for (changed in listOf(history.first(), history.last())) {
            assertEquals(history, WeeklyRetention.prune(history, 4, { it != changed }, { error("delete") }))
        }
    }

    @Test fun failedDeletionRemainsTracked() {
        val result = WeeklyRetention.prune(history, 8, { true }, { it == history.first() })
        assertEquals(history.drop(1), result)
    }
}
