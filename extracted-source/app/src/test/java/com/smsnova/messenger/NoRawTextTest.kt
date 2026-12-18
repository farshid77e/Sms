package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NoRawTextTest {
    @Test
    fun noRawTextOutsideDesignSystem() {
        val root = File("src/main/java")
        assertTrue("source root must exist", root.exists())
        val allowed = listOf("/ui/designsystem/", "/ui/theme/", "/widget/")
        val violations = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = file.relativeTo(root).invariantSeparatorsPath
            if (allowed.any { rel.contains(it) }) return@forEach
            val lines = file.readLines()
            lines.forEachIndexed { idx, line ->
                if (line.contains("BasicTextField") || line.contains("BasicText") ||
                    Regex("\\bText\\s*\\(").containsMatchIn(line) ||
                    line.contains("androidx.compose.material3.Text") ||
                    line.contains("androidx.compose.foundation.text.BasicText")
                ) {
                    violations += "$rel:${idx + 1}: ${line.trim()}"
                }
            }
        }
        assertTrue("raw text primitives found:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
