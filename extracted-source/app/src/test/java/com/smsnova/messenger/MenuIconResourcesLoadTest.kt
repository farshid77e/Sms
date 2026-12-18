package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MenuIconResourcesLoadTest {
    @Test
    fun allMenuIconResourcesAreVectorOrRaster() {
        val srcRoot = File("src/main/java")
        assertTrue("source root must exist", srcRoot.exists())

        val iconRegex = Regex("""icon\s*=\s*R\.drawable\.(\w+)""")
        val names = mutableSetOf<String>()
        srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            iconRegex.findAll(file.readText()).forEach { m ->
                names += m.groupValues[1]
            }
        }

        val drawableDirs = File("src/main/res").listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("drawable") }
            ?: emptyList()

        val failures = mutableListOf<String>()
        names.forEach { name ->
            val file = drawableDirs.flatMap { dir ->
                listOf("xml", "png", "jpg", "jpeg", "webp").map { ext -> File(dir, "$name.$ext") }
            }.firstOrNull { it.exists() }

            if (file == null) {
                failures += "$name: missing drawable"
                return@forEach
            }
            if (file.extension == "xml") {
                val root = file.readLines()
                    .map { it.trim() }
                    .firstOrNull { it.startsWith("<") && !it.startsWith("<?") }
                if (root == null || !(root.startsWith("<vector") || root.startsWith("<animated-vector"))) {
                    failures += "$name: unsupported drawable root ($root)"
                }
            }
        }

        assertTrue(
            "non-vector or missing menu icon drawables:\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}