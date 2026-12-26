package com.sobrou.app.ui.finance

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sobrou.app.R
import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.Finance
import com.sobrou.app.data.repository.MovementRecord
import com.sobrou.app.data.repository.RemovedMovement
import com.sobrou.app.ui.LocalPrivacy
import com.sobrou.app.ui.components.*
import com.sobrou.app.ui.editor.ExpenseEditorViewModel
import com.sobrou.app.ui.settings.SettingCard
import com.sobrou.app.util.*
import java.math.BigInteger
import java.time.*

internal val LocalEditor = compositionLocalOf<ExpenseEditorViewModel?> { null }

@Composable
private fun amount(value: BigInteger) = if (LocalPrivacy.current.hidden) "••••••"
    else money(value, displayLocale(), LocalCurrency.current)

@Composable
private fun AccountEntity.label() = name ?: stringResource(if (primarySlot == 1) R.string.fin_main else R.string.fin_account)

@Composable
internal fun HighlightSetting() {
    val model = LocalFinance.current ?: return
    val first by model.highlight.collectAsStateWithLifecycle(initialValue = false)
    SettingCard(
        stringResource(R.string.fin_highlight),
        stringResource(if (first) R.string.fin_available else R.string.remaining),
    ) {
        model.changeHighlight(!first)
    }
    if (model.failed) Text(stringResource(R.string.save_failed))
}

@Composable
internal fun ExpenseAccount() {
    val editor = LocalEditor.current ?: return
    val model = LocalFinance.current ?: return
    val rows by model.accounts.collectAsStateWithLifecycle(emptyList())
    val accounts = rows.filter { !it.archived || (it.id == editor.original?.accountId) }
    if (accounts.size > 1) Accounts(accounts, editor.accountId.takeIf { it != 0L } ?: accounts.first { it.primarySlot == 1 }.id) { editor.accountId = it }
}

@Composable
private fun Accounts(rows: List<AccountEntity>, id: Long, choose: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { account ->
            FilterChip(id == account.id, { choose(account.id) }, { Text(account.label()) })
        }
    }
}

@Composable
internal fun AccountCard(top: Boolean) {
    val model = LocalFinance.current ?: return
    val first by model.highlight.collectAsStateWithLifecycle(initialValue = false)
    if (top != first) return
    val state by model.data.collectAsStateWithLifecycle()
    val data = state
    if (data == null) {
        if (model.failed) TextButton(onClick = model::refresh) { Text(stringResource(R.string.retry)) }
        return
    }
    var open by rememberSaveable { mutableStateOf(value = false) }
    val privacy = LocalPrivacy.current
    SobrouCard {
        Text(stringResource(R.string.fin_available), style = MaterialTheme.typography.titleMedium)
        Text(amount(data.available), style = if (first) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall)
        if (!privacy.hidden && (data.available.signum() < 0)) Text(stringResource(R.string.fin_negative), color = MaterialTheme.colorScheme.error)
        if (data.accounts.size > 1) data.accounts.filterNot { it.archived }.forEach {
            AccountLine(it, amount(data.balances.getValue(it.id)))
        }
        FlowRow {
            TextButton(onClick = { open = true }) { Text(stringResource(R.string.fin_manage)) }
            if (first) TextButton(onClick = { privacy.changeHidden(!privacy.hidden) }) {
                Text(stringResource(if (privacy.hidden) R.string.show_balance else R.string.hide_balance))
            }
        }
    }
    if (open) Ledger(model, data) { open = false }
}

@Composable
internal fun CashFlow(month: YearMonth) {
    val model = LocalFinance.current ?: return
    val state by model.data.collectAsStateWithLifecycle()
    val data = state ?: return
    val totals = remember(data, month) { data.totals(month) }
    val income = totals.first
    val expense = totals.second
    val max = maxOf(income, expense, BigInteger.ONE)
    SobrouCard {
        Text(stringResource(R.string.fin_net) + " · " + amount(income - expense), style = MaterialTheme.typography.titleMedium)
        CashFlowLine(R.string.fin_income, income, max, MaterialTheme.colorScheme.primary)
        CashFlowLine(R.string.expenses, expense, max, MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun CashFlowLine(label: Int, value: BigInteger, max: BigInteger, color: Color) {
    Text(stringResource(label) + " · " + amount(value))
    if (!LocalPrivacy.current.hidden) {
        val ratio = ((value * 10000.toBigInteger()) / max).toInt() / 10000f
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = color,
        )
    }
}

private enum class Action(val title: Int) {
    Income(R.string.fin_income), Transfer(R.string.fin_transfer), Account(R.string.fin_account)
}

@Composable
private fun Ledger(model: FinanceViewModel, data: Finance, close: () -> Unit) {
    var record by remember { mutableStateOf<MovementRecord?>(null) }
    var series by remember { mutableStateOf<IncomeRuleEntity?>(null) }
    var removed by remember { mutableStateOf<RemovedMovement?>(null) }
    var action by remember { mutableStateOf<Action?>(null) }
    var editing by remember { mutableStateOf<Long?>(null) }
    var history by rememberSaveable { mutableStateOf<Long?>(null) }
    val details = data.accounts.find { it.id == history }
    if (details != null) {
        AccountHistory(details, model, data) { history = null }
        return
    }
    val selected = action
    if (selected != null) {
        key(selected) {
            EntryForm(model, data, selected, data.accounts.find { it.id == editing }, record, series) {
                action = null
                editing = null
                record = null
                series = null
            }
        }
        return
    }
    val names = mutableMapOf<Long, String>()
    data.accounts.forEach { names[it.id] = it.label() }
    val privacy = LocalPrivacy.current
    val hidden = privacy.hidden
    @Composable
    fun actions(entry: MovementRecord) {
        if (!hidden) FlowRow {
            TextButton(
                onClick = {
                    record = entry
                    action = if (entry is MovementRecord.Income) Action.Income else Action.Transfer
                },
                enabled = !model.busy,
            ) { Text(stringResource(R.string.fin_edit)) }
            TextButton(
                onClick = { model.submit { removed = remove(entry) } },
                enabled = !model.busy && (removed == null),
            ) {
                Text(stringResource(R.string.fin_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    AlertDialog(onDismissRequest = close,
        title = {
            Column {
                Text(stringResource(R.string.fin_manage))
                removed?.let { deleted ->
                    Text(stringResource(R.string.fin_deleted), style = MaterialTheme.typography.bodyMedium)
                    Row {
                        TextButton({ model.submit({ removed = null }) { undo(deleted) } }, enabled = !model.busy) {
                            Text(stringResource(R.string.undo_delete))
                        }
                        TextButton({ removed = null }, enabled = !model.busy) { Text(stringResource(R.string.cancel_edit)) }
                    }
                }
            }
        },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 500.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Action.entries) { item ->
                    OutlinedButton({ action = item }, Modifier.fillMaxWidth(), enabled = !model.busy &&
                        (item != Action.Transfer || data.accounts.count { !it.archived } > 1)) { Text("+ " + stringResource(item.title)) }
                }
                if (data.accounts.count { !it.archived } < 2) item { Text(stringResource(R.string.fin_need)) }
                if (model.failed) item { Text(stringResource(R.string.save_failed)) }
                if (hidden) item { TextButton({ privacy.changeHidden(false) }) { Text(stringResource(R.string.fin_reveal)) } }
                items(data.accounts, key = { "account-${it.id}" }) { row ->
                    TextButton({
                        editing = row.id
                        action = Action.Account
                    }, Modifier.fillMaxWidth(), enabled = !hidden) {
                        AccountLine(row, amount(data.balances.getValue(row.id)))
                    }
                    TextButton({ history = row.id }) { Text(stringResource(R.string.see_all)) }
                }
                items(data.rules, key = { "rule-${it.id}" }) { rule ->
                    HorizontalDivider()
                    Text((if (hidden) "••••" else rule.title) + " · " + stringResource(frequencyLabel(rule.frequency)))
                    Text(dateLabel(rule.startDay) + " · " + amount(rule.amountCents.toBigInteger()))
                    if (rule.paused) Text(stringResource(R.string.paused))
                    if (!hidden) FlowRow {
                        TextButton({ series = rule; action = Action.Income }, enabled = !model.busy) {
                            Text(stringResource(R.string.fin_edit_series))
                        }
                        TextButton({ model.submit { changeRule(rule, rule.copy(paused = !rule.paused)) } }, enabled = !model.busy) {
                            Text(stringResource(if (rule.paused) R.string.resume_plan else R.string.pause_plan))
                        }
                    }
                }
                items(data.incomes, key = { "income-${it.id}" }) { row ->
                    HorizontalDivider()
                    Text((if (hidden) "••••" else row.title) + " · " + names[row.accountId])
                    Text(dateLabel(row.dateEpochDay) + " · " + amount(row.amountCents.toBigInteger()))
                    if (row.dateEpochDay > data.today) Text(stringResource(R.string.pending))
                    else if (!row.received && hidden) Text(stringResource(R.string.pending))
                    else if (!row.received) TextButton({ model.submit { receive(row.id) } }, enabled = !model.busy) {
                        Text(stringResource(R.string.fin_confirm))
                    } else Text(stringResource(R.string.posted))
                    actions(MovementRecord.Income(row))
                }
                items(data.transfers, key = { "transfer-${it.id}" }) {
                    HorizontalDivider()
                    Text(names[it.sourceId].orEmpty() + " → " + names[it.targetId].orEmpty())
                    Text(dateLabel(it.dateEpochDay) + " · " + amount(it.amountCents.toBigInteger()))
                    actions(MovementRecord.Transfer(it))
                }
            }
        },
        confirmButton = { TextButton(close) { Text(stringResource(android.R.string.ok)) } },
    )
}

private fun frequencyLabel(value: IncomeFrequency?) = when (value) {
    null -> R.string.once
    IncomeFrequency.WEEKLY -> R.string.weekly
    IncomeFrequency.FORTNIGHTLY -> R.string.fin_fortnight
    IncomeFrequency.MONTHLY -> R.string.monthly
    IncomeFrequency.YEARLY -> R.string.yearly
}

@Composable
private fun EntryForm(model: FinanceViewModel, data: Finance, action: Action, original: AccountEntity?,
    record: MovementRecord?, series: IncomeRuleEntity?, back: () -> Unit) {
    val incoming = (record as? MovementRecord.Income)?.row
    val outgoing = (record as? MovementRecord.Transfer)?.row
    val accounts = data.accounts.filterNot { it.archived }
    val initialTitle = incoming?.title ?: series?.title ?: original?.label().orEmpty()
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    val choices = rememberSaveable(saver = AccountChoices.saver) { AccountChoices(original) }
    var source by rememberSaveable { mutableLongStateOf(incoming?.accountId ?: outgoing?.sourceId ?: series?.accountId ?: accounts.single { it.primarySlot == 1 }.id) }
    var target by rememberSaveable { mutableLongStateOf(outgoing?.targetId ?: accounts.firstOrNull { it.id != source }?.id ?: 0L) }
    var day by rememberSaveable { mutableLongStateOf(incoming?.dateEpochDay ?: outgoing?.dateEpochDay ?: data.today) }
    var frequency by rememberSaveable { mutableStateOf(series?.frequency) }
    var auto by rememberSaveable { mutableStateOf(incoming?.received ?: series?.automatic ?: true) }
    var negative by rememberSaveable { mutableStateOf((original?.initialCents ?: 0L) < 0L) }
    val input = rememberTextFieldState((incoming?.amountCents ?: outgoing?.amountCents ?: original?.initialCents)?.toBigInteger()?.abs()?.toString().orEmpty())
    var overflow by remember { mutableStateOf(value = false) }
    val account = action == Action.Account
    val transfer = action == Action.Transfer
    val context = LocalContext.current
    val cents = input.text.toString().toLongOrNull() ?: 0L
    val valid = (account || accounts.any { it.id == source }) && !overflow && !model.busy && (account || cents > 0) &&
        (if (transfer) source != target && accounts.any { it.id == target } && day <= data.today else title.isNotBlank())
    AlertDialog(
        onDismissRequest = { if (!model.busy) back() },
        title = { Text(stringResource(action.title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!transfer) OutlinedTextField(title, { if (it.length <= 60) title = it },
                    label = { Text(stringResource(if (account) R.string.fin_name else R.string.fin_source)) },
                    singleLine = true)
                OutlinedTextField(
                    state = input, inputTransformation = centsInput { overflow = it },
                    outputTransformation = BankInput(displayLocale(), LocalCurrency.current),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(stringResource(if (account) R.string.fin_initial else R.string.fin_amount)) },
                )
                if (overflow) Text(stringResource(R.string.money_too_long))
                if (account) {
                    AccountOptions(choices, original, data)
                    FilterChip(negative, { negative = !negative }, { Text(stringResource(R.string.fin_negative)) })
                } else {
                    Text(stringResource(if (transfer) R.string.fin_from else R.string.fin_account))
                    Accounts(accounts, source) {
                        if (it == target) target = source
                        source = it
                    }
                    if (transfer) {
                        Text(stringResource(R.string.fin_to))
                        Accounts(accounts.filterNot { it.id == source }, target) { target = it }
                        val adjustment = when (source) {
                            outgoing?.sourceId -> outgoing.amountCents
                            outgoing?.targetId -> -outgoing.amountCents
                            else -> 0L
                        }
                        if (!LocalPrivacy.current.hidden && cents.toBigInteger() > data.balances.getValue(source) + adjustment.toBigInteger()) {
                            Text(stringResource(R.string.fin_negative), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (series == null) TextButton({
                        val date = LocalDate.ofEpochDay(day)
                        DatePickerDialog(context, { _, y, m, d -> day = LocalDate.of(y, m + 1, d).toEpochDay() },
                            date.year, date.monthValue - 1, date.dayOfMonth).apply {
                            if (transfer) datePicker.maxDate = System.currentTimeMillis()
                        }.show()
                    }) { Text(dateLabel(day)) }
                    if (!transfer) {
                        if (series != null) {
                            Text(stringResource(R.string.fin_future))
                        }
                        if (incoming?.ruleId != null) {
                            Text(stringResource(R.string.fin_only))
                        }
                        if (incoming == null) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val options = if (series == null) listOf(null) + IncomeFrequency.entries else IncomeFrequency.entries
                            options.forEach { option ->
                                FilterChip(frequency == option, { frequency = option }, { Text(stringResource(frequencyLabel(option))) })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(if (incoming != null && day <= data.today) R.string.posted else R.string.fin_auto), Modifier.weight(1f))
                            Switch(auto, { auto = it })
                        }
                    }
                }
                if (model.failed) Text(stringResource(R.string.save_failed))
            }
        },
        confirmButton = {
            Button({
                model.submit(back) {
                    when (action) {
                        Action.Account -> saveAccount(original, AccountEntity(
                            name = if (original != null && title == initialTitle) original.name else title.trim(),
                            initialCents = if (negative) -cents else cents,
                            kind = choices.kind, iconKey = choices.icon, colorKey = choices.color,
                            included = choices.included, archived = choices.archived,
                            id = original?.id ?: 0, primarySlot = if (choices.primary) 1 else null,
                        ))
                        Action.Transfer -> if (outgoing == null) this.transfer(source, target, cents, day)
                            else editTransfer(outgoing, outgoing.copy(sourceId = source, targetId = target,
                                amountCents = cents, dateEpochDay = day))
                        Action.Income -> when {
                            series != null -> changeRule(series, series.copy(title = title.trim(), accountId = source,
                                amountCents = cents, frequency = requireNotNull(frequency), automatic = auto))
                            incoming != null -> editIncome(incoming, incoming.copy(title = title.trim(), accountId = source,
                                amountCents = cents, dateEpochDay = day, received = auto))
                            else -> income(source, title, cents, day, frequency, auto)
                        }
                    }
                }
            }, enabled = valid) { Text(stringResource(R.string.save_changes)) }
        },
        dismissButton = { TextButton(back, enabled = !model.busy) { Text(stringResource(R.string.cancel_edit)) } },
    )
}

private class AccountChoices(original: AccountEntity?) {
    var kind by mutableStateOf(original?.kind ?: "wallet")
    var icon by mutableStateOf(original?.iconKey ?: "wallet")
    var color by mutableStateOf(original?.colorKey ?: "green")
    var included by mutableStateOf(original?.included ?: true)
    var primary by mutableStateOf(original?.primarySlot == 1)
    var archived by mutableStateOf(original?.archived ?: false)

    companion object {
        val saver = androidx.compose.runtime.saveable.listSaver<AccountChoices, Any>(
            save = { listOf(it.kind, it.icon, it.color, it.included, it.primary, it.archived) },
        ) { values ->
            AccountChoices(null).apply {
                kind = values[0] as String
                icon = values[1] as String
                color = values[2] as String
                included = values[3] as Boolean
                primary = values[4] as Boolean
                archived = values[5] as Boolean
            }
        }
    }
}

private val symbols = listOf("👛", "🏦", "💳", "★", "⌂", "♥")
private val swatches = listOf(0xFF147753, 0xFF245FAD, 0xFF7946AA, 0xFFAE4908, 0xFFAC3265, 0xFF565D68)

@Composable
private fun Badge(icon: String, color: String) {
    Box(Modifier.size(36.dp).background(Color(swatches[accountColors.indexOf(color).coerceAtLeast(0)]), CircleShape),
        contentAlignment = Alignment.Center) {
        Text(symbols[accountIcons.indexOf(icon).coerceAtLeast(0)], color = Color.White)
    }
}

@Composable
private fun AccountLine(row: AccountEntity, balance: String) {
    val labels = stringArrayResource(R.array.account_options)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Badge(row.iconKey, row.colorKey)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(row.label() + " · " + balance)
            val details = buildList {
                add(labels[accountKinds.indexOf(row.kind).coerceAtLeast(0)])
                if (row.primarySlot == 1) add(labels[6])
                if (row.archived) add(labels[8]) else if (!row.included) add(labels[9])
            }
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AccountOptions(choice: AccountChoices, original: AccountEntity?, data: Finance) {
    val labels = stringArrayResource(R.array.account_options)
    val id = original?.id
    val blocked = id != null && (data.rules.any { it.accountId == id && !it.paused } ||
        data.incomes.any { it.accountId == id && !it.received } || id in data.scheduledAccounts)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        accountKinds.forEachIndexed { i, key ->
            FilterChip(choice.kind == key, { choice.kind = key }, { Text(labels[i]) })
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        accountIcons.forEachIndexed { i, key ->
            FilterChip(choice.icon == key, { choice.icon = key }, { Text(symbols[i]) })
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        accountColors.forEachIndexed { i, key ->
            FilterChip(choice.color == key, { choice.color = key },
                { Text(labels[11 + i]) }, leadingIcon = { Badge(choice.icon, key) })
        }
    }
    FilterChip(choice.included, { choice.included = !choice.included }, { Text(labels[7]) })
    FilterChip(choice.primary, { choice.primary = !choice.primary }, { Text(labels[6]) },
        enabled = original?.primarySlot != 1 && !choice.archived)
    if (original != null && !choice.primary) {
        FilterChip(choice.archived, { choice.archived = !choice.archived }, { Text(labels[8]) },
            enabled = !blocked || choice.archived)
        if (blocked) Text(labels[10])
    }
}

private data class Movement(val day: Long, val value: Long, val label: Int, val pending: Boolean = false)

@Composable
private fun AccountHistory(account: AccountEntity, model: FinanceViewModel, data: Finance, close: () -> Unit) {
    val rows by remember(account.id) { model.expenses(account.id) }.collectAsStateWithLifecycle(emptyList())
    val entries = remember(account.id, rows, data) {
        buildList {
            rows.forEach { add(Movement(it.dateEpochDay, -it.amountCents, R.string.expenses)) }
            data.incomes.filter { it.accountId == account.id }.forEach {
                add(Movement(it.dateEpochDay, it.amountCents, R.string.fin_income, !it.received))
            }
            data.transfers.forEach {
                if (it.sourceId == account.id) add(Movement(it.dateEpochDay, -it.amountCents, R.string.fin_transfer))
                if (it.targetId == account.id) add(Movement(it.dateEpochDay, it.amountCents, R.string.fin_transfer))
            }
        }.sortedByDescending { it.day }
    }
    AlertDialog(onDismissRequest = close, title = { Text(account.label()) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(stringResource(R.string.fin_initial) + " · " + amount(account.initialCents.toBigInteger())) }
                items(entries) {
                    HorizontalDivider()
                    Text(dateLabel(it.day) + " · " + stringResource(it.label))
                    Text(amount(it.value.toBigInteger()))
                    if (it.pending || it.day > data.today) Text(stringResource(R.string.pending))
                }
            }
        },
        confirmButton = { TextButton(close) { Text(stringResource(android.R.string.ok)) } },
    )
}
