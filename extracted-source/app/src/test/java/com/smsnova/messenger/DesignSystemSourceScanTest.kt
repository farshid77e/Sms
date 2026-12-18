package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesignSystemSourceScanTest {
    @Test
    fun noForbiddenUiPrimitivesOutsideDesignSystem() {
        val root = File("src/main/java")
        assertTrue(root.exists())
        val allowed = listOf("/ui/designsystem/", "/ui/theme/")
        val forbidden = listOf(
            Regex("\\bColor\\s*\\(\\s*0[xX]"),
            Regex("RoundedCornerShape\\s*\\("),
            Regex("DropdownMenu\\s*\\("),
            Regex("DropdownMenuItem\\s*\\("),
            Regex("ModalBottomSheet\\s*\\("),
            Regex("AlertDialog\\s*\\("),
            Regex("\\bDialog\\s*\\("),

            Regex("\\bSnackbar\\s*\\("),
            Regex("\\bTextStyle\\s*\\("),
        )
        val violations = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = file.relativeTo(root).invariantSeparatorsPath
            if (allowed.any { rel.contains(it) }) return@forEach
            file.readLines().forEachIndexed { idx, line ->
                forbidden.forEach { rx ->
                    if (rx.containsMatchIn(line)) violations += "$rel:${idx + 1}: ${line.trim()}"
                }
            }
        }
        assertTrue("forbidden UI primitives found:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
