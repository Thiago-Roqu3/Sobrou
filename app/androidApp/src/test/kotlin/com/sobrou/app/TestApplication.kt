package com.sobrou.app

import android.content.Context
import androidx.room.Room
import com.sobrou.app.data.local.SobrouDatabase

// O SQLCipher e o Android Keystore são exercitados no teste físico.
internal fun testDatabase(context: Context) =
    Room
        .databaseBuilder(context, SobrouDatabase::class.java, "test.db")
        .addCallback(SobrouDatabase.seedCategories)
        .build()

class TestApplication : SobrouApplication() {
    // Os testes locais não agendam tarefas do sistema nem acessam o GitHub.
    override suspend fun scheduleUpdates() = Unit

    override val database by lazy { testDatabase(this) }
}
