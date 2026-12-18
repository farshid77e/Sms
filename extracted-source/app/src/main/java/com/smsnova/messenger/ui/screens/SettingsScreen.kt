package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText


import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.smsnova.messenger.R
import com.smsnova.messenger.BuildConfig
import com.smsnova.messenger.ui.designsystem.NovaBrandGradient
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.SettingsColorSwatch
import com.smsnova.messenger.ui.designsystem.SettingsDialogButton
import com.smsnova.messenger.ui.designsystem.SettingsGradientSwatch
import com.smsnova.messenger.ui.designsystem.SettingsSwitchRow
import com.smsnova.messenger.ui.designsystem.NovaChevron
import com.smsnova.messenger.ui.designsystem.NovaFilterPill
import com.smsnova.messenger.ui.designsystem.NovaSectionLabel
import com.smsnova.messenger.ui.designsystem.NovaSheet
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.ui.theme.NovaAppearance
import com.smsnova.messenger.ui.theme.NovaBubbleColors
import com.smsnova.messenger.ui.theme.Palettes
import com.smsnova.messenger.util.AppSettings
import com.smsnova.messenger.util.NovaSettingsHolder
import com.smsnova.messenger.util.NovaSettingsStore
import com.smsnova.messenger.util.NovaTabs

data class SettingsEntry(
    val key: String,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    val icon: Int,
    val accent: Int,
    val route: String? = null,
)

data class SettingsGroup(@StringRes val title: Int, val entries: List<SettingsEntry>)

val settingsGroups = listOf(
    SettingsGroup(
        R.string.group_conversations,
        listOf(
            SettingsEntry("spam", R.string.spam_blocking, R.string.settings_spam_sub, R.drawable.ic_block, 3, "spam"),
            SettingsEntry("trash", R.string.trash, R.string.settings_trash_sub, R.drawable.ic_delete, 2, "trash"),
            SettingsEntry("scheduled", R.string.scheduled_messages, R.string.settings_scheduled_sub, R.drawable.ic_schedule, 4, "scheduled"),
            SettingsEntry("quickreplies", R.string.quick_replies, R.string.settings_quick_sub, R.drawable.ic_chat, 0, "quickreplies"),
            SettingsEntry("channels", R.string.channels, R.string.settings_channels_sub, R.drawable.ic_campaign, 5, "channels"),
            SettingsEntry("banking", R.string.banking, R.string.settings_banking_sub, R.drawable.ic_account_balance, 6, "banking"),
        ),
    ),
    SettingsGroup(
        R.string.group_appearance,
        listOf(
            SettingsEntry("personalization", R.string.personalization, R.string.personalization_sub, R.drawable.ic_palette, 0),
            SettingsEntry("notifications", R.string.notifications_popups, R.string.settings_notifications_sub, R.drawable.ic_notifications, 5),
            SettingsEntry("tabs", R.string.tabs_gestures, R.string.settings_tabs_sub, R.drawable.ic_tune, 2),
            SettingsEntry("swipe", R.string.swipe_actions, R.string.swipe_actions_sub, R.drawable.ic_tune, 2),
            SettingsEntry("language", R.string.language, R.string.settings_language_sub, R.drawable.ic_language, 6),
        ),
    ),
    SettingsGroup(
        R.string.group_security,
        listOf(
            SettingsEntry("lock", R.string.lock_security, R.string.settings_lock_sub, R.drawable.ic_lock, 4),
            SettingsEntry("backup", R.string.backup_restore, R.string.settings_backup_sub, R.drawable.ic_backup, 1, "backup"),
        ),
    ),
    SettingsGroup(
        R.string.group_about,
        listOf(
            SettingsEntry("about", R.string.about, R.string.settings_about_sub, R.drawable.ic_info, 3),
            SettingsEntry("selftest", R.string.about, R.string.settings_about_sub, R.drawable.ic_info, 1, "selftest"),
            SettingsEntry("perflab", R.string.perf_lab, R.string.perf_lab_sub, R.drawable.ic_tune, 2, "perflab"),
            SettingsEntry("debug", R.string.debug, R.string.debug_sub, R.drawable.ic_info, 1, "debug"),
            SettingsEntry("cleanup", R.string.cleanup_fragments, R.string.cleanup_fragments_sub, R.drawable.ic_tune, 2),
        ),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController) {
    var selected by remember { mutableStateOf<SettingsEntry?>(null) }
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    val current = selected
    val barTitle = if (current != null) stringResource(current.title) else stringResource(R.string.settings)
    val barSubtitle = if (current == null) stringResource(R.string.settings_version, BuildConfig.VERSION_NAME) else null

    // System back leaves the open section and returns to the settings list.
    BackHandler(enabled = current != null) { selected = null }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = barTitle,
                subtitle = barSubtitle,
                onBack = {
                    if (current != null) selected = null else navController.popBackStack()
                },
            )
            if (selected == null) {
                Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_01)) },
                        singleLine = true,
                    )
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        settingsGroups.forEach { group ->
                            val filtered = group.entries.filter {
                                query.isBlank() || context.getString(it.title).contains(query, ignoreCase = true) || context.getString(it.subtitle).contains(query, ignoreCase = true)
                            }
                            if (filtered.isEmpty()) return@forEach
                            item(key = "label-${group.title}") { NovaSectionLabel(stringResource(group.title)) }
                            item(key = "group-${group.title}") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    filtered.forEach { entry ->
                                        SettingsRow(entry) {
                                            if (entry.route != null) navController.navigate(entry.route)
                                            else selected = entry
                                        }
                                    }
                                }
                            }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
                }
            } else {
                val modifier = Modifier.fillMaxSize()
                when (selected!!.key) {
                    "personalization" -> PersonalizationScreen(modifier)
                    "lock" -> LockSettingsPanel(modifier)
                    "language" -> LanguageSettings(modifier)
                    "about" -> AboutSettings(modifier, navController)
                    "tabs" -> InboxSettings(modifier)
                    "swipe" -> SwipeSettings(modifier)
                    "notifications" -> NotificationSettings(modifier)
                    "cleanup" -> FragmentCleanupSettings(modifier)
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(entry: SettingsEntry, onClick: () -> Unit) {
    com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaTile(androidx.compose.ui.res.painterResource(entry.icon), index = entry.accent, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                NovaText(stringResource(entry.title), style = MaterialTheme.typography.titleMedium)
                NovaText(
                    stringResource(entry.subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NovaChevron()
        }
    }
}

@Composable
fun AppearanceSettings(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { AppSettings.prefs(context) }
    var look by remember { mutableStateOf(NovaSettingsHolder.current.appLook) }
    var mode by remember { mutableStateOf(NovaAppearance.themeMode) }
    var paletteIndex by remember { mutableStateOf(NovaAppearance.paletteIndex) }
    val palette = Palettes.getOrElse(paletteIndex) { Palettes[0] }

    fun saveMode(value: Int) {
        mode = value
        NovaAppearance.themeMode = value
        prefs.edit().putInt(AppSettings.KEY_THEME_MODE, value).apply()
    }

    fun savePalette(value: Int) {
        paletteIndex = value
        NovaAppearance.paletteIndex = value
        prefs.edit().putInt(AppSettings.KEY_PALETTE, value).apply()
    }

    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_02), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Aurora Glass", 1 to "Clean Tonal", 2 to "Compact Pro").forEach { (v, label) ->
                Card(
                    onClick = {
                        look = v
                        val next = NovaSettingsHolder.current.copy(appLook = v)
                        NovaSettingsHolder.current = next
                        scope.launch { NovaSettingsStore.save(context, next) }
                    },
                    modifier = Modifier.weight(1f).height(110.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                when (v) {
                                    0 -> Brush.linearGradient(listOf(Col(0xFF0B0D12.toInt()), Col(0xFF2A1F55.toInt())))
                                    1 -> Brush.linearGradient(listOf(Col(0xFFF5F5F5.toInt()), Col(0xFFE0E0E0.toInt())))
                                    else -> Brush.linearGradient(listOf(Col(0xFF121212.toInt()), Col(0xFF1E1E1E.toInt())))
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        NovaText(label, color = Color.White, fontWeight = FontWeight.Bold)
                        if (look == v) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                        }
                    }
                }
            }
        }

        com.smsnova.messenger.ui.designsystem.SettingsCard {
            Column(Modifier.padding(12.dp)) {
                NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_03), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RCS(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).clip(RCS(10.dp)).background(Brush.linearGradient(listOf(palette.primary, palette.secondary))))
                            Spacer(Modifier.width(8.dp))
                            NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_04), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Box(Modifier.clip(RCS(14.dp)).background(Brush.linearGradient(listOf(Col(0xFF6D5BFF.toInt()), Col(0xFF3B82F6.toInt())))).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_05), color = Color.White, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            Box(Modifier.clip(RCS(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_06), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        NovaText(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaFilterPill(stringResource(R.string.theme_system), mode == 0, { saveMode(0) })
            NovaFilterPill(stringResource(R.string.theme_dark), mode == 1, { saveMode(1) })
            NovaFilterPill(stringResource(R.string.theme_light), mode == 2, { saveMode(2) })
        }
        NovaText(
            stringResource(R.string.theme_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        NovaText(stringResource(R.string.color_palette), style = MaterialTheme.typography.titleMedium)
        Palettes.chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { p ->
                    val index = Palettes.indexOf(p)
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SettingsGradientSwatch(
                            brush = Brush.linearGradient(listOf(p.primary, p.secondary)),
                            selected = index == paletteIndex,
                            onClick = { savePalette(index) },
                            size = 54.dp,
                            contentDescription = stringResource(R.string.selected),
                        )
                        Spacer(Modifier.height(4.dp))
                        val persianName = listOf("آمبر","مرجانی","زمرد","شفق","گیلاسی","شکوفه","سرخابی","نیلی","پروانه","گرافیت","قهوه‌ای","کاکتوس","آرورا","فیروزه‌ای").getOrElse(index) { p.name }
                        NovaText(
                            persianName,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = if (index == paletteIndex) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NovaText(
                            p.name,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        NovaText(stringResource(R.string.bubble_style), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaFilterPill(stringResource(R.string.bubble_round), NovaAppearance.bubbleStyle == 0, {
                NovaAppearance.bubbleStyle = 0
                prefs.edit().putInt(AppSettings.KEY_BUBBLE_STYLE, 0).apply()
            })
            NovaFilterPill(stringResource(R.string.bubble_soft), NovaAppearance.bubbleStyle == 1, {
                NovaAppearance.bubbleStyle = 1
                prefs.edit().putInt(AppSettings.KEY_BUBBLE_STYLE, 1).apply()
            })
            NovaFilterPill(stringResource(R.string.bubble_square), NovaAppearance.bubbleStyle == 2, {
                NovaAppearance.bubbleStyle = 2
                prefs.edit().putInt(AppSettings.KEY_BUBBLE_STYLE, 2).apply()
            })
        }

        NovaText(stringResource(R.string.bubble_color), style = MaterialTheme.typography.titleMedium)
        NovaBubbleColors.chunked(4).forEach { colors ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                colors.forEach { color ->
                    val index = NovaBubbleColors.indexOf(color)
                    SettingsColorSwatch(
                        color = color,
                        selected = index == NovaAppearance.bubbleColorIndex,
                        onClick = {
                            NovaAppearance.bubbleColorIndex = index
                            prefs.edit().putInt(AppSettings.KEY_BUBBLE_COLOR, index).apply()
                        },
                        size = 42.dp,
                        contentDescription = stringResource(R.string.selected),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingsSwitchRow(
            title = stringResource(R.string.show_contact_photos),
            checked = AppSettings.showContactPhotos(context),
            onCheckedChange = { v ->
                prefs.edit().putBoolean(AppSettings.KEY_SHOW_CONTACT_PHOTOS, v).apply()
            },
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun LanguageSettings(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppSettings.prefs(context) }
    var tag by remember { mutableStateOf(AppSettings.languageTag(context)) }
    val options = listOf(
        AppSettings.LANGUAGE_SYSTEM to R.string.language_system,
        AppSettings.LANGUAGE_PERSIAN to R.string.language_persian,
        AppSettings.LANGUAGE_ENGLISH to R.string.language_english,
    )
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEach { (value, label) ->
            com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = {
                if (value != tag) {
                    tag = value
                    prefs.edit().putString(AppSettings.KEY_LANGUAGE, value).apply()
                    (context as? Activity)?.recreate()
                }
            }) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NovaText(
                        stringResource(label),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (tag == value) {
                        Icon(painter = androidx.compose.ui.res.painterResource(R.drawable.ic_check),
                            contentDescription = stringResource(R.string.selected),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        NovaText(
            stringResource(R.string.language_restart_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun NotificationSettings(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppSettings.prefs(context) }
    var notifications by remember { mutableStateOf(AppSettings.notificationsEnabled(context)) }
    var popup by remember { mutableStateOf(AppSettings.otpPopupEnabled(context)) }
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SettingsSwitchRow(
            icon = androidx.compose.ui.res.painterResource(R.drawable.ic_notifications),
            accent = 5,
            title = stringResource(R.string.notifications_title),
            subtitle = stringResource(R.string.notifications_note),
            checked = notifications,
            onCheckedChange = { checked ->
                notifications = checked
                prefs.edit().putBoolean(AppSettings.KEY_NOTIFICATIONS, checked).apply()
            },
        )
        SettingsSwitchRow(
            icon = androidx.compose.ui.res.painterResource(R.drawable.ic_chat),
            accent = 6,
            title = stringResource(R.string.otp_popup_title),
            subtitle = stringResource(R.string.otp_popup_note),
            checked = popup,
            onCheckedChange = { checked ->
                popup = checked
                prefs.edit().putBoolean(AppSettings.KEY_OTP_POPUP, checked).apply()
            },
        )
        var delivery by remember { mutableStateOf(prefs.getBoolean(AppSettings.KEY_DELIVERY_REPORTS, true)) }
        SettingsSwitchRow(
            icon = androidx.compose.ui.res.painterResource(R.drawable.ic_done_all),
            accent = 2,
            title = "Delivery reports",
            subtitle = "Request delivery reports for sent messages",
            checked = delivery,
            onCheckedChange = { checked ->
                delivery = checked
                prefs.edit().putBoolean(AppSettings.KEY_DELIVERY_REPORTS, checked).apply()
            },
        )

        // Overlay permission row
        val overlayGranted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M)
            Settings.canDrawOverlays(context) else true
        com.smsnova.messenger.ui.designsystem.SettingsCard {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_notifications), index = 5, size = 42.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    NovaText(stringResource(R.string.overlay_permission_title), style = MaterialTheme.typography.titleMedium)
                    NovaText(
                        if (overlayGranted) stringResource(R.string.overlay_granted) else stringResource(R.string.overlay_not_granted),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NovaText(
                        stringResource(R.string.overlay_explain),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!overlayGranted) {
                    Button(onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        context.startActivity(intent)
                    }) { NovaText(stringResource(R.string.grant)) }
                }
            }
        }

        Button(onClick = {
            com.smsnova.messenger.util.OtpPopup.show(context, "482916", "Test")
        }) { NovaText(stringResource(R.string.test_otp_popup)) }

        var ns by remember { mutableStateOf(com.smsnova.messenger.util.NovaSettingsHolder.current) }
        val scope = rememberCoroutineScope()
        val ringtoneLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
        ) { res ->
            val uri = res.data?.getParcelableExtra<android.net.Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                ns = ns.copy(notificationSound = uri.toString())
                com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
                com.smsnova.messenger.util.NotificationHelper.ensureChannel(context, ns)
            }
        }
        val soundFileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            ns = ns.copy(notificationSound = uri.toString())
            com.smsnova.messenger.util.NovaSettingsHolder.current = ns
            scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
            com.smsnova.messenger.util.NotificationHelper.ensureChannel(context, ns)
        }
        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = {
            val intent = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_NOTIFICATION)
                putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, "انتخاب صدای اعلان")
                putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            }
            ringtoneLauncher.launch(intent)
        }) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_07), Modifier.weight(1f))
                NovaText(if (ns.notificationSound.isBlank()) "پیش‌فرض" else "انتخاب‌شده", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { soundFileLauncher.launch(arrayOf("audio/*")) }) { NovaText(text = "انتخاب از حافظه") }
            OutlinedButton(onClick = {
                ns = ns.copy(notificationSound = "")
                com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
                com.smsnova.messenger.util.NotificationHelper.ensureChannel(context, ns)
            }) { NovaText(text = "پیش‌فرض") }
        }
        if (ns.notificationSound.isNotBlank()) {
            Surface(shape = RCS(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                NovaText(ns.notificationSound, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_08))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "خاموش", 1 to "معمولی", 2 to "بلند").forEach { (v, l) ->
                NovaFilterPill(l, ns.vibration == v, {
                    ns = ns.copy(vibration = v)
                    com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                    scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
                    com.smsnova.messenger.util.NotificationHelper.ensureChannel(context, ns)
                })
            }
        }
        SettingsSwitchRow(icon = androidx.compose.ui.res.painterResource(R.drawable.ic_notifications), accent = 5, title = "نمایش بنر (Heads-up)", subtitle = "اعلان بالای صفحه نمایش داده شود", checked = ns.headsUp, onCheckedChange = { v ->
            ns = ns.copy(headsUp = v)
            com.smsnova.messenger.util.NovaSettingsHolder.current = ns
            scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
            com.smsnova.messenger.util.NotificationHelper.ensureChannel(context, ns)
        })
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_09))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "همه", 1 to "فرستنده", 2 to "مخفی").forEach { (v, l) ->
                NovaFilterPill(l, ns.previewMode == v, {
                    ns = ns.copy(previewMode = v)
                    com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                    scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
                })
            }
        }
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_10))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = ns.quietStart, onValueChange = { v ->
                ns = ns.copy(quietStart = v)
                com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
            }, label = { NovaText(androidx.compose.ui.res.stringResource(R.string.start_hhmm)) }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = ns.quietEnd, onValueChange = { v ->
                ns = ns.copy(quietEnd = v)
                com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
            }, label = { NovaText(androidx.compose.ui.res.stringResource(R.string.end_hhmm)) }, modifier = Modifier.weight(1f), singleLine = true)
        }
    }
}

@Composable
fun InboxSettings(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppSettings.prefs(context) }
    var filter by remember { mutableStateOf(AppSettings.defaultFilter(context)) }
    var tabName by remember { mutableStateOf("") }
    var tabKeyword by remember { mutableStateOf("") }
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NovaText(stringResource(R.string.inbox_filter_title), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaFilterPill(stringResource(R.string.filter_all), filter == 0, {
                filter = 0
                prefs.edit().putInt(AppSettings.KEY_DEFAULT_FILTER, 0).apply()
            })
            NovaFilterPill(stringResource(R.string.filter_unread), filter == 1, {
                filter = 1
                prefs.edit().putInt(AppSettings.KEY_DEFAULT_FILTER, 1).apply()
            })
            NovaFilterPill(stringResource(R.string.filter_pinned), filter == 2, {
                filter = 2
                prefs.edit().putInt(AppSettings.KEY_DEFAULT_FILTER, 2).apply()
            })
        }
        NovaText(
            stringResource(R.string.inbox_filter_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        val tabsTitle = "تب‌ها"
        NovaText(tabsTitle, style = MaterialTheme.typography.titleMedium)
        val tabRepo = remember { com.smsnova.messenger.data.settings.SettingsRepository.get(context) }
        val tabSettings by tabRepo.settings.collectAsStateWithLifecycle()
        val tabScope = rememberCoroutineScope()
        val defaultTabs = listOf(
            "all" to "همه",
            "banking" to "بانکی",
            "operator" to "اپراتورها",
            "personal" to "گفتگوها",
            "promo" to "تبلیغات",
            "pinned" to "سنجاق",
            "unread" to "خوانده‌نشده",
        )
        defaultTabs.forEach { (key, label) ->
            val checked = key == "all" || tabSettings.tabVisibility.split(",").map { it.trim() }.contains(key)
            SettingsSwitchRow(
                title = label,
                checked = checked,
                enabled = key != "all",
                onCheckedChange = { v ->
                    tabScope.launch {
                        tabRepo.update { s ->
                            val set = s.tabVisibility.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
                            if (v) set.add(key) else set.remove(key)
                            if (!set.contains("all")) set.add("all")
                            s.copy(tabVisibility = set.joinToString(","))
                        }
                    }
                },
            )
        }

        Spacer(Modifier.height(8.dp))
        NovaText(stringResource(R.string.custom_tabs), style = MaterialTheme.typography.titleMedium)
        NovaTabs.tabs.forEach { tab ->
            com.smsnova.messenger.ui.designsystem.SettingsCard {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        NovaText(tab.name, style = MaterialTheme.typography.titleMedium)
                        if (tab.keyword.isNotBlank()) {
                            NovaText(
                                tab.keyword,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { NovaTabs.remove(context, tab.id) }) {
                        Icon(painter = androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.delete))
                    }
                }
            }
        }
        OutlinedTextField(
            value = tabName,
            onValueChange = { tabName = it },
            label = { NovaText(stringResource(R.string.tab_name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = tabKeyword,
            onValueChange = { tabKeyword = it },
            label = { NovaText(stringResource(R.string.tab_keyword)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(painter = androidx.compose.ui.res.painterResource(R.drawable.ic_add), contentDescription = null) },
        )
        Button(
            onClick = {
                NovaTabs.add(context, tabName, tabKeyword)
                tabName = ""
                tabKeyword = ""
            },
            enabled = tabName.isNotBlank(),
        ) { NovaText(stringResource(R.string.add_tab)) }
        NovaText(
            stringResource(R.string.custom_tabs_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_11), style = MaterialTheme.typography.titleMedium)
        var ns by remember { mutableStateOf(com.smsnova.messenger.util.NovaSettingsHolder.current) }
        val scope = rememberCoroutineScope()
        val sims = remember { com.smsnova.messenger.util.SimUtils.activeSims(context) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaFilterPill("هر بار بپرس", ns.defaultSim == -1, {
                ns = ns.copy(defaultSim = -1)
                com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
            })
            sims.forEach { sim ->
                NovaFilterPill("SIM ${sim.simSlotIndex + 1}", ns.defaultSim == sim.subscriptionId, {
                    ns = ns.copy(defaultSim = sim.subscriptionId)
                    com.smsnova.messenger.util.NovaSettingsHolder.current = ns
                    scope.launch { com.smsnova.messenger.util.NovaSettingsStore.save(context, ns) }
                })
            }
        }
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_12),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AboutSettings(modifier: Modifier, navController: androidx.navigation.NavController? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasCrash = com.smsnova.messenger.perf.CrashReporter.hasCrash(context)
    val lastCrashLabel = "آخرین کرش"
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    var techInfo by remember { mutableStateOf("loading...") }
    var profileStatus by remember { mutableStateOf("...") }
    LaunchedEffect(Unit) {
        // baseline profile size
        val bpSize = try {
            context.assets.openFd("dexopt/baseline.prof").length
        } catch (e: Exception) { -1L }
        // ProfileVerifier status
        try {
            val future = androidx.profileinstaller.ProfileVerifier.getCompilationStatusAsync()
            future.addListener({
                try {
                    val s = future.get()
                    profileStatus = "resultCode=" + s.getProfileInstallResultCode() +
                        " compiledWithProfile=" + s.isCompiledWithProfile() +
                        " enqueued=" + s.hasProfileEnqueuedForCompilation()
                } catch (e: Exception) {
                    profileStatus = "error: " + (e.message ?: "")
                }
                techInfo = buildTechInfo(context, bpSize, profileStatus)
            }, java.util.concurrent.Executors.newSingleThreadExecutor())
        } catch (e: Exception) {
            profileStatus = "error: " + (e.message ?: "")
            techInfo = buildTechInfo(context, bpSize, profileStatus)
        }
        techInfo = buildTechInfo(context, bpSize, profileStatus)
    }
    Column(
        modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clip(RCS(24.dp))
                .background(NovaBrandGradient),
            contentAlignment = Alignment.Center,
        ) {
            NovaText(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        NovaText(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
        NovaText(
            stringResource(R.string.about_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasCrash) {
            androidx.compose.material3.Button(onClick = { navController?.navigate("crash") }) {
                NovaText(lastCrashLabel)
            }
        }
        Spacer(Modifier.height(8.dp))
        val techTitle = "اطلاعات فنی"
        NovaText(techTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RCS(12.dp))
                .padding(10.dp),
        ) {
            NovaText(techInfo, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("tech", techInfo))
            }) { val copyLabel = "کپی"; NovaText(copyLabel) }
        }
    }
}

private fun buildTechInfo(context: Context, bpSize: Long, profileStatus: String): String {
    return buildString {
        appendLine("versionName=" + com.smsnova.messenger.BuildConfig.VERSION_NAME)
        appendLine("versionCode=" + com.smsnova.messenger.BuildConfig.VERSION_CODE)
        appendLine("buildType=" + if (com.smsnova.messenger.BuildConfig.DEBUG) "debug" else "release")
        appendLine("AGP=" + com.smsnova.messenger.BuildConfig.AGP_VERSION)
        appendLine("Kotlin=" + com.smsnova.messenger.BuildConfig.KOTLIN_VERSION)
        appendLine("Compose runtime=" + com.smsnova.messenger.BuildConfig.COMPOSE_RUNTIME_VERSION)
        appendLine("Material3=" + com.smsnova.messenger.BuildConfig.MATERIAL3_VERSION)
        appendLine("Navigation=" + com.smsnova.messenger.BuildConfig.NAVIGATION_VERSION)
        appendLine("Paging=" + com.smsnova.messenger.BuildConfig.PAGING_VERSION)
        appendLine("R8=" + com.smsnova.messenger.BuildConfig.R8_ENABLED)
        appendLine("baseline.prof size=" + bpSize + " bytes")
        appendLine("ProfileVerifier=" + profileStatus)
        appendLine("بعد از هر نصب برای اندازه‌گیری دقیق compile -m speed -f را اجرا کنید")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeSettings(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppSettings.prefs(context) }
    var tabSwipe by remember { mutableStateOf(prefs.getBoolean(AppSettings.KEY_TAB_SWIPE, true)) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_13), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionTitle("تغییر تب با سوایپ")
        SettingsSwitchRow(
            title = stringResource(R.string.nova_label_14),
            subtitle = stringResource(R.string.nova_label_15),
            checked = tabSwipe,
            onCheckedChange = { v -> tabSwipe = v; prefs.edit().putBoolean(AppSettings.KEY_TAB_SWIPE, v).apply() },
        )

        val am = context.getSystemService(android.app.ActivityManager::class.java)
        val lowRam = am?.isLowRamDevice ?: false
        var prewarmTabs by remember { mutableStateOf(prefs.getBoolean(com.smsnova.messenger.util.AppSettings.KEY_PREWARM_TABS, !lowRam)) }
        var warmupStart by remember { mutableStateOf(prefs.getBoolean(com.smsnova.messenger.util.AppSettings.KEY_WARMUP_START, !lowRam)) }
        SectionTitle("پیش‌گرم‌کردن")
        SettingsSwitchRow(
            title = "پیش‌گرم‌کردن تب‌ها",
            subtitle = "همهٔ تب‌ها پس از بیکاری ۶۰۰ میلی‌ثانیه‌ای کامپوز می‌شوند",
            checked = prewarmTabs,
            onCheckedChange = { v -> prewarmTabs = v; prefs.edit().putBoolean(com.smsnova.messenger.util.AppSettings.KEY_PREWARM_TABS, v).apply() },
        )
        SettingsSwitchRow(
            title = "گرم‌کردن در شروع برنامه",
            subtitle = "اسکریم ۲۵۰ میلی‌ثانیه‌ای و گردش بین تب‌ها هنگام شروع سرد",
            checked = warmupStart,
            onCheckedChange = { v -> warmupStart = v; prefs.edit().putBoolean(com.smsnova.messenger.util.AppSettings.KEY_WARMUP_START, v).apply() },
        )

        SectionTitle("ضربه‌ها روی پیام")
        val actions = listOf(
            "none" to "هیچ‌کدام",
            "reply" to "پاسخ",
            "forward" to "ارسال مجدد",
            "copy" to "کپی",
            "delete" to "حذف",
        )
        listOf("tap" to "ضربه", "longpress" to "نگه‌داشتن", "doubletap" to "دوبار ضربه").forEach { (k, l) ->
            val key = when (k) {
                "tap" -> com.smsnova.messenger.util.AppSettings.KEY_GESTURE_TAP
                "longpress" -> com.smsnova.messenger.util.AppSettings.KEY_GESTURE_LONGPRESS
                "doubletap" -> com.smsnova.messenger.util.AppSettings.KEY_GESTURE_DOUBLETAP
                else -> "gesture_$k"
            }
            var value by remember { mutableStateOf(prefs.getString(key, "none") ?: "none") }
            val label = actions.firstOrNull { it.first == value }?.second ?: value
            Card(onClick = {
                val next = actions[(actions.indexOfFirst { it.first == value } + 1).coerceAtMost(actions.lastIndex)].first
                value = next
                prefs.edit().putString(key, next).apply()
            }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        NovaText(l, style = MaterialTheme.typography.titleSmall)
                        NovaText(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_16), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}


@Composable
fun LockSettingsPanel(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppSettings.prefs(context) }
    var lockEnabled by remember { mutableStateOf(com.smsnova.messenger.util.AppLock.lockEnabled(context)) }
    var showCreate by remember { mutableStateOf(false) }
    var showChange by remember { mutableStateOf(false) }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var changeError by remember { mutableStateOf<String?>(null) }
    var biometric by remember { mutableStateOf(prefs.getBoolean(AppSettings.KEY_LOCK_BIOMETRIC, false)) }
    var hideRecent by remember { mutableStateOf(prefs.getBoolean(AppSettings.KEY_LOCK_HIDE_RECENT, false)) }
    var timeoutIndex by remember { mutableStateOf(prefs.getInt(AppSettings.KEY_LOCK_TIMEOUT, 0)) }
    val biometricAvailable = com.smsnova.messenger.util.BiometricHelper.isAvailable(context)
    Column(
        modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSwitchRow(
            icon = androidx.compose.ui.res.painterResource(R.drawable.ic_lock),
            accent = 4,
            title = stringResource(R.string.app_lock),
            checked = lockEnabled,
            enabled = com.smsnova.messenger.util.AppLock.hasPin(context),
            onCheckedChange = { v ->
                if (v && !com.smsnova.messenger.util.AppLock.hasPin(context)) {
                    showCreate = true
                } else {
                    lockEnabled = v
                    com.smsnova.messenger.util.AppLock.setLockEnabled(context, v)
                }
            },
        )
        if (!com.smsnova.messenger.util.AppLock.hasPin(context)) {
            val createLabel = "ساخت PIN"; Button(onClick = { showCreate = true }) { NovaText(createLabel) }
        } else {
            Button(onClick = { showChange = true; oldPin = ""; newPin = ""; confirmPin = ""; changeError = null }) { val t = "تغییر رمز"; NovaText(t) }
        }
        if (lockEnabled) {
            if (biometricAvailable) {
                SettingsSwitchRow(
                    icon = androidx.compose.ui.res.painterResource(R.drawable.ic_fingerprint),
                    accent = 4,
                    title = "باز کردن با اثر انگشت/چهره",
                    subtitle = "احراز هویت بیومتریک",
                    checked = biometric,
                    onCheckedChange = { v ->
                        biometric = v
                        prefs.edit().putBoolean(AppSettings.KEY_LOCK_BIOMETRIC, v).apply()
                    },
                )
            }
            val timeoutLabel = "زمان قفل خودکار"; NovaText(timeoutLabel, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "فوری", 1 to "۳۰ ثانیه", 2 to "۱ دقیقه", 3 to "۵ دقیقه").forEach { (v, l) ->
                    NovaFilterPill(l, timeoutIndex == v, {
                        timeoutIndex = v
                        prefs.edit().putInt(AppSettings.KEY_LOCK_TIMEOUT, v).apply()
                    })
                }
            }
            SettingsSwitchRow(
                icon = androidx.compose.ui.res.painterResource(R.drawable.ic_visibility_off),
                accent = 3,
                title = "پنهان کردن محتوا در Recent apps",
                subtitle = "FLAG_SECURE",
                checked = hideRecent,
                onCheckedChange = { v ->
                    hideRecent = v
                    prefs.edit().putBoolean(AppSettings.KEY_LOCK_HIDE_RECENT, v).apply()
                },
            )
        }
        NovaText(
            stringResource(R.string.lock_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (showCreate) {
        com.smsnova.messenger.ui.designsystem.NovaDialog(
            onDismissRequest = { showCreate = false },
            title = { val t = "ساخت PIN"; NovaText(t) },
            text = { val t = "۴ تا ۸ رقم"; NovaText(t) },
            content = {
                OutlinedTextField(value = newPin, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) newPin = it }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = confirmPin, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) confirmPin = it }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
            },
            confirmButton = {
                SettingsDialogButton(text = "ذخیره", onClick = {
                    if (newPin.length in 4..8 && newPin == confirmPin) {
                        com.smsnova.messenger.util.AppLock.createPin(context, newPin)
                        com.smsnova.messenger.util.AppLock.setLockEnabled(context, true)
                        lockEnabled = true
                        showCreate = false
                        newPin = ""
                        confirmPin = ""
                    }
                })
            },
            dismissButton = {
                SettingsDialogButton(text = "انصراف", primary = false, onClick = { showCreate = false })
            },
        )
    }
    if (showChange) {
        com.smsnova.messenger.ui.designsystem.NovaDialog(
            onDismissRequest = { showChange = false },
            title = { val t = "تغییر رمز"; NovaText(t) },
            text = { val t = "رمز قدیم و جدید را وارد کنید"; NovaText(t) },
            content = {
                OutlinedTextField(value = oldPin, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) oldPin = it }, singleLine = true, label = { val t = "رمز قدیم"; NovaText(t) }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = newPin, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) newPin = it }, singleLine = true, label = { val t = "رمز جدید"; NovaText(t) }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = confirmPin, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) confirmPin = it }, singleLine = true, label = { val t = "تکرار رمز جدید"; NovaText(t) }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                changeError?.let { NovaText(it, color = MaterialTheme.colorScheme.error) }
            },
            confirmButton = {
                SettingsDialogButton(text = "ذخیره", onClick = {
                    if (!com.smsnova.messenger.util.AppLock.verify(context, oldPin)) {
                        changeError = "رمز قدیم اشتباه است"
                    } else if (newPin.length !in 4..8) {
                        changeError = "رمز جدید باید ۴ تا ۸ رقم باشد"
                    } else if (newPin != confirmPin) {
                        changeError = "تکرار رمز مطابقت ندارد"
                    } else {
                        com.smsnova.messenger.util.AppLock.createPin(context, newPin)
                        showChange = false
                        oldPin = ""; newPin = ""; confirmPin = ""; changeError = null
                    }
                })
            },
            dismissButton = {
                SettingsDialogButton(text = "انصراف", primary = false, onClick = { showChange = false })
            },
        )
    }
}

@Composable
private fun FragmentCleanupSettings(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NovaText(
            stringResource(R.string.cleanup_fragments_info),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { if (!running) confirm = true }) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NovaText(
                    stringResource(if (running) R.string.cleanup_fragments_running else R.string.cleanup_fragments_run),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                NovaChevron()
            }
        }
        result?.let {
            NovaText(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (confirm) {
        com.smsnova.messenger.ui.designsystem.NovaDialog(
            onDismissRequest = { if (!running) confirm = false },
            title = {
                NovaText(
                    stringResource(R.string.cleanup_fragments_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = { NovaText(stringResource(R.string.cleanup_fragments_confirm_text)) },
            confirmButton = {
                SettingsDialogButton(
                    text = stringResource(R.string.cleanup_fragments_confirm),
                    onClick = {
                        confirm = false
                        running = true
                        result = null
                        scope.launch {
                            try {
                                val db = (context.applicationContext as com.smsnova.messenger.SMSNovaApp).database
                                val repo = com.smsnova.messenger.data.repository.SmsRepository(context, db)
                                val n = repo.cleanupFragmentedIncoming()
                                result = context.getString(R.string.cleanup_fragments_done, n)
                            } catch (e: Exception) {
                                result = context.getString(R.string.cleanup_fragments_failed, e.message ?: e.toString())
                            } finally {
                                running = false
                            }
                        }
                    },
                )
            },
            dismissButton = {
                SettingsDialogButton(
                    text = stringResource(R.string.cleanup_fragments_cancel),
                    primary = false,
                    enabled = !running,
                    onClick = { if (!running) confirm = false },
                )
            },
        )
    }
}
