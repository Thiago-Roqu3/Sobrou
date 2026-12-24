package com.sobrou.app

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.updates.GitHubReleases
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
private fun updatePreferences(): androidx.datastore.preferences.core.Preferences {
    val context = LocalContext.current.applicationContext
    val flow = remember(context) { context.settings.data.catch { emit(emptyPreferences()) } }
    return flow.collectAsStateWithLifecycle(emptyPreferences()).value
}

@Composable
internal fun UpdateSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled = updatePreferences()[UpdateCheck.enabled] != false
    SobrouCard(Modifier.toggleable(enabled, role = Role.Switch) { value ->
        scope.launch {
            try {
                context.settings.edit {
                    it[UpdateCheck.enabled] = value
                    if (!value) it.remove(UpdateCheck.available)
                }
                (context.applicationContext as SobrouApplication).scheduleUpdates()
            } catch (_: IOException) {
                Toast.makeText(context, R.string.save_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(stringResource(R.string.update_check), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(checked = enabled, onCheckedChange = null)
        }
        Text(stringResource(R.string.update_info), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun UpdatePrompt() {
    val prefs = updatePreferences()
    val tag = prefs[UpdateCheck.available] ?: return
    if (prefs[UpdateCheck.enabled] == false || prefs[UpdateCheck.dismissed] == tag) return
    val context = LocalContext.current
    val installed = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    if (!GitHubReleases.newer(tag, installed)) return
    val scope = rememberCoroutineScope()
    fun dismiss() {
        scope.launch {
            try {
                context.settings.edit { it[UpdateCheck.dismissed] = tag }
            } catch (_: IOException) {
                Toast.makeText(context, R.string.save_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text(stringResource(R.string.update_found, tag.drop(1))) },
        confirmButton = {
            TextButton(onClick = {
                val uri = "https://github.com/Thiago-Roqu3/Sobrou/releases/tag/$tag".toUri()
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, uri.toString(), Toast.LENGTH_LONG).show()
                }
            }) { Text("GitHub") }
        },
        dismissButton = { TextButton(onClick = ::dismiss) { Text(stringResource(R.string.skip_version)) } },
    )
}
