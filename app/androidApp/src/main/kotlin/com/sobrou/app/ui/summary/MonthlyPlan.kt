package com.sobrou.app.ui.summary

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sobrou.app.R
import com.sobrou.app.ui.LocalCategories
import com.sobrou.app.ui.components.*
import com.sobrou.app.util.*
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.YearMonth

internal fun forecast(spent: Long, today: LocalDate): java.math.BigInteger {
    require(spent >= 0)
    val day = today.dayOfMonth
    return (spent.toBigInteger() * today.lengthOfMonth().toBigInteger() + (day / 2).toBigInteger()) / day.toBigInteger()
}

@Composable
internal fun MonthlyPlan(month: YearMonth, data: MonthlySummary, model: SummaryViewModel) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60000)
        }
    }
    val categories = LocalCategories.current
    val limits by remember(month) { model.limits(month) }.collectAsStateWithLifecycle(null)
    var picker by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Long?>(null) }
    SobrouCard {
        if (month == YearMonth.from(today)) {
            val spent by remember(today) { model.spent(today) }.collectAsStateWithLifecycle(null)
            spent?.let {
                Text(stringResource(R.string.forecast_title), style = MaterialTheme.typography.titleMedium)
                Text(money(forecast(it, today), displayLocale(), LocalCurrency.current), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.forecast_hint), style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
            }
        }
        Text(stringResource(R.string.category_caps), style = MaterialTheme.typography.titleMedium)
        val totals = data.rows.associate { it.category.id to it.category.cents }
        limits?.forEach { cap ->
            val used = totals[cap.categoryId] ?: 0L
            val ratio = (used.coerceAtMost(cap.cents).toBigInteger() * 1000.toBigInteger() / cap.cents.toBigInteger()).toInt()
            val colors = MaterialTheme.colorScheme
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selected = cap.categoryId }.padding(vertical = 6.dp)) {
                CategoryLabel(cap.categoryId, categoryName(cap.categoryId))
                Text(format(used) + " / " + format(cap.cents))
                if (used > cap.cents) Text(stringResource(R.string.cap_above) + " " + format(used - cap.cents))
                BudgetProgress(ratio / 1000f, if (used > cap.cents) colors.error else colors.primary,
                    colors.primaryContainer, Modifier.fillMaxWidth().height(8.dp))
            }
        }
        TextButton(onClick = { picker = true }, enabled = limits != null && categories.isNotEmpty()) {
            Text(stringResource(R.string.cap_choose))
        }
    }
    if (picker) {
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text(monthLabel(month)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    categories.keys.forEach { id ->
                        TextButton(onClick = { selected = id; picker = false }) { CategoryLabel(id, categoryName(id)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picker = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
    selected?.let { id ->
        val old = limits?.find { it.categoryId == id }?.cents
        val input = remember(id) { TextFieldState(old?.toString().orEmpty()) }
        val scope = rememberCoroutineScope()
        var saving by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        var tooLong by remember { mutableStateOf(false) }
        fun save(amount: Long?) {
            if (saving) return
            saving = true
            scope.launch {
                try {
                    model.setLimit(month, id, amount)
                    selected = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                    saving = false
                }
            }
        }
        val amount = input.text.toString().toLongOrNull()?.takeIf { it > 0 }
        AlertDialog(
            onDismissRequest = { if (!saving) selected = null },
            title = { Text(categoryName(id) + " · " + monthLabel(month)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        state = input,
                        inputTransformation = centsInput { tooLong = it },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        outputTransformation = BankInput(displayLocale(), LocalCurrency.current),
                        label = { Text(stringResource(R.string.monthly_limit)) },
                        isError = tooLong || (input.text.isNotEmpty() && amount == null),
                    )
                    if (failed) Text(stringResource(R.string.save_failed))
                    if (old != null) TextButton(enabled = !saving, onClick = { save(null) }) { Text(stringResource(R.string.cap_remove)) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && amount != null && !tooLong, onClick = { amount?.let { save(it) } }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { selected = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
