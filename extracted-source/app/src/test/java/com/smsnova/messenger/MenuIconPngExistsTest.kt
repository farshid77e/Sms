package com.smsnova.messenger

import com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MenuIconPngExistsTest {
    @Test
    fun everyActionHasNonEmptyPng() {
        val candidates = listOf(
            File("src/main/res/drawable-xxhdpi"),
            File("app/src/main/res/drawable-xxhdpi"),
        )
        val dir = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("drawable-xxhdpi dir not found; tried $candidates")
        NovaMenuIcons.allActions.forEach { action ->
            val f = File(dir, "novai_$action.png")
            assertTrue("missing PNG for action $action: ${f.absolutePath}", f.exists())
            assertTrue("empty PNG for action $action: ${f.absolutePath}", f.length() > 0)
        }
    }
}