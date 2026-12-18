package com.smsnova.messenger.worker

import com.smsnova.messenger.ui.designsystem.NovaText

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ScheduledSmsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val messageId = inputData.getLong("messageId", -1)
        val address = inputData.getString("address") ?: return@withContext Result.failure()
        val body = inputData.getString("body") ?: return@withContext Result.failure()
        val db = (applicationContext as SMSNovaApp).database
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                applicationContext.getSystemService(android.telephony.SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                android.telephony.SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(body)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(address, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(address, null, body, null, null)
            }
            val msg = db.messageDao().getById(messageId)
            if (msg != null) {
                db.messageDao().update(msg.copy(status = 1, scheduledTimestamp = null))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel("scheduled_messages", "Scheduled messages", NotificationManager.IMPORTANCE_HIGH)
                nm.createNotificationChannel(ch)
            }
            val n = NotificationCompat.Builder(applicationContext, "scheduled_messages")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("پیام زمان‌بندی‌شده ارسال شد")
                .setContentText(address)
                .build()
            nm.notify(messageId.toInt().coerceAtLeast(1), n)
            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "scheduled send failed", e)
            val n2 = NotificationCompat.Builder(applicationContext, "scheduled_messages")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("ارسال زمان‌بندی‌شده ناموفق")
                .setContentText(e.message ?: address)
                .build()
            nm.notify(messageId.toInt().coerceAtLeast(1) + 1000, n2)
            Result.retry()
        }
    }
}
