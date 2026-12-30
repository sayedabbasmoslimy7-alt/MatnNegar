package com.matnnegar.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DocumentEntity::class], version = 1, exportSchema = true)
abstract class MatnDatabase : RoomDatabase() {
    abstract fun documents(): DocumentDao

    companion object {
        @Volatile private var INSTANCE: MatnDatabase? = null
        fun get(context: Context): MatnDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, MatnDatabase::class.java, "matnnegar.db"
            ).build().also { INSTANCE = it }
        }
    }
}
