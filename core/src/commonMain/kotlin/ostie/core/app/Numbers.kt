package ostie.core.app

/**
 * How a number is written for the eye, in the language of the phone's words (U3): `1.9 km` in English, `1,9 km` in
 * French. Text that is read back (the text to paste, coordinates, the short reference) never goes through here.
 */
object Numbers {
    /** The decimal mark, set by each phone from the language of its words; a point until then. */
    var decimalMark: Char = '.'

    /** [text], a number written by Kotlin with a point, with the phone's decimal mark instead. */
    fun mark(text: String): String = if (decimalMark == '.') text else text.replace('.', decimalMark)
}
