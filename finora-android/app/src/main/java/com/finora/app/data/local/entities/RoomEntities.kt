package com.finora.app.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_accounts")
data class AccountEntity(
    @PrimaryKey val accountId: String,
    val accountName: String,
    val accountType: String,
    val initialBalance: Long,
    val currentBalance: Long,
    val isActive: Boolean
)

@Entity(tableName = "cached_categories")
data class CategoryEntity(
    @PrimaryKey val categoryId: String,
    val categoryName: String,
    val categoryType: String,
    val colorHex: String,
    val icon: String,
    val isActive: Boolean
)

@Entity(tableName = "cached_transactions")
data class TransactionEntity(
    @PrimaryKey val transactionId: String,
    val transactionDate: String,
    val transactionType: String,
    val categoryId: String,
    val accountId: String,
    val amount: Long,
    val description: String,
    val referenceId: String,
    val status: String
)

@Entity(tableName = "pending_operations")
data class PendingOperationEntity(
    @PrimaryKey val operationId: String,
    val idempotencyKey: String,
    val actionType: String,
    val payloadJson: String,
    val status: String, // pending | failed
    val createdAtIso: String,
    val retryCount: Int = 0,
    val lastError: String? = null
)
