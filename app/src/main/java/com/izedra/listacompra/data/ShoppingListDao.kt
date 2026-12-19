package com.izedra.listacompra.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Número de artículos por comprar de una lista, para su pestaña. */
data class PendingCount(
    @ColumnInfo(name = "list_id") val listId: String,
    val count: Int,
)

@Dao
interface ShoppingListDao {
    @Query("SELECT * FROM lists ORDER BY position ASC, id ASC")
    fun observeAll(): Flow<List<ShoppingList>>

    @Query("SELECT * FROM lists ORDER BY position ASC, id ASC")
    suspend fun getAll(): List<ShoppingList>

    @Query("SELECT * FROM lists WHERE id = :id")
    suspend fun get(id: String): ShoppingList?

    @Query("SELECT * FROM lists WHERE code = :code LIMIT 1")
    suspend fun findByCode(code: String): ShoppingList?

    @Query("SELECT * FROM lists WHERE code IS NOT NULL")
    suspend fun getShared(): List<ShoppingList>

    @Query("SELECT COUNT(*) FROM lists WHERE owned = 1")
    suspend fun countOwned(): Int

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM lists")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(list: ShoppingList)

    @Update
    suspend fun update(list: ShoppingList)

    @Query("UPDATE lists SET code = :code WHERE id = :id")
    suspend fun setCode(id: String, code: String?)

    @Query("DELETE FROM lists WHERE id = :id")
    suspend fun deleteList(id: String)

    @Query("DELETE FROM shopping_items WHERE list_id = :id")
    suspend fun deleteItemsOf(id: String)

    /** Borra la lista y sus artículos. */
    @Transaction
    suspend fun delete(id: String) {
        deleteItemsOf(id)
        deleteList(id)
    }

    @Query(
        "SELECT list_id, COUNT(*) AS count FROM shopping_items " +
            "WHERE deleted = 0 AND purchased = 0 GROUP BY list_id"
    )
    fun observePendingCounts(): Flow<List<PendingCount>>
}
