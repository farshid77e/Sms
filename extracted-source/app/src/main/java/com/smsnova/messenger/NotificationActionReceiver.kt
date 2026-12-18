package com.smsnova.messenger


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import androidx.room.Room
import com.smsnova.messenger.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_MARK_READ = "com.smsnova.messenger.MARK_READ"
        const val ACTION_COPY_CODE = "com.smsnova.messenger.COPY_CODE"
        const val ACTION_REPLY = "com.smsnova.messenger.REPLY"
        const val ACTION_TRASH = "com.smsnova.messenger.TRASH"
        const val KEY_REPLY = "reply_text"
    }

    /**
     * Uses the single database instance of the app process. A second builder would
     * open a second connection and could wipe data through a destructive fallback.
     */
    private fun db(context: Context): AppDatabase {
        val app = context.applicationContext as? SMSNovaApp
        if (app != null) return app.database
        return Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "smsnova.db")
            .addMigrations(com.smsnova.messenger.data.db.MIGRATION_4_5, com.smsnova.messenger.data.db.MIGRATION_5_6, com.smsnova.messenger.data.db.MIGRATION_6_7, com.smsnova.messenger.data.db.MIGRATION_7_8, com.smsnova.messenger.data.db.MIGRATION_8_9, com.smsnova.messenger.data.db.MIGRATION_9_10, com.smsnova.messenger.data.db.MIGRATION_10_11, com.smsnova.messenger.data.db.MIGRATION_11_12)
            .build()
    }

    override fun onReceive(context: Context, intent: Intent) {
        val goAsync = goAsync()
        val threadId = intent.getLongExtra("threadId", -1L)
        when (intent.action) {
            ACTION_COPY_CODE -> {
                val code = intent.getStringExtra("code")
                if (code != null) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                    com.smsnova.messenger.util.NovaToast.show(context, context.getString(R.string.copied))
                }
                goAsync.finish()
            }
            ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()
                val address = intent.getStringExtra("address")
                if (text.isNullOrBlank() || address.isNullOrBlank()) { goAsync.finish(); return }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = com.smsnova.messenger.data.repository.SmsRepository(context.applicationContext, db(context))
                        repo.sendSms(address, text, -1)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.cancel(threadId.toInt())
                    } catch (e: Exception) {
                        android.util.Log.e("SMSNova", "notification reply failed", e)
                    } finally { goAsync.finish() }
                }
            }
            ACTION_TRASH -> {
                if (threadId <= 0) { goAsync.finish(); return }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val database = db(context)
                        val conv = database.conversationDao().getById(threadId)
                        if (conv != null) database.conversationDao().update(conv.copy(trashedAt = System.currentTimeMillis()))
                        com.smsnova.messenger.util.NotificationHelper.removeThreadChannel(context, threadId)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.cancel(threadId.toInt())
                    } catch (e: Exception) {
                        android.util.Log.e("SMSNova", "notification trash failed", e)
                    } finally { goAsync.finish() }
                }
            }
            ACTION_MARK_READ -> {
                if (threadId <= 0) { goAsync.finish(); return }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val database = db(context)
                        val conv = database.conversationDao().getById(threadId)
                        if (conv != null) database.conversationDao().update(conv.copy(unreadCount = 0))
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.cancel(threadId.toInt())
                    } catch (e: Exception) {
                        android.util.Log.e("SMSNova", "mark read failed", e)
                    } finally { goAsync.finish() }
                }
            }
            else -> goAsync.finish()
        }
    }
}