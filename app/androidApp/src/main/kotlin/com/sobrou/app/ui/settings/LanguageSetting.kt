package com.sobrou.app.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sobrou.app.MainActivity
import com.sobrou.app.R
import com.sobrou.app.languageTag
import com.sobrou.app.languages
import com.sobrou.app.selectLanguage

@Composable
internal fun LanguageSetting() {
    val activity = LocalActivity.current as? MainActivity
    val current = activity?.languageTag().orEmpty()
    val system = stringResource(R.string.system_language)
    var open by rememberSaveable { mutableStateOf(false) }
    SettingCard(stringResource(R.string.language_title), languages[current] ?: system) { open = true }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.language_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    (mapOf("" to system) + languages).forEach { (tag, name) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(
                                selected = current == tag,
                                role = Role.RadioButton,
                            ) {
                                open = false
                                activity?.selectLanguage(tag)
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = tag == current, onClick = null)
                            Text(name, Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel_edit)) }
            },
        )
    }
}
