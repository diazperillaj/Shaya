package com.mobile.shaya.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobile.shaya.core.cache.DataState

/**
 * Lista estándar de un módulo (≈ `DataTable` de la web): buscador, deslizar
 * para actualizar, aviso de copia local y estados de carga, error y vacío.
 * El filtrado lo hace el ViewModel; aquí llegan los [items] ya filtrados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <S, T> DataList(
    state: DataState<S>,
    items: List<T>,
    onRefresh: () -> Unit,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    query: String? = null,
    onQueryChange: (String) -> Unit = {},
    searchPlaceholder: String = "Buscar",
    emptyText: String = "No hay registros",
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: LazyListScope.() -> Unit = {},
    itemContent: @Composable (T) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.refreshing && state.data != null,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize().padding(contentPadding),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (query != null) {
                item(key = "search") { SearchField(query, onQueryChange, searchPlaceholder) }
            }
            if (state.data != null && state.notice != null) {
                item(key = "cached") {
                    CachedBanner(state.updatedAt, state.notice, Modifier.padding(horizontal = 0.dp))
                }
            }
            header()
            when {
                state.isLoading -> item(key = "loading") { LoadingState(Modifier.padding(top = 48.dp)) }
                state.isError -> item(key = "error") { ErrorState(state.notice.orEmpty(), onRefresh) }
                items.isEmpty() -> item(key = "empty") { EmptyState(emptyText) }
                else -> items(items, key = key) { itemContent(it) }
            }
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

/** Coincidencia sin tildes ni mayúsculas, para los buscadores. */
fun String?.matches(query: String): Boolean {
    if (query.isBlank()) return true
    return normalize(this.orEmpty()).contains(normalize(query.trim()))
}

private fun normalize(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
