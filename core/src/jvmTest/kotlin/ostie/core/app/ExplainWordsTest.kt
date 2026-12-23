package ostie.core.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every section of the screen that explains the app has its title and its lines in both languages of Android. */
class ExplainWordsTest {
    private fun keys(dir: String): Map<String, String> =
        Regex("""<string name="([a-z0-9_]+)">([^<]*)""")
            .findAll(File("../app/src/main/res/$dir/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun everySectionIsWordedInBothLanguages() {
        for (dir in listOf("values", "values-fr")) {
            val words = keys(dir)
            for (s in Explain.sections) {
                for (key in listOf(s.titleKey, s.bodyKey)) {
                    assertTrue(!words[key].isNullOrBlank(), "$key missing in $dir")
                }
            }
        }
    }

    @Test
    fun aSectionIsShortAndNamesNoOtherProject() {
        for (dir in listOf("values", "values-fr")) {
            val words = keys(dir)
            for (s in Explain.sections) {
                val body = words.getValue(s.bodyKey)
                assertTrue(body.split("\\n").size in 1..4, "${s.key} in $dir has too many lines")
                assertTrue(!body.contains("http", true) && !body.contains("OSTAC"), "${s.key} in $dir")
            }
        }
    }
}
