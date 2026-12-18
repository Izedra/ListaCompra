package com.izedra.listacompra.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ShoppingItem::class], version = 1, exportSchema = true)
abstract class ShoppingDatabase : RoomDatabase() {
    abstract fun shoppingItemDao(): ShoppingItemDao

    companion object {
        fun create(context: Context): ShoppingDatabase =
            Room.databaseBuilder(context, ShoppingDatabase::class.java, "listacompra.db").build()
    }
}
