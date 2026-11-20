package com.mobile.shaya.core.di

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mobile.shaya.ShayaApp

/** Contenedor de dependencias desde una pantalla. */
@Composable
fun appContainer(): AppContainer =
    (LocalContext.current.applicationContext as ShayaApp).container

/**
 * ViewModel construido con el contenedor:
 * `val vm = appViewModel { CustomersViewModel(it.customersRepository) }`.
 * `key` distingue instancias de la misma clase (p. ej. el detalle de cada feria).
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
