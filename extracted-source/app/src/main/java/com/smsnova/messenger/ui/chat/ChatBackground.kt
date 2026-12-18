package com.smsnova.messenger.ui.chat

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.util.NovaSettings
import android.net.Uri

@Composable
fun ChatBackground(
    settings: NovaSettings,
    forList: Boolean = false,
    overrideType: Int? = null,
    overrideColor: Long? = null,
    overrideImageUri: String? = null,
    overrideBlur: Int? = null,
    overrideDim: Int? = null,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val type = overrideType ?: if (forList) settings.listBgType else settings.chatBgType
    val color = overrideColor ?: if (forList) settings.listBgColor else settings.chatBgColor
    val imageUri = overrideImageUri ?: if (forList) settings.listBgImageUri else settings.chatBgImageUri
    val blur = overrideBlur ?: settings.chatBgBlur
    val dim = overrideDim ?: settings.chatBgDim
    if (com.smsnova.messenger.perf.PerfFlags.noBackdrop) com.smsnova.messenger.perf.PerfFlags.bump("noBackdrop")
    if (com.smsnova.messenger.perf.PerfFlags.noWallpaper) com.smsnova.messenger.perf.PerfFlags.bump("noWallpaper")
    if (com.smsnova.messenger.perf.PerfFlags.noBlur) com.smsnova.messenger.perf.PerfFlags.bump("noBlur")
    Box(Modifier.fillMaxSize()) {
        when (type) {
            1 -> if (color != 0L) Box(Modifier.fillMaxSize().background(Color(color)))
            2 -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(color.takeIf { it != 0L } ?: 0xFF6D5BFF), Color.Black.copy(alpha = 0.4f)))))
            3 -> Canvas(Modifier.fillMaxSize()) {
                val step = 24.dp.toPx()
                var y = 0f
                while (y < size.height) {
                    var x = 0f
                    while (x < size.width) {
                        drawCircle(color = Color.Gray.copy(alpha = 0.12f), radius = 2.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            4 -> {
                if (enabled && imageUri.isNotBlank()) {
                    val bmp = remember(imageUri) {
                        ChatBackgroundBitmapCache.get(imageUri) ?: run {
                            val decoded = try {
                                val u = Uri.parse(imageUri)
                                if (u.scheme == "file") android.graphics.BitmapFactory.decodeFile(u.path)
                                else context.contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it) }
                            } catch (e: Exception) { android.util.Log.e("SMSNova", "bg load failed", e); null }
                            if (decoded != null) ChatBackgroundBitmapCache.put(imageUri, decoded)
                            decoded
                        }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                if (dim > 0) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim / 100f)))
                }
            }
            else -> {}
        }
    }
}

private object ChatBackgroundBitmapCache {
    private val map = LinkedHashMap<String, android.graphics.Bitmap>(4, 0.75f, true)
    @Synchronized
    fun get(key: String): android.graphics.Bitmap? = map[key]
    @Synchronized
    fun put(key: String, bitmap: android.graphics.Bitmap) {
        if (map.size >= 4) map.remove(map.keys.first())
        map[key] = bitmap
    }
}