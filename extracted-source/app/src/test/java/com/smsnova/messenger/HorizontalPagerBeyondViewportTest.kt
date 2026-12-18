package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HorizontalPagerBeyondViewportTest {
    @Test
    fun horizontalPagerUsesBeyondViewportPageCount() {
        val file = File("src/main/java/com/smsnova/messenger/ui/screens/ConversationListScreen.kt")
        assertTrue(file.exists())
        val text = file.readText()
        assertTrue(
            "HorizontalPager must be called with beyondViewportPageCount",
            text.contains("HorizontalPager(") && text.contains("beyondViewportPageCount ="),
        )
    }
}
