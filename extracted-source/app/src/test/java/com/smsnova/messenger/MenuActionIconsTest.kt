package com.smsnova.messenger

import com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

class MenuActionIconsTest {
    @Test
    fun allMenuActionsHaveIconAndNoDuplicates() {
        val root = File("src/main/java")
        val regex = Pattern.compile("NovaMenuItem\\(id = \"([^\"]+)\"")
        val ids = mutableSetOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val matcher = regex.matcher(file.readText())
            while (matcher.find()) ids += matcher.group(1)
        }
        assertTrue("no menu actions found", ids.isNotEmpty())
        ids.forEach { id ->
            val canonical = NovaMenuIcons.canonical(id)
            assertTrue("action $id not in NovaMenuIcons.allActions", canonical in NovaMenuIcons.allActions)
        }
        val pairs = NovaMenuIcons.allActions.map { it to NovaMenuIcons.iconFor(it) }
        val dup = pairs.groupBy { it.second }.filter { it.value.size > 1 }
        assertTrue(
            "duplicate icon for different actions: $dup",
            pairs.map { it.second }.size == pairs.map { it.second }.distinct().size,
        )
    }
}
