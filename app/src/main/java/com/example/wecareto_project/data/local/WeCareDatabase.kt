package com.example.wecareto_project.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [ResourceEntity::class], version = 2, exportSchema = true)
abstract class WeCareDatabase : RoomDatabase() {
    abstract fun resourceDao(): ResourceDao
}

// Keep existing saved resources when adding the optional coordinate columns.
val LOCATION_MIGRATION = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE resources ADD COLUMN latitude REAL")
        db.execSQL("ALTER TABLE resources ADD COLUMN longitude REAL")
    }
}
