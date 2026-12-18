package com.smsnova.messenger.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.GradientMark
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.designsystem.PinDots
import com.smsnova.messenger.ui.designsystem.PinKeypad
import com.smsnova.messenger.util.AppLock
import com.smsnova.messenger.util.BiometricHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LockScreen(navController: androidx.navigation.NavController? = null, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? androidx.fragment.app.FragmentActivity
    val biometricEnabled = remember(context) { com.smsnova.messenger.util.AppSettings.prefs(context).getBoolean(com.smsnova.messenger.util.AppSettings.KEY_LOCK_BIOMETRIC, false) }
    var pin by remember { mutableStateOf("") }
    var attempts by remember { mutableStateOf(0) }
    var lockUntil by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val pinLength = AppLock.pinLength(context)

    fun tryUnlock() {
        val now = System.currentTimeMillis()
        if (now < lockUntil) {
            error = "قفل"
            return
        }
        if (AppLock.verify(context, pin)) {
            AppLock.unlock()
            onUnlock()
            pin = ""
            error = null
        } else {
            attempts++
            error = "رمز اشتباه"
            pin = ""
            scope.launch {
                shake.animateTo(0f, animationSpec = keyframes {
                    durationMillis = 400
                    0f at 0; 12f at 50; -12f at 100; 8f at 150; -8f at 200; 0f at 400
                })
            }
            if (attempts >= 5) {
                val delayMs = when (attempts) {
                    5 -> 30_000L
                    6 -> 60_000L
                    else -> 120_000L
                }
                lockUntil = now + delayMs
                attempts = 0
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val _app = "SMS Nova"; NovaText(_app, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                NovaText(
                    "برای ورود رمز خود را وارد کنید",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                PinDots(count = pinLength, filled = pin.length, modifier = Modifier.offset(x = shake.value.dp))
                Spacer(Modifier.height(12.dp))
                error?.let { NovaText(it, color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(16.dp))
                if (biometricEnabled) {
                    if (BiometricHelper.isAvailable(context)) {
                        Button(
                            onClick = {
                                activity?.let { BiometricHelper.authenticate(it, { AppLock.unlock(); onUnlock() }, { msg -> error = msg }) }
                            },
                            shape = CircleShape,
                            modifier = Modifier.height(50.dp),
                        ) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_fingerprint), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            val _b = "باز کردن قفل با اثر انگشت"; NovaText(_b)
                        }
                        Spacer(Modifier.height(12.dp))
                    } else {
                        val _msg = "دستگاه از اثر انگشت پشتیبانی نمی‌کند یا ثبت نشده است"
                        NovaText(_msg, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                    }
                }
                PinKeypad(
                    onDigit = { d ->
                                                    if (pin.length < 8) {
                            pin += d
                            if (pin.length >= 4 && pin.length == pinLength) tryUnlock()
                        }
                    },
                    onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                    enabled = System.currentTimeMillis() >= lockUntil,
                )
            }
        }
    }
}
