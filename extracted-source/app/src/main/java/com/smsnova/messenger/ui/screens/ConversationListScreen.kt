package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText


import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.*
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.ui.designsystem.NovaSheet
import com.smsnova.messenger.ui.designsystem.NovaDialog
import com.smsnova.messenger.ui.designsystem.NovaMenu
import com.smsnova.messenger.ui.designsystem.NovaMenuItem
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.tileBrush
import com.smsnova.messenger.ui.designsystem.NovaBrandGradient
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTabChip
import com.smsnova.messenger.ui.designsystem.SettingsCheckbox
import com.smsnova.messenger.ui.designsystem.SettingsChipGroup
import com.smsnova.messenger.ui.designsystem.SettingsColorSwatch
import com.smsnova.messenger.ui.designsystem.menu.NovaActionSheet
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem as NovaMenuItem2
import com.smsnova.messenger.ui.designsystem.menu.NovaTint
import com.smsnova.messenger.ui.chat.ChatBackground
import com.smsnova.messenger.ui.designsystem.NovaHeroHeader
import com.smsnova.messenger.ui.designsystem.UnreadBadge
import com.smsnova.messenger.ui.viewmodel.ConversationListViewModel
import com.smsnova.messenger.util.AppSettings
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.util.NovaTabs
import com.smsnova.messenger.util.AvatarColors
import com.smsnova.messenger.util.BankingClassifier
import com.smsnova.messenger.util.NovaText
import com.smsnova.messenger.util.NovaDigits
import com.smsnova.messenger.ui.designsystem.NovaTile
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(navController: NavController) {
    com.smsnova.messenger.perf.TrackRecompositions("ConversationListScreen")
    if (com.smsnova.messenger.perf.PerfFlags.noTabBarDraw) com.smsnova.messenger.perf.PerfFlags.bump("noTabBarDraw")
    if (com.smsnova.messenger.perf.PerfFlags.noPagerPrefetch) com.smsnova.messenger.perf.PerfFlags.bump("noPagerPrefetch")
    val vm: ConversationListViewModel = viewModel()
    val liveConversations by vm.conversations.collectAsStateWithLifecycle()
    val snippets by vm.snippets.collectAsStateWithLifecycle()
    val yesterdayStr = stringResource(R.string.yesterday)
    val noMessagesStr = stringResource(R.string.no_messages_yet)
    val latestConversations = rememberUpdatedState(liveConversations)
    var frozenConversations by remember { mutableStateOf<List<Conversation>?>(null) }
    val conversations = frozenConversations ?: liveConversations
    val snackbarHostState = remember { SnackbarHostState() }
    // One LazyListState per tab key, kept for as long as the screen lives.
    val listStates = remember { HashMap<String, LazyListState>() }
    val fabExpanded = remember { mutableStateOf(true) }
    // One real 1dp draw after the first frame warms the gradient and round-clip shaders.
    var warmupVisible by remember { mutableStateOf(false) }
    val warmupPillBrush = remember { Brush.linearGradient(listOf(Col(0xFF3B82F6.toInt()), Col(0xFF8B5CF6.toInt()))) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        warmupVisible = true
        withFrameNanos { }
        withFrameNanos { }
        warmupVisible = false
    }
    val debug by vm.debug.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settingsRepo = remember { com.smsnova.messenger.data.settings.SettingsRepository.get(context) }
    val appSettings by settingsRepo.settings.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(AppSettings.defaultFilter(context)) }
    val swipePrefs = remember(context) { AppSettings.prefs(context) }
    val savedTabKey = remember { swipePrefs.getString(AppSettings.KEY_LAST_TAB, null) }
    var selectedTab by remember { mutableStateOf(savedTabKey?.takeIf { !it.startsWith("custom:") } ?: "all") }
    var activeTabId by remember { mutableStateOf(savedTabKey?.takeIf { it.startsWith("custom:") }?.removePrefix("custom:")) }
    val customTabs = NovaTabs.tabs.toList()
    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    var moreOpen by remember { mutableStateOf(false) }
    fun exitSelection() { selectionMode = false; selectedIds.clear() }
    var avatarConv by remember { mutableStateOf<Conversation?>(null) }
    var chatLookConv by remember { mutableStateOf<Conversation?>(null) }
    var chatLookSent by remember { mutableStateOf(0L) }
    var chatLookReceived by remember { mutableStateOf(0L) }
    var chatLookWallpaperType by remember { mutableStateOf(0) }
    var showChatLookSentPicker by remember { mutableStateOf(false) }
    var showChatLookReceivedPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = selectionMode) { exitSelection() }
    val tabKeys = remember(customTabs) {
        listOf("all", "banking", "operator", "personal", "promo", "unread") +
            customTabs.map { "custom:${it.id}" }
    }
    val currentTabKey = if (activeTabId != null) "custom:$activeTabId" else selectedTab
    fun selectTab(key: String) {
        if (key.startsWith("custom:")) {
            activeTabId = key.removePrefix("custom:")
        } else {
            selectedTab = key
            activeTabId = null
        }
        swipePrefs.edit().putString(AppSettings.KEY_LAST_TAB, key).apply()
    }
    val tabSwipeEnabled = swipePrefs.getBoolean(AppSettings.KEY_TAB_SWIPE, true)
    LaunchedEffect(Unit) {
        vm.refresh()
        val pending = com.smsnova.messenger.MainActivity.pendingThreadId
        if (pending != null && pending > 0) {
            com.smsnova.messenger.MainActivity.pendingThreadId = null
            navController.navigate("chat/$pending")
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.syncNow()
    }

    val unread = conversations.sumOf { it.unreadCount }
    val pinnedCount = conversations.count { it.isPinned }
    // Classify each thread once per list change instead of once per redraw.
    val categories = remember(conversations) {
        val banking = HashSet<Long>()
        val operator = HashSet<Long>()
        val personal = HashSet<Long>()
        for (c in conversations) {
            val isB = BankingClassifier.isBanking(c.address, c.snippet ?: "")
            val isO = !isB && c.address.filter { it.isDigit() }.length in 1..6 && c.address.all { it.isDigit() || it == '+' }
            val isP = !isB && !isO &&
                ((c.recipientName != null && c.recipientName != c.address) || c.address.filter { it.isDigit() }.length >= 7)
            when {
                isB -> banking.add(c.threadId)
                isO -> operator.add(c.threadId)
                isP -> personal.add(c.threadId)
            }
        }
        Triple(banking, operator, personal)
    }
    val bankingSet = categories.first
    val operatorSet = categories.second
    val personalSet = categories.third
    val bankingCount = bankingSet.size
    val operatorCount = operatorSet.size
    val personalCount = personalSet.size
    val promoCount = conversations.size - bankingCount - operatorCount - personalCount
    val bankingUnread = conversations.filter { it.threadId in bankingSet }.sumOf { it.unreadCount }
    val operatorUnread = conversations.filter { it.threadId in operatorSet }.sumOf { it.unreadCount }
    val personalUnread = conversations.filter { it.threadId in personalSet }.sumOf { it.unreadCount }
    val promoUnread = conversations.filter { it.threadId !in bankingSet && it.threadId !in operatorSet && it.threadId !in personalSet }.sumOf { it.unreadCount }
    val pinnedUnread = conversations.filter { it.isPinned }.sumOf { it.unreadCount }

    val enabledDefaultTabs = remember(appSettings) {
        val set = appSettings.tabVisibility.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        set.add("all")
        set
    }
    val tabEntries = remember(
        customTabs, conversations, unread, pinnedCount,
        bankingUnread, operatorUnread, personalUnread, promoUnread, pinnedUnread,
        enabledDefaultTabs,
    ) {
        buildList {
            if (enabledDefaultTabs.contains("all")) add(NovaTabEntry("all", "همه", unread.takeIf { it > 0 }))
            if (enabledDefaultTabs.contains("banking")) add(NovaTabEntry("banking", "بانکی", bankingUnread.takeIf { it > 0 }))
            if (enabledDefaultTabs.contains("operator")) add(NovaTabEntry("operator", "اپراتورها", operatorUnread.takeIf { it > 0 }))
            if (enabledDefaultTabs.contains("personal")) add(NovaTabEntry("personal", "گفتگوها", personalUnread.takeIf { it > 0 }))
            if (enabledDefaultTabs.contains("promo")) add(NovaTabEntry("promo", "تبلیغات", promoUnread.takeIf { it > 0 }))
            if (enabledDefaultTabs.contains("unread")) add(NovaTabEntry("unread", "خوانده‌نشده", unread.takeIf { it > 0 }))
            customTabs.forEach { add(NovaTabEntry("custom:${it.id}", it.name, null)) }
        }
    }
    val initialPage = tabEntries.indexOfFirst { it.key == currentTabKey }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tabEntries.size })
    val pagerTabKey by remember(tabEntries) { derivedStateOf { tabEntries.getOrNull(pagerState.currentPage)?.key ?: "all" } }
    val currentListState = remember(pagerTabKey) { listStates.getOrPut(pagerTabKey) { LazyListState() } }
    if (!com.smsnova.messenger.perf.PerfFlags.staticHeader) {
        LaunchedEffect(currentListState, pagerTabKey) {
            var prev = currentListState.firstVisibleItemIndex
            snapshotFlow { currentListState.firstVisibleItemIndex }.collect { idx ->
                fabExpanded.value = idx <= prev
                prev = idx
            }
        }
    }
    LaunchedEffect(currentListState, pagerTabKey) {
        snapshotFlow { currentListState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) com.smsnova.messenger.perf.PerfLabels.set(com.smsnova.messenger.perf.PerfLabels.LIST_SCROLL)
        }
    }
    LaunchedEffect(pagerState, tabEntries) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val idx = page.coerceIn(0, (tabEntries.size - 1).coerceAtLeast(0))
            val key = tabEntries.getOrNull(idx)?.key
            if (key != null) selectTab(key)
        }
    }
    val beyondViewport = 1
    // Labels and the pager position feed the frame recorder, so a slow frame
    // in the report shows which gesture produced it.
    DisposableEffect(pagerState) {
        com.smsnova.messenger.perf.PerfRecorder.pageProvider = {
            pagerState.currentPage + pagerState.currentPageOffsetFraction
        }
        onDispose { com.smsnova.messenger.perf.PerfRecorder.pageProvider = null }
    }
    DisposableEffect(pagerState, currentListState, tabEntries.size, pagerTabKey) {
        com.smsnova.messenger.perf.PerfTestController.register(pagerState, currentListState, tabEntries.size)
        com.smsnova.messenger.perf.PerfTestController.navController = navController
        com.smsnova.messenger.perf.PerfTestController.firstThreadId = conversations.firstOrNull()?.threadId
        onDispose { com.smsnova.messenger.perf.PerfTestController.clear() }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                if (com.smsnova.messenger.perf.PerfLabels.current != com.smsnova.messenger.perf.PerfLabels.TAB_SWIPE_DRAG &&
                    com.smsnova.messenger.perf.PerfLabels.current != com.smsnova.messenger.perf.PerfLabels.TAB_SETTLE
                ) {
                    com.smsnova.messenger.perf.PerfLabels.set(com.smsnova.messenger.perf.PerfLabels.LIST_SCROLL)
                }
            } else if (com.smsnova.messenger.perf.PerfLabels.current == com.smsnova.messenger.perf.PerfLabels.LIST_SCROLL) {
                com.smsnova.messenger.perf.PerfLabels.pulse(com.smsnova.messenger.perf.PerfLabels.TAB_SETTLE, 400L)
            }
        }
    }
    LaunchedEffect(debug.syncing) {
        com.smsnova.messenger.perf.PerfLabels.set(
            if (debug.syncing) com.smsnova.messenger.perf.PerfLabels.SYNC_RUNNING
            else com.smsnova.messenger.perf.PerfLabels.IDLE
        )
    }

    val pageConversationsByKey = remember(conversations, customTabs, categories) {
        val (banking, operator, personal) = categories
        fun overrideOf(c: Conversation): String? =
            com.smsnova.messenger.util.AppSettings.prefs(context).getString("conv_tab_${c.threadId}", null)
        buildMap<String, List<Conversation>> {
            for (key in tabKeys) {
                val tab = customTabs.firstOrNull { it.id == key.removePrefix("custom:") }
                put(key, when {
                    tab != null -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        val q = tab.keyword.trim()
                        q.isEmpty() || listOfNotNull(c.recipientName, c.address, c.snippet)
                            .any { it.contains(q, ignoreCase = true) }
                    }
                    key == "unread" -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        c.unreadCount > 0
                    }
                    key == "banking" -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        c.threadId in banking
                    }
                    key == "operator" -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        c.threadId in operator
                    }
                    key == "personal" -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        c.threadId in personal
                    }
                    key == "promo" -> conversations.filter { c ->
                        val o = overrideOf(c)
                        if (o != null) return@filter o == key
                        c.threadId !in banking && c.threadId !in operator && c.threadId !in personal
                    }
                    else -> conversations
                })
            }
        }
    }
    val currentTabConversations = pageConversationsByKey[pagerTabKey] ?: emptyList()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { com.smsnova.messenger.ui.designsystem.overlay.NovaSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!selectionMode) {
            com.smsnova.messenger.perf.TrackRecompositions("Fab")
            ExtendedFloatingActionButton(
                expanded = if (com.smsnova.messenger.perf.PerfFlags.staticHeader) true else fabExpanded.value,
                onClick = { navController.navigate("compose") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                icon = { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { NovaText(stringResource(R.string.new_message), fontWeight = FontWeight.SemiBold) },
            )
        }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            if (warmupVisible) {
                Box(Modifier.size(1.dp)) {
                    Box(Modifier.size(1.dp).clip(CircleShape).background(NovaBrandGradient))
                    Box(Modifier.size(1.dp).clip(RCS(18.dp)).background(warmupPillBrush))
                }
            }
            if (com.smsnova.messenger.perf.PerfFlags.noBackdrop) com.smsnova.messenger.perf.PerfFlags.bump("noBackdrop")
            if (!com.smsnova.messenger.perf.PerfFlags.noBackdrop) {
                ChatBackground(settings = com.smsnova.messenger.util.NovaSettingsHolder.current, forList = true)
            }
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (selectionMode) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { exitSelection() }) {
                                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cancel))
                            }
                            NovaText(
                                text = stringResource(R.string.selected_count, selectedIds.size),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                selectedIds.clear()
                                selectedIds.addAll(currentTabConversations.map { it.threadId })
                                if (selectedIds.isEmpty()) exitSelection()
                            }) {
                                NovaText(stringResource(R.string.select_all))
                            }
                            // three-dot removed; hide is now a pill below
                        }
                        val allPinned = selectedIds.isNotEmpty() && conversations.filter { it.threadId in selectedIds }.all { it.isPinned }
                        val allMuted = selectedIds.isNotEmpty() && conversations.filter { it.threadId in selectedIds }.all { it.isMuted }
                        val pillBg = Col(0xFF262B34.toInt())
                        val pillText = Col(0xFFF1F5F9.toInt())
                        @Composable
                        fun Pill(iconRes: Int, label: String, onClick: () -> Unit) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RCS(12.dp))
                                    .background(pillBg)
                                    .clickable(onClick = onClick),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Icon(androidx.compose.ui.res.painterResource(iconRes), contentDescription = label, tint = androidx.compose.ui.graphics.Color.Unspecified, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.height(3.dp))
                                    NovaText(text = label, fontSize = 9.sp, color = pillText, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(R.drawable.novai_spam, "اسپم") { val ids = selectedIds.toList(); vm.markSpamThreads(ids); exitSelection() }
                            Pill(R.drawable.novai_markread, "خوانده\u200cشده") { val ids = selectedIds.toList(); vm.markReadThreads(ids); exitSelection() }
                            Pill(R.drawable.novai_mute, if (allMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)) { val ids = selectedIds.toList(); vm.setMutedThreads(ids, !allMuted); exitSelection() }
                            Pill(R.drawable.novai_pin, if (allPinned) stringResource(R.string.unpin) else stringResource(R.string.pin)) { val ids = selectedIds.toList(); vm.setPinnedThreads(ids, !allPinned); exitSelection() }
                            Pill(R.drawable.novai_delete, "حذف") {
                                val ids = selectedIds.toList()
                                vm.deleteThreads(ids)
                                exitSelection()
                                scope.launch {
                                    val r = snackbarHostState.showSnackbar(message = context.getString(R.string.moved_to_trash), actionLabel = context.getString(R.string.undo), duration = SnackbarDuration.Short)
                                    if (r == SnackbarResult.ActionPerformed) vm.restoreThreads(ids)
                                }
                            }
                            Pill(R.drawable.novai_archive, "بایگانی") {
                                val ids = selectedIds.toList()
                                vm.archiveThreads(ids)
                                exitSelection()
                                scope.launch {
                                    val r = snackbarHostState.showSnackbar(message = context.getString(R.string.archived), actionLabel = context.getString(R.string.undo), duration = SnackbarDuration.Short)
                                    if (r == SnackbarResult.ActionPerformed) vm.unarchiveThreads(ids)
                                }
                            }
                            Pill(R.drawable.novai_hide, "پنهان") {
                                val ids = selectedIds.toList()
                                vm.setHiddenThreads(ids, true)
                                exitSelection()
                            }
                        }
                    }
                } else {
                NovaHeroHeader(
                    title = stringResource(R.string.messages),
                    subtitle = when {
                        unread > 0 -> stringResource(R.string.unread_summary, unread, conversations.size)
                        conversations.isEmpty() -> stringResource(R.string.inbox_empty)
                        else -> stringResource(R.string.conversation_count, conversations.size)
                    },
                ) {
                    IconButton(onClick = { navController.navigate("search") }) {
                        Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.search))
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.more), tint = androidx.compose.ui.graphics.Color.Unspecified)
                        }
                        NovaMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "banking", icon = NovaMenuIcons.iconFor("banking"), tint = NovaMenuIcons.tintFor("banking"), labelText = stringResource(R.string.menu_banking), onClick = { menuOpen = false; navController.navigate("banking") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "scheduled", icon = NovaMenuIcons.iconFor("scheduled"), tint = NovaMenuIcons.tintFor("scheduled"), labelText = stringResource(R.string.scheduled), onClick = { menuOpen = false; navController.navigate("scheduled") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "quickreplies", icon = NovaMenuIcons.iconFor("quickreplies"), tint = NovaMenuIcons.tintFor("quickreplies"), labelText = stringResource(R.string.quick_replies), onClick = { menuOpen = false; navController.navigate("quickreplies") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "channels", icon = NovaMenuIcons.iconFor("channels"), tint = NovaMenuIcons.tintFor("channels"), labelText = stringResource(R.string.channels), onClick = { menuOpen = false; navController.navigate("channels") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            HorizontalDivider()
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "spam", icon = NovaMenuIcons.iconFor("spam"), tint = NovaMenuIcons.tintFor("spam"), labelText = stringResource(R.string.menu_spam_blocked), onClick = { menuOpen = false; navController.navigate("spam") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "hidden", icon = NovaMenuIcons.iconFor("hidden"), tint = NovaMenuIcons.tintFor("hidden"), labelText = stringResource(R.string.hidden), onClick = { menuOpen = false; navController.navigate("hidden") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "archive", icon = NovaMenuIcons.iconFor("archive"), tint = NovaMenuIcons.tintFor("archive"), labelText = stringResource(R.string.menu_archive), onClick = { menuOpen = false; navController.navigate("archive") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "trash", icon = NovaMenuIcons.iconFor("trash"), tint = NovaMenuIcons.tintFor("trash"), labelText = stringResource(R.string.trash), onClick = { menuOpen = false; navController.navigate("trash") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            HorizontalDivider()
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "backup", icon = NovaMenuIcons.iconFor("backup"), tint = NovaMenuIcons.tintFor("backup"), labelText = stringResource(R.string.menu_backup), onClick = { menuOpen = false; navController.navigate("backup") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                            com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView(item = com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem(id = "settings", icon = NovaMenuIcons.iconFor("settings"), tint = NovaMenuIcons.tintFor("settings"), labelText = stringResource(R.string.settings), onClick = { menuOpen = false; navController.navigate("settings") }), popup = false, expanded = false, onToggle = {}, onDismiss = { menuOpen = false })
                        }
                    }
                }
                }
                val tabScrollState = rememberScrollState()
                val tabPositions = remember(tabEntries.size) { FloatArray(tabEntries.size) }
                val tabWidths = remember(tabEntries.size) { FloatArray(tabEntries.size) }
                // Layout arrays are not state; this version bumps only on a real change
                // so drawBehind redraws the pill and the scroll sync reruns.
                var tabLayoutVersion by remember { mutableIntStateOf(0) }
                var barDragging by remember { mutableStateOf(false) }
                val pillPrimary = MaterialTheme.colorScheme.primary
                val pillSecondary = MaterialTheme.colorScheme.primary
                val pillOnPrimary = MaterialTheme.colorScheme.onPrimary
                val pillBrush = remember(pillPrimary, pillSecondary) { Brush.linearGradient(listOf(pillPrimary, pillSecondary)) }
                val pillStroke = remember(pillOnPrimary) { pillOnPrimary.copy(alpha = 0.65f) }
                // Auto-sync the tab strip with the pager (no animation). Positions use
                // page index, never draw order. Paused while the user drags the strip.
                LaunchedEffect(pagerState, tabScrollState) {
                    snapshotFlow {
                        val p = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        Triple(p, tabLayoutVersion, barDragging)
                    }.collect { (p, _, dragging) ->
                        if (dragging || tabScrollState.isScrollInProgress) return@collect
                        val n = tabEntries.size
                        if (n == 0 || tabPositions.size != n || tabWidths.size != n) return@collect
                        val i0 = kotlin.math.floor(p.toDouble()).toInt().coerceIn(0, n - 1)
                        val t = (p - i0).coerceIn(0f, 1f)
                        val i1 = kotlin.math.min(i0 + 1, n - 1)
                        val x0 = tabPositions[i0]
                        val x1 = tabPositions[i1]
                        val w0 = tabWidths[i0]
                        val w1 = tabWidths[i1]
                        val chipCenter = (x0 + (x1 - x0) * t) + (w0 + (w1 - w0) * t) / 2f
                        val viewport = tabScrollState.viewportSize.toFloat()
                        if (viewport <= 0f) return@collect
                        val maxScroll = tabScrollState.maxValue.toFloat()
                        val target = (chipCenter - viewport / 2f).coerceIn(0f, maxScroll)
                        tabScrollState.scrollTo(target.toInt())
                    }
                }
                Box(Modifier.fillMaxWidth().height(48.dp)) {
                    // Force LTR for the strip so the geometry is simple; page 0 sits on
                    // the right in the reversed chip order, and each chip restores RTL.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        barDragging = true
                                        try {
                                            waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                        } finally {
                                            barDragging = false
                                        }
                                    }
                                }
                                .horizontalScroll(tabScrollState)
                                .padding(horizontal = 12.dp)
                                .drawBehind {
                                    val n = tabEntries.size
                                    if (n == 0 || tabPositions.size != n || tabWidths.size != n) return@drawBehind
                                    if (tabLayoutVersion < 0) return@drawBehind
                                    val p = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                    val i0 = kotlin.math.floor(p.toDouble()).toInt().coerceIn(0, n - 1)
                                    val t = (p - i0).coerceIn(0f, 1f)
                                    val i1 = kotlin.math.min(i0 + 1, n - 1)
                                    val left = tabPositions[i0] + (tabPositions[i1] - tabPositions[i0]) * t
                                    val width = tabWidths[i0] + (tabWidths[i1] - tabWidths[i0]) * t
                                    if (width <= 0f) return@drawBehind
                                    val top = 6.dp.toPx()
                                    val height = 36.dp.toPx()
                                    val topLeft = androidx.compose.ui.geometry.Offset(left, top)
                                    val size = androidx.compose.ui.geometry.Size(width, height)
                                    val radius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx())
                                    drawRoundRect(
                                        brush = pillBrush,
                                        topLeft = topLeft,
                                        size = size,
                                        cornerRadius = radius,
                                    )
                                    drawRoundRect(
                                        color = pillStroke,
                                        topLeft = topLeft,
                                        size = size,
                                        cornerRadius = radius,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                        ) {
                            // Reversed draw order in LTR puts page 0 at the right.
                            for (pageIndex in tabEntries.indices.reversed()) {
                                val entry = tabEntries[pageIndex]
                                val iconRes = when (entry.key) {
                                    "all" -> R.drawable.novai_check
                                    "banking" -> R.drawable.novai_banking
                                    "operator" -> R.drawable.novai_call
                                    "personal" -> R.drawable.novai_contact
                                    "promo" -> R.drawable.novai_channels
                                    "unread" -> R.drawable.novai_markread
                                    "pinned" -> R.drawable.novai_pin
                                    else -> R.drawable.novai_more
                                }
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        if (pageIndex < tabPositions.size && pageIndex < tabWidths.size) {
                                            val pos = coords.positionInParent().x
                                            val width = coords.size.width.toFloat()
                                            var changed = false
                                            if (tabPositions[pageIndex] != pos) {
                                                tabPositions[pageIndex] = pos
                                                changed = true
                                            }
                                            if (tabWidths[pageIndex] != width) {
                                                tabWidths[pageIndex] = width
                                                changed = true
                                            }
                                            if (changed) {
                                                tabLayoutVersion++
                                                com.smsnova.messenger.perf.InAppLog.log("TAB_MEASURE idx=" + pageIndex + " pos=" + pos + " width=" + width)
                                            }
                                        }
                                    },
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                        com.smsnova.messenger.ui.designsystem.NovaTabChip(
                                            index = pageIndex,
                                            state = pagerState,
                                            label = entry.label,
                                            badge = entry.count?.let { com.smsnova.messenger.util.NovaDigits.toPersian(it.toString()) },
                                            icon = null,
                                            onClick = {
                                                val idx = pageIndex
                                                scope.launch {
                                                    pagerState.animateScrollToPage(idx)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // Unread hint for hidden chips.
            if (!debug.isDefaultSms) {
                    DefaultSmsBanner(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        onSetDefault = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val rm = context.getSystemService(RoleManager::class.java)
                                if (rm != null) roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
                            } else {
                                val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                                intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                                roleLauncher.launch(intent)
                            }
                        },
                    )
            }

                                    HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = beyondViewport,
                    modifier = Modifier.weight(1f).pointerInput(pagerState) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            com.smsnova.messenger.perf.PerfRecorder.pagesComposedBeforeDrag = beyondViewport + 1
                            com.smsnova.messenger.perf.GestureState.setDragging(true)
                            com.smsnova.messenger.perf.PerfLabels.set(com.smsnova.messenger.perf.PerfLabels.TAB_SWIPE_DRAG)
                            if (com.smsnova.messenger.perf.PerfFlags.freezeDataDuringDrag) {
                                frozenConversations = latestConversations.value
                            }
                            waitForUpOrCancellation(pass = PointerEventPass.Initial)
                            com.smsnova.messenger.perf.GestureState.setDragging(false)
                            com.smsnova.messenger.perf.PerfLabels.pulse(com.smsnova.messenger.perf.PerfLabels.TAB_SETTLE, 500L)
                            frozenConversations = null
                        }
                    },
                    userScrollEnabled = tabSwipeEnabled,
                    pageSpacing = 12.dp,
                    key = { page -> tabEntries.getOrNull(page)?.key ?: page },
                ) { page ->
                    com.smsnova.messenger.perf.TrackRecompositions("TabPage")
                    val pageKey = tabEntries.getOrNull(page)?.key ?: "all"
                    val pageConversations = pageConversationsByKey[pageKey] ?: emptyList()
                    val pageListState = remember(pageKey) { listStates.getOrPut(pageKey) { LazyListState() } }
                    LazyColumn(
                        state = pageListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 96.dp),
                    ) {
                        when {
                            pageConversations.isEmpty() && conversations.isEmpty() -> item {
                                NovaEmptyState(
                                    icon = androidx.compose.ui.res.painterResource(R.drawable.novai_sms),
                                    title = stringResource(if (debug.syncing) R.string.loading_messages else R.string.no_conversations),
                                    message = stringResource(R.string.empty_inbox_body),
                                    modifier = Modifier.fillMaxWidth().padding(top = 56.dp),
                                )
                            }
                            pageConversations.isEmpty() -> item {
                                NovaEmptyState(
                                    icon = androidx.compose.ui.res.painterResource(R.drawable.novai_sms),
                                    title = stringResource(if (filter == 1) R.string.empty_unread else R.string.empty_pinned),
                                    message = stringResource(if (filter == 1) R.string.empty_unread_body else R.string.empty_pinned_body),
                                    modifier = Modifier.fillMaxWidth().padding(top = 56.dp),
                                )
                            }
                            else -> {
                                items(pageConversations, key = { it.threadId }, contentType = { "conversation" }) { conv ->
                                    ConversationRow(
                                        conv = conv,
                                        snippets = snippets,
                                        yesterday = yesterdayStr,
                                        noMessages = noMessagesStr,
                                        selected = selectedIds.contains(conv.threadId),
                                        selectionMode = selectionMode,
                                        onPress = { vm.prefetch(conv.threadId) },
                                        onClick = {
                                            if (selectionMode) {
                                                if (selectedIds.contains(conv.threadId)) selectedIds.remove(conv.threadId)
                                                else selectedIds.add(conv.threadId)
                                                if (selectedIds.isEmpty()) exitSelection()
                                            } else {
                                                navController.navigate("chat/${conv.threadId}")
                                            }
                                        },
                                        onLongPress = {
                                            if (!selectionMode) {
                                                selectionMode = true
                                                selectedIds.clear()
                                                selectedIds.add(conv.threadId)
                                            } else {
                                                if (selectedIds.contains(conv.threadId)) selectedIds.remove(conv.threadId)
                                                else selectedIds.add(conv.threadId)
                                                if (selectedIds.isEmpty()) exitSelection()
                                            }
                                        },
                                    )
                            }
                        }
                    }
                }
            }
        }
    }

                }
    avatarConv?.let { conv ->
        AvatarColorDialog(
            onDismiss = { avatarConv = null },
            onPick = { index ->
                AvatarColors.set(context, conv.threadId, index)
                avatarConv = null
            },
        )
    }

    chatLookConv?.let { conv ->
        com.smsnova.messenger.ui.designsystem.NovaSheet(
            onDismissRequest = { chatLookConv = null },
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NovaText(stringResource(R.string.chat_look_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                NovaText(stringResource(R.string.bubble_sent_color))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0xFF6D5BFF, 0xFF3B82F6, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444).forEach { c ->
                        SettingsColorSwatch(
                            color = Color(c.toInt()),
                            selected = chatLookSent == c,
                            onClick = { chatLookSent = c },
                            size = 32.dp,
                            contentDescription = stringResource(R.string.selected),
                        )
                    }
                    OutlinedButton(onClick = { showChatLookSentPicker = true }) { NovaText(stringResource(R.string.custom_color)) }
                }
                NovaText(stringResource(R.string.bubble_received_color))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0xFFE5E7EB, 0xFFD1FAE5, 0xFFFCE7F3, 0xFFFEF3C7, 0xFFE0E7FF).forEach { c ->
                        SettingsColorSwatch(
                            color = Color(c.toInt()),
                            selected = chatLookReceived == c,
                            onClick = { chatLookReceived = c },
                            size = 32.dp,
                            contentDescription = stringResource(R.string.selected),
                        )
                    }
                    OutlinedButton(onClick = { showChatLookReceivedPicker = true }) { NovaText(stringResource(R.string.custom_color)) }
                }
                NovaText(stringResource(R.string.bubble_wallpaper))
                SettingsChipGroup(
                    options = listOf(0 to "بدون", 1 to "رنگ", 2 to "گرادیان", 3 to "الگو", 4 to "تصویر"),
                    selected = chatLookWallpaperType,
                    onSelect = { chatLookWallpaperType = it },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        scope.launch {
                            val db = (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database ?: return@launch
                            com.smsnova.messenger.data.db.ConversationStateSync.mergeColors(
                                db,
                                conv.threadId,
                                chatLookSent.takeIf { it != 0L },
                                chatLookReceived.takeIf { it != 0L },
                                chatLookWallpaperType,
                            )
                            chatLookConv = null
                        }
                    }) { NovaText(stringResource(R.string.save)) }
                    OutlinedButton(onClick = {
                        scope.launch {
                            (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database?.conversationStateDao()?.delete(conv.threadId)
                            chatLookConv = null
                        }
                    }) { NovaText(stringResource(R.string.clear)) }
                }
            }
        }
    }

    if (showChatLookSentPicker) {
        com.smsnova.messenger.ui.designsystem.NovaColorPickerSheet(
            initial = chatLookSent,
            onPick = { c -> chatLookSent = c; showChatLookSentPicker = false },
            onDismiss = { showChatLookSentPicker = false },
        )
    }
    if (showChatLookReceivedPicker) {
        com.smsnova.messenger.ui.designsystem.NovaColorPickerSheet(
            initial = chatLookReceived,
            onPick = { c -> chatLookReceived = c; showChatLookReceivedPicker = false },
            onDismiss = { showChatLookReceivedPicker = false },
        )
    }
}

private data class NovaTabEntry(val key: String, val label: String, val count: Int?)

@Composable
private fun DefaultSmsBanner(modifier: Modifier = Modifier, onSetDefault: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RCS(24.dp))
            .background(NovaBrandGradient)
            .padding(18.dp),
    ) {
        Column {
            NovaText(
                stringResource(R.string.default_banner_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            NovaText(
                stringResource(R.string.default_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSetDefault,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Col(0xFF2B2170.toInt()),
                ),
                shape = RCS(18.dp),
            ) { NovaText(stringResource(R.string.set_as_default)) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ConversationRow(
    conv: Conversation,
    snippets: Map<Long, androidx.compose.ui.text.AnnotatedString> = emptyMap(),
    yesterday: String = "",
    noMessages: String = "",
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onPress: () -> Unit = {},
) {
    val context = LocalContext.current
    val a11yEnabled = remember(context) {
        val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        am?.isEnabled == true || am?.isTouchExplorationEnabled == true
    }
    val ns = com.smsnova.messenger.util.NovaSettingsHolder.current
    val simVersion = com.smsnova.messenger.util.NovaSimState.version
    val look = ns.appLook
    val avatarColor = remember(conv.threadId) { AvatarColors.get(context, conv.threadId) }
    val yesterday = if (yesterday.isBlank()) stringResource(R.string.yesterday) else yesterday
    val dateStr = remember(conv.date, yesterday, ns.timeStyle) {
        when (ns.timeStyle) {
            0 -> NovaDate.relativeStamp(conv.date, yesterday)
            1 -> java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(conv.date))
            else -> NovaDate.listStamp(conv.date, yesterday)
        }
    }
    val name = (conv.recipientName ?: conv.address).ifBlank { stringResource(R.string.unknown) }
    val unread = conv.unreadCount > 0
    val noMessages = stringResource(R.string.no_messages_yet)
    // SIM lookups and text shaping are costly, so keep them out of every redraw.
    val simLabel: String? = remember(conv.simSubscriptionId, conv.simCarrier, simVersion, ns.showSimChip) {
        if (simVersion < 0 || !ns.showSimChip || conv.simSubscriptionId < 0 ||
            !com.smsnova.messenger.util.SimUtils.hasMultipleSims(context)
        ) {
            null
        } else {
            ("SIM ${com.smsnova.messenger.util.SimUtils.slotIndex(context, conv.simSubscriptionId) + 1} " +
                (conv.simCarrier ?: com.smsnova.messenger.util.SimUtils.carrierName(context, conv.simSubscriptionId) ?: ""))
                .trim()
        }
    }
    val vmRow: ConversationListViewModel = viewModel()
    LaunchedEffect(conv.threadId, conv.snippet, conv.address, ns.digitMode) {
        vmRow.ensureSnippet(conv.threadId, conv.address, conv.snippet, ns.digitMode)
    }
    val snippetText = snippets[conv.threadId]
        ?: remember(conv.snippet) { conv.snippet?.takeIf { it.isNotBlank() }?.let { androidx.compose.ui.text.AnnotatedString(it) } }
    val noMessagesLocal = if (noMessages.isBlank()) stringResource(R.string.no_messages_yet) else noMessages
    // Fixed snippet height keeps every row the same height for the chosen line count.
    val density = LocalDensity.current
    val snippetLines = ns.snippetLines.coerceIn(1, 3)
    val snippetHeight = with(density) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() * snippetLines }

    Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = a11yEnabled) {}
                .padding(horizontal = 0.dp, vertical = 4.dp)
                .clip(RCS(22.dp))
                .background(
                    if (com.smsnova.messenger.perf.PerfFlags.flatRows) MaterialTheme.colorScheme.surface
                    else if (selected && selectionMode) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else when (look) {
                        0 -> if (com.smsnova.messenger.perf.PerfFlags.noAlphaLayers) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
                        1 -> if (com.smsnova.messenger.perf.PerfFlags.noAlphaLayers) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLow
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                )
                .then(
                    if (com.smsnova.messenger.perf.PerfFlags.flatRows || com.smsnova.messenger.perf.PerfFlags.noShadowsBorders) Modifier
                    else if (ns.listRowBorder) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RCS(22.dp))
                    else Modifier
                )
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = if (com.smsnova.messenger.perf.PerfFlags.noRipples) null else androidx.compose.foundation.LocalIndication.current,
                    onClick = { onPress(); onClick() },
                    onLongClick = onLongPress,
                )
                .padding(horizontal = 8.dp, vertical = if (look == 2) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                SettingsCheckbox(checked = selected, onCheckedChange = { onClick() })
                Spacer(Modifier.width(8.dp))
            }
            NovaAvatar(name = name, size = if (look == 2) 40.dp else 52.dp, colorIndex = avatarColor, shape = ns.avatarShape, address = conv.address)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NovaText(
                    text = androidx.compose.ui.text.AnnotatedString(name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    color = Col(0xFF4FC3F7.toInt()),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conv.isPinned) {
                    Icon(androidx.compose.ui.res.painterResource(R.drawable.novai_pin),
                        contentDescription = stringResource(R.string.pinned),
                        modifier = Modifier.size(14.dp).padding(start = 2.dp).clearAndSetSemantics {},
                        tint = androidx.compose.ui.graphics.Color.Unspecified,
                    )
                }
                if (conv.isMuted) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.novai_mute),
                        contentDescription = stringResource(R.string.muted),
                        modifier = Modifier.size(14.dp).clearAndSetSemantics {},
                        tint = androidx.compose.ui.graphics.Color.Unspecified,
                    )
                }
                Spacer(Modifier.width(6.dp))
                NovaText(
                    dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unread) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (snippetText != null) {
                    NovaText(
                        text = snippetText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (unread) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                        maxLines = snippetLines,
                        minLines = snippetLines,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    NovaText(
                        text = noMessagesLocal,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = snippetLines,
                        minLines = snippetLines,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (unread) {
                    Spacer(Modifier.width(8.dp))
                    UnreadBadge(conv.unreadCount)
                }
                if (simLabel != null) {
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RCS(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        NovaText(
                            text = simLabel,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Modern bottom sheet with the conversation actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationActionsSheet(
    conv: Conversation,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onHide: () -> Unit,
    onAvatarColor: () -> Unit,
    onChatLook: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val ns = com.smsnova.messenger.util.NovaSettingsHolder.current
    val name = (conv.recipientName ?: conv.address).ifBlank { stringResource(R.string.unknown) }
    NovaSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RCS(28.dp, 28.dp, 0.dp, 0.dp),
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(width = 38.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RCS(20.dp))
                    .clickable(onClick = onOpen)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NovaAvatar(
                    name = name,
                    size = 46.dp,
                    colorIndex = AvatarColors.get(context, conv.threadId),
                    shape = ns.avatarShape,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    NovaText(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    NovaText(
                        conv.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    androidx.compose.ui.res.painterResource(R.drawable.novai_sms),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetAction(NovaMenuIcons.iconFor("markread"), stringResource(R.string.mark_read), 0, Modifier.weight(1f), onMarkRead)
                SheetAction(NovaMenuIcons.iconFor("pin"), stringResource(if (conv.isPinned) R.string.unpin else R.string.pin), 1, Modifier.weight(1f), onPin)
                SheetAction(R.drawable.novai_mute, stringResource(if (conv.isMuted) R.string.unmute else R.string.mute), 2, Modifier.weight(1f), onMute)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetAction(NovaMenuIcons.iconFor("hide"), stringResource(if (conv.isHidden) R.string.unhide else R.string.hide), 3, Modifier.weight(1f), onHide)
                SheetAction(R.drawable.novai_avatar_color, stringResource(R.string.avatar_color), 4, Modifier.weight(1f), onAvatarColor)
                SheetAction(R.drawable.novai_avatar_color, "ظاهر چت", 6, Modifier.weight(1f), onChatLook)
                SheetAction(NovaMenuIcons.iconFor("archive"), stringResource(R.string.archive), 5, Modifier.weight(1f), onArchive)
            }
            Spacer(Modifier.height(18.dp))
            Surface(
                onClick = onDelete,
                shape = RCS(20.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    NovaText(
                        stringResource(R.string.delete),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    NovaText(
                        stringResource(R.string.trash),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetAction(
    iconRes: Int,
    label: String,
    index: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RCS(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NovaTile(icon = androidx.compose.ui.res.painterResource(iconRes), index = index, size = 38.dp)
        Spacer(Modifier.height(8.dp))
        NovaText(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AvatarColorDialog(onDismiss: () -> Unit, onPick: (Int?) -> Unit) {
    NovaDialog(
        onDismissRequest = onDismiss,
        title = { NovaText(stringResource(R.string.avatar_color)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0..6) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(tileBrush(i))
                            .clickable { onPick(i) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(null) }) { NovaText(stringResource(R.string.cancel)) }
        },
    )
}
