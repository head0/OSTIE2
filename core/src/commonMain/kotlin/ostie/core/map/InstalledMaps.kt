package ostie.core.map

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ostie.core.grid.LatLon

/** The two families of the maps on the phone: those of the catalogue, and one's own (files, cuts). */
enum class MapFamily { OFFICIAL, OWN }

/**
 * A map kept on the phone (D-53). `stem` is the name of its files in the maps folder
 * (`<stem>.pmtiles`, `.names`, `.relief`, `.contours`): unique per installation, because MapLibre
 * crashes if a file it draws changes under the same name. `regionId` is the catalogue's, `null`
 * for a map opened from a file, cut from a tile source, or installed before this was kept.
 * `catalogued` is what the catalogue offered for the region when it was installed, as the checksum
 * of each file by part (`map`, `names`, `relief`, `contours`): it says what the region should have
 * and which version it is, without a network. `null` when unknown (same cases as `regionId`, and
 * regions installed before version 2 of the index).
 */
@Serializable
data class InstalledMap(
    val stem: String,
    val name: String,
    val regionId: String? = null,
    val catalogued: Map<String, String>? = null,
    /** An image map's see-through step (D-55). Only used for a map of images, and only in expert mode. */
    val seeThrough: SeeThrough = SeeThrough.OPAQUE,
    /** A drawn map shown as lines only (D-55). Only used for a drawn map, and only in expert mode. */
    val linesOnly: Boolean = false,
    /**
     * Left out by the safe start (D-63): OSTIE crashed while drawing it. Listed but not drawn, its
     * files kept; putting it on top tries it again.
     */
    val leftOut: Boolean = false,
    /** What the provider of a cut asks to be shown with its images (D-103); `null` when it asked nothing. */
    val attribution: String? = null,
    /** The name of the source a cut came from (D-104): the cuts of one source are one line of the Map panel. */
    val source: String? = null,
) {
    /** The signature before D-104, for Swift, which does not see Kotlin's default arguments. */
    constructor(
        stem: String,
        name: String,
        regionId: String?,
        catalogued: Map<String, String>?,
        seeThrough: SeeThrough,
        linesOnly: Boolean,
        leftOut: Boolean,
        attribution: String?,
    ) : this(stem, name, regionId, catalogued, seeThrough, linesOnly, leftOut, attribution, null)

    /** The signature before D-103, for Swift, which does not see Kotlin's default arguments. */
    constructor(
        stem: String,
        name: String,
        regionId: String?,
        catalogued: Map<String, String>?,
        seeThrough: SeeThrough,
        linesOnly: Boolean,
        leftOut: Boolean,
    ) : this(stem, name, regionId, catalogued, seeThrough, linesOnly, leftOut, null, null)

    /**
     * Its line in the Map panel when it is a map of images (D-104): the cuts of one source together; a cut made before
     * the source was kept goes with those of the same provider, and an imported file is a line of its own.
     */
    val imagesKey: String get() = imagesKey(jpeg = false)

    /**
     * The same, knowing whether its images are JPEG: a cut made before its source was kept takes the open source of
     * its provider, told apart by the kind of image when the provider has two (BD ORTHO in JPEG, Plan IGN in PNG).
     */
    fun imagesKey(jpeg: Boolean): String =
        LayerList.imagesKey(
            source ?: attribution?.let { OpenSources.of(it, jpeg)?.source?.name } ?: attribution ?: stem,
        )

    val family: MapFamily get() = if (regionId != null) MapFamily.OFFICIAL else MapFamily.OWN

    /** When the map was installed, from the name of its files; `null` for a map installed before names said so. */
    val addedAt: Long?
        get() =
            if (stem.startsWith(MapIndex.STEM_PREFIX)) stem.removePrefix(MapIndex.STEM_PREFIX).toLongOrNull() else null

    /** The next step of this map's look: see-through steps for a map of images, complete or lines only for a drawn one. */
    fun cycled(vector: Boolean): InstalledMap =
        if (vector) copy(linesOnly = !linesOnly) else copy(seeThrough = seeThrough.next())

    /** How this map is drawn: complete and opaque unless expert mode is on and its kind has a setting (D-55). */
    fun look(
        expert: Boolean,
        vector: Boolean,
        own: Int,
    ): MapLook =
        when {
            !expert -> MapLook()
            vector -> MapLook(linesOnly = linesOnly)
            else -> MapLook(opacity = seeThrough.opacity(own))
        }
}

/**
 * The see-through steps of an image map (D-55): opaque, 60 %, 30 % and a fourth the user sets, as
 * a fallback when none of the three suits. The percentages are how much of the map is seen.
 */
@Serializable
enum class SeeThrough {
    OPAQUE,
    SIXTY,
    THIRTY,
    OWN,
    ;

    fun next(): SeeThrough = entries[(ordinal + 1) % entries.size]

    /** `own` is the user's own value, in percent. */
    fun opacity(own: Int): Double =
        when (this) {
            OPAQUE -> 1.0
            SIXTY -> 0.6
            THIRTY -> 0.3
            OWN -> own / 100.0
        }

    companion object {
        const val OWN_DEFAULT = 50
        private const val OWN_STEP = 10

        /** The own value after one press left (`-1`) or right (`+1`): by 10 %, between 10 % and 90 %. */
        fun ownAfter(
            own: Int,
            direction: Int,
        ): Int = (own + direction * OWN_STEP).coerceIn(OWN_STEP, 100 - OWN_STEP)
    }
}

/** How the style draws one map: `opacity` of an image map, or a drawn map as `linesOnly` (D-55). */
data class MapLook(
    val opacity: Double = 1.0,
    val linesOnly: Boolean = false,
)

/**
 * The installed maps, top first: the one that comes first hides the others over its whole
 * rectangle. Kept as one small file in the maps folder (`docs/formats/maps-index.md`).
 * `retired` holds files that no longer belong to a map but may still be read by the style on
 * screen: they are deleted once the new style is up.
 */
@Serializable
data class MapIndex(
    val maps: List<InstalledMap> = emptyList(),
    val retired: List<String> = emptyList(),
    val version: Int = VERSION,
) {
    /** The new map goes on top; the earlier copy of the same region, if any, is replaced. */
    fun install(map: InstalledMap): MapIndex {
        val same = maps.filter { map.regionId != null && it.regionId == map.regionId }
        return copy(maps = listOf(map) + (maps - same.toSet()), retired = retired + same.map { it.stem })
    }

    /** The user's choice of a map: on top, and drawn again if the safe start had left it out. */
    fun putOnTop(stem: String): MapIndex {
        val map = maps.firstOrNull { it.stem == stem } ?: return this
        return copy(maps = listOf(map.copy(leftOut = false)) + (maps - map))
    }

    /**
     * The safe start (D-63, block A2): the map to leave out when the previous start did not get as
     * far as a drawn map (`startUnfinished`) and ended in a crash (`crashed`). It is the map added
     * last among those still drawn, the likely cause; if it was not, the next crash takes the next
     * one. `null` otherwise: a start the user cut short, or a crash once the map was drawn.
     */
    fun toLeaveOut(
        startUnfinished: Boolean,
        crashed: Boolean,
    ): String? =
        if (!startUnfinished || !crashed) {
            null
        } else {
            maps.filter { !it.leftOut }.maxByOrNull { it.addedAt ?: 0 }?.stem
        }

    fun leaveOut(stem: String): MapIndex =
        copy(
            maps =
                maps.map {
                    if (it.stem ==
                        stem
                    ) {
                        it.copy(leftOut = true)
                    } else {
                        it
                    }
                },
        )

    /** The top map goes under the others, so each map comes up in turn (D-59). One map or none: no change. */
    fun nextOnTop(): MapIndex = if (maps.size < 2) this else copy(maps = maps.drop(1) + maps.first())

    fun delete(stem: String): MapIndex =
        if (maps.none { it.stem == stem }) {
            this
        } else {
            copy(
                maps = maps.filter { it.stem != stem },
                retired =
                    retired + stem,
            )
        }

    /** The next step of one map's look (D-55); `vector` says whether the map is a drawn one. */
    fun cycleLook(
        stem: String,
        vector: Boolean,
    ): MapIndex = copy(maps = maps.map { if (it.stem == stem) it.cycled(vector) else it })

    /** The retired files are gone. */
    fun deleted(): MapIndex = copy(retired = emptyList())

    /**
     * Brings the index in line with the folder: `onDisk` is each map file's stem and its time. A map
     * without its file leaves the list; a file the index does not know (a map installed before the
     * index existed) goes under the others, newest first, named by `nameOf(time)` (its date).
     */
    fun settle(
        onDisk: Map<String, Long>,
        nameOf: (Long) -> String,
    ): MapIndex {
        val kept = maps.filter { it.stem in onDisk }
        val known = maps.map { it.stem }.toSet() + retired
        val old =
            onDisk.entries
                .filter { it.key !in known }
                .sortedByDescending { it.value }
                .map { InstalledMap(it.key, nameOf(it.value)) }
        return copy(maps = kept + old, retired = retired.filter { it in onDisk })
    }

    /** Always written as the current version: an older file is read as it is and comes back as this one. */
    fun encode(): String = JSON.encodeToString(serializer(), copy(version = VERSION))

    companion object {
        const val VERSION = 3

        /** A map installed by OSTIE is named this, followed by the time of its installation in milliseconds. */
        const val STEM_PREFIX = "region-"

        private val JSON =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

        /** An index that cannot be read is an empty one: the maps in the folder are then listed by date. */
        fun decode(text: String): MapIndex =
            try {
                JSON.decodeFromString(serializer(), text)
            } catch (e: IllegalArgumentException) {
                MapIndex()
            }
    }
}

/** The rectangle of an installed map, from its header. */
data class MapCoverage(
    val stem: String,
    val southWest: LatLon,
    val northEast: LatLon,
) {
    fun covers(p: LatLon) = p.lat in southWest.lat..northEast.lat && p.lon in southWest.lon..northEast.lon
}

/**
 * The answer of the uppermost map that covers `p` and has one (D-53), for a list ordered top first:
 * a map with no relief of its own leaves the point to the next one.
 */
fun <R : Any> List<MapCoverage>.firstAnswer(
    p: LatLon,
    answer: (MapCoverage) -> R?,
): R? = firstNotNullOfOrNull { if (it.covers(p)) answer(it) else null }
