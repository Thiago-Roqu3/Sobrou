package com.sobrou.app.notifications

import android.Manifest
import androidx.core.net.toUri
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.*
import com.sobrou.app.MainActivity
import com.sobrou.app.SobrouApplication
import com.sobrou.app.R
import com.sobrou.app.data.backup.Archive
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.ui.settings.SettingCard
import com.sobrou.app.withLanguage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.util.concurrent.TimeUnit

internal enum class Alert(val title: Int) {
    Due(R.string.due_soon), Installment(R.string.installments), Recurring(R.string.recurring),
    Near(R.string.near_limit), Over(R.string.over_limit), Summary(R.string.weekly_summary), Backup(R.string.backup_reminder);
    val key = booleanPreferencesKey("alert_$name")
    val stamp = stringPreferencesKey("sent_$name")
}

private val delivery = Mutex()

internal suspend fun clearReminders(app: SobrouApplication) = delivery.withLock {
    val manager = app.getSystemService(NotificationManager::class.java)
    Alert.entries.forEach { manager.cancel(100 + it.ordinal) }
}

@Composable
internal fun RequestAlerts() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as? SobrouApplication ?: return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val asked = booleanPreferencesKey("asked_notifications")
        if (Build.VERSION.SDK_INT >= 33 && app.settings.data.first()[asked] != true) {
            if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            app.settings.edit { it[asked] = true }
        }
        WorkManager.getInstance(app).enqueueUniquePeriodicWork("sobrou-alerts", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AlertsWorker>(6, TimeUnit.HOURS).build())
    }
}

@Composable
internal fun AlertSettings() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as? SobrouApplication ?: return
    val prefs by app.settings.data.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    SettingCard(stringResource(R.string.notifications), stringResource(R.string.alerts_hint)) { open = true }
    if (open) AlertDialog(onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.notifications)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Alert.entries.forEach { alert ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(alert.title) + if (alert == Alert.Near) " · 80%" else "", Modifier.weight(1f))
                        Switch(prefs?.get(alert.key) ?: true, onCheckedChange = { enabled ->
                            scope.launch {
                                app.settings.edit { it[alert.key] = enabled }
                                if (!enabled) delivery.withLock {
                                    app.getSystemService(NotificationManager::class.java).cancel(100 + alert.ordinal)
                                }
                            }
                        })
                    }
                }
                TextButton(onClick = {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        ("package:" + ctx.packageName).toUri()))
                }) { Text("Android · " + stringResource(R.string.notifications)) }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.ok)) } })
}

internal fun threshold(spent: Long, limit: Long): Alert? = when {
    limit <= 0 -> null
    spent > limit -> Alert.Over
    spent.toBigInteger() * 5.toBigInteger() >= limit.toBigInteger() * 4.toBigInteger() -> Alert.Near
    else -> null
}

class AlertsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as SobrouApplication
        try {
            val mgr = app.getSystemService(NotificationManager::class.java)
            if (!mgr.areNotificationsEnabled()) return@withContext Result.success()
            val ctx = withLanguage(app)
            val prefs = app.settings.data.first()
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            val week = today.with(DayOfWeek.MONDAY).toString()
            val dao = app.database.dao()
            val plans = dao.plans().first().filterNot { it.paused }
            val next = today.plusDays(1)
            val messages = mutableMapOf<Alert, String>()
            if (plans.any { it.date() == next }) messages[Alert.Due] = today.toString()
            if (plans.any { it.date() <= today }) messages[Alert.Recurring] = today.toString()
            if (dao.expenses(next.toEpochDay(), next.toEpochDay() + 1).first().any {
                    it.note?.matches(Regex("^\\[\\d+/\\d+]([\\s\\S]*)")) == true
                }) messages[Alert.Installment] = today.toString()
            val limit = dao.budget(month.toString()).first()?.limitCents ?: 0L
            val spent = dao.spentThrough(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).first()
            threshold(spent, limit)?.let { messages[it] = month.toString() }
            if (today.dayOfWeek == DayOfWeek.MONDAY) {
                messages[Alert.Summary] = week
                if (System.currentTimeMillis() - (prefs[Archive.last] ?: 0L) >= TimeUnit.DAYS.toMillis(7))
                    messages[Alert.Backup] = week
            }
            val channel = "sobrou-reminders"
            if (Build.VERSION.SDK_INT >= 26) mgr.createNotificationChannel(
                NotificationChannel(channel, ctx.getString(R.string.notifications), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { lockscreenVisibility = Notification.VISIBILITY_SECRET })
            val tap = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            for ((alert, stamp) in messages) delivery.withLock {
                val current = app.settings.data.first()
                if (current[alert.key] == false || current[alert.stamp] == stamp) return@withLock
                val display = app.preferences.display.first()
                val privateMode = display.locked || display.hidden
                if (Build.VERSION.SDK_INT >= 33 &&
                    app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@withLock
                val message = if (privateMode) R.string.alert_generic else alert.title
                val notification = NotificationCompat.Builder(app, channel)
                    .setSmallIcon(R.drawable.ic_alert).setContentTitle("Sobrou").setContentText(ctx.getString(message))
                    .setVisibility(NotificationCompat.VISIBILITY_SECRET).setAutoCancel(true).setContentIntent(tap).build()
                if (!mgr.areNotificationsEnabled()) return@withLock
                if (Build.VERSION.SDK_INT >= 26 &&
                    mgr.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE
                ) return@withLock
                if (alert == Alert.Over) mgr.cancel(100 + Alert.Near.ordinal)
                mgr.notify(100 + alert.ordinal, notification)
                app.settings.edit { it[alert.stamp] = stamp }
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }
}
