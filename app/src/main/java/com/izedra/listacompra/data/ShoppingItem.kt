package com.izedra.listacompra.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Artículo de la lista. El id es un UUID para que sea único entre dispositivos.
 * [deleted] y [dirty] solo los usa la sincronización: un borrado local queda marcado
 * hasta subirlo al servidor, y [dirty] indica cambios locales pendientes de subir.
 */
@Entity(tableName = "shopping_items")
data class ShoppingItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: Int = 1,
    val purchased: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at", defaultValue = "0") val updatedAt: Long = createdAt,
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val dirty: Boolean = false,
)
