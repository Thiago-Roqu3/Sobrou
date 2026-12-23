package com.sobrou.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sobrou.app.data.local.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDeviceTest {
    @Test
    fun categoriesAndExpense() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, SobrouDatabase::class.java)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            try {
                val dao = db.dao()
                assertEquals(8, dao.categories().first().size)
                dao.insert(ExpenseEntity(2590, 1, 100))
                assertEquals(
                    2590L,
                    dao
                        .expenses(100, 101)
                        .first()
                        .single()
                        .amountCents,
                )
            } finally {
                db.close()
            }
        }
}
