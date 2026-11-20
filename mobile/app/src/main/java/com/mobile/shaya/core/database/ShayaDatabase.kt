package com.mobile.shaya.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Última respuesta de una consulta GET, guardada como JSON.
 *
 * Una sola tabla genérica para todos los módulos: cada pantalla puede
 * mostrarse sin conexión con su última copia, sin una entidad por módulo.
 */
@Entity(tableName = "cache")
data class CacheEntry(
    @PrimaryKey val key: String,
    val json: String,
    val updatedAt: Long,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE `key` = :key")
    fun observe(key: String): Flow<CacheEntry?>

    @Upsert
    suspend fun upsert(entry: CacheEntry)

    @Query("DELETE FROM cache")
    suspend fun clear()
}

/**
 * Operación de escritura pendiente de enviar al servidor (cola sin conexión).
 *
 * `id` es también la `Idempotency-Key`: si la respuesta se pierde y el envío
 * se repite, el backend devuelve la respuesta original sin duplicar nada.
 */
@Entity(tableName = "outbox")
data class OutboxEntry(
    @PrimaryKey val id: String,
    /** Usuario que la registró: solo se envía con su propia sesión */
    val userId: Int,
    /** Módulo que la creó (p. ej. `fairs`), para refrescar su caché al enviarse */
    val feature: String,
    /** Resumen legible para la lista de pendientes */
    val label: String,
    val method: String,
    /** Ruta relativa a la URL base, p. ej. `fairs/3/sales/create` */
    val path: String,
    val body: String?,
    val state: String,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAll(userId: Int): Flow<List<OutboxEntry>>

    @Query("SELECT * FROM outbox WHERE userId = :userId AND feature = :feature AND state != 'DONE' ORDER BY createdAt DESC")
    fun observeUnsent(userId: Int, feature: String): Flow<List<OutboxEntry>>

    @Query("SELECT COUNT(*) FROM outbox WHERE userId = :userId AND state IN ('PENDING', 'SENDING')")
    fun observePendingCount(userId: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox WHERE userId = :userId AND state = 'FAILED'")
    fun observeFailedCount(userId: Int): Flow<Int>

    @Query("SELECT * FROM outbox WHERE userId = :userId AND state = 'PENDING' ORDER BY createdAt ASC LIMIT 1")
    suspend fun nextPending(userId: Int): OutboxEntry?

    @Query("SELECT * FROM outbox WHERE id = :id")
    suspend fun get(id: String): OutboxEntry?

    @Upsert
    suspend fun upsert(entry: OutboxEntry)

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM outbox WHERE userId = :userId AND state = 'DONE'")
    suspend fun clearDone(userId: Int)

    /** Un envío interrumpido (app cerrada a mitad) vuelve a la cola */
    @Query("UPDATE outbox SET state = 'PENDING' WHERE state = 'SENDING'")
    suspend fun resetInterrupted()
}

@Database(entities = [CacheEntry::class, OutboxEntry::class], version = 1, exportSchema = true)
abstract class ShayaDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        fun build(context: Context): ShayaDatabase =
            Room.databaseBuilder(context, ShayaDatabase::class.java, "shaya.db").build()
    }
}
