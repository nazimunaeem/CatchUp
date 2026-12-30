package com.example.updater

object UpdateVersionComparator {

    private val VERSION_PATTERN = Regex("^v?(\\d+(?:\\.\\d+){0,3})(?:[-+].*)?$", RegexOption.IGNORE_CASE)

    fun normalizeVersion(tag: String): String? {
        val trimmed = tag.trim()
        val match = VERSION_PATTERN.matchEntire(trimmed) ?: return null
        return match.groupValues[1]
    }

    /**
     * Returns > 0 if [candidate] is newer than [current],
     * 0 if equal, < 0 if older.
     */
    fun compare(candidate: String, current: String): Int {
        val aNorm = normalizeVersion(candidate) ?: return -1
        val bNorm = normalizeVersion(current) ?: return 1

        val aParts = aNorm.split('.').map { it.toIntOrNull() ?: 0 }
        val bParts = bNorm.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aParts.size, bParts.size)

        for (i in 0 until maxLen) {
            val a = aParts.getOrElse(i) { 0 }
            val b = bParts.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}
