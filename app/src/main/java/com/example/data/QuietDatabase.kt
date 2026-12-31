package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AppRuleEntity::class, DndEventLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QuietDatabase : RoomDatabase() {
    abstract fun appRuleDao(): AppRuleDao
    abstract fun dndEventLogDao(): DndEventLogDao

    companion object {
        @Volatile
        private var INSTANCE: QuietDatabase? = null

        fun getInstance(context: Context): QuietDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuietDatabase::class.java,
                    "quiet_app.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
