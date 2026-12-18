package com.izedra.listacompra.data

import kotlinx.coroutines.flow.Flow

interface ShoppingRepository {
    val items: Flow<List<ShoppingItem>>
    suspend fun add(item: ShoppingItem): Long
    suspend fun update(item: ShoppingItem)
    suspend fun delete(item: ShoppingItem)
    suspend fun deletePurchased()
}

class RoomShoppingRepository(private val dao: ShoppingItemDao) : ShoppingRepository {
    override val items: Flow<List<ShoppingItem>> = dao.observeAll()
    override suspend fun add(item: ShoppingItem): Long = dao.insert(item)
    override suspend fun update(item: ShoppingItem) = dao.update(item)
    override suspend fun delete(item: ShoppingItem) = dao.delete(item)
    override suspend fun deletePurchased() = dao.deletePurchased()
}
