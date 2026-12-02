package com.example.metersapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.metersapp.data.dao.MeterDao
import com.example.metersapp.data.dao.MeterObjectDao
import com.example.metersapp.data.dao.ReadingDao
import com.example.metersapp.data.dao.TariffDao
import com.example.metersapp.data.entity.Meter
import com.example.metersapp.data.entity.MeterObject
import com.example.metersapp.data.entity.Reading
import com.example.metersapp.data.entity.Tariff

@Database(
    entities = [MeterObject::class, Meter::class, Reading::class, Tariff::class],
    version = 4, // <-- Подняли версию с 3 до 4
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun meterObjectDao(): MeterObjectDao
    abstract fun meterDao(): MeterDao
    abstract fun readingDao(): ReadingDao
    abstract fun tariffDao(): TariffDao // <-- Добавили DAO

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Миграция 2 -> 3 (добавление тарифов в саму карточку счётчика, было раньше)
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meters ADD COLUMN tariff REAL")
                db.execSQL("ALTER TABLE meters ADD COLUMN tariffNight REAL")
            }
        }

        // Миграция 3 -> 4 (создание новой таблицы tariffs)
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `tariffs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `meterId` INTEGER NOT NULL, 
                        `dateFrom` INTEGER NOT NULL, 
                        `rate` REAL NOT NULL, 
                        `rateNight` REAL, 
                        FOREIGN KEY(`meterId`) REFERENCES `meters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE 
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tariffs_meterId` ON `tariffs` (`meterId`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meters.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4) // <-- Подключили обе миграции
                    .fallbackToDestructiveMigration(dropAllTables = true) // На всякий случай
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}