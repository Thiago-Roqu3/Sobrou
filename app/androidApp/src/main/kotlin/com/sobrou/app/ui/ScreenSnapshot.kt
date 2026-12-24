package com.sobrou.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow

// Guarda apenas a última tela em memória. Nunca grava resultados ou buscas no Bundle.
internal class ScreenSnapshot<K, V> {
    private var last: Pair<K, Result<V>>? = null

    @Composable
    fun observe(key: K, source: Flow<Result<V>>): Result<V>? {
        val initial = remember(key) { last?.takeIf { it.first == key }?.second }
        val result by source.collectAsStateWithLifecycle(initial)
        SideEffect {
            result?.let { last = if (it.isSuccess) key to it else null }
        }
        return result
    }
}
