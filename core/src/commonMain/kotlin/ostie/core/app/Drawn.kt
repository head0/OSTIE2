package ostie.core.app

import ostie.core.Colours
import ostie.core.design.MapColours

/** How a colour name of the format is drawn on both phones (`docs/formats/objects.md`, *Colours*). */
fun colourHex(colour: String): String = MapColours.DRAWING[colour] ?: MapColours.DRAWING.getValue(Colours.RED)

/** "4200 m²" below a hectare, "3.2 ha" below a square kilometre, then "1.25 km²". */
fun formatSurface(squareMeters: Double): String =
    when {
        squareMeters < 10_000 -> "${squareMeters.toInt()} m²"
        squareMeters < 1_000_000 -> Numbers.mark("${(squareMeters / 1_000).toInt() / 10.0} ha")
        else -> Numbers.mark("${(squareMeters / 10_000).toInt() / 100.0} km²")
    }

/** "850 m", "12.4 km": the length of a drawing while it is drawn, cut down rather than rounded. */
fun formatLength(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m" else Numbers.mark("${(meters / 100).toInt() / 10.0} km")
