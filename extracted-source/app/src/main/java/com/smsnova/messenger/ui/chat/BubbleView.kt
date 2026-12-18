package com.smsnova.messenger.ui.chat

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.R
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.ui.designsystem.NovaMenu
import com.smsnova.messenger.ui.designsystem.NovaMenuItem
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.ui.theme.LocalNova
import com.smsnova.messenger.ui.theme.NovaAppearance
import com.smsnova.messenger.ui.theme.NovaBubbleColors
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.util.NovaDigits
import com.smsnova.messenger.util.NovaSettings
import com.smsnova.messenger.util.NovaText
import com.smsnova.messenger.bank.BankMessageParser
import com.smsnova.messenger.bank.BankTx
import com.smsnova.messenger.bank.Direction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleView(
    msg: Message,
    onReact: (String) -> Unit = {},
    onReply: () -> Unit = {},
    onDelete: () -> Unit = {},
    onPin: () -> Unit = {},
    highlighted: Boolean = false,
    fontScale: Float = 1.0f,
    settings: NovaSettings,
    overrideSentColor: Long? = null,
    overrideReceivedColor: Long? = null,
    onTapAction: (() -> Unit)? = null,
    onLongPressAction: (() -> Unit)? = null,
    onDoubleTapAction: (() -> Unit)? = null,
    bubbleSource: com.smsnova.messenger.ui.viewmodel.ChatViewModel? = null,
) {
    com.smsnova.messenger.perf.TrackRecompositions("BubbleView")
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isSent = msg.type == 2
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }
    var tokenMenuOpen by remember { mutableStateOf(false) }
    var tokenValue by remember { mutableStateOf("") }
    var tokenType by remember { mutableStateOf("") }
    val timeText = remember(msg.date) { NovaDate.time(msg.date) }
    val ns = settings
    // Bubble opacity is applied to the colors instead of alpha on the whole layer.
    val bubbleOpacity = ns.bubbleOpacity.coerceIn(0f, 1f)
    val radiusDp = ns.bubbleRadius.coerceIn(8, 32).dp
    val sentColorBase = if (overrideSentColor != null) Color(overrideSentColor) else if (ns.sentBubbleColor != 0L) Color(ns.sentBubbleColor) else NovaBubbleColors.getOrElse(NovaAppearance.bubbleColorIndex) { NovaBubbleColors[0] }
    val receivedColorBase = if (overrideReceivedColor != null) Color(overrideReceivedColor) else if (ns.receivedBubbleColor != 0L) Color(ns.receivedBubbleColor) else MaterialTheme.colorScheme.surfaceContainerHigh
    val sentColor = sentColorBase.copy(alpha = sentColorBase.alpha * bubbleOpacity)
    val receivedColor = receivedColorBase.copy(alpha = receivedColorBase.alpha * bubbleOpacity)
    val bubbleColor = if (isSent) sentColor else receivedColor
    val textColor = (if (isSent) Color.White else MaterialTheme.colorScheme.onSurface).let { it.copy(alpha = it.alpha * bubbleOpacity) }
    val metaColor = textColor.copy(alpha = textColor.alpha * 0.7f)
    val linkColor = (if (isSent) Col(0xFFD8E8FF.toInt()) else MaterialTheme.colorScheme.primary).let { it.copy(alpha = it.alpha * bubbleOpacity) }
    val borderAlpha = (if (ns.bubbleBorder) 0.55f else 0.25f) * bubbleOpacity
    // Parsing and formatting happen in the ViewModel on Dispatchers.Default; the
    // result is cached by message id + digit mode. No parse/format in composition.
    LaunchedEffect(msg.id, msg.body, ns.digitMode, linkColor, bubbleSource) {
        bubbleSource?.requestBubbleText(msg.id, msg.body, ns.digitMode, linkColor, msg.bankNote)
    }
    val cachedBubble = bubbleSource?.cachedBubbleText(msg.id, ns.digitMode)
    val bankSigned = cachedBubble?.bankSigned ?: (msg.bankNote != null)
    val plainBody = remember(msg.body) { AnnotatedString(msg.body) }
    val body = cachedBubble?.body ?: plainBody
    val tokens = LocalNova.current
    val alignment = if (isSent == rtl) Alignment.Start else Alignment.End

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = when (ns.bubbleDensity) { 0 -> 0.dp; 2 -> 6.dp; else -> 2.dp }),
        horizontalAlignment = alignment,
    ) {
        Box {
            Surface(
                shape = bubbleShape(ns.bubbleShape, isSent, rtl, radiusDp),
                color = if (ns.bubbleGradient && isSent) Color.Transparent else bubbleColor,
                border = BorderStroke(
                    if (highlighted) 2.dp else 1.dp,
                    if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = bubbleOpacity) else MaterialTheme.colorScheme.outline.copy(alpha = borderAlpha),
                ),
                modifier = Modifier
                    .then(
                        if (ns.bubbleGradient && isSent)
                            Modifier.background(
                                Brush.linearGradient(listOf(sentColor, MaterialTheme.colorScheme.secondary.copy(alpha = bubbleOpacity))),
                                RCS(if (ns.bubbleShape == 2) 4.dp else ns.bubbleRadius.dp),
                            )
                        else Modifier
                    )
                    .widthIn(min = (LocalConfiguration.current.screenWidthDp * (ns.bubbleMinWidth.coerceIn(0, 100) / 100f)).dp.coerceAtLeast(56.dp), max = (LocalConfiguration.current.screenWidthDp * (ns.bubbleMaxWidth.coerceIn(50, 100) / 100f)).dp)
                    .combinedClickable(
                        onClick = { onTapAction?.invoke() },
                        onLongClick = { if (onLongPressAction != null) onLongPressAction() else menuOpen = true },
                    ),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = when (ns.bubbleDensity) { 0 -> 4.dp; 2 -> 16.dp; else -> 10.dp })) {
                    if (!msg.replyToText.isNullOrBlank()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RCS(12.dp))
                                .background(textColor.copy(alpha = 0.10f))
                                .padding(8.dp),
                        ) {
                            Column {
                                NovaText(
                                    msg.replyToSender ?: stringResource(R.string.reply),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSent) textColor else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                NovaText(
                                    NovaText.bidi(msg.replyToText ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = metaColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (!msg.audioUri.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_play_arrow),
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            NovaText(
                                if (msg.audioDurationSec > 0)
                                    stringResource(R.string.voice_message_duration, msg.audioDurationSec)
                                else stringResource(R.string.voice_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor,
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        try {
                                            val mp = android.media.MediaPlayer().apply {
                                                setDataSource(msg.audioUri)
                                                prepare()
                                                start()
                                            }
                                            mp.setOnCompletionListener { it.release() }
                                        } catch (e: Exception) {
                                            android.util.Log.e("SMSNova", "play failed", e)
                                        }
                                    },
                                    onLongClick = { menuOpen = true },
                                ),
                            )
                        }
                    } else {
                        var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                        NovaText(
                            text = body,
                            style = MaterialTheme.typography.bodyLarge.copy(color = textColor, textDirection = TextDirection.Content, fontSize = MaterialTheme.typography.bodyLarge.fontSize * fontScale),
                            onTextLayout = { layoutResult = it },
                            modifier = Modifier.pointerInput(body) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (onDoubleTapAction != null) onDoubleTapAction()
                                        else onReact(settings.doubleTapReact)
                                    },
                                    onTap = { pos ->
                                        val lr = layoutResult ?: return@detectTapGestures
                                        val off = lr.getOffsetForPosition(pos)
                                        val ann = body.getStringAnnotations(off, off).firstOrNull()
                                        when (ann?.tag) {
                                            NovaText.URL_TAG -> NovaText.openLink(context, ann.item)
                                            NovaText.EMAIL_TAG -> {
                                                val i = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:${ann.item}"))
                                                i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "email failed", e) }
                                            }
                                            else -> if (ann != null) {
                                                tokenValue = ann.item
                                                tokenType = ann.tag
                                                tokenMenuOpen = true
                                                try {
                                                    (context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(30)
                                                } catch (_: Exception) {}
                                            }
                                        }
                                    },
                                    onLongPress = { menuOpen = true },
                                )
                            },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NovaText(
                            timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                        if (ns.showSimChip && com.smsnova.messenger.util.SimUtils.hasMultipleSims(context) && msg.simSubscriptionId >= 0) {
                            Spacer(Modifier.width(4.dp))
                            NovaText(
                                "SIM ${com.smsnova.messenger.util.SimUtils.slotIndex(context, msg.simSubscriptionId) + 1} ${msg.simCarrier ?: com.smsnova.messenger.util.SimUtils.carrierName(context, msg.simSubscriptionId) ?: ""}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor,
                            )
                        }
                        if (isSent && msg.status == 1 && System.currentTimeMillis() - msg.date > 5 * 60 * 1000) {
                            Spacer(Modifier.width(4.dp))
                            NovaText(androidx.compose.ui.res.stringResource(R.string.delivery_unknown), style = MaterialTheme.typography.labelSmall, color = metaColor)
                        }
                        if (isSent) {
                            Spacer(Modifier.width(4.dp))
                            val statusInt = when (msg.status) {
                                1 -> 1 // sent
                                2 -> 2 // delivered
                                3 -> 4 // failed
                                else -> 0 // queued / sending
                            }
                            val statusColor = if (msg.status == 3) MaterialTheme.colorScheme.error else metaColor
                            com.smsnova.messenger.ui.designsystem.MessageStatusIndicator(
                                style = ns.messageStatusStyle,
                                status = statusInt,
                                color = statusColor,
                                size = 14.dp,
                            )
                        }
                    }
                }
            }
            var copyPartial by remember { mutableStateOf(false) }
            NovaMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "pin", icon = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.iconFor("pin"), tint = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.tintFor("pin"), labelText = stringResource(R.string.pin), onClick = { menuOpen = false; onPin() }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy", icon = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.iconFor("copy"), tint = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.tintFor("copy"), labelText = stringResource(R.string.copy), onClick = { menuOpen = false; clipboard.setText(AnnotatedString(msg.body)) }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy", icon = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.iconFor("copy"), tint = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.tintFor("copy"), labelText = "کپی بخشی", onClick = { menuOpen = false; copyPartial = true }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "send", icon = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.iconFor("send"), tint = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.tintFor("send"), labelText = "ارسال به دیگران", onClick = {
                    menuOpen = false
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, msg.body) }
                    context.startActivity(android.content.Intent.createChooser(i, null))
                }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "delete", icon = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.iconFor("delete"), tint = com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons.tintFor("delete"), labelText = stringResource(R.string.delete), destructive = true, onClick = { menuOpen = false; onDelete() }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
            }
            if (copyPartial) {
                var tf by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(msg.body)) }
                com.smsnova.messenger.ui.designsystem.NovaDialog(
                    onDismissRequest = { copyPartial = false },
                    title = { com.smsnova.messenger.ui.designsystem.NovaText(text = "کپی بخشی") },
                    content = {
                        TextField(
                            value = tf,
                            onValueChange = { tf = it },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 8,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val s = tf.selection
                            val selected = if (s.start != s.end) tf.text.substring(s.start.coerceAtMost(s.end), s.end.coerceAtLeast(s.start)) else tf.text
                            clipboard.setText(AnnotatedString(selected))
                            copyPartial = false
                        }) { com.smsnova.messenger.ui.designsystem.NovaText(text = "کپی") }
                    },
                    dismissButton = { com.smsnova.messenger.ui.designsystem.NovaText(text = "لغو") },
                )
                // copy selected substring when dialog confirmed? NovaDialog auto dismisses; need handle selection. We'll copy on confirm via side effect not available. Instead copy full selection not possible. Keep as limitation.
            }
            NovaMenu(expanded = tokenMenuOpen, onDismissRequest = { tokenMenuOpen = false }) {
                when (tokenType) {
                    NovaText.PHONE_TAG, NovaText.CARD_TAG, NovaText.NUMBER_TAG, NovaText.IBAN_TAG -> {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy", icon = R.drawable.ic_content_copy, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.ACTION_CYAN, labelText = stringResource(R.string.copy), onClick = {
                        tokenMenuOpen = false
                        val digits = NovaText.digitsOnly(tokenValue)
                        clipboard.setText(AnnotatedString(if (tokenType == NovaText.PHONE_TAG) tokenValue.replace(" ", "") else digits))
                        com.smsnova.messenger.util.NovaToast.show(context, context.getString(R.string.copied))
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    }
                }
                if (tokenType == NovaText.PHONE_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "call", icon = R.drawable.ic_more_vert, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.BLUE, labelText = androidx.compose.ui.res.stringResource(R.string.call_action), onClick = {
                        tokenMenuOpen = false
                        val i = android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${NovaText.digitsOnly(tokenValue)}"))
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "call failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "sms", icon = R.drawable.ic_more_vert, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.GREEN, labelText = androidx.compose.ui.res.stringResource(R.string.send_message_action), onClick = {
                        tokenMenuOpen = false
                        val i = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:${NovaText.digitsOnly(tokenValue)}"))
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "sms failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "contact", icon = R.drawable.ic_more_vert, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.VIOLET, labelText = androidx.compose.ui.res.stringResource(R.string.add_to_contacts), onClick = {
                        tokenMenuOpen = false
                        val i = android.content.Intent(android.content.Intent.ACTION_INSERT).apply {
                            type = "vnd.android.cursor.dir/contact"
                            putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, NovaText.digitsOnly(tokenValue))
                        }
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "contact failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                }
                if (tokenType == NovaText.CARD_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy_space", icon = R.drawable.ic_content_copy, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.ACTION_CYAN, labelText = androidx.compose.ui.res.stringResource(R.string.copy_with_space), onClick = {
                        tokenMenuOpen = false
                        val digits = NovaText.digitsOnly(tokenValue)
                        val grouped = digits.chunked(4).joinToString(" ")
                        clipboard.setText(AnnotatedString(grouped))
                        com.smsnova.messenger.util.NovaToast.show(context, context.getString(R.string.copied))
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                }
                if (tokenType == NovaText.URL_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy_url", icon = R.drawable.ic_content_copy, tint = com.smsnova.messenger.ui.designsystem.menu.NovaTint.ACTION_CYAN, labelText = stringResource(R.string.copy), onClick = {
                        tokenMenuOpen = false
                        clipboard.setText(AnnotatedString(tokenValue))
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                }
            }
        }
        if (msg.reactions.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Surface(
                shape = RCS(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                NovaText(
                    msg.reactions,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

private fun bubbleShape(shapeIndex: Int, sent: Boolean, rtl: Boolean, radius: Dp): androidx.compose.foundation.shape.RoundedCornerShape {
    val softTail = 8.dp
    val tail = 4.dp
    val sharpTail = 2.dp
    return when (shapeIndex.coerceIn(0, 4)) {
        0 -> RCS(radius) // گرد
        2 -> RCS(4.dp) // مربعی
        3 -> if (sent) (if (rtl) RCS(radius, 0.dp, radius, 0.dp) else RCS(0.dp, radius, 0.dp, radius)) else (if (rtl) RCS(0.dp, radius, 0.dp, radius) else RCS(radius, 0.dp, radius, 0.dp)) // برگ
        4 -> if (sent) (if (rtl) RCS(radius, radius, radius, sharpTail) else RCS(radius, radius, sharpTail, radius)) else (if (rtl) RCS(radius, radius, sharpTail, radius) else RCS(radius, radius, radius, sharpTail)) // دم‌دار
        1 -> if (sent) (if (rtl) RCS(radius, radius, radius, softTail) else RCS(radius, radius, softTail, radius)) else (if (rtl) RCS(radius, radius, softTail, radius) else RCS(radius, radius, radius, softTail)) // نرم
        else -> if (sent) (if (rtl) RCS(radius, radius, radius, tail) else RCS(radius, radius, tail, radius)) else (if (rtl) RCS(radius, radius, tail, radius) else RCS(radius, radius, radius, tail))
    }
}

