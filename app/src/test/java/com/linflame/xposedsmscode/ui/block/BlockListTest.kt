package com.linflame.xposedsmscode.ui.block

import com.linflame.xposedsmscode.core.util.AppCatalog.Entry
import org.junit.Assert.assertEquals
import org.junit.Test

class BlockListTest {
    private val index = indexApps(listOf(
        Entry("app.beta", "Beta", false),
        Entry("app.alpha", "Alpha", false),
        Entry("app.another", "Another", false),
        Entry("sys.hidden", "Hidden", true, isLaunchable = false),
        Entry("sys.visible", "System", true),
        Entry("module.test", "Module", false, isLaunchable = false, isXposedModule = true),
        Entry("res.test", "Resources", false, hasCode = false),
    ))

    @Test fun pinnedAppsBypassFiltersWithoutDuplicates() {
        val pinned = setOf("sys.hidden", "app.beta")
        val sections = appSections(index, pinned, false, false, false)
        assertEquals(listOf(null, 'A'), sections.map { it.letter })
        assertEquals(listOf("Beta", "Hidden"), sections.first().apps.map { it.label })
        assertEquals(sections.take(1), appSections(index, pinned, true, true, true))
    }

    @Test fun offsetsIncludeHeadingsPinnedRowsAndOptionalSearchBar() {
        val sections = appSections(index, setOf("sys.hidden"), false, false, false)
        assertEquals(mapOf('A' to 2, 'B' to 5), sections.letterOffsets(0))
        assertEquals(mapOf('A' to 3, 'B' to 6), sections.letterOffsets(1))
        assertEquals(mapOf('B' to 1), sections.matching(" APP.BET ").letterOffsets(1))
    }

    @Test fun systemAndModuleFiltersRemainIndependent() {
        fun letters(system: Boolean, modules: Boolean) =
            appSections(index, emptySet(), false, system, modules).map { it.letter }
        assertEquals(listOf('A', 'B', 'S'), letters(true, false))
        assertEquals(listOf('A', 'B', 'M'), letters(false, true))
        assertEquals(listOf('A', 'B', 'M', 'S'), letters(true, true))
    }
}
