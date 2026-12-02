package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TremorLogEntity::class, QuakeEventEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SeismicDatabase : RoomDatabase() {
    abstract fun seismicDao(): SeismicDao

    companion object {
        @Volatile
        private var INSTANCE: SeismicDatabase? = null

        fun getInstance(context: Context): SeismicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SeismicDatabase::class.java,
                    "tarakan_seismic.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
