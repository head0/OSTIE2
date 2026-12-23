package ostie.core.app

import ostie.core.module.BuiltinModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplainTest {
    @Test
    fun everyActionOfTheSoloModulesHasItsSection() {
        val actions =
            BuiltinModules
                .registry()
                .active(isGroup = false)
                .flatMap { it.actions }
                .map { it.id }
        val missing = actions.filter { it !in Explain.covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun everyTabOfMyPointsAndTracksHasItsSection() {
        val missing = LibraryTab.entries.filter { "tab.${it.name}" !in Explain.covered }
        assertTrue(missing.isEmpty(), "No section explains: $missing")
    }

    @Test
    fun aSectionKeyOrAnIdIsNeverTwice() {
        assertEquals(
            Explain.sections.size,
            Explain.sections
                .map { it.key }
                .toSet()
                .size,
        )
        assertEquals(Explain.sections.sumOf { it.covers.size }, Explain.covered.size)
    }

    @Test
    fun noSectionIsEmpty() {
        assertTrue(Explain.sections.all { it.covers.isNotEmpty() })
    }
}
