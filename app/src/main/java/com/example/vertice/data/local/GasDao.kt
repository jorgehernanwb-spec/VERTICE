package com.example.vertice.data.local

import androidx.room.*

@Entity(tableName = "gas_cycles", indices = [Index(value = ["installedAt"], unique = true),
    Index(value = ["activeSlot"], unique = true)])
data class GasCycleEntity(@PrimaryKey val id: String, val installedAt: Long, val endedAt: Long?,
    val capacityKg: Int, val activeSlot: Int?)

@Entity(tableName = "gas_settings")
data class GasSettingsEntity(@PrimaryKey val id: Int, val advanceDays: Int?, val time: String?,
    val revision: Int, val zone: String)

@Entity(tableName = "gas_plans", indices = [Index("cycleId")],
    foreignKeys = [ForeignKey(entity = GasCycleEntity::class, parentColumns = ["id"], childColumns = ["cycleId"])])
data class GasPlanEntity(@PrimaryKey val id: String, val cycleId: String, val fireAt: Long,
    val revision: Int, val cancelled: Boolean, val syncState: String)

@Dao
interface GasDao {
    @Query("SELECT * FROM gas_cycles ORDER BY installedAt") suspend fun cycles(): List<GasCycleEntity>
    @Query("SELECT * FROM gas_cycles WHERE id=:id") suspend fun cycle(id: String): GasCycleEntity?
    @Insert suspend fun insertCycle(value: GasCycleEntity)
    @Update suspend fun updateCycle(value: GasCycleEntity)
    @Query("SELECT * FROM gas_settings WHERE id=1") suspend fun settings(): GasSettingsEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSettings(value: GasSettingsEntity)
    @Update suspend fun updateSettings(value: GasSettingsEntity)
    @Query("SELECT * FROM gas_plans") suspend fun plans(): List<GasPlanEntity>
    @Query("SELECT * FROM gas_plans WHERE id=:id") suspend fun plan(id: String): GasPlanEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPlan(value: GasPlanEntity)
    @Query("UPDATE gas_plans SET cancelled=1, syncState='CANCEL_PENDING'") suspend fun cancelPlans()
    @Query("UPDATE gas_plans SET syncState=:state WHERE id=:id") suspend fun markPlan(id: String, state: String)
}
