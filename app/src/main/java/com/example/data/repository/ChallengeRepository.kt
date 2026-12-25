package com.example.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.SavingDao
import com.example.data.local.SavingEntryEntity
import com.example.util.ChallengeConstants
import kotlinx.coroutines.flow.Flow

sealed interface SaveResult {
    data object Success : SaveResult
    data object AlreadySaved : SaveResult
    data object InvalidAmount : SaveResult
    data class Error(val message: String) : SaveResult
}

class ChallengeRepository(private val savingDao: SavingDao) {

    val allEntries: Flow<List<SavingEntryEntity>> = savingDao.observeAllEntries()

    suspend fun getAllEntriesOnce(): List<SavingEntryEntity> = savingDao.getAllEntriesOnce()

    suspend fun saveAmount(
        amount: Int,
        savedAtMillis: Long,
        note: String = ""
    ): SaveResult {
        if (amount !in ChallengeConstants.MIN_AMOUNT..ChallengeConstants.MAX_AMOUNT) {
            return SaveResult.InvalidAmount
        }
        val existing = savingDao.getByAmount(amount)
        if (existing != null) {
            return SaveResult.AlreadySaved
        }
        return try {
            savingDao.insertEntry(
                SavingEntryEntity(
                    amount = amount,
                    savedAtMillis = savedAtMillis,
                    note = note.trim().take(120),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            SaveResult.Success
        } catch (_: SQLiteConstraintException) {
            SaveResult.AlreadySaved
        } catch (e: Exception) {
            SaveResult.Error(e.message ?: "Unable to save entry")
        }
    }

    suspend fun undoAmount(amount: Int): Boolean {
        return savingDao.deleteByAmount(amount) > 0
    }

    suspend fun resetAll() {
        savingDao.deleteAll()
    }
}
