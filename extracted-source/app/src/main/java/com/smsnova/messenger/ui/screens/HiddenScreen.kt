package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText
import androidx.compose.ui.graphics.Color
import com.smsnova.messenger.ui.designsystem.PinDots
import com.smsnova.messenger.ui.designsystem.PinKeypad

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.viewmodel.ConversationListViewModel
import com.smsnova.messenger.util.AppSettings
import com.smsnova.messenger.util.HiddenLock
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenScreen(navController: NavController) {
    val context = LocalContext.current
    val activity = context as? androidx.fragment.app.FragmentActivity
    val hasPin = HiddenLock.hasPin(context)
    val unlocked = HiddenLock.unlocked.value
    val biometricEnabled = remember(context) { AppSettings.prefs(context).getBoolean(AppSettings.KEY_LOCK_BIOMETRIC, false) }

    if (!unlocked) {
        var creating by remember { mutableStateOf(!hasPin) }
        var step by remember { mutableStateOf(0) } // 0 enter, 1 confirm (creating only)
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var attempts by remember { mutableStateOf(0) }
        var lockUntil by remember { mutableStateOf(0L) }
        var lastSubmitted by remember { mutableStateOf("") }
        val shake = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        fun dotsCount(value: String): Int = value.length.coerceIn(4, 8).let { if (it < 4) 4 else it }

        LaunchedEffect(pin, creating) {
            if (!creating && pin.length >= 4 && pin != lastSubmitted && System.currentTimeMillis() >= lockUntil) {
                kotlinx.coroutines.delay(700)
                if (!creating && pin.length >= 4 && pin != lastSubmitted) {
                    lastSubmitted = pin
                    if (HiddenLock.verify(context, pin)) {
                        HiddenLock.unlock(); error = null; pin = ""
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
                        if (attempts >= 5) { lockUntil = System.currentTimeMillis() + 30000; attempts = 0 }
                    }
                }
            }
        }
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(top = 24.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
            ) {
                com.smsnova.messenger.ui.designsystem.GradientMark(size = 72.dp) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_lock),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                val title = if (creating) {
                    if (step == 0) "رمز گفتگوهای پنهان را بسازید" else "رمز را تکرار کنید"
                } else "گفتگوهای پنهان"
                val subtitle = if (creating) {
                    if (step == 0) "رمزی ۴ تا ۸ رقمی انتخاب کنید" else "برای اطمینان، همان رمز را دوباره وارد کنید"
                } else "برای ورود، رمز خود را وارد کنید"
                NovaText(title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                NovaText(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(22.dp))
                val activePin = if (creating && step == 1) confirm else pin
                PinDots(count = dotsCount(activePin), filled = activePin.length, modifier = Modifier.offset(x = shake.value.dp))
                error?.let { Spacer(Modifier.height(8.dp)); NovaText(it, color = MaterialTheme.colorScheme.error) }
                if (!creating && biometricEnabled) {
                    Spacer(Modifier.height(18.dp))
                    if (com.smsnova.messenger.util.BiometricHelper.isAvailable(context)) {
                        Button(
                            onClick = {
                                activity?.let { com.smsnova.messenger.util.BiometricHelper.authenticate(it, { HiddenLock.unlock(); error = null }, { msg -> error = msg }) }
                            },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            modifier = Modifier.fillMaxWidth(0.72f).height(52.dp),
                        ) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_fingerprint), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            val _b = "باز کردن قفل با اثر انگشت"; NovaText(_b)
                        }
                    } else {
                        val _nb = "دستگاه از اثر انگشت پشتیبانی نمی‌کند یا ثبت نشده است"; NovaText(_nb, color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(18.dp))
                PinKeypad(
                    onDigit = { d ->
                        val target = if (creating && step == 1) confirm else pin
                        if (target.length < 8) {
                            if (creating && step == 1) confirm += d else pin += d
                        }
                    },
                    onDelete = {
                        if (creating && step == 1) { if (confirm.isNotEmpty()) confirm = confirm.dropLast(1) }
                        else { if (pin.isNotEmpty()) pin = pin.dropLast(1) }
                    },
                    enabled = System.currentTimeMillis() >= lockUntil,
                )
                Spacer(Modifier.height(16.dp))
                if (creating) {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now < lockUntil) { error = "قفل"; return@Button }
                        if (creating) {
                            if (step == 0) {
                                if (pin.length in 4..8) { step = 1; error = null }
                                else error = "رمز نامعتبر"
                            } else {
                                if (confirm.length in 4..8 && confirm == pin) {
                                    if (HiddenLock.createPin(context, pin)) {
                                        creating = false
                                        step = 0
                                        pin = ""
                                        confirm = ""
                                        error = null
                                    } else error = "رمز نامعتبر"
                                } else error = "رمز نامعتبر"
                            }
                        } else {
                            if (HiddenLock.verify(context, pin)) {
                                HiddenLock.unlock()
                                error = null
                                pin = ""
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
                                if (attempts >= 5) { lockUntil = now + 30000; attempts = 0 }
                            }
                        }
                    },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = Modifier.fillMaxWidth(0.72f).height(52.dp),
                    enabled = System.currentTimeMillis() >= lockUntil && ((creating && ((step == 0 && pin.length in 4..8) || (step == 1 && confirm.length in 4..8))) || (!creating && pin.length >= 4)),
                ) {
                    NovaText(if (creating) (if (step == 0) "ادامه" else "ذخیره") else "ورود")
                }
                }
            }
        }
        return
    }

    val vm: ConversationListViewModel = viewModel()
    val hidden by vm.hidden.collectAsStateWithLifecycle()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.hidden),
                subtitle = stringResource(R.string.hidden_subtitle),
                onBack = { navController.popBackStack() },
            )
            if (hidden.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_visibility_off),
                    stringResource(R.string.hidden_empty),
                    stringResource(R.string.hidden_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(hidden, key = { it.threadId }, contentType = { "conv" }) { conv ->
                        val name = (conv.recipientName ?: conv.address).ifBlank { stringResource(R.string.unknown) }
                        com.smsnova.messenger.ui.designsystem.SettingsCard {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NovaAvatar(name, 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    NovaText(name, style = MaterialTheme.typography.titleMedium)
                                    NovaText(
                                        conv.snippet ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { vm.toggleHidden(conv.threadId) }) {
                                    NovaText(stringResource(R.string.unhide))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}