package com.izedra.listacompra.sync

import android.content.SharedPreferences
import com.izedra.listacompra.data.ShoppingItemDao
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.security.SecureRandom

data class SyncState(
    /** Servidor configurado al compilar. Si es false, no se puede compartir. */
    val available: Boolean,
    /** Código de la lista compartida, o null si la lista es solo local. */
    val code: String? = null,
    val syncing: Boolean = false,
    val lastSyncAt: Long? = null,
    val error: String? = null,
)

/**
 * Mantiene la lista local sincronizada con el servidor mientras la app está visible:
 * sube los cambios pendientes y luego descarga el estado del servidor, cada pocos
 * segundos y justo después de cada cambio local.
 */
class SyncManager(
    private val dao: ShoppingItemDao,
    private val remote: RemoteApi?,
    private val prefs: SharedPreferences,
) {
    private val _state = MutableStateFlow(
        SyncState(available = remote != null, code = prefs.getString(KEY_CODE, null)?.takeIf { remote != null })
    )
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val wakeUp = Channel<Unit>(Channel.CONFLATED)
    private val mutex = Mutex()

    val isShared: Boolean get() = _state.value.code != null

    /** Pide una sincronización inmediata (tras un cambio local). */
    fun requestSync() {
        wakeUp.trySend(Unit)
    }

    /** Bucle de sincronización. Llamar mientras la app está en primer plano; se cancela al salir. */
    suspend fun runWhileVisible() {
        while (true) {
            syncNow()
            withTimeoutOrNull(POLL_INTERVAL_MS) { wakeUp.receive() }
        }
    }

    /** Crea una lista compartida nueva con los artículos actuales. */
    suspend fun createSharedList(): Result<String> = mutex.withLock {
        val api = remote ?: return Result.failure(IllegalStateException("Sin servidor"))
        val code = generateCode()
        runCatching {
            api.createList(code)
            dao.purgeAllDeleted()
            dao.markAllDirty()
            pushPending(api, code)
            setCode(code)
            code
        }
    }

    /** Se une a una lista existente. Sustituye la lista local por la del servidor. */
    suspend fun joinSharedList(rawCode: String): Result<Unit> = mutex.withLock {
        val api = remote ?: return Result.failure(IllegalStateException("Sin servidor"))
        val code = normalizeCode(rawCode)
            ?: return Result.failure(IllegalArgumentException("Código no válido"))
        runCatching {
            if (!api.listExists(code)) throw NoSuchElementException("No existe ninguna lista con ese código")
            dao.replaceAll(api.fetch(code))
            setCode(code)
        }
    }

    /** Deja de compartir: la lista sigue en este dispositivo, pero ya no se sincroniza. */
    suspend fun leaveSharedList() = mutex.withLock {
        setCode(null)
        dao.purgeAllDeleted()
    }

    private suspend fun syncNow() = mutex.withLock {
        val api = remote ?: return@withLock
        val code = _state.value.code ?: return@withLock
        _state.update { it.copy(syncing = true) }
        val result = runCatching {
            pushPending(api, code)
            dao.applyRemote(api.fetch(code))
        }
        _state.update {
            result.fold(
                onSuccess = { _ -> it.copy(syncing = false, lastSyncAt = System.currentTimeMillis(), error = null) },
                onFailure = { e -> it.copy(syncing = false, error = e.message ?: e.toString()) },
            )
        }
    }

    private suspend fun pushPending(api: RemoteApi, code: String) {
        val (deleted, changed) = dao.getDirty().partition { it.deleted }
        if (deleted.isNotEmpty()) {
            api.delete(code, deleted.map { it.id })
            deleted.forEach { dao.purgeDeleted(it.id, it.updatedAt) }
        }
        if (changed.isNotEmpty()) {
            api.upsert(code, changed)
            changed.forEach { dao.clearDirty(it.id, it.updatedAt) }
        }
    }

    private fun setCode(code: String?) {
        prefs.edit().apply { if (code == null) remove(KEY_CODE) else putString(KEY_CODE, code) }.apply()
        _state.update { it.copy(code = code, error = null, lastSyncAt = null) }
    }

    companion object {
        private const val KEY_CODE = "list_code"
        private const val POLL_INTERVAL_MS = 5_000L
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
