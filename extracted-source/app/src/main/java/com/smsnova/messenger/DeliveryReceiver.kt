package com.smsnova.messenger


import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.room.Room
import com.smsnova.messenger.data.db.AppDatabase
import com.smsnova.messenger.data.db.Message
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DeliveryReceiver : BroadcastReceiver() {
    companion object {
        const val TAG = "SMSNova"
        const val ACTION_SENT = "com.smsnova.messenger.SMS_SENT"
        const val ACTION_STATUS = "com.smsnova.messenger.SMS_STATUS"
        const val EXTRA_MESSAGE_ID = "messageId"

        fun errorCode(code: Int): String = when (code) {
            Activity.RESULT_OK -> "OK"
            1 /* RESULT_ERROR_GENERIC_FAILURE */ -> "Generic failure"
            2 /* NO_SERVICE */ -> "No service"
            3 /* NULL_PDU */ -> "Null PDU"
            4 /* RADIO_OFF */ -> "Radio off"
            5 /* LIMIT_EXCEEDED */ -> "Limit exceeded"
            else -> "Error $code"
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        if (messageId <= 0) {
            Log.w(TAG, "DeliveryReceiver: missing messageId for ${intent.action}")
            return
        }
        // Capture resultCode synchronously BEFORE goAsync(): after goAsync() the
        // receiver's resultCode can resolve to the default (0) instead of the
        // real result.
        val resultCode = this.resultCode
        val pendingResult = goAsync()
        Log.d(TAG, "DeliveryReceiver action=${intent.action} messageId=$messageId resultCode=$resultCode")
        val appContext = context.applicationContext
        val db = (appContext as? SMSNovaApp)?.database ?: Room.databaseBuilder(
            appContext, AppDatabase::class.java, "smsnova.db"
        ).addMigrations(com.smsnova.messenger.data.db.MIGRATION_4_5, com.smsnova.messenger.data.db.MIGRATION_5_6, com.smsnova.messenger.data.db.MIGRATION_6_7, com.smsnova.messenger.data.db.MIGRATION_7_8, com.smsnova.messenger.data.db.MIGRATION_8_9, com.smsnova.messenger.data.db.MIGRATION_9_10, com.smsnova.messenger.data.db.MIGRATION_10_11, com.smsnova.messenger.data.db.MIGRATION_11_12).build()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val msg = db.messageDao().getById(messageId) ?: run {
                    Log.w(TAG, "DeliveryReceiver: message $messageId not found")
                    return@launch
                }
                when (intent.action) {
                    ACTION_SENT -> {
                        if (resultCode == Activity.RESULT_OK) {
                            val sent = (msg.partsSent + 1).coerceAtMost(msg.partsTotal.coerceAtLeast(1))
                            val status = if (sent >= msg.partsTotal.coerceAtLeast(1)) 1 else 0
                            db.messageDao().update(msg.copy(partsSent = sent, status = status))
                            Log.d(TAG, "DeliveryReceiver: sent parts=$sent/${msg.partsTotal} status=$status")
                        } else {
                            db.messageDao().update(msg.copy(status = 3, errorMessage = errorCode(resultCode)))
                            Log.w(TAG, "DeliveryReceiver: send failed ${errorCode(resultCode)}")
                        }
                    }
                    ACTION_STATUS -> {
                        if (resultCode == Activity.RESULT_OK) {
                            val delivered = (msg.partsDelivered + 1).coerceAtMost(msg.partsTotal.coerceAtLeast(1))
                            val status = if (delivered >= msg.partsTotal.coerceAtLeast(1)) 2 else msg.status
                            db.messageDao().update(
                                msg.copy(
                                    partsDelivered = delivered,
                                    status = status,
                                    deliveredAt = if (status == 2) System.currentTimeMillis() else msg.deliveredAt,
                                )
                            )
                            Log.d(TAG, "DeliveryReceiver: delivered parts=$delivered/${msg.partsTotal} status=$status")
                        } else if (resultCode != Activity.RESULT_OK && resultCode != 0) {
                            db.messageDao().update(msg.copy(status = 3, errorMessage = errorCode(resultCode)))
                            Log.w(TAG, "DeliveryReceiver: delivery failed ${errorCode(resultCode)}")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "DeliveryReceiver failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}