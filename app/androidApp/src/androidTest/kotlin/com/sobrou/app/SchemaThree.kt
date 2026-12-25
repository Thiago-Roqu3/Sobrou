package com.sobrou.app

import androidx.sqlite.db.SupportSQLiteDatabase

// Recria as tabelas do esquema 3 em bancos temporários de teste.
internal fun schemaThree(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE expenses RENAME TO expenses_old")
    db.execSQL("CREATE TABLE expenses (amountCents INTEGER NOT NULL, categoryId INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, note TEXT, createdAt INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
    db.execSQL("INSERT INTO expenses (amountCents, categoryId, dateEpochDay, note, createdAt, id) SELECT amountCents, categoryId, dateEpochDay, note, createdAt, id FROM expenses_old")
    db.execSQL("DROP TABLE expenses_old")
    db.execSQL("CREATE INDEX index_expenses_categoryId ON expenses (categoryId)")
    db.execSQL("CREATE INDEX index_expenses_dateEpochDay ON expenses (dateEpochDay)")
    db.execSQL("ALTER TABLE schedules RENAME TO schedules_old")
    db.execSQL("CREATE TABLE schedules (cents INTEGER NOT NULL, category INTEGER NOT NULL, anchor INTEGER NOT NULL, frequency INTEGER NOT NULL, note TEXT, untilDay INTEGER, occurrence INTEGER NOT NULL, paused INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
    db.execSQL("INSERT INTO schedules (cents, category, anchor, frequency, note, untilDay, occurrence, paused, id) SELECT cents, category, anchor, frequency, note, untilDay, occurrence, paused, id FROM schedules_old")
    db.execSQL("DROP TABLE schedules_old")
    db.execSQL("DROP TABLE transfers")
    db.execSQL("DROP TABLE incomes")
    db.execSQL("DROP TABLE income_rules")
    db.execSQL("DROP TABLE accounts")
    db.execSQL("DROP TABLE room_master_table")
    db.version = 3
}
