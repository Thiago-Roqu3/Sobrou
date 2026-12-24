package com.sobrou.app

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import com.sobrou.app.data.preferences.settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.sobrou.app.updates.GitHubReleases
import java.util.concurrent.TimeUnit

internal object UpdateCheck {
    const val NAME = "sobrou-release-check"
    const val HOURS = 12L
    val enabled = booleanPreferencesKey("updates_enabled")
    val available = stringPreferencesKey("updates_available")
    val dismissed = stringPreferencesKey("updates_dismissed")
    val checked = longPreferencesKey("updates_checked")

    fun due(now: Long, last: Long?) =
        last == null || now < last || now - last >= TimeUnit.HOURS.toMillis(HOURS)

    fun request() = PeriodicWorkRequestBuilder<ReleaseWorker>(HOURS, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()

    suspend fun schedule(context: Context) {
        if (context.packageName != "com.sobrou.app") return
        val manager = WorkManager.getInstance(context)
        if (context.settings.data.first()[enabled] != false) {
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request())
        } else {
            manager.cancelUniqueWork(NAME)
        }
    }
}

class ReleaseWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val store = applicationContext.settings
        return try {
            val prefs = store.data.first()
            val now = System.currentTimeMillis()
            if (prefs[UpdateCheck.enabled] == false) return Result.success()
            val last = prefs[UpdateCheck.checked]
            if (!UpdateCheck.due(now, last)) return Result.retry()
            val tag = withContext(Dispatchers.IO) { GitHubReleases.fetch() }
            store.edit {
                if (it[UpdateCheck.enabled] != false) {
                    it[UpdateCheck.checked] = now
                    if (tag != null) it[UpdateCheck.available] = tag else it.remove(UpdateCheck.available)
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}
