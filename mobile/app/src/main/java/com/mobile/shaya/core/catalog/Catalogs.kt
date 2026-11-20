package com.mobile.shaya.core.catalog

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import retrofit2.http.GET

/*
 * Catálogos que varios módulos usan en sus selectores (caficultor, producto,
 * lote…). Viven en el núcleo para que ningún módulo dependa de otro, igual
 * que los esquemas "Basic" del backend. Quedan en caché: los formularios sin
 * conexión pueden elegir de la última copia.
 */

@Serializable
data class NamedPerson(@SerialName("full_name") val fullName: String)

@Serializable
data class FarmerOption(
    val id: Int,
    @SerialName("farm_name") val farmName: String? = null,
    val person: NamedPerson,
) {
    val label: String get() = person.fullName + (farmName?.let { " · $it" } ?: "")
}

@Serializable
data class ProductOption(
    val id: Int,
    val name: String,
    val type: String,
    val quantity: Int = 0,
    @SerialName("generates_inventory") val generatesInventory: Boolean? = true,
)

@Serializable
data class CustomerOption(val id: Int, val person: NamedPerson) {
    val label: String get() = person.fullName
}

@Serializable
data class NamedOption(val id: Int, val name: String)

/** Producto disponible dentro de un lote de café tostado (`/maquilado/get`) */
@Serializable
data class LotProduct(
    @SerialName("detail_id") val detailId: Int,
    @SerialName("product_id") val productId: Int,
    val name: String,
    val quantity: Int,
    @SerialName("remaining_quantity") val remainingQuantity: Int,
)

/** Lote de café tostado (maquilado) con sus productos */
@Serializable
data class RoastedLot(
    val id: Int,
    @SerialName("process_id") val processId: Int,
    val variety: String? = null,
    val products: List<LotProduct> = emptyList(),
)

/** Una presentación de un lote, como opción de selector: «Lote #5 · 250g Molido (20)» */
data class LotProductOption(val lot: RoastedLot, val product: LotProduct) {
    val label: String
        get() = "Lote #${lot.id}${lot.variety?.let { " $it" }.orEmpty()} · ${product.name} (${product.remainingQuantity})"
}

fun List<RoastedLot>.availableProducts(): List<LotProductOption> =
    flatMap { lot -> lot.products.filter { it.remainingQuantity > 0 }.map { LotProductOption(lot, it) } }

/** Lote de pergamino con saldo, para elegir en un proceso */
@Serializable
data class ParchmentOption(
    val id: Int,
    val variety: String? = null,
    @SerialName("remaining_quantity") val remainingQuantity: Money,
    @SerialName("purchase_date") val purchaseDate: String,
    val farmer: FarmerOption? = null,
) {
    val label: String
        get() = "Lote #$id · ${variety ?: "Sin variedad"} · ${farmer?.person?.fullName ?: "Sin caficultor"} (${remainingQuantity.stripTrailingZeros().toPlainString()} kg)"
}

/** Usuario del personal, para asignar el vendedor de una venta */
@Serializable
data class UserOption(val id: Int, val username: String, val role: String? = null, val person: NamedPerson) {
    val label: String get() = "${person.fullName} (@$username)"
}

interface CatalogApi {
    @GET("users/get") suspend fun users(): List<UserOption>
    @GET("farmers/get") suspend fun farmers(): List<FarmerOption>
    @GET("products/get") suspend fun products(): List<ProductOption>
    @GET("customers/get") suspend fun customers(): List<CustomerOption>
    @GET("payment-methods/get") suspend fun paymentMethods(): List<NamedOption>
    @GET("expense-categories/get") suspend fun expenseCategories(): List<NamedOption>
    @GET("maquilado/get") suspend fun roastedLots(): List<RoastedLot>
    @GET("inventory/get") suspend fun parchments(): List<ParchmentOption>
}

class CatalogRepository(api: CatalogApi, cache: ResponseCache) {
    val users: CachedQuery<List<UserOption>> =
        cache.query("catalog/users", ListSerializer(UserOption.serializer())) { api.users() }
    val farmers: CachedQuery<List<FarmerOption>> =
        cache.query("catalog/farmers", ListSerializer(FarmerOption.serializer())) { api.farmers() }
    val products: CachedQuery<List<ProductOption>> =
        cache.query("catalog/products", ListSerializer(ProductOption.serializer())) { api.products() }
    val customers: CachedQuery<List<CustomerOption>> =
        cache.query("catalog/customers", ListSerializer(CustomerOption.serializer())) { api.customers() }
    val paymentMethods: CachedQuery<List<NamedOption>> =
        cache.query("catalog/payment-methods", ListSerializer(NamedOption.serializer())) { api.paymentMethods() }
    val expenseCategories: CachedQuery<List<NamedOption>> =
        cache.query("catalog/expense-categories", ListSerializer(NamedOption.serializer())) { api.expenseCategories() }
    val roastedLots: CachedQuery<List<RoastedLot>> =
        cache.query("catalog/roasted-lots", ListSerializer(RoastedLot.serializer())) { api.roastedLots() }
    val parchments: CachedQuery<List<ParchmentOption>> =
        cache.query("catalog/parchments", ListSerializer(ParchmentOption.serializer())) { api.parchments() }
}
