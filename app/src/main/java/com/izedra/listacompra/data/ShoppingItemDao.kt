package com.izedra.listacompra.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {
    /** Pendientes primero; dentro de cada grupo, los más recientes arriba. */
    @Query("SELECT * FROM shopping_items ORDER BY purchased ASC, created_at DESC, id DESC")
    fun observeAll(): Flow<List<ShoppingItem>>

    @Insert
    suspend fun insert(item: ShoppingItem): Long

    @Update
    suspend fun update(item: ShoppingItem)

    @Delete
    suspend fun delete(item: ShoppingItem)

    @Query("DELETE FROM shopping_items WHERE purchased = 1")
    suspend fun deletePurchased()
}
