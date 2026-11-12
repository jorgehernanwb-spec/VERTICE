package com.example.vertice.data.local

import androidx.room.*

@Entity(tableName = "suppliers")
data class SupplierEntity(@PrimaryKey val id: String, val name: String, val time: String,
    val active: Boolean, val revision: Int)

@Entity(tableName = "supplier_days", primaryKeys = ["supplierId", "weekday"],
    foreignKeys = [ForeignKey(entity = SupplierEntity::class, parentColumns = ["id"], childColumns = ["supplierId"])])
data class SupplierDayEntity(val supplierId: String, val weekday: Int)

@Entity(tableName = "orders", indices = [Index(value = ["supplierId", "deliveryDate"], unique = true)],
    foreignKeys = [ForeignKey(entity = SupplierEntity::class, parentColumns = ["id"], childColumns = ["supplierId"])])
data class OrderEntity(@PrimaryKey val id: String, val supplierId: String, val deliveryDate: String,
    val nameSnapshot: String, val status: String, val revision: Int, val scheduled: Boolean = true)

@Entity(tableName = "order_history", indices = [Index(value = ["orderId"], unique = true)],
    foreignKeys = [ForeignKey(entity = OrderEntity::class, parentColumns = ["id"], childColumns = ["orderId"])])
data class HistoryEntity(@PrimaryKey val orderId: String, val name: String,
    val deliveryDate: String, val result: String, val respondedAt: Long)

@Entity(tableName = "reminder_plans", indices = [Index("orderId")],
    foreignKeys = [ForeignKey(entity = OrderEntity::class, parentColumns = ["id"], childColumns = ["orderId"])])
data class PlanEntity(@PrimaryKey val id: String, val orderId: String, val fireAt: Long,
    val revision: Int, val cancelled: Boolean = false, val syncState: String = "PENDING")

@Entity(tableName = "metadata")
data class MetadataEntity(@PrimaryKey val key: String)

@Dao
interface OrdersDao {
    @Query("SELECT * FROM suppliers ORDER BY name") suspend fun suppliers(): List<SupplierEntity>
    @Query("SELECT * FROM suppliers WHERE id=:id") suspend fun supplier(id: String): SupplierEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSupplier(value: SupplierEntity)
    @Update suspend fun updateSupplier(value: SupplierEntity)
    @Query("SELECT * FROM supplier_days") suspend fun days(): List<SupplierDayEntity>
    @Query("DELETE FROM supplier_days WHERE supplierId=:id") suspend fun deleteDays(id: String)
    @Insert suspend fun insertDays(values: List<SupplierDayEntity>)
    @Query("SELECT * FROM metadata WHERE `key`=:key") suspend fun metadata(key: String): MetadataEntity?
    @Insert suspend fun insertMetadata(value: MetadataEntity)
    @Query("SELECT * FROM metadata WHERE `key` LIKE 'orders_zone:%' ORDER BY rowid DESC LIMIT 1")
    suspend fun latestPlanningZone(): MetadataEntity?
    @Query("SELECT * FROM orders ORDER BY deliveryDate, nameSnapshot") suspend fun orders(): List<OrderEntity>
    @Query("SELECT * FROM orders WHERE id=:id") suspend fun order(id: String): OrderEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertOrder(value: OrderEntity)
    @Query("UPDATE orders SET revision=:revision, scheduled=1, nameSnapshot=CASE WHEN deliveryDate>:today THEN :name ELSE nameSnapshot END WHERE id=:id AND status='PENDING'")
    suspend fun reviseOrder(id: String, revision: Int, name: String, today: String)
    @Query("UPDATE orders SET scheduled=0 WHERE supplierId=:supplierId AND deliveryDate>:today AND status='PENDING'")
    suspend fun invalidateFutureOrders(supplierId: String, today: String)
    @Query("UPDATE orders SET status=:response WHERE id=:id AND status='PENDING'")
    suspend fun resolve(id: String, response: String): Int
    @Insert suspend fun insertHistory(value: HistoryEntity)
    @Query("SELECT * FROM order_history ORDER BY respondedAt DESC") suspend fun history(): List<HistoryEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPlan(value: PlanEntity)
    @Query("SELECT * FROM reminder_plans") suspend fun plans(): List<PlanEntity>
    @Query("SELECT * FROM reminder_plans WHERE id=:id") suspend fun plan(id: String): PlanEntity?
    @Query("UPDATE reminder_plans SET cancelled=1, syncState='CANCEL_PENDING' WHERE orderId=:id")
    suspend fun cancelOrderPlans(id: String)
    @Query("UPDATE reminder_plans SET cancelled=1, syncState='CANCEL_PENDING' WHERE orderId IN (SELECT id FROM orders WHERE supplierId=:id) AND fireAt>:now")
    suspend fun cancelSupplierPlans(id: String, now: Long)
    @Query("UPDATE reminder_plans SET syncState=:state WHERE id=:id") suspend fun markPlan(id: String, state: String)
}

@Database(entities = [SupplierEntity::class, SupplierDayEntity::class, OrderEntity::class,
    HistoryEntity::class, PlanEntity::class, MetadataEntity::class, PaymentServiceEntity::class,
    PaymentEntity::class, PaymentHistoryEntity::class, PaymentPlanEntity::class, GasCycleEntity::class,
    GasSettingsEntity::class, GasPlanEntity::class], version = 3, exportSchema = true)
abstract class OrdersDatabase : RoomDatabase() {
    abstract fun ordersDao(): OrdersDao
    abstract fun paymentsDao(): PaymentsDao
    abstract fun gasDao(): GasDao
}
