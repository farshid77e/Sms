package com.smsnova.messenger.util

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.result.ActivityResultLauncher

object ContactProfileHelper {
    fun open(ctx: Context, address: String, launcher: ActivityResultLauncher<Intent>) {
        if (address.isBlank()) return
        try {
            val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon().appendPath(address).build()
            val cursor = ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
            var contactId: Long? = null
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    contactId = c.getLong(c.getColumnIndexOrThrow(ContactsContract.PhoneLookup._ID))
                }
            }
            val intent = if (contactId != null) {
                Intent(Intent.ACTION_EDIT, android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId!!))
            } else {
                Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).apply {
                    putExtra(ContactsContract.Intents.Insert.PHONE, address)
                }
            }
            launcher.launch(intent)
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "open contact failed", e)
        }
    }
}