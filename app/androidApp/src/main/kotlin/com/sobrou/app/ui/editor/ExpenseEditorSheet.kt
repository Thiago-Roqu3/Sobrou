package com.sobrou.app.ui.editor

import android.app.DatePickerDialog
import com.sobrou.app.data.local.ExpenseEntity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sobrou.app.R
import com.sobrou.app.data.local.CategoryEntity
import com.sobrou.app.ui.components.BankInput
import com.sobrou.app.util.DateFormatter
import com.sobrou.app.util.MoneyFormatter
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExpenseEditorSheet(
    model: ExpenseEditorViewModel
) {
    val categories by model.categories.collectAsStateWithLifecycle(null)
    val result by model.result.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(sheetState = sheet, onDismissRequest = model::dismiss) {
        ExpenseForm(categories, result, model.original, model::delete, model::save)
    }
}

@Composable
internal fun ExpenseForm(
    categories: List<CategoryEntity>?,
    result: SaveState,
    original: ExpenseEntity? = null,
    delete: () -> Unit = {},
    save: (Long, Long, Long, String) -> Unit
) {
    var digits by rememberSaveable { mutableStateOf(original?.amountCents?.toString().orEmpty()) }
    var selected by rememberSaveable { mutableStateOf(original?.categoryId) }
    var day by rememberSaveable { mutableLongStateOf(original?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    // Notas legadas grandes ficam no banco, fora do estado salvo da Activity.
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var legacyEdit by remember { mutableStateOf<String?>(null) }
    val note = legacyEdit ?: draft ?: original?.note.orEmpty()
    var picking by rememberSaveable { mutableStateOf(false) }
    var tooLong by rememberSaveable { mutableStateOf(false) }
    var noteRejected by rememberSaveable { mutableStateOf(false) }
    val amount = MoneyFormatter.parseDigits(digits)
    val invalid = tooLong || amount == null || amount <= 0
    val busy = result == SaveState.Saving
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    if (original == null && !LocalInspectionMode.current) LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    if (picking) DisposableEffect(context) {
        val date = LocalDate.ofEpochDay(day)
        val dialog = DatePickerDialog(context, { _, year, month, dateOfMonth ->
            day = LocalDate.of(year, month + 1, dateOfMonth).toEpochDay()
        }, date.year, date.monthValue - 1, date.dayOfMonth)
        dialog.setOnDismissListener { picking = false }
        dialog.show()
        onDispose { dialog.dismiss() }
    }

    Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(if (original == null) R.string.add_expense else R.string.edit_expense), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = digits,
                onValueChange = { value ->
                    tooLong = value.length > 19
                    if (!tooLong && value.all { it in '0'..'9' }) {
                        digits = if (value.isEmpty()) "" else value.trimStart('0').ifEmpty { "0" }
                    }
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.expense_value)) },
                singleLine = true,
                readOnly = busy,
                isError = digits.isNotEmpty() && invalid,
                textStyle = MaterialTheme.typography.headlineMedium,
                visualTransformation = BankInput,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (tooLong) Text(stringResource(R.string.money_too_long))
            else if (digits.isNotEmpty() && invalid) Text(stringResource(R.string.bad_amount))
            Text(stringResource(R.string.category), style = MaterialTheme.typography.titleMedium)
            when {
                categories == null -> LinearProgressIndicator()
                categories.isEmpty() -> Text(stringResource(R.string.categories_failed))
                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { item ->
                        FilterChip(
                            selected = selected == item.id,
                            onClick = { selected = item.id; manager.clearFocus() },
                            enabled = !busy,
                            leadingIcon = { com.sobrou.app.ui.components.CategoryIcon(item.id) },
                            label = { Text(item.name) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
            val dateLabel = if (day == LocalDate.now().toEpochDay()) stringResource(R.string.today)
                else DateFormatter.format(day)
            OutlinedButton(
                onClick = { manager.clearFocus(); picking = true },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.expense_date, dateLabel)) }
            OutlinedTextField(
                value = note, onValueChange = {
                    noteRejected = it.length > 500
                    if (!noteRejected) {
                        legacyEdit = null
                        draft = it
                    } else if (it.length < note.length) legacyEdit = it
                }, readOnly = busy,
                isError = noteRejected,
                supportingText = {
                    if (noteRejected) Text(stringResource(R.string.note_too_long))
                    else if (note.length > 500) Text(stringResource(R.string.legacy_note))
                    else Text("${note.length}/500")
                },
                modifier = Modifier.fillMaxWidth(), maxLines = 3,
                label = { Text(stringResource(R.string.note)) }
            )
            if (original != null) {
                TextButton(onClick = delete, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.delete_expense), color = MaterialTheme.colorScheme.error)
                }
            }
            if (result == SaveState.DeleteFailed) Text(stringResource(R.string.delete_failed), color = MaterialTheme.colorScheme.error)
            if (result == SaveState.Failed) Text(stringResource(R.string.save_failed), color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = {
                manager.clearFocus()
                save(requireNotNull(amount), requireNotNull(selected), day, note)
            },
            enabled = !busy && !invalid && !noteRejected && (note.length <= 500 || note == original?.note) && categories?.any { it.id == selected } == true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 56.dp)
        ) { Text(stringResource(if (busy) R.string.saving else if (original == null) R.string.save_expense else R.string.save_changes)) }
    }
}
