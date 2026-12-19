package com.izedra.listacompra.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {
    /** Pendientes primero; dentro de cada grupo, los más recientes arriba. */
    @Query(
        "SELECT * FROM shopping_items WHERE list_id = :listId AND deleted = 0 " +
            "ORDER BY purchased ASC, created_at DESC, id DESC"
    )
    fun observeAll(listId: String): Flow<List<ShoppingItem>>

    @Upsert
    suspend fun upsert(item: ShoppingItem)

    @Upsert
    suspend fun upsertAll(items: List<ShoppingItem>)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shopping_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM shopping_items WHERE list_id = :listId AND purchased = 1")
    suspend fun deletePurchased(listId: String)

    @Query("UPDATE shopping_items SET deleted = 1, dirty = 1, updated_at = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    @Query(
        "UPDATE shopping_items SET deleted = 1, dirty = 1, updated_at = :now " +
            "WHERE list_id = :listId AND purchased = 1 AND deleted = 0"
    )
    suspend fun markPurchasedDeleted(listId: String, now: Long)

    // --- Sincronización ---

    @Query("SELECT * FROM shopping_items WHERE list_id = :listId")
    suspend fun getAll(listId: String): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE list_id = :listId AND dirty = 1")
    suspend fun getDirty(listId: String): List<ShoppingItem>

    /** Quita la marca solo si el artículo no ha vuelto a cambiar desde que se subió. */
    @Query("UPDATE shopping_items SET dirty = 0 WHERE id = :id AND updated_at = :updatedAt")
    suspend fun clearDirty(id: String, updatedAt: Long)

    /** Borra un artículo marcado como borrado, si no ha vuelto a cambiar desde que se subió. */
    @Query("DELETE FROM shopping_items WHERE id = :id AND updated_at = :updatedAt AND deleted = 1")
    suspend fun purgeDeleted(id: String, updatedAt: Long)

    @Query("DELETE FROM shopping_items WHERE list_id = :listId AND deleted = 1")
    suspend fun purgeAllDeleted(listId: String)

    @Query("UPDATE shopping_items SET dirty = 1 WHERE list_id = :listId")
    suspend fun markAllDirty(listId: String)

    /** Aplica el estado del servidor a una lista sin pisar los cambios locales pendientes de subir. */
    @Transaction
    suspend fun applyRemote(listId: String, remote: List<ShoppingItem>) {
        val result = mergeRemote(getAll(listId), remote.map { it.copy(listId = listId) })
        if (result.deletes.isNotEmpty()) deleteByIds(result.deletes)
        if (result.upserts.isNotEmpty()) upsertAll(result.upserts)
    }
}
