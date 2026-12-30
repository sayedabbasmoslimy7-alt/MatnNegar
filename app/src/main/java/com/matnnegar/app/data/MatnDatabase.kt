package com.matnnegar.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DocumentEntity::class, DocumentRevisionEntity::class, AppSettingEntity::class], version = 3, exportSchema = true)
abstract class MatnDatabase : RoomDatabase() {
    abstract fun documents(): DocumentDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS document_revisions (id TEXT NOT NULL, documentId TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, timestamp INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_document_revisions_documentId_timestamp ON document_revisions(documentId, timestamp)"
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS app_settings (settingKey TEXT NOT NULL, value TEXT NOT NULL, PRIMARY KEY(settingKey))")
            }
        }

        @Volatile private var INSTANCE: MatnDatabase? = null
        fun get(context: Context): MatnDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, MatnDatabase::class.java, "matnnegar.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
        }
    }
}
