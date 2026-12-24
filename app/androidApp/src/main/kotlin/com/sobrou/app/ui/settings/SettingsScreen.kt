package com.sobrou.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.data.preferences.*
import com.sobrou.app.ui.LocalPrivacy
import com.sobrou.app.ui.components.BankInput
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.components.centsInput
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.ui.theme.title
import com.sobrou.app.util.*
import java.time.YearMonth

private fun ThemeMode.label() =
    when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@Composable
internal fun SettingsRoute(
    month: YearMonth,
    model: SettingsViewModel = viewModel(),
) {
    val palette by model.palette.collectAsStateWithLifecycle()
    val chart by model.limitView.collectAsStateWithLifecycle()
    val theme by model.theme.collectAsStateWithLifecycle()
    val state by model.ui.collectAsStateWithLifecycle()
    var attempt by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val version =
        remember(context) {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty()
        }
    key(month, attempt) {
        val query = remember(model) { model.limit(month) }
        val result = model.snapshot.observe(month, query)
        val limit = result?.getOrNull()
        when {
            limit != null -> {
                SettingsScreen(month, limit, theme, version, palette, chart, model::show)
                if (state.dialog == SettingsDialog.PaletteChoice || state.dialog == SettingsDialog.ChartChoice) {
                    AppearanceDialog(state, palette, chart, { model.show(null) }, model::changePalette, model::changeLimitView)
                } else if (state.dialog != null) {
                    SettingsDialogContent(
                        month,
                        limit,
                        theme,
                        state,
                        { model.show(null) },
                        model::changeTheme,
                    ) { model.changeLimit(month, it) }
                }
            }
            result == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            else ->
                Column(Modifier.padding(ScreenPadding)) {
                    Text(stringResource(R.string.load_failed))
                    Button(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
                }
        }
    }
}

@Composable
internal fun SettingsScreen(
    month: YearMonth,
    limit: Long,
    theme: ThemeMode,
    version: String,
    palette: Palette = Palette.GREEN,
    chart: LimitView = LimitView.BAR,
    open: (SettingsDialog) -> Unit,
) {
    val type = MaterialTheme.typography
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.settings), style = type.titleLarge)
        Text(stringResource(R.string.planning), style = type.titleMedium)
        SettingCard(stringResource(R.string.edit_month_limit, monthLabel(month)), format(limit)) {
            open(SettingsDialog.Limit)
        }
        Text(stringResource(R.string.appearance), style = type.titleMedium)
        LanguageSetting()
        CurrencySetting()
        CategorySetting()
        SettingCard(stringResource(R.string.theme_title), stringResource(theme.label())) {
            open(SettingsDialog.Theme)
        }
        SettingCard(stringResource(R.string.palette_title), stringResource(palette.title())) {
            open(SettingsDialog.PaletteChoice)
        }
        SettingCard(stringResource(R.string.chart_title), stringResource(chart.title())) {
            open(SettingsDialog.ChartChoice)
        }
        val (lockedOnReturn, _, changeLock) = LocalPrivacy.current
        Text(stringResource(R.string.privacy), style = type.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        SobrouCard(Modifier.toggleable(lockedOnReturn, role = Role.Switch, onValueChange = changeLock)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.require_unlock), Modifier.weight(1f), style = type.titleMedium)
                Switch(checked = lockedOnReturn, onCheckedChange = null)
            }
            Text(stringResource(R.string.lock_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        var policy by rememberSaveable { mutableStateOf(false) }
        SettingCard(stringResource(R.string.policy_title), stringResource(R.string.policy_hint)) { policy = true }
        if (policy) AlertDialog(
            onDismissRequest = { policy = false },
            title = { Text(stringResource(R.string.policy_title)) },
            text = { Text(stringResource(R.string.policy_body), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { policy = false }) { Text(stringResource(android.R.string.ok)) } }
        )
        com.sobrou.app.ui.backup.FileSettings()
        com.sobrou.app.notifications.AlertSettings()
        Text(stringResource(R.string.about), style = type.titleMedium)
        com.sobrou.app.UpdateSetting()
        val sponsor = stringResource(R.string.sponsor_text)
        if (sponsor.isNotBlank()) {
            SobrouCard {
                Text(stringResource(R.string.ad_label), style = type.labelSmall)
                Text(sponsor)
            }
        }
        SobrouCard {
            Text(stringResource(R.string.app_name), style = type.titleMedium)
            Text(stringResource(R.string.version_name, version), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SettingCard(
    title: String,
    value: String,
    click: () -> Unit,
) {
    SobrouCard(Modifier.clickable(role = Role.Button, onClick = click)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleLarge)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
        }
    }
}

@Composable
internal fun SettingsDialogContent(
    month: YearMonth,
    limit: Long,
    theme: ThemeMode,
    state: SettingsState,
    cancel: () -> Unit,
    choose: (ThemeMode) -> Unit,
    save: (Long) -> Unit,
) {
    val editing = state.dialog == SettingsDialog.Limit
    val input =
        rememberSaveable(month.toString(), saver = TextFieldState.Saver) {
            val digits = limit.toString()
            TextFieldState(digits, TextRange(0, digits.length))
        }
    var tooLong by rememberSaveable { mutableStateOf(value = false) }
    val cents = MoneyFormatter.parseDigits(input.text.toString())
    val valid = !tooLong && (cents != null) && (cents > 0)
    AlertDialog(
        onDismissRequest = cancel,
        title = {
            Text(
                if (editing) {
                    stringResource(R.string.edit_month_limit, monthLabel(month))
                } else {
                    stringResource(R.string.theme_title)
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (editing) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    OutlinedTextField(
                        state = input,
                        inputTransformation = centsInput { tooLong = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        label = { Text(stringResource(R.string.monthly_limit)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        readOnly = state.saving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        outputTransformation = BankInput(displayLocale(), com.sobrou.app.util.LocalCurrency.current),
                        isError = !valid,
                        supportingText = {
                            Text(
                                stringResource(
                                    if (tooLong) {
                                        R.string.money_too_long
                                    } else if (valid) {
                                        R.string.setup_hint
                                    } else {
                                        R.string.invalid_limit
                                    },
                                    format(1),
                                ),
                            )
                        },
                    )
                } else {
                    Column(Modifier.selectableGroup()) {
                        ThemeMode.entries.forEach { mode ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .selectable(
                                        mode == theme,
                                        enabled = !state.saving,
                                        role = Role.RadioButton,
                                    ) { choose(mode) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = mode == theme, onClick = null)
                                Text(stringResource(mode.label()), Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
                state.error?.let {
                    Text(
                        stringResource(if (it == SettingsError.MonthChanged) R.string.month_changed else R.string.save_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (editing) {
                TextButton(
                    enabled = valid && !state.saving && (cents != limit),
                    onClick = { save(requireNotNull(cents)) },
                ) { Text(stringResource(if (state.saving) R.string.saving else R.string.save_changes)) }
            }
        },
        dismissButton = {
            TextButton(onClick = cancel, enabled = !state.saving) { Text(stringResource(R.string.cancel_edit)) }
        },
    )
}
