package com.termux.x.ui.model

internal class EntryNames(existing: Iterable<String> = emptyList(), private val shared: Boolean = false) {
    private fun key(name: String) = if (shared) name.lowercase() else name
    private val used = existing.mapTo(hashSetOf(), ::key)
    private val next = mutableMapOf<String, Int>()

    fun reserve(name: String, folder: Boolean): String {
        if (used.add(key(name))) return name
        val split = when {
            folder -> name.length
            name.length > 7 && name.endsWith(".tar.gz", true) -> name.length - 7
            else -> name.lastIndexOf('.').takeIf { it > 0 && it < name.lastIndex } ?: name.length
        }
        val stem = name.take(split)
        val suffix = name.drop(split)
        val base = stem.replace(number, "").ifEmpty { stem }
        val series = key(base + "\u0000" + suffix)
        var index = next[series] ?: 1
        while (true) {
            val candidate = "$base（$index）$suffix"
            index++
            if (used.add(key(candidate))) {
                next[series] = index
                return candidate
            }
        }
    }

    private companion object {
        val number = Regex("（[1-9][0-9]*）$")
    }
}
