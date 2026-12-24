package com.sobrou.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.sobrou.app.R
import com.sobrou.app.data.preferences.UserPreferences
import com.sobrou.app.util.*

@Composable
internal fun CurrencySetting() {
    val current = LocalCurrency.current
    val change = LocalCurrencyChange.current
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
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("$current → $next") },
            text = { Text(stringResource(R.string.currency_warning)) },
            confirmButton = {
                TextButton(onClick = { change(next); pending = null }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
