package com.example.data

import kotlinx.coroutines.flow.Flow

class EarningRepository(private val dao: CashPlayDao) {

    fun getUserAccount(userId: String): Flow<UserAccount?> = dao.getUserAccount(userId)

    suspend fun getUserAccountDirect(userId: String): UserAccount? = dao.getUserAccountDirect(userId)

    suspend fun saveUserAccount(user: UserAccount) {
        dao.insertOrUpdateUser(user)
    }

    fun getAllTransactions(): Flow<List<TransactionRecord>> = dao.getAllTransactions()

    suspend fun insertTransaction(transaction: TransactionRecord) {
        dao.insertTransaction(transaction)
    }

    fun getAllWithdrawals(): Flow<List<WithdrawalRequest>> = dao.getAllWithdrawals()

    fun getWithdrawalsByStatus(status: String): Flow<List<WithdrawalRequest>> = dao.getWithdrawalsByStatus(status)

    suspend fun getWithdrawalsDirect(): List<WithdrawalRequest> = dao.getWithdrawalsDirect()

    suspend fun submitWithdrawal(withdrawal: WithdrawalRequest): Long {
        return dao.insertWithdrawal(withdrawal)
    }

    suspend fun updateWithdrawal(withdrawal: WithdrawalRequest) {
        dao.updateWithdrawal(withdrawal)
    }

    suspend fun clearAll() {
        dao.clearTransactions()
        dao.clearWithdrawals()
        dao.clearUser()
    }
}
