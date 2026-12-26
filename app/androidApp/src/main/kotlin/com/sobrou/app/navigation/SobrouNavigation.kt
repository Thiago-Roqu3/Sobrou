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
import com.sobrou.app.ui.expenses.ExpensesViewModel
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
    var summaryMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val history: ExpensesViewModel = viewModel()
    val filters = history.filters
    var month by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<Long?>(null) }
    val editor: ExpenseEditorViewModel = viewModel()
    val activity = androidx.activity.compose.LocalActivity.current as? com.sobrou.app.MainActivity
    LaunchedEffect(activity?.widgetAdd) {
        if (activity?.widgetAdd == true) {
            activity.consumeAdd()
            editor.open()
        }
    }

    BackHandler(enabled = !editor.visible && (current != Destination.Home)) {
        current = Destination.Home
    }
    val messages = remember { SnackbarHostState() }
    editor.notice?.let { notice ->
        val text =
            stringResource(
                when {
                    notice.failed -> R.string.save_failed
                    notice.pending -> R.string.pending
                    (notice.duplicate != null) && notice.restoreFailed -> R.string.undo_copy_failed
                    notice.duplicate != null -> R.string.copied_today
                    notice.restoreFailed -> R.string.restore_failed
                    notice.deleted != null -> R.string.deleted_expense
                    else -> R.string.expense_saved
                },
            )
        val action =
            if ((notice.deleted == null) && (notice.duplicate == null)) {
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
    val finance: com.sobrou.app.ui.finance.FinanceViewModel = viewModel()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) { finance.refresh() }
    CompositionLocalProvider(com.sobrou.app.ui.finance.LocalFinance provides finance) {
        Scaffold(
            snackbarHost = { if (editor.notice?.pending != true) SnackbarHost(messages) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Column {
                    if (editor.notice?.pending == true) SnackbarHost(messages)
                    SobrouBottomBar(current, { current = it }) { editor.open() }
                }
            },
        ) { padding ->
            Crossfade(
                targetState = current,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                animationSpec = tween(250),
                label = "Troca de aba",
            ) { page ->
                val privacy = com.sobrou.app.ui.LocalPrivacy.current
                val financialPage = (page == Destination.Summary) || (page == Destination.Expenses)
                if (privacy.hidden && financialPage) {
                    Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Button({ privacy.changeHidden(false) }) { Text(stringResource(R.string.fin_reveal)) }
                    }
                } else when (page) {
                    Destination.Home -> {
                        fun openHistory(selected: Long?) {
                            filters.reset()
                            month = null
                            category = selected
                            current = Destination.Expenses
                        }
                        CompositionLocalProvider(com.sobrou.app.ui.LocalDuplicate provides editor::duplicate) {
                            HomeRoute(edit = editor::open, openCategory = ::openHistory) { openHistory(null) }
                        }
                    }
                    Destination.Summary -> {
                        SummaryRoute(summaryMonth?.let { YearMonth.parse(it) } ?: activeMonth) { selected ->
                            summaryMonth = selected.takeUnless { it == activeMonth }?.toString()
                        }
                    }
                    Destination.Expenses -> {
                        ExpensesRoute(
                            month?.let { YearMonth.parse(it) } ?: activeMonth,
                            category,
                            { month = it.takeUnless { selected -> selected == activeMonth }?.toString() },
                            { category = it },
                            editor::open,
                            filters,
                            history,
                            editor::duplicate,
                        )
                    }
                    Destination.Settings -> SettingsRoute(activeMonth)
                }
            }
        }

        if (editor.visible) ExpenseEditorSheet(editor)
    }
}
