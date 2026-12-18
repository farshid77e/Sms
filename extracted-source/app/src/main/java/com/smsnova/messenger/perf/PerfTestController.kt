@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.smsnova.messenger.perf

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.lazy.LazyListState
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope

/**
 * Small bridge between the inbox screen and the performance lab. The inbox
 * registers its PagerState and the current page's LazyListState here; the lab
 * drives programmatic scenarios through them instead of synthetic touch events.
 */
object PerfTestController {
    @Volatile
    var pagerState: PagerState? = null

    @Volatile
    var listState: LazyListState? = null

    @Volatile
    var navController: NavController? = null

    @Volatile
    var appScope: CoroutineScope? = null

    @Volatile
    var firstThreadId: Long? = null

    @Volatile
    var pageCount: Int = 0

    fun register(pager: PagerState?, list: LazyListState?, pages: Int) {
        pagerState = pager
        listState = list
        pageCount = pages
    }

    fun clear() {
        pagerState = null
        listState = null
        navController = null
        appScope = null
        firstThreadId = null
        pageCount = 0
    }
}
