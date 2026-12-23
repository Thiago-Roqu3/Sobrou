package com.sobrou.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.data.preferences.Palette
import com.sobrou.app.ui.theme.paletteScheme
import com.sobrou.app.ui.theme.title

@Composable
internal fun AppearanceDialog(
    state: SettingsState,
    palette: Palette,
    chart: LimitView,
    cancel: () -> Unit,
    pickPalette: (Palette) -> Unit,
    pickChart: (LimitView) -> Unit,
) {
    val colors = state.dialog == SettingsDialog.PaletteChoice
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(stringResource(if (colors) R.string.palette_title else R.string.chart_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                if (colors) {
                    Palette.entries.forEach { option ->
                        Choice(option.title(), palette == option, state.saving, { pickPalette(option) }) {
                            Box(Modifier.size(24.dp).background(paletteScheme(option, dark).primary, CircleShape))
                        }
                    }
                } else {
                    LimitView.entries.forEach { option ->
                        Choice(option.title(), chart == option, state.saving, { pickChart(option) }) {
                            val tint = MaterialTheme.colorScheme.primary
                            if (option == LimitView.BAR) {
                                Box(Modifier.size(24.dp, 6.dp).background(tint, CircleShape))
                            } else {
                                val count = if (option == LimitView.CATEGORY) 3 else 6
                                Canvas(Modifier.size(22.dp)) {
                                    repeat(count) { index ->
                                        drawArc(tint, -90f + index * 270f / count, 270f / count - 10f, false, style = Stroke(4.dp.toPx()))
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.error != null) Text(stringResource(R.string.save_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !state.saving, onClick = cancel) { Text(stringResource(R.string.cancel_edit)) }
        },
    )
}

@Composable
private fun Choice(title: Int, selected: Boolean, saving: Boolean, select: () -> Unit, sample: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected, enabled = !saving, role = Role.RadioButton, onClick = select),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sample()
        Text(stringResource(title), Modifier.weight(1f))
        RadioButton(selected, onClick = null, enabled = !saving)
    }
}
