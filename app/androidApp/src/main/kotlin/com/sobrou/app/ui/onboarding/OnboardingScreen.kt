package com.sobrou.app.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import com.sobrou.app.ui.components.BankInput
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.navigation.SobrouNavigation
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.util.MoneyFormatter
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun OnboardingRoute(model: OnboardingViewModel = viewModel()) {
    val state by model.ui.collectAsStateWithLifecycle()
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        model.checkMonth()
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed) {
        while (resumed) {
            delay(60_000)
            model.checkMonth()
        }
    }
    val limit = state.limit
    when {
        state.loading -> Column(
            Modifier.fillMaxSize().safeDrawingPadding(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.failed) {
                Text(stringResource(R.string.load_failed))
                Button(onClick = model::retry) { Text(stringResource(R.string.retry)) }
            } else CircularProgressIndicator()
        }
        limit != null -> SobrouNavigation(state.month)
        else -> key(state.month) {
            val month = state.month
            OnboardingScreen(state) { model.save(month, it) }
        }
    }
}

@Composable
fun OnboardingScreen(state: SetupState, save: (Long) -> Unit) {
    var digits by rememberSaveable(state.month) { mutableStateOf("") }
    var tooLong by rememberSaveable { mutableStateOf(false) }
    val amount = MoneyFormatter.parseDigits(digits)
    val valid = !tooLong && amount != null && amount > 0
    val enabled = valid && !state.saving
    val submit = { if (enabled && amount != null) save(amount) }
    val focus = remember { FocusRequester() }
    val period = state.month.format(DateTimeFormatter.ofPattern("MMMM 'de' uuuu", Locale.forLanguageTag("pt-BR")))
    if (!LocalInspectionMode.current) LaunchedEffect(focus) { focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.setup_question, period), style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = digits,
                onValueChange = { input ->
                    tooLong = input.length > 19
                    if (!tooLong && input.all { it in '0'..'9' }) {
                        digits = if (input.isEmpty()) "" else input.trimStart('0').ifEmpty { "0" }
                    }
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.monthly_limit)) },
                textStyle = MaterialTheme.typography.headlineMedium,
                visualTransformation = BankInput,
                singleLine = true,
                readOnly = state.saving,
                isError = digits.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                supportingText = {
                    Text(stringResource(if (tooLong) R.string.money_too_long else if (digits.isNotEmpty() && !valid) R.string.invalid_limit else R.string.setup_hint))
                }
            )
            if (state.failed) Text(stringResource(R.string.save_failed), color = MaterialTheme.colorScheme.error)
            Button(onClick = submit, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(if (state.saving) R.string.saving else R.string.start))
            }
        }
    }
}
