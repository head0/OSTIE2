package ostie.core.search

/**
 * The search's own digit pad (block I4), with keys big enough for gloves: a grid reference
 * (`95684 44017`, `47 12 7`) is digits and spaces, a latitude and longitude needs the dot.
 */
object SearchPad {
    const val ERASE = "⌫"
    const val SPACE = "␣"
    val ROWS =
        listOf(
            listOf("1", "2", "3", "4", "5"),
            listOf("6", "7", "8", "9", "0"),
            listOf(".", SPACE, ERASE),
        )

    /** The text after one key of the pad. */
    fun typed(
        text: String,
        key: String,
    ): String =
        when (key) {
            ERASE -> text.dropLast(1)
            SPACE -> "$text "
            else -> text + key
        }
}
