package com.sobrou.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Contornos originais em uma grade de 24 unidades, na ordem dos IDs fixos do banco.
private val outlines =
    mapOf(
        1L to "M4 3V8Q4 11 7 11Q10 11 10 8V3 M7 3V21 M19 21V3Q14 5 14 13H19",
        2L to "M2 4H5L8 16H19L22 7H6 M9 20H10 M17 20H18 M10 11H17",
        3L to "M5 18V6Q5 3 9 3H15Q19 3 19 6V18Z M5 7H19 M5 13H19 M8 15.5H9 M15 15.5H16 M7 18V21 M17 18V21",
        4L to "M9 6H15Q19 5 20 10L22 17Q21 21 17 17L15 15H9L7 17Q3 21 2 17L4 10Q5 5 9 6Z M6 11H10 M8 9V13 M15 12H15.3 M17 10H17.3",
        5L to "M12 21C-6 9 6 -2 12 7C18 -2 30 9 12 21Z M9 12H15 M12 9V15",
        6L to "M5 3H19V21L15.5 19L12 21L8.5 19L5 21Z M9 8H15 M9 12H15 M9 16H12",
        7L to "M5 8H19L21 21H3Z M9 10V6A3 3 0 0 1 15 6V10",
    )

@Composable
fun CategoryIcon(id: Long) {
    val custom = com.sobrou.app.ui.LocalCategories.current[id]
    val icon = custom?.iconKey?.toLongOrNull() ?: id
    val color = custom?.colorKey?.toIntOrNull()?.let { com.sobrou.app.ui.home.sliceColors().getOrNull(it) }
        ?: MaterialTheme.colorScheme.onPrimaryContainer
    val path =
        remember(icon) {
            PathParser().parsePathString(outlines[icon] ?: "M5 12H6 M11.5 12H12.5 M18 12H19").toPath()
        }
    Canvas(Modifier.size(20.dp)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun CategoryLabel(
    id: Long,
    name: String,
) {
    Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryIcon(id)
        Text(name, style = MaterialTheme.typography.titleMedium)
    }
}
