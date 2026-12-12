package ostie.core.grid

/**
 * The position under the crosshair as the readout shows it (F-03, F-15, F-23): the place in the
 * chosen format, and the short reference of the grid unless it is ambiguous.
 */
data class Readout(
    val full: String,
    val shortRef: String?,
) {
    companion object {
        /**
         * `here` in `format`, plus the short reference unless `seen` (the screen's corners) spans more
         * than one 100 km square or is unknown. `null` where MGRS does not exist (beyond 84° N or 80° S).
         */
        fun at(
            here: LatLon,
            seen: List<LatLon>?,
            format: CoordinateFormat,
        ): Readout? {
            val mgrs = runCatching { Mgrs.from(here) }.getOrNull() ?: return null
            // The short reference stays the grid's (D-10), whatever the format.
            val ambiguous =
                seen == null || runCatching { GridDisplay.needsFullReference(seen + here) }.getOrDefault(true)
            return Readout(format.format(here), if (ambiguous) null else ShortRef.of(mgrs).format())
        }
    }
}
