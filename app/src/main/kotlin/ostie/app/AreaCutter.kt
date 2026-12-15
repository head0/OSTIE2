package ostie.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ostie.core.grid.LatLon
import ostie.core.map.CutPlan
import ostie.core.map.PmtilesWriter
import ostie.core.map.Relief
import ostie.core.map.Tile
import ostie.core.map.TileArea
import ostie.core.map.TileSource
import ostie.core.map.renamed
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPOutputStream

/** The map sources the user added by their address (F-24), kept with the app's settings. */
class SourceStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("ostie", Context.MODE_PRIVATE)

    fun all(): List<TileSource> =
        try {
            val list = JSONArray(prefs.getString(KEY, "[]"))
            List(
                list.length(),
            ) { i ->
                list.getJSONObject(i).let {
                    // Sources typed in before C7a have no zooms: they keep the widest.
                    TileSource(
                        it.getString("name"),
                        it.getString("url"),
                        it.optInt("minZoom", 0),
                        it.optInt("maxZoom", TileSource.MAX_ZOOM),
                    )
                }
            }
        } catch (e: org.json.JSONException) {
            emptyList()
        }

    /** A source of the same name is replaced: sending a corrected file again is how a source is fixed (C7a). */
    fun add(source: TileSource) = save(all().filter { it.name != source.name } + source)

    fun remove(source: TileSource) = save(all() - source)

    /** `false`, and nothing changed, when the name is blank or another source has it (D-101). */
    fun rename(
        source: TileSource,
        name: String,
    ): Boolean = all().renamed(source, name)?.also { save(it) } != null

    private fun save(sources: List<TileSource>) {
        val list = JSONArray()
        sources.forEach {
            list.put(
                JSONObject()
                    .put(
                        "name",
                        it.name,
                    ).put("url", it.template)
                    .put("minZoom", it.minZoom)
                    .put("maxZoom", it.maxZoom),
            )
        }
        prefs.edit().putString(KEY, list.toString()).apply()
    }

    private companion object {
        const val KEY = "map-sources"
    }
}

/**
 * Cuts an area out of a map source (F-25): downloads its tiles and packs them into one PMTiles
 * file, the same kind of file as any other map. The source sees which tiles are asked for,
 * nothing else; whether they may be kept is between the user and the provider (D-29).
 */
class AreaCutter(
    private val context: Context,
    private val maps: MapFiles,
) {
    enum class Result { INSTALLED, NOTHING, FAILED }

    /** How a cut ended; [missing] tiles of [total] did not arrive, even when tried again. */
    class Cut(
        val result: Result,
        val missing: Int = 0,
        val total: Int = 0,
    )

    /** Weight of one tile, from a few taken across the area at its most detailed zoom; `null` if none came. */
    suspend fun tileBytes(
        source: TileSource,
        area: TileArea,
    ): Long? =
        withContext(Dispatchers.IO) {
            val sizes =
                CutPlan.samples(area).mapNotNull {
                    try {
                        fetch(source, it)?.size
                    } catch (e: IOException) {
                        null
                    }
                }
            CutPlan.tileBytes(sizes)
        }

    /** Downloads the area and makes it the region map. `onProgress` gets 0..1. */
    suspend fun cut(
        source: TileSource,
        area: TileArea,
        onProgress: (Float) -> Unit,
    ): Cut =
        withContext(Dispatchers.IO) {
            val dir = File(context.getExternalFilesDir(null), "downloads").apply { mkdirs() }
            val data = File(dir, "area.tiles")
            val target = File(dir, "area.part")
            try {
                val tiles = area.tiles()
                val entries = ArrayList<Relief.Entry>(tiles.size)
                var type: Int? = null
                var offset = 0L
                val missing =
                    data.outputStream().buffered().use { out ->
                        fetchTiles(tiles, { fetch(source, it) }, { tile, image ->
                            if (type == null) type = PmtilesWriter.imageType(image)
                            out.write(image)
                            entries += Relief.Entry(tile.id, offset, image.size, 1)
                            offset += image.size
                        }) { withContext(Dispatchers.Main) { onProgress(it) } }
                    }
                // No tile at all: the source has none here, or the network was gone from the start.
                val tileType = type ?: return@withContext Cut(if (missing > 0) Result.FAILED else Result.NOTHING)
                // Tiles tried again come last: the directory lists them in order.
                entries.sortBy { it.tileId }
                writePmtiles(
                    target,
                    data,
                    entries,
                    tileType,
                    area.minZoom,
                    area.maxZoom,
                    area.southWest,
                    area.northEast,
                )
                // The provider's attribution goes with the map (D-103) and is shown on its line; its source makes its line in
                // the Map panel (D-104).
                val installed =
                    maps.install(target, attribution = source.attribution, source = source.name) ==
                        MapFiles.InstallResult.INSTALLED
                Cut(if (installed) Result.INSTALLED else Result.FAILED, missing, tiles.size)
            } catch (e: IOException) {
                Cut(Result.FAILED)
            } finally {
                data.delete()
                target.delete()
            }
        }

    /**
     * One tile image, or `null` when the server says it has none there (404, 204: the sea, outside
     * its coverage). Throws [IOException] when the tile did not arrive: no network, a server error,
     * or a page that is not an image.
     */
    private fun fetch(
        source: TileSource,
        tile: Tile,
    ): ByteArray? {
        val connection =
            try {
                URL(source.url(tile.z, tile.x, tile.y)).openConnection() as HttpURLConnection
            } catch (e: IllegalArgumentException) {
                throw IOException("not an address", e)
            }
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        // Servers refuse clients that do not say what they are.
        connection.setRequestProperty("User-Agent", "OSTIE (offline map app)")
        try {
            return when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    connection.inputStream.use { it.readBytes() }.also {
                        if (PmtilesWriter.imageType(it) == null) throw IOException("not an image")
                    }
                HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_NO_CONTENT -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
    }
}

// A few at a time: fast enough, and gentle on the server.
private const val PARALLEL = 6

/**
 * Fetches [tiles] a few at a time and hands each image to [keep], in the calling thread. The tiles
 * that did not arrive ([fetch] threw [IOException]) are tried once more at the end (D-63, audit
 * finding 6). Returns how many are still missing; a tile the source has not (`null`) is not missing.
 */
internal suspend fun fetchTiles(
    tiles: List<Tile>,
    fetch: (Tile) -> ByteArray?,
    keep: (Tile, ByteArray) -> Unit,
    onProgress: suspend (Float) -> Unit,
): Int {
    var left = tiles
    repeat(2) { pass ->
        val lost = ArrayList<Tile>()
        for ((done, batch) in left.chunked(PARALLEL).withIndex()) {
            val images =
                coroutineScope {
                    batch
                        .map {
                            async {
                                try {
                                    fetch(it) ?: NO_TILE
                                } catch (e: IOException) {
                                    null
                                }
                            }
                        }.awaitAll()
                }
            for ((tile, image) in batch.zip(images)) {
                when {
                    image == null -> lost += tile
                    image !== NO_TILE -> keep(tile, image)
                }
            }
            if (pass == 0) onProgress(minOf(1f, (done + 1) * PARALLEL / tiles.size.toFloat()))
        }
        left = lost
    }
    return left.size
}

private val NO_TILE = ByteArray(0)

/**
 * Writes a PMTiles file at [target]: header, directories, then the tiles of [data] as they lie
 * there, which [entries] (in file order) point into. Used by a cut (F-25) and an import (C7b).
 */
internal fun writePmtiles(
    target: File,
    data: File,
    entries: List<Relief.Entry>,
    tileType: Int,
    minZoom: Int,
    maxZoom: Int,
    southWest: LatLon,
    northEast: LatLon,
) {
    target.outputStream().buffered().use { out ->
        out.write(PmtilesWriter.head(entries, tileType, minZoom, maxZoom, southWest, northEast, data.length(), ::gzip))
        data.inputStream().use { it.copyTo(out) }
    }
}

private fun gzip(bytes: ByteArray): ByteArray =
    ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()
