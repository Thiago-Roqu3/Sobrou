package com.sobrou.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.rememberTextMeasurer
import com.sobrou.app.R
import com.sobrou.app.navigation.Destination

@Composable
internal fun SobrouBottomBar(
    current: Destination,
    select: (Destination) -> Unit,
    add: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val available = with(LocalDensity.current) { (((maxWidth - 56.dp) / 4) - 8.dp).roundToPx() }
        val titles = Destination.entries.map { stringResource(it.title) }
        val style = MaterialTheme.typography.labelMedium
        val showLabels = titles.all { measurer.measure(it, style.copy(fontWeight = FontWeight.Bold), maxLines = 1).size.width <= available }
        NavigationBar(containerColor = colors.surfaceContainerLow) {
            Destination.entries.forEach { page ->
                if (page == Destination.Summary) {
                    FloatingActionButton(
                        onClick = add,
                        shape = CircleShape,
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.Default.Add, stringResource(R.string.add_expense), Modifier.size(30.dp))
                    }
                }
                val title = titles[page.ordinal]
                val active = current == page
                val scale = animateFloatAsState(if (active) 1.1f else 1f, tween(220), label = "Tab")
                NavigationBarItem(
                    selected = active,
                    onClick = { select(page) },
                    modifier =
                        Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { if (!showLabels) contentDescription = title },
                    colors =
                        NavigationBarItemDefaults.colors(
                            indicatorColor = colors.primaryContainer,
                            selectedIconColor = colors.onPrimaryContainer,
                            selectedTextColor = colors.onSurface,
                        ),
                    label =
                        if (showLabels) {
                            { Text(title, style = style, fontWeight = if (active) FontWeight.Bold else style.fontWeight, maxLines = 1) }
                        } else {
                            null
                        },
                    icon = {
                        Box(
                            Modifier.graphicsLayer {
                                scaleX = scale.value
                                scaleY = scale.value
                            },
                        ) {
                            when (page) {
                                Destination.Home -> Icon(Icons.Default.Home, null)
                                Destination.Expenses -> Icon(Icons.AutoMirrored.Filled.List, null)
                                Destination.Settings -> Icon(Icons.Default.Settings, null)
                                Destination.Summary -> {
                                    val tint = LocalContentColor.current
                                    Canvas(Modifier.size(24.dp)) {
                                        listOf(11, 5, 8).forEachIndexed { i, top ->
                                            val x = (6 + (i * 6)).dp.toPx()
                                            drawLine(
                                                tint,
                                                Offset(x, top.dp.toPx()),
                                                Offset(x, 19.dp.toPx()),
                                                3.dp.toPx(),
                                                StrokeCap.Round,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}
