package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.GradientMark
import com.smsnova.messenger.ui.designsystem.NovaBrandGradient
import com.smsnova.messenger.util.AppSettings

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val pages = listOf(
        Triple(R.string.onboard_title_1, R.string.onboard_body_1, 0),
        Triple(R.string.onboard_title_2, R.string.onboard_body_2, 1),
        Triple(R.string.onboard_title_3, R.string.onboard_body_3, 2),
    )
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                GradientMark(size = 96.dp) {
                    NovaText(
                        (page + 1).toString(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                Spacer(Modifier.height(24.dp))
                NovaText(
                    stringResource(pages[page].first),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                NovaText(
                    stringResource(pages[page].second),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .size(if (i == pagerState.currentPage) 10.dp else 8.dp)
                        .background(
                            if (i == pagerState.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                )
            }
        }
        Button(
            onClick = {
                if (pagerState.currentPage < 2) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    AppSettings.prefs(context).edit().putBoolean("onboarding_done", true).apply()
                    navController.navigate("conversations") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            NovaText(if (pagerState.currentPage < 2) stringResource(R.string.next) else stringResource(R.string.get_started))
        }
        if (pagerState.currentPage < 2) {
            TextButton(onClick = {
                AppSettings.prefs(context).edit().putBoolean("onboarding_done", true).apply()
                navController.navigate("conversations") { popUpTo("onboarding") { inclusive = true } }
            }) { NovaText(stringResource(R.string.skip)) }
        }
    }
}