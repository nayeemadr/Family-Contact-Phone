package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [CallHistoryEntity::class, ContactEntity::class, RecordingEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun callHistoryDao(): CallHistoryDao
  abstract fun contactDao(): ContactDao
  abstract fun recordingDao(): RecordingDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "sip_dialer_db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
