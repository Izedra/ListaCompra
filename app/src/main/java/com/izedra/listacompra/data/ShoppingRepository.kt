package com.izedra.listacompra.data

import kotlinx.coroutines.flow.Flow

interface ShoppingRepository {
    val items: Flow<List<ShoppingItem>>
    suspend fun add(item: ShoppingItem)
    suspend fun update(item: ShoppingItem)
    suspend fun delete(item: ShoppingItem)
    suspend fun deletePurchased()
}

/**
 * Guarda en Room. Si la lista está compartida, marca los cambios para subirlos
 * en la próxima sincronización.
 */
class RoomShoppingRepository(
    private val dao: ShoppingItemDao,
    private val isShared: () -> Boolean = { false },
) : ShoppingRepository {
    override val items: Flow<List<ShoppingItem>> = dao.observeAll()

    override suspend fun add(item: ShoppingItem) = save(item)

    override suspend fun update(item: ShoppingItem) = save(item)

    override suspend fun delete(item: ShoppingItem) {
        if (isShared()) dao.markDeleted(item.id, now()) else dao.deleteById(item.id)
    }

    override suspend fun deletePurchased() {
        if (isShared()) dao.markPurchasedDeleted(now()) else dao.deletePurchased()
    }

    private suspend fun save(item: ShoppingItem) {
        dao.upsert(item.copy(updatedAt = now(), deleted = false, dirty = isShared()))
    }

    private fun now() = System.currentTimeMillis()
}
