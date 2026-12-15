package com.linflame.xposedsmscode.ui.block

import com.linflame.xposedsmscode.core.util.AppCatalog
import com.linflame.xposedsmscode.core.util.AppCatalog.Entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class IndexedApp(val app: Entry, val letter: Char)
internal data class AppSection(val letter: Char?, val apps: List<Entry>)

/** Run once per catalog scan, never on a keystroke or a switch change. */
internal fun indexApps(entries: List<Entry>): List<IndexedApp> = entries
    .sortedWith(compareBy<Entry> { it.label }.thenBy { it.packageName })
    .map { IndexedApp(it, AppSections.of(it.label)) }

/** Reuse only the current catalog snapshot. Never keep selection or Activity state here. */
internal object BlockListIndex {
    private val mutex = Mutex()
    private var source: List<Entry>? = null
    private var index = emptyList<IndexedApp>()

    suspend fun get(entries: List<Entry>): List<IndexedApp> = mutex.withLock {
        if (source === entries) return@withLock index
        val computed = withContext(Dispatchers.Default) { indexApps(entries) }
        if (AppCatalog.cached() === entries) {
            source = entries
            index = computed
        }
        computed
    }
}

internal fun appSections(
    index: List<IndexedApp>,
    blocked: Set<String>,
    onlyBlocked: Boolean,
    showSystem: Boolean,
    showModules: Boolean,
): List<AppSection> {
    val pinned = mutableListOf<Entry>()
    val byLetter = mutableMapOf<Char, MutableList<Entry>>()
    for ((app, letter) in index) {
        if (app.packageName in blocked) {
            pinned.add(app)
            continue
        }
        if (onlyBlocked || !app.hasCode || (app.isSystem && !showSystem)) continue
        if (app.isXposedModule && !showModules) continue
        if (!app.isLaunchable && !app.isXposedModule) continue
        byLetter.getOrPut(letter) { mutableListOf() }.add(app)
    }
    return buildList {
        if (pinned.isNotEmpty()) add(AppSection(null, pinned))
        for (letter in AppSections.letters) byLetter[letter]?.let { add(AppSection(letter, it)) }
    }
}

internal fun List<AppSection>.matching(text: String): List<AppSection> {
    val query = text.trim()
    if (query.isEmpty()) return this
    return mapNotNull { section ->
        val matches = section.apps.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
        if (matches.isEmpty()) null else AppSection(section.letter, matches)
    }
}

internal fun List<AppSection>.letterOffsets(headerCount: Int): Map<Char, Int> = buildMap {
    var offset = headerCount
    for (section in this@letterOffsets) {
        section.letter?.let { put(it, offset) }
        offset += 1 + section.apps.size // one heading and one lazy item per package
    }
}
