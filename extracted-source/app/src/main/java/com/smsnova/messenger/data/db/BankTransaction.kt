package com.smsnova.messenger.data.db


import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bank_tx",
    indices = [Index("threadId"), Index("messageId", unique = true)],
)
data class BankTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val threadId: Long,
    val direction: String,
    val amount: Long? = null,
    val currency: String = "ریال",
    val balance: Long? = null,
    val card: String? = null,
    val account: String? = null,
    val merchant: String? = null,
    val dateTime: String? = null,
    val bankName: String? = null,
    val rawBody: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)