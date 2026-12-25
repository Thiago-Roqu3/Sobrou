package com.sobrou.app.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

// A cópia ocorre dentro da transação de criação do novo banco pelo Room.
internal class LegacyImport(
    private val file: File,
) : RoomDatabase.Callback() {
    private val tables = listOf("categories", "monthly_budgets", "expenses")

    private fun readLegacy(block: (SQLiteDatabase) -> Unit) {
        SQLiteDatabase
            .openDatabase(
                file.path,
                null,
                SQLiteDatabase.OPEN_READONLY,
                { error("Banco de origem inválido") },
            ).use {
                check((it.version == 1) && it.isDatabaseIntegrityOk)
                block(it)
            }
    }

    private fun Cursor.row(): List<Any?> =
        columnNames.indices.map {
            when (getType(it)) {
                Cursor.FIELD_TYPE_INTEGER -> getLong(it)
                Cursor.FIELD_TYPE_STRING -> getString(it)
                Cursor.FIELD_TYPE_NULL -> null
                else -> error("Tipo inesperado no banco anterior")
            }
        }

    override fun onCreate(db: SupportSQLiteDatabase) {
        seedAccount(db)
        db.execSQL("UPDATE accounts SET primarySlot = 1 WHERE id = 1")
        readLegacy { old ->
            for (table in tables) {
                old.rawQuery("SELECT * FROM $table", null).use { cursor ->
                    val fields = cursor.columnNames.joinToString(",")
                    val placeholders = cursor.columnNames.joinToString(",") { "?" }
                    val sql = "INSERT INTO $table ($fields) VALUES ($placeholders)"
                    while (cursor.moveToNext()) db.execSQL(sql, cursor.row().toTypedArray())
                }
            }
        }
    }

    fun verify(db: SupportSQLiteDatabase) {
        check(db.isDatabaseIntegrityOk)
        readLegacy { old ->
            for (table in tables) {
                val order = if (table == "monthly_budgets") "yearMonth" else "id"
                val query = "SELECT * FROM $table ORDER BY $order"
                old.rawQuery(query, null).use { source ->
                    val projection = if (table == "expenses") {
                        "amountCents, categoryId, dateEpochDay, note, createdAt, id"
                    } else "*"
                    db.query("SELECT $projection FROM $table ORDER BY $order").use { destination ->
                        check(source.columnNames.contentEquals(destination.columnNames))
                        while (source.moveToNext()) {
                            check(destination.moveToNext() && source.row() == destination.row())
                        }
                        check(!destination.moveToNext())
                    }
                }
            }
        }
    }
}
