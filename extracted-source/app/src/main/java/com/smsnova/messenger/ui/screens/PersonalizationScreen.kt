package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.R

import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.designsystem.SettingsChipGroup
import com.smsnova.messenger.ui.designsystem.SettingsChoiceCard
import com.smsnova.messenger.ui.designsystem.SettingsColorSwatch
import com.smsnova.messenger.ui.designsystem.SettingsGradientSwatch
import com.smsnova.messenger.ui.designsystem.SettingsSliderRow
import com.smsnova.messenger.ui.designsystem.SettingsSwitchRow


import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.designsystem.NovaSheet
import com.smsnova.messenger.ui.designsystem.NovaColorPickerSheet
import com.smsnova.messenger.ui.chat.BubbleView
import com.smsnova.messenger.ui.chat.ChatBackground
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.ui.theme.Palettes
import com.smsnova.messenger.util.NovaSettings
import com.smsnova.messenger.util.NovaSettingsHolder
import com.smsnova.messenger.util.NovaSettingsStore
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PersonalizationScreen(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(NovaSettingsHolder.current) }
    var showColorPicker by remember { mutableStateOf(false) }
    var colorTarget by remember { mutableStateOf(0) }
    val sampleSent = remember { Message(threadId = 1, address = "x", body = "پیام ارسالی", type = 2, date = System.currentTimeMillis()) }
    val sampleReceived = remember { Message(threadId = 1, address = "x", body = "پیام دریافتی", type = 1, date = System.currentTimeMillis()) }

    var saveJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun update(transform: (NovaSettings) -> NovaSettings) {
        val next = transform(settings)
        settings = next
        NovaSettingsHolder.current = next
        com.smsnova.messenger.ui.theme.NovaAppearance.themeMode = when (next.darkMode) { 1, 3 -> 1; 2 -> 2; else -> 0 }
        com.smsnova.messenger.ui.theme.NovaAppearance.paletteIndex = next.paletteIndex
        com.smsnova.messenger.ui.theme.NovaAppearance.bubbleStyle = next.bubbleShape
        saveJob?.cancel()
        saveJob = scope.launch {
            try { com.smsnova.messenger.data.settings.SettingsRepository.get(context).update { next } }
            catch (e: Exception) { com.smsnova.messenger.util.NovaSettingsStore.save(context, next) }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try { context.contentResolver.openOutputStream(uri)?.use { it.write(settings.toJson().toByteArray()) } }
        catch (e: Exception) { android.util.Log.e("SMSNova", "export failed", e) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            update { NovaSettings.fromJson(text) }
        } catch (e: Exception) { android.util.Log.e("SMSNova", "import failed", e) }
    }
    fun copyImageToInternal(uri: Uri, name: String): String? {
        return try {
            val dir = java.io.File(context.filesDir, "backgrounds").apply { mkdirs() }
            val file = java.io.File(dir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                java.io.FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            android.net.Uri.fromFile(file).toString()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "bg copy failed", e)
            null
        }
    }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val stored = copyImageToInternal(uri, "chat_bg.jpg") ?: uri.toString()
        update { it.copy(chatBgType = 4, chatBgImageUri = stored) }
    }
    val listPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val stored = copyImageToInternal(uri, "list_bg.jpg") ?: uri.toString()
        update { it.copy(listBgType = 4, listBgImageUri = stored) }
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(8.dp)) {
                    NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_18), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(124.dp).clip(RCS(16.dp))) {
                        ChatBackground(settings = settings)
                        Column(Modifier.padding(4.dp)) {
                            BubbleView(msg = sampleSent, settings = settings.copy(bubbleDensity = 0))
                            Spacer(Modifier.height(2.dp))
                            BubbleView(msg = sampleReceived, settings = settings.copy(bubbleDensity = 0))
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { update { NovaSettings() } }, modifier = Modifier.defaultMinSize(minWidth = 120.dp)) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_19), maxLines = 1, softWrap = false) }
            OutlinedButton(onClick = { exportLauncher.launch("nova-theme.json") }, modifier = Modifier.defaultMinSize(minWidth = 110.dp)) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_20), maxLines = 1, softWrap = false) }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.defaultMinSize(minWidth = 110.dp)) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_21), maxLines = 1, softWrap = false) }
        }

        SectionTitle("سبک برنامه")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "شفق شیشه‌ای", 1 to "تمیز تونال", 2 to "فشرده حرفه‌ای").forEach { (v, label) ->
                val selected = settings.appLook == v
                val bg = when (v) {
                    0 -> Brush.linearGradient(listOf(Col(0xFF1B1840.toInt()), Col(0xFF3A2C7A.toInt())))
                    1 -> Brush.linearGradient(listOf(Col(0xFF4B5563.toInt()), Col(0xFF374151.toInt())))
                    else -> Brush.linearGradient(listOf(Col(0xFF1F2937.toInt()), Col(0xFF111827.toInt())))
                }
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RCS(20.dp)).background(bg)
                        .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RCS(20.dp)) else Modifier)
                        .clickable { update { it.copy(appLook = v) } },
                    contentAlignment = Alignment.Center,
                ) {
                    NovaText(label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }

        SectionTitle("آیکن برنامه")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..5) {
                val selected = settings.appIcon == i
                Box(Modifier.size(52.dp).clip(RCS(14.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        update { it.copy(appIcon = i) }
                        val pm = context.packageManager
                        val base = context.packageName
                        for (j in 0..5) {
                            val comp = android.content.ComponentName(base, "$base.IconAlias$j")
                            pm.setComponentEnabledSetting(comp, if (j == i) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
                        }
                    }, contentAlignment = Alignment.Center) {
                    NovaText("${i + 1}", color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionTitle("حالت تم")
        SettingsChipGroup(
            options = listOf(0 to "سیستم", 1 to "تیره", 2 to "روشن", 3 to "AMOLED"),
            selected = settings.darkMode,
            onSelect = { v -> update { it.copy(darkMode = v) } },
        )
        SettingsSwitchRow(
            title = "تیره خودکار در ساعت",
            checked = settings.darkMode == 4,
            onCheckedChange = { v -> update { it.copy(darkMode = if (v) 4 else 0) } },
        )
        if (settings.darkMode == 4) {
            OutlinedTextField(value = settings.scheduledDarkStart, onValueChange = { v -> update { it.copy(scheduledDarkStart = v) } }, label = { NovaText(androidx.compose.ui.res.stringResource(R.string.start_hhmm)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = settings.scheduledDarkEnd, onValueChange = { v -> update { it.copy(scheduledDarkEnd = v) } }, label = { NovaText(androidx.compose.ui.res.stringResource(R.string.end_hhmm)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        SectionTitle("رنگ اصلی")
        val colorNames = listOf("آبی","سبز","زرد","بنفش","صورتی","نارنجی","طوسی")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Palettes.forEachIndexed { index, p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SettingsGradientSwatch(
                        brush = Brush.linearGradient(listOf(p.primary, p.secondary)),
                        selected = settings.paletteIndex == index,
                        onClick = { update { it.copy(paletteIndex = index) } },
                        size = 44.dp,
                        contentDescription = stringResource(R.string.selected),
                    )
                    Spacer(Modifier.height(4.dp))
                    NovaText(colorNames.getOrElse(index) { p.name }, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }
        }
        OutlinedButton(onClick = { colorTarget = 0; showColorPicker = true }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_22)) }
        SettingsSwitchRow(
            title = "رنگ خودکار سیستم",
            checked = settings.dynamicColor,
            onCheckedChange = { v -> update { it.copy(dynamicColor = v) } },
        )

        SectionTitle("حباب‌ها")
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_23))
        ColorSwatchRow(settings.sentBubbleColor, { c -> update { it.copy(sentBubbleColor = c) } }, { colorTarget = 1; showColorPicker = true })
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_24))
        ColorSwatchRow(settings.receivedBubbleColor, { c -> update { it.copy(receivedBubbleColor = c) } }, { colorTarget = 2; showColorPicker = true })
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_25))
        SettingsChipGroup(
            options = listOf(0 to "گرد", 1 to "نرم", 2 to "مربعی", 3 to "برگ", 4 to "دم‌دار"),
            selected = settings.bubbleShape,
            onSelect = { v -> update { it.copy(bubbleShape = v) } },
            scrollable = true,
        )
        SettingsSliderRow(title = "انحنا", value = settings.bubbleRadius.toFloat(), valueRange = 8f..32f, onValueChange = { v -> update { it.copy(bubbleRadius = v.toInt()) } })
        SettingsSliderRow(title = "حداکثر عرض %", value = settings.bubbleMaxWidth.toFloat(), valueRange = 65f..92f, onValueChange = { v -> update { it.copy(bubbleMaxWidth = v.toInt()) } })
        SettingsSliderRow(title = "حداقل عرض %", value = settings.bubbleMinWidth.toFloat(), valueRange = 10f..50f, onValueChange = { v -> update { it.copy(bubbleMinWidth = v.toInt()) } })
        SettingsSliderRow(title = "شفافیت", value = settings.bubbleOpacity, valueRange = 0.4f..1f, step = 0.05f, decimals = 2, onValueChange = { v -> update { it.copy(bubbleOpacity = v) } })
        SettingsSwitchRow(title = "گرادیان", checked = settings.bubbleGradient, onCheckedChange = { v -> update { it.copy(bubbleGradient = v) } })
        SettingsSwitchRow(title = "حاشیه", checked = settings.bubbleBorder, onCheckedChange = { v -> update { it.copy(bubbleBorder = v) } })

        SectionTitle("پس‌زمینه")
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_26))
        SettingsChipGroup(
            options = listOf(0 to "بدون", 1 to "رنگ", 2 to "گرادیان", 3 to "الگو", 4 to "تصویر"),
            selected = settings.chatBgType,
            onSelect = { v -> update { it.copy(chatBgType = v) } },
        )
        if (settings.chatBgType == 4) {
            OutlinedButton(onClick = { photoLauncher.launch(arrayOf("image/*")) }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_27)) }
            if (settings.chatBgImageUri.isNotBlank()) NovaText(stringResource(R.string.selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsSliderRow(title = "تاری", value = settings.chatBgBlur.toFloat(), valueRange = 0f..25f, onValueChange = { v -> update { it.copy(chatBgBlur = v.toInt()) } })
            SettingsSliderRow(title = "تیرگی %", value = settings.chatBgDim.toFloat(), valueRange = 0f..70f, onValueChange = { v -> update { it.copy(chatBgDim = v.toInt()) } })
        }
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_28))
        SettingsChipGroup(
            options = listOf(0 to "بدون", 1 to "رنگ", 2 to "گرادیان", 3 to "الگو", 4 to "تصویر"),
            selected = settings.listBgType,
            onSelect = { v -> update { it.copy(listBgType = v) } },
        )
        if (settings.listBgType == 4) {
            OutlinedButton(onClick = { listPhotoLauncher.launch(arrayOf("image/*")) }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_27)) }
            if (settings.listBgImageUri.isNotBlank()) NovaText(stringResource(R.string.selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionTitle("متن")
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_29))
        SettingsChipGroup(
            options = listOf(0 to "وزیرمتن", 1 to "سهیل", 2 to "شبنم", 3 to "صمیم", 4 to "سیستم", 5 to "ایران‌سنس"),
            selected = settings.fontFamily,
            onSelect = { v -> update { it.copy(fontFamily = v) } },
            scrollable = true,
        )
        SettingsSliderRow(title = "اندازه", value = settings.fontScale, valueRange = 0.8f..1.5f, step = 0.05f, decimals = 2, onValueChange = { v -> update { it.copy(fontScale = v) } })
        SettingsSliderRow(title = "ارتفاع خط", value = settings.lineHeight, valueRange = 1.0f..2.0f, step = 0.1f, decimals = 1, onValueChange = { v -> update { it.copy(lineHeight = v) } })
        SettingsSwitchRow(title = "پررنگ", checked = settings.bold, onCheckedChange = { v -> update { it.copy(bold = v) } })

        SectionTitle("چگالی و شکل")
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_30))
        SettingsChipGroup(
            options = listOf(0 to "فشرده", 1 to "معمولی", 2 to "راحت"),
            selected = settings.bubbleDensity,
            onSelect = { v -> update { it.copy(bubbleDensity = v) } },
        )
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_31))
        SettingsChipGroup(
            options = listOf(0 to "دایره", 1 to "گرد‌گوشه", 2 to "مربع"),
            selected = settings.avatarShape,
            onSelect = { v -> update { it.copy(avatarShape = v) } },
        )
        SettingsSliderRow(title = "تعداد خط پیش‌نمایش پیام در فهرست", value = settings.snippetLines.toFloat(), valueRange = 1f..3f, onValueChange = { v -> update { it.copy(snippetLines = v.toInt()) } })
        SettingsSwitchRow(title = "خط دور هر گفتگو در فهرست", checked = settings.listRowBorder, onCheckedChange = { v -> update { it.copy(listRowBorder = v) } })
        SettingsSwitchRow(title = "نوار انتخاب سیم‌کارت", checked = settings.showSimChip, onCheckedChange = { v -> update { it.copy(showSimChip = v) } })
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_32))
        SettingsChipGroup(
            options = listOf(0 to "نسبی", 1 to "ساعت"),
            selected = settings.timeStyle,
            onSelect = { v -> update { it.copy(timeStyle = v) } },
        )

        SectionTitle("ارقام")
        SettingsChipGroup(
            options = listOf(0 to "لاتین", 1 to "فارسی", 2 to "مانند متن"),
            selected = settings.digitMode,
            onSelect = { v -> update { it.copy(digitMode = v) } },
        )

        SectionTitle("وضعیت ارسال پیام")
        SettingsChipGroup(
            options = listOf(0 to "مینیمال", 1 to "دایره‌ای", 2 to "پس‌زمینه‌دار"),
            selected = settings.messageStatusStyle.coerceIn(0, 2),
            onSelect = { v -> update { it.copy(messageStatusStyle = v) } },
        )
        Surface(
            shape = RCS(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                NovaText(
                    "پیش‌نمایش وضعیت پیام",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                NovaText(
                    "در حال ارسال، ارسال‌شده، تحویل‌شده و خطا با نشانگرهای ثابت و رنگ‌های متمایز نمایش داده می‌شوند. انیمیشن فقط هنگام تغییر وضعیت اجرا می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RCS(12.dp)).background(Col(0xFF1E293B.toInt())).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(0, 1, 2, 4).forEach { state ->
                        com.smsnova.messenger.ui.designsystem.MessageStatusIndicator(
                            style = settings.messageStatusStyle,
                            status = state,
                            color = Color.White,
                            size = 18.dp,
                        )
                    }
                }
            }
        }

        SectionTitle("پیام‌ها")
        SettingsSwitchRow(
            title = "پیش‌نمایش پیام در فهرست",
            checked = settings.previewMode == 0,
            onCheckedChange = { v -> update { it.copy(previewMode = if (v) 0 else 2) } },
        )
        SettingsSwitchRow(
            title = "بی‌صدا به‌طور پیش‌فرض",
            checked = settings.defaultConversationMuted,
            onCheckedChange = { v -> update { it.copy(defaultConversationMuted = v) } },
        )

        SectionTitle("ارسال")
        var sendDelay by remember { mutableStateOf(com.smsnova.messenger.util.AppSettings.prefs(context).getInt("send_delay_sec", 0)) }
        NovaText(stringResource(R.string.nova_label_46))
        SettingsChipGroup(
            options = listOf(0 to "بدون تاخیر", 3 to "۳ ثانیه", 5 to "۵ ثانیه", 10 to "۱۰ ثانیه"),
            selected = sendDelay,
            onSelect = { v ->
                sendDelay = v
                com.smsnova.messenger.util.AppSettings.prefs(context).edit().putInt("send_delay_sec", v).apply()
            },
        )

    }
    }

    if (showColorPicker) {
        NovaColorPickerSheet(
            initial = when (colorTarget) { 1 -> settings.sentBubbleColor; 2 -> settings.receivedBubbleColor; else -> settings.customAccent },
            onPick = { c ->
                when (colorTarget) {
                    0 -> update { it.copy(customAccent = c) }
                    1 -> update { it.copy(sentBubbleColor = c) }
                    2 -> update { it.copy(receivedBubbleColor = c) }
                }
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
        )
    }
}

@Composable
fun SectionTitle(text: String) { NovaText(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }

@Composable
private fun ColorSwatchRow(color: Long, onChange: (Long) -> Unit, onCustom: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(0xFF6D5BFF, 0xFF3B82F6, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444, 0xFFEC4899).forEach { c ->
            SettingsColorSwatch(
                color = Color(c.toInt()),
                selected = color == c,
                onClick = { onChange(c) },
                size = 32.dp,
                contentDescription = stringResource(R.string.selected),
            )
        }
        OutlinedButton(onClick = onCustom) { NovaText(androidx.compose.ui.res.stringResource(R.string.custom_color)) }
    }
}

