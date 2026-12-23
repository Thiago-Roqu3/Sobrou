package com.sobrou.app

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.work.*
import com.sobrou.app.data.preferences.settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import java.io.IOException
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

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

    private val pattern = Regex("""v?([0-9]{1,8})[.]([0-9]{1,8})[.]([0-9]{1,8})(-beta)?""")

    private fun rank(tag: String): java.math.BigInteger? {
        val match = pattern.matchEntire(tag) ?: return null
        val parts = match.groupValues
        val number = (1..3).joinToString("") { parts[it].padStart(8, '0') }.toBigInteger()
        return number.shiftLeft(1) + (if (parts[4].isEmpty()) 1 else 0).toBigInteger()
    }

    fun newer(tag: String, installed: String): Boolean {
        val remote = rank(tag) ?: return false
        val local = rank(installed) ?: return false
        return remote > local
    }

    fun latest(json: String): String? {
        val list = JSONArray(json)
        return (0 until list.length()).mapNotNull { index ->
            val release = list.optJSONObject(index) ?: return@mapNotNull null
            if (release.optBoolean("draft")) return@mapNotNull null
            val tag = release.optString("tag_name")
            if (!tag.startsWith("v") || rank(tag) == null) return@mapNotNull null
            val assets = release.optJSONArray("assets") ?: return@mapNotNull null
            tag.takeIf {
                (0 until assets.length()).any { i ->
                    val file = assets.optJSONObject(i)
                    file?.optString("state") == "uploaded" &&
                        file.optString("name") == "Sobrou-${tag.drop(1)}.apk"
                }
            }
        }.maxByOrNull { requireNotNull(rank(it)) }
    }

    fun fetch(): String? {
        val url = URL("https://api.github.com/repos/Thiago-Roqu3/Sobrou/releases?per_page=20")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "Sobrou-Android")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode != 200) throw IOException()
            return connection.inputStream.bufferedReader().use { latest(it.readText()) }
        } finally {
            connection.disconnect()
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
            val tag = withContext(Dispatchers.IO) { UpdateCheck.fetch() }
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
