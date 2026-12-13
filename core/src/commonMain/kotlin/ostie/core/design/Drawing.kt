package ostie.core.design

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** One step of a path of a drawing, on the grid of 24: `M` and `L` end at [x], [y]; `C` has two controls; `Z` closes. */
data class Step(
    val verb: String,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val x1: Double = 0.0,
    val y1: Double = 0.0,
    val x2: Double = 0.0,
    val y2: Double = 0.0,
)

/** One `path` of a drawing: stroked with [width] (round caps and joins), filled, or both. */
data class DrawingPath(
    val steps: List<Step>,
    val fill: Boolean,
    val stroke: Boolean,
    val width: Double,
)

/**
 * Reads the SVG files of `drawings/` (U5) for a phone that cannot draw them by itself (iOS). Only what those files may
 * hold (`DrawingsTest`): `path` elements, with their fill, stroke and width; anything else is refused. Arcs and short
 * forms become lines and cubics, so that the phone needs no SVG arithmetic.
 */
object Drawing {
    const val GRID = 24.0

    private val attribute = Regex("""([a-zA-Z-]+)="([^"]*)"""")
    private val token = Regex("""[A-Za-z]|[+-]?(?:\d*\.\d+|\d+\.?)(?:[eE][+-]?\d+)?""")

    fun parse(svg: String): List<DrawingPath> {
        val text = svg.replace(Regex("""(?s)<!--.*?-->"""), "")

        fun attributes(element: String) =
            attribute.findAll(element).associate { it.groupValues[1] to it.groupValues[2] }
        val root = attributes(Regex("""<svg[^>]*>""").find(text)!!.value)
        return Regex("""<([a-zA-Z]+)[^>]*>""")
            .findAll(text)
            .filter { it.groupValues[1] != "svg" }
            .map { element ->
                require(element.groupValues[1] == "path") { "only paths: ${element.value}" }
                val own = attributes(element.value)

                fun value(name: String) = own[name] ?: root[name]
                DrawingPath(
                    steps = steps(own.getValue("d")),
                    fill = value("fill") != "none",
                    stroke = value("stroke") != "none",
                    width = value("stroke-width")!!.toDouble(),
                )
            }.toList()
    }

    fun steps(d: String): List<Step> {
        val tokens = token.findAll(d).map { it.value }.toList()
        val out = mutableListOf<Step>()
        var i = 0
        var command = ' '
        var x = 0.0
        var y = 0.0
        var startX = 0.0
        var startY = 0.0
        // The second control of the last cubic, mirrored by `S`.
        var lastX: Double? = null
        var lastY = 0.0

        fun next(): Double = tokens[i++].toDouble()
        while (i < tokens.size) {
            if (tokens[i][0].isLetter()) command = tokens[i++][0]
            val relative = command.isLowerCase()

            fun nextX() = next() + if (relative) x else 0.0

            fun nextY() = next() + if (relative) y else 0.0
            var control: Pair<Double, Double>? = null
            when (command.uppercaseChar()) {
                'M' -> {
                    x = nextX()
                    y = nextY()
                    startX = x
                    startY = y
                    out += Step("M", x, y)
                    // More pairs after a move are lines.
                    command = if (relative) 'l' else 'L'
                }
                'L' -> {
                    x = nextX()
                    y = nextY()
                    out += Step("L", x, y)
                }
                'H' -> {
                    x = nextX()
                    out += Step("L", x, y)
                }
                'V' -> {
                    y = nextY()
                    out += Step("L", x, y)
                }
                'C', 'S' -> {
                    val smooth = command.uppercaseChar() == 'S'
                    val x1 = if (smooth) lastX?.let { 2 * x - it } ?: x else nextX()
                    val y1 = if (smooth) lastX?.let { 2 * y - lastY } ?: y else nextY()
                    val x2 = nextX()
                    val y2 = nextY()
                    val endX = nextX()
                    val endY = nextY()
                    out += Step("C", endX, endY, x1, y1, x2, y2)
                    x = endX
                    y = endY
                    control = x2 to y2
                }
                'A' -> {
                    val rx = next()
                    val ry = next()
                    val rotation = next()
                    val large = next() != 0.0
                    val sweep = next() != 0.0
                    val endX = nextX()
                    val endY = nextY()
                    out += arc(x, y, rx, ry, rotation, large, sweep, endX, endY)
                    x = endX
                    y = endY
                }
                'Z' -> {
                    x = startX
                    y = startY
                    out += Step("Z")
                }
                else -> error("path command $command in $d")
            }
            lastX = control?.first
            lastY = control?.second ?: 0.0
        }
        return out
    }

    /** An elliptical arc as cubics of a quarter turn at most (SVG 1.1, appendix F.6). */
    private fun arc(
        x0: Double,
        y0: Double,
        radiusX: Double,
        radiusY: Double,
        degrees: Double,
        large: Boolean,
        sweep: Boolean,
        x: Double,
        y: Double,
    ): List<Step> {
        var rx = abs(radiusX)
        var ry = abs(radiusY)
        if (rx == 0.0 || ry == 0.0 || (x0 == x && y0 == y)) return listOf(Step("L", x, y))
        val phi = degrees * PI / 180
        val c = cos(phi)
        val s = sin(phi)
        val dx = (x0 - x) / 2
        val dy = (y0 - y) / 2
        val px = c * dx + s * dy
        val py = -s * dx + c * dy
        // Radii too small to join the two ends are scaled up.
        val scale = sqrt((px * px) / (rx * rx) + (py * py) / (ry * ry))
        if (scale > 1) {
            rx *= scale
            ry *= scale
        }
        val over = rx * rx * py * py + ry * ry * px * px
        val root = sqrt(((rx * rx * ry * ry - over) / over).coerceAtLeast(0.0)) * if (large == sweep) -1 else 1
        val cxp = root * rx * py / ry
        val cyp = -root * ry * px / rx
        val cx = c * cxp - s * cyp + (x0 + x) / 2
        val cy = s * cxp + c * cyp + (y0 + y) / 2
        val start = atan2((py - cyp) / ry, (px - cxp) / rx)
        var turn = atan2((-py - cyp) / ry, (-px - cxp) / rx) - start
        if (!sweep && turn > 0) turn -= 2 * PI
        if (sweep && turn < 0) turn += 2 * PI
        val parts = ceil(abs(turn) / (PI / 2) - 1e-9).toInt().coerceAtLeast(1)
        val each = turn / parts
        val k = 4.0 / 3 * tan(each / 4)

        fun at(
            u: Double,
            v: Double,
        ) = (cx + rx * u * c - ry * v * s) to (cy + rx * u * s + ry * v * c)
        return (0 until parts).map { n ->
            val a = start + n * each
            val b = a + each
            val one = at(cos(a) - k * sin(a), sin(a) + k * cos(a))
            val two = at(cos(b) + k * sin(b), sin(b) - k * cos(b))
            val end = if (n == parts - 1) x to y else at(cos(b), sin(b))
            Step("C", end.first, end.second, one.first, one.second, two.first, two.second)
        }
    }
}
