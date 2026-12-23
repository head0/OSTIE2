package ostie.core.paste

import ostie.core.Colours
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.Pace
import ostie.core.PointRings
import ostie.core.PointSector
import ostie.core.PointSymbols
import ostie.core.Sector
import ostie.core.grid.LatLon
import kotlin.math.abs
import kotlin.math.floor

/**
 * One element of a text to paste (ADR 0006): a point with its symbol, or a line, an area or a
 * track with its colour. Only what the text carries: no note, photo, time, author or id.
 */
data class PasteElement(
    val kind: String,
    val name: String,
    val points: List<LatLon>,
    val symbol: String = PointSymbols.POINT,
    val colour: String = Colours.DEFAULT,
    /** What a `custom` symbol draws; `null` for any other symbol. */
    val glyph: String? = null,
    /** The rings of a point, radii in whole metres (F3); empty for none and for anything but a point. */
    val rings: List<Int> = emptyList(),
    /** The sector of a point (F4, D-98); null for none and for anything but a point. */
    val sector: Sector? = null,
    /** What a mission adds to its name (F6c); null for anything but a mission, which has no points. */
    val mission: PasteMission? = null,
)

/**
 * A mission in a text (F6c, D-92): its pace, when it leaves (milliseconds since 1970, to the minute; `null` for not
 * set) and its itineraries in the order main, alternatives, returns, each with the line it is. The lines are elements
 * of the same text: the text says where they are among its elements, and the reader puts them here.
 */
data class PasteMission(
    val pace: Pace,
    val leave: Long?,
    val itineraries: List<Pair<ItineraryKind, PasteElement>>,
)

/**
 * The format of ADR 0006, as `tools/paste/make_vectors.py` writes it: Protocol Buffers in columns,
 * positions in 1/100000 degree chained as differences, Crockford base32, pieces of at most 160
 * characters each with a 4-symbol check. The wire format is written by hand: six fields of two wire
 * types do not justify a library (D-12, ADR 0006 open point 4).
 */
object PasteFormat {
    /** The tables of the text, in their fixed order: new values are added at the end only. */
    val symbols: List<String> = PointSymbols.all.map { it.id }.let { it.take(9) + PointSymbols.CUSTOM + it.drop(9) }
    val colours: List<String> = Colours.all
    val kinds: List<String> = listOf(Kinds.POI, Kinds.LINE, Kinds.AREA, Kinds.TRACK, Kinds.MISSION)

    const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    const val MARKER = "OST1"

    /** 138 symbols: with `OST1 99/99 XXXX ` and ` XXXX.` a piece is at most 160 characters, one SMS. */
    const val PIECE_BYTES = 86
    const val MAX_PIECES = 99

    private const val SCALE = 100_000.0
    private const val MINUTE_MS = 60_000L

    /** A leaving time outside the years 2000 to 2100 reads as not set (a text is not trusted). */
    private const val MIN_LEAVE_MINUTES = 15_778_080L
    private const val MAX_LEAVE_MINUTES = 68_374_080L

    /** At most [n] values, fewer when the column ends. */
    private fun Iterator<Long>.take(n: Long): List<Long> = buildList { while (size < n && hasNext()) add(next()) }

    // ---------------------------------------------------------------- the text

    /** The whole text, cut in pieces, one per line when joined. */
    fun write(
        elements: List<PasteElement>,
        pieceBytes: Int = PIECE_BYTES,
    ): List<String> = cut(encode(elements), pieceBytes)

    fun cut(
        payload: ByteArray,
        pieceBytes: Int = PIECE_BYTES,
    ): List<String> {
        val parts =
            (payload.indices step pieceBytes).map {
                payload.copyOfRange(
                    it,
                    minOf(it + pieceBytes, payload.size),
                )
            }
        require(parts.size <= MAX_PIECES) { "Too long: choose fewer elements" }
        val id = textId(payload)
        return parts.mapIndexed { i, part ->
            val head = "$MARKER ${i + 1}/${parts.size}"
            val data = base32(part)
            "$head $id $data ${pieceCheck(i + 1, parts.size, id, data)}."
        }
    }

    /** The identity of a text: the first 20 bits of the SHA-256 of its bytes, 4 symbols. */
    fun textId(payload: ByteArray): String = hash20(payload)

    internal fun pieceCheck(
        k: Int,
        n: Int,
        id: String,
        data: String,
    ): String = hash20("$MARKER$k/$n$id$data".encodeToByteArray())

    private fun hash20(bytes: ByteArray): String = base32(sha256(bytes).copyOf(3)).take(4)

    // ---------------------------------------------------------------- positions

    /** Degrees to whole 1/100000 degree, half away from zero (the stored values have six decimals at most). */
    internal fun units(degrees: Double): Int {
        val scaled = abs(degrees) * SCALE
        val whole = floor(scaled)
        val rounded = if (abs(scaled - whole - 0.5) < 1e-6) whole + 1 else floor(scaled + 0.5)
        return (if (degrees < 0) -rounded else rounded).toInt()
    }

    internal fun degrees(units: Int): Double = units / SCALE

    // ---------------------------------------------------------------- Protocol Buffers, by hand

    fun encode(elements: List<PasteElement>): ByteArray {
        val kindsColumn = mutableListOf<Long>()
        val styles = mutableListOf<Long>()
        val counts = mutableListOf<Long>()
        val coords = mutableListOf<Long>()
        val names = Bytes()
        val glyphs = Bytes()
        val rings = mutableListOf<Long>()
        val sectors = mutableListOf<Long>()
        val missions = mutableListOf<Long>()
        val leaves = mutableListOf<Long>()
        var last = intArrayOf(0, 0)
        for (e in elements) {
            kindsColumn += kinds.indexOf(e.kind).coerceAtLeast(0).toLong()
            names.string(2, e.name)
            if (e.kind == Kinds.POI) {
                styles += symbols.indexOf(e.symbol).coerceAtLeast(0).toLong()
                if (e.symbol == PointSymbols.CUSTOM) glyphs.string(6, e.glyph.orEmpty())
                rings += e.rings.size.toLong()
                rings += e.rings.map { it.toLong() }
                sectors += listOfNotNull(e.sector).size.toLong()
                e.sector?.let {
                    sectors +=
                        listOf(PointSector.tenths(it.from), PointSector.tenths(it.to), it.range).map(Int::toLong)
                }
            } else if (e.kind == Kinds.MISSION) {
                // F6c: a style and a count of 0, so that a reader without missions stays in step with the columns.
                styles += 0
                counts += 0
                val m = e.mission ?: PasteMission(Pace.NORMAL, null, emptyList())
                // Where its lines are among the elements; a line the text does not hold is left out.
                val lines =
                    m.itineraries.mapNotNull { (k, line) ->
                        elements.indexOf(line).takeIf { it >= 0 }?.let {
                            k to
                                it
                        }
                    }
                missions += listOf(m.pace.ordinal.toLong(), lines.size.toLong())
                lines.forEach { (k, at) -> missions += listOf(k.ordinal.toLong(), at.toLong()) }
                leaves += (m.leave ?: 0L) / MINUTE_MS
            } else {
                styles += colours.indexOf(e.colour).coerceAtLeast(0).toLong()
                counts += e.points.size.toLong()
            }
            for (p in e.points) {
                val now = intArrayOf(units(p.lat), units(p.lon))
                for (axis in 0..1) coords += zigzag(now[axis] - last[axis])
                last = now
            }
        }
        val out = Bytes()
        out.packed(1, kindsColumn)
        out.raw(names)
        out.packed(3, styles)
        // F6c: the column of counts stays when a mission is there, though every count may be 0.
        out.packed(4, counts, force = elements.any { it.kind == Kinds.MISSION })
        out.packed(5, coords)
        out.raw(glyphs)
        // F3: only when a point has rings, so that a text without any is what it was before.
        if (elements.any { it.rings.isNotEmpty() }) out.packed(7, rings)
        // F4: likewise only when a point has a sector.
        if (elements.any { it.sector != null }) out.packed(8, sectors)
        // F6c: per mission, its pace, its number of itineraries, then each one's kind and the place of its line.
        out.packed(9, missions, force = missions.isNotEmpty())
        // F6c: per mission, when it leaves in minutes since 1970 (0: not set).
        out.packed(10, leaves)
        return out.toByteArray()
    }

    /** What a text holds: the elements that can be drawn, and how many could not. */
    data class Decoded(
        val elements: List<PasteElement>,
        val unreadable: Int,
    )

    /** Throws [IllegalArgumentException] when the bytes are not a text of this format. */
    fun decode(payload: ByteArray): Decoded {
        val column = mutableMapOf<Int, MutableList<Long>>()
        val strings = mutableMapOf<Int, MutableList<String>>()
        val reader = Reader(payload)
        while (reader.more()) {
            val key = reader.varint()
            val number = (key ushr 3).toInt()
            when ((key and 7).toInt()) {
                0 -> column.getOrPut(number) { mutableListOf() } += reader.varint()
                1 -> reader.skip(8)
                2 -> {
                    val bytes = reader.bytes(reader.varint().toInt())
                    if (number == 2 || number == 6) {
                        strings.getOrPut(number) { mutableListOf() } += bytes.decodeToString()
                    } else {
                        // a packed column; any other field of a newer version is read and dropped
                        val inner = Reader(bytes)
                        val values = column.getOrPut(number) { mutableListOf() }
                        while (inner.more()) values += inner.varint()
                    }
                }
                5 -> reader.skip(4)
                else -> throw IllegalArgumentException("Not a text to paste")
            }
        }
        val names = strings[2].orEmpty()
        val glyphs = strings[6].orEmpty().iterator()
        val kindsColumn = column[1].orEmpty()
        val styles = column[3].orEmpty()
        val counts = column[4].orEmpty().iterator()
        val coords = column[5].orEmpty().map { unzigzag(it) }.iterator()
        val radii = column[7].orEmpty().iterator()
        val arcs = column[8].orEmpty().iterator()
        val routes = column[9].orEmpty().iterator()
        val leaves = column[10].orEmpty().iterator()
        var last = intArrayOf(0, 0)
        var unreadable = 0
        val elements = mutableListOf<PasteElement>()
        val found = arrayOfNulls<PasteElement>(names.size)
        // F6c: a mission waits for the others, since its lines may come after it in the text.
        val waiting = mutableListOf<Pair<PasteElement, PasteMission>>()
        val pending = mutableListOf<List<Pair<ItineraryKind?, Int>>>()
        names.forEachIndexed { i, name ->
            val kind = kinds.getOrNull(kindsColumn.getOrElse(i) { 0 }.toInt())
            val style = styles.getOrElse(i) { 0 }.toInt()
            val size =
                when {
                    kind == Kinds.POI -> 1
                    kind == Kinds.MISSION -> if (counts.hasNext()) counts.next().toInt() else 0
                    else -> counts.nextOrFail().toInt()
                }
            val units =
                (0 until size).map {
                    last = intArrayOf(last[0] + coords.nextOrFail().toInt(), last[1] + coords.nextOrFail().toInt())
                    last
                }
            val glyph =
                if (kind == Kinds.POI &&
                    symbols.getOrNull(style) == PointSymbols.CUSTOM
                ) {
                    glyphs.nextOrFail()
                } else {
                    null
                }
            // F3: for every point, its number of rings then their radii; a short column gives no rings.
            val rings =
                if (kind == Kinds.POI && radii.hasNext()) {
                    radii.take(radii.next()).map { it.toInt() }
                } else {
                    emptyList()
                }
            // F4: for every point, its number of sectors then each one's edges in tenths of a degree and its range;
            // the first that reads is kept (one per point today).
            val sector =
                if (kind == Kinds.POI && arcs.hasNext()) {
                    val n = arcs.next()
                    // not a loop of the length the text says: a text is not trusted
                    val read = mutableListOf<List<Long>>()
                    while (read.size < n &&
                        arcs.hasNext()
                    ) {
                        read += (0 until 3).map { if (arcs.hasNext()) arcs.next() else -1L }
                    }
                    read.firstNotNullOfOrNull { (from, to, range) ->
                        PointSector.read("${from / 10.0} ${to / 10.0} $range".takeIf { from >= 0 && to >= 0 })
                    }
                } else {
                    null
                }
            val points = runCatching { units.map { LatLon(degrees(it[0]), degrees(it[1])) } }.getOrNull()
            val minimum = mapOf(Kinds.POI to 1, Kinds.LINE to 2, Kinds.AREA to 3, Kinds.TRACK to 2, Kinds.MISSION to 0)
            if (kind == null || points == null || points.size < minimum.getValue(kind)) {
                unreadable++
                return@forEachIndexed
            }
            if (kind == Kinds.MISSION) {
                val pace = Pace.entries.getOrElse(if (routes.hasNext()) routes.next().toInt() else 1) { Pace.NORMAL }
                val n = if (routes.hasNext()) routes.next() else 0L
                val ways =
                    buildList {
                        while (size < n && routes.hasNext()) {
                            val k = routes.next().toInt()
                            val at = if (routes.hasNext()) routes.next().toInt() else -1
                            add(ItineraryKind.entries.getOrNull(k) to at)
                        }
                    }
                val minutes = if (leaves.hasNext()) leaves.next() else 0L
                // the lines are put in when every element is read
                waiting +=
                    PasteElement(kind, name, emptyList()) to
                    PasteMission(
                        pace,
                        minutes.takeIf { it in MIN_LEAVE_MINUTES..MAX_LEAVE_MINUTES }?.times(MINUTE_MS),
                        emptyList(),
                    )
                pending += ways
                return@forEachIndexed
            }
            val element =
                if (kind == Kinds.POI) {
                    PasteElement(
                        kind,
                        name,
                        points,
                        symbol = symbols.getOrElse(style) { PointSymbols.POINT },
                        glyph = glyph,
                        rings = PointRings.read(rings.joinToString(" ")),
                        sector = sector,
                    )
                } else {
                    PasteElement(kind, name, points, colour = colours.getOrElse(style) { Colours.DEFAULT })
                }
            found[i] = element
            elements += element
        }
        waiting.forEachIndexed { n, (element, mission) ->
            // A place that is not a line of the text (unreadable, out of range, a point) is no itinerary.
            val lines = mutableListOf<Pair<ItineraryKind, PasteElement>>()
            for ((k, at) in pending[n]) {
                val line = found.getOrNull(at)?.takeIf { it.kind == Kinds.LINE } ?: continue
                if (k == null ||
                    lines.any { it.second === line } ||
                    (k == ItineraryKind.MAIN && lines.any { it.first == k })
                ) {
                    continue
                }
                lines += k to line
            }
            elements += element.copy(mission = mission.copy(itineraries = lines))
        }
        return Decoded(elements, unreadable)
    }

    private fun <T> Iterator<T>.nextOrFail(): T =
        if (hasNext()) next() else throw IllegalArgumentException("A text cut short")

    private fun zigzag(n: Int): Long = ((n shl 1) xor (n shr 31)).toLong() and 0xFFFFFFFFL

    private fun unzigzag(z: Long): Long = (z ushr 1) xor -(z and 1)

    private class Bytes {
        private val out = mutableListOf<Byte>()

        fun varint(value: Long) {
            var v = value
            while (true) {
                val low = (v and 0x7F).toInt()
                v = v ushr 7
                out += (if (v != 0L) low or 0x80 else low).toByte()
                if (v == 0L) return
            }
        }

        fun bytes(
            number: Int,
            bytes: ByteArray,
        ) {
            varint((number shl 3 or 2).toLong())
            varint(bytes.size.toLong())
            out += bytes.toList()
        }

        fun string(
            number: Int,
            text: String,
        ) = bytes(number, text.encodeToByteArray())

        /** Left out when every value is 0, like the script. */
        fun packed(
            number: Int,
            values: List<Long>,
            force: Boolean = false,
        ) {
            if (!force && values.all { it == 0L }) return
            val inner = Bytes()
            values.forEach(inner::varint)
            bytes(number, inner.toByteArray())
        }

        fun raw(other: Bytes) {
            out += other.out
        }

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private class Reader(
        private val b: ByteArray,
    ) {
        private var i = 0

        fun more(): Boolean = i < b.size

        fun varint(): Long {
            var n = 0L
            var shift = 0
            while (true) {
                require(i < b.size && shift < 64) { "A text cut short" }
                val byte = b[i++].toInt()
                n = n or ((byte and 0x7F).toLong() shl shift)
                if (byte and 0x80 == 0) return n
                shift += 7
            }
        }

        fun bytes(length: Int): ByteArray {
            require(length >= 0 && i + length <= b.size) { "A text cut short" }
            return b.copyOfRange(i, i + length).also { i += length }
        }

        fun skip(length: Int) {
            bytes(length)
        }
    }

    // ---------------------------------------------------------------- base32 and SHA-256

    fun base32(data: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                out.append(ALPHABET[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }

    /** The bytes of [symbols] (already normalised to the alphabet); the padding bits of the last symbol are dropped. */
    internal fun unbase32(symbols: String): ByteArray {
        val out = ByteArray(symbols.length * 5 / 8)
        var buffer = 0
        var bits = 0
        var n = 0
        for (c in symbols) {
            buffer = (buffer shl 5) or ALPHABET.indexOf(c).also { require(it >= 0) { "Not a base32 symbol: $c" } }
            bits += 5
            if (bits >= 8 && n < out.size) {
                out[n++] = (buffer shr (bits - 8)).toByte()
                bits -= 8
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        return out
    }

    // shortcut: SHA-256 by hand (FIPS 180-4) since common code has no digest; it is a checksum here, not security.
    fun sha256(message: ByteArray): ByteArray {
        val k =
            words(
                "428a2f98 71374491 b5c0fbcf e9b5dba5 3956c25b 59f111f1 923f82a4 ab1c5ed5 " +
                    "d807aa98 12835b01 243185be 550c7dc3 72be5d74 80deb1fe 9bdc06a7 c19bf174 " +
                    "e49b69c1 efbe4786 0fc19dc6 240ca1cc 2de92c6f 4a7484aa 5cb0a9dc 76f988da " +
                    "983e5152 a831c66d b00327c8 bf597fc7 c6e00bf3 d5a79147 06ca6351 14292967 " +
                    "27b70a85 2e1b2138 4d2c6dfc 53380d13 650a7354 766a0abb 81c2c92e 92722c85 " +
                    "a2bfe8a1 a81a664b c24b8b70 c76c51a3 d192e819 d6990624 f40e3585 106aa070 " +
                    "19a4c116 1e376c08 2748774c 34b0bcb5 391c0cb3 4ed8aa4a 5b9cca4f 682e6ff3 " +
                    "748f82ee 78a5636f 84c87814 8cc70208 90befffa a4506ceb bef9a3f7 c67178f2",
            )
        val h = words("6a09e667 bb67ae85 3c6ef372 a54ff53a 510e527f 9b05688c 1f83d9ab 5be0cd19")
        val padded = ByteArray(((message.size + 8) / 64 + 1) * 64)
        message.copyInto(padded)
        padded[message.size] = 0x80.toByte()
        val bitLength = message.size.toLong() * 8
        for (i in 0 until 8) padded[padded.size - 1 - i] = (bitLength ushr (8 * i)).toByte()
        val w = IntArray(64)
        for (block in padded.indices step 64) {
            for (t in 0 until 16) {
                w[t] = (0 until 4).fold(0) { acc, j -> (acc shl 8) or (padded[block + 4 * t + j].toInt() and 0xFF) }
            }
            for (t in 16 until 64) {
                val s0 = w[t - 15].rotateRight(7) xor w[t - 15].rotateRight(18) xor (w[t - 15] ushr 3)
                val s1 = w[t - 2].rotateRight(17) xor w[t - 2].rotateRight(19) xor (w[t - 2] ushr 10)
                w[t] = w[t - 16] + s0 + w[t - 7] + s1
            }
            var a = h[0]
            var b = h[1]
            var c = h[2]
            var d = h[3]
            var e = h[4]
            var f = h[5]
            var g = h[6]
            var hh = h[7]
            for (t in 0 until 64) {
                val t1 =
                    hh + (e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)) +
                        ((e and f) xor (e.inv() and g)) +
                        k[t] +
                        w[t]
                val t2 =
                    (a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)) +
                        ((a and b) xor (a and c) xor (b and c))
                hh = g
                g = f
                f = e
                e = d + t1
                d = c
                c = b
                b = a
                a = t1 + t2
            }
            h[0] += a
            h[1] += b
            h[2] += c
            h[3] += d
            h[4] += e
            h[5] += f
            h[6] += g
            h[7] += hh
        }
        return ByteArray(32) { (h[it / 4] ushr (24 - 8 * (it % 4))).toByte() }
    }

    private fun words(hex: String): IntArray = hex.split(' ').map { it.toLong(16).toInt() }.toIntArray()
}
