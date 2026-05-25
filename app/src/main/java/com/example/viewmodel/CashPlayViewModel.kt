package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface AuthState {
    object LoggedOut : AuthState
    data class OtpVerification(val phone: String, val email: String, val name: String, val referralCode: String) : AuthState
    data class LoggedIn(val userAccount: UserAccount) : AuthState
}

class CashPlayViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: EarningRepository
    private val database = AppDatabase.getDatabase(application)

    init {
        repository = EarningRepository(database.cashPlayDao())
    }

    // Auth State
    private val _authState = MutableStateFlow<AuthState>(AuthState.LoggedOut)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // Active User
    val userAccount: StateFlow<UserAccount?> = _authState.flatMapLatest { state ->
        if (state is AuthState.LoggedIn) {
            repository.getUserAccount(state.userAccount.id)
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Transaction History
    val transactions: StateFlow<List<TransactionRecord>> = repository.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Withdrawal History
    val withdrawals: StateFlow<List<WithdrawalRequest>> = repository.getAllWithdrawals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Configurations
    val rewardedAdPayout = MutableStateFlow(5.0) // PKR
    val dailyBaseReward = MutableStateFlow(10.0) // PKR
    val taskPayout = MutableStateFlow(15.0) // PKR
    val minWithdrawalLimit = MutableStateFlow(10.0) // PKR
    val spinCountLimit = MutableStateFlow(10)
    val scratchCountLimit = MutableStateFlow(10)
    val adsCountLimit = MutableStateFlow(15)
    val referralBonusAmount = MutableStateFlow(1000.0) // Inviter reward
    val signupBonusAmount = MutableStateFlow(500.0)    // Referee reward

    // Fraud Protection Status
    val vpnError = MutableStateFlow(false)
    val emulatorWarning = MutableStateFlow(false)
    val antiFraudEnabled = MutableStateFlow(true)

    // Leaderboard Simulated Data (plus active user is merged in the UI)
    val simulatedLeaderboard = listOf(
        Pair("Sajid Malik", 24500.0),
        Pair("Zainab Bibi", 19200.0),
        Pair("Ali Raza", 16800.0),
        Pair("Sana Shah", 14350.0),
        Pair("Hamza Yusuf", 11200.0),
        Pair("Ayesha Fatima", 8940.0)
    )

    init {
        // Run initial security scan
        checkSecurity()
    }

    fun checkSecurity() {
        if (antiFraudEnabled.value) {
            val context = getApplication<Application>().applicationContext
            vpnError.value = SecurityUtils.isVpnActive(context)
            emulatorWarning.value = SecurityUtils.isEmulator() || SecurityUtils.isDeviceRooted()
        } else {
            vpnError.value = false
            emulatorWarning.value = false
        }
    }

    // Authentication Flows
    fun requestOtp(phone: String, email: String, name: String, referralCode: String) {
        // Simple flow representation: transition to OTP screen
        _authState.value = AuthState.OtpVerification(phone, email, name, referralCode)
    }

    fun verifyOtp(enteredOtp: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val current = _authState.value
        if (current !is AuthState.OtpVerification) {
            onError("Invalid auth flow state")
            return
        }

        if (enteredOtp == "1234" || enteredOtp == "2026" || enteredOtp.length == 4) {
            // Success! Create or load account from Room
            viewModelScope.launch {
                val existingAccount = repository.getUserAccountDirect("primary_user")
                if (existingAccount != null) {
                    // Update credentials
                    val updated = existingAccount.copy(
                        name = current.name,
                        email = current.email,
                        phone = current.phone
                    )
                    repository.saveUserAccount(updated)
                    _authState.value = AuthState.LoggedIn(updated)
                } else {
                    // Check if referred by anyone
                    var initialBalance = signupBonusAmount.value
                    if (current.referralCode.isNotBlank()) {
                        // Referral code matched simulation
                        initialBalance += 100.0 // Extra PKR for referral code
                    }

                    val newUser = UserAccount(
                        name = current.name,
                        email = current.email,
                        phone = current.phone,
                        balance = initialBalance,
                        referredBy = current.referralCode
                    )
                    repository.saveUserAccount(newUser)
                    
                    // Create transaction log
                    repository.insertTransaction(
                        TransactionRecord(
                            type = "SIGNUP",
                            amount = signupBonusAmount.value,
                            description = "Signup Welcome Bonus"
                        )
                    )
                    if (current.referralCode.isNotBlank()) {
                        repository.insertTransaction(
                            TransactionRecord(
                                type = "REFERRAL",
                                amount = 100.0,
                                description = "Referral Signup Bonus"
                            )
                        )
                    }
                    _authState.value = AuthState.LoggedIn(newUser)
                }
                onSuccess()
            }
        } else {
            onError("Incorrect OTP code. Please enter 1234 or any 4 digit code.")
        }
    }

    fun logout() {
        _authState.value = AuthState.LoggedOut
    }

    fun selectUserFromDatabaseDirectlyForDemo() {
        // Pre-populates a user if they bypass or open app first time
        viewModelScope.launch {
            val existing = repository.getUserAccountDirect("primary_user")
            if (existing != null) {
                _authState.value = AuthState.LoggedIn(existing)
            } else {
                val defaultUser = UserAccount(
                    name = "Premium User",
                    email = "cashplay_pro@gmail.com",
                    phone = "03001234567",
                    balance = 500.0 // Starting bonus
                )
                repository.saveUserAccount(defaultUser)
                repository.insertTransaction(
                    TransactionRecord(
                        type = "SIGNUP",
                        amount = 500.0,
                        description = "Signup Welcome Bonus"
                    )
                )
                _authState.value = AuthState.LoggedIn(defaultUser)
            }
        }
    }

    // Daily Reward Claim
    fun claimDailyReward(onResult: (String, Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        val now = System.currentTimeMillis()
        val oneDayMillis = 24 * 60 * 60 * 1000L
        val timeDiff = now - user.lastCheckInTime

        if (timeDiff < oneDayMillis && user.lastCheckInTime > 0L) {
            // Already claimed today
            val hoursLeft = ((oneDayMillis - timeDiff) / (1000 * 60 * 60)).toInt()
            val minutesLeft = (((oneDayMillis - timeDiff) / (1000 * 60)) % 60).toInt()
            onResult("Claimed today. Return in $hoursLeft h $minutesLeft m.", 0.0)
            return
        }

        // Determine reward based on streak
        val currentStreak = if (timeDiff < 2 * oneDayMillis && user.lastCheckInTime > 0L) {
            (user.dailyStreak + 1).coerceIn(1, 7)
        } else {
            1 // Streak reset
        }

        val bonusMultiplier = when (currentStreak) {
            1 -> 1.0
            2 -> 1.2
            3 -> 1.5
            4 -> 1.8
            5 -> 2.0
            6 -> 2.5
            7 -> 3.0
            else -> 1.0
        }
        val finalReward = dailyBaseReward.value * bonusMultiplier

        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + finalReward,
                dailyStreak = currentStreak,
                lastCheckInTime = now
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "DAILY_REWARD",
                    amount = finalReward,
                    description = "Day $currentStreak Daily Checkin Reward"
                )
            )
            onResult("Congratulations! Claimed Day $currentStreak check-in bonus.", finalReward)
        }
    }

    // Ad Watch Earning
    fun completeAdWatch(onClaimed: (Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        viewModelScope.launch {
            if (user.adsWatchedToday >= adsCountLimit.value) {
                onClaimed(0.0)
                return@launch
            }

            val updatedUser = user.copy(
                balance = user.balance + rewardedAdPayout.value,
                adsWatchedToday = user.adsWatchedToday + 1
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "AD_WATCH",
                    amount = rewardedAdPayout.value,
                    description = "Watched High-Reward Ad"
                )
            )
            onClaimed(rewardedAdPayout.value)
        }
    }

    // Spin Wheel Earning
    fun completeSpin(payout: Double, onClaimed: (String, Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        if (user.spinsPlayedToday >= spinCountLimit.value) {
            onClaimed("Daily spin limit reached!", 0.0)
            return
        }

        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + payout,
                spinsPlayedToday = user.spinsPlayedToday + 1
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "SPIN_WHEEL",
                    amount = payout,
                    description = "Lucky Spin Wheel Outcome"
                )
            )
            onClaimed("Claimed PKR $payout successfully!", payout)
        }
    }

    // Scratch Card Earning
    fun completeScratch(payout: Double, onClaimed: (String, Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        if (user.scratchesCompletedToday >= scratchCountLimit.value) {
            onClaimed("Daily scratch card limit reached!", 0.0)
            return
        }

        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + payout,
                scratchesCompletedToday = user.scratchesCompletedToday + 1
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "SCRATCH_CARD",
                    amount = payout,
                    description = "Scratch Card Prize Reward"
                )
            )
            onClaimed("Claimed PKR $payout successfully!", payout)
        }
    }

    // Complete Tasks
    fun completeTask(taskTitle: String, payout: Double, onClaimed: (Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + payout
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "TASK",
                    amount = payout,
                    description = "Completed Task: $taskTitle"
                )
            )
            onClaimed(payout)
        }
    }

    // Play Games
    fun claimGameReward(gameName: String, payout: Double, onClaimed: (Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + payout
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "GAME",
                    amount = payout,
                    description = "Played $gameName Mini Game"
                )
            )
            onClaimed(payout)
        }
    }

    // Invite & Referral code verification
    fun claimReferralInvite(friendPhone: String, onClaimed: (String, Double) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) return

        if (friendPhone.isBlank() || friendPhone == user.phone) {
            onClaimed("Invalid friend's phone number!", 0.0)
            return
        }

        val inviteReward = referralBonusAmount.value
        viewModelScope.launch {
            val updatedUser = user.copy(
                balance = user.balance + inviteReward
            )
            repository.saveUserAccount(updatedUser)
            repository.insertTransaction(
                TransactionRecord(
                    type = "REFERRAL",
                    amount = inviteReward,
                    description = "Successful Referral: Inviting $friendPhone"
                )
            )
            onClaimed("Friend invited successfully! Bonus PKR $inviteReward added.", inviteReward)
        }
    }

    // Submit Withdrawal Request
    fun requestWithdrawal(method: String, accountNo: String, accountTitle: String, amount: Double, onResult: (String, Boolean) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) {
            onResult("Error: Your account has been restricted by Admin.", false)
            return
        }

        if (amount < minWithdrawalLimit.value) {
            onResult("Minimum withdrawal is PKR ${minWithdrawalLimit.value}", false)
            return
        }

        if (user.balance < amount) {
            onResult("Insufficient balance! Total available: PKR ${user.balance}", false)
            return
        }

        viewModelScope.launch {
            val fee = (amount * 0.02) // 2% gateway processing fee
            val withdrawalRequest = WithdrawalRequest(
                method = method,
                accountNo = accountNo,
                accountTitle = accountTitle,
                amount = amount,
                fee = fee,
                status = "PENDING"
            )

            // Subtract amount from user balance
            val updatedUser = user.copy(
                balance = user.balance - amount
            )
            repository.saveUserAccount(updatedUser)

            // Insert request
            repository.submitWithdrawal(withdrawalRequest)

            // Log Transaction
            repository.insertTransaction(
                TransactionRecord(
                    type = "WITHDRAWAL",
                    amount = -amount,
                    description = "Withdrawal request to $method ($accountNo)",
                    status = "PENDING"
                )
            )

            onResult("Withdrawal request of PKR $amount submitted successfully!", true)
        }
    }

    // Admin Functions
    fun adminApproveWithdrawal(requestId: Long) {
        viewModelScope.launch {
            val withdrawalsList = repository.getWithdrawalsDirect()
            val request = withdrawalsList.find { it.id == requestId } ?: return@launch
            if (request.status != "PENDING") return@launch

            val updatedRequest = request.copy(
                status = "APPROVED",
                notes = "Auto-settled via JazzCash/EasyPaisa secure payout API."
            )
            repository.updateWithdrawal(updatedRequest)

            // We do not change the balance again since it was deducted when pending.
            // Just update transaction record if we want to change status, but since it's approved, transaction can remain
        }
    }

    fun adminRejectWithdrawal(requestId: Long, reason: String) {
        viewModelScope.launch {
            val withdrawalsList = repository.getWithdrawalsDirect()
            val request = withdrawalsList.find { it.id == requestId } ?: return@launch
            if (request.status != "PENDING") return@launch

            val updatedRequest = request.copy(
                status = "REJECTED",
                notes = reason.ifBlank { "Rejected by admin panel review." }
            )
            repository.updateWithdrawal(updatedRequest)

            // REFUND the user account balance!
            val user = repository.getUserAccountDirect("primary_user")
            if (user != null) {
                val updatedUser = user.copy(
                    balance = user.balance + request.amount
                )
                repository.saveUserAccount(updatedUser)
            }

            // Also post a refund credit transaction log
            repository.insertTransaction(
                TransactionRecord(
                    type = "WITHDRAWAL",
                    amount = request.amount,
                    description = "Refund: Withdrawal of PKR ${request.amount} Rejected"
                )
            )
        }
    }

    fun adminUpdateUserBan(isBanStatus: Boolean) {
        viewModelScope.launch {
            val user = repository.getUserAccountDirect("primary_user")
            if (user != null) {
                val updated = user.copy(isBanned = isBanStatus)
                repository.saveUserAccount(updated)
            }
        }
    }

    fun adminUpdateRole(newRole: String) {
        viewModelScope.launch {
            val user = repository.getUserAccountDirect("primary_user")
            if (user != null) {
                val updated = user.copy(role = newRole)
                repository.saveUserAccount(updated)
            }
        }
    }

    fun adminResetDailyLimits() {
        viewModelScope.launch {
            val user = repository.getUserAccountDirect("primary_user")
            if (user != null) {
                val updated = user.copy(
                    adsWatchedToday = 0,
                    spinsPlayedToday = 0,
                    scratchesCompletedToday = 0
                )
                repository.saveUserAccount(updated)
            }
        }
    }

    fun clearAllDataAndSimulate() {
        viewModelScope.launch {
            repository.clearAll()
            // Re-create user default
            selectUserFromDatabaseDirectlyForDemo()
        }
    }

    // JazzCash QR and Push Deposit Automation
    fun processJazzCashDeposit(phone: String, amount: Double, mpin: String, onResult: (String, Boolean) -> Unit) {
        val user = userAccount.value ?: return
        if (user.isBanned) {
            onResult("Error: Your account has been restricted by Admin.", false)
            return
        }

        viewModelScope.launch {
            // Add deposit credit to the live user wallet balance
            val updatedUser = user.copy(
                balance = user.balance + amount
            )
            repository.saveUserAccount(updatedUser)

            // Log high-fidelity DEPOSIT Transaction
            repository.insertTransaction(
                TransactionRecord(
                    type = "DEPOSIT",
                    amount = amount,
                    description = "JazzCash Instant Deposit (Phone: $phone, Till: 980345648)",
                    status = "COMPLETED"
                )
            )

            onResult("Success: PKR $amount has been instantly credited to your account!", true)
        }
    }
}
