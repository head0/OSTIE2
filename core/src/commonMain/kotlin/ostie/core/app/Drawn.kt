package ostie.core.app

import ostie.core.Colours

/** How a colour name of the format is drawn on both phones (`docs/formats/objects.md`, *Colours*). */
fun colourHex(colour: String): String =
    when (colour) {
        Colours.ORANGE -> "#FB8C00"
        Colours.YELLOW -> "#FDD835"
        Colours.GREEN -> "#43A047"
        Colours.BLUE -> "#1E88E5"
        Colours.PURPLE -> "#8E24AA"
        Colours.BLACK -> "#212121"
        Colours.WHITE -> "#FAFAFA"
        else -> "#E53935"
    }

/** "4200 m²" below a hectare, "3.2 ha" below a square kilometre, then "1.25 km²". */
fun formatSurface(squareMeters: Double): String =
    when {
        squareMeters < 10_000 -> "${squareMeters.toInt()} m²"
        squareMeters < 1_000_000 -> "${(squareMeters / 1_000).toInt() / 10.0} ha"
        else -> "${(squareMeters / 10_000).toInt() / 100.0} km²"
    }
