package com.sobrou.app.ui.theme

import com.sobrou.app.R
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.data.preferences.Palette

internal fun Palette.title() = when (this) {
    Palette.GREEN -> R.string.palette_green
    Palette.BLUE -> R.string.palette_blue
    Palette.VIOLET -> R.string.palette_violet
    Palette.CLAY -> R.string.palette_clay
}

internal fun LimitView.title() = when (this) {
    LimitView.BAR -> R.string.chart_bar
    LimitView.CATEGORY -> R.string.chart_categories
    LimitView.EXPENSE -> R.string.chart_expenses
}
