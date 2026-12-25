package com.sobrou.app

import android.appwidget.*
import android.content.ComponentName
import android.os.Bundle
import androidx.compose.ui.unit.dp
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.sobrou.app.data.local.MonthlyBudgetEntity
import com.sobrou.app.widget.SobrouReceiver
import com.sobrou.app.widget.refresh
import java.time.YearMonth
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.sobrou.app.data.preferences.settings
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class WidgetHostTest {
    @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
    @Test fun compactBalanceFits() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val renderer = androidx.glance.appwidget.GlanceRemoteViews()
        for ((width, height) in listOf(110 to 55, 160 to 76, 250 to 120, 110 to 170, 180 to 170, 250 to 170, 250 to 220)) {
            for (scale in listOf(1f, 1.5f)) {
                val config = android.content.res.Configuration(app.resources.configuration)
                config.fontScale = scale
                val ctx = app.createConfigurationContext(config)
                val value = "R$ 1.234,56"
                val result = renderer.compose(ctx, androidx.compose.ui.unit.DpSize(width.dp, height.dp)) {
                    com.sobrou.app.widget.WidgetBody(ctx, com.sobrou.app.widget.Snapshot(value, "80%", "31/12", true))
                }
                withContext(Dispatchers.Main) {
                    val root = result.remoteViews.apply(ctx, android.widget.FrameLayout(ctx))
                    fun spec(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * ctx.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)
                    root.measure(spec(width), spec(height))
                    root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                    fun find(v: View, match: (String) -> Boolean): TextView? = when (v) {
                        is TextView -> v.takeIf { match(it.text.toString()) }
                        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), match) }
                        else -> null
                    }
                    val amount = requireNotNull(find(root) { it == value })
                    if (height >= 170) {
                        val button = requireNotNull(find(root) { it.startsWith("+") }) { "Missing + at $width x $height scale $scale" }
                        val bounds = android.graphics.Rect()
                        button.getDrawingRect(bounds)
                        (root as ViewGroup).offsetDescendantRectToMyCoords(button, bounds)
                        val lines = requireNotNull(button.layout)
                        assertTrue("Button cut at $width x $height scale $scale: $bounds in ${root.width} x ${root.height}",
                            bounds.bottom <= root.height && bounds.top >= 0 && bounds.left >= 0 && bounds.right <= root.width &&
                                lines.lineCount == 1 && lines.getEllipsisCount(0) == 0 &&
                                button.height >= lines.height && lines.getLineEnd(0) == button.text.length)
                    }
                    val layout = requireNotNull(amount.layout)
                    assertTrue("Clipped at $width x $height scale $scale: ${layout.height} > ${amount.height}",
                        amount.height >= layout.height && layout.lineCount > 0 &&
                            layout.getEllipsisCount(layout.lineCount - 1) == 0 &&
                            layout.getLineEnd(layout.lineCount - 1) == value.length)
                }
            }
        }
    }

    @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
    @Test fun longBalanceIsNeverPresentedAsPartialAmount() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val renderer = androidx.glance.appwidget.GlanceRemoteViews()
        val result = renderer.compose(app, androidx.compose.ui.unit.DpSize(110.dp, 55.dp)) {
            com.sobrou.app.widget.WidgetBody(app, com.sobrou.app.widget.Snapshot("R$ 92.233.720.368.547.758,07", "", ""))
        }
        val text = withContext(Dispatchers.Main) {
            labels(result.remoteViews.apply(app, android.widget.FrameLayout(app)))
        }
        assertTrue(text.contains(app.getString(R.string.widget_open)))
        assertFalse(text.any { it.isDigit() })
    }

    private fun labels(view: View): String = when (view) {
        is TextView -> view.text.toString()
        is ViewGroup -> (0 until view.childCount).joinToString { labels(view.getChildAt(it)) }
        else -> ""
    }

    @Test fun hostUpdatesAndMasks() = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as SobrouApplication
        assumeTrue(app.packageName.endsWith(".isolatedtests"))
        val host = withContext(Dispatchers.Main) { AppWidgetHost(app, 9127) }
        val manager = AppWidgetManager.getInstance(app)
        val provider = ComponentName(app, SobrouReceiver::class.java)
        val month = YearMonth.now().toString()
        val dao = app.database.dao()
        val backup = com.sobrou.app.data.backup.Archive.snapshot(app)
        val prefs = app.preferences
        val previous = prefs.display.first()
        try {
            val highlight = booleanPreferencesKey("highlight_accounts")
            app.settings.edit { it[highlight] = false }
            dao.clearExpenses()
            dao.clearTransfers()
            dao.clearIncomes()
            dao.clearRules()
            prefs.setLock(false)
            prefs.setBalanceHidden(false)
            dao.saveBudget(MonthlyBudgetEntity(month, 543210))
            val id = host.allocateAppWidgetId()
            val opts = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 220)
            }
            inst.uiAutomation.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
            try {
                assertTrue("widget bind", manager.bindAppWidgetIdIfAllowed(id, provider, opts))
            } finally { inst.uiAutomation.dropShellPermissionIdentity() }
            val view = withContext(Dispatchers.Main) {
                host.startListening()
                host.createView(app, id, manager.getAppWidgetInfo(id))
            }
            suspend fun awaitText(expected: String) {
                var text = ""
                repeat(100) {
                    text = withContext(Dispatchers.Main) { labels(view) }
                    if (expected in text.filter { it.isDigit() || it == '•' }) return
                    delay(150)
                }
                fail("Expected $expected, got $text")
            }
            refresh(app)
            awaitText("543210")
            dao.saveBudget(MonthlyBudgetEntity(month, 456789))
            awaitText("456789")
            prefs.setBalanceHidden(true)
            refresh(app)
            awaitText("••••")
            assertFalse(withContext(Dispatchers.Main) { labels(view).any { it.isDigit() } })
            prefs.setBalanceHidden(false)
            awaitText("456789")
            val main = dao.accounts().first().single { it.primarySlot == 1 }
            dao.updateAccount(main.copy(initialCents = 123456, included = true))
            app.settings.edit { it[highlight] = true }
            awaitText("123456")
            prefs.setLock(true)
            awaitText("••••")
            assertFalse(withContext(Dispatchers.Main) { labels(view).any { it.isDigit() } })
            prefs.setLock(false)
            awaitText("123456")
            app.settings.edit { it[highlight] = false }
            awaitText("456789")
        } finally {
            host.stopListening()
            host.deleteHost()
            prefs.setBalanceHidden(previous.hidden)
            prefs.setLock(previous.locked)
            com.sobrou.app.data.backup.Archive.restore(app, backup)
        }
        Unit
    }
}
