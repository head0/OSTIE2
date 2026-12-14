package ostie.core.map

import ostie.core.map.SourceFile.Problem
import kotlin.test.Test
import kotlin.test.assertEquals

/** C7a, D-54: a map source file of Mobile Atlas Creator or ATAK, opened with OSTIE. Untrusted input. */
class SourceFileTest {
    private fun read(text: String) = SourceFile.read(text.encodeToByteArray())

    private fun problem(text: String) = problem(text.encodeToByteArray())

    private fun problem(bytes: ByteArray) = (SourceFile.read(bytes) as SourceFile.Result.Bad).problem

    private fun source(text: String) = (read(text) as SourceFile.Result.Good).source

    // As Mobile Atlas Creator writes it in its mapsources folder.
    private val mobac =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <customMapSource>
            <name>Example topo</name>
            <minZoom>5</minZoom>
            <maxZoom>17</maxZoom>
            <tileType>png</tileType>
            <tileUpdate>None</tileUpdate>
            <url>https://{${'$'}serverpart}.tiles.example.invalid/topo/{${'$'}z}/{${'$'}x}/{${'$'}y}.png?a=1&amp;b=2</url>
            <serverParts>t1 t2 t3</serverParts>
            <backgroundColor>#000000</backgroundColor>
        </customMapSource>
        """.trimIndent()

    // As the packs passed around for ATAK carry it: a byte-order mark, a comment, more fields, http.
    private val atak =
        Char(0xFEFF) +
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <!-- Example imagery, for ATAK -->
            <customMapSource>
              <name><![CDATA[Example imagery & roads]]></name>
              <minZoom>0</minZoom>
              <maxZoom>20</maxZoom>
              <tileType>jpg</tileType>
              <tileUpdate>False</tileUpdate>
              <url>http://imagery.example.invalid/tiles?z={${'$'}z}&amp;x={${'$'}x}&amp;y={${'$'}y}</url>
              <backgroundColor>#000000</backgroundColor>
              <coordinateSystem>EPSG:3857</coordinateSystem>
              <invertYCoordinate>false</invertYCoordinate>
            </customMapSource>
            """.trimIndent()

    @Test
    fun C7a_aMobileAtlasCreatorFileGivesItsSourceAndZooms() {
        val source = source(mobac)
        assertEquals("Example topo", source.name)
        assertEquals("https://t1.tiles.example.invalid/topo/{z}/{x}/{y}.png?a=1&b=2", source.template)
        assertEquals(5, source.minZoom)
        assertEquals(17, source.maxZoom)
        assertEquals(true, source.isValid)
    }

    @Test
    fun C7a_anAtakFileGivesItsSourceAndAnHttpAddressIsAskedOverHttps() {
        val source = source(atak)
        assertEquals("Example imagery & roads", source.name)
        assertEquals("https://imagery.example.invalid/tiles?z={z}&x={x}&y={y}", source.template)
        assertEquals(0 to 20, source.minZoom to source.maxZoom)
        assertEquals("https://imagery.example.invalid/tiles?z=3&x=4&y=5", source.url(3, 4, 5))
    }

    @Test
    fun C7a_aSourceFileIsToldApartFromAMap() {
        assertEquals(true, SourceFile.looksLikeXml(atak.encodeToByteArray()))
        assertEquals(true, SourceFile.looksLikeXml(mobac.encodeToByteArray()))
        assertEquals(false, SourceFile.looksLikeXml("PMTiles".encodeToByteArray() + byteArrayOf(3, 0, -1)))
        assertEquals(false, SourceFile.looksLikeXml(ByteArray(0)))
    }

    @Test
    fun C7a_aFileThatIsNotXmlIsRefused() {
        assertEquals(Problem.NOT_A_SOURCE, problem("name=Example\nurl=https://example.invalid/{z}/{x}/{y}.png"))
        assertEquals(Problem.NOT_A_SOURCE, problem(""))
        assertEquals(Problem.NOT_A_SOURCE, problem(byteArrayOf(0x50, 0x4D, 0x54, 0x69, -1, -2)))
        assertEquals(Problem.NOT_A_SOURCE, problem("<customMapSource><name>Cut short</name><url>https://"))
    }

    @Test
    fun C7a_anotherXmlFileIsRefused() {
        assertEquals(Problem.NOT_A_SOURCE, problem("<?xml version=\"1.0\"?><gpx><trk><name>Walk</name></trk></gpx>"))
        // Mobile Atlas Creator's other kinds of source are not handled (ADR 0005, option A).
        assertEquals(
            Problem.NOT_A_SOURCE,
            problem("<customWmsMapSource><name>W</name><url>https://example.invalid/wms?</url></customWmsMapSource>"),
        )
    }

    @Test
    fun C7a_aDoctypeOrAnEntityIsNeverResolved() {
        val external =
            """
            <?xml version="1.0"?>
            <!DOCTYPE customMapSource [ <!ENTITY secret SYSTEM "file:///data/data/ostie.app/shared_prefs/ostie.xml"> ]>
            <customMapSource><name>&secret;</name><minZoom>0</minZoom><maxZoom>10</maxZoom>
            <url>https://example.invalid/{${'$'}z}/{${'$'}x}/{${'$'}y}.png</url></customMapSource>
            """.trimIndent()
        assertEquals(Problem.FORBIDDEN, problem(external))
        assertEquals(Problem.FORBIDDEN, problem("<!doctype customMapSource><customMapSource/>"))
        assertEquals(Problem.FORBIDDEN, problem(mobac.replace("<tileType>", "<!ENTITY x \"y\"><tileType>")))
        // An entity the file names without declaring it stays unknown: nothing is fetched to learn it.
        assertEquals(Problem.NOT_A_SOURCE, problem(mobac.replace("Example topo", "&secret;")))
    }

    @Test
    fun C7a_aVeryLargeFileIsRefusedUnread() {
        assertEquals(Problem.TOO_LARGE, problem(ByteArray(SourceFile.MAX_BYTES + 1) { ' '.code.toByte() }))
        val padded =
            mobac.replace(
                "<backgroundColor>",
                "<!--" + "x".repeat(SourceFile.MAX_BYTES) + "--><backgroundColor>",
            )
        assertEquals(Problem.TOO_LARGE, problem(padded))
    }

    @Test
    fun C7a_aFileWithoutNameOrAddressIsRefused() {
        assertEquals(Problem.NO_NAME, problem(mobac.replace("<name>Example topo</name>", "")))
        assertEquals(Problem.NO_NAME, problem(mobac.replace("Example topo", "   ")))
        assertEquals(Problem.NO_ADDRESS, problem(mobac.replace(Regex("<url>.*</url>"), "")))
        assertEquals(Problem.NO_ADDRESS, problem(mobac.replace(Regex("<url>.*</url>"), "<url></url>")))
    }

    @Test
    fun C7a_anAddressThatIsNotHttpOrHttpsIsRefused() {
        val tail = "//example.invalid/{${'$'}z}/{${'$'}x}/{${'$'}y}.png"
        for (scheme in listOf("ftp:", "file:", "javascript:", "content:", "")) {
            assertEquals(Problem.BAD_ADDRESS, problem(withUrl("$scheme$tail")), scheme)
        }
    }

    @Test
    fun C7a_anAddressOstieCannotFollowIsRefused() {
        // No row; a Bing-like quadkey; rows counted from the south; another projection.
        assertEquals(Problem.BAD_ADDRESS, problem(withUrl("https://example.invalid/{${'$'}z}/{${'$'}x}.png")))
        assertEquals(Problem.BAD_ADDRESS, problem(withUrl("https://example.invalid/{${'$'}q}.png")))
        assertEquals(
            Problem.BAD_ADDRESS,
            problem(atak.replace("<invertYCoordinate>false", "<invertYCoordinate>true")),
        )
        assertEquals(Problem.BAD_ADDRESS, problem(atak.replace("EPSG:3857", "EPSG:4326")))
        assertEquals(Problem.BAD_ADDRESS, problem(withUrl("https://exa mple.org/{${'$'}z}/{${'$'}x}/{${'$'}y}.png")))
    }

    @Test
    fun C7a_zoomsMissingReversedOrAbsurdAreRefused() {
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace("<minZoom>5</minZoom>", "")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace("<maxZoom>17</maxZoom>", "")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace(">5<", ">18<")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace(">17<", ">99<")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace(">5<", ">-1<")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace(">17<", ">seventeen<")))
        assertEquals(Problem.BAD_ZOOMS, problem(mobac.replace(">17<", ">99999999999<")))
    }

    @Test
    fun C7a_aLongNameIsShortenedAndControlCharactersDropped() {
        val source = source(mobac.replace("Example topo", "A\u0007b" + "c".repeat(200)))
        assertEquals(SourceFile.MAX_NAME, source.name.length)
        assertEquals("Ab", source.name.take(2))
    }

    private fun withUrl(url: String) = mobac.replace(Regex("<url>.*</url>")) { "<url>$url</url>" }
}
