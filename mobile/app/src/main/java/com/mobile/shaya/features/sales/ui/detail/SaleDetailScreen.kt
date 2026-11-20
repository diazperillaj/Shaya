package com.mobile.shaya.features.sales.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.sales.domain.SaleStatus

@Composable
fun SaleDetailScreen(id: Int, isAdmin: Boolean, onEdit: (Int) -> Unit, onDeleted: () -> Unit) {
    val vm = appViewModel(key = "sale-$id") { SaleDetailViewModel(it.salesRepository, it.catalog, id) }
    val state by vm.state.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }
    val sale = state.sale

    ShayaScreen(
        title = "Venta #$id",
        subtitle = sale?.let { Format.date(it.saleDate) },
        isRoot = false,
        actions = {
            if (isAdmin && sale != null && online) {
                IconButton(onClick = { onEdit(id) }) { Icon(Icons.Default.Edit, contentDescription = "Editar") }
                IconButton(onClick = { vm.askDelete(true) }) { Icon(Icons.Default.Delete, contentDescription = "Anular") }
            }
        },
    ) { padding ->
        if (sale == null) {
            if (state.data.isLoading) LoadingState(Modifier.padding(padding))
            else MessageState("No se encontró la venta", Modifier.padding(padding))
            return@ShayaScreen
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CachedBanner(state.data.updatedAt, state.data.notice)
            state.error?.let { Notice(it, Tone.Danger) }
            StatusChip(SaleStatus.label(sale.status), if (sale.status == SaleStatus.COMPLETED) Tone.Success else Tone.Warning)

            SectionTitle("Datos de la venta")
            SurfaceCard {
                InfoRow("Cliente", sale.customer?.person?.fullName ?: "—")
                InfoRow("Ciudad", sale.customer?.city ?: "—")
                InfoRow("Tipo", sale.customer?.customerType ?: "—")
                InfoRow("Vendedor", sale.user?.person?.fullName ?: "—")
                InfoRow("Método de pago", sale.paymentMethod?.name ?: "—")
                InfoRow("Fecha", Format.date(sale.saleDate))
                sale.observations?.takeIf { it.isNotBlank() }?.let { InfoRow("Observaciones", it) }
            }

            SectionTitle("Productos")
            sale.details.forEach { d ->
                SurfaceCard {
                    InfoRow(d.productName, "${d.quantity} × ${Format.cop(d.unitValue)}", emphasize = true)
                    d.lotId?.let { InfoRow("Lote", "#$it") }
                    InfoRow("Subtotal", Format.cop(d.subtotal))
                    InfoRow("IVA (${Format.number(d.ivaPercentage, 2)} %)", Format.cop(d.iva))
                    InfoRow("Total", Format.cop(d.total))
                }
            }

            SectionTitle("Resumen financiero")
            SurfaceCard {
                InfoRow("Subtotal", Format.cop(sale.subtotal))
                InfoRow("IVA", Format.cop(sale.iva))
                InfoRow("Total", Format.cop(sale.total), emphasize = true)
            }
        }
    }

    if (state.confirmDelete) {
        ConfirmDialog(
            title = "Anular venta",
            text = "Se eliminará la venta y sus bolsas volverán al inventario de cada lote. No se puede deshacer.",
            confirmLabel = "Anular",
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
        )
    }
}
