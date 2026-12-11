package ostie.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import ostie.core.PointSymbols

/**
 * Draws the symbol of a point (F-03, D-14): a plain dot, an everyday symbol, a NATO unit frame
 * (APP-6 shapes and colours) or the user's own emoji or letters. Drawn by the app itself: no
 * image file, nothing to download.
 */
object SymbolIcons {
    private const val SIZE_DP = 36

    private val emoji =
        mapOf(
            "danger" to "\u26A0\uFE0F",
            "rally" to "\uD83D\uDEA9",
            "resource" to "\uD83D\uDCE6",
            "vehicle" to "\uD83D\uDE97",
            "person" to "\uD83D\uDEB6",
            "water" to "\uD83D\uDCA7",
            "medical" to "\uD83C\uDFE5",
            "observation" to "\uD83D\uDC41\uFE0F",
        )

    // APP-6 fill colours of the four affiliations.
    private val fills =
        mapOf(
            "friend" to Color.rgb(128, 224, 255),
            "hostile" to Color.rgb(255, 128, 128),
            "neutral" to Color.rgb(170, 255, 170),
            "unknown" to Color.rgb(255, 255, 128),
        )

    /** The name of the image on the map: one per symbol, one per custom glyph. */
    fun imageName(
        symbol: String?,
        glyph: String?,
    ): String =
        when {
            symbol == PointSymbols.CUSTOM && !glyph.isNullOrBlank() -> "custom:$glyph"
            symbol != null && PointSymbols.find(symbol) != null -> symbol
            else -> PointSymbols.POINT
        }

    fun bitmap(
        symbol: String,
        glyph: String?,
        density: Float,
    ): Bitmap {
        val size = SIZE_DP * density
        val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val parts = symbol.split('.')
        val text = if (symbol == PointSymbols.CUSTOM) glyph else emoji[symbol]
        when {
            parts.size == 3 && parts[0] == "nato" -> unit(canvas, size, parts[1], parts[2], density)
            text.isNullOrBlank() -> dot(canvas, size, density)
            else -> badge(canvas, size, text, density)
        }
        return tinted(bitmap)
    }

    /** The symbol in the colours of the theme (D-77): a little dimmer at night, in one red in red night. */
    private fun tinted(bitmap: Bitmap): Bitmap =
        when (Look.theme) {
            Theme.DAY -> bitmap
            Theme.NIGHT -> bitmap.also { Canvas(it).drawColor(Color.argb(60, 0, 0, 0), PorterDuff.Mode.SRC_ATOP) }
            Theme.RED_NIGHT ->
                Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
                    val red =
                        ColorMatrix(
                            floatArrayOf(
                                0.3f,
                                0.59f,
                                0.11f,
                                0f,
                                40f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                0f,
                                1f,
                                0f,
                            ),
                        )
                    Canvas(it).drawBitmap(bitmap, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(red) })
                }
        }

    private fun stroke(
        color: Int,
        width: Float,
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = width
    }

    private fun fill(color: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }

    /** The red dot points have always had. */
    private fun dot(
        canvas: Canvas,
        size: Float,
        density: Float,
    ) {
        canvas.drawCircle(size / 2, size / 2, 7 * density, fill(Color.rgb(229, 72, 77)))
        canvas.drawCircle(size / 2, size / 2, 7 * density, stroke(Color.WHITE, 2 * density))
    }

    /** An emoji or a few letters on a white disc. */
    private fun badge(
        canvas: Canvas,
        size: Float,
        text: String,
        density: Float,
    ) {
        val radius = size / 2 - 2 * density
        canvas.drawCircle(size / 2, size / 2, radius, fill(Color.WHITE))
        canvas.drawCircle(size / 2, size / 2, radius, stroke(Color.rgb(34, 34, 34), 1.5f * density))
        val paint = fill(Color.rgb(34, 34, 34))
        paint.textAlign = Paint.Align.CENTER
        paint.isFakeBoldText = true
        paint.textSize = size * 0.55f
        // Several letters: shrink until they fit in the disc.
        val width = paint.measureText(text)
        if (width > radius * 1.6f) paint.textSize *= radius * 1.6f / width
        canvas.drawText(text, size / 2, size / 2 - (paint.ascent() + paint.descent()) / 2, paint)
    }

    /** A NATO ground unit: the frame says who (shape and colour), the drawing inside says what. */
    private fun unit(
        canvas: Canvas,
        size: Float,
        affiliation: String,
        function: String,
        density: Float,
    ) {
        val edge = 2 * density
        val centre = size / 2
        val frame = Path()
        when (affiliation) {
            "friend" -> {
                frame.addRect(edge, size * 0.2f, size - edge, size * 0.8f, Path.Direction.CW)
            }

            "hostile" -> {
                frame.moveTo(centre, edge)
                frame.lineTo(size - edge, centre)
                frame.lineTo(centre, size - edge)
                frame.lineTo(edge, centre)
                frame.close()
            }

            "neutral" -> {
                frame.addRect(size * 0.14f, size * 0.14f, size * 0.86f, size * 0.86f, Path.Direction.CW)
            }

            else -> {
                // The quatrefoil: four lobes around the centre.
                val reach = size * 0.21f
                for ((dx, dy) in listOf(0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f)) {
                    val lobe = Path()
                    lobe.addCircle(centre + dx * reach, centre + dy * reach, size * 0.25f, Path.Direction.CW)
                    frame.op(lobe, Path.Op.UNION)
                }
            }
        }
        val line = stroke(Color.BLACK, 2 * density)
        val box = RectF()
        frame.computeBounds(box, true)
        canvas.drawPath(frame, fill(fills[affiliation] ?: Color.WHITE))
        canvas.save()
        canvas.clipPath(frame)
        when (function) {
            "infantry" -> {
                canvas.drawLine(box.left, box.top, box.right, box.bottom, line)
                canvas.drawLine(box.left, box.bottom, box.right, box.top, line)
            }

            "armour" -> {
                val oval = RectF(centre - size * 0.2f, centre - size * 0.1f, centre + size * 0.2f, centre + size * 0.1f)
                canvas.drawOval(oval, line)
            }

            "medical" -> {
                canvas.drawLine(box.left, centre, box.right, centre, line)
                canvas.drawLine(centre, box.top, centre, box.bottom, line)
            }
        }
        canvas.restore()
        canvas.drawPath(frame, line)
    }
}
