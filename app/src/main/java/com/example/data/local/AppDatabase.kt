package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [GameEntity::class, MappingProfileEntity::class, ControlNodeEntity::class],
  version = 2,
  exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun mappingDao(): MappingDao

  companion object {
    @Volatile
    private var instance: AppDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS games (
            packageName TEXT NOT NULL PRIMARY KEY,
            name TEXT NOT NULL,
            isBuiltIn INTEGER NOT NULL,
            addedAt INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          "INSERT OR IGNORE INTO games (packageName, name, isBuiltIn, addedAt) VALUES ('com.dts.freefireth', 'Free Fire', 1, ${System.currentTimeMillis()})"
        )
        db.execSQL(
          "ALTER TABLE mapping_profiles ADD COLUMN gamePackage TEXT NOT NULL DEFAULT 'com.dts.freefireth'"
        )
        db.execSQL(
          "ALTER TABLE mapping_profiles ADD COLUMN gameName TEXT NOT NULL DEFAULT 'Free Fire'"
        )
      }
    }

    fun getInstance(context: Context): AppDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "keystrike_mapper.db"
        ).addMigrations(MIGRATION_1_2)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { instance = it }
      }
    }
  }
}
