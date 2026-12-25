package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SavingEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ChallengeDatabase : RoomDatabase() {
    abstract fun savingDao(): SavingDao

    companion object {
        @Volatile
        private var INSTANCE: ChallengeDatabase? = null

        fun getInstance(context: Context): ChallengeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChallengeDatabase::class.java,
                    "challenge_365.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
