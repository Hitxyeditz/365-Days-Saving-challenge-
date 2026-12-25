package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingDao {

    @Query("SELECT * FROM saving_entries ORDER BY savedAtMillis DESC, amount DESC")
    fun observeAllEntries(): Flow<List<SavingEntryEntity>>

    @Query("SELECT * FROM saving_entries ORDER BY savedAtMillis DESC, amount DESC")
    suspend fun getAllEntriesOnce(): List<SavingEntryEntity>

    @Query("SELECT * FROM saving_entries WHERE amount = :amount LIMIT 1")
    suspend fun getByAmount(amount: Int): SavingEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: SavingEntryEntity)

    @Query("DELETE FROM saving_entries WHERE amount = :amount")
    suspend fun deleteByAmount(amount: Int): Int

    @Query("DELETE FROM saving_entries")
    suspend fun deleteAll()
}
