package ostie.core.design

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The iPhone in French: every word it shows comes from `Localizable.strings`, in both languages, and is Android's
 * word under Android's key wherever Android has the text. Needs neither Xcode nor the Android SDK.
 */
class IphoneWordsTest {
    private val sources = File("../ios/OSTIE").listFiles()!!.filter { it.extension == "swift" }
    private val en = iphone("en")
    private val fr = iphone("fr")

    @Test
    fun everyIphoneKeyIsInBothLanguages() {
        assertEquals(en.keys, fr.keys)
    }

    @Test
    fun theOpenSourcesHavePlainNamesOnBothPhonesInBothLanguages() {
        val names =
            mapOf(
                "open_photos_france" to ("Aerial photos · France (IGN)" to "Photos aériennes · France (IGN)"),
                "open_map_france" to ("IGN map (Plan IGN)" to "Carte IGN (Plan IGN)"),
                "open_photos_luxembourg" to ("Aerial photos · Luxembourg" to "Photos aériennes · Luxembourg"),
            )
        assertEquals(
            names.keys.toList(),
            ostie.core.map.OpenSources.all
                .map { it.nameKey },
        )
        for ((words, english) in listOf(en to true, fr to false, android("") to true, android("-fr") to false)) {
            for ((key, name) in names) assertEquals(if (english) name.first else name.second, words[key], key)
        }
    }

    @Test
    fun everyKeyAViewNamesExists() {
        val call = Regex("""\btrN?\("([A-Za-z0-9_]+)(\\\()?""")
        val missing =
            sources.flatMap { file ->
                call.findAll(file.readText()).mapNotNull { found ->
                    val (key, built) = found.destructured
                    val plural = found.value.startsWith("trN")
                    val there =
                        when {
                            built.isNotEmpty() -> en.keys.any { it.startsWith(key) }
                            plural -> "${key}_one" in en && "${key}_other" in en
                            else -> key in en
                        }
                    if (there) null else "${file.name}: $key"
                }
            }
        assertTrue(missing.isEmpty(), "keys with no words: $missing")
    }

    @Test
    fun theWordsAreAndroidsWhereAndroidHasThem() {
        for ((words, suffix) in listOf(en to "", fr to "-fr")) {
            val android = android(suffix)
            val differ = words.filterKeys { !it.startsWith("ios_") }.filter { (key, value) -> android[key] != value }
            assertTrue(differ.isEmpty(), "not Android's words ($suffix): ${differ.map { "${it.key}: ${it.value}" }}")
        }
    }

    @Test
    fun noViewTypesItsOwnText() {
        // A capitalised word, or two words: what a user reads. Keys, file names and identifiers have neither.
        val words = Regex("""\b[A-ZÀ-Ö][a-zà-ÿ]{2,}|[a-zà-ÿ]{2,} [a-zà-ÿ]{2,}""")
        val literal = Regex(""""(?:[^"\\]|\\\((?:[^()]|\([^()]*\))*\)|\\.)*"""")
        val interpolation = Regex("""\\\((?:[^()]|\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\))*\)""")
        // Lines whose text no user reads: logs, the database, MapLibre's and the system's names.
        val machine =
            Regex("""NSLog|SELECT|NSPredicate|NSExpression|Notification\.Name|fatalError|User-Agent|NotoSans""")
        val typed =
            sources.flatMap { file ->
                file.readLines().withIndex().flatMap { (i, line) ->
                    if (machine.containsMatchIn(line) || line.trimStart().startsWith("//")) return@flatMap emptyList()
                    literal
                        .findAll(line)
                        .map { it.value.replace(interpolation, "") }
                        .filter { words.containsMatchIn(it) && it !in NOT_WORDS }
                        .map { "${file.name}:${i + 1} $it" }
                        .toList()
                }
            }
        assertTrue(typed.isEmpty(), "typed in a view, move to Localizable.strings:\n" + typed.joinToString("\n"))
    }

    private fun iphone(language: String): Map<String, String> =
        Regex("""^"(\w+)" = "(.*)";$""", RegexOption.MULTILINE)
            .findAll(File("../ios/OSTIE/$language.lproj/Localizable.strings").readText())
            .associate { it.groupValues[1] to it.groupValues[2].replace("\\\"", "\"") }

    /** Android's texts under the iPhone's keys and in the iPhone's formats (`%@`, `%ld`). */
    private fun android(suffix: String): Map<String, String> {
        val file = File("../app/src/main/res/values$suffix/strings.xml")
        val root =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
                .documentElement
        val out = mutableMapOf<String, String>()

        fun put(
            key: String,
            text: String,
        ) {
            out[key] =
                text
                    .replace("\\'", "'")
                    .replace("\\\"", "\"")
                    .replace(Regex("""%(\d+\$)?s"""), "%$1@")
                    .replace(Regex("""%(\d+\$)?d"""), "%$1ld")
        }

        fun elements(parent: org.w3c.dom.Element) =
            (0 until parent.childNodes.length).mapNotNull { parent.childNodes.item(it) as? org.w3c.dom.Element }

        for (element in elements(root)) {
            val name = element.getAttribute("name")
            when (element.tagName) {
                "string" -> put(name, element.textContent)
                "string-array" ->
                    elements(element).forEachIndexed { i, item ->
                        put(if (name == "facing") "facing_${FACINGS[i]}" else "moon_phase_$i", item.textContent)
                    }
                "plurals" ->
                    elements(element).forEach { put("${name}_${it.getAttribute("quantity")}", it.textContent) }
            }
        }
        return out
    }
}

/** Literals that read as words and are not: a folder iOS names, the name of a background task, a key of Kotlin's errors. */
private val NOT_WORDS = setOf("\"Inbox\"", "\"Cut\"", "\"KotlinException\"")

private val FACINGS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
