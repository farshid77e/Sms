package com.smsnova.messenger

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestAliasCountTest {
    @Test
    fun atLeastSixActivityAliases() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val count = Regex("<activity-alias\\b").findAll(manifest).count()
        assertTrue("expected >=6 activity-alias but found $count", count >= 6)
    }
}
