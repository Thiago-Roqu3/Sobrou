package com.sobrou.app.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.navigation.SobrouNavigation
import com.sobrou.app.ui.components.BankInput
import com.sobrou.app.ui.components.centsInput
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.util.*
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Composable
fun OnboardingRoute(model: OnboardingViewModel = viewModel()) {
    val state by model.ui.collectAsStateWithLifecycle()
    var resumed by remember { mutableStateOf(value = false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        model.checkMonth()
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed) {
        while (resumed) {
            delay(60.seconds)
            model.checkMonth()
        }
    }
    val limit = state.limit
    when {
        state.loading ->
            Column(
                Modifier.fillMaxSize().safeDrawingPadding(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.failed) {
                    Text(stringResource(R.string.load_failed))
                    Button(onClick = model::retry) { Text(stringResource(R.string.retry)) }
                } else {
                    CircularProgressIndicator()
                }
            }
        limit != null -> SobrouNavigation(state.month)
        else ->
            key(state.month) {
                val month = state.month
                OnboardingScreen(state) { model.save(month, it) }
            }
    }
}

@Composable
fun OnboardingScreen(
    state: SetupState,
    save: (Long) -> Unit,
) {
    val input = rememberSaveable(state.month, saver = TextFieldState.Saver) { TextFieldState() }
    var tooLong by rememberSaveable { mutableStateOf(value = false) }
    val digits = input.text.toString()
    val amount = MoneyFormatter.parseDigits(digits)
    val valid = !tooLong && (amount != null) && (amount > 0)
    val enabled = valid && !state.saving
    val submit = { if (enabled) save(amount) }
    val focus = remember { FocusRequester() }
    val period = monthLabel(state.month)
    if (!LocalInspectionMode.current) LaunchedEffect(focus) { focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.setup_question, period), style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                state = input,
                inputTransformation = centsInput { tooLong = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.monthly_limit)) },
                textStyle = MaterialTheme.typography.headlineMedium,
                outputTransformation = BankInput(displayLocale(), com.sobrou.app.util.LocalCurrency.current),
                lineLimits = TextFieldLineLimits.SingleLine,
                readOnly = state.saving,
                isError = digits.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
                supportingText = {
                    Text(
                        stringResource(
                            if (tooLong) {
                                R.string.money_too_long
                            } else if (digits.isNotEmpty() &&
                                !valid
                            ) {
                                R.string.invalid_limit
                            } else {
                                R.string.setup_hint
                            },
                            format(1),
                        ),
                    )
                },
            )
            val files = com.sobrou.app.ui.backup.LocalFiles.current
            TextButton(onClick = { files.select(com.sobrou.app.ui.backup.FileOp.Restore) }) {
                Text(stringResource(R.string.restore_file))
            }
            if (state.failed) Text(stringResource(R.string.save_failed), color = MaterialTheme.colorScheme.error)
            Button(onClick = submit, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(if (state.saving) R.string.saving else R.string.start))
            }
        }
    }
}
