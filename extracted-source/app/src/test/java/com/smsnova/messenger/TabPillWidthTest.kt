package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TabPillWidthTest {
    @Test
    fun novaTabChipRevertedToTextSizeAndConversationRowsWidened() {
        val novaUi = File("src/main/java/com/smsnova/messenger/ui/designsystem/NovaUi.kt")
        assertTrue(novaUi.exists())
        val novaUiText = novaUi.readText()
        assertTrue(
            "NovaTabChip should no longer force a wide min width",
            !novaUiText.contains(".widthIn(min = 120.dp)"),
        )
        assertTrue(
            "NovaTabChip should use text-sized horizontal padding",
            novaUiText.contains(".padding(horizontal = 14.dp)"),
        )

        val listScreen = File("src/main/java/com/smsnova/messenger/ui/screens/ConversationListScreen.kt")
        assertTrue(listScreen.exists())
        val listText = listScreen.readText()
        assertTrue(
            "Conversation rows should use the full available width",
            listText.contains("modifier = Modifier.fillMaxWidth()"),
        )
        assertTrue(
            "Conversation list content padding should be reduced so rows are wider",
            listText.contains("contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 96.dp)"),
        )
    }
}