package com.izedra.listacompra.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ShoppingItem::class, ShoppingList::class], version = 3, exportSchema = true)
abstract class ShoppingDatabase : RoomDatabase() {
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun shoppingListDao(): ShoppingListDao

    companion object {
        /**
         * [legacyCode] es el código de la lista compartida de la versión 2, que se
         * guardaba fuera de la base de datos; pasa a la lista que crea la migración.
         */
        fun create(context: Context, legacyCode: String?): ShoppingDatabase =
            Room.databaseBuilder(context, ShoppingDatabase::class.java, "listacompra.db")
                .addMigrations(MIGRATION_1_2, migration2To3(legacyCode))
                .addCallback(object : Callback() {
                    // Instalación nueva: empieza con una lista vacía.
                    override fun onCreate(db: SupportSQLiteDatabase) = insertDefaultList(db, code = null)
                })
                .build()

        private fun insertDefaultList(db: SupportSQLiteDatabase, code: String?) {
            db.execSQL(
                "INSERT INTO lists (id, name, code, owned, position) " +
                    "VALUES (lower(hex(randomblob(16))), ?, ?, 1, 0)",
                arrayOf(ListStore.DEFAULT_NAME, code),
            )
        }

        /** Varias listas: crea «Mi lista» y le asigna los artículos que ya había. */
        fun migration2To3(legacyCode: String?) = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`code` TEXT, `owned` INTEGER NOT NULL, `position` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                insertDefaultList(db, legacyCode)
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN `list_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE shopping_items SET list_id = (SELECT id FROM lists LIMIT 1)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_list_id` ON `shopping_items` (`list_id`)")
            }
        }

        /** Ids numéricos a UUID y columnas para la sincronización. Conserva los artículos. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE shopping_items_new (
                        id TEXT NOT NULL,
                        name TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        purchased INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL DEFAULT 0,
                        deleted INTEGER NOT NULL DEFAULT 0,
                        dirty INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO shopping_items_new (id, name, quantity, purchased, created_at, updated_at)
                    SELECT lower(hex(randomblob(16))), name, quantity, purchased, created_at, created_at
                    FROM shopping_items
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE shopping_items")
                db.execSQL("ALTER TABLE shopping_items_new RENAME TO shopping_items")
            }
        }
    }
}
