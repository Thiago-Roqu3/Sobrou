package com.sobrou.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.ui.components.SobrouBottomBar
import com.sobrou.app.ui.editor.ExpenseEditorSheet
import com.sobrou.app.ui.editor.ExpenseEditorViewModel
import com.sobrou.app.ui.expenses.ExpensesRoute
import com.sobrou.app.ui.home.HomeRoute
import com.sobrou.app.ui.settings.SettingsRoute
import com.sobrou.app.ui.summary.SummaryRoute
import java.time.YearMonth

internal enum class Destination(
    val title: Int,
) {
    Home(R.string.home),
    Expenses(R.string.expenses),
    Summary(R.string.summary),
    Settings(R.string.settings),
}

@Composable
internal fun SobrouNavigation(activeMonth: YearMonth) {
    var current by rememberSaveable { mutableStateOf(Destination.Home) }
    var summaryMonth by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var category by rememberSaveable { mutableStateOf<Long?>(null) }
    val editor: ExpenseEditorViewModel = viewModel()

    BackHandler(enabled = !editor.visible && (current != Destination.Home)) {
        current = Destination.Home
    }
    val messages = remember { SnackbarHostState() }
    editor.notice?.let { notice ->
        val text =
            stringResource(
                when {
                    notice.restoreFailed -> R.string.restore_failed
                    notice.deleted != null -> R.string.deleted_expense
                    else -> R.string.expense_saved
                },
            )
        val action =
            if (notice.deleted == null) {
                null
            } else {
                stringResource(if (notice.restoreFailed) R.string.retry else R.string.undo_delete)
            }
        LaunchedEffect(notice) {
            val response =
                messages.showSnackbar(
                    message = text,
                    actionLabel = action,
                    duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long,
                )
            editor.finishNotice(notice, response == SnackbarResult.ActionPerformed)
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { SobrouBottomBar(current, { current = it }) { editor.open() } },
    ) { padding ->
        Crossfade(
            targetState = current,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            animationSpec = tween(250),
            label = "Troca de aba",
        ) { page ->
            when (page) {
                Destination.Home -> {
                    HomeRoute(edit = editor::open) {
                        month = YearMonth.now().toString()
                        category = null
                        current = Destination.Expenses
                    }
                }
                Destination.Summary -> {
                    SummaryRoute(YearMonth.parse(summaryMonth)) { summaryMonth = it.toString() }
                }
                Destination.Expenses -> {
                    ExpensesRoute(YearMonth.parse(month), category, { month = it.toString() }, { category = it }, editor::open)
                }
                Destination.Settings -> SettingsRoute(activeMonth)
            }
        }
    }

    if (editor.visible) ExpenseEditorSheet(editor)
}
