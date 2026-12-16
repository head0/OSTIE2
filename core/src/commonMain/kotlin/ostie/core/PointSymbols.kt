package ostie.core

/**
 * The symbol of a point (F-03, D-14). `sidc` is its MIL-STD-2525C code, the one TAK tools read:
 * an ATAK user receiving the point will see the same symbol (D-15).
 */
data class PointSymbol(
    val id: String,
    val sidc: String? = null,
)

/**
 * The short set of symbols a point can carry: everyday ones, NATO unit frames, and the user's own
 * (an emoji or a few letters, kept in the point's `glyph` field).
 */
object PointSymbols {
    /** A plain dot: what a point is when it carries no symbol. */
    const val POINT = "point"

    /** The user's own symbol: the point's `glyph` field holds what to draw. */
    const val CUSTOM = "custom"

    // shortcut: the everyday symbols have no 2525 code yet; map them when the CoT export arrives (D-15).
    val simple: List<PointSymbol> =
        listOf(POINT, "danger", "rally", "resource", "vehicle", "person", "water", "medical", "observation")
            .map { PointSymbol(it) }

    /** Affiliation and its letter in the code: the shape and colour of the frame. */
    val affiliations: List<Pair<String, Char>> =
        listOf("friend" to 'F', "hostile" to 'H', "neutral" to 'N', "unknown" to 'U')

    /** What the unit is and its function code: the drawing inside the frame. */
    val functions: List<Pair<String, String>> =
        listOf("unit" to "U-----", "infantry" to "UCI---", "armour" to "UCA---", "medical" to "USM---")

    /** Ground units, present: `nato.<affiliation>.<function>`. */
    val nato: List<PointSymbol> =
        affiliations.flatMap { (affiliation, letter) ->
            functions.map { (function, code) -> PointSymbol("nato.$affiliation.$function", "S${letter}GP$code-----") }
        }

    /**
     * The hunting symbols of F3 (ADR 0009): a stand to go back to, and the marks of a hunt and of a search. They
     * mark places only: the app says nothing about what is allowed there (ADR 0009, part 3). The vehicle of a hunt is
     * the everyday `vehicle`, shown in both groups of the panel.
     */
    val hunt: List<PointSymbol> =
        listOf("high-seat", "hide", "game-seen", "shot", "blood", "found").map { PointSymbol(it) }

    /** A house and a tent (D-111), in the general group; after the hunting symbols in the paste format's table. */
    val home: List<PointSymbol> = listOf("base", "camp").map { PointSymbol(it) }

    /**
     * Every symbol, in the order of the paste format's table (ADR 0006): new ones are added at the end only, so that
     * an older text still reads, and an older version reads a newer symbol as a plain point.
     */
    val all: List<PointSymbol> = simple + nato + hunt + home

    /** `null` for an id this version does not know: the point is then shown as a plain dot. */
    fun find(id: String?): PointSymbol? = all.firstOrNull { it.id == id }

    /** The groups of the symbol panel, in order (U5): each is drawn under its section label. */
    val groups: List<SymbolGroup> =
        listOf(
            SymbolGroup(SymbolGroup.EVERYDAY, (simple + home).map { it.id }),
            SymbolGroup(SymbolGroup.HUNT, hunt.map { it.id } + "vehicle"),
            SymbolGroup(SymbolGroup.NATO, nato.map { it.id }),
            SymbolGroup(SymbolGroup.OWN, listOf(CUSTOM)),
        )

    /** What the symbol panel offers, in order, group after group; `vehicle` is in two groups. */
    val choices: List<String> = groups.flatMap { it.ids }

    /**
     * Up or down in the panel ([rows] -1 or +1), [columns] symbols to a row, each group starting its own row: the
     * symbol of the same column in the row above or below, or the last of a shorter row. Stays put at either end.
     */
    fun move(
        index: Int,
        rows: Int,
        columns: Int,
    ): Int {
        var start = 0
        val lines =
            groups.flatMap { group ->
                group.ids.indices.chunked(columns).map { line -> line.map { start + it } }.also {
                    start +=
                        group.ids.size
                }
            }
        val row = lines.indexOfFirst { index in it }
        val target = lines.getOrNull(row + rows) ?: return index
        return target[minOf(lines[row].indexOf(index), target.lastIndex)]
    }

    /** The name of a point's image on the map: one per symbol, one per custom glyph, the plain dot otherwise. */
    fun imageName(
        symbol: String?,
        glyph: String?,
    ): String =
        when {
            symbol == CUSTOM && !glyph.isNullOrBlank() -> "custom:$glyph"
            symbol != null && find(symbol) != null -> symbol
            else -> POINT
        }

    /**
     * The fields a chosen symbol writes: on a new point, nothing for a plain one; on a point that exists
     * ([change]), both fields, so that a plain point clears the symbol it had.
     */
    fun fields(
        symbol: String,
        glyph: String,
        change: Boolean,
    ): Map<String, String> =
        when {
            change -> mapOf(Fields.SYMBOL to if (symbol == POINT) "" else symbol, Fields.GLYPH to glyph)
            symbol == POINT -> emptyMap()
            symbol == CUSTOM -> mapOf(Fields.SYMBOL to symbol, Fields.GLYPH to glyph)
            else -> mapOf(Fields.SYMBOL to symbol)
        }
}

/** A group of the symbol panel: [name] is one of the constants below, each phone gives it its words. */
data class SymbolGroup(
    val name: String,
    val ids: List<String>,
) {
    companion object {
        const val EVERYDAY = "everyday"
        const val HUNT = "hunt"
        const val NATO = "nato"
        const val OWN = "own"
    }
}
