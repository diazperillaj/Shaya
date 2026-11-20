package com.mobile.shaya

import android.app.Application
import com.mobile.shaya.core.di.AppContainer

class ShayaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Lo que haya quedado en cola de una ejecución anterior se envía al haber red
        container.outbox.syncNow()
    }
}
