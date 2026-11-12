package com.example.vertice.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gas_cycles (id TEXT NOT NULL, installedAt INTEGER NOT NULL, endedAt INTEGER, capacityKg INTEGER NOT NULL, activeSlot INTEGER, PRIMARY KEY(id))")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_gas_cycles_installedAt ON gas_cycles(installedAt)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_gas_cycles_activeSlot ON gas_cycles(activeSlot)")
        db.execSQL("CREATE TABLE IF NOT EXISTS gas_settings (id INTEGER NOT NULL, advanceDays INTEGER, time TEXT, revision INTEGER NOT NULL, zone TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS gas_plans (id TEXT NOT NULL, cycleId TEXT NOT NULL, fireAt INTEGER NOT NULL, revision INTEGER NOT NULL, cancelled INTEGER NOT NULL, syncState TEXT NOT NULL, PRIMARY KEY(id), FOREIGN KEY(cycleId) REFERENCES gas_cycles(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_gas_plans_cycleId ON gas_plans(cycleId)")
    }
}
