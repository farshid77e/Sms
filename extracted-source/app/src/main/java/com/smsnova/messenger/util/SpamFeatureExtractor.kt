package com.smsnova.messenger.util

internal object SpamFeatureExtractor {
    const val VERSION = 1
    private const val MAX_WORD_GRAM = 3
    private const val MAX_CHAR_GRAM = 4

    fun count(text: String): Map<String, Int> {
        val counts = HashMap<String, Int>()
        val lower = text.lowercase()
        val words = lower.split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (n in 1..MAX_WORD_GRAM) {
            for (i in 0..(words.size - n)) {
                val key = "w:" + words.subList(i, i + n).joinToString(" ")
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        val marked = "\u0002" + lower + "\u0003"
        for (n in 1..MAX_CHAR_GRAM) {
            for (i in 0..(marked.length - n)) {
                val key = "c:" + marked.substring(i, i + n)
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        return counts
    }
}
