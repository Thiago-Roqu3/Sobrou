package com.sobrou.app.ui

import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.withTransaction
import com.sobrou.app.R
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.*
import com.sobrou.app.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal val LocalCategories = compositionLocalOf { emptyMap<Long, CategoryEntity>() }
internal val LocalFavorites = compositionLocalOf { emptyList<ExpenseEntity>() }
internal val LocalToggle = staticCompositionLocalOf<(Long) -> Unit> { {} }
internal val LocalDuplicate = staticCompositionLocalOf<(ExpenseEntity) -> Unit> { {} }

@OptIn(ExperimentalCoroutinesApi::class)
internal class QuickActions(application: Application) : AndroidViewModel(application) {
    private val app = application as SobrouApplication
    private val dao = app.database.dao()
    private fun report() = Toast.makeText(app, R.string.save_failed, Toast.LENGTH_SHORT).show()
    val categories = dao.categories().map { rows -> rows.associateBy { it.id } }
        .catch { report() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val favorites = app.preferences.favorites.distinctUntilChanged().flatMapLatest { ids ->
        if (ids.isEmpty()) flowOf(emptyList<ExpenseEntity>())
        else combine(ids.chunked(500).map(dao::favorites)) { groups -> groups.flatMap { it }.sortedByDescending { it.id } }
    }.catch { report() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggle(id: Long) {
        viewModelScope.launch {
            try {
                app.preferences.toggleFavorite(id)
            } catch (_: java.io.IOException) {
                report()
            }
        }
    }

    suspend fun create(name: String, icon: Long, color: Int): Boolean =
        try {
            app.database.withTransaction {
                val rows = dao.categories().first()
                require(name.isNotBlank() && name.length <= 32 && icon in 1L..8L && color in 0..7)
                require(rows.none { it.name.equals(name, true) })
                val id = (rows.maxOfOrNull { it.id } ?: 8L) + 1
                dao.insertCategory(CategoryEntity(id, name, icon.toString(), color.toString(), id.toInt()))
            }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            report()
            false
        }
}

@Composable
internal fun QuickProvider(content: @Composable () -> Unit) {
    val actions: QuickActions = viewModel()
    val rows by actions.categories.collectAsStateWithLifecycle()
    val favorites by actions.favorites.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalCategories provides rows, LocalFavorites provides favorites,
        LocalToggle provides actions::toggle, content = content)
}

@Composable
internal fun FavoriteRow() {
    val favorites = LocalFavorites.current
    if (favorites.isEmpty() || LocalPrivacy.current.hidden) return
    val duplicate = LocalDuplicate.current
    Text(stringResource(R.string.fav_today), style = MaterialTheme.typography.titleMedium)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(favorites, key = { it.id }) { item ->
            OutlinedButton(onClick = { duplicate(item) }) {
                val label = item.note?.takeIf { it.isNotBlank() }?.take(24) ?: categoryName(item.categoryId)
                Text("+ $label · " + format(item.amountCents))
            }
        }
    }
}
