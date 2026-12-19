package com.avenox.adimsayar.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DailyStepsEntity::class, SensorCheckpointEntity::class, HourlyStepsEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AdimSayarDatabase : RoomDatabase() {
    abstract fun dailyStepsDao(): DailyStepsDao
    abstract fun hourlyStepsDao(): HourlyStepsDao
    abstract fun sensorCheckpointDao(): SensorCheckpointDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS hourly_steps " +
                        "(date TEXT NOT NULL, hour INTEGER NOT NULL, steps INTEGER NOT NULL, PRIMARY KEY(date, hour))"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sensor_checkpoint ADD COLUMN lastEventElapsedMs INTEGER NOT NULL DEFAULT -1"
                )
            }
        }

        @Volatile
        private var instance: AdimSayarDatabase? = null

        fun getInstance(context: Context): AdimSayarDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdimSayarDatabase::class.java,
                    "adim_sayar.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { instance = it }
            }
    }
}
