package com.sobrou.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.util.monthLabel
import java.time.YearMonth

@Composable
internal fun HistoryHeader(title: String, action: String, showAction: Boolean, calendar: (() -> Unit)? = null, onAction: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (calendar != null) {
            IconButton(onClick = calendar) { Icon(Icons.Filled.DateRange, stringResource(R.string.calendar)) }
        }
        if (showAction) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
        }
    }
}

@Composable
internal fun MonthSelector(month: YearMonth, select: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { select(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.previous_month))
        }
        Text(
            monthLabel(month),
            Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = { select(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.next_month))
        }
    }
}
