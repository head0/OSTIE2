package ostie.app

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import ostie.core.PointSymbols
import ostie.core.design.MapColours
import ostie.core.design.Size
import ostie.core.map.MapNight

/**
 * Draws the symbol of a point (F-03, D-14): a plain dot, a symbol of the app, a NATO unit frame
 * (APP-6 shapes and colours) or the user's own emoji or letters. Nothing to download: the symbols
 * of the app are the drawings of `drawings/symbols/`, made into drawables at build time (U5).
 */
object SymbolIcons {
    private const val SIZE_DP = Size.SYMBOL

    /** The app's resources, set by MainActivity before anything is drawn. */
    lateinit var resources: Resources

    /** The drawing of each symbol of the app, one colour, told by its shape (U5). */
    private val drawings =
        mapOf(
            "danger" to R.drawable.sym_danger,
            "rally" to R.drawable.sym_rally,
            "resource" to R.drawable.sym_resource,
            "vehicle" to R.drawable.sym_vehicle,
            "person" to R.drawable.sym_person,
            "water" to R.drawable.sym_water,
            "medical" to R.drawable.sym_medical,
            "observation" to R.drawable.sym_observation,
            "high-seat" to R.drawable.sym_high_seat,
            "hide" to R.drawable.sym_hide,
            "game-seen" to R.drawable.sym_game_seen,
            "shot" to R.drawable.sym_shot,
            "blood" to R.drawable.sym_blood,
            "found" to R.drawable.sym_found,
            "base" to R.drawable.sym_base,
            "camp" to R.drawable.sym_camp,
        )

    /** The ids that have a drawing: a test checks that every symbol of the core has one. */
    val drawn: Set<String> get() = drawings.keys

    fun bitmap(
        symbol: String,
        glyph: String?,
        density: Float,
    ): Bitmap {
        val size = SIZE_DP * density
        val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val parts = symbol.split('.')
        val drawing = drawings[symbol]
        if (drawing != null) return drawn(bitmap, size, drawing, density)
        when {
            parts.size == 3 && parts[0] == "nato" -> unit(canvas, size, parts[1], parts[2], density)
            symbol != PointSymbols.CUSTOM || glyph.isNullOrBlank() -> dot(canvas, size, density)
            else -> badge(canvas, size, glyph, density)
        }
        return tinted(bitmap)
    }

    /** A colour of the symbol in the theme's colours, the map's own (`MapNight.overlay`). */
    private fun ink(argb: Long): Int {
        val hex = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0')
        return android.graphics.Color.parseColor(MapNight.overlay(hex, Look.theme.map))
    }

    /** A symbol of the app: its drawing in one dark colour on the light disc, both through `MapNight.overlay` (rule 3). */
    private fun drawn(
        bitmap: Bitmap,
        size: Float,
        drawing: Int,
        density: Float,
    ): Bitmap {
        val canvas = Canvas(bitmap)
        val radius = size / 2 - 2 * density
        canvas.drawCircle(size / 2, size / 2, radius, fill(ink(MapColours.SYMBOL_GROUND)))
        canvas.drawCircle(size / 2, size / 2, radius, stroke(ink(MapColours.LETTERS), 1.5f * density))
        val inset = (size * 0.22f).toInt()
        resources.getDrawable(drawing, null).mutate().apply {
            setBounds(inset, inset, size.toInt() - inset, size.toInt() - inset)
            colorFilter = PorterDuffColorFilter(ink(MapColours.LETTERS), PorterDuff.Mode.SRC_IN)
            draw(canvas)
        }
        return bitmap
    }

    /** The symbol in the colours of the theme (D-77): a little dimmer at night, in one red in red night. */
    private fun tinted(bitmap: Bitmap): Bitmap =
        when (Look.theme) {
            Theme.DAY -> bitmap
            Theme.NIGHT ->
                bitmap.also {
                    Canvas(
                        it,
                    ).drawColor(MapColours.SYMBOL_NIGHT_SHADE.toInt(), PorterDuff.Mode.SRC_ATOP)
                }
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
        canvas.drawCircle(size / 2, size / 2, MapColours.DOT_RADIUS * density, fill(MapColours.PLAIN_POINT.toInt()))
        canvas.drawCircle(
            size / 2,
            size / 2,
            MapColours.DOT_RADIUS * density,
            stroke(
                MapColours.SYMBOL_GROUND.toInt(),
                2 * density,
            ),
        )
    }

    /** An emoji or a few letters on a white disc. */
    private fun badge(
        canvas: Canvas,
        size: Float,
        text: String,
        density: Float,
    ) {
        val radius = size / 2 - 2 * density
        canvas.drawCircle(size / 2, size / 2, radius, fill(MapColours.SYMBOL_GROUND.toInt()))
        canvas.drawCircle(size / 2, size / 2, radius, stroke(MapColours.LETTERS.toInt(), 1.5f * density))
        val paint = fill(MapColours.LETTERS.toInt())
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
        val line = stroke(MapColours.NATO_LINE.toInt(), 2 * density)
        val box = RectF()
        frame.computeBounds(box, true)
        canvas.drawPath(frame, fill((MapColours.NATO_FILLS[affiliation] ?: MapColours.SYMBOL_GROUND).toInt()))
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
