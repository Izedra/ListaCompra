package com.izedra.listacompra

import android.app.Application
import android.content.Context
import com.izedra.listacompra.data.ListStore
import com.izedra.listacompra.data.RoomShoppingRepository
import com.izedra.listacompra.data.ShoppingDatabase
import com.izedra.listacompra.data.ShoppingRepository
import com.izedra.listacompra.sync.SupabaseRemoteApi
import com.izedra.listacompra.sync.SyncManager

class ListacompraApp : Application() {
    private val prefs by lazy { getSharedPreferences("sync", Context.MODE_PRIVATE) }

    // La versión 2 guardaba aquí el código de su única lista; la migración lo pasa a la base de datos.
    private val database by lazy { ShoppingDatabase.create(this, prefs.getString("list_code", null)) }

    val listStore: ListStore by lazy { ListStore(database.shoppingListDao(), prefs) }

    val syncManager: SyncManager by lazy {
        val remote = if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_KEY.isNotBlank()) {
            SupabaseRemoteApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY)
        } else {
            null
        }
        SyncManager(database.shoppingItemDao(), database.shoppingListDao(), listStore, remote)
    }

    val repository: ShoppingRepository by lazy {
        RoomShoppingRepository(
            dao = database.shoppingItemDao(),
            isShared = { syncManager.isShared(it) },
        )
    }
}
