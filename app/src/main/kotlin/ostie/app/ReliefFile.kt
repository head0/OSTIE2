package ostie.app

import android.graphics.BitmapFactory
import ostie.core.grid.LatLon
import ostie.core.map.Relief
import ostie.core.map.ReliefReader
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.zip.GZIPInputStream

/**
 * The relief file of the region map (D-19), read for its altitudes by the core's [ReliefReader]:
 * this gives it the file's bytes and decodes the PNG tiles. Format: `docs/formats/relief-file.md`.
 */
class ReliefFile private constructor(
    private val file: RandomAccessFile,
    private val reader: ReliefReader,
) : Closeable {
    /** Altitude in metres at `place`, or `null` outside the file. */
    fun elevation(place: LatLon): Double? = reader.elevation(place)

    /** Altitudes at `samples` regular steps from `from` to `to`, or `null` if part of the line is outside the file. */
    fun profile(
        from: LatLon,
        to: LatLon,
        samples: Int,
    ): List<Double>? = reader.profile(from, to, samples)

    override fun close() = file.close()

    companion object {
        /** `null` if the file is not a relief file this version reads. */
        fun open(path: File): ReliefFile? {
            val file =
                try {
                    RandomAccessFile(path, "r")
                } catch (e: IOException) {
                    return null
                }
            val reader =
                ReliefReader.open(
                    file.length(),
                    { offset, length -> read(file, offset, length) },
                    { GZIPInputStream(it.inputStream()).use { s -> s.readBytes() } },
                    ::decode,
                )
            if (reader == null) file.close()
            return reader?.let { ReliefFile(file, it) }
        }

        private fun read(
            file: RandomAccessFile,
            offset: Long,
            length: Int,
        ): ByteArray {
            val bytes = ByteArray(length)
            file.seek(offset)
            file.readFully(bytes)
            return bytes
        }

        private fun decode(png: ByteArray): FloatArray? {
            val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size) ?: return null
            val size = Relief.TILE_SIZE
            if (bitmap.width != size || bitmap.height != size) return null
            val pixels = IntArray(size * size)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            bitmap.recycle()
            return FloatArray(pixels.size) { i ->
                val p = pixels[i]
                Relief.meters((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF).toFloat()
            }
        }
    }
}
