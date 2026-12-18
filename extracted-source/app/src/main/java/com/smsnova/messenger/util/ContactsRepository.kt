package com.smsnova.messenger.util

import android.content.Context
import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

data class ContactInfo(
    val displayName: String?,
    val contactId: Long?,
    val lookupKey: String?,
    val photoThumbnailUri: String?,
    val photoUri: String? = null,
) {
    /** Original photo keeps alpha; the generated thumbnail may be opaque JPEG. */
    val preferredPhotoUri: String? get() = photoUri ?: photoThumbnailUri
}

object ContactNumber {
    private val persianToLatin = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
    )

    fun toLatinDigits(input: String): String =
        input.map { persianToLatin[it] ?: it }.joinToString("")

    fun normalize(input: String): String? {
        val converted = toLatinDigits(input)
        val cleaned = converted.replace(Regex("[\\s\\-()\\u200E\\u200F\\u202A-\\u202E]"), "")
        if (cleaned.any { it.isLetter() }) return null
        val digits = cleaned.filter { it.isDigit() }
        if (digits.length < 7) return null
        var d = digits
        if (d.startsWith("0098")) d = d.drop(4)
        else if (d.startsWith("98") && d.length >= 11) d = d.drop(2)
        if (d.startsWith("0")) d = d.drop(1)
        if (d.length < 7) return null
        return d
    }
}

object ContactsRepository {

    private data class CachedName(val info: ContactInfo?, val expiresAt: Long)

    private val nameCache = LruCache<String, CachedName>(256)
    private val photoCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private var observerRegistered = false

    private fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun now() = System.currentTimeMillis()

    private fun cacheGet(key: String): CachedName? {
        val v = nameCache.get(key) ?: return null
        if (v.expiresAt < now()) { nameCache.remove(key); return null }
        return v
    }

    fun lookup(context: Context, raw: String): ContactInfo? {
        if (!hasPermission(context)) return null
        val key = ContactNumber.normalize(raw) ?: return null
        cacheGet(key)?.let { return it.info }
        val info = queryPhoneLookup(context, raw) ?: queryPhoneTable(context, key)
        nameCache.put(key, CachedName(info, now() + 5 * 60 * 1000L))
        return info
    }

    fun resolveName(context: Context, raw: String): String? {
        val info = lookup(context, raw)
        return info?.displayName
    }

    private fun queryPhoneLookup(context: Context, raw: String): ContactInfo? {
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(raw))
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup._ID,
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.LOOKUP_KEY,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    ContactInfo(
                        displayName = c.getStringOrNull(ContactsContract.PhoneLookup.DISPLAY_NAME),
                        contactId = c.getLongOrNull(ContactsContract.PhoneLookup._ID),
                        lookupKey = c.getStringOrNull(ContactsContract.PhoneLookup.LOOKUP_KEY),
                        photoThumbnailUri = c.getStringOrNull(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI),
                        photoUri = c.getStringOrNull(ContactsContract.PhoneLookup.PHOTO_URI),
                    )
                } else null
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "phone lookup failed", e)
            null
        }
    }

    private fun queryPhoneTable(context: Context, canonical: String): ContactInfo? {
        return try {
            val last10 = canonical.takeLast(10)
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?",
                arrayOf("%$last10"),
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    ContactInfo(
                        displayName = c.getStringOrNull(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME),
                        contactId = c.getLongOrNull(ContactsContract.CommonDataKinds.Phone.CONTACT_ID),
                        lookupKey = c.getStringOrNull(ContactsContract.Contacts.LOOKUP_KEY),
                        photoThumbnailUri = c.getStringOrNull(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI),
                        photoUri = c.getStringOrNull(ContactsContract.CommonDataKinds.Phone.PHOTO_URI),
                    )
                } else null
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "phone table query failed", e)
            null
        }
    }

    fun formatPhoneForDisplay(number: String): String {
        val digits = ContactNumber.toLatinDigits(number).filter { it.isDigit() }
        if (digits.length == 11 && digits.startsWith("0")) {
            return digits.substring(0, 4) + " " + digits.substring(4, 7) + " " + digits.substring(7)
        }
        return digits
    }

    suspend fun loadPhotoBitmap(context: Context, photoUri: String?, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        loadPhoto(context, photoUri, sizePx)?.asAndroidBitmap()
    }

    /** Load a contact photo from a [ContactInfo], preferring the high-res display photo. */
    suspend fun loadPhotoBitmap(context: Context, info: ContactInfo?, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        loadPhoto(context, info, sizePx)?.asAndroidBitmap()
    }

    suspend fun loadPhoto(context: Context, photoUri: String?, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        if (photoUri == null) return@withContext null
        val cacheKey = photoUri + "#" + sizePx
        photoCache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }
        try {
            val uri = Uri.parse(photoUri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            val bitmap = if (bytes != null) decodeBytes(bytes, sizePx) else null
            if (bitmap != null) {
                photoCache.put(cacheKey, bitmap)
            }
            bitmap?.asImageBitmap()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "loadPhoto failed", e)
            null
        }
    }

    /** Load a contact photo from a [ContactInfo], preferring the high-res display photo. */
    suspend fun loadPhoto(context: Context, info: ContactInfo?, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        if (info == null) return@withContext null
        val keySource = info.contactId?.toString() ?: info.preferredPhotoUri ?: return@withContext null
        val cacheKey = "info:$keySource#$sizePx"
        photoCache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }
        try {
            var bytes: ByteArray? = null
            // Prefer the full-size display photo, which preserves the original
            // format (including PNG/WebP alpha). The thumbnail is usually JPEG.
            if (info.contactId != null) {
                try {
                    val contactUri = android.content.ContentUris.withAppendedId(
                        ContactsContract.Contacts.CONTENT_URI, info.contactId,
                    )
                    val stream = ContactsContract.Contacts.openContactPhotoInputStream(
                        context.contentResolver, contactUri, true,
                    )
                    if (stream != null) {
                        bytes = stream.use { it.readBytes() }
                        stream.close()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "high-res photo failed", e)
                }
            }
            if (bytes == null && info.preferredPhotoUri != null) {
                bytes = try {
                    Uri.parse(info.preferredPhotoUri).let { u ->
                        context.contentResolver.openInputStream(u)?.use { it.readBytes() }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "photo uri read failed", e)
                    null
                }
            }
            val bitmap = if (bytes != null) decodeBytes(bytes, sizePx) else null
            if (bitmap != null) {
                photoCache.put(cacheKey, bitmap)
            }
            bitmap?.asImageBitmap()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "loadPhoto(info) failed", e)
            null
        }
    }

    private fun decodeBytes(bytes: ByteArray, sizePx: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val scale = calculateInSampleSize(boundsOpts, sizePx, sizePx)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = scale
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "bitmap decode failed", e)
            null
        }
    }

    private fun calculateInSampleSize(opts: BitmapFactory.Options, reqW: Int, reqH: Int): Int {
        val h = opts.outHeight
        val w = opts.outWidth
        var inSampleSize = 1
        if (h > reqH || w > reqW) {
            val halfH = h / 2
            val halfW = w / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    fun registerObserver(context: Context, onChange: () -> Unit) {
        if (observerRegistered) return
        observerRegistered = true
        try {
            context.contentResolver.registerContentObserver(
                ContactsContract.Contacts.CONTENT_URI,
                true,
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        nameCache.evictAll()
                        photoCache.evictAll()
                        onChange()
                    }
                },
            )
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "registerObserver failed", e)
        }
    }

    fun clearCache() {
        nameCache.evictAll()
        photoCache.evictAll()
    }

    fun onPermissionGranted(context: Context, onChange: () -> Unit = {}) {
        clearCache()
        registerObserver(context, onChange)
        onChange()
    }

    // Helpers for cursor
    private fun android.database.Cursor.getStringOrNull(col: String): String? {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getString(idx) else null
    }
    private fun android.database.Cursor.getLongOrNull(col: String): Long? {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getLong(idx) else null
    }
}