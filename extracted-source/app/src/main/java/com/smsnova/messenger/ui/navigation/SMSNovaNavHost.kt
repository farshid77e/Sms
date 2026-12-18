package com.smsnova.messenger.ui.navigation

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.smsnova.messenger.util.AppSettings
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smsnova.messenger.ui.screens.ChatScreen
import com.smsnova.messenger.ui.screens.ConversationSettingsScreen
import com.smsnova.messenger.ui.screens.DebugScreen
import com.smsnova.messenger.ui.screens.SelfTestScreen
import com.smsnova.messenger.ui.screens.PerfLabScreen
import com.smsnova.messenger.ui.screens.CrashScreen
import com.smsnova.messenger.perf.CrashReporter
import com.smsnova.messenger.ui.screens.OnboardingScreen
import com.smsnova.messenger.ui.screens.ComposeScreen
import com.smsnova.messenger.ui.screens.ConversationListScreen
import com.smsnova.messenger.ui.screens.SearchScreen
import com.smsnova.messenger.ui.screens.QuickRepliesScreen
import com.smsnova.messenger.ui.screens.ScheduledScreen
import com.smsnova.messenger.ui.screens.HiddenScreen
import com.smsnova.messenger.ui.screens.LockScreen
import com.smsnova.messenger.ui.screens.BackupRestoreScreen
import com.smsnova.messenger.ui.screens.BankingScreen
import com.smsnova.messenger.ui.screens.ChannelsScreen
import com.smsnova.messenger.ui.screens.SettingsScreen
import com.smsnova.messenger.ui.screens.SpamScreen
import com.smsnova.messenger.ui.screens.TrashScreen
import com.smsnova.messenger.ui.screens.ArchiveScreen

@Composable
fun SMSNovaNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val done = remember { AppSettings.prefs(context).getBoolean(AppSettings.KEY_ONBOARDING_DONE, false) }
    val start = when {
        CrashReporter.hasCrash(context) -> "crash"
        done -> "conversations"
        else -> "onboarding"
    }
    NavHost(
        navController = navController,
        startDestination = start,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 } },
        exitTransition = { slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 } },
        popEnterTransition = { slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) fullWidth / 8 else -fullWidth / 8 } },
        popExitTransition = { slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 } },
    ) {
        composable("onboarding") { OnboardingScreen(navController) }
        composable("conversations") {
            ConversationListScreen(navController)
        }
        composable("compose") { ComposeScreen(navController) }
        composable(
            "chat/{threadId}",
            arguments = listOf(navArgument("threadId") { type = NavType.LongType }),
            enterTransition = {
                if (com.smsnova.messenger.perf.PerfFlags.simpleNavTransition) EnterTransition.None
                else slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 }
            },
            exitTransition = {
                if (com.smsnova.messenger.perf.PerfFlags.simpleNavTransition) ExitTransition.None
                else slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 }
            },
            popEnterTransition = {
                if (com.smsnova.messenger.perf.PerfFlags.simpleNavTransition) EnterTransition.None
                else slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) fullWidth / 8 else -fullWidth / 8 }
            },
            popExitTransition = {
                if (com.smsnova.messenger.perf.PerfFlags.simpleNavTransition) ExitTransition.None
                else slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { fullWidth -> if (rtl) -fullWidth / 8 else fullWidth / 8 }
            },
        ) { backStack ->
            val threadId = backStack.arguments?.getLong("threadId") ?: 0L
            ChatScreen(threadId, navController)
        }
        composable("chatsettings/{threadId}", arguments = listOf(navArgument("threadId") { type = NavType.LongType })) { backStack ->
            val threadId = backStack.arguments?.getLong("threadId") ?: 0L
            ConversationSettingsScreen(threadId, navController)
        }
        composable("settings") { SettingsScreen(navController) }
        composable("search") { SearchScreen(navController) }
        composable("trash") { TrashScreen(navController) }
        composable("spam") { SpamScreen(navController) }
        composable("hidden") { HiddenScreen(navController) }
        composable("archive") { ArchiveScreen(navController) }
        composable("lock") { LockScreen(navController) { navController.popBackStack() } }
        composable("channels") { ChannelsScreen(navController) }
        composable("backup") { BackupRestoreScreen(navController) }
        composable("banking") { BankingScreen(navController) }
        composable("quickreplies") { QuickRepliesScreen(navController) }
        composable("scheduled") { ScheduledScreen(navController) }
        composable("debug") { DebugScreen(navController) }
        composable("selftest") { SelfTestScreen(navController) }
        composable("perflab") { PerfLabScreen(navController) }
        composable("crash") { CrashScreen(navController) }
    }
}