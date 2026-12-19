package com.izedra.listacompra.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Artículo de la lista. El id es un UUID para que sea único entre dispositivos.
 * [deleted] y [dirty] solo los usa la sincronización: un borrado local queda marcado
 * hasta subirlo al servidor, y [dirty] indica cambios locales pendientes de subir.
 * [listId] es la lista ([ShoppingList]) a la que pertenece.
 */
@Entity(tableName = "shopping_items", indices = [Index("list_id")])
data class ShoppingItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "list_id", defaultValue = "''") val listId: String = "",
    val name: String,
    val quantity: Int = 1,
    val purchased: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at", defaultValue = "0") val updatedAt: Long = createdAt,
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val dirty: Boolean = false,
)
