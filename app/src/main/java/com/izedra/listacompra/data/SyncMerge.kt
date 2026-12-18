package com.izedra.listacompra.data

data class MergeResult(val upserts: List<ShoppingItem>, val deletes: List<String>)

/**
 * Calcula qué cambiar en local para reflejar el servidor.
 * - Los artículos locales con cambios pendientes ([ShoppingItem.dirty]) no se tocan.
 * - Lo que está en el servidor y difiere en local se copia.
 * - Lo que ya no está en el servidor y no tiene cambios pendientes se borra.
 */
fun mergeRemote(local: List<ShoppingItem>, remote: List<ShoppingItem>): MergeResult {
    val localById = local.associateBy { it.id }
    val remoteIds = remote.mapTo(HashSet()) { it.id }
    val upserts = remote.filter { r ->
        val l = localById[r.id]
        l == null || (!l.dirty && l != r)
    }.map { it.copy(deleted = false, dirty = false) }
    val deletes = local.filter { !it.dirty && it.id !in remoteIds }.map { it.id }
    return MergeResult(upserts, deletes)
}
