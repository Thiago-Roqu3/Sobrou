package com.sobrou.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sobrou.app.data.local.*
import com.sobrou.app.data.preferences.UserPreferences
import com.sobrou.app.data.preferences.Palette
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.data.repository.BudgetRepository
import com.sobrou.app.data.repository.ExpenseRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class EncryptedStorageTest {
    @org.junit.Before fun prepareExistingUser() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (context.packageName.endsWith(".isolatedtests")) runBlocking {
            context.settings.edit { it[androidx.datastore.preferences.core.booleanPreferencesKey("asked_notifications")] = true }
        }
    }

    @Test fun encryptedVersionOneUpgradeRetainsHistory() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "upgrade-" + UUID.randomUUID()
        val original = SobrouDatabase.open(context, name)
        try {
            original.dao().saveBudget(MonthlyBudgetEntity("2028-01", 9000))
            original.dao().insert(ExpenseEntity(100, 1, 123, "Teste", id = 42))
            versionOneFixture.onOpen(original.openHelper.writableDatabase)
        } finally {
            original.close()
        }
        val upgraded = SobrouDatabase.open(context, name)
        try {
            assertEquals(100L, upgraded.dao().expenseById(42)?.amountCents)
            assertEquals(9000L, upgraded.dao().budget("2028-01").first()?.limitCents)
            assertTrue(upgraded.dao().limits("2028-01").first().isEmpty())
            assertEquals(6, upgraded.openHelper.writableDatabase.version)
        } finally {
            upgraded.close()
            context.deleteDatabase("$name.encrypted")
        }
    }

    private val versionOneFixture = object : androidx.room.RoomDatabase.Callback() {
        override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            schemaThree(db)
            db.execSQL("DROP TABLE schedules")
            db.execSQL("DROP TABLE category_limits")
            db.execSQL("DROP TABLE currency_state")
            db.version = 1
        }
    }

    @get:Rule val compose = createEmptyComposeRule()

    @Test fun missingKeyDoesNotReplaceDatabase() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val name = "missing-" + UUID.randomUUID()
            val database = SobrouDatabase.open(context, name)
            try {
                database.dao().saveBudget(MonthlyBudgetEntity("2026-12", 12345))
            } finally {
                database.close()
            }
            val key = File(context.noBackupFilesDir, "$name.encrypted.key")
            val saved = key.readBytes()
            check(key.delete())
            try {
                assertThrows(java.io.FileNotFoundException::class.java) { SobrouDatabase.open(context, name) }
            } finally {
                key.writeBytes(saved)
            }
            val reopened = SobrouDatabase.open(context, name)
            try {
                assertEquals(
                    12345L,
                    reopened
                        .dao()
                        .budget("2026-12")
                        .first()
                        ?.limitCents,
                )
            } finally {
                reopened.close()
            }
            context.deleteDatabase("$name.encrypted")
            Unit
        }

    @Test fun balancePrivacySurvivesReopening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val prefs = UserPreferences(context)
        val show = context.getString(R.string.show_balance)
        val hide = context.getString(R.string.hide_balance)
        val start = context.getString(R.string.start)

        fun waitForText(text: String) =
            compose.waitUntil(10000) {
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
        runBlocking {
            prefs.setBalanceHidden(hidden = false)
            prefs.setLock(false)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10000) {
                compose.onAllNodes(hasText(start) or hasText(hide)).fetchSemanticsNodes().isNotEmpty()
            }
            if (compose.onAllNodesWithText(start).fetchSemanticsNodes().isNotEmpty()) {
                compose.onNode(hasSetTextAction()).performTextReplacement("10000")
                // O teclado ainda pode estar movendo o botão durante a primeira abertura.
                compose.onNodeWithText(start).assertIsEnabled()
                compose.onNode(hasSetTextAction()).performImeAction()
            }
            waitForText(hide)
            compose.onAllNodes(hasText("R$", substring = true)).onFirst().assertExists()
            compose.onNodeWithText(hide).performClick()
            waitForText(show)
            compose.onAllNodes(hasText("R$", substring = true), useUnmergedTree = true).assertCountEquals(0)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText(show)
            compose.onAllNodes(hasText("R$", substring = true), useUnmergedTree = true).assertCountEquals(0)
            compose.onNodeWithText(show).performClick()
            waitForText(hide)
            compose.onAllNodes(hasText("R$", substring = true)).onFirst().assertExists()
        }
    }

    @Test fun optInChartSurvivesReopeningWithoutLeakingHiddenData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val prefs = app.preferences
        val repo = ExpenseRepository(app.database)
        val marker = "private-" + UUID.randomUUID()
        val day = LocalDate.now().toEpochDay()
        val id = runBlocking {
            prefs.setLock(enabled = false)
            prefs.setBalanceHidden(hidden = false)
            prefs.setLimitView(LimitView.BAR)
            prefs.setPalette(Palette.GREEN)
            BudgetRepository(app.database.dao(), prefs).save(YearMonth.now(), 10000)
            repo.add(3175, 1, day, marker)
        }
        fun label(resource: Int) = context.getString(resource)
        fun awaitLabel(resource: Int) {
            compose.waitUntil(12000) { compose.onAllNodesWithText(label(resource)).fetchSemanticsNodes().isNotEmpty() }
        }
        fun navigate(resource: Int) {
            val title = label(resource)
            compose.onNode((hasText(title) or hasContentDescription(title)) and hasClickAction()).performClick()
        }
        fun choose(setting: Int, value: Int) {
            awaitLabel(setting)
            compose.onNodeWithText(label(setting)).performScrollTo().performClick()
            awaitLabel(value)
            compose.onNodeWithText(label(value)).performScrollTo().performClick()
            compose.waitUntil(8000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        }
        fun assertPrivate() {
            awaitLabel(R.string.show_balance)
            for (text in listOf("%", "R$", "BRL", marker, label(R.string.chart_expenses), label(R.string.chart_categories))) {
                compose.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).assertCountEquals(0)
            }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                awaitLabel(R.string.hide_balance)
                compose.onNodeWithText(label(R.string.chart_categories)).assertDoesNotExist()
                navigate(R.string.settings)
                choose(R.string.palette_title, R.string.palette_blue)
                choose(R.string.chart_title, R.string.chart_categories)
                navigate(R.string.home)
                awaitLabel(R.string.chart_categories)
                compose.onAllNodesWithText(label(R.string.cat_food)).onFirst().performScrollTo().performClick()
                awaitLabel(R.string.clear_filters)
                compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(marker))
                compose.onNodeWithText(marker).assertExists()
                navigate(R.string.settings)
                choose(R.string.chart_title, R.string.chart_expenses)
                navigate(R.string.home)
                awaitLabel(R.string.chart_expenses)
                compose.onNodeWithText(label(R.string.hide_balance)).performClick()
                assertPrivate()
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                assertPrivate()
                compose.onNodeWithText(label(R.string.show_balance)).performClick()
                awaitLabel(R.string.chart_expenses)
                compose.onNodeWithText(marker).assertDoesNotExist()
                assertEquals(Palette.BLUE, runBlocking { prefs.palette.first() })
                assertEquals(LimitView.EXPENSE, runBlocking { prefs.limitView.first() })
                val persisted = runBlocking { context.settings.data.first().asMap() }
                assertFalse(persisted.values.any { marker in it.toString() })
                compose.onNodeWithText("#1 ·", substring = true).performScrollTo().performClick()
                compose.waitUntil(8000) { compose.onAllNodesWithText(marker).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(marker).assertExists()
            }
        } finally {
            runBlocking {
                app.database.dao().expenseById(id)?.let { repo.delete(it) }
                prefs.setPalette(Palette.GREEN)
                prefs.setLimitView(LimitView.BAR)
                prefs.setBalanceHidden(hidden = false)
            }
        }
    }

    @Test fun lockedLaunchDoesNotExposeBudget() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        org.junit.Assume.assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val prefs = UserPreferences(context)
        val prior = runBlocking { prefs.lockEnabled.first() }
        val priorChart = runBlocking { prefs.limitView.first() }
        runBlocking {
            prefs.setLimitView(LimitView.EXPENSE)
            prefs.setLock(enabled = true)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun assertLocked() {
                    val label = context.getString(R.string.unlock)
                    compose.waitUntil(8000) {
                        compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithText(label).assertIsDisplayed()
                    compose.onAllNodes(hasText("%", substring = true), useUnmergedTree = true).assertCountEquals(0)
                    compose.onNodeWithText(context.getString(R.string.chart_expenses)).assertDoesNotExist()
                    compose.onAllNodes(hasText("R$", substring = true), useUnmergedTree = true).assertCountEquals(0)
                }
                assertLocked()
                scenario.recreate()
                assertLocked()
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                assertLocked()
            }
        } finally {
            runBlocking {
                prefs.setLock(prior)
                prefs.setLimitView(priorChart)
            }
        }
    }

    @Test fun divergentCopiesPreserveOriginal() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val name = "divergent-" + UUID.randomUUID()
            val encrypted = SobrouDatabase.open(context, name)
            try {
                encrypted.dao().saveBudget(MonthlyBudgetEntity("2028-02", 10000))
            } finally {
                encrypted.close()
            }

            fun legacy() =
                Room
                    .databaseBuilder(context, SobrouDatabase::class.java, name)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            val old = legacy()
            try {
                old.dao().saveBudget(MonthlyBudgetEntity("2028-02", 20000))
                versionOneFixture.onOpen(old.openHelper.writableDatabase)
            } finally {
                old.close()
            }
            assertThrows(IllegalStateException::class.java) { SobrouDatabase.open(context, name) }
            assertTrue(context.getDatabasePath(name).exists())
            assertTrue(context.getDatabasePath("$name.encrypted").exists())
            val original = Room.databaseBuilder(context, SobrouDatabase::class.java, name).addMigrations(SobrouDatabase.migration, SobrouDatabase.plansMigration, AccountsMigration, PrimaryMigration, IncomeMigration).build()
            try {
                assertEquals(
                    20000L,
                    original
                        .dao()
                        .budget("2028-02")
                        .first()
                        ?.limitCents,
                )
            } finally {
                original.close()
            }
            context.deleteDatabase(name)
            context.deleteDatabase("$name.encrypted")
            Unit
        }

    @Test fun bulkMigrationRetainsAllRowsAndNotes() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val name = "bulk-" + UUID.randomUUID()
            val original =
                Room
                    .databaseBuilder(context, SobrouDatabase::class.java, name)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            val items =
                (1L..500L).map { i ->
                    ExpenseEntity(
                        i * 99,
                        (i % 8) + 1,
                        20000 + i,
                        when (i % 4) {
                            0L -> null
                            1L -> "Almoço $i 🍚"
                            2L -> "Texto antigo ".repeat(48)
                            else -> "Item $i"
                        },
                        createdAt = i,
                        id = i,
                    )
                }
            try {
                original.withTransaction {
                    for (item in items) original.dao().insert(item)
                    versionOneFixture.onOpen(original.openHelper.writableDatabase)
                }
            } finally {
                original.close()
            }
            repeat(3) {
                val reopened = SobrouDatabase.open(context, name)
                try {
                    assertEquals(items.asReversed(), reopened.dao().expenses(20000, 20501).first())
                } finally {
                    reopened.close()
                }
            }
            assertFalse(context.getDatabasePath(name).exists())
            context.deleteDatabase("$name.encrypted")
            Unit
        }

    @Test fun migrateAndReopen() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val name = "migration-" + UUID.randomUUID()
            val secret = "Nota privada de teste"
            val old =
                Room
                    .databaseBuilder(context, SobrouDatabase::class.java, name)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            val item = ExpenseEntity(2500, 1, 100, secret, id = 9)
            try {
                old.dao().saveBudget(MonthlyBudgetEntity("2026-12", 50000))
                old.dao().insert(item)
                versionOneFixture.onOpen(old.openHelper.writableDatabase)
            } finally {
                old.close()
            }
            repeat(2) {
                val encrypted = SobrouDatabase.open(context, name)
                try {
                    assertEquals(
                        item,
                        encrypted
                            .dao()
                            .expenses(100, 101)
                            .first()
                            .single(),
                    )
                    assertEquals(
                        8,
                        encrypted
                            .dao()
                            .categories()
                            .first()
                            .size,
                    )
                    assertEquals(
                        50000L,
                        encrypted
                            .dao()
                            .budget("2026-12")
                            .first()
                            ?.limitCents,
                    )
                } finally {
                    encrypted.close()
                }
            }
            assertFalse(context.getDatabasePath(name).exists())
            val contents = context.getDatabasePath("$name.encrypted").readBytes().toString(Charsets.ISO_8859_1)
            assertFalse(contents.startsWith("SQLite format"))
            assertFalse(contents.contains(secret))
            context.deleteDatabase("$name.encrypted")
            Unit
        }

    @Test fun languageChoiceChangesTheAppAndCanBeReset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val prefs = app.preferences
        runBlocking {
            prefs.setLock(enabled = false)
            BudgetRepository(app.database.dao(), prefs).save(YearMonth.now(), 10000)
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val settings = context.getString(R.string.settings)
            val language = context.getString(R.string.language_title)
            val original = context.languageTag()
            try {
                compose.waitUntil(12000) {
                    compose.onAllNodes(hasText(settings) or hasContentDescription(settings)).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode((hasText(settings) or hasContentDescription(settings)) and hasClickAction()).performClick()
                compose.waitUntil(8000) { compose.onAllNodesWithText(language).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(language).performScrollTo().performClick()
                compose.onNodeWithText("日本語").performScrollTo().performClick()
                compose.waitUntil(12000) {
                    compose.onAllNodes(hasText("設定") or hasContentDescription("設定")).fetchSemanticsNodes().isNotEmpty()
                }
                scenario.onActivity { assertEquals("ja", it.languageTag()) }
            } finally {
                scenario.onActivity { it.selectLanguage(original) }
            }
        }
    }
}
