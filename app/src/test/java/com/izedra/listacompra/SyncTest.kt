package com.izedra.listacompra

import com.izedra.listacompra.data.ListStore
import com.izedra.listacompra.data.ShoppingItem
import com.izedra.listacompra.data.mergeRemote
import com.izedra.listacompra.sync.SyncManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncTest {
    private fun item(id: String, name: String = id, updatedAt: Long = 1, dirty: Boolean = false, deleted: Boolean = false) =
        ShoppingItem(id = id, name = name, createdAt = 1, updatedAt = updatedAt, dirty = dirty, deleted = deleted)

    @Test
    fun merge_addsNewAndUpdatesChangedRemoteItems() {
        val local = listOf(item("a", "Pan"), item("b", "Leche"))
        val remote = listOf(item("a", "Pan integral", updatedAt = 2), item("b", "Leche"), item("c", "Huevos"))
        val result = mergeRemote(local, remote)
        assertEquals(listOf("a", "c"), result.upserts.map { it.id })
        assertEquals("Pan integral", result.upserts.first().name)
        assertTrue(result.deletes.isEmpty())
    }

    @Test
    fun merge_keepsPendingLocalChanges() {
        val local = listOf(item("a", "Pan local", dirty = true), item("n", "Nuevo", dirty = true), item("d", dirty = true, deleted = true))
        val remote = listOf(item("a", "Pan remoto", updatedAt = 5), item("d"))
        val result = mergeRemote(local, remote)
        assertTrue(result.upserts.isEmpty())
        assertTrue(result.deletes.isEmpty())
    }

    @Test
    fun merge_deletesItemsRemovedOnServer() {
        val local = listOf(item("a"), item("b"))
        val result = mergeRemote(local, listOf(item("a")))
        assertEquals(listOf("b"), result.deletes)
        assertTrue(result.upserts.isEmpty())
    }

    @Test
    fun ownListLimit_isSeven() {
        assertEquals(7, ListStore.MAX_OWN_LISTS)
        assertTrue(ListStore.canCreateOwnList(6))
        assertFalse(ListStore.canCreateOwnList(7))
    }

    @Test
    fun codes_areGeneratedAndNormalized() {
        val code = SyncManager.generateCode()
        assertEquals(10, code.length)
        assertEquals(code, SyncManager.normalizeCode(code.lowercase().chunked(5).joinToString("-")))
        assertNotNull(SyncManager.normalizeCode(" abcde fghjk "))
        assertNull(SyncManager.normalizeCode("ABC"))
        assertNull(SyncManager.normalizeCode("ABCDEFGHI0")) // I y 0 no se usan
    }
}
