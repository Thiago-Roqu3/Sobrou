package com.sobrou.app.ui.editor

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.local.CategoryEntity
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.theme.SobrouTheme

@Preview(widthDp = 360, heightDp = 680)
@Preview(widthDp = 360, heightDp = 680, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExpensePreview() {
    val names = listOf("Alimentação", "Mercado", "Transporte", "Lazer", "Saúde", "Contas", "Compras", "Outros")
    SobrouTheme {
        Surface(Modifier.safeDrawingPadding()) {
            ExpenseForm(
                names.mapIndexed { i, name ->
                    CategoryEntity(i + 1L, name, "", "", i)
                },
                SaveState.Idle,
            ) { _, _, _, _ -> }
        }
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun EditPreview() {
    SobrouTheme {
        Surface(Modifier.safeDrawingPadding()) {
            ExpenseForm(
                listOf(CategoryEntity(1, "Alimentação", "restaurant", "orange", 1)),
                SaveState.Idle,
                original = ExpenseEntity(2590, 1, 20000, "Almoço", id = 1),
            ) { _, _, _, _ -> }
        }
    }
}
