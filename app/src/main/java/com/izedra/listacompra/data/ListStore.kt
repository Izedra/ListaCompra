package com.izedra.listacompra.data

import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Las listas del dispositivo y cuál está abierta. Como mucho [MAX_OWN_LISTS] listas
 * propias; las ajenas (unidas con un código) no cuentan para el límite.
 */
class ListStore(
    private val dao: ShoppingListDao,
    private val prefs: SharedPreferences,
) {
    val lists: Flow<List<ShoppingList>> = dao.observeAll()
    val pendingCounts: Flow<List<PendingCount>> = dao.observePendingCounts()

    private val _selectedId = MutableStateFlow(prefs.getString(KEY_SELECTED, null))
    /** Lista abierta la última vez. Puede ser null o no existir ya: entonces se abre la primera. */
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    fun select(id: String) {
        if (_selectedId.value == id) return
        _selectedId.value = id
        prefs.edit().putString(KEY_SELECTED, id).apply()
    }

    suspend fun get(id: String): ShoppingList? = dao.get(id)

    /** Crea una lista propia y privada, y la abre. Falla si ya hay [MAX_OWN_LISTS]. */
    suspend fun create(name: String): Result<ShoppingList> {
        val clean = name.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("El nombre está vacío"))
        if (!canCreateOwnList(dao.countOwned())) {
            return Result.failure(IllegalStateException("Has llegado al máximo de $MAX_OWN_LISTS listas"))
        }
        val list = ShoppingList(name = clean.take(MAX_NAME_LENGTH), owned = true, position = dao.nextPosition())
        dao.insert(list)
        select(list.id)
        return Result.success(list)
    }

    /** Añade una lista ajena, unida con [code], y la abre. */
    suspend fun addJoined(code: String): ShoppingList {
        val list = ShoppingList(name = JOINED_NAME, code = code, owned = false, position = dao.nextPosition())
        dao.insert(list)
        select(list.id)
        return list
    }

    suspend fun rename(id: String, name: String) {
        val clean = name.trim().take(MAX_NAME_LENGTH)
        if (clean.isEmpty()) return
        val list = dao.get(id) ?: return
        dao.update(list.copy(name = clean))
    }

    /**
     * Borra una lista y sus artículos de este dispositivo: una propia o una ajena de la
     * que se sale. No borra la última lista propia, para que siempre quede una.
     */
    suspend fun remove(id: String): Boolean {
        val list = dao.get(id) ?: return false
        if (list.owned && dao.countOwned() <= 1) return false
        dao.delete(id)
        if (_selectedId.value == id) dao.getAll().firstOrNull()?.let { select(it.id) }
        return true
    }

    companion object {
        const val MAX_OWN_LISTS = 7
        const val MAX_NAME_LENGTH = 30
        const val DEFAULT_NAME = "Mi lista"
        const val JOINED_NAME = "Compartida"
        private const val KEY_SELECTED = "selected_list"

        fun canCreateOwnList(ownedCount: Int) = ownedCount < MAX_OWN_LISTS
    }
}
