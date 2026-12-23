package com.sobrou.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [CategoryEntity::class, ExpenseEntity::class, MonthlyBudgetEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SobrouDatabase : RoomDatabase() {
    abstract fun dao(): SobrouDao

    companion object {
        @Synchronized
        fun open(
            context: Context,
            name: String = "sobrou.db",
        ): SobrouDatabase {
            System.loadLibrary("sqlcipher")
            val target = "$name.encrypted"
            val source = context.getDatabasePath(name)
            val legacy = if (source.exists()) LegacyImport(source) else null

            fun build() =
                Room
                    .databaseBuilder(context.applicationContext, SobrouDatabase::class.java, target)
                    .openHelperFactory(SupportOpenHelperFactory(DatabaseKey.readOrCreate(context, target)))
                    .addCallback(legacy ?: seedCategories)
                    .build()

            if (legacy != null) {
                val copy = build()
                try {
                    legacy.verify(copy.openHelper.writableDatabase)
                } finally {
                    copy.close()
                }
            }
            val result = build()
            return try {
                val db = result.openHelper.writableDatabase
                if (legacy != null) {
                    legacy.verify(db)
                    check(context.deleteDatabase(name))
                }
                result
            } catch (failure: Exception) {
                result.close()
                throw failure
            }
        }

        val seedCategories =
            object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                    INSERT INTO categories (id, name, iconKey, colorKey, sortOrder) VALUES
                    (1, 'Alimentação', 'restaurant', 'orange', 1),
                    (2, 'Mercado', 'cart', 'green', 2),
                    (3, 'Transporte', 'bus', 'blue', 3),
                    (4, 'Lazer', 'games', 'purple', 4),
                    (5, 'Saúde', 'heart', 'red', 5),
                    (6, 'Contas', 'receipt', 'teal', 6),
                    (7, 'Compras', 'bag', 'pink', 7),
                    (8, 'Outros', 'more', 'gray', 8)
                """,
                    )
                }
            }
    }
}
