package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * A sector drawn from a point (F4, D-98): the arc runs clockwise from the edge [from] to the edge [to], degrees from
 * true north to one decimal, out to [range] whole metres. A drawing, not a safety device: the app checks nothing.
 */
data class Sector(
    val from: Double,
    val to: Double,
    val range: Int,
) {
    /** How wide the arc is, clockwise from [from], in degrees. */
    val width: Double get() = ((to - from) % 360 + 360) % 360
}

/** The sector kept on a point in its `sector` field (`docs/formats/objects.md`): `300 20 250`, one per point. */
object PointSector {
    /** As far as the rings go ([PointRings.LONGEST]). */
    const val LONGEST = PointRings.LONGEST

    /** The sector a field holds; a field that is not three numbers in range, or of no width, gives none. */
    fun read(value: String?): Sector? {
        val parts = value.orEmpty().trim().split(' ')
        if (parts.size != 3) return null
        val from = parts[0].toDoubleOrNull()?.takeIf { it in 0.0..360.0 } ?: return null
        val to = parts[1].toDoubleOrNull()?.takeIf { it in 0.0..360.0 } ?: return null
        val range = parts[2].toIntOrNull()?.takeIf { it in 1..LONGEST } ?: return null
        return Sector(edge(from), edge(to), range).takeIf { it.width > 0 }
    }

    /** The value of the field; empty for no sector, which removes the field. */
    fun write(sector: Sector?): String {
        if (sector == null) return ""
        return listOf(edge(sector.from), edge(sector.to)).joinToString(" ") { text(it) } + " ${sector.range}"
    }

    /** An edge as the field and the text to paste keep it: tenths of a degree, 0 to 3599. */
    fun tenths(degrees: Double): Int = ((edge(degrees) * 10).roundToInt()) % 3600

    /**
     * The sector set at the crosshair between the edge through [first] and the edge through [second], at the second's
     * range. Whichever edge was set first, it is the side of 180° or less ([shortWay]); [wide] gives the other side.
     */
    fun of(
        stand: LatLon,
        first: LatLon,
        second: LatLon,
        wide: Boolean,
    ): Sector? {
        val range = UtmProjection.distanceMeters(stand, second).roundToInt().coerceAtMost(LONGEST)
        if (range < 1) return null
        val s =
            Sector(
                edge(UtmProjection.bearingDegrees(stand, first)),
                edge(UtmProjection.bearingDegrees(stand, second)),
                range,
            )
        return s.takeIf { it.width > 0 }?.let { shortWay(it, wide) }
    }

    /** The small side: Swift sees no default argument, so the iPhone's calls keep their three names. */
    fun of(
        stand: LatLon,
        first: LatLon,
        second: LatLon,
    ): Sector? = of(stand, first, second, wide = false)

    /**
     * The same two edges ordered so that the arc, clockwise from `from` to `to` (D-98), is the side of 180° or less;
     * exactly 180° keeps the order given. [wide] gives the other side. A sector already saved is read as it is.
     */
    fun shortWay(
        s: Sector,
        wide: Boolean = false,
    ): Sector {
        val swap = (s.width > 180) != wide
        return if (swap) Sector(s.to, s.from, s.range) else s
    }

    /** The closed outline: the stand, the arc clockwise with a point at least every [step] degrees, the stand. */
    fun outline(
        stand: LatLon,
        sector: Sector,
        step: Double = 2.0,
    ): List<LatLon> {
        val n = ceil(sector.width / step).toInt().coerceAtLeast(1)
        val arc =
            (0..n).map {
                UtmProjection.destination(
                    stand,
                    sector.from + sector.width * it / n,
                    sector.range.toDouble(),
                )
            }
        return listOf(stand) + arc + stand
    }

    /** Rounded to a tenth, 360 written as 0. */
    private fun edge(degrees: Double): Double = (((degrees * 10).roundToLong() % 3600 + 3600) % 3600) / 10.0

    private fun text(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
}
