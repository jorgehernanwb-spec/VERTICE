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

class GasMigrationTest {
    @Test fun migrationTwoToThreePreservesOrdersPaymentsAndAllExistingTables() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "gas-migration-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val schema = JSONObject(instrumentation.context.assets.open("com.example.vertice.data.local.OrdersDatabase/2.json")
            .bufferedReader().use { it.readText() }).getJSONObject("database")
        val entities = schema.getJSONArray("entities")
        val counts = mutableMapOf<String, Long>()
        val old = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                old.execSQL(entity.getString("createSql").replace("${'$'}{TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: org.json.JSONArray()
                for (j in 0 until indices.length()) old.execSQL(indices.getJSONObject(j).getString("createSql").replace("${'$'}{TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
            old.execSQL("INSERT INTO suppliers VALUES ('legacy','Proveedor previo','22:00',1,2)")
            old.execSQL("INSERT INTO supplier_days VALUES ('legacy',2)")
            old.execSQL("INSERT INTO orders VALUES ('order','legacy','2026-12-08','Proveedor previo','DONE',2,1)")
            old.execSQL("INSERT INTO order_history VALUES ('order','Proveedor previo','2026-12-08','DONE',1000)")
            old.execSQL("INSERT INTO reminder_plans VALUES ('order-plan','order',2000,2,1,'CANCELLED')")
            old.execSQL("INSERT INTO metadata VALUES ('suppliers_v1')")
            old.execSQL("INSERT INTO metadata VALUES ('payments_v1')")
            old.execSQL("INSERT INTO payment_services VALUES ('toteat','Toteat',5,10,'09:00',2,1)")
            old.execSQL("INSERT INTO payment_occurrences VALUES ('payment','toteat','2026-12','Toteat',1)")
            old.execSQL("INSERT INTO payment_history VALUES ('payment','Toteat','2026-12',3000)")
            old.execSQL("INSERT INTO payment_plans VALUES ('payment-plan','payment',4000,1,1,'CANCELLED')")
            for (i in 0 until entities.length()) {
                val table = entities.getJSONObject(i).getString("tableName")
                old.rawQuery("SELECT COUNT(*) FROM `$table`", null).use { it.moveToFirst(); counts[table] = it.getLong(0) }
            }
            old.version = 2
        } finally { old.close() }
        val db = Room.databaseBuilder(context, OrdersDatabase::class.java, name).addMigrations(MIGRATION_2_3).build()
        try {
            assertEquals("DONE", db.ordersDao().order("order")!!.status)
            assertEquals("Proveedor previo", db.ordersDao().history().single().name)
            assertTrue(db.paymentsDao().occurrence("payment")!!.paid)
            assertEquals("09:00", db.paymentsDao().service("toteat")!!.time)
            assertEquals(1, db.paymentsDao().history().size)
            for ((table, count) in counts) db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use {
                it.moveToFirst(); assertEquals("Table $table lost rows", count, it.getLong(0))
            }
            assertTrue(db.gasDao().cycles().isEmpty())
            assertNull(db.gasDao().settings())
            assertEquals(3, db.openHelper.readableDatabase.version)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
