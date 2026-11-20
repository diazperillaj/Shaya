package com.mobile.shaya.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mobile.shaya.ShayaApp
import java.util.concurrent.TimeUnit

/** Programa el envío de la cola: WorkManager lo corre apenas haya red, aunque la app esté cerrada. */
class SyncScheduler(private val context: Context) {
    /**
     * Un registro nuevo o «Sincronizar ahora» reemplaza el trabajo que espera
     * su reintento (con APPEND quedaría detrás del backoff, hasta minutos). Si
     * se corta un envío a mitad, [SyncEngine.run] lo devuelve a PENDING y la
     * `Idempotency-Key` evita el duplicado al reenviarlo.
     */
    fun schedule() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val WORK_NAME = "outbox-sync"
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = (applicationContext as ShayaApp).container.syncEngine
        return when (engine.run()) {
            SyncEngine.Outcome.RETRY_LATER -> Result.retry()
            SyncEngine.Outcome.DONE, SyncEngine.Outcome.STOPPED -> Result.success()
        }
    }
}
