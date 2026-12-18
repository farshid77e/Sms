package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText


import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalClipboardManager
import android.content.Context
import android.provider.ContactsContract
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.ui.designsystem.NovaMenu
import com.smsnova.messenger.ui.designsystem.NovaMenuItem
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.SettingsChipGroup
import com.smsnova.messenger.ui.chat.BubbleView
import com.smsnova.messenger.ui.chat.ChatBackground
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.ui.theme.NovaAppearance
import com.smsnova.messenger.ui.theme.NovaBubbleColors
import com.smsnova.messenger.ui.theme.NovaBubbleRadii
import com.smsnova.messenger.ui.viewmodel.ChatViewModel
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.util.NovaText
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(threadId: Long, navController: NavController) {
    com.smsnova.messenger.perf.TrackRecompositions("ChatScreen")
    val context = LocalContext.current
    val settings = com.smsnova.messenger.util.NovaSettingsHolder.current
    LaunchedEffect(Unit) { com.smsnova.messenger.perf.PerfLabels.pulse(com.smsnova.messenger.perf.PerfLabels.NAV_OPEN_CHAT, 600L) }
    DisposableEffect(Unit) { onDispose { com.smsnova.messenger.perf.PerfLabels.pulse(com.smsnova.messenger.perf.PerfLabels.NAV_CLOSE_CHAT, 600L) } }
    // Heavy parts wait until the navigation transition has finished.
    var heavyReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(220)
        heavyReady = true
    }
    var convState by remember { mutableStateOf<com.smsnova.messenger.data.db.ConversationState?>(null) }
    LaunchedEffect(threadId, heavyReady) {
        if (!heavyReady) return@LaunchedEffect
        val app = context.applicationContext as? com.smsnova.messenger.SMSNovaApp
        convState = try { app?.database?.conversationStateDao()?.get(threadId) } catch (e: Exception) { android.util.Log.e("SMSNova", "conv state load failed", e); null }
    }
    val effectiveSettings = remember(settings, convState) {
        settings.copy(
            sentBubbleColor = convState?.sentBubbleColor ?: settings.sentBubbleColor,
            receivedBubbleColor = convState?.receivedBubbleColor ?: settings.receivedBubbleColor,
            messageStatusStyle = com.smsnova.messenger.util.NovaSettingsHolder.current.messageStatusStyle,
        )
    }
    val vm: ChatViewModel = viewModel(factory = ChatViewModel.Factory(context.applicationContext as android.app.Application, threadId))
    val gestureTap = remember(context, heavyReady) {
        if (!heavyReady) "none" else com.smsnova.messenger.util.AppSettings.prefs(context).getString(com.smsnova.messenger.util.AppSettings.KEY_GESTURE_TAP, "none") ?: "none"
    }
    val gestureLongpress = remember(context, heavyReady) {
        if (!heavyReady) "none" else com.smsnova.messenger.util.AppSettings.prefs(context).getString(com.smsnova.messenger.util.AppSettings.KEY_GESTURE_LONGPRESS, "none") ?: "none"
    }
    val gestureDoubletap = remember(context, heavyReady) {
        if (!heavyReady) "none" else com.smsnova.messenger.util.AppSettings.prefs(context).getString(com.smsnova.messenger.util.AppSettings.KEY_GESTURE_DOUBLETAP, "none") ?: "none"
    }
    fun applyGesture(action: String) {
        when (action) {
            "archive" -> vm.archiveConversation()
            "trash" -> vm.deleteConversation()
            "read" -> vm.markRead()
            "pin" -> vm.togglePinConversation()
            "mute" -> vm.toggleMuteConversation()
            "spam" -> vm.markSpamConversation()
            else -> {}
        }
    }
    val app = context.applicationContext as? com.smsnova.messenger.SMSNovaApp
    var hiddenConv by remember { mutableStateOf<com.smsnova.messenger.data.db.Conversation?>(null) }
    LaunchedEffect(threadId) { hiddenConv = try { app?.database?.conversationDao()?.getById(threadId) } catch (e: Exception) { null } }
    val isHiddenLocked = hiddenConv?.isHidden == true && !com.smsnova.messenger.util.HiddenLock.unlocked.value
    var hiddenInput by remember { mutableStateOf("") }
    var hiddenConfirm by remember { mutableStateOf("") }
    var hiddenError by remember { mutableStateOf<String?>(null) }
    if (isHiddenLocked) {
        val hasPin = com.smsnova.messenger.util.HiddenLock.hasPin(context)
        val creating = !hasPin
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(top = 72.dp, bottom = 72.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
                TextButton(onClick = { navController.popBackStack() }) { NovaText(text = "خروج / انصراف") }
                Spacer(Modifier.height(16.dp))
                NovaText(if (creating) "رمز جدید بسازید (۴ تا ۸ رقم)" else "رمز را وارد کنید", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = hiddenInput, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) hiddenInput = it }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                if (creating) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = hiddenConfirm, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) hiddenConfirm = it }, singleLine = true, label = { NovaText(text = "تکرار رمز") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                }
                hiddenError?.let { Spacer(Modifier.height(8.dp)); NovaText(it, color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    if (creating) {
                        if (hiddenInput.length in 4..8 && hiddenInput == hiddenConfirm && com.smsnova.messenger.util.HiddenLock.createPin(context, hiddenInput)) {
                            hiddenError = null
                        } else hiddenError = "رمز نامعتبر"
                    } else {
                        if (com.smsnova.messenger.util.HiddenLock.verify(context, hiddenInput)) {
                            com.smsnova.messenger.util.HiddenLock.unlock()
                            hiddenError = null
                        } else {
                            hiddenError = "رمز اشتباه"
                            try {
                                val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                                if (android.os.Build.VERSION.SDK_INT >= 26) {
                                    v?.vibrate(android.os.VibrationEffect.createOneShot(60, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                                } else {
                                    @Suppress("DEPRECATION")
                                    v?.vibrate(60)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }) { NovaText(if (creating) "ذخیره" else "ورود") }
            }
        }
        return
    }
    val messages = vm.messages.collectAsLazyPagingItems()
    val prefetched by vm.prefetched.collectAsStateWithLifecycle()
    val address by vm.address.collectAsStateWithLifecycle()
    val name by vm.name.collectAsStateWithLifecycle()
    val fontScale by vm.fontScale.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var showSchedule by remember { mutableStateOf(false) }
    var showQuickReplies by remember { mutableStateOf(false) }
    var showMoveTabSheet by remember { mutableStateOf(false) }
    var quickReplies by remember { mutableStateOf(com.smsnova.messenger.util.QuickRepliesPrefs.load(context)) }
    var showAddQuickReply by remember { mutableStateOf(false) }
    var editQuickReplyIndex by remember { mutableStateOf<Int?>(null) }
    var quickReplyTitle by remember { mutableStateOf("") }
    var quickReplyContent by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    var showSchedulePill by remember { mutableStateOf(false) }
    var scheduleOpened by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<Long?>(null) }
    var searchResults by remember { mutableStateOf<List<com.smsnova.messenger.data.db.Message>>(emptyList()) }
    var searchIndex by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    var pendingSendText by remember { mutableStateOf<String?>(null) }
    var pendingSendLeft by remember { mutableStateOf(0) }
    var pendingSendDelay by remember { mutableStateOf(0) }
    var pendingSendJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val listState = rememberLazyListState()
    val showScrollDown by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40 } }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { s ->
            if (s) com.smsnova.messenger.perf.PerfLabels.set(com.smsnova.messenger.perf.PerfLabels.CHAT_SCROLL)
        }
    }
    var selectedSim by remember { mutableStateOf(settings.defaultSim) }
    val simVersion = com.smsnova.messenger.util.NovaSimState.version
    val sims = remember(simVersion, heavyReady) { if (heavyReady) vm.availableSims() else emptyList() }
    val hasMultipleSims = sims.size > 1
    var replyTo by remember { mutableStateOf<Message?>(null) }
    val deletedIds = remember { mutableStateListOf<Long>() }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.sendMms(uri, input.ifBlank { null })
    }
    var contactReturned by remember { mutableStateOf(0) }
    val contactIntentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { contactReturned++ }
    var pendingContactAddress by remember { mutableStateOf<String?>(null) }
    val contactPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            pendingContactAddress?.let { addr ->
                com.smsnova.messenger.util.ContactProfileHelper.open(context, addr, contactIntentLauncher)
            }
        }
        pendingContactAddress = null
    }
    LaunchedEffect(contactReturned) {
        if (contactReturned > 0) vm.reloadContactInfo()
    }
    if (showQuickReplies) {
        com.smsnova.messenger.ui.designsystem.NovaSheet(
            onDismissRequest = { showQuickReplies = false },
            title = "پاسخ‌های سریع",
        ) { dismiss ->
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (quickReplies.isEmpty()) {
                    val _empty = "پاسخی ثبت نشده"
                    NovaText(_empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    quickReplies.forEach { item ->
                        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = {
                            if (item.content.isNotBlank()) {
                                vm.send(item.content, -1, null, null, null)
                            }
                            showQuickReplies = false
                        }) {
                            Column(Modifier.padding(12.dp)) {
                                if (item.title.isNotBlank()) NovaText(item.title, style = MaterialTheme.typography.titleMedium)
                                NovaText(item.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showQuickReplies = false; navController.navigate("quickreplies") }) {
                    val _m = "مدیریت در تنظیمات"; NovaText(_m)
                }
            }
        }
    }
    if (showMoveTabSheet) {
        com.smsnova.messenger.util.NovaTabs.load(context)
        com.smsnova.messenger.ui.designsystem.NovaSheet(
            onDismissRequest = { showMoveTabSheet = false },
            title = "انتقال به تب",
        ) { dismiss ->
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val opts = mutableListOf<Pair<String,String>>()
                opts.add("all" to "همه")
                opts.add("banking" to "بانکی")
                opts.add("operator" to "اپراتور")
                opts.add("personal" to "شخصی")
                opts.add("promo" to "تبلیغات")
                opts.add("unread" to "خوانده‌نشده")
                com.smsnova.messenger.util.NovaTabs.tabs.forEach { t ->
                    opts.add("custom:${t.id}" to t.name)
                }
                opts.forEach { (key, label) ->
                    com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = {
                        val prefs = com.smsnova.messenger.util.AppSettings.prefs(context)
                        if (key == "all") prefs.edit().remove("conv_tab_${vm.threadId}").apply()
                        else prefs.edit().putString("conv_tab_${vm.threadId}", key).apply()
                        showMoveTabSheet = false
                    }) {
                        Column(Modifier.padding(12.dp)) {
                            NovaText(label, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
    if (showAddQuickReply) {
        com.smsnova.messenger.ui.designsystem.NovaDialog(
            onDismissRequest = { showAddQuickReply = false },
            title = { NovaText(if (editQuickReplyIndex == null) "افزودن پاسخ" else "ویرایش پاسخ") },
            content = {
                Column {
                    OutlinedTextField(value = quickReplyTitle, onValueChange = { quickReplyTitle = it }, label = { val _t = "عنوان"; NovaText(_t) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = quickReplyContent, onValueChange = { quickReplyContent = it }, label = { val _c = "متن"; NovaText(_c) })
                }
            },
            confirmButton = {
                Box(Modifier.clickable {
                    if (quickReplyContent.isNotBlank()) {
                        val newList = quickReplies.toMutableList()
                        val item = com.smsnova.messenger.util.QuickRepliesPrefs.Item(quickReplyTitle, quickReplyContent)
                        val idx = editQuickReplyIndex
                        if (idx == null) newList.add(item) else if (idx in newList.indices) newList[idx] = item
                        quickReplies = newList
                        com.smsnova.messenger.util.QuickRepliesPrefs.save(context, newList)
                        showAddQuickReply = false
                        quickReplyTitle = ""
                        quickReplyContent = ""
                        editQuickReplyIndex = null
                    }
                }.padding(8.dp)) { val _s = "ذخیره"; NovaText(_s, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Box(Modifier.clickable { showAddQuickReply = false }.padding(8.dp)) { val _x = "انصراف"; NovaText(_x, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            },
        )
    }
    fun openContactProfile(address: String) {
        if (address.isBlank()) return
        val hasRead = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasWrite = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasRead || !hasWrite) {
            pendingContactAddress = address
            contactPermissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.WRITE_CONTACTS))
            return
        }
        com.smsnova.messenger.util.ContactProfileHelper.open(context, address, contactIntentLauncher)
    }
    var recording by remember { mutableStateOf(false) }
    val recorder = remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    val recordedPath = remember { mutableStateOf<String?>(null) }
    val recordStart = remember { mutableStateOf(0L) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val title = name.ifBlank { address }.ifBlank { stringResource(R.string.chat) }
    val usingPrefetched = messages.itemCount == 0 && prefetched.isNotEmpty()

    var lastTopMessageId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(messages.itemCount, usingPrefetched, prefetched.size) {
        val firstId = if (usingPrefetched) prefetched.firstOrNull()?.id
            else if (messages.itemCount > 0) try { messages[0]?.id } catch (e: Exception) { null } else null
        if (firstId == null) return@LaunchedEffect
        // Only scroll when the newest message actually changed (a new message arrived
        // or first load). Pagination of older messages keeps the newest id unchanged,
        // so it never triggers a jump. Reloads (e.g. markRead) also keep it unchanged.
        val shouldScroll = ChatScrollPolicy.shouldAutoScroll(lastTopMessageId, firstId)
        com.smsnova.messenger.perf.InAppLog.log("CHAT_SCROLL check firstId=" + firstId + " lastTop=" + lastTopMessageId + " itemCount=" + messages.itemCount + " shouldScroll=" + shouldScroll)
        lastTopMessageId = firstId
        if (shouldScroll) {
            // requestScrollToItem applies on the next measure pass. It is safe while
            // paging swaps items and avoids the deactivated-node crash of animateScrollToItem.
            com.smsnova.messenger.perf.InAppLog.log("CHAT_SCROLL requestScrollToItem(0) reason=newOrFirstMessage")
            try { listState.requestScrollToItem(0) } catch (e: Exception) { android.util.Log.e("SMSNova", "chat scroll failed", e) }
        }
    }
    // Mark read once per conversation open. Tying it to messages.itemCount made
    // markRead (which updates the messages table) invalidate paging and create a
    // scroll/reload feedback loop, so it is keyed only on threadId now.
    LaunchedEffect(threadId) { vm.markRead() }
    LaunchedEffect(showSearch) {
        if (showSearch) {
            try { searchFocusRequester.requestFocus() } catch (e: Exception) { android.util.Log.e("SMSNova", "search focus failed", e) }
        }
    }
    LaunchedEffect(searchQuery, threadId) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            searchIndex = 0
            highlightedMessageId = null
            return@LaunchedEffect
        }
        try {
            val database = (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database
            val all = database?.messageDao()?.getActiveForThread(threadId) ?: emptyList()
            val matches = all.filter { it.body.contains(searchQuery, ignoreCase = true) }
            searchResults = matches
            if (matches.isEmpty()) {
                highlightedMessageId = null
                return@LaunchedEffect
            }
            searchIndex = 0
            val msg = matches[0]
            highlightedMessageId = msg.id
            scope.launch {
                try {
                    val db = (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database
                    val newer = db?.messageDao()?.countNewerInThread(threadId, msg.id) ?: 0
                    listState.animateScrollToItem(newer)
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "search scroll failed", e)
                }
            }
        } catch (e: Exception) { android.util.Log.e("SMSNova", "thread search failed", e) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.Center,
        floatingActionButton = {
            if (showScrollDown) {
                IconButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f), CircleShape),
                ) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_arrow_down),
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address"))
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "call failed", e) }
                    }) {
                        NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_43), style = MaterialTheme.typography.titleMedium)
                    }
                    if (showSearch) {
                        IconButton(onClick = { showSearch = false; searchQuery = "" }) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cancel))
                        }
                    }
                    var topMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { topMenu = true }) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.novai_more), contentDescription = stringResource(R.string.more), tint = androidx.compose.ui.graphics.Color.Unspecified)
                        }
                        NovaMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "more", icon = NovaMenuIcons.iconFor("more"), tint = NovaMenuIcons.tintFor("more"), labelText = stringResource(R.string.search), onClick = { topMenu = false; showSearch = true }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "quickreplies", icon = NovaMenuIcons.iconFor("quickreplies"), tint = NovaMenuIcons.tintFor("quickreplies"), labelText = "پاسخ‌های سریع", onClick = { topMenu = false; quickReplies = com.smsnova.messenger.util.QuickRepliesPrefs.load(context); showQuickReplies = true }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "block", icon = NovaMenuIcons.iconFor("block"), tint = NovaMenuIcons.tintFor("block"), labelText = stringResource(R.string.block), onClick = { topMenu = false; vm.blockAddress() }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "hide", icon = NovaMenuIcons.iconFor("hide"), tint = NovaMenuIcons.tintFor("hide"), labelText = stringResource(R.string.hide), onClick = { topMenu = false; vm.toggleHiddenConversation() }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "channels", icon = NovaMenuIcons.iconFor("channels"), tint = NovaMenuIcons.tintFor("channels"), labelText = "انتقال گفتگو به تب دیگر", onClick = { topMenu = false; showMoveTabSheet = true }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "delete", icon = NovaMenuIcons.iconFor("delete"), tint = NovaMenuIcons.tintFor("delete"), labelText = stringResource(R.string.delete), destructive = true, onClick = { topMenu = false; vm.deleteConversation(); navController.popBackStack() }), popup = false, expanded = false, onToggle = {}, onDismiss = { topMenu = false })
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { openContactProfile(address) }) {
                        NovaAvatar(name = title, size = 38.dp, address = address)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            NovaText(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (name.isNotBlank() && address.isNotBlank() && name != address) {
                                NovaText(
                                    NovaText.bidi(address),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            } else {
                                NovaText(
                                    stringResource(R.string.sms),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
            )
            androidx.compose.animation.AnimatedVisibility(visible = showSearch) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { NovaText(stringResource(R.string.search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).focusRequester(searchFocusRequester),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (searchQuery.isNotBlank()) {
                                if (searchResults.isEmpty()) {
                                    NovaText(text = "نتیجه‌ای نیست")
                                } else {
                                    NovaText("${searchIndex + 1} از ${searchResults.size}")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                if (searchResults.isNotEmpty()) {
                                    searchIndex = (searchIndex - 1 + searchResults.size) % searchResults.size
                                    val msg = searchResults[searchIndex]
                                    highlightedMessageId = msg.id
                                    scope.launch {
                                        try {
                                            val db = (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database
                                            val newer = db?.messageDao()?.countNewerInThread(threadId, msg.id) ?: 0
                                            listState.animateScrollToItem(newer)
                                        } catch (e: Exception) { android.util.Log.e("SMSNova", "search scroll failed", e) }
                                    }
                                }
                            }) { NovaText(text = "قبلی") }
                            TextButton(onClick = {
                                if (searchResults.isNotEmpty()) {
                                    searchIndex = (searchIndex + 1) % searchResults.size
                                    val msg = searchResults[searchIndex]
                                    highlightedMessageId = msg.id
                                    scope.launch {
                                        try {
                                            val db = (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database
                                            val newer = db?.messageDao()?.countNewerInThread(threadId, msg.id) ?: 0
                                            listState.animateScrollToItem(newer)
                                        } catch (e: Exception) { android.util.Log.e("SMSNova", "search scroll failed", e) }
                                    }
                                }
                            }) { NovaText(text = "بعدی") }
                            IconButton(onClick = { showSearch = false; searchQuery = "" }) {
                                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cancel))
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column {
                if (replyTo != null) {
                    ReplyPreview(message = replyTo!!, onClose = { replyTo = null })
                }
                if (hasMultipleSims && settings.showSimChip) {
                    SettingsChipGroup(
                        options = sims.map { sim ->
                            sim.subscriptionId to (if (sim.subscriptionId == -1) stringResource(R.string.sim_auto) else "SIM ${sim.slotIndex + 1} ${sim.carrier}")
                        },
                        selected = selectedSim,
                        onSelect = { selectedSim = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        scrollable = true,
                    )
                }

                val lengthInfo = remember(input) {
                    try {
                        val r = android.telephony.SmsMessage.calculateLength(input, false)
                        r
                    } catch (e: Exception) {
                        intArrayOf(1, input.length, 0, 0)
                    }
                }

                val inputField: @Composable RowScope.() -> Unit = {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RCS(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                value = input,
                                onValueChange = { input = it },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    NovaText(stringResource(R.string.message), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                maxLines = 5,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                ),
                            )
                        }
                    }
                }

                val sendButton: @Composable RowScope.() -> Unit = {
                    Column(horizontalAlignment = if (rtl) Alignment.Start else Alignment.End) {
                        val density = LocalDensity.current
                        val schedulePillPositionProvider = remember(density) {
                            object : androidx.compose.ui.window.PopupPositionProvider {
                                override fun calculatePosition(
                                    anchorBounds: androidx.compose.ui.unit.IntRect,
                                    windowSize: androidx.compose.ui.unit.IntSize,
                                    layoutDirection: LayoutDirection,
                                    popupContentSize: androidx.compose.ui.unit.IntSize,
                                ): androidx.compose.ui.unit.IntOffset {
                                    val gap = with(density) { 12.dp.roundToPx() }
                                    val anchorLeft: Int = anchorBounds.left
                                    val anchorWidth: Int = anchorBounds.width
                                    val anchorTop: Int = anchorBounds.top
                                    val anchorBottom: Int = anchorBounds.bottom
                                    val popupWidth: Int = popupContentSize.width
                                    val popupHeight: Int = popupContentSize.height
                                    val windowWidth: Int = windowSize.width
                                    var x: Int = anchorLeft + (anchorWidth - popupWidth) / 2
                                    x = x.coerceIn(0, (windowWidth - popupWidth).coerceAtLeast(0))
                                    var y: Int = anchorTop - popupHeight - gap
                                    if (y < 0) y = anchorBottom + gap
                                    return androidx.compose.ui.unit.IntOffset(x, y)
                                }
                            }
                        }
                        if (showSchedulePill) {
                            androidx.compose.ui.window.Popup(
                                popupPositionProvider = schedulePillPositionProvider,
                                onDismissRequest = { showSchedulePill = false },
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = true,
                                    enter = androidx.compose.animation.core.tween<Float>(180).let { androidx.compose.animation.scaleIn(initialScale = 0.8f) + androidx.compose.animation.fadeIn() },
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(
                                            shape = RCS(23.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shadowElevation = 4.dp,
                                        ) {
                                            Column {
                                                Row(
                                                    Modifier
                                                        .height(46.dp)
                                                        .padding(horizontal = 14.dp)
                                                        .clickable {
                                                            scheduleOpened = true
                                                            showSchedule = true
                                                            showSchedulePill = false
                                                        },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(androidx.compose.ui.res.painterResource(R.drawable.novai_scheduled), contentDescription = stringResource(R.string.scheduled), tint = androidx.compose.ui.graphics.Color.Unspecified, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    NovaText(text = "زمان‌بندی ارسال", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                        // triangle pointer
                                        Box(
                                            Modifier
                                                .size(10.dp)
                                                .graphicsLayer { rotationZ = 45f }
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        val isPending = pendingSendText != null
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(if (isPending) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary)
                                .pointerInput(isPending) {
                                    detectTapGestures(
                                        onTap = {
                                            if (isPending) {
                                                pendingSendJob?.cancel()
                                                input = pendingSendText ?: ""
                                                pendingSendText = null
                                                pendingSendDelay = 0
                                            } else if (showSchedulePill) showSchedulePill = false
                                            else if (input.isNotBlank()) {
                                                val delaySec = com.smsnova.messenger.util.AppSettings.prefs(context).getInt("send_delay_sec", 0)
                                                val text = input
                                                val sim = selectedSim
                                                val rId = replyTo?.id; val rBody = replyTo?.body; val rAddr = replyTo?.address
                                                input = ""
                                                replyTo = null
                                                if (delaySec <= 0) {
                                                    vm.send(text, sim, rId, rBody, rAddr)
                                                } else {
                                                    pendingSendJob?.cancel()
                                                    pendingSendText = text
                                                    pendingSendDelay = delaySec
                                                    pendingSendJob = scope.launch {
                                                        for (left in delaySec downTo 1) {
                                                            pendingSendLeft = left
                                                            kotlinx.coroutines.delay(1000)
                                                        }
                                                        pendingSendText = null
                                                        pendingSendDelay = 0
                                                        vm.send(text, sim, rId, rBody, rAddr)
                                                    }
                                                }
                                            }
                                        },
                                        onLongPress = {
                                            showSchedulePill = true
                                            scheduleOpened = false
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isPending) {
                                val progress = if (pendingSendDelay > 0) pendingSendLeft.toFloat() / pendingSendDelay.toFloat() else 0f
                                val darkColor = MaterialTheme.colorScheme.onSurface
                                androidx.compose.foundation.Canvas(Modifier.size(44.dp)) {
                                    // dark ring that shortens as countdown proceeds
                                    drawArc(
                                        color = darkColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                    )
                                    // filled dark stop square
                                    val sq = size.minDimension * 0.34f
                                    drawRect(
                                        color = darkColor,
                                        topLeft = androidx.compose.ui.geometry.Offset((size.width - sq) / 2f, (size.height - sq) / 2f),
                                        size = androidx.compose.ui.geometry.Size(sq, sq),
                                    )
                                }
                            } else {
                                Icon(
                                    androidx.compose.ui.res.painterResource(R.drawable.ic_send),
                                    contentDescription = stringResource(R.string.send),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(30.dp).scale(if (rtl) -1f else 1f, 1f),
                                )
                            }
                        }
                    }
                }

                if (input.isNotBlank()) {
                    NovaText(
                        text = "پارت ${com.smsnova.messenger.util.NovaDigits.toPersian(lengthInfo[0].toString())} - مانده ${com.smsnova.messenger.util.NovaDigits.toPersian(lengthInfo[2].toString())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lengthInfo[0] > 10) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Right,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 4.dp, bottom = 2.dp),
                    )
                }
                // The send button sits on the physical right side in both directions.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (rtl) {
                        sendButton()
                        Spacer(Modifier.width(8.dp))
                        inputField()
                    } else {
                        inputField()
                        Spacer(Modifier.width(8.dp))
                        sendButton()
                    }
                }
                if (showSchedule) {
                    val nowCal = Calendar.getInstance()
                    val (jy0, jm0, jd0) = com.smsnova.messenger.util.JalaliConverter.gregorianToJalali(
                        nowCal.get(Calendar.YEAR), nowCal.get(Calendar.MONTH) + 1, nowCal.get(Calendar.DAY_OF_MONTH),
                    )
                    var selYear by remember { mutableStateOf(jy0) }
                    var selMonth by remember { mutableStateOf(jm0) }
                    var selDay by remember { mutableStateOf(jd0) }
                    var selHour by remember { mutableStateOf(nowCal.get(Calendar.HOUR_OF_DAY)) }
                    var selMinute by remember { mutableStateOf(nowCal.get(Calendar.MINUTE)) }
                    fun isLeapJalali(y: Int): Boolean = (y % 33) in setOf(1, 5, 9, 13, 17, 22, 26, 30)
                    fun maxDayOfMonth(y: Int, m: Int): Int = when {
                        m <= 6 -> 31
                        m <= 11 -> 30
                        isLeapJalali(y) -> 30
                        else -> 29
                    }
                    @Composable
                    fun WheelPicker(items: List<String>, selected: Int, onSelect: (Int) -> Unit, width: androidx.compose.ui.unit.Dp) {
                        val idx0 = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                        val state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = idx0)
                        val snap = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(lazyListState = state)
                        LaunchedEffect(selected) {
                            val idx = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                            if (state.firstVisibleItemIndex != idx) state.animateScrollToItem(idx)
                        }
                        LaunchedEffect(state) {
                            snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
                                if (!scrolling) {
                                    val idx = (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > 20) 1 else 0).coerceIn(0, (items.size - 1).coerceAtLeast(0))
                                    if (idx != selected) onSelect(idx)
                                }
                            }
                        }
                        Box(Modifier.height(120.dp).width(width)) {
                            LazyColumn(
                                state = state,
                                flingBehavior = snap,
                                contentPadding = PaddingValues(vertical = 40.dp),
                                modifier = Modifier.height(120.dp).width(width),
                            ) {
                                items(items.size, key = { it }) { i ->
                                    val dist = kotlin.math.abs(i - selected)
                                    val itemColor = if (dist == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    val itemWeight = if (dist == 0) FontWeight.Bold else if (dist == 1) FontWeight.Medium else FontWeight.Normal
                                    val itemAlpha = when (dist) { 0 -> 1f; 1 -> 0.72f; else -> 0.38f }
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(40.dp).clickable { onSelect(i) }.alpha(itemAlpha),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NovaText(
                                            text = items[i],
                                            color = itemColor,
                                            fontWeight = itemWeight,
                                        )
                                    }
                                }
                            }
                            Box(
                                Modifier.align(Alignment.Center)
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), RCS(10.dp)),
                            )
                        }
                    }
                    com.smsnova.messenger.ui.designsystem.NovaDialog(
                        onDismissRequest = { showSchedule = false },
                        title = { NovaText(text = "زمان‌بندی ارسال") },
                        content = {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WheelPicker(
                                    items = (selYear - 5..selYear + 5).map { com.smsnova.messenger.util.NovaDigits.toPersian(it.toString()) },
                                    selected = 5,
                                    onSelect = { selYear = (selYear - 5 + it) },
                                    width = 72.dp,
                                )
                                WheelPicker(
                                    items = com.smsnova.messenger.util.JalaliConverter.jalaliMonthNames.toList(),
                                    selected = (selMonth - 1).coerceIn(0, 11),
                                    onSelect = { selMonth = it + 1 },
                                    width = 96.dp,
                                )
                                WheelPicker(
                                    items = (1..maxDayOfMonth(selYear, selMonth)).map { com.smsnova.messenger.util.NovaDigits.toPersian(it.toString()) },
                                    selected = (selDay - 1).coerceIn(0, maxDayOfMonth(selYear, selMonth) - 1),
                                    onSelect = { selDay = it + 1 },
                                    width = 64.dp,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WheelPicker(
                                    items = (0..59).map { com.smsnova.messenger.util.NovaDigits.toPersian(it.toString().padStart(2, '0')) },
                                    selected = selMinute.coerceIn(0, 59),
                                    onSelect = { selMinute = it },
                                    width = 72.dp,
                                )
                                NovaText(text = ":", style = MaterialTheme.typography.titleMedium)
                                WheelPicker(
                                    items = (0..23).map { com.smsnova.messenger.util.NovaDigits.toPersian(it.toString().padStart(2, '0')) },
                                    selected = selHour.coerceIn(0, 23),
                                    onSelect = { selHour = it },
                                    width = 72.dp,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(4.dp))
                            NovaText(
                                text = com.smsnova.messenger.util.NovaDigits.toPersian("$selYear/${selMonth.toString().padStart(2, '0')}/${selDay.toString().padStart(2, '0')}  $selHour:$selMinute") + "  " + com.smsnova.messenger.util.JalaliConverter.jalaliMonthNames.getOrElse(selMonth - 1) { "" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val (gy, gm, gd) = com.smsnova.messenger.util.JalaliConverter.jalaliToGregorian(selYear, selMonth, selDay)
                                val cal = Calendar.getInstance()
                                cal.set(gy, gm - 1, gd, selHour, selMinute, 0)
                                cal.set(Calendar.MILLISECOND, 0)
                                vm.scheduleMessage(input, cal.timeInMillis)
                                input = ""
                                showSchedule = false
                            }) { NovaText(text = "زمان‌بندی") }
                        },
                        dismissButton = { TextButton(onClick = { showSchedule = false }) { NovaText(text = "لغو") } },
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            ChatBackground(
                settings = settings,
                overrideType = convState?.wallpaperType?.takeIf { it != 0 },
                overrideColor = convState?.wallpaperType?.takeIf { it != 0 }?.let { convState?.wallpaperColor },
                overrideImageUri = convState?.wallpaperType?.takeIf { it != 0 }?.let { convState?.wallpaperImageUri },
                overrideBlur = convState?.wallpaperType?.takeIf { it != 0 }?.let { convState?.wallpaperBlur },
                overrideDim = convState?.wallpaperType?.takeIf { it != 0 }?.let { convState?.wallpaperDim },
                enabled = heavyReady,
            )
        val db = remember { (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database }
        val pinnedMessages by (db?.messageDao()?.getPinnedForThread(threadId) ?: kotlinx.coroutines.flow.flowOf(emptyList())).collectAsStateWithLifecycle(initialValue = emptyList())
        if (pinnedMessages.isNotEmpty()) {
            val pagerState = rememberPagerState(pageCount = { pinnedMessages.size })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().padding(padding).padding(horizontal = 12.dp, vertical = 4.dp).clipToBounds().zIndex(1f),
            ) { page ->
                val pm = pinnedMessages[page]
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val idx = messages.itemSnapshotList.items.indexOfFirst { it.id == pm.id }
                        if (idx >= 0) {
                            scope.launch { listState.animateScrollToItem(idx) }
                            highlightedMessageId = pm.id
                        }
                    },
                    shape = RCS(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(androidx.compose.ui.res.painterResource(R.drawable.novai_pin), contentDescription = null, tint = androidx.compose.ui.graphics.Color.Unspecified, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        NovaText(pm.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.togglePinMessage(pm.id) }) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cancel), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        LaunchedEffect(highlightedMessageId) {
            if (highlightedMessageId != null) {
                kotlinx.coroutines.delay(1500)
                highlightedMessageId = null
            }
        }
        if (messages.itemCount == 0 && !usingPrefetched) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NovaText(stringResource(R.string.no_messages_yet), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    NovaText(
                        stringResource(R.string.say_hello, title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).clipToBounds(),
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(top = if (pinnedMessages.isNotEmpty()) 52.dp else 12.dp, bottom = 12.dp),
            ) {
                items(
                    count = if (usingPrefetched) prefetched.size else messages.itemCount,
                    key = { index ->
                        if (usingPrefetched) prefetched.getOrNull(index)?.id ?: "prefetch-$index"
                        else messages[index]?.id ?: "placeholder-$index"
                    },
                ) { index ->
                    val msg = (if (usingPrefetched) prefetched.getOrNull(index) else messages[index]) ?: return@items
                    if (msg.id in deletedIds) return@items
                    // The list is newest-first and reversed, so the day label belongs above the OLDEST message of a day.
                    val total = if (usingPrefetched) prefetched.size else messages.itemCount
                    val prev = if (index + 1 < total) {
                        if (usingPrefetched) prefetched.getOrNull(index + 1) else messages[index + 1]
                    } else null
                    Column {
                        if (prev == null || !sameDay(prev.date, msg.date)) {
                            DayDivider(msg.date)
                        }
                        val onReactStable = remember(msg.id, vm) { { emoji: String -> vm.toggleReaction(msg.id, emoji) } }
                        val onReplyStable = remember(msg.id) { { replyTo = msg } }
                        val onDeleteStable = remember(msg.id, vm) { { deletedIds.add(msg.id); vm.deleteMessage(msg.id) } }
                        val onPinStable = remember(msg.id, vm) { { vm.togglePinMessage(msg.id) } }
                        BubbleView(
                            msg = msg,
                            settings = effectiveSettings,
                            onReact = onReactStable,
                            onReply = onReplyStable,
                            onDelete = onDeleteStable,
                            onPin = onPinStable,
                            highlighted = (highlightedMessageId == msg.id),
                            fontScale = fontScale,
                            onTapAction = if (gestureTap != "none") { { applyGesture(gestureTap) } } else null,
                            onLongPressAction = if (gestureLongpress != "none") { { applyGesture(gestureLongpress) } } else null,
                            onDoubleTapAction = if (gestureDoubletap != "none") { { applyGesture(gestureDoubletap) } } else null,
                            bubbleSource = vm,
                        )
                    }
                }
                if (usingPrefetched) {
                    when (messages.loadState.refresh) {
                        is androidx.paging.LoadState.Loading -> item {
                            Box(
                                Modifier.fillMaxWidth().padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                        is androidx.paging.LoadState.Error -> item {
                            TextButton(
                                onClick = { messages.retry() },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NovaText(stringResource(R.string.retry_loading_messages))
                            }
                        }
                        else -> Unit
                    }
                } else {
                    when (messages.loadState.append) {
                        is androidx.paging.LoadState.Loading -> item {
                            Box(
                                Modifier.fillMaxWidth().padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                        is androidx.paging.LoadState.Error -> item {
                            TextButton(
                                onClick = { messages.retry() },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NovaText(stringResource(R.string.retry_loading_messages))
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        }
    }
}

private fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

@Composable
private fun DayDivider(date: Long) {
    val today = stringResource(R.string.today)
    val yesterday = stringResource(R.string.yesterday)
    val text = remember(date, today, yesterday) { NovaDate.dayLabel(date, today, yesterday) }
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RCS(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            NovaText(
                text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReplyPreview(message: Message, onClose: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .clip(RCS(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                NovaText(
                    stringResource(R.string.replying_to, message.address),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                NovaText(
                    NovaText.bidi(message.body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onClose) { NovaText(stringResource(R.string.cancel)) }
        }
    }
}

private fun bubbleShape(sent: Boolean, rtl: Boolean, radius: Dp): RoundedCornerShape {
    val tail = 6.dp
    // (topStart, topEnd, bottomEnd, bottomStart)
    return when {
        sent && rtl -> RCS(radius, radius, radius, tail)
        sent -> RCS(radius, radius, tail, radius)
        rtl -> RCS(radius, radius, tail, radius)
        else -> RCS(radius, radius, radius, tail)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(msg: Message, onReact: (String) -> Unit, onReply: () -> Unit, onDelete: () -> Unit = {}) {
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isSent = msg.type == 2
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }
    var tokenMenuOpen by remember { mutableStateOf(false) }
    var tokenValue by remember { mutableStateOf("") }
    var tokenType by remember { mutableStateOf("") }
    val timeText = remember(msg.date) { NovaDate.time(msg.date) }
    val ns = com.smsnova.messenger.util.NovaSettingsHolder.current
    val bubbleRadii = listOf(22.dp, 14.dp, 8.dp, 18.dp, 24.dp)
    val radius = bubbleRadii.getOrElse(ns.bubbleShape.coerceIn(0, bubbleRadii.lastIndex)) { bubbleRadii[0] }
    val sentColor = if (ns.sentBubbleColor != 0L) androidx.compose.ui.graphics.Color(ns.sentBubbleColor) else NovaBubbleColors.getOrElse(NovaAppearance.bubbleColorIndex) { NovaBubbleColors[0] }
    val receivedColor = if (ns.receivedBubbleColor != 0L) androidx.compose.ui.graphics.Color(ns.receivedBubbleColor) else MaterialTheme.colorScheme.surfaceContainerHigh
    val bubbleColor = if (isSent) sentColor else receivedColor
    val textColor = if (isSent) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = textColor.copy(alpha = 0.7f)
    val linkColor = if (isSent) Col(0xFFD8E8FF.toInt()) else MaterialTheme.colorScheme.primary
    val tx = remember(msg.body) { com.smsnova.messenger.bank.BankMessageParser.parse(msg.body) }
    val bankSigned = msg.bankNote != null || tx != null || com.smsnova.messenger.util.BankingClassifier.isBanking("", msg.body)
    val body = remember(msg.body, linkColor, bankSigned, ns.digitMode) {
        NovaText.format(msg.body, linkColor, digitMode = if (bankSigned) com.smsnova.messenger.util.NovaDigits.Mode.LATIN else com.smsnova.messenger.util.NovaDigits.modeFromInt(ns.digitMode), signedColors = true, bankAmountRange = null, bankAmountColor = null)
    }
    // Sent messages stay on the physical right side in RTL layouts.
    val alignment = if (isSent == rtl) Alignment.Start else Alignment.End

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = when (ns.bubbleDensity) { 0 -> 0.dp; 2 -> 6.dp; else -> 2.dp }),
        horizontalAlignment = alignment,
    ) {
        Box {
            Surface(
                shape = bubbleShape(isSent, rtl, radius),
                color = if (ns.bubbleGradient && isSent) Color.Transparent else bubbleColor,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = if (ns.bubbleBorder) 0.55f else 0.25f),
                ),
                modifier = Modifier
                    .graphicsLayer { alpha = ns.bubbleOpacity; compositingStrategy = CompositingStrategy.ModulateAlpha }
                    .then(
                        if (ns.bubbleGradient && isSent)
                            Modifier.background(
                                androidx.compose.ui.graphics.Brush.linearGradient(listOf(sentColor, MaterialTheme.colorScheme.secondary)),
                                RCS(ns.bubbleRadius.dp),
                            )
                        else Modifier
                    )
                    .widthIn(min = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * (ns.bubbleMinWidth.coerceIn(0, 100) / 100f)).dp.coerceAtLeast(56.dp), max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * (ns.bubbleMaxWidth.coerceIn(50, 100) / 100f)).dp)
                    .combinedClickable(onClick = {}, onLongClick = { menuOpen = true }),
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
                                androidx.compose.ui.res.painterResource(R.drawable.ic_play_arrow),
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
                            style = MaterialTheme.typography.bodyLarge.copy(color = textColor, textDirection = TextDirection.Content),
                            onTextLayout = { layoutResult = it },
                            modifier = Modifier.pointerInput(body) {
                                detectTapGestures(
                                    onTap = { pos ->
                                        val lr = layoutResult ?: return@detectTapGestures
                                        val off = lr.getOffsetForPosition(pos)
                                        val ann = body.getStringAnnotations(off, off).firstOrNull()
                                        when (ann?.tag) {
                                            NovaText.URL_TAG -> NovaText.openLink(context, ann.item)
                                            NovaText.EMAIL_TAG -> {
                                                val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${ann.item}"))
                                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "email failed", e) }
                                            }
                                            else -> if (ann != null) {
                                                tokenValue = ann.item
                                                tokenType = ann.tag
                                                tokenMenuOpen = true
                                                try {
                                                    (context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(30)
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
                            com.smsnova.messenger.ui.designsystem.MessageStatusIndicator(
                                style = ns.messageStatusStyle,
                                status = when (msg.status) {
                                    1 -> 1
                                    2 -> 2
                                    3 -> 4
                                    else -> 0
                                },
                                color = metaColor,
                                size = 14.dp,
                            )
                        }
                    }
                }
            }
            NovaMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                        NovaText(
                            emoji,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    menuOpen = false
                                    onReact(emoji)
                                }
                                .padding(8.dp),
                        )
                    }
                }
                HorizontalDivider()
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "reply", icon = NovaMenuIcons.iconFor("reply"), tint = NovaMenuIcons.tintFor("reply"), labelText = stringResource(R.string.reply), onClick = { menuOpen = false; onReply() }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy", icon = NovaMenuIcons.iconFor("copy"), tint = NovaMenuIcons.tintFor("copy"), labelText = stringResource(R.string.copy), onClick = { menuOpen = false; clipboard.setText(AnnotatedString(msg.body)) }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "delete", icon = NovaMenuIcons.iconFor("delete"), tint = NovaMenuIcons.tintFor("delete"), labelText = stringResource(R.string.delete), destructive = true, onClick = { menuOpen = false; onDelete() }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
            }
            NovaMenu(expanded = tokenMenuOpen, onDismissRequest = { tokenMenuOpen = false }) {
                when (tokenType) {
                    NovaText.PHONE_TAG, NovaText.CARD_TAG, NovaText.NUMBER_TAG, NovaText.IBAN_TAG -> {
                        com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy", icon = NovaMenuIcons.iconFor("copy"), tint = NovaMenuIcons.tintFor("copy"), labelText = stringResource(R.string.copy), onClick = {
                            tokenMenuOpen = false
                            val digits = NovaText.digitsOnly(tokenValue)
                            clipboard.setText(AnnotatedString(if (tokenType == NovaText.PHONE_TAG) tokenValue.replace(" ", "") else digits))
                            com.smsnova.messenger.util.NovaToast.show(context, context.getString(R.string.copied))
                        }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    }
                }
                if (tokenType == NovaText.PHONE_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "call", icon = NovaMenuIcons.iconFor("call"), tint = NovaMenuIcons.tintFor("call"), labelText = androidx.compose.ui.res.stringResource(R.string.call_action), onClick = {
                        tokenMenuOpen = false
                        val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${NovaText.digitsOnly(tokenValue)}"))
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "call failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "sms", icon = NovaMenuIcons.iconFor("sms"), tint = NovaMenuIcons.tintFor("sms"), labelText = androidx.compose.ui.res.stringResource(R.string.send_message_action), onClick = {
                        tokenMenuOpen = false
                        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${NovaText.digitsOnly(tokenValue)}"))
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "sms failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "contact", icon = NovaMenuIcons.iconFor("contact"), tint = NovaMenuIcons.tintFor("contact"), labelText = androidx.compose.ui.res.stringResource(R.string.add_to_contacts), onClick = {
                        tokenMenuOpen = false
                        val i = Intent(Intent.ACTION_INSERT).apply {
                            type = "vnd.android.cursor.dir/contact"
                            putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, NovaText.digitsOnly(tokenValue))
                        }
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(i) } catch (e: Exception) { android.util.Log.e("SMSNova", "contact failed", e) }
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                }
                if (tokenType == NovaText.CARD_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy_space", icon = NovaMenuIcons.iconFor("copy_space"), tint = NovaMenuIcons.tintFor("copy_space"), labelText = androidx.compose.ui.res.stringResource(R.string.copy_with_space), onClick = {
                        tokenMenuOpen = false
                        val digits = NovaText.digitsOnly(tokenValue)
                        val grouped = digits.chunked(4).joinToString(" ")
                        clipboard.setText(AnnotatedString(grouped))
                        com.smsnova.messenger.util.NovaToast.show(context, context.getString(R.string.copied))
                    }), popup = false, expanded = false, onToggle = {}, onDismiss = { tokenMenuOpen = false })
                }
                if (tokenType == NovaText.URL_TAG) {
                    com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "copy_url", icon = NovaMenuIcons.iconFor("copy_url"), tint = NovaMenuIcons.tintFor("copy_url"), labelText = stringResource(R.string.copy), onClick = {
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
