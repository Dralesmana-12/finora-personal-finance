package com.finora.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.CategoryDao
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.entities.AccountEntity
import com.finora.app.data.local.entities.CategoryEntity
import com.finora.app.data.local.entities.PendingOperationEntity
import com.finora.app.data.local.entities.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        PendingOperationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FinoraDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun pendingOperationDao(): PendingOperationDao
}
