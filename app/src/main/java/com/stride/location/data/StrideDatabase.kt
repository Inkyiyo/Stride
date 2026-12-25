package com.stride.location.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SavedRouteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StrideDatabase : RoomDatabase() {

    abstract fun savedRouteDao(): SavedRouteDao

    companion object {
        @Volatile
        private var INSTANCE: StrideDatabase? = null

        fun getInstance(context: Context): StrideDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrideDatabase::class.java,
                    "stride_routes.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
