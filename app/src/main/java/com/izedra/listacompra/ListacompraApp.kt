package com.izedra.listacompra

import android.app.Application
import com.izedra.listacompra.data.RoomShoppingRepository
import com.izedra.listacompra.data.ShoppingDatabase
import com.izedra.listacompra.data.ShoppingRepository

class ListacompraApp : Application() {
    val repository: ShoppingRepository by lazy {
        RoomShoppingRepository(ShoppingDatabase.create(this).shoppingItemDao())
    }
}
