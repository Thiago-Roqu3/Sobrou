package com.sobrou.app.ui.backup

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.work.*
import com.sobrou.app.MainActivity
import com.sobrou.app.R
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.backup.*
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.ui.settings.SettingCard
import com.sobrou.app.util.*
import java.time.YearMonth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal enum class FileOp(val title: Int) {
    Backup(R.string.backup_now), Restore(R.string.restore_file), Weekly(R.string.auto_backup),
    Csv(R.string.csv_export), Pdf(R.string.pdf_export),
}

internal class FileState {
    var select: (FileOp) -> Unit = {}
    var request by mutableStateOf<Pair<FileOp, Uri>?>(null)
    var busy by mutableStateOf(false)
}
internal val LocalFiles = staticCompositionLocalOf { FileState() }

// Mantém os contratos registrados enquanto o seletor do Android cobre a tela bloqueada.
@Composable
internal fun FileHost(content: @Composable () -> Unit) {
    val state = remember { FileState() }
    fun received(op: FileOp, uri: Uri?) {
        if (uri?.scheme == "content") state.request = op to uri
    }
    val create = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { received(FileOp.Backup, it) }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { received(FileOp.Restore, it) }
    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { received(FileOp.Weekly, it) }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { received(FileOp.Csv, it) }
    val pdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { received(FileOp.Pdf, it) }
    SideEffect {
        state.select = { op ->
            val name = "Sobrou-" + java.time.LocalDate.now()
            when (op) {
                FileOp.Backup -> create.launch("$name.sobrou")
                FileOp.Restore -> restore.launch(arrayOf("*/*"))
                FileOp.Weekly -> folder.launch(null)
                FileOp.Csv -> csv.launch("$name.csv")
                FileOp.Pdf -> pdf.launch("$name.pdf")
            }
        }
    }
    CompositionLocalProvider(LocalFiles provides state, content = content)
}

@Composable
internal fun FileSettings() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as? SobrouApplication ?: return
    val files = LocalFiles.current
    val scope = rememberCoroutineScope()
    val prefs by app.settings.data.collectAsStateWithLifecycle(null)
    val enabled = prefs?.get(Archive.directory) != null
    val last = prefs?.get(Archive.last)
    var menu by remember { mutableStateOf(false) }
    SettingCard(stringResource(R.string.data_menu), when {
        prefs?.get(Archive.failed) == true -> stringResource(R.string.file_error)
        prefs?.get(WeeklyRetention.warning) == true -> stringResource(R.string.retention_error)
        last == null -> stringResource(R.string.backup_now)
        else -> java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, displayLocale()).format(java.util.Date(last))
    }) { menu = true }
    if (menu) AlertDialog(
        onDismissRequest = { menu = false },
        title = { Text(stringResource(R.string.data_menu)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FileOp.entries.forEach { op ->
                    if (op == FileOp.Weekly && enabled) {
                        val keep = prefs?.get(WeeklyRetention.count) ?: 0
                        Text(stringResource(R.string.retention_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.retention_hint))
                        Column(Modifier.selectableGroup()) {
                            WeeklyRetention.options.forEach { limit ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .selectable(keep == limit, role = Role.RadioButton) {
                                            scope.launch {
                                                try {
                                                    WeeklyRetention.select(app, limit)
                                                } catch (_: java.io.IOException) {
                                                    Toast.makeText(ctx, R.string.file_error, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(keep == limit, onClick = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (limit == 0) stringResource(R.string.retention_all)
                                        else stringResource(R.string.retention_count, limit))
                                }
                            }
                        }
                        TextButton(onClick = {
                            menu = false
                            scope.launch {
                                WorkManager.getInstance(app).cancelUniqueWork("weekly-backup")
                                Archive.disable(app)
                            }
                        }) { Text(stringResource(R.string.stop_backup)) }
                    } else TextButton(onClick = { menu = false; files.select(op) }) { Text(stringResource(op.title)) }
                }
                Text(stringResource(R.string.export_warning))
            }
        },
        confirmButton = { TextButton(onClick = { menu = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
internal fun FileDialog(activity: MainActivity) {
    val state = LocalFiles.current
    val (op, uri) = state.request ?: return
    val app = activity.application as SobrouApplication
    val locale = displayLocale()
    val labels = (1L..8L).map { categoryName(it) } + listOf("ISO 8601", stringResource(R.string.category),
        stringResource(R.string.expense_value), stringResource(R.string.currency_title), stringResource(R.string.note))
    val pass = remember { TextFieldState() }
    val repeat = remember { TextFieldState() }
    var error by remember { mutableStateOf(false) }
    val plain = op == FileOp.Csv || op == FileOp.Pdf
    val restoring = op == FileOp.Restore
    val valid = plain || (pass.text.length in 12..128 && (restoring || pass.text.toString() == repeat.text.toString()))
    AlertDialog(
        onDismissRequest = { if (!state.busy) state.request = null },
        title = { Text(stringResource(op.title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (state.busy) CircularProgressIndicator()
                else if (plain) Text(stringResource(R.string.export_warning))
                else {
                    Text(stringResource(if (restoring) R.string.replace_warning else R.string.keep_password))
                    @Composable fun field(value: TextFieldState, title: Int) {
                        OutlinedSecureTextField(state = value, label = { Text(stringResource(title)) })
                    }
                    field(pass, R.string.backup_password)
                    if (!restoring) field(repeat, R.string.repeat_password)
                }
                if (error) Text(stringResource(R.string.file_error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !state.busy && valid, onClick = {
                if (state.busy) return@TextButton
                val password = pass.text.toString().toCharArray()
                pass.clearText()
                repeat.clearText()
                state.busy = true
                error = false
                activity.lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            when {
                                plain -> export(app, uri, op == FileOp.Csv, locale, labels, YearMonth.now())
                                restoring -> Archive.restore(app, Archive.open(Archive.read(app, uri), password))
                                else -> {
                                    val material = Archive.material(password)
                                    try {
                                        if (op == FileOp.Weekly) {
                                            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                                            Archive.configure(app, uri, material)
                                            try {
                                                Archive.weekly(app)
                                                WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                                                    "weekly-backup", ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                                                    PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS)
                                                        .setInitialDelay(7, TimeUnit.DAYS).build(),
                                                ).result.get()
                                            } catch (e: Exception) {
                                                Archive.disable(app)
                                                throw e
                                            }
                                        } else Archive.write(app, uri, material)
                                    } finally { material.fill(0) }
                                }
                            }
                        }
                        state.request = null
                        Toast.makeText(activity, R.string.file_done, Toast.LENGTH_LONG).show()
                        if (restoring) {
                            activity.finish()
                            activity.startActivity(Intent(activity, MainActivity::class.java))
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = true }
                    finally { password.fill(0.toChar()); state.busy = false }
                }
            }) { Text(stringResource(if (restoring) R.string.restore_file else android.R.string.ok)) }
        },
        dismissButton = {
            TextButton(enabled = !state.busy, onClick = { state.request = null }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
