package com.izedra.listacompra

import com.izedra.listacompra.data.ShoppingItem
import com.izedra.listacompra.data.ShoppingRepository
import com.izedra.listacompra.ui.ShoppingListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeRepository : ShoppingRepository {
    val items = MutableStateFlow<List<ShoppingItem>>(emptyList())

    override fun items(listId: String) = items.map { all -> all.filter { it.listId == listId } }

    override suspend fun add(item: ShoppingItem) {
        items.value = items.value + item
    }
    override suspend fun update(item: ShoppingItem) {
        items.value = items.value.map { if (it.id == item.id) item else it }
    }
    override suspend fun delete(item: ShoppingItem) {
        items.value = items.value.filterNot { it.id == item.id }
    }
    override suspend fun deletePurchased(listId: String) {
        items.value = items.value.filterNot { it.listId == listId && it.purchased }
    }
}

private const val A = "lista-a"
private const val B = "lista-b"

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListViewModelTest {
    private lateinit var repository: FakeRepository
    private lateinit var viewModel: ShoppingListViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakeRepository()
        viewModel = ShoppingListViewModel(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun addItem_trimsNameAndRejectsBlank() = runTest {
        assertFalse(viewModel.addItem(A, "   "))
        assertTrue(viewModel.addItem(A, "  Leche  ", 2))
        val item = repository.items.value.single()
        assertEquals("Leche", item.name)
        assertEquals(2, item.quantity)
        assertEquals(A, item.listId)
    }

    @Test
    fun togglePurchased_movesItemBetweenSections() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState(A).collect {} }
        viewModel.addItem(A, "Pan")
        val pan = repository.items.value.single()
        viewModel.togglePurchased(pan)
        advanceUntilIdle()
        val state = viewModel.uiState(A).first { !it.isLoading && it.purchased.isNotEmpty() }
        assertTrue(state.pending.isEmpty())
        assertEquals("Pan", state.purchased.single().name)
    }

    @Test
    fun editDeleteRestoreAndClearPurchased() = runTest {
        viewModel.addItem(A, "Huevos")
        viewModel.addItem(A, "Agua")
        val (huevos, agua) = repository.items.value
        assertTrue(viewModel.editItem(huevos, "Huevos camperos", 12))
        assertEquals("Huevos camperos", repository.items.value.first { it.id == huevos.id }.name)

        viewModel.deleteItem(agua)
        assertEquals(1, repository.items.value.size)
        viewModel.restoreItem(agua)
        assertEquals(2, repository.items.value.size)

        viewModel.togglePurchased(repository.items.value.first { it.id == huevos.id })
        viewModel.clearPurchased(A)
        assertEquals(listOf("Agua"), repository.items.value.map { it.name })
    }

    @Test
    fun listsKeepTheirOwnItems() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState(A).collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState(B).collect {} }
        viewModel.addItem(A, "Pan")
        viewModel.addItem(B, "Leche")
        viewModel.togglePurchased(repository.items.value.first { it.listId == B })
        viewModel.clearPurchased(A)
        advanceUntilIdle()
        assertEquals(listOf("Pan"), viewModel.uiState(A).value.pending.map { it.name })
        assertEquals(listOf("Leche"), viewModel.uiState(B).value.purchased.map { it.name })

        viewModel.clearPurchased(B)
        advanceUntilIdle()
        assertTrue(viewModel.uiState(B).value.isEmpty)
        assertEquals(1, viewModel.uiState(A).value.pending.size)
    }
}
