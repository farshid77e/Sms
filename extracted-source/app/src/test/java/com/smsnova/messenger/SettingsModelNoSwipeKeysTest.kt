package com.smsnova.messenger

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsModelNoSwipeKeysTest {
    @Test
    fun noSwipeKeysInSettingsModel() {
        val util = File("src/main/java/com/smsnova/messenger/util/AppSettings.kt").readText()
        assertFalse(util.contains("KEY_SWIPE_LEFT"))
        assertFalse(util.contains("KEY_SWIPE_RIGHT"))
        assertFalse(util.contains("KEY_SWIPE_SENSITIVITY"))
        val model = File("src/main/java/com/smsnova/messenger/data/settings/AppSettings.kt").readText()
        assertFalse(model.contains("swipeSensitivity"))
        assertTrue(model.contains("tabSwipe"))
    }
}
