package com.sobrou.app.ui.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.ui.LocalCategories
import com.sobrou.app.ui.QuickActions
import com.sobrou.app.ui.components.CategoryIcon
import com.sobrou.app.ui.home.sliceColors
import com.sobrou.app.util.categoryName
import kotlinx.coroutines.launch

@Composable
internal fun CategorySetting() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.category_create)) }
    if (!open) return
    val model: QuickActions = viewModel()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableLongStateOf(1L) }
    var color by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val names = LocalCategories.current.keys.map { categoryName(it) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.category_create)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { if (it.length <= 32) name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.category_name)) })
                FlowRow {
                    for (id in 1L..8L) {
                        val label = categoryName(id)
                        IconToggleButton(icon == id, { icon = id },
                            modifier = Modifier.semanticsLabel(label)) {
                            Box(if (icon == id) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(8.dp)
                                else Modifier.padding(8.dp)) { CategoryIcon(id) }
                        }
                    }
                }
                FlowRow {
                    sliceColors().forEachIndexed { index, tint ->
                        IconToggleButton(color == index, { color = index }, modifier = Modifier.semanticsLabel("#${index + 1}")) {
                            Box(Modifier.size(34.dp).then(if (color == index) Modifier.border(2.dp,
                                MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier).padding(5.dp).background(tint, CircleShape))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && name.isNotBlank() && names.none { it.equals(name.trim(), true) }, onClick = {
                saving = true
                scope.launch {
                    if (model.create(name.trim(), icon, color)) open = false
                    saving = false
                }
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private fun Modifier.semanticsLabel(label: String) = semantics { contentDescription = label }
