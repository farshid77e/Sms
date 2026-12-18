package com.smsnova.messenger.util

import android.content.Context
import android.widget.Toast

/** The only place in the app that creates a system toast. */
object NovaToast {
    fun show(context: Context, message: CharSequence) {
        try {
            Toast(context.applicationContext).apply {
                duration = Toast.LENGTH_SHORT
                setText(message)
            }.show()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "toast failed", e)
        }
    }
}
