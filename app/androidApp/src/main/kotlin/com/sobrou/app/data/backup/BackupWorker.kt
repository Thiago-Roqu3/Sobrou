package com.sobrou.app.data.backup

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.preferences.settings
import kotlinx.coroutines.*

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as SobrouApplication
        try {
            Archive.weekly(app)
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            app.settings.edit { it[Archive.failed] = true }
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
