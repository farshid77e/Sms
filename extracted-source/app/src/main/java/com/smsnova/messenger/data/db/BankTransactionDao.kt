package com.smsnova.messenger.data.db


import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Upsert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BankTransactionDao {
    @Upsert
    suspend fun upsert(tx: BankTransaction): Long

    @Query("SELECT * FROM bank_tx ORDER BY createdAt DESC")
    fun getAll(): Flow<List<BankTransaction>>

    @Query("SELECT * FROM bank_tx WHERE threadId=:threadId ORDER BY createdAt DESC")
    fun getForThread(threadId: Long): Flow<List<BankTransaction>>

    @Query("SELECT COUNT(*) FROM bank_tx")
    suspend fun count(): Int
}
