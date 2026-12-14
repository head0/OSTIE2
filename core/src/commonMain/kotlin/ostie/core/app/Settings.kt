package ostie.core.app

import ostie.core.map.OpenSources

/** The *Screen* setting (D-89), the same on both phones. */
enum class ScreenMode {
    /** The screen switches off as the phone decides. */
    NORMAL,

    /** The screen switches off; waking the phone shows OSTIE without the code (Android only). */
    OVER_LOCK_SCREEN,

    /** The screen stays on while OSTIE is in front. */
    STAYS_ON,
    ;

    companion object {
        val DEFAULT = STAYS_ON

        /** The choices offered: an iPhone cannot show an app without the code (`overLockScreen` false). */
        fun choices(overLockScreen: Boolean): List<ScreenMode> =
            if (overLockScreen) entries else listOf(NORMAL, STAYS_ON)

        /** The saved choice, by its name; the default when none or unknown. */
        fun read(saved: String?): ScreenMode = entries.firstOrNull { it.name == saved } ?: DEFAULT
    }
}

/** The pills of the sun and the moon on the map (block F2). All off until chosen. */
enum class SkyPill { SUNRISE, SUNSET, END_OF_DAYLIGHT, HUNTING_LIGHT, MOON }

/**
 * What the readout under the position can show (D-76), top to bottom: the lines of *What is shown on the
 * map*. What was always there stays on; the field tools are off until chosen.
 */
enum class ReadoutItem(
    val onByDefault: Boolean,
) {
    ALTITUDE(true),
    FROM_ME(true),
    BACK_BEARING(false),
    SLOPE(false),
    ;

    /** `saved` is the user's choice, `null` if none was made. */
    fun shown(saved: Boolean?): Boolean = saved ?: onByDefault
}

/** One line of *About, licences* (D-90): who or what, and under which licence. Names are not translated. */
data class Credit(
    val name: String,
    val licence: String?,
) {
    val text: String get() = if (licence == null) name else "$name · $licence"
}

/** Everyone credited in *Settings › About, licences* on both phones, as in the README (D-90). */
object Credits {
    val mapData =
        listOf(
            Credit("© OpenStreetMap contributors", "ODbL"),
            Credit("Map tiles made with Protomaps", null),
            Credit("French regions: BD TOPO and RGE ALTI, IGN", "Licence Ouverte 2.0"),
            Credit("Elevation of Luxembourg: Administration du cadastre et de la topographie", "CC0"),
        ) + OpenSources.all.map { Credit("${it.source.name}, ${it.attribution}", it.licence) }

    /** The libraries and fonts shipped in both apps; each app adds its platform's own. */
    val software =
        listOf(
            Credit("MapLibre Native", "BSD 2-Clause"),
            Credit("Kotlin and kotlinx.serialization", "Apache 2.0"),
            Credit("Noto Sans fonts", "SIL Open Font License 1.1"),
        )
}

/**
 * Where the map was left: OSTIE opens there again, at the same zoom and bearing (Hugo, 13/12/2026). Saved under
 * [KEY] as `lat lon zoom bearing`, the same on both phones.
 */
data class LastView(
    val lat: Double,
    val lon: Double,
    val zoom: Double,
    val bearing: Double,
) {
    fun write(): String = "$lat $lon $zoom $bearing"

    companion object {
        const val KEY = "last-view"

        /** Null when nothing was saved or it is damaged: the map then frames the upper map, as before. */
        fun read(saved: String?): LastView? {
            val n = saved?.split(' ')?.map { it.toDoubleOrNull() ?: return null } ?: return null
            if (n.size != 4 || n[0] !in -90.0..90.0 || n[1] !in -180.0..180.0) return null
            return LastView(n[0], n[1], n[2], n[3])
        }
    }
}
