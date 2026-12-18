package com.izedra.listacompra.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {
    /** Pendientes primero; dentro de cada grupo, los más recientes arriba. */
    @Query("SELECT * FROM shopping_items WHERE deleted = 0 ORDER BY purchased ASC, created_at DESC, id DESC")
    fun observeAll(): Flow<List<ShoppingItem>>

    @Upsert
    suspend fun upsert(item: ShoppingItem)

    @Upsert
    suspend fun upsertAll(items: List<ShoppingItem>)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shopping_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM shopping_items WHERE purchased = 1")
    suspend fun deletePurchased()

    @Query("UPDATE shopping_items SET deleted = 1, dirty = 1, updated_at = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    @Query("UPDATE shopping_items SET deleted = 1, dirty = 1, updated_at = :now WHERE purchased = 1 AND deleted = 0")
    suspend fun markPurchasedDeleted(now: Long)

    // --- Sincronización ---

    @Query("SELECT * FROM shopping_items")
    suspend fun getAll(): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE dirty = 1")
    suspend fun getDirty(): List<ShoppingItem>

    /** Quita la marca solo si el artículo no ha vuelto a cambiar desde que se subió. */
    @Query("UPDATE shopping_items SET dirty = 0 WHERE id = :id AND updated_at = :updatedAt")
    suspend fun clearDirty(id: String, updatedAt: Long)

    /** Borra un artículo marcado como borrado, si no ha vuelto a cambiar desde que se subió. */
    @Query("DELETE FROM shopping_items WHERE id = :id AND updated_at = :updatedAt AND deleted = 1")
    suspend fun purgeDeleted(id: String, updatedAt: Long)

    @Query("DELETE FROM shopping_items WHERE deleted = 1")
    suspend fun purgeAllDeleted()

    @Query("UPDATE shopping_items SET dirty = 1")
    suspend fun markAllDirty()

    @Query("DELETE FROM shopping_items")
    suspend fun deleteAll()

    /** Aplica el estado del servidor sin pisar los cambios locales pendientes de subir. */
    @Transaction
    suspend fun applyRemote(remote: List<ShoppingItem>) {
        val result = mergeRemote(getAll(), remote)
        if (result.deletes.isNotEmpty()) deleteByIds(result.deletes)
        if (result.upserts.isNotEmpty()) upsertAll(result.upserts)
    }

    /** Sustituye todo el contenido local por el del servidor. */
    @Transaction
    suspend fun replaceAll(remote: List<ShoppingItem>) {
        deleteAll()
        upsertAll(remote)
    }
}
