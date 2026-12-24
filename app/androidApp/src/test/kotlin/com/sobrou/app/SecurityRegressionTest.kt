package com.sobrou.app

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import com.sobrou.app.data.local.SobrouDatabase
import com.sobrou.app.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class SecurityRegressionTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Test
    fun updateNetworkWithoutBackupAndPrivateProviders() {
        val flags =
            PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS or
                PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
        val info = app.packageManager.getPackageInfo(app.packageName, flags)
        assertTrue(info.requestedPermissions.orEmpty().contains(android.Manifest.permission.INTERNET))
        assertFalse(info.requestedPermissions.orEmpty().contains(android.Manifest.permission.REQUEST_INSTALL_PACKAGES))
        assertEquals(0, app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        assertEquals(0, app.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
        assertTrue(info.providers.orEmpty().none { it.exported })
        assertTrue(info.services.orEmpty().all {
            !it.exported || (it.name == "androidx.work.impl.background.systemjob.SystemJobService" &&
                it.permission == "android.permission.BIND_JOB_SERVICE") ||
                (it.name == "androidx.glance.appwidget.GlanceRemoteViewsService" &&
                    it.permission == "android.permission.BIND_REMOTEVIEWS")
        })
        assertTrue(info.receivers.orEmpty().all { !it.exported || (it.permission == "android.permission.DUMP") })
    }

    @Test
    fun launcherIgnoresUnrequestedFinancialExtras() =
        runBlocking {
            val dao = (app as SobrouApplication).database.dao()
            val month =
                java.time.YearMonth
                    .now()
                    .toString()
            val before = dao.budget(month).first()
            val rows = dao.expenses(0, 100000).first()
            val intent =
                Intent(app, MainActivity::class.java)
                    .putExtra("amountCents", 9900L)
                    .putExtra("limitCents", 5500L)
                    .putExtra("categoryId", 1L)
                    .putExtra("note", "Exemplo")
            val controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
            try {
                assertEquals(before, dao.budget(month).first())
                assertEquals(rows, dao.expenses(0, 100000).first())
            } finally {
                controller.pause().stop().destroy()
            }
        }

    private fun isolated(block: suspend (SobrouDatabase, ExpenseRepository) -> Unit) =
        runBlocking {
            val db =
                Room
                    .inMemoryDatabaseBuilder(app, SobrouDatabase::class.java)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            try {
                block(db, ExpenseRepository(db))
            } finally {
                db.close()
            }
        }

    @Test
    fun notesRemainLiteralAndCategoriesStayIntact() =
        isolated { db, repo ->
            val note = "Café d'água 100% — R$ 2,50 & <teste> ☕"
            repo.add(250, 1, 100, note)
            assertEquals(
                note,
                db
                    .dao()
                    .expenses(100, 101)
                    .first()
                    .single()
                    .note,
            )
            assertEquals(
                8,
                db
                    .dao()
                    .categories()
                    .first()
                    .size,
            )
        }

    @Test
    fun rejectsOversizedNotesAndKeepsLegacyText() =
        isolated { db, repo ->
            val longNote = "a".repeat(501)
            assertFailsWith<IllegalArgumentException> { repo.add(1, 1, 100, longNote) }
            val old =
                com.sobrou.app.data.local
                    .ExpenseEntity(100, 1, 100, longNote, id = 1)
            db.dao().insert(old)
            repo.edit(old, 200, 1, 100, longNote)
            assertEquals(
                longNote,
                db
                    .dao()
                    .expenses(100, 101)
                    .first()
                    .single()
                    .note,
            )
            repo.add(1, 1, 101, "b".repeat(500))
            assertEquals(
                "b".repeat(500),
                db
                    .dao()
                    .expenses(101, 102)
                    .first()
                    .single()
                    .note,
            )
        }

    @Test
    fun invalidEditsPreserveOriginal() =
        isolated { db, repo ->
            repo.add(250, 1, 100, "Original")
            val rows = db.dao().expenses(100, 101)
            val original = rows.first().single()
            assertFailsWith<IllegalArgumentException> { repo.edit(original, -5, 1, 100, "") }
            assertFailsWith<SQLiteConstraintException> { repo.edit(original, 100, 999, 100, "") }
            assertEquals(original, rows.first().single())
        }

    @Test
    fun undoCannotOverwriteOrDuplicateAnExistingRecord() =
        isolated { db, repo ->
            repo.add(350, 1, 100, "Original")
            val rows = db.dao().expenses(100, 101)
            val original = rows.first().single()
            repo.delete(original)
            repo.restore(original)
            assertFailsWith<SQLiteConstraintException> { repo.restore(original) }
            assertEquals(original, rows.first().single())
        }

    @Test
    fun overflowDuringMonthChangePreservesBothMonths() =
        isolated { db, repo ->
            repo.add(1, 1, 100, "")
            repo.add(Long.MAX_VALUE, 2, 150, "")
            val rows = db.dao().expenses(100, 151)
            val before = rows.first()
            val original = before.single { it.dateEpochDay == 100L }
            assertFailsWith<ArithmeticException> { repo.edit(original, 1, 1, 150, "") }
            assertEquals(before, rows.first())
        }
}
