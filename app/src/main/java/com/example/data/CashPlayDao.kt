package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CashPlayDao {
    @Query("SELECT * FROM user_account WHERE id = :userId LIMIT 1")
    fun getUserAccount(userId: String): Flow<UserAccount?>

    @Query("SELECT * FROM user_account WHERE id = :userId LIMIT 1")
    suspend fun getUserAccountDirect(userId: String): UserAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUser(user: UserAccount)

    @Update
    suspend fun updateUser(user: UserAccount)

    @Query("SELECT * FROM transaction_record ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionRecord)

    @Query("SELECT * FROM withdrawal_requests ORDER BY timestamp DESC")
    fun getAllWithdrawals(): Flow<List<WithdrawalRequest>>

    @Query("SELECT * FROM withdrawal_requests WHERE status = :status ORDER BY timestamp DESC")
    fun getWithdrawalsByStatus(status: String): Flow<List<WithdrawalRequest>>

    @Query("SELECT * FROM withdrawal_requests ORDER BY timestamp DESC")
    suspend fun getWithdrawalsDirect(): List<WithdrawalRequest>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithdrawal(withdrawal: WithdrawalRequest): Long

    @Update
    suspend fun updateWithdrawal(withdrawal: WithdrawalRequest)

    @Query("DELETE FROM transaction_record")
    suspend fun clearTransactions()

    @Query("DELETE FROM withdrawal_requests")
    suspend fun clearWithdrawals()

    @Query("DELETE FROM user_account")
    suspend fun clearUser()
}
