package com.finora.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.finora.app.data.local.entities.AccountEntity
import com.finora.app.data.local.entities.CategoryEntity
import com.finora.app.data.local.entities.PendingOperationEntity
import com.finora.app.data.local.entities.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM cached_accounts WHERE isActive = 1 ORDER BY accountName ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM cached_accounts WHERE isActive = 1")
    suspend fun getActiveAccounts(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(accounts: List<AccountEntity>)

    @Query("DELETE FROM cached_accounts")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM cached_categories WHERE isActive = 1 ORDER BY categoryName ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM cached_categories WHERE isActive = 1 ORDER BY categoryName ASC")
    suspend fun getActiveCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM cached_categories")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM cached_transactions ORDER BY transactionDate DESC LIMIT :limit")
    fun observeRecentTransactions(limit: Int = 20): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM cached_transactions ORDER BY transactionDate DESC LIMIT :limit")
    suspend fun getRecentTransactions(limit: Int = 20): List<TransactionEntity>

    @Query("SELECT * FROM cached_transactions ORDER BY transactionDate DESC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM cached_transactions WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getById(transactionId: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(transactions: List<TransactionEntity>)

    @Query("DELETE FROM cached_transactions WHERE transactionId = :transactionId")
    suspend fun deleteById(transactionId: String)

    @Query("DELETE FROM cached_transactions")
    suspend fun clearAll()
}

@Dao
interface PendingOperationDao {
    @Query("SELECT COUNT(*) FROM pending_operations WHERE status = 'pending'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_operations WHERE status = 'pending' ORDER BY createdAtIso ASC")
    suspend fun getPendingOperations(): List<PendingOperationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(operation: PendingOperationEntity)

    @Query("UPDATE pending_operations SET retryCount = retryCount + 1, lastError = :error WHERE operationId = :operationId")
    suspend fun updateFailure(operationId: String, error: String)

    @Query("DELETE FROM pending_operations WHERE operationId = :operationId")
    suspend fun deleteById(operationId: String)
}
