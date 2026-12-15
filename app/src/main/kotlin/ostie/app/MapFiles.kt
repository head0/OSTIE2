package ostie.app

import android.content.Context
import android.net.Uri
import android.util.Log
import ostie.core.map.CatalogueEntry
import ostie.core.map.InstalledMap
import ostie.core.map.MapFault
import ostie.core.map.MapFile
import ostie.core.map.MapIndex
import ostie.core.map.MapInfo
import ostie.core.map.MapPart
import ostie.core.map.shas
import ostie.core.map.weightOf
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.text.DateFormat
import java.util.Date
import java.util.zip.GZIPInputStream

/**
 * Where the maps live on the phone (D-23, D-53):
 * - the light world map, shipped in the app and copied once to private storage;
 * - the region maps, in the app's own folder `Android/data/ostie.app/files/maps/` (also reachable
 *   with adb for testing). Several stay at once; `index.json` there keeps their names and order.
 */
class MapFiles(
    private val context: Context,
) {
    /** `DAMAGED`: a map file that does not hold together, refused before it can crash the app (D-63). */
    enum class InstallResult { INSTALLED, NOT_A_MAP, DAMAGED, FAILED }

    /** An installed map and the files that came with it. */
    class Installed(
        val map: InstalledMap,
        val file: File,
        val names: File?,
        val relief: File?,
        val contours: File?,
    ) {
        private fun part(part: String) =
            when (part) {
                MapPart.MAP -> file
                MapPart.NAMES -> names
                MapPart.RELIEF -> relief
                else -> contours
            }

        /** The parts of this map that are on the phone. */
        val present: Set<String> get() = MapPart.ALL.filter { part(it) != null }.toSet()

        /** What the map's files weigh on the phone. */
        val bytes: Long get() = weightOf { part(it)?.length() }
    }

    private val mapsDir: File
        get() = File(context.getExternalFilesDir(null), "maps").apply { mkdirs() }

    private val worldFile: File
        get() = File(context.filesDir, WORLD)

    /** The installed maps, the upper one first. Also brings the index in line with the folder. */
    @Synchronized
    fun installed(): List<Installed> {
        val index = settled()
        return index.maps.map { m ->
            fun beside(ending: String) = File(mapsDir, "${m.stem}.$ending").takeIf { it.exists() }
            Installed(m, File(mapsDir, "${m.stem}.$MAP"), beside(NAMES), beside(RELIEF), beside(CONTOURS))
        }
    }

    /** The index, as the folder says it is. Written back if the folder changed it (an old map found, a file gone). */
    private fun settled(): MapIndex {
        val file = File(mapsDir, INDEX)
        val read = if (file.exists()) MapIndex.decode(file.readText()) else MapIndex()
        val onDisk =
            mapsDir
                .listFiles { f -> f.extension == MAP }
                .orEmpty()
                .associate { it.nameWithoutExtension to it.lastModified() }
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        val settled = read.settle(onDisk) { format.format(Date(it)) }
        if (settled != read || !file.exists()) write(settled)
        return settled
    }

    private fun write(index: MapIndex) {
        try {
            writeSafely(File(mapsDir, INDEX), index.encode())
        } catch (e: IOException) {
            // The previous index stays whole; a map file it misses is found again by settled().
            Log.w("OSTIE", "Maps index not written", e)
        }
    }

    @Synchronized
    fun putOnTop(stem: String) = write(settled().putOnTop(stem))

    /** The top map goes under the others (D-59). The name of the map now on top, or `null` with fewer than two maps. */
    @Synchronized
    fun nextOnTop(): String? {
        val next = settled().nextOnTop()
        if (next.maps.size < 2) return null
        write(next)
        return next.maps.first().name
    }

    /** The next step of the map's look (D-55); `vector` says whether it is a drawn map. */
    @Synchronized
    fun cycleLook(
        stem: String,
        vector: Boolean,
    ) = write(settled().cycleLook(stem, vector))

    /** Takes the map out of the list. Its files stay until [removeRetired]: the style on screen still reads them. */
    @Synchronized
    fun delete(stem: String) = write(settled().delete(stem))

    /**
     * Deletes the files of the maps that were replaced or deleted. Called once the new style is
     * the one on screen: until then MapLibre still reads the previous files.
     */
    @Synchronized
    fun removeRetired() {
        val index = settled()
        for (stem in index.retired) {
            for (ending in listOf(MAP, NAMES, RELIEF, CONTOURS)) File(mapsDir, "$stem.$ending").delete()
        }
        if (index.retired.isNotEmpty()) write(index.deleted())
    }

    /** Puts a downloaded names, relief or contours file ([MapPart]) next to the map `stem`. */
    fun installPart(
        stem: String,
        part: String,
        file: File,
    ) = move(file, File(mapsDir, "$stem.${ending(part)}"))

    private fun ending(part: String) =
        when (part) {
            MapPart.NAMES -> NAMES
            MapPart.RELIEF -> RELIEF
            else -> CONTOURS
        }

    /** Room left on the phone's storage, in bytes. */
    fun freeBytes(): Long = mapsDir.usableSpace

    /** Area and zooms of a map file, from its header; `null` if unreadable. */
    fun info(file: File): MapInfo? =
        try {
            file.inputStream().use { MapFile.info(readHeader(it, MapFile.FULL_HEADER_BYTES)) }
        } catch (e: IOException) {
            null
        }

    /**
     * The world map, copied out of the app on first use or after an app update that changed it.
     * `null` for a build made without it (see tools/map). Slow the first time: not on the main thread.
     */
    fun world(): File? =
        // One copy at a time, across the whole app: a screen rebuilt by Android has its own MapFiles (audit, finding 20).
        synchronized(MapFiles) {
            val size =
                try {
                    context.assets.openFd("map/$WORLD").use { it.length }
                } catch (e: IOException) {
                    return null
                }
            if (!worldFile.exists() || worldFile.length() != size) {
                val part = File(worldFile.path + ".part")
                context.assets.open("map/$WORLD").use { input -> part.outputStream().use { input.copyTo(it) } }
                if (!part.renameTo(worldFile)) return null
            }
            worldFile
        }

    /**
     * Copies a map the user opened with OSTIE into the maps folder, as one more map on top (D-53).
     * Slow: not on the main thread.
     */
    fun install(uri: Uri): InstallResult {
        val part = File(mapsDir, "incoming.part")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return InstallResult.FAILED
            input.use {
                val header = readHeader(it, MapFile.HEADER_BYTES)
                if (!MapFile.isPmtiles(header)) return InstallResult.NOT_A_MAP
                part.outputStream().use { out ->
                    out.write(header)
                    it.copyTo(out)
                }
            }
            checked(part, null)
        } catch (e: IOException) {
            InstallResult.FAILED
        } catch (e: SecurityException) {
            // The app that handed the file over did not let OSTIE read it (audit, finding 5).
            InstallResult.FAILED
        } finally {
            part.delete()
        }
    }

    /** The first [size] bytes of an opened file, fewer if it is shorter; `null` if it cannot be read. */
    fun readStart(
        uri: Uri,
        size: Int,
    ): ByteArray? =
        try {
            context.contentResolver.openInputStream(uri)?.use { readHeader(it, size) }
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }

    /** Installs a map cut or converted by the app, as one more map on top; [name] or else the date names it. */
    fun install(
        file: File,
        name: String? = null,
        attribution: String? = null,
        source: String? = null,
    ): InstallResult =
        try {
            checked(file, null, name, attribution, source)
        } catch (e: IOException) {
            InstallResult.FAILED
        }

    /**
     * Installs a region downloaded from the catalogue on top; its own earlier copy, if any, goes
     * (D-53). Returns the name its files carry, for the names, relief and contours that follow, or
     * `null` if the file is not a map.
     */
    fun install(
        file: File,
        entry: CatalogueEntry,
    ): String? =
        try {
            if (fault(file) == null) add(file, entry) else null
        } catch (e: IOException) {
            null
        }

    /** Installs `file` if it holds together as a map (D-63); otherwise leaves it where it is. */
    private fun checked(
        file: File,
        entry: CatalogueEntry?,
        name: String? = null,
        attribution: String? = null,
        source: String? = null,
    ): InstallResult =
        when (fault(file)) {
            null -> {
                add(file, entry, name, attribution, source)
                InstallResult.INSTALLED
            }
            MapFault.NOT_PMTILES -> InstallResult.NOT_A_MAP
            else -> InstallResult.DAMAGED
        }

    /** After a start that ended in a crash, the map added last is no longer drawn (D-63). Its name, or `null`. */
    @Synchronized
    fun leaveOutAfterCrash(
        startUnfinished: Boolean,
        crashed: Boolean,
    ): String? {
        val index = settled()
        val stem = index.toLeaveOut(startUnfinished, crashed) ?: return null
        write(index.leaveOut(stem))
        return index.maps.first { it.stem == stem }.name
    }

    /**
     * The new map gets a name of its own and the previous ones stay until [removeRetired].
     * MapLibre keeps the layout of a file it has opened: a different map under the same name
     * while it is still drawn made it read nonsense and crash the app.
     */
    @Synchronized
    private fun add(
        newMap: File,
        entry: CatalogueEntry?,
        given: String? = null,
        attribution: String? = null,
        source: String? = null,
    ): String {
        val index = settled()
        val stem = "${MapIndex.STEM_PREFIX}${System.currentTimeMillis()}"
        move(newMap, File(mapsDir, "$stem.$MAP"))
        val name =
            entry?.name ?: given ?: DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())
        write(
            index.install(
                InstalledMap(stem, name, entry?.id, entry?.shas(), attribution = attribution, source = source),
            ),
        )
        return stem
    }

    private fun move(
        from: File,
        to: File,
    ) {
        if (from.renameTo(to)) return
        // Not on the same storage: copy instead.
        from.copyTo(to, overwrite = true)
        from.delete()
    }

    /** Reads up to `size` bytes. InputStream.readNBytes only exists from Android 13; the floor device runs 12 (D-18). */
    private fun readHeader(
        input: InputStream,
        size: Int,
    ): ByteArray {
        val header = ByteArray(size)
        var read = 0
        while (read < size) {
            val n = input.read(header, read, size - read)
            if (n < 0) break
            read += n
        }
        return if (read == size) header else header.copyOf(read)
    }

    companion object {
        /** What is wrong with a map file, or `null` when it holds together ([MapFile.check]). */
        fun fault(file: File): MapFault? =
            RandomAccessFile(file, "r").use { f ->
                MapFile.check(
                    f.length(),
                    { offset, length ->
                        f.seek(offset)
                        ByteArray(length).also { f.readFully(it) }
                    },
                    { GZIPInputStream(it.inputStream()).use { s -> s.readBytes() } },
                )
            }

        private const val WORLD = "world.pmtiles"

        // Endings of the files of the maps folder: "<name>.pmtiles" is a region map, and
        // "<name>.names", "<name>.relief" and "<name>.contours" go with it. The relief and the
        // contours are PMTiles files too, but must not be taken for a map.
        private const val MAP = "pmtiles"
        private const val NAMES = "names"
        private const val RELIEF = "relief"
        private const val CONTOURS = "contours"
        private const val INDEX = "index.json"
    }
}
