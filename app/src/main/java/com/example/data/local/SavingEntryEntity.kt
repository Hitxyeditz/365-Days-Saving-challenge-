package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saving_entries")
data class SavingEntryEntity(
    @PrimaryKey val amount: Int,
    val savedAtMillis: Long,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
