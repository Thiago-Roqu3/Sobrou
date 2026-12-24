package com.sobrou.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.theme.title
import androidx.compose.ui.platform.LocalInspectionMode
import com.sobrou.app.util.categoryName
import com.sobrou.app.util.dateLabel
import com.sobrou.app.util.format

private val lightSlices = listOf(
    Color(0xFF00795C), Color(0xFF385FC4), Color(0xFFBD4C16), Color(0xFF8448B6),
    Color(0xFF007A95), Color(0xFFB33565), Color(0xFF916600), Color(0xFF506175),
)
private val darkSlices = listOf(
    Color(0xFF57DDAE), Color(0xFF93B5FF), Color(0xFFFFA577), Color(0xFFD2A4FF),
    Color(0xFF60D6E9), Color(0xFFFF90B5), Color(0xFFFFCE5F), Color(0xFFB9C8DD),
)

@Composable
internal fun sliceColors() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) darkSlices else lightSlices

private fun ChartSlice.tint(colors: List<Color>, custom: Map<Long, Int>) =
    (if (expense == null) custom[categoryId]?.let(colors::getOrNull) else null) ?: colors[Math.floorMod(colorKey - 1, colors.size.toLong()).toInt()]

@Composable
internal fun LimitRing(chart: ChartData, usage: String, remaining: Long) {
    val colors = sliceColors()
    val custom = com.sobrou.app.ui.LocalCategories.current.mapValues { it.value.colorKey.toIntOrNull() ?: -1 }
    val scheme = MaterialTheme.colorScheme
    val track = scheme.onSurface.copy(alpha = 0.13f)
    val preview = LocalInspectionMode.current
    val reveal = remember(chart.mode) { Animatable(if (preview) 1f else 0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(250)) }
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(172.dp).padding(11.dp)) {
            val stroke = Stroke(width = 20.dp.toPx())
            drawCircle(track, style = stroke)
            var start = 0f
            val edge = 360f * reveal.value
            for (slice in chart.slices) {
                val end = minOf(edge, slice.endUnits * 360f / FULL_RING)
                val sweep = end - start
                if (sweep > 0f) {
                    val gap = if (sweep > 5f && chart.slices.size > 1) 1.4f else 0f
                    drawArc(slice.tint(colors, custom), start - 90f, sweep - gap, false, style = stroke)
                }
                if (end >= edge) break
                start = end
            }
        }
        // A linha abaixo repete o percentual integral para leitores de tela e fontes grandes.
        if (usage.length <= 7 && LocalDensity.current.fontScale <= 1.3f) {
            Text(
                usage,
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleLarge,
                color = if (remaining < 0) scheme.error else scheme.onSurface,
            )
        }
    }
    if (remaining > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(track, CircleShape))
            Text(stringResource(R.string.ring_available), style = MaterialTheme.typography.bodySmall)
        }
    } else if (remaining < 0) {
        Text(stringResource(R.string.ring_excess, format(-remaining)), color = scheme.error)
    }
}

private const val PAGE_SIZE = 5

@Composable
internal fun ChartLegend(chart: ChartData, openCategory: (Long) -> Unit, edit: (ExpenseEntity) -> Unit) {
    val colors = sliceColors()
    val custom = com.sobrou.app.ui.LocalCategories.current.mapValues { it.value.colorKey.toIntOrNull() ?: -1 }
    var page by remember(chart.mode, chart.slices.size) { mutableIntStateOf(0) }
    val first = page * PAGE_SIZE
    val end = minOf(first + PAGE_SIZE, chart.slices.size)
    SobrouCard {
        Text(stringResource(chart.mode.title()), style = MaterialTheme.typography.titleMedium)
        for (index in first until end) {
            val slice = chart.slices[index]
            val entry = slice.expense
            val action = stringResource(if (entry == null) R.string.see_category else R.string.edit_expense)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = action, role = Role.Button) {
                    if (entry == null) openCategory(slice.categoryId) else edit(entry)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(14.dp).background(slice.tint(colors, custom), CircleShape))
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.padding(end = 8.dp)) {
                        Text(categoryName(slice.categoryId))
                        if (entry != null) {
                            Text("#${index + 1} · " + dateLabel(entry.dateEpochDay), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(format(slice.cents), style = MaterialTheme.typography.titleMedium)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
            }
        }
        if (chart.slices.size > PAGE_SIZE) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton({ page-- }, enabled = page > 0) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.legend_previous))
                }
                Text("${first + 1}–$end / ${chart.slices.size}")
                IconButton({ page++ }, enabled = end < chart.slices.size) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.legend_next))
                }
            }
        }
    }
}
