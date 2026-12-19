package com.izedra.listacompra.data

import kotlinx.coroutines.flow.Flow

interface ShoppingRepository {
    fun items(listId: String): Flow<List<ShoppingItem>>
    /** El artículo indica su lista en [ShoppingItem.listId]. */
    suspend fun add(item: ShoppingItem)
    suspend fun update(item: ShoppingItem)
    suspend fun delete(item: ShoppingItem)
    suspend fun deletePurchased(listId: String)
}

/**
 * Guarda en Room. Si la lista del artículo está compartida, marca los cambios para
 * subirlos en la próxima sincronización.
 */
class RoomShoppingRepository(
    private val dao: ShoppingItemDao,
    private val isShared: suspend (listId: String) -> Boolean = { false },
) : ShoppingRepository {
    override fun items(listId: String): Flow<List<ShoppingItem>> = dao.observeAll(listId)

    override suspend fun add(item: ShoppingItem) = save(item)

    override suspend fun update(item: ShoppingItem) = save(item)

    override suspend fun delete(item: ShoppingItem) {
        if (isShared(item.listId)) dao.markDeleted(item.id, now()) else dao.deleteById(item.id)
    }

    override suspend fun deletePurchased(listId: String) {
        if (isShared(listId)) dao.markPurchasedDeleted(listId, now()) else dao.deletePurchased(listId)
    }

    private suspend fun save(item: ShoppingItem) {
        dao.upsert(item.copy(updatedAt = now(), deleted = false, dirty = isShared(item.listId)))
    }

    private fun now() = System.currentTimeMillis()
}
