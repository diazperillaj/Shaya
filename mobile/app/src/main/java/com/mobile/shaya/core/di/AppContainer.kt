package com.mobile.shaya.core.di

import android.content.Context
import com.mobile.shaya.BuildConfig
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.catalog.CatalogApi
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.features.assistant.data.AssistantRepository
import com.mobile.shaya.features.assistant.data.ChatApi
import com.mobile.shaya.features.assistant.data.ChatStream
import com.mobile.shaya.features.farmoperations.data.FarmApi
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.dashboard.data.DashboardApi
import com.mobile.shaya.features.dashboard.data.DashboardRepository
import com.mobile.shaya.features.fairs.data.FairsApi
import com.mobile.shaya.features.fairs.data.FairsRepository
import com.mobile.shaya.features.expenses.data.ExpensesApi
import com.mobile.shaya.features.expenses.data.ExpensesRepository
import com.mobile.shaya.features.sales.data.SalesApi
import com.mobile.shaya.features.sales.data.SalesRepository
import com.mobile.shaya.features.inventory.data.InventoryApi
import com.mobile.shaya.features.inventory.data.InventoryRepository
import com.mobile.shaya.features.processes.data.ProcessesApi
import com.mobile.shaya.features.processes.data.ProcessesRepository
import com.mobile.shaya.features.roastedcoffee.data.RoastedCoffeeApi
import com.mobile.shaya.features.roastedcoffee.data.RoastedCoffeeRepository
import com.mobile.shaya.features.roastedmovements.data.MovementsApi
import com.mobile.shaya.features.roastedmovements.data.MovementsRepository
import com.mobile.shaya.core.database.ShayaDatabase
import com.mobile.shaya.core.network.AuthInterceptor
import com.mobile.shaya.core.network.NetworkFactory
import com.mobile.shaya.core.network.ShayaJson
import com.mobile.shaya.core.session.SessionManager
import com.mobile.shaya.core.session.SessionStore
import com.mobile.shaya.core.sync.ConnectivityObserver
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEngine
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.core.sync.SyncScheduler
import com.mobile.shaya.features.auth.data.AuthApi
import com.mobile.shaya.features.auth.data.AuthRepository
import com.mobile.shaya.features.customers.data.CustomersApi
import com.mobile.shaya.features.customers.data.CustomersRepository
import com.mobile.shaya.features.farmers.data.FarmersApi
import com.mobile.shaya.features.farmers.data.FarmersRepository
import com.mobile.shaya.features.products.data.ProductsApi
import com.mobile.shaya.features.products.data.ProductsRepository
import com.mobile.shaya.features.users.data.UsersApi
import com.mobile.shaya.features.users.data.UsersRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import retrofit2.Retrofit

/**
 * Inyección de dependencias manual: una sola instancia de cada servicio para
 * toda la app. Cada módulo agrega aquí su repositorio (perezoso).
 */
class AppContainer(context: Context) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val json = ShayaJson

    // Sesión
    val sessionManager = SessionManager(SessionStore(context), appScope)

    // Red
    val okHttp = NetworkFactory.okHttp(
        AuthInterceptor(
            tokenProvider = sessionManager::currentToken,
            onUnauthorized = sessionManager::expire,
        )
    )
    val retrofit: Retrofit = NetworkFactory.retrofit(okHttp, json)
    inline fun <reified T> api(): T = retrofit.create(T::class.java)

    // Persistencia local y sincronización
    private val database = ShayaDatabase.build(context)
    val cache = ResponseCache(database.cacheDao(), json)
    val connectivity = ConnectivityObserver(context, appScope)
    val syncEvents = SyncEvents()
    private val syncScheduler = SyncScheduler(context)
    val outbox = OutboxRepository(database.outboxDao(), sessionManager, json, syncScheduler)
    val syncEngine = SyncEngine(
        dao = database.outboxDao(),
        client = okHttp,
        baseUrl = BuildConfig.API_BASE_URL,
        currentUserId = { sessionManager.current?.userId },
        onUnauthorized = sessionManager::expire,
        events = syncEvents,
    )

    // Módulos
    val authRepository by lazy { AuthRepository(api<AuthApi>(), sessionManager, cache, outbox) }
    val customersRepository by lazy { CustomersRepository(api<CustomersApi>(), cache) }
    val farmersRepository by lazy { FarmersRepository(api<FarmersApi>(), cache) }
    val productsRepository by lazy { ProductsRepository(api<ProductsApi>(), cache) }
    val usersRepository by lazy { UsersRepository(api<UsersApi>(), cache) }
    val catalog by lazy { CatalogRepository(api<CatalogApi>(), cache) }
    val inventoryRepository by lazy { InventoryRepository(api<InventoryApi>(), cache, catalog, outbox) }
    val roastedCoffeeRepository by lazy { RoastedCoffeeRepository(api<RoastedCoffeeApi>(), cache) }
    val movementsRepository by lazy { MovementsRepository(api<MovementsApi>(), cache, outbox) }
    val processesRepository by lazy { ProcessesRepository(api<ProcessesApi>(), cache) }
    val expensesRepository by lazy { ExpensesRepository(api<ExpensesApi>(), cache, catalog, outbox) }
    val salesRepository by lazy { SalesRepository(api<SalesApi>(), cache) }
    val dashboardRepository by lazy { DashboardRepository(api<DashboardApi>(), cache) }
    val farmRepository by lazy { FarmRepository(api<FarmApi>(), cache, outbox) }
    val assistantRepository by lazy {
        val chatRetrofit = NetworkFactory.retrofit(okHttp, json, NetworkFactory.chatBaseUrl())
        AssistantRepository(chatRetrofit.create(ChatApi::class.java), ChatStream(okHttp, json, NetworkFactory.chatBaseUrl()), cache)
    }
    val fairsRepository by lazy { FairsRepository(api<FairsApi>(), cache, outbox) }
}
