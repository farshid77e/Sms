package com.smsnova.messenger.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.worker.ScheduledSmsWorker
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val db = (context.applicationContext as SMSNovaApp).database
        val now = System.currentTimeMillis()
        // Read scheduled messages on IO thread via goAsync
        val pendingResult = goAsync()
        Thread {
            try {
                val scheduled = runBlocking { try { db.messageDao().getScheduledOnce() } catch (e: Exception) { emptyList() } }
                scheduled.forEach { msg ->
                    if (msg.status != 0) return@forEach
                    val ts = msg.scheduledTimestamp ?: return@forEach
                    if (ts <= now) return@forEach
                    val delay = ts - now
                    val data = workDataOf("messageId" to msg.id, "address" to msg.address, "body" to msg.body)
                    val request = OneTimeWorkRequestBuilder<ScheduledSmsWorker>()
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .setInputData(data)
                        .build()
                    WorkManager.getInstance(context).enqueueUniqueWork("scheduled_msg_${msg.id}", androidx.work.ExistingWorkPolicy.KEEP, request)
                    try {
                        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        val i = Intent(context, ScheduledSmsWorker::class.java)
                        val pi = PendingIntent.getBroadcast(context, msg.id.toInt(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ts, pi)
                        } else {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ts, pi)
                        }
                    } catch (e: Exception) { android.util.Log.e("SMSNova", "boot alarm failed", e) }
                }
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
