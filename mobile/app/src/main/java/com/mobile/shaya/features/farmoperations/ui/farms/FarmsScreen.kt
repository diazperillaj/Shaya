package com.mobile.shaya.features.farmoperations.ui.farms

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.FarmDto
import kotlinx.coroutines.flow.StateFlow

class FarmsViewModel(repository: FarmRepository) : ViewModel() {
    private val loader = Loader(viewModelScope, repository.farms)
    val state: StateFlow<DataState<List<FarmDto>>> = loader.state
    fun refresh() = loader.refresh()
}

/** ≈ `FarmsPage.tsx`: el caficultor ve solo sus fincas (lo filtra el backend). */
@Composable
fun FarmsScreen(isAdmin: Boolean, onOpen: (Int) -> Unit) {
    val vm = appViewModel { FarmsViewModel(it.farmRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    var query by rememberSaveable { mutableStateOf("") }
    val farms = state.data.orEmpty().filter { f ->
        f.name.matches(query) || f.village.matches(query) || f.municipality.matches(query) || f.farmer.fullName.matches(query)
    }

    ShayaScreen(
        title = if (isAdmin) "Cultivo" else "Mis fincas",
        subtitle = state.data?.let { "${it.size} ${if (it.size == 1) "finca registrada" else "fincas registradas"}" },
    ) { padding ->
        DataList(
            state = state,
            items = farms,
            onRefresh = vm::refresh,
            key = { it.id },
            query = query,
            onQueryChange = { query = it },
            searchPlaceholder = "Buscar finca, vereda o municipio",
            emptyText = "Aún no hay fincas registradas",
            contentPadding = padding,
        ) { farm ->
            ListCard(
                title = farm.name,
                subtitle = "${farm.village}, ${farm.municipality}",
                lines = listOfNotNull(
                    farm.farmer.fullName.takeIf { isAdmin }?.let { "Caficultor: $it" },
                    listOfNotNull(
                        farm.altitude?.let { "${Format.number(it, 0)} m s.n.m." },
                        farm.totalArea?.let { "${Format.number(it, 2)} ha" },
                    ).joinToString(" · ").ifBlank { null },
                ),
                onClick = { onOpen(farm.id) },
            ) {
                StatusChip(
                    "${farm.activePlots} ${if (farm.activePlots == 1) "lote activo" else "lotes activos"}",
                    if (farm.activePlots > 0) Tone.Success else Tone.Neutral,
                )
                if (!farm.active) StatusChip("Inactiva", Tone.Neutral)
            }
        }
    }
}
