package com.izedra.listacompra.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Una lista de la compra. [owned] distingue las creadas en este dispositivo de las
 * ajenas, a las que se entra con un código. [code] es el código de la lista en el
 * servidor, o null si la lista es privada. [position] ordena las pestañas.
 */
@Entity(tableName = "lists")
data class ShoppingList(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val code: String? = null,
    val owned: Boolean = true,
    val position: Int = 0,
) {
    val isShared: Boolean get() = code != null
}
