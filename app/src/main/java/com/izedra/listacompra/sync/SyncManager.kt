package com.izedra.listacompra.sync

import com.izedra.listacompra.data.ListStore
import com.izedra.listacompra.data.ShoppingItemDao
import com.izedra.listacompra.data.ShoppingListDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom

data class SyncState(
    /** Servidor configurado al compilar. Si es false, no se puede compartir. */
    val available: Boolean,
    val syncing: Boolean = false,
    val lastSyncAt: Long? = null,
    val error: String? = null,
)

/**
 * Sincroniza con el servidor las listas compartidas, bajo demanda: al traer la app a
 * primer plano y cuando el usuario pulsa «Sincronizar». De cada lista sube los cambios
 * pendientes y luego descarga su estado en el servidor.
 */
class SyncManager(
    private val itemDao: ShoppingItemDao,
    private val listDao: ShoppingListDao,
    private val store: ListStore,
    private val remote: RemoteApi?,
) {
    private val _state = MutableStateFlow(SyncState(available = remote != null))
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val mutex = Mutex()

    suspend fun isShared(listId: String): Boolean = remote != null && listDao.get(listId)?.code != null

    /** Comparte una lista propia: la crea en el servidor con sus artículos y devuelve el código. */
    suspend fun shareList(listId: String): Result<String> = mutex.withLock {
        val api = remote ?: return Result.failure(IllegalStateException("Sin servidor"))
        runCatching {
            val list = listDao.get(listId) ?: throw NoSuchElementException("La lista ya no existe")
            list.code?.let { return@runCatching it }
            val code = generateCode()
            api.createList(code)
            itemDao.purgeAllDeleted(listId)
            itemDao.markAllDirty(listId)
            pushPending(api, listId, code)
            listDao.setCode(listId, code)
            markSynced()
            code
        }
    }

    /** Se une a una lista ajena con su código: la añade como lista nueva y la abre. */
    suspend fun joinSharedList(rawCode: String): Result<Unit> = mutex.withLock {
        val api = remote ?: return Result.failure(IllegalStateException("Sin servidor"))
        val code = normalizeCode(rawCode)
            ?: return Result.failure(IllegalArgumentException("Código no válido"))
        runCatching {
            if (listDao.findByCode(code) != null) throw IllegalStateException("Ya tienes esta lista")
            if (!api.listExists(code)) throw NoSuchElementException("No existe ninguna lista con ese código")
            val items = api.fetch(code)
            val list = store.addJoined(code)
            itemDao.applyRemote(list.id, items)
            markSynced()
        }
    }

    /** Deja de compartir una lista propia: sigue en este dispositivo, pero ya no se sincroniza. */
    suspend fun stopSharing(listId: String) = mutex.withLock {
        listDao.setCode(listId, null)
        itemDao.purgeAllDeleted(listId)
    }

    /** Sube los cambios pendientes de cada lista compartida y descarga su estado. */
    suspend fun syncNow() = mutex.withLock {
        val api = remote ?: return@withLock
        val lists = listDao.getShared()
        if (lists.isEmpty()) return@withLock
        _state.update { it.copy(syncing = true) }
        var error: Throwable? = null
        for (list in lists) {
            val code = list.code ?: continue
            runCatching {
                pushPending(api, list.id, code)
                itemDao.applyRemote(list.id, api.fetch(code))
            }.onFailure { if (error == null) error = it }
        }
        val failure = error
        _state.update {
            if (failure == null) {
                it.copy(syncing = false, lastSyncAt = System.currentTimeMillis(), error = null)
            } else {
                it.copy(syncing = false, error = failure.message ?: failure.toString())
            }
        }
    }

    private fun markSynced() {
        _state.update { it.copy(lastSyncAt = System.currentTimeMillis(), error = null) }
    }

    private suspend fun pushPending(api: RemoteApi, listId: String, code: String) {
        val (deleted, changed) = itemDao.getDirty(listId).partition { it.deleted }
        if (deleted.isNotEmpty()) {
            api.delete(code, deleted.map { it.id })
            deleted.forEach { itemDao.purgeDeleted(it.id, it.updatedAt) }
        }
        if (changed.isNotEmpty()) {
            api.upsert(code, changed)
            changed.forEach { itemDao.clearDirty(it.id, it.updatedAt) }
        }
    }

    companion object {
        private const val CODE_LENGTH = 10
        /** Sin caracteres que se confundan (0/O, 1/I/L). */
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        private val random = SecureRandom()

        fun generateCode(): String =
            (1..CODE_LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

        /** Pasa a mayúsculas y quita espacios y guiones. Devuelve null si no es un código válido. */
        fun normalizeCode(raw: String): String? {
            val code = raw.uppercase().filter { !it.isWhitespace() && it != '-' }
            return code.takeIf { it.length == CODE_LENGTH && it.all { c -> c in ALPHABET } }
        }
    }
}
