package com.example.vertice.data.local

import androidx.room.*

@Entity(tableName = "payment_services")
data class PaymentServiceEntity(@PrimaryKey val id: String, val name: String, val startDay: Int,
    val endDay: Int, val time: String?, val frequencyDays: Int?, val revision: Int)

@Entity(tableName = "payment_occurrences", indices = [Index(value = ["serviceId", "period"], unique = true)],
    foreignKeys = [ForeignKey(entity = PaymentServiceEntity::class, parentColumns = ["id"], childColumns = ["serviceId"])])
data class PaymentEntity(@PrimaryKey val id: String, val serviceId: String, val period: String,
    val nameSnapshot: String, val paid: Boolean)

@Entity(tableName = "payment_history", indices = [Index(value = ["paymentId"], unique = true)],
    foreignKeys = [ForeignKey(entity = PaymentEntity::class, parentColumns = ["id"], childColumns = ["paymentId"])])
data class PaymentHistoryEntity(@PrimaryKey val paymentId: String, val name: String,
    val period: String, val paidAt: Long)

@Entity(tableName = "payment_plans", indices = [Index("paymentId")],
    foreignKeys = [ForeignKey(entity = PaymentEntity::class, parentColumns = ["id"], childColumns = ["paymentId"])])
data class PaymentPlanEntity(@PrimaryKey val id: String, val paymentId: String, val fireAt: Long,
    val revision: Int, val cancelled: Boolean, val syncState: String)

@Dao
interface PaymentsDao {
    @Query("SELECT * FROM payment_services ORDER BY startDay, id") suspend fun services(): List<PaymentServiceEntity>
    @Query("SELECT * FROM payment_services WHERE id=:id") suspend fun service(id: String): PaymentServiceEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertService(value: PaymentServiceEntity)
    @Update suspend fun updateService(value: PaymentServiceEntity)
    @Query("SELECT * FROM payment_occurrences ORDER BY period, serviceId") suspend fun occurrences(): List<PaymentEntity>
    @Query("SELECT * FROM payment_occurrences WHERE id=:id") suspend fun occurrence(id: String): PaymentEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertOccurrence(value: PaymentEntity)
    @Query("UPDATE payment_occurrences SET paid=1 WHERE id=:id AND paid=0") suspend fun markPaid(id: String): Int
    @Insert suspend fun insertHistory(value: PaymentHistoryEntity)
    @Query("SELECT * FROM payment_history ORDER BY paidAt DESC") suspend fun history(): List<PaymentHistoryEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPlan(value: PaymentPlanEntity)
    @Query("SELECT * FROM payment_plans") suspend fun plans(): List<PaymentPlanEntity>
    @Query("SELECT * FROM payment_plans WHERE id=:id") suspend fun plan(id: String): PaymentPlanEntity?
    @Query("UPDATE payment_plans SET cancelled=1, syncState='CANCEL_PENDING' WHERE paymentId=:id")
    suspend fun cancelPayment(id: String)
    @Query("UPDATE payment_plans SET cancelled=1, syncState='CANCEL_PENDING' WHERE paymentId IN (SELECT id FROM payment_occurrences WHERE serviceId=:id)")
    suspend fun cancelService(id: String)
    @Query("UPDATE payment_plans SET syncState=:state WHERE id=:id") suspend fun markPlan(id: String, state: String)
    @Query("SELECT * FROM metadata WHERE `key` LIKE 'payments_zone:%' ORDER BY rowid DESC LIMIT 1")
    suspend fun latestZone(): MetadataEntity?
}
