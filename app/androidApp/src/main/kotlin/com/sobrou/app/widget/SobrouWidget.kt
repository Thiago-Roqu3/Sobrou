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
import com.sobrou.app.data.repository.FinanceRepository
import com.sobrou.app.data.preferences.settings
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.text.TextStyle
import com.sobrou.app.util.money
import java.time.*
import java.time.format.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class SobrouReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = SobrouWidget()
}

private val revisions = MutableStateFlow(0L)
private val updates = CoroutineScope(SupervisorJob() + Dispatchers.IO)
internal fun refresh(app: SobrouApplication) {
    updates.launch {
        try {
            val ids = AppWidgetManager.getInstance(app).getAppWidgetIds(ComponentName(app, SobrouReceiver::class.java))
            if (ids.isNotEmpty()) {
                revisions.update { it + 1 }
                val manager = GlanceAppWidgetManager(app)
                val widget = SobrouWidget()
                for (id in ids) widget.update(app, manager.getGlanceIdBy(id))
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* O launcher solicitará nova atualização. */ }
    }
}

internal data class Snapshot(val balance: String, val usage: String, val due: String, val available: Boolean = false, val needsSetup: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
internal fun widgetUpdates(app: SobrouApplication, month: YearMonth): Flow<Snapshot?> =
    app.preferences.display.flatMapLatest { display ->
        // Enquanto os valores estão ocultos, nem abrimos o banco para o widget.
        if (display.locked || display.hidden) return@flatMapLatest flowOf(null)
        val ctx = withLanguage(app)
        val locale = ctx.resources.configuration.locales[0]
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
        val dao = app.database.dao()
        val totals = dao.widgetTotals(
            month.toString(), month.atDay(1).toEpochDay(), month.plusMonths(1).atDay(1).toEpochDay(),
        ).distinctUntilChanged()
        val next = dao.plans().map { plans ->
            plans.asSequence().filterNot { it.paused }.minOfOrNull { it.date() }
        }.distinctUntilChanged()
        val highlight = app.settings.data.map { it[booleanPreferencesKey("highlight_accounts")] == true }
            .distinctUntilChanged()
        val balance = highlight.flatMapLatest { active ->
            if (!active) flowOf(null) else {
                val repo = FinanceRepository(app.database)
                val today = LocalDate.now()
                repo.sync(today)
                repo.observe(today.toEpochDay()).map { it.available }.distinctUntilChanged()
            }
        }
        combine(totals, next, balance) { values, due, available ->
            val reminder = due?.let { ctx.getString(R.string.pending) + " · " + date.format(it) }.orEmpty()
            if (available != null) {
                val code = values?.code ?: display.currency
                val usage = values?.let {
                    ctx.getString(R.string.remaining) + " · " + money(it.budget - it.spent, locale, code)
                }.orEmpty()
                return@combine Snapshot(money(available, locale, code), usage, reminder, true)
            }
            if (values == null) return@combine Snapshot(ctx.getString(R.string.widget_setup), "", "", needsSetup = true)
            val (budget, spent, currency) = values
            val code = currency ?: display.currency
            val percent = if (budget > 0) {
                (spent.toBigInteger() * 100.toBigInteger() / budget.toBigInteger()).toString() + "%"
            } else "—"
            Snapshot(
                money(budget - spent, locale, code),
                "$percent · " + money(budget, locale, code),
                reminder,
            )
        }
    }.retryWhen { _, attempt ->
        emit(null)
        if (attempt >= 2) false else { delay(1000); true }
    }.catch { emit(null) }.flowOn(Dispatchers.IO)

internal suspend fun widgetSnapshot(app: SobrouApplication): Snapshot? =
    widgetUpdates(app, YearMonth.now()).first()

class SobrouWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as SobrouApplication
        val updates = revisions.flatMapLatest {
            flow {
                while (true) {
                    emit(LocalDate.now() to withLanguage(app).resources.configuration.locales[0])
                    delay(30000)
                }
            }.distinctUntilChanged().flatMapLatest { (date, _) ->
                widgetUpdates(app, YearMonth.from(date))
            }
        }
        provideContent {
            WidgetBody(withLanguage(app), updates.collectAsState(null).value)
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
    val scale = ctx.resources.configuration.fontScale.coerceAtLeast(1f)
    val padding = if (size.height < 80.dp || size.width < 160.dp) 4 else 10
    val width = size.width.value - 2 * padding
    val height = size.height.value - 2 * padding
    val value = data?.balance ?: "••••••"
    val paint = android.text.TextPaint().apply { typeface = android.graphics.Typeface.DEFAULT_BOLD }
    fun fits(text: String, sp: Int): Boolean {
        paint.textSize = sp * scale
        return paint.measureText(text) <= width - 3
    }
    val fit = (18 downTo 10).firstOrNull { fits(value, it) && height >= it * 1.55f * scale }
    // Um saldo parcial pode induzir a erro. Se não couber, ofereça a abertura do app.
    val shown = if (fit == null && data != null) ctx.getString(R.string.widget_open) else value
    val font = fit ?: 11
    val compact = fit == null || height < (font + 13) * 1.55f * scale
    val title = if (data == null || data.needsSetup) "Sobrou"
        else ctx.getString(if (data.available) R.string.fin_available else R.string.remaining)
    val normal = TextStyle(color = color, fontSize = 13.sp)
    val showTitle = !compact && fits(title, 13)
    var spare = height - (font * 1.55f + if (showTitle) 21f else 0f) * scale
    val button = !compact && size.height >= 170.dp && spare >= 56
    if (button) spare -= 56
    Column(
        GlanceModifier.fillMaxSize().background(Color(0xFF12493D))
            .clickable(actionStartActivity(open)).padding(padding.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        if (showTitle) Text(title, style = normal, maxLines = 1)
        Text(shown, style = TextStyle(color = color, fontWeight = FontWeight.Bold, fontSize = font.sp))
        if (!compact && data != null && size.height >= 100.dp && spare >= 21 * scale &&
            data.usage.isNotBlank() && fits(data.usage, 13)) {
            Text(data.usage, style = normal, maxLines = 1)
            spare -= 21 * scale
        }
        if (button) {
            if (data != null && data.due.isNotBlank() && spare >= 21 * scale && fits(data.due, 13)) {
                Text(data.due, style = normal, maxLines = 1)
            }
            val label = "+ " + ctx.getString(R.string.add_expense)
            Button(if (fits(label, 17)) label else "+", onClick = actionStartActivity(add))
        }
    }
}
