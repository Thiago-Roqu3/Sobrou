package com.sobrou.app

import android.content.ContentValues
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sobrou.app.data.backup.*
import com.sobrou.app.data.local.*
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.data.repository.Plans
import com.sobrou.app.widget.*
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.*
import java.util.*

@RunWith(AndroidJUnit4::class)
class BetaDeviceTest {
    private val app get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SobrouApplication)
        .also { assumeTrue(it.packageName.endsWith(".isolatedtests")) }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun portableFiles() = runBlocking {
        val application = app
        val dao = application.database.dao()
        val now = LocalDate.now()
        val marker = "Curso-" + UUID.randomUUID()
        val row = ExpenseEntity(300, 1, now.toEpochDay(), marker)
        val id = dao.insert(row)
        val resolver = application.contentResolver
        val files = mutableListOf<android.net.Uri>()
        fun file(ext: String): android.net.Uri {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "test-${UUID.randomUUID()}.$ext")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            return requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)).also { files.add(it) }
        }
        val password = UUID.randomUUID().toString().toCharArray()
        try {
            val key = Archive.material(password)
            val backup = file("sobrou")
            Archive.write(application, backup, key)
            val bytes = Archive.read(application, backup)
            assertFalse(bytes.toString(Charsets.UTF_8).contains(marker))
            val decoded = Archive.open(bytes, password)
            assertArrayEquals(Archive.snapshot(application), decoded)
            val weekly = file("sobrou")
            Archive.configure(application, weekly, key)
            assertNull(application.settings.data.first()[WeeklyRetention.count])
            for (limit in listOf(4, 8, 12, 0)) {
                WeeklyRetention.select(application, limit)
                assertEquals(limit, application.settings.data.first()[WeeklyRetention.count])
            }
            Archive.weekly(application) { it }
            val second = Archive.read(application, weekly)
            assertFalse(bytes.contentEquals(second))
            assertArrayEquals(decoded, Archive.open(second, password))
            assertArrayEquals(bytes, Archive.read(application, backup))
            val copies = (1..6).map {
                val uri = file("sobrou")
                requireNotNull(resolver.openOutputStream(uri)).use { stream -> stream.write(second) }
                WeeklyRetention.Copy(uri.toString(), WeeklyRetention.digest(second))
            }
            val retained = WeeklyRetention.prune(copies, 4, { copy ->
                WeeklyRetention.digest(Archive.read(application, android.net.Uri.parse(copy.id))) == copy.hash
            }, { copy -> resolver.delete(android.net.Uri.parse(copy.id), null, null) == 1 })
            assertEquals(copies.takeLast(4), retained)
            assertArrayEquals(bytes, Archive.read(application, backup))
            WeeklyRetention.select(application, 4)
            Archive.disable(application)
            assertNull(application.settings.data.first()[WeeklyRetention.count])
            key.fill(0)
            val csv = file("csv")
            val pdf = file("pdf")
            val labels = List(13) { "Test $it" }
            export(application, csv, true, Locale.US, labels, YearMonth.now())
            assertTrue(Archive.read(application, csv).toString(Charsets.UTF_8).contains(marker))
            export(application, pdf, false, Locale.US, labels, YearMonth.now())
            assertEquals("%PDF", Archive.read(application, pdf).copyOf(4).toString(Charsets.US_ASCII))
            assertNotNull(application.settings.data.first()[Archive.last])
        } finally {
            password.fill(0.toChar())
            Archive.disable(application)
            files.forEach { resolver.delete(it, null, null) }
            dao.delete(row.copy(id = id))
        }
        Unit
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test fun renderThreeSizesAndMask() = runBlocking {
        val application = app
        val renderer = GlanceRemoteViews()
        val sample = Snapshot("12345", "80%", "31/12")
        fun text(view: android.view.View): String = when (view) {
            is android.widget.TextView -> view.text.toString()
            is android.view.ViewGroup -> (0 until view.childCount).joinToString { text(view.getChildAt(it)) }
            else -> ""
        }
        for (height in listOf(76, 120, 220)) {
            for (hidden in listOf(false, true)) {
                val result = renderer.compose(application, DpSize(250.dp, height.dp)) {
                    WidgetBody(application, if (hidden) null else sample)
                }
                val rendered = withContext(Dispatchers.Main) {
                    text(result.remoteViews.apply(application, android.widget.FrameLayout(application)))
                }
                assertEquals(!hidden, "12345" in rendered)
                assertEquals(!hidden && height >= 100, "80%" in rendered)
                assertEquals(!hidden && height >= 170, "31/12" in rendered)
            }
        }
    }

    @Test fun encryptedVersionThreeKeepsExpensesAndSchedules() = runBlocking {
        val context = app
        val name = "accounts-" + UUID.randomUUID()
        val expense = ExpenseEntity(12345, 2, 20000, "Mercado 🍎", 555, 42)
        val plan = Schedule(999, 1, 20000, 3, "Mensal", occurrence = 2, id = 23)
        try {
            val before = SobrouDatabase.open(context, name)
            try {
                before.dao().insert(expense)
                before.dao().schedule(plan)
                schemaThree(before.openHelper.writableDatabase)
            } finally { before.close() }
            repeat(2) {
                val after = SobrouDatabase.open(context, name)
                try {
                    assertEquals(5, after.openHelper.writableDatabase.version)
                    assertEquals(AccountEntity(id = MAIN_ACCOUNT_ID), after.dao().accounts().first().single())
                    assertEquals(expense, after.dao().expenseById(42))
                    assertEquals(plan, after.dao().plan(23))
                } finally { after.close() }
            }
        } finally {
            context.deleteDatabase("$name.encrypted")
        }
        Unit
    }

    @Test fun versionTwoAndWidgetPrivacy() = runBlocking {
        val application = app
        val name = "upgrade-" + UUID.randomUUID()
        val before = SobrouDatabase.open(application, name)
        try {
            before.dao().saveCurrency(CurrencyState("USD"))
            before.dao().saveLimit(CategoryLimit("2028-02", 1, 55))
            before.openHelper.writableDatabase.apply {
                schemaThree(this)
                execSQL("DROP TABLE schedules")
                version = 2
            }
        } finally { before.close() }
        val after = SobrouDatabase.open(application, name)
        try {
            assertEquals(5, after.openHelper.writableDatabase.version)
            assertEquals("USD", after.dao().currency())
            assertEquals(55L, after.dao().allLimits().single().cents)
            assertTrue(after.dao().plans().first().isEmpty())
        } finally {
            after.close()
            application.deleteDatabase("$name.encrypted")
        }
        val previous = application.preferences.lockEnabled.first()
        try {
            application.preferences.setLock(true)
            assertNull(widgetSnapshot(application))
        } finally { application.preferences.setLock(previous) }
    }
}
