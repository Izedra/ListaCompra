package com.izedra.listacompra

import android.app.Application
import android.content.Context
import com.izedra.listacompra.data.RoomShoppingRepository
import com.izedra.listacompra.data.ShoppingDatabase
import com.izedra.listacompra.data.ShoppingRepository
import com.izedra.listacompra.sync.SupabaseRemoteApi
import com.izedra.listacompra.sync.SyncManager

class ListacompraApp : Application() {
    private val database by lazy { ShoppingDatabase.create(this) }

    val syncManager: SyncManager by lazy {
        val remote = if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_KEY.isNotBlank()) {
            SupabaseRemoteApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY)
        } else {
            null
        }
        SyncManager(database.shoppingItemDao(), remote, getSharedPreferences("sync", Context.MODE_PRIVATE))
    }

    val repository: ShoppingRepository by lazy {
        RoomShoppingRepository(
            dao = database.shoppingItemDao(),
            isShared = { syncManager.isShared },
            onLocalChange = { syncManager.requestSync() },
        )
    }
}
