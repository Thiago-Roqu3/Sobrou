package com.sobrou.app.data.backup

import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.*
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.preferences.settings
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray

internal object WeeklyRetention {
    val lock = Mutex()
    val count = intPreferencesKey("weekly_keep")
    val warning = booleanPreferencesKey("weekly_cleanup_failed")
    private val index = stringPreferencesKey("weekly_verified")
    val options = listOf(0, 4, 8, 12)

    suspend fun select(app: SobrouApplication, limit: Int) = lock.withLock {
        require(limit in options)
        app.settings.edit {
            if (it[Archive.directory] != null) it[count] = limit
            if (limit == 0) it.remove(warning)
        }
    }

    fun reset(prefs: MutablePreferences) {
        prefs.remove(count)
        prefs.remove(index)
        prefs.remove(warning)
    }

    fun digest(bytes: ByteArray): String = android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(bytes), android.util.Base64.NO_WRAP,
    )

    internal data class Copy(val id: String, val hash: String)

    internal fun prune(
        copies: List<Copy>, limit: Int, matches: (Copy) -> Boolean, delete: (Copy) -> Boolean,
    ): List<Copy> {
        if (limit !in options || limit == 0 || copies.size <= limit) return copies
        if (copies.distinctBy { it.id }.size != copies.size) return copies
        // Não apagar se alguma das cópias a preservar tiver sumido ou mudado.
        if (!copies.takeLast(limit).all(matches)) return copies
        return copies.dropWhileFromOldest(limit, matches, delete)
    }

    private fun List<Copy>.dropWhileFromOldest(
        limit: Int, matches: (Copy) -> Boolean, delete: (Copy) -> Boolean,
    ): List<Copy> {
        var removed = 0
        for (copy in dropLast(limit)) {
            if (!matches(copy) || !delete(copy)) break
            removed++
        }
        return drop(removed)
    }

    suspend fun record(app: SobrouApplication, tree: Uri, file: Uri, hash: String) {
        val prefs = app.settings.data.first()
        if (prefs[Archive.directory] != tree.toString()) return
        fun uri(id: String) = DocumentsContract.buildDocumentUriUsingTree(tree, id)
        val id = DocumentsContract.getDocumentId(file)
        require(file == uri(id) && id != DocumentsContract.getTreeDocumentId(tree))
        val items = JSONArray(prefs[index] ?: "[]")
        val copies = List(items.length()) {
            val row = items.getJSONArray(it)
            Copy(row.getString(0), row.getString(1))
        }.filterNot { it.id == id } + Copy(id, hash)
        val limit = prefs[count] ?: 0
        fun safe(block: () -> Boolean): Boolean = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        val remaining = prune(copies, limit,
            matches = { copy -> safe { digest(Archive.read(app, uri(copy.id))) == copy.hash } },
            delete = { copy -> safe { DocumentsContract.deleteDocument(app.contentResolver, uri(copy.id)) } },
        )
        val saved = JSONArray()
        for (copy in remaining) saved.put(JSONArray().put(copy.id).put(copy.hash))
        app.settings.edit {
            it[index] = saved.toString()
            it[warning] = limit > 0 && remaining.size > limit
        }
    }
}
