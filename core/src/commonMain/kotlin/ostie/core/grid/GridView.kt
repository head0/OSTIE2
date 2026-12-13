package ostie.core.grid

// Which MGRS lines a view shows, and where their numbers go (F-15): the same for both apps (block iP2).

/** The lines of a view, and the thinner ones that cut its 1 km squares in nine. */
data class Grid(
    val lines: List<GridLine> = emptyList(),
    val subLines: List<GridLine> = emptyList(),
    /** The limits between UTM zones, where the numbers start again. */
    val junctions: List<ZoneJunction> = emptyList(),
)

// Wider than this, 10 km lines would be a mesh, then 100 km lines too.
private const val WIDEST_10_KM = 250_000.0
private const val WIDEST_100_KM = 1_500_000.0

/** The grid of the box, for a screen that shows `widthMeters` from its left edge to its right one. */
fun gridFor(
    southWest: LatLon,
    northEast: LatLon,
    widthMeters: Double,
): Grid {
    if (widthMeters > WIDEST_100_KM) return Grid()
    return try {
        val junctions = GridLines.zoneJunctions(southWest, northEast)
        when (GridDisplay.levelFor(widthMeters)) {
            GridDisplay.Level.FULL_MGRS -> {
                val step = if (widthMeters > WIDEST_10_KM) 100_000 else 10_000
                Grid(GridLines.lines(southWest, northEast, step), junctions = junctions)
            }
            GridDisplay.Level.KM_SQUARES -> Grid(GridLines.lines(southWest, northEast, 1_000), junctions = junctions)
            GridDisplay.Level.KEYPAD ->
                Grid(
                    GridLines.lines(southWest, northEast, 1_000),
                    GridLines.keypadLines(southWest, northEast),
                    junctions,
                )
        }
    } catch (e: IllegalArgumentException) {
        // A view tilted to the horizon, or across the antimeridian: too much to draw, or no box.
        Grid()
    }
}

/** A number written on the map: at the end of its line that is nearest to the top or left edge. */
data class GridLabel(
    val text: String,
    val at: LatLon,
    val kind: GridLine.Kind,
    val zone: Int,
    /** A short stretch of the line, from [at] inward: the number is written along it. */
    val path: List<LatLon> = listOf(at),
)

// A number of a horizontal line is not written this close to the top, where the vertical ones are.
const val CORNER = 0.15

// The stretch a number is written along, as a share of the view's height (vertical lines) or width.
private const val STRETCH_VERTICAL = 0.07
private const val STRETCH_HORIZONTAL = 0.1

/**
 * One number per line, on the part of it that is inside the view (`southWest`, `northEast`): vertical
 * lines at the top of the screen, horizontal lines at its left edge. A piece that stops at a zone
 * junction before the left edge is numbered at that end. The numbers in the corner are left out,
 * so that none of one direction lands in the row of the other.
 *
 * `occupied` is the north-west corner of the view hidden by the panels (D-58), given by its south-east
 * corner: the latitude of its bottom edge and the longitude of its right edge. A number that would
 * fall inside starts where its line comes out of it: to the right of the panels for a horizontal
 * line, below them for a vertical one.
 *
 * `buttons` is the north-east corner hidden by buttons, given by its south-west corner. A number that
 * would fall inside starts below it, or is left out if its line does not come out below.
 */
fun labelsFor(
    lines: List<GridLine>,
    southWest: LatLon,
    northEast: LatLon,
    occupied: LatLon? = null,
    buttons: LatLon? = null,
): List<GridLabel> {
    val topBand = northEast.lat - CORNER * (northEast.lat - southWest.lat)
    val leftBand = southWest.lon + CORNER * (northEast.lon - southWest.lon)
    val vStretch = STRETCH_VERTICAL * (northEast.lat - southWest.lat)
    val hStretch = STRETCH_HORIZONTAL * (northEast.lon - southWest.lon)
    return lines.mapNotNull { line ->
        val vertical = line.kind == GridLine.Kind.EASTING

        // The line cut to the box, from south to north (or west to east), then turned to start at its
        // northern end (vertical lines are numbered there) or its western end (horizontal ones).
        fun inside(
            sw: LatLon,
            ne: LatLon,
        ): List<LatLon> {
            if (sw.lat >= ne.lat || sw.lon >= ne.lon) return emptyList()
            val cut =
                line.points
                    .zipWithNext()
                    .mapNotNull { (a, b) -> clip(a, b, sw, ne) }
                    .flatten()
            return if (vertical) cut.reversed() else cut
        }
        var ordered = inside(southWest, northEast)
        if (ordered.size < 2) return@mapNotNull null
        val start = ordered.first()
        if (occupied != null && start.lat > occupied.lat && start.lon < occupied.lon) {
            ordered =
                if (vertical) {
                    inside(southWest, LatLon(occupied.lat, northEast.lon))
                } else {
                    inside(LatLon(southWest.lat, occupied.lon), northEast)
                }
            if (ordered.size < 2) return@mapNotNull null
        }
        val first = ordered.first()
        if (buttons != null && first.lat > buttons.lat && first.lon > buttons.lon) {
            ordered = inside(southWest, LatLon(buttons.lat, northEast.lon))
            if (ordered.size < 2) return@mapNotNull null
        }
        val at = ordered.first()
        val crowded = if (vertical) at.lon < leftBand else at.lat > topBand
        if (crowded) return@mapNotNull null
        val far = ordered.last()
        val t =
            if (vertical) {
                (vStretch / (at.lat - far.lat).coerceAtLeast(1e-12)).coerceAtMost(1.0)
            } else {
                (hStretch / (far.lon - at.lon).coerceAtLeast(1e-12)).coerceAtMost(1.0)
            }
        // shortcut: the stretch is straight from the end of the line to its far end, which is close
        // enough at screen scale (a line bends by about a metre in 2 km); redo it per segment if not.
        val end = LatLon(at.lat + (far.lat - at.lat) * t, at.lon + (far.lon - at.lon) * t)
        GridLabel(line.label, at, line.kind, line.zone, listOf(at, end))
    }
}

/** The part of the segment inside the box (Liang-Barsky), as its two ends, or `null` if none is. */
private fun clip(
    a: LatLon,
    b: LatLon,
    southWest: LatLon,
    northEast: LatLon,
): List<LatLon>? {
    var from = 0.0
    var to = 1.0
    val dLon = b.lon - a.lon
    val dLat = b.lat - a.lat
    for ((p, q) in listOf(
        -dLon to a.lon - southWest.lon,
        dLon to northEast.lon - a.lon,
        -dLat to a.lat - southWest.lat,
        dLat to northEast.lat - a.lat,
    )) {
        if (p == 0.0) {
            if (q < 0) return null
        } else {
            val t = q / p
            if (p < 0) from = maxOf(from, t) else to = minOf(to, t)
        }
    }
    if (from > to) return null

    fun at(t: Double) =
        LatLon(
            (a.lat + t * dLat).coerceIn(southWest.lat, northEast.lat),
            (a.lon + t * dLon).coerceIn(southWest.lon, northEast.lon),
        )
    return listOf(at(from), at(to))
}

// Lines go this far beyond the screen, so that a drag does not show a map without grid.
private const val MARGIN = 0.25

/** The box of the lines to compute for a view: the view and a margin all around. */
fun padded(
    southWest: LatLon,
    northEast: LatLon,
): Pair<LatLon, LatLon> {
    val lat = (northEast.lat - southWest.lat) * MARGIN
    val lon = (northEast.lon - southWest.lon) * MARGIN
    return LatLon((southWest.lat - lat).coerceAtLeast(-90.0), (southWest.lon - lon).coerceAtLeast(-180.0)) to
        LatLon((northEast.lat + lat).coerceAtMost(90.0), (northEast.lon + lon).coerceAtMost(180.0))
}
