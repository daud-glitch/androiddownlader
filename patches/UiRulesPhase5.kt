package com.ddownloader.app

import java.util.Locale

/** Navigation and display-only rules. They never alter transfer or file data. */
internal object UiRulesPhase5 {
    val primaryStatuses = listOf(0, 1, 3, 4)
    val otherStatuses = listOf(2, 5, 6, 7)
    val related = linkedMapOf(
        "downloads" to listOf("download-tuning", "network-budget", "scheduler"),
        "browser" to listOf("browser-advanced"),
        "storage" to listOf("player"),
        "appearance" to listOf("style", "navigation")
    )
    fun parent(section: String) = section
    fun normalize(s: String) = s.trim().lowercase(Locale.ROOT)
    fun score(query: String, title: String, summary: String, terms: String): Int? {
        val q = normalize(query)
        val words = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        val t = normalize(title)
        val description = normalize("$summary $terms")
        if (words.any { it !in t && it !in description }) return null
        return when {
            q.isBlank() -> 0
            t == q -> 100
            t.startsWith(q) -> 80
            q in t -> 60
            else -> words.count { it in t } * 10
        }
    }
    fun sourceLabel(source: String) = when (source) {
        "Everywhere" -> "All locations"
        "Library" -> "Imported / received"
        else -> source
    }
    fun <T> visibleSelection(selected: Set<T>, visible: Set<T>): Set<T> = selected.intersect(visible)
}
