package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Ночное небо: плавный градиент, мерцающие звёзды, изредка падающая звезда и луна. */
internal class Sky {

    private class ShootingStar(val x: Float, val y: Float, val dx: Float, val dy: Float, var age: Float = 0f)

    private val fill = Paint()
    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.SNOW
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val streak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.5f
    }
    private val streakHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW }
    private val moonFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.MOON }
    private val crater = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.MOON_CRATER
        alpha = CRATER_ALPHA
    }
    private val moonGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, MOON_GLOW_RADIUS,
            Palette.withAlpha(Palette.MOON, MOON_GLOW_ALPHA), Palette.withAlpha(Palette.MOON, 0),
            Shader.TileMode.CLAMP,
        )
    }

    /**
     * Звёзды пачками по пять чисел: x, y, диаметр, фаза мерцания, скорость мерцания.
     * Диаметр берётся из [STAR_DIAMETERS], чтобы звёзды можно было рисовать группами.
     */
    private var stars = FloatArray(0)

    /** Яркость каждой звезды на текущем кадре: уровень от 0 до [STAR_LEVELS] - 1. */
    private var starLevels = IntArray(0)

    /** Буфер точек одной группы звёзд: x, y. Заполняется заново на каждом кадре. */
    private val starPoints = FloatArray(MAX_STARS * NUMBERS_PER_POINT)
    private var viewWidth = 0f
    private var viewHeight = 0f
    private var left = 0f
    private var top = 0f
    private var right = Stage.DESIGN_WIDTH

    private val random = Random(SHOOTING_STAR_SEED)
    private var nextShootingStarAt = FIRST_SHOOTING_STAR_AT
    private var shootingStar: ShootingStar? = null

    fun resize(width: Float, height: Float, stage: Stage) {
        viewWidth = width
        viewHeight = height
        left = stage.left
        top = stage.top
        right = stage.right

        fill.shader = LinearGradient(
            0f, 0f, 0f, height,
            SKY_COLORS, SKY_STOPS,
            Shader.TileMode.CLAMP,
        )

        // Звёзды занимают всё небо над холмами. Позиции всегда берутся с одним и тем же зерном,
        // чтобы при смене размера окна картинка не «перекатывалась».
        val starBottom = Stage.HILL_LINE - STAR_BOTTOM_MARGIN
        val count = ((right - left) * (starBottom - top) / STAR_AREA).toInt().coerceIn(MIN_STARS, MAX_STARS)
        val rnd = Random(STAR_SEED)
        stars = FloatArray(count * NUMBERS_PER_STAR)
        starLevels = IntArray(count)
        var i = 0
        repeat(count) {
            stars[i] = left + rnd.nextFloat() * (right - left)
            stars[i + 1] = top + rnd.nextFloat() * (starBottom - top)
            val sizeRoll = rnd.nextFloat()
            stars[i + 2] = when {
                sizeRoll < BIG_STAR_SHARE -> STAR_DIAMETERS[2]
                sizeRoll < MEDIUM_STAR_LIMIT -> STAR_DIAMETERS[1]
                else -> STAR_DIAMETERS[0]
            }
            stars[i + 3] = rnd.nextFloat() * TAU
            stars[i + 4] = 0.8f + rnd.nextFloat() * 2.4f
            i += NUMBERS_PER_STAR
        }
    }

    /** Небо рисуется в экранных координатах, до масштабирования сцены, — и заполняет весь экран. */
    fun drawBackground(canvas: Canvas) {
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, fill)
    }

    /** Звёзды и падающая звезда. Рисуются в координатах сцены. */
    fun drawStars(canvas: Canvas, t: Float, dt: Float) {
        // Звёзды рисуются группами «размер × яркость» одним вызовом drawPoints на группу:
        // две сотни отдельных команд заметно нагружали слабые телевизоры.
        var count = 0
        var i = 0
        while (i < stars.size) {
            val twinkle = 0.5f + 0.5f * sin(t * stars[i + 4] + stars[i + 3])
            val alpha = MIN_STAR_ALPHA + (OPAQUE - MIN_STAR_ALPHA) * twinkle
            starLevels[count] = (alpha * STAR_LEVELS / (OPAQUE + 1)).toInt()
            count++
            i += NUMBERS_PER_STAR
        }

        for (diameter in STAR_DIAMETERS) {
            for (level in 0 until STAR_LEVELS) {
                var size = 0
                for (starIndex in 0 until count) {
                    if (stars[starIndex * NUMBERS_PER_STAR + 2] != diameter || starLevels[starIndex] != level) continue
                    starPoints[size * NUMBERS_PER_POINT] = stars[starIndex * NUMBERS_PER_STAR]
                    starPoints[size * NUMBERS_PER_POINT + 1] = stars[starIndex * NUMBERS_PER_STAR + 1]
                    size++
                }
                if (size == 0) continue

                star.strokeWidth = diameter
                star.alpha = ((level + 0.5f) * (OPAQUE + 1) / STAR_LEVELS).toInt()
                canvas.drawPoints(starPoints, 0, size * NUMBERS_PER_POINT, star)
            }
        }
        drawShootingStar(canvas, t, dt)
    }

    fun drawMoon(canvas: Canvas) {
        canvas.save()
        canvas.translate(MOON_X, MOON_Y)
        canvas.drawCircle(0f, 0f, MOON_GLOW_RADIUS, moonGlow)
        canvas.drawCircle(0f, 0f, MOON_RADIUS, moonFill)
        canvas.drawCircle(-18f, -14f, 11f, crater)
        canvas.drawCircle(16f, 10f, 15f, crater)
        canvas.drawCircle(-6f, 30f, 7f, crater)
        canvas.restore()
    }

    private fun drawShootingStar(canvas: Canvas, t: Float, dt: Float) {
        var current = shootingStar
        if (current == null) {
            if (t < nextShootingStarAt) return
            current = newShootingStar()
            shootingStar = current
        }

        current.age += dt
        if (current.age >= SHOOTING_STAR_LIFE) {
            shootingStar = null
            nextShootingStarAt = t + SHOOTING_STAR_PAUSE_MIN +
                random.nextFloat() * (SHOOTING_STAR_PAUSE_MAX - SHOOTING_STAR_PAUSE_MIN)
            return
        }

        val progress = current.age / SHOOTING_STAR_LIFE
        val fade = sin(progress * PI).toFloat()
        val headX = current.x + current.dx * progress
        val headY = current.y + current.dy * progress
        val travel = hypot(current.dx, current.dy)
        val tailX = headX - current.dx / travel * SHOOTING_STAR_TAIL
        val tailY = headY - current.dy / travel * SHOOTING_STAR_TAIL

        val headAlpha = (SHOOTING_STAR_ALPHA * fade).toInt()
        streak.shader = LinearGradient(
            headX, headY, tailX, tailY,
            Palette.withAlpha(Palette.SNOW, headAlpha), Palette.withAlpha(Palette.SNOW, 0),
            Shader.TileMode.CLAMP,
        )
        canvas.drawLine(headX, headY, tailX, tailY, streak)
        streakHead.alpha = headAlpha
        canvas.drawCircle(headX, headY, SHOOTING_STAR_HEAD_RADIUS, streakHead)
    }

    /** Новая падающая звезда: летит по диагонали вниз и гарантированно остаётся в пределах неба. */
    private fun newShootingStar(): ShootingStar {
        val travelsRight = random.nextBoolean()
        val startX = if (travelsRight) {
            left + 40f + random.nextFloat() * (right - left - SHOOTING_STAR_TRAVEL)
        } else {
            left + SHOOTING_STAR_TRAVEL + 40f + random.nextFloat() * (right - left - SHOOTING_STAR_TRAVEL)
        }
        val startY = top + 70f + random.nextFloat() * (SHOOTING_STAR_MAX_START_Y - 70f)
        val direction = if (travelsRight) 1f else -1f
        return ShootingStar(
            x = startX,
            y = startY,
            dx = direction * cos(SHOOTING_STAR_ANGLE) * SHOOTING_STAR_TRAVEL,
            dy = sin(SHOOTING_STAR_ANGLE) * SHOOTING_STAR_TRAVEL,
        )
    }

    private companion object {
        val SKY_COLORS = intArrayOf(Palette.SKY_TOP, Palette.SKY_MIDDLE, Palette.SKY_HORIZON, Palette.SKY_HORIZON)
        val SKY_STOPS = floatArrayOf(0f, 0.38f, 0.56f, 1f)

        const val STAR_SEED = 42
        const val NUMBERS_PER_STAR = 5
        const val NUMBERS_PER_POINT = 2
        const val STAR_AREA = 5600f
        const val MIN_STARS = 40
        const val MAX_STARS = 400

        /** Три размера звёзд и ступени яркости: 3 × 8 = не больше 24 команд отрисовки. */
        val STAR_DIAMETERS = floatArrayOf(2.6f, 4.0f, 6.0f)
        const val BIG_STAR_SHARE = 0.12f
        const val MEDIUM_STAR_LIMIT = 0.50f
        const val STAR_LEVELS = 8
        const val OPAQUE = 255

        const val MIN_STAR_ALPHA = 95
        const val STAR_BOTTOM_MARGIN = 60f

        const val MOON_X = 1665f
        const val MOON_Y = 118f
        const val MOON_RADIUS = 66f
        const val MOON_GLOW_RADIUS = 210f
        const val MOON_GLOW_ALPHA = 110
        const val CRATER_ALPHA = 90

        const val SHOOTING_STAR_SEED = 43
        const val FIRST_SHOOTING_STAR_AT = 5f
        const val SHOOTING_STAR_LIFE = 1.0f
        const val SHOOTING_STAR_PAUSE_MIN = 14f
        const val SHOOTING_STAR_PAUSE_MAX = 30f
        const val SHOOTING_STAR_TRAVEL = 560f
        const val SHOOTING_STAR_ANGLE = 0.42f
        const val SHOOTING_STAR_MAX_START_Y = 300f
        const val SHOOTING_STAR_TAIL = 260f
        const val SHOOTING_STAR_HEAD_RADIUS = 3.2f
        const val SHOOTING_STAR_ALPHA = 235
    }
}
