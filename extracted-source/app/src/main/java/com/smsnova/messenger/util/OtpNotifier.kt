package com.smsnova.messenger.util


import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.smsnova.messenger.R

object OtpNotifier {
    const val CHANNEL_ID = "otp_channel"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.channel_otp),
                    NotificationManager.IMPORTANCE_HIGH,
                )
                channel.description = context.getString(R.string.channel_otp_desc)
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun show(context: Context, code: String, sender: String, address: String = "") {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val copyIntent = Intent(context, com.smsnova.messenger.NotificationActionReceiver::class.java).apply {
            action = com.smsnova.messenger.NotificationActionReceiver.ACTION_COPY_CODE
            putExtra("code", code)
        }
        val copyPi = PendingIntent.getBroadcast(context, code.hashCode(), copyIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val showPhotos = AppSettings.showContactPhotos(context)
        val contactInfo = if (showPhotos && address.isNotBlank()) ContactsRepository.lookup(context, address) else null
        val sizePx = (48 * context.resources.displayMetrics.density).toInt()
        val largeBitmap = if (contactInfo != null) {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                ContactsRepository.loadPhotoBitmap(context, contactInfo, sizePx)
            } ?: try { android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.default_avatar) } catch (e: Exception) { android.util.Log.e("SMSNova", "default avatar decode failed", e); null }
        } else {
            try { android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.default_avatar) } catch (e: Exception) { android.util.Log.e("SMSNova", "default avatar decode failed", e); null }
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.otp_notif_title))
            .setContentText(context.getString(R.string.otp_notif_text, sender, code))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .addAction(android.R.drawable.ic_dialog_info, context.getString(R.string.copy), copyPi)
        if (largeBitmap != null) builder.setLargeIcon(largeBitmap)
        builder.setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.otp_notif_text, sender, code)))
        if (largeBitmap != null) builder.setLargeIcon(largeBitmap)
        val notification = builder.build()
        nm.notify(code.hashCode(), notification)
    }
}