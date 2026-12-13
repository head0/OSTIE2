package ostie.core

import ostie.core.search.Search

/**
 * Rings around a point (F3, D-91 point 6): circles at chosen distances, kept on the point in its `rings` field
 * (`docs/formats/objects.md`): radii in whole metres separated by one space, `100 200`.
 */
object PointRings {
    /** At most this many rings, none further than [LONGEST] metres: what a stand or a camp needs. */
    const val MOST = 4
    const val LONGEST = 20_000

    /** What the point sheet offers, in order: none first. */
    val choices: List<List<Int>> =
        listOf(
            emptyList(),
            listOf(50, 100),
            listOf(100, 200),
            listOf(100, 200, 300),
            listOf(200, 400),
            listOf(250, 500),
            listOf(500, 1000),
        )

    /** The rings a field holds; what is not a whole number of metres in range is skipped, not an error. */
    fun read(value: String?): List<Int> =
        value
            .orEmpty()
            .split(' ')
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 1..LONGEST }
            .distinct()
            .sorted()
            .take(MOST)

    /** The value of the field; empty for no rings, which removes the field. */
    fun write(rings: List<Int>): String = read(rings.joinToString(" ")).joinToString(" ")

    /** "100 · 200 m" under a kilometre, as ADR 0009 draws it; "500 m · 1 km" otherwise. */
    fun text(rings: List<Int>): String =
        if (rings.all { it < 1000 }) {
            rings.joinToString(" · ") + " m"
        } else {
            rings.joinToString(" · ") { if (it % 1000 == 0) "${it / 1000} km" else Search.distanceText(it.toDouble()) }
        }
}
