package ostie.core.map

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * D-103: a real tile address is written once, in [OpenSources]. Fails on an address of tiles (one that carries `{z}`,
 * `{$z}` or `TILEMATRIX`) anywhere else in the code of both phones, tests included, unless its server ends in
 * `.invalid`, the name kept for made-up addresses, or is the `…` of a hint.
 */
class NoTileAddressElsewhereTest {
    private val roots = listOf("../core/src", "../app/src", "../transport/src", "../ios")
    private val kept = File("../core/src/commonMain/kotlin/ostie/core/map/OpenSources.kt").canonicalFile
    private val kinds = setOf("kt", "kts", "swift", "json", "xml", "strings", "plist")
    private val address = Regex("""https?://([^/?"\s]*)[^"\s<]*""")

    private fun tileAddress(url: String) = "{z}" in url || "{\$z}" in url || "TILEMATRIX" in url

    private fun allowed(host: String) = host.endsWith(".invalid") || host == "…"

    @Test
    fun aRealTileAddressIsOnlyInTheListOfOpenSources() {
        val found =
            roots
                .flatMap {
                    File(it).walkTopDown().filter { f ->
                        f.isFile &&
                            f.extension in kinds &&
                            "/build/" !in f.invariantSeparatorsPath
                    }
                }.filter { it.canonicalFile != kept }
                .flatMap { f ->
                    f.readLines().withIndex().flatMap { (i, written) ->
                        // A Kotlin raw string writes `$` as `${'$'}`: read it as the address it is.
                        val line = written.replace("\${'\$'}", "\$")
                        address
                            .findAll(line)
                            .filter { tileAddress(it.value) && !allowed(it.groupValues[1]) }
                            .map { "${f.path}:${i + 1}: ${it.value}" }
                    }
                }
        assertEquals(emptyList(), found)
    }

    @Test
    fun theListHasRealAddressesTheScanWouldCatch() {
        assertTrue(OpenSources.all.isNotEmpty())
        for (o in OpenSources.all) {
            assertTrue(tileAddress(o.source.template) && o.source.isValid, o.source.name)
            assertTrue(
                o.attribution.isNotBlank() && o.licence.isNotBlank() && o.terms.startsWith("https://"),
                o.source.name,
            )
        }
        // Grouped by country: each country's sources follow each other.
        val countries = OpenSources.all.map { it.country }
        assertEquals(
            countries.distinct(),
            countries.zipWithNext().filter { it.first != it.second }.map { it.second }.let {
                listOf(countries.first()) +
                    it
            },
        )
    }
}
