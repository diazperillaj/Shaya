package com.mobile.shaya.core.crud

import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.network.apiCall
import com.mobile.shaya.core.network.map

/** Escritura que solo importa si salió bien (la lista se vuelve a pedir después). */
suspend fun <T> write(block: suspend () -> T): ApiResult<Unit> = apiCall { block() }.map { }
