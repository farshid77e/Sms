package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SourceScanTest {
    @Test
    fun noForbiddenUiPrimitivesOutsideDesignSystem() {
        val root = File("src/main/java")
        assertTrue("source root must exist", root.exists())
        val allowed = listOf("/ui/designsystem/", "/ui/theme/")
        val forbidden = listOf(
            Regex("\\bColor\\s*\\(\\s*0[xX]"),
            Regex("RoundedCornerShape\\s*\\("),
            Regex("DropdownMenu\\s*\\("),
            Regex("AlertDialog\\s*\\("),
            Regex("ModalBottomSheet\\s*\\("),
        )
        val violations = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = file.relativeTo(root).invariantSeparatorsPath
            if (allowed.any { rel.contains(it) }) return@forEach
            val lines = file.readLines()
            lines.forEachIndexed { idx, line ->
                forbidden.forEach { rx ->
                    if (rx.containsMatchIn(line)) {
                        violations += "$rel:${idx + 1}: ${line.trim()}"
                    }
                }
            }
        }
        assertTrue("forbidden UI primitives found:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}