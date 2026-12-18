package com.smsnova.messenger.util


import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.smsnova.messenger.MainActivity
import com.smsnova.messenger.R

object NotificationHelper {
    const val CHANNEL_ID = "sms_nova_messages"
    private const val SIG_KEY = "notification_channel_sig"

    private fun sig(settings: NovaSettings): String =
        "${settings.notificationSound}|${settings.vibration}|${settings.ledColor}|${settings.headsUp}"

    fun ensureChannel(context: Context, settings: NovaSettings = NovaSettingsHolder.current) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val prefs = context.getSharedPreferences("nova_notif", Context.MODE_PRIVATE)
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        val wanted = sig(settings)
        if (existing != null && prefs.getString(SIG_KEY, null) == wanted) return
        if (existing != null) nm.deleteNotificationChannel(CHANNEL_ID)
        val name = context.getString(R.string.channel_messages)
        val importance = if (settings.headsUp) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(CHANNEL_ID, name, importance)
        if (settings.notificationSound.isNotBlank()) {
            try {
                val uri = Uri.parse(settings.notificationSound)
                channel.setSound(uri, android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
            } catch (e: Exception) { android.util.Log.e("SMSNova", "channel sound failed", e) }
        }
        when (settings.vibration) {
            0 -> channel.enableVibration(false)
            2 -> { channel.enableVibration(true); channel.vibrationPattern = longArrayOf(0, 200, 120, 200, 120, 400) }
            else -> channel.enableVibration(true)
        }
        if (settings.ledColor != 0L) {
            channel.enableLights(true)
            channel.lightColor = settings.ledColor.toInt() or 0xFF000000.toInt()
        }
        nm.createNotificationChannel(channel)
        prefs.edit().putString(SIG_KEY, wanted).apply()
    }

    /** Removes the per-chat channel when the chat is deleted. */
    fun removeThreadChannel(context: Context, threadId: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.deleteNotificationChannel("sms_nova_thread_$threadId")
        } catch (e: Exception) { android.util.Log.e("SMSNova", "delete thread channel failed", e) }
    }

    private fun ensureThreadChannel(context: Context, threadId: Long, settings: NovaSettings): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return CHANNEL_ID
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = "sms_nova_thread_$threadId"
        val existing = nm.getNotificationChannel(id)
        val desiredSound = settings.notificationSound
        val needsRecreate = existing == null || (existing.sound?.toString() ?: "") != desiredSound
        if (needsRecreate) {
            if (existing != null) nm.deleteNotificationChannel(id)
            val channel = NotificationChannel(id, "گفتگو $threadId", NotificationManager.IMPORTANCE_HIGH)
            if (desiredSound.isNotBlank()) {
                try {
                    channel.setSound(Uri.parse(desiredSound), android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                } catch (e: Exception) { android.util.Log.e("SMSNova", "thread sound failed", e) }
            }
            nm.createNotificationChannel(channel)
        }
        return id
    }

    private fun inQuietHours(settings: NovaSettings): Boolean {
        if (settings.quietStart.isBlank() || settings.quietEnd.isBlank()) return false
        return try {
            fun parse(s: String): Int {
                val p = s.split(":")
                return p[0].toInt() * 60 + p.getOrElse(1) { "0" }.toInt()
            }
            val cal = java.util.Calendar.getInstance()
            val now = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            val start = parse(settings.quietStart)
            val end = parse(settings.quietEnd)
            if (start <= end) now in start..end else now >= start || now <= end
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "quiet hours parse failed", e)
            false
        }
    }

    private val codeRegex = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")

    fun showIncoming(context: Context, address: String, body: String, threadId: Long, displayName: String? = null) {
        try { java.util.Locale.setDefault(java.util.Locale.forLanguageTag(AppSettings.languageTag(context))) } catch (_: Exception) {}
        if (!AppSettings.notificationsEnabled(context)) return
        val settings = NovaSettingsHolder.current
        val locked = AppLock.lockEnabled(context) && !AppLock.unlocked.value
        if (inQuietHours(settings)) {
            android.util.Log.d("SMSNova", "quiet hours: notification suppressed")
            return
        }
        ensureChannel(context, settings)
        val channelId = ensureThreadChannel(context, threadId, settings)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("threadId", threadId)
        }
        val pi = PendingIntent.getActivity(context, threadId.toInt(), openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val markReadIntent = Intent(context, com.smsnova.messenger.NotificationActionReceiver::class.java).apply {
            action = com.smsnova.messenger.NotificationActionReceiver.ACTION_MARK_READ
            putExtra("threadId", threadId)
        }
        val markReadPi = PendingIntent.getBroadcast(context, threadId.toInt() + 1000, markReadIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        // Keep all numbers in Latin (English) digits so mixed scripts do not
        // scramble the layout. Persian text is forced RTL below.
        val app = context.applicationContext as? com.smsnova.messenger.SMSNovaApp
        val conv = try { kotlinx.coroutines.runBlocking { app?.database?.conversationDao()?.getById(threadId) } } catch (e: Exception) { null }
        if (conv?.isMuted == true) return
        val convPreview = context.getSharedPreferences("conv_settings_$threadId", Context.MODE_PRIVATE).getBoolean("preview", true)
        val effectivePreviewMode = if (convPreview) settings.previewMode else 2
        val hiddenOrLocked = locked || conv?.isHidden == true || conv?.isLocked == true
        val name = displayName?.takeIf { it.isNotBlank() } ?: com.smsnova.messenger.util.ContactsRepository.resolveName(context, address)
        val titleRaw = if (hiddenOrLocked) "پیام جدید"
        else when (effectivePreviewMode) {
            2 -> context.getString(R.string.app_name)
            1 -> context.getString(R.string.app_name)
            else -> name ?: ("\u200E" + com.smsnova.messenger.util.ContactsRepository.formatPhoneForDisplay(address))
        }
        val textRaw = if (hiddenOrLocked) "پیام جدید"
        else when (effectivePreviewMode) {
            2 -> context.getString(R.string.channel_messages)
            1 -> com.smsnova.messenger.util.NovaDigits.toLatin(address)
            else -> NovaText.bidi(com.smsnova.messenger.util.NovaDigits.toLatin(body))
        }
        // Persian text must start at the right edge. Files and numbers alone stay LTR.
        val title = NovaText.rtlParagraph(titleRaw)
        val text = NovaText.rtlParagraph(textRaw)

        val showPhotos = AppSettings.showContactPhotos(context)
        val contactInfo = if (showPhotos && !hiddenOrLocked) ContactsRepository.lookup(context, address) else null
        val photoUri = contactInfo?.preferredPhotoUri
        val sizePx = (48 * context.resources.displayMetrics.density).toInt()
        val largeBitmap = if (contactInfo != null) {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                ContactsRepository.loadPhotoBitmap(context, contactInfo, sizePx)
            } ?: try { android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.default_avatar) } catch (e: Exception) { android.util.Log.e("SMSNova", "default avatar decode failed", e); null }
        } else {
            try { android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.default_avatar) } catch (e: Exception) { android.util.Log.e("SMSNova", "default avatar decode failed", e); null }
        }
        val personName = if (hiddenOrLocked) "پیام جدید" else (name ?: address)
        val personBuilder = androidx.core.app.Person.Builder().setName(personName)
        if (largeBitmap != null && photoUri != null) personBuilder.setIcon(androidx.core.graphics.drawable.IconCompat.createWithBitmap(largeBitmap))
        else if (showPhotos && !hiddenOrLocked) personBuilder.setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, R.drawable.default_avatar))
        val person = personBuilder.build()
        val messagingStyle = NotificationCompat.MessagingStyle(person)
        messagingStyle.setGroupConversation(true)
        if (!hiddenOrLocked) messagingStyle.addMessage(body, System.currentTimeMillis(), person)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(android.R.drawable.ic_menu_view, context.getString(R.string.mark_read), markReadPi)
            .setPriority(if (settings.headsUp) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        if (largeBitmap != null) builder.setLargeIcon(largeBitmap)
        // Custom content views guarantee the sender avatar is visible in the
        // collapsed state (MessagingStyle does not reliably show setLargeIcon).
        try {
            val collapsed = android.widget.RemoteViews(context.packageName, R.layout.notification_collapsed)
            collapsed.setTextViewText(R.id.title, title)
            collapsed.setTextViewText(R.id.text, text)
            val collapsedRounded = largeBitmap?.let { roundSquare(it, (14 * context.resources.displayMetrics.density).toInt()) }
            if (collapsedRounded != null) collapsed.setImageViewBitmap(R.id.avatar, collapsedRounded)
            collapsed.setInt(R.id.avatar, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
            builder.setCustomContentView(collapsed)
            val expanded = android.widget.RemoteViews(context.packageName, R.layout.notification_expanded)
            expanded.setTextViewText(R.id.title, title)
            expanded.setTextViewText(R.id.text, text)
            val expandedRounded = largeBitmap?.let { roundSquare(it, (16 * context.resources.displayMetrics.density).toInt()) }
            if (expandedRounded != null) expanded.setImageViewBitmap(R.id.avatar, expandedRounded)
            expanded.setInt(R.id.avatar, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
            builder.setCustomBigContentView(expanded)
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "remote views failed", e)
        }
        builder.setStyle(messagingStyle)
        if (largeBitmap != null) builder.setLargeIcon(largeBitmap)

        // Reply action with RemoteInput (hidden while locked).
        if (!locked) try {
            val replyIntent = Intent(context, com.smsnova.messenger.NotificationActionReceiver::class.java).apply {
                action = com.smsnova.messenger.NotificationActionReceiver.ACTION_REPLY
                putExtra("threadId", threadId)
                putExtra("address", address)
            }
            val replyPi = PendingIntent.getBroadcast(context, threadId.toInt() + 2000, replyIntent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val remote = RemoteInput.Builder(com.smsnova.messenger.NotificationActionReceiver.KEY_REPLY).setLabel(context.getString(R.string.reply)).build()
            builder.addAction(NotificationCompat.Action.Builder(android.R.drawable.ic_menu_send, context.getString(R.string.reply), replyPi).addRemoteInput(remote).build())
        } catch (e: Exception) { android.util.Log.e("SMSNova", "reply action failed", e) }

        // Copy OTP action when the message looks like a code (hidden while locked).
        if (!locked) codeRegex.find(body)?.let { match ->
            val copyIntent = Intent(context, com.smsnova.messenger.NotificationActionReceiver::class.java).apply {
                action = com.smsnova.messenger.NotificationActionReceiver.ACTION_COPY_CODE
                putExtra("code", match.value)
            }
            val copyPi = PendingIntent.getBroadcast(context, threadId.toInt() + 3000, copyIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            builder.addAction(android.R.drawable.ic_menu_edit, context.getString(R.string.copy), copyPi)
        }

        // Trash action.
        val trashIntent = Intent(context, com.smsnova.messenger.NotificationActionReceiver::class.java).apply {
            action = com.smsnova.messenger.NotificationActionReceiver.ACTION_TRASH
            putExtra("threadId", threadId)
        }
        val trashPi = PendingIntent.getBroadcast(context, threadId.toInt() + 4000, trashIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        builder.addAction(android.R.drawable.ic_menu_delete, context.getString(R.string.delete), trashPi)

        try {
            NotificationManagerCompat.from(context).notify(threadId.toInt(), builder.build())
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "notify failed", e)
        }
    }

    private fun roundSquare(src: android.graphics.Bitmap, radiusPx: Int): android.graphics.Bitmap {
        val out = android.graphics.Bitmap.createBitmap(src.width, src.height, android.graphics.Bitmap.Config.ARGB_8888)
        out.setHasAlpha(true)
        val canvas = android.graphics.Canvas(out)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val rect = android.graphics.RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
        val r = radiusPx.coerceAtLeast(1).toFloat()
        val path = android.graphics.Path().apply { addRoundRect(rect, r, r, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(src, 0f, 0f, paint)
        canvas.restore()
        return out
    }
}