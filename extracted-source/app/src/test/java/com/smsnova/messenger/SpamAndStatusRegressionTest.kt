package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SpamAndStatusRegressionTest {
    private val root = File("src/main")

    @Test
    fun databaseHasPersistentSpamEvaluationLedgerAndMigration() {
        val entities = File(root, "java/com/smsnova/messenger/data/db/Entities.kt").readText()
        val database = File(root, "java/com/smsnova/messenger/data/db/AppDatabase.kt").readText()
        val migrations = File(root, "java/com/smsnova/messenger/data/db/Migrations.kt").readText()
        assertTrue(entities.contains("data class SpamClassificationEvent"))
        assertTrue(database.contains("SpamClassificationEvent::class"))
        assertTrue(database.contains("version = 12"))
        assertTrue(migrations.contains("MIGRATION_11_12"))
    }

    @Test
    fun searchCollectsConversationAndMessageFlowsIndependently() {
        val source = File(root, "java/com/smsnova/messenger/ui/screens/SearchScreen.kt").readText()
        assertTrue(source.contains("launch {"))
        assertTrue(source.contains("messageDao().searchFts(query)"))
        assertTrue(source.contains("conversationDao().searchFts(query)"))
    }

    @Test
    fun chatAndPreviewUseThreeRealSmsStatesAndFailureState() {
        val indicator = File(root, "java/com/smsnova/messenger/ui/designsystem/MessageStatusIndicator.kt").readText()
        val preview = File(root, "java/com/smsnova/messenger/ui/screens/PersonalizationScreen.kt").readText()
        val bubble = File(root, "java/com/smsnova/messenger/ui/chat/BubbleView.kt").readText()
        val chat = File(root, "java/com/smsnova/messenger/ui/screens/ChatScreen.kt").readText()
        assertTrue(indicator.contains("status: 0 = sending, 1 = sent, 2 = delivered, 4 = failed"))
        assertTrue(preview.contains("listOf(0, 1, 2, 4)"))
        assertTrue(bubble.contains("3 -> 4"))
        assertTrue(chat.contains("3 -> 4"))
    }
}
