package com.sobrou.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal fun seedAccount(db: SupportSQLiteDatabase) {
    db.execSQL("INSERT INTO accounts (id, kind, colorKey, iconKey, initialCents, included, archived) VALUES (1, 'wallet', 'green', 'wallet', 0, 1, 0)")
}

// Room executa a migração em uma transação. As linhas antigas recebem accountId = 1.
internal object AccountsMigration : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE accounts (name TEXT, kind TEXT NOT NULL, colorKey TEXT NOT NULL, iconKey TEXT NOT NULL, initialCents INTEGER NOT NULL, included INTEGER NOT NULL, archived INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
        seedAccount(db)
        db.execSQL("CREATE TABLE income_rules (accountId INTEGER NOT NULL, title TEXT NOT NULL, amountCents INTEGER NOT NULL, startDay INTEGER NOT NULL, frequency TEXT NOT NULL, automatic INTEGER NOT NULL, paused INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
        db.execSQL("CREATE INDEX index_income_rules_accountId ON income_rules (accountId)")
        db.execSQL("CREATE TABLE incomes (accountId INTEGER NOT NULL, title TEXT NOT NULL, amountCents INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, received INTEGER NOT NULL, ruleId INTEGER, dueDay INTEGER, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(ruleId) REFERENCES income_rules(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
        db.execSQL("CREATE INDEX index_incomes_accountId ON incomes (accountId)")
        db.execSQL("CREATE INDEX index_incomes_dateEpochDay ON incomes (dateEpochDay)")
        db.execSQL("CREATE UNIQUE INDEX index_incomes_ruleId_dueDay ON incomes (ruleId, dueDay)")
        db.execSQL("CREATE TABLE transfers (sourceId INTEGER NOT NULL, targetId INTEGER NOT NULL, amountCents INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, FOREIGN KEY(sourceId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(targetId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
        db.execSQL("CREATE INDEX index_transfers_sourceId ON transfers (sourceId)")
        db.execSQL("CREATE INDEX index_transfers_targetId ON transfers (targetId)")
        db.execSQL("CREATE INDEX index_transfers_dateEpochDay ON transfers (dateEpochDay)")
        db.execSQL("ALTER TABLE expenses RENAME TO expenses_old")
        db.execSQL("CREATE TABLE expenses (amountCents INTEGER NOT NULL, categoryId INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, note TEXT, createdAt INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, accountId INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
        db.execSQL("INSERT INTO expenses (amountCents, categoryId, dateEpochDay, note, createdAt, id) SELECT amountCents, categoryId, dateEpochDay, note, createdAt, id FROM expenses_old")
        db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, COALESCE((SELECT seq FROM sqlite_sequence WHERE name = 'expenses_old'), 0)) WHERE name = 'expenses'")
        db.execSQL("DROP TABLE expenses_old")
        db.execSQL("CREATE INDEX index_expenses_accountId ON expenses (accountId)")
        db.execSQL("CREATE INDEX index_expenses_categoryId ON expenses (categoryId)")
        db.execSQL("CREATE INDEX index_expenses_dateEpochDay ON expenses (dateEpochDay)")
        db.execSQL("ALTER TABLE schedules RENAME TO schedules_old")
        db.execSQL("CREATE TABLE schedules (cents INTEGER NOT NULL, category INTEGER NOT NULL, anchor INTEGER NOT NULL, frequency INTEGER NOT NULL, note TEXT, untilDay INTEGER, occurrence INTEGER NOT NULL, paused INTEGER NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, accountId INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION )")
        db.execSQL("INSERT INTO schedules (cents, category, anchor, frequency, note, untilDay, occurrence, paused, id) SELECT cents, category, anchor, frequency, note, untilDay, occurrence, paused, id FROM schedules_old")
        db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, COALESCE((SELECT seq FROM sqlite_sequence WHERE name = 'schedules_old'), 0)) WHERE name = 'schedules'")
        db.execSQL("DROP TABLE schedules_old")
        db.execSQL("CREATE INDEX index_schedules_accountId ON schedules (accountId)")
        db.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
    }
}

internal object PrimaryMigration : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN primarySlot INTEGER")
        db.execSQL("UPDATE accounts SET primarySlot = 1 WHERE id = 1 AND archived = 0")
        db.execSQL("CREATE UNIQUE INDEX index_accounts_primarySlot ON accounts(primarySlot)")
        db.query("SELECT id FROM accounts WHERE primarySlot = 1").use { check(it.moveToFirst()) }
    }
}

internal object IncomeMigration : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE income_rules ADD COLUMN processedThrough INTEGER")
    }
}
