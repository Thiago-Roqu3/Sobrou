package com.sobrou.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.sobrou.app.R
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.repository.*
import kotlinx.coroutines.*
import java.text.NumberFormat
import java.text.DateFormat
import java.util.Date
import com.sobrou.app.data.preferences.UserPreferences
import com.sobrou.app.util.*

@Composable
internal fun CurrencySetting() {
    val current = LocalCurrency.current
    var expanded by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    Box {
        SettingCard(stringResource(R.string.currency_title), "$current · " + format(12345)) { expanded = true }
        DropdownMenu(expanded, { expanded = false }) {
            UserPreferences.currencies.forEach { code ->
                DropdownMenuItem(
                    text = { Text("$code · " + java.util.Currency.getInstance(code).getDisplayName(displayLocale())) },
                    onClick = {
                        expanded = false
                        if (code != current) pending = code
                    },
                )
            }
        }
    }
    pending?.let { next ->
        val activity = LocalActivity.current ?: return
        val scope = rememberCoroutineScope()
        var quote by remember { mutableStateOf<Quote?>(null) }
        var error by remember { mutableStateOf<Int?>(null) }
        var saving by remember { mutableStateOf(false) }
        val locale = displayLocale()
        LaunchedEffect(current, next) {
            try {
                quote = Exchange.fetch(current, next)
                delay(120000)
                if (!saving) error = R.string.fx_error
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = R.string.fx_error
            }
        }
        AlertDialog(
            onDismissRequest = { if (!saving) pending = null },
            title = { Text("$current → $next") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val failure = error
                    val value = quote
                    when {
                        failure != null -> Text(stringResource(failure))
                        saving || value == null -> CircularProgressIndicator()
                        else -> {
                            val rate = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 10 }
                            Text("1 $current ≈ ${rate.format(value.rate)} $next")
                            val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
                            Text("AwesomeAPI · " + date.format(Date.from(value.timestamp)))
                            Text(stringResource(R.string.currency_warning))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = quote != null && error == null && !saving, onClick = {
                    val value = quote ?: return@TextButton
                    if (saving) return@TextButton
                    saving = true
                    scope.launch {
                        try {
                            val app = activity.application as SobrouApplication
                            Exchange.apply(app.database, value, current)
                            // Descarta ações de desfazer e modelos com valores na unidade anterior.
                            activity.finish()
                            activity.startActivity(android.content.Intent(activity, com.sobrou.app.MainActivity::class.java))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = R.string.fx_failed
                            saving = false
                        }
                    }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
