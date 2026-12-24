package com.sobrou.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.runtime.collectAsState
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.sobrou.app.MainActivity
import com.sobrou.app.R
import com.sobrou.app.SobrouApplication
import com.sobrou.app.withLanguage
import androidx.glance.text.TextStyle
import com.sobrou.app.util.money
import java.time.*
import java.time.format.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class SobrouReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = SobrouWidget()
}

private val updates = CoroutineScope(SupervisorJob() + Dispatchers.IO)
internal fun refresh(app: SobrouApplication) {
    updates.launch {
        try {
            val ids = AppWidgetManager.getInstance(app).getAppWidgetIds(ComponentName(app, SobrouReceiver::class.java))
            if (ids.isNotEmpty()) SobrouWidget().updateAll(app)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* O launcher solicitará nova atualização. */ }
    }
}

internal data class Snapshot(val balance: String, val usage: String, val due: String)

internal suspend fun widgetSnapshot(app: SobrouApplication): Snapshot? {
    if (app.preferences.lockEnabled.first() || app.preferences.balanceHidden.first()) return null
    val ctx = withLanguage(app)
    val locale = ctx.resources.configuration.locales[0]
    val dao = app.database.dao()
    val month = YearMonth.now()
    val budget = dao.budget(month.toString()).first()?.limitCents ?: return null
    val code = dao.currency() ?: app.preferences.currency.first()
    val spent = dao.spentThrough(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).first()
    val next = dao.plans().first().filterNot { it.paused }.minOfOrNull { it.date() }
    val percent = if (budget > 0) (spent.toBigInteger() * 100.toBigInteger() / budget.toBigInteger()).toString() + "%" else "—"
    val date = next?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
    return Snapshot(money(budget - spent, locale, code), "$percent · " + money(budget, locale, code),
        if (date == null) "" else ctx.getString(R.string.pending) + " · " + date)
}

class SobrouWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as SobrouApplication
        val ctx = withLanguage(app)
        val updates = kotlinx.coroutines.flow.combine(app.preferences.lockEnabled, app.preferences.balanceHidden,
            app.database.dao().plans(), app.database.dao().budget(YearMonth.now().toString()),
            app.database.dao().expenses(YearMonth.now().atDay(1).toEpochDay(), YearMonth.now().plusMonths(1).atDay(1).toEpochDay())
        ) { locked, hidden, _, _, _ ->
            if (locked || hidden) null else runCatching { widgetSnapshot(app) }.getOrNull()
        }
        provideContent {
            WidgetBody(ctx, updates.collectAsState(null).value)
        }
    }
}

@androidx.compose.runtime.Composable
internal fun WidgetBody(context: Context, data: Snapshot?) {
    val ctx = context
    val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val add = Intent(open).setAction("com.sobrou.app.ADD")
    val size = LocalSize.current
    val color = ColorProvider(Color.White)
    val normal = TextStyle(color = color, fontSize = 13.sp)
    Column(GlanceModifier.fillMaxSize().background(Color(0xFF12493D)).clickable(actionStartActivity(open)).padding(10.dp)) {
        Text(if (data == null) "Sobrou" else ctx.getString(R.string.remaining), style = normal)
        Text(data?.balance ?: "••••••", style = TextStyle(color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp))
        if (data != null && size.height >= 100.dp) Text(data.usage, style = normal)
        if (size.height >= 170.dp) {
            if (data != null && data.due.isNotBlank()) Text(data.due, style = normal)
            Button("+ " + ctx.getString(R.string.add_expense), onClick = actionStartActivity(add))
        }
    }
}
