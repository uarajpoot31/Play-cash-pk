package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transaction_record")
data class TransactionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "DAILY_REWARD", "AD_WATCH", "SPIN_WHEEL", "SCRATCH_CARD", "GAME", "TASK", "REFERRAL", "SIGNUP", "WITHDRAWAL"
    val amount: Double, // Negative for withdrawals
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "COMPLETED" // "COMPLETED", "PENDING", "REJECTED"
)
