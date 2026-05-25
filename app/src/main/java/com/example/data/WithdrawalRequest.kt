package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "withdrawal_requests")
data class WithdrawalRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val method: String, // "JazzCash" or "EasyPaisa"
    val accountNo: String,
    val accountTitle: String,
    val amount: Double,
    val fee: Double = 0.0,
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "" // Rejection reason, or admin message
)
