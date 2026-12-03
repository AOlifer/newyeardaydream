package io.github.aolifer.newyeardaydream.scene

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import io.github.aolifer.newyeardaydream.R
import io.github.aolifer.newyeardaydream.countdown.CountdownPhase
import io.github.aolifer.newyeardaydream.countdown.CountdownState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Отсчёт на экране: заголовок и плитки «дни / часы / минуты / секунды».
 * Пока до праздника больше суток — плитки четыре; в последние сутки плитка дней исчезает,
 * а остальные становятся крупнее.
 */
internal class CountdownPanel(context: Context) {

    private data class Tile(val number: String, val label: String, val accent: Int)

    private val resources = context.resources
    private val tileFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.withAlpha(Palette.SNOW, TILE_ALPHA) }
    private val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Palette.withAlpha(Palette.SNOW, BORDER_ALPHA)
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bandPaint = Paint().apply { color = Palette.withAlpha(Color.BLACK, BAND_ALPHA) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.display(context)
        textAlign = Paint.Align.CENTER
        color = Palette.TEXT
    }

    /** На старых Android шрифт загружается только обычным начертанием — жирность добавляет обводка. */
    private val extraStroke = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) 0f else STROKE_FOR_OLD_DEVICES
    private val rect = RectF()

    /** Подписи плиток не меняются внутри секунды, поэтому пересчитываем их раз в секунду. */
    private var cachedKey = -1L
    private var cachedTiles: List<Tile> = emptyList()

    fun draw(canvas: Canvas, state: CountdownState, t: Float) {
        if (state.phase == CountdownPhase.CELEBRATING) {
            drawCelebration(canvas, state)
        } else {
            drawCountdown(canvas, state, t)
        }
    }

    private fun drawCountdown(canvas: Canvas, state: CountdownState, t: Float) {
        if (state.totalSeconds != cachedKey) {
            cachedKey = state.totalSeconds
            cachedTiles = tilesOf(state)
        }
        val tiles = cachedTiles

        val tileWidth = if (tiles.size == TILES_WITH_DAYS) TILE_WIDTH_FOUR else TILE_WIDTH_THREE
        val digitSize = if (tiles.size == TILES_WITH_DAYS) DIGIT_SIZE_FOUR else DIGIT_SIZE_THREE
        val rowWidth = tiles.size * tileWidth + (tiles.size - 1) * TILE_GAP
        val rowLeft = (Stage.DESIGN_WIDTH - rowWidth) / 2f

        // В последние секунды плитка секунд начинает пульсировать.
        val tense = state.totalSeconds in 1..TENSE_SECONDS

        prepareText(TITLE_SIZE, Palette.withAlpha(Palette.SNOW, TITLE_ALPHA), TITLE_SHADOW, TITLE_STROKE)
        canvas.drawText(resources.getString(R.string.title_waiting, state.year), Stage.DESIGN_WIDTH / 2f, TITLE_BASELINE, text)

        tiles.forEachIndexed { i, tile ->
            val isLast = i == tiles.lastIndex
            val pulse = if (tense && isLast) 0.5f - 0.5f * cos(t * TAU) else 0f
            val tileCenterX = rowLeft + i * (tileWidth + TILE_GAP) + tileWidth / 2f
            val tileCenterY = TILE_TOP + TILE_HEIGHT / 2f + sin(t * FLOAT_SPEED + i * FLOAT_PHASE_STEP) * FLOAT_RANGE

            canvas.save()
            canvas.translate(tileCenterX, tileCenterY)
            if (pulse > 0f) {
                val scale = 1f + pulse * TENSE_SCALE
                canvas.scale(scale, scale)
            }

            rect.set(-tileWidth / 2f, -TILE_HEIGHT / 2f, tileWidth / 2f, TILE_HEIGHT / 2f)
            tileFill.alpha = TILE_ALPHA + (TENSE_TILE_ALPHA_BOOST * pulse).toInt()
            canvas.drawRoundRect(rect, TILE_RADIUS, TILE_RADIUS, tileFill)
            canvas.drawRoundRect(rect, TILE_RADIUS, TILE_RADIUS, tileBorder)

            rect.set(-tileWidth / 2f + STRIPE_INSET, STRIPE_TOP, tileWidth / 2f - STRIPE_INSET, STRIPE_BOTTOM)
            accentPaint.color = Palette.withAlpha(tile.accent, STRIPE_ALPHA)
            canvas.drawRoundRect(rect, STRIPE_RADIUS, STRIPE_RADIUS, accentPaint)

            prepareText(digitSize, Palette.TEXT, DIGIT_SHADOW, DIGIT_STROKE)
            canvas.drawText(tile.number, 0f, DIGIT_BASELINE, text)

            prepareText(LABEL_SIZE, tile.accent, LABEL_SHADOW, LABEL_STROKE)
            canvas.drawText(tile.label, 0f, LABEL_BASELINE, text)
            canvas.restore()
        }
    }

    private fun drawCelebration(canvas: Canvas, state: CountdownState) {
        // Тёмная подложка: за поздравлением всё время салют, и тексту нужен спокойный фон.
        rect.set(BAND_LEFT, BAND_TOP, Stage.DESIGN_WIDTH - BAND_LEFT, BAND_BOTTOM)
        canvas.drawRoundRect(rect, BAND_RADIUS, BAND_RADIUS, bandPaint)

        prepareText(CELEBRATION_TITLE_SIZE, Palette.STAR, CELEBRATION_TITLE_SHADOW, CELEBRATION_TITLE_STROKE)
        canvas.drawText(resources.getString(R.string.title_celebrating), Stage.DESIGN_WIDTH / 2f, CELEBRATION_TITLE_BASELINE, text)

        prepareText(CELEBRATION_SUBTITLE_SIZE, Palette.TEXT, CELEBRATION_SUBTITLE_SHADOW, CELEBRATION_SUBTITLE_STROKE)
        canvas.drawText(
            resources.getString(R.string.subtitle_celebrating, state.year),
            Stage.DESIGN_WIDTH / 2f, CELEBRATION_SUBTITLE_BASELINE, text,
        )
    }

    private fun tilesOf(state: CountdownState): List<Tile> = buildList {
        if (state.days > 0) add(tile(state.days, R.plurals.unit_days, DAYS_ACCENT, padded = false))
        add(tile(state.hours, R.plurals.unit_hours, HOURS_ACCENT, padded = true))
        add(tile(state.minutes, R.plurals.unit_minutes, MINUTES_ACCENT, padded = true))
        add(tile(state.seconds, R.plurals.unit_seconds, SECONDS_ACCENT, padded = true))
    }

    /** Число и его подпись в правильной форме: «1 день», «2 дня», «5 дней». */
    private fun tile(value: Int, pluralRes: Int, accentIndex: Int, padded: Boolean) = Tile(
        number = if (padded) value.toString().padStart(2, '0') else value.toString(),
        label = resources.getQuantityString(pluralRes, value, value),
        accent = Palette.TILE_ACCENTS[accentIndex],
    )

    /** Задаёт размер, цвет, тень и (если нужно) утолщающую обводку для следующей надписи. */
    private fun prepareText(size: Float, color: Int, shadowRadius: Float, strokeShare: Float) {
        text.textSize = size
        text.color = color
        text.style = if (extraStroke > 0f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
        text.strokeWidth = size * extraStroke * strokeShare
        text.setShadowLayer(shadowRadius, 0f, size * SHADOW_DROP, SHADOW_COLOR)
    }

    private companion object {
        const val TILES_WITH_DAYS = 4
        const val DAYS_ACCENT = 0
        const val HOURS_ACCENT = 1
        const val MINUTES_ACCENT = 2
        const val SECONDS_ACCENT = 3

        const val TILE_TOP = 200f
        const val TILE_HEIGHT = 236f
        const val TILE_WIDTH_FOUR = 340f
        const val TILE_WIDTH_THREE = 400f
        const val TILE_GAP = 36f
        const val TILE_RADIUS = 28f
        const val TILE_ALPHA = 46
        const val TENSE_TILE_ALPHA_BOOST = 90
        const val BORDER_ALPHA = 120

        const val DIGIT_SIZE_FOUR = 128f
        const val DIGIT_SIZE_THREE = 140f
        const val DIGIT_BASELINE = 20f
        const val LABEL_SIZE = 38f
        const val LABEL_BASELINE = 76f

        const val STRIPE_INSET = 70f
        const val STRIPE_TOP = 92f
        const val STRIPE_BOTTOM = 98f
        const val STRIPE_RADIUS = 3f
        const val STRIPE_ALPHA = 225

        // Плитки чуть «плавают», а в последние секунды плитка секунд пульсирует раз в секунду.
        const val FLOAT_SPEED = 1.1f
        const val FLOAT_PHASE_STEP = 0.9f
        const val FLOAT_RANGE = 3f
        const val TENSE_SECONDS = 10L
        const val TENSE_SCALE = 0.09f

        const val TITLE_SIZE = 62f
        const val TITLE_BASELINE = 140f
        const val TITLE_ALPHA = 245
        const val TITLE_SHADOW = 18f
        const val TITLE_STROKE = 0.03f
        const val DIGIT_SHADOW = 16f
        const val DIGIT_STROKE = 0.04f
        const val LABEL_SHADOW = 8f
        const val LABEL_STROKE = 0.02f
        const val SHADOW_DROP = 0.06f
        const val SHADOW_COLOR = 0x66000000
        const val STROKE_FOR_OLD_DEVICES = 0.05f

        const val BAND_LEFT = 300f
        const val BAND_TOP = 170f
        const val BAND_BOTTOM = 480f
        const val BAND_RADIUS = 40f
        const val BAND_ALPHA = 76

        const val CELEBRATION_TITLE_SIZE = 124f
        const val CELEBRATION_TITLE_BASELINE = 338f
        const val CELEBRATION_TITLE_SHADOW = 26f
        const val CELEBRATION_TITLE_STROKE = 0.035f
        const val CELEBRATION_SUBTITLE_SIZE = 60f
        const val CELEBRATION_SUBTITLE_BASELINE = 440f
        const val CELEBRATION_SUBTITLE_SHADOW = 18f
        const val CELEBRATION_SUBTITLE_STROKE = 0.03f
    }
}
