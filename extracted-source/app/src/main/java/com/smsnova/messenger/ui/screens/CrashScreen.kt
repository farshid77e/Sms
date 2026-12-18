package com.smsnova.messenger.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.perf.CrashReporter
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import androidx.navigation.NavController
import android.content.ContentValues

@Composable
fun CrashScreen(navController: NavController) {
    val context = LocalContext.current
    val text = remember { CrashReporter.readCrash(context) }
    val copyLabel = "کپی"
    val shareLabel = "اشتراک‌گذاری"
    val saveLabel = "ذخیره در Downloads"
    val closeLabel = "بستن و پاک‌کردن"
    val title = "گزارش کرش"
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize()) {
        NovaTopBar(title = title, onBack = { navController.popBackStack() })
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(12.dp),
        ) {
            NovaText(text, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        }
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text))
            }) { NovaText(copyLabel) }
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری"))
            }) { NovaText(shareLabel) }
            OutlinedButton(onClick = {
                saveCrashToDownloads(context, text)
            }) { NovaText(saveLabel) }
            TextButton(onClick = {
                CrashReporter.clearCrash(context)
                navController.navigate("conversations") { popUpTo(0) }
            }) { NovaText(closeLabel) }
        }
    }
}

private fun saveCrashToDownloads(context: Context, text: String) {
    try {
        val name = "smsnova-crash-" + System.currentTimeMillis() + ".txt"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            java.io.File(dir, name).writeText(text)
        }
    } catch (e: Exception) {
        android.util.Log.e("SMSNova", "save crash failed", e)
    }
}