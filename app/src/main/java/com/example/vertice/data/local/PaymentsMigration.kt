package com.example.vertice.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS payment_services (id TEXT NOT NULL, name TEXT NOT NULL, startDay INTEGER NOT NULL, endDay INTEGER NOT NULL, time TEXT, frequencyDays INTEGER, revision INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS payment_occurrences (id TEXT NOT NULL, serviceId TEXT NOT NULL, period TEXT NOT NULL, nameSnapshot TEXT NOT NULL, paid INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(serviceId) REFERENCES payment_services(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payment_occurrences_serviceId_period ON payment_occurrences(serviceId, period)")
        db.execSQL("CREATE TABLE IF NOT EXISTS payment_history (paymentId TEXT NOT NULL, name TEXT NOT NULL, period TEXT NOT NULL, paidAt INTEGER NOT NULL, PRIMARY KEY(paymentId), FOREIGN KEY(paymentId) REFERENCES payment_occurrences(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payment_history_paymentId ON payment_history(paymentId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS payment_plans (id TEXT NOT NULL, paymentId TEXT NOT NULL, fireAt INTEGER NOT NULL, revision INTEGER NOT NULL, cancelled INTEGER NOT NULL, syncState TEXT NOT NULL, PRIMARY KEY(id), FOREIGN KEY(paymentId) REFERENCES payment_occurrences(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_plans_paymentId ON payment_plans(paymentId)")
    }
}
