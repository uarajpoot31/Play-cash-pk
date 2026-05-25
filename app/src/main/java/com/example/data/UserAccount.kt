package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_account")
data class UserAccount(
    @PrimaryKey val id: String = "primary_user", // Simplifies single user local flow / multi-user simulation
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val balance: Double = 0.0, // PKR
    val referralCode: String = "CP9981",
    val referredBy: String = "",
    val isBanned: Boolean = false,
    val dailyStreak: Int = 0,
    val lastCheckInTime: Long = 0L,
    val role: String = "USER", // "USER" or "ADMIN"
    val adsWatchedToday: Int = 0,
    val spinsPlayedToday: Int = 0,
    val scratchesCompletedToday: Int = 0,
    val lastResetDate: Long = 0L // To manage daily limits
)
