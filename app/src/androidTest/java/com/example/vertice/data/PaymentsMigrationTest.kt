package com.example.vertice.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.data.local.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class PaymentsMigrationTest {
    @Test fun migrationFromExportedVersionOnePreservesAllOrderData() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val schema = JSONObject(instrumentation.context.assets.open(
            "com.example.vertice.data.local.OrdersDatabase/1.json").bufferedReader().use { it.readText() }).getJSONObject("database")
        val old = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            val entities = schema.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                val table = entity.getString("tableName")
                old.execSQL(entity.getString("createSql").replace("${'$'}{TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: org.json.JSONArray()
                for (i in 0 until indices.length()) old.execSQL(indices.getJSONObject(i).getString("createSql").replace("${'$'}{TABLE_NAME}", table))
            }
            val queries = schema.getJSONArray("setupQueries")
            for (index in 0 until queries.length()) old.execSQL(queries.getString(index))
            old.execSQL("INSERT INTO suppliers VALUES ('legacy','Proveedor previo','22:00',1,3)")
            old.execSQL("INSERT INTO supplier_days VALUES ('legacy',2)")
            old.execSQL("INSERT INTO orders VALUES ('answered','legacy','2026-12-08','Nombre histórico','DONE',3,1)")
            old.execSQL("INSERT INTO orders VALUES ('pending','legacy','2026-12-10','Nombre pendiente','PENDING',3,1)")
            old.execSQL("INSERT INTO order_history VALUES ('answered','Nombre histórico','2026-12-08','DONE',1000)")
            old.execSQL("INSERT INTO reminder_plans VALUES ('original-plan','pending',2000,3,0,'SCHEDULED')")
            old.execSQL("INSERT INTO metadata VALUES ('suppliers_v1')")
            old.version = 1
        } finally { old.close() }
        val migrated = Room.databaseBuilder(context, OrdersDatabase::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        try {
            val dao = migrated.ordersDao()
            assertEquals("Proveedor previo", dao.suppliers().single().name)
            assertEquals(3, dao.suppliers().single().revision)
            assertEquals(2, dao.orders().size)
            assertEquals("DONE", dao.order("answered")!!.status)
            assertEquals("PENDING", dao.order("pending")!!.status)
            assertEquals("Nombre histórico", dao.history().single().name)
            assertEquals("original-plan", dao.plans().single().id)
            assertEquals(1, dao.days().size)
            assertNotNull(dao.metadata("suppliers_v1"))
            assertTrue(migrated.paymentsDao().services().isEmpty())
            assertEquals(3, migrated.openHelper.readableDatabase.version)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
}
