package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Салют: ракеты взлетают с земли и разлетаются цветными искрами.
 *
 * Искры складываются по яркости, поэтому в местах наложения светятся сильнее — так салют
 * выглядит настоящим без дорогих размытий, которые тянут слабые телевизоры.
 *
 * Вспышки рвутся по бокам от центра экрана: там, где их не закроет текст — плитки отсчёта
 * или поздравление.
 */
internal class Fireworks(seed: Int = DEFAULT_SEED) {

    /** Пауза между автоматическими запусками (в секундах). null — салют только по запросу. */
    var autoLaunch: ClosedFloatingPointRange<Float>? = null

    private class Rocket(
        val startX: Float,
        val startY: Float,
        val targetX: Float,
        val targetY: Float,
        val color: Int,
        var age: Float = 0f,
    )

    private class Spark(
        var x: Float,
        var y: Float,
        var velocityX: Float,
        var velocityY: Float,
        val life: Float,
        val color: Int,
        val twinklePhase: Float,
        var age: Float = 0f,
    )

    /** Короткая яркая вспышка в момент разрыва. */
    private class Flash(val x: Float, val y: Float, var age: Float = 0f)

    private val random = Random(seed)
    private val rocketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.withAlpha(Palette.SNOW, ROCKET_ALPHA)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        @Suppress("DEPRECATION")
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 1f,
            Palette.withAlpha(Palette.SNOW, 255), Palette.withAlpha(Palette.SNOW, 0),
            Shader.TileMode.CLAMP,
        )
    }

    private val rockets = ArrayList<Rocket>()
    private val sparks = ArrayList<Spark>()
    private val flashes = ArrayList<Flash>()

    /** Буферы точек одной группы: x, y — по два числа на искру. Заполняются заново на каждом кадре. */
    private val points = FloatArray(MAX_SPARKS * NUMBERS_PER_POINT)
    private val tails = FloatArray(MAX_SPARKS * NUMBERS_PER_POINT)

    /** Зоны неба для вспышек: каждая — массив [left, top, right, bottom] в координатах сцены. */
    private val zones = ArrayList<FloatArray>()
    private var nextZone = 0
    private var nextAutoLaunchAt = 0f

    fun resize(stage: Stage) {
        zones.clear()
        val top = stage.top + ZONE_TOP
        val bottom = stage.top + ZONE_BOTTOM
        zones.add(floatArrayOf(stage.left + ZONE_INSET, top, stage.left + ZONE_INSET + ZONE_WIDTH, bottom))
        zones.add(floatArrayOf(stage.right - ZONE_INSET - ZONE_WIDTH, top, stage.right - ZONE_INSET, bottom))
    }

    fun update(t: Float, dt: Float) {
        autoLaunch?.let { pause ->
            if (t >= nextAutoLaunchAt) {
                launch()
                nextAutoLaunchAt = t + pause.start + random.nextFloat() * (pause.endInclusive - pause.start)
            }
        }

        var i = rockets.size - 1
        while (i >= 0) {
            val rocket = rockets[i]
            rocket.age += dt
            if (rocket.age >= ROCKET_FLIGHT) {
                explode(rocket.targetX, rocket.targetY, rocket.color)
                rockets.removeAt(i)
            }
            i--
        }

        i = flashes.size - 1
        while (i >= 0) {
            flashes[i].age += dt
            if (flashes[i].age >= FLASH_LIFE) flashes.removeAt(i)
            i--
        }

        i = sparks.size - 1
        while (i >= 0) {
            val spark = sparks[i]
            spark.age += dt
            if (spark.age >= spark.life) {
                sparks.removeAt(i)
                i--
                continue
            }
            spark.x += spark.velocityX * dt
            spark.y += spark.velocityY * dt
            spark.velocityY += GRAVITY * dt
            val drag = exp(-AIR_DRAG * dt).toFloat()
            spark.velocityX *= drag
            spark.velocityY *= drag
            i--
        }
    }

    fun draw(canvas: Canvas) {
        drawRockets(canvas)
        drawFlashes(canvas)
        drawSparks(canvas)
    }

    /** Трасса ракеты — головка и хвост точками, как и искры: линии на слабом телевизоре дороги. */
    private fun drawRockets(canvas: Canvas) {
        var size = 0
        for (rocket in rockets) {
            val progress = (rocket.age / ROCKET_FLIGHT).coerceIn(0f, 1f)
            // Ракета тормозит по мере подъёма — квадратичное сглаживание.
            val eased = 1f - (1f - progress) * (1f - progress)
            val x = lerp(rocket.startX, rocket.targetX, eased)
            val y = lerp(rocket.startY, rocket.targetY, eased)
            points[size * 2] = x
            points[size * 2 + 1] = y
            tails[size * 2] = x - (rocket.targetX - rocket.startX) * ROCKET_TRAIL_SHARE
            tails[size * 2 + 1] = y - (rocket.targetY - rocket.startY) * ROCKET_TRAIL_SHARE
            size++
        }
        if (size == 0) return

        rocketPaint.strokeWidth = ROCKET_HEAD_DIAMETER
        canvas.drawPoints(points, 0, size * NUMBERS_PER_POINT, rocketPaint)
        rocketPaint.strokeWidth = ROCKET_TAIL_DIAMETER
        rocketPaint.alpha = ROCKET_TAIL_ALPHA
        canvas.drawPoints(tails, 0, size * NUMBERS_PER_POINT, rocketPaint)
        rocketPaint.alpha = ROCKET_ALPHA
    }

    private fun drawFlashes(canvas: Canvas) {
        for (flash in flashes) {
            val left = 1f - flash.age / FLASH_LIFE
            val radius = FLASH_RADIUS_START + (FLASH_RADIUS_END - FLASH_RADIUS_START) * (1f - left)
            flashPaint.alpha = (FLASH_ALPHA * left * left).toInt()
            canvas.save()
            canvas.translate(flash.x, flash.y)
            canvas.scale(radius, radius)
            canvas.drawCircle(0f, 0f, 1f, flashPaint)
            canvas.restore()
        }
    }

    private fun drawSparks(canvas: Canvas) {
        // Искры — не отрезки, а точки (головка и хвост позади неё), и рисуются они не по одной,
        // а группами «цвет × уровень яркости»: у группы общие кисть и размер, поэтому сотни искр
        // уходят в графическую систему несколькими командами drawPoints — тем же дешёвым путём,
        // что и снежинки. Сглаженные линии на слабом телевизоре превращались в дорогие фигуры:
        // плотный салют терял половину кадров.
        for (color in Palette.BULBS.indices) {
            for (level in 0 until BRIGHTNESS_LEVELS) {
                var size = 0
                for (spark in sparks) {
                    if (spark.color != color) continue
                    val lifeLeft = 1f - spark.age / spark.life
                    // От догорающей искры остаётся мерцание: рисуем её через раз.
                    if (lifeLeft < TWINKLE_FROM && sin(spark.twinklePhase + spark.age * TWINKLE_SPEED) < 0f) continue
                    if ((lifeLeft * BRIGHTNESS_LEVELS).toInt().coerceAtMost(BRIGHTNESS_LEVELS - 1) != level) continue

                    // Хвост отстаёт по скорости: длинный у быстрых искр, слипается с головкой у медленных.
                    points[size * 2] = spark.x
                    points[size * 2 + 1] = spark.y
                    tails[size * 2] = spark.x - spark.velocityX * TRAIL_SECONDS
                    tails[size * 2 + 1] = spark.y - spark.velocityY * TRAIL_SECONDS
                    size++
                }
                if (size == 0) continue

                val brightness = (level + 0.5f) / BRIGHTNESS_LEVELS
                val alpha = (SPARK_ALPHA * brightness.pow(FADE_POWER)).toInt()
                val diameter = SPARK_MIN_DIAMETER + (SPARK_MAX_DIAMETER - SPARK_MIN_DIAMETER) * brightness

                sparkPaint.color = Palette.withAlpha(Palette.BULBS[color], alpha)
                sparkPaint.strokeWidth = diameter
                canvas.drawPoints(points, 0, size * NUMBERS_PER_POINT, sparkPaint)

                sparkPaint.color = Palette.withAlpha(Palette.BULBS[color], (alpha * TAIL_ALPHA_SHARE).toInt())
                sparkPaint.strokeWidth = diameter * TAIL_SIZE_SHARE
                canvas.drawPoints(tails, 0, size * NUMBERS_PER_POINT, sparkPaint)
            }
        }
    }

    /** Запускает одну ракету. Вспышки чередуются: левая сторона неба, правая, снова левая. */
    fun launch() {
        if (rockets.size >= MAX_ROCKETS || zones.isEmpty()) return
        val zone = zones[nextZone % zones.size]
        nextZone++

        val startX = zone[0] + random.nextFloat() * (zone[2] - zone[0])
        rockets.add(
            Rocket(
                startX = startX,
                startY = Stage.GROUND_Y + LAUNCH_DEPTH,
                targetX = startX + (random.nextFloat() - 0.5f) * BURST_SPREAD,
                targetY = zone[1] + random.nextFloat() * (zone[3] - zone[1]),
                color = random.nextInt(Palette.BULBS.size),
            )
        )
    }

    /** Залп из [count] ракет — для начала праздника. */
    fun volley(count: Int) = repeat(count) { launch() }

    private fun explode(x: Float, y: Float, color: Int) {
        flashes.add(Flash(x, y))

        val count = SPARKS_PER_BURST_MIN + random.nextInt(SPARKS_PER_BURST_MAX - SPARKS_PER_BURST_MIN + 1)
        val baseAngle = random.nextFloat() * TAU
        repeat(count) { i ->
            if (sparks.size >= MAX_SPARKS) return@repeat
            val angle = baseAngle + TAU * i / count + (random.nextFloat() - 0.5f) * SPARK_ANGLE_JITTER
            val speed = SPARK_SPEED_MIN + random.nextFloat() * (SPARK_SPEED_MAX - SPARK_SPEED_MIN)
            sparks.add(
                Spark(
                    x = x,
                    y = y,
                    velocityX = cos(angle) * speed,
                    velocityY = sin(angle) * speed,
                    life = SPARK_LIFE_MIN + random.nextFloat() * (SPARK_LIFE_MAX - SPARK_LIFE_MIN),
                    color = color,
                    twinklePhase = random.nextFloat() * TAU,
                )
            )
        }
    }

    private companion object {
        const val DEFAULT_SEED = 11

        const val MAX_ROCKETS = 10
        const val MAX_SPARKS = 900
        const val NUMBERS_PER_POINT = 2

        /** На столько ступеней делится яркость искры; вместе с пятью цветами это даёт 30 групп отрисовки. */
        const val BRIGHTNESS_LEVELS = 6
        const val ROCKET_FLIGHT = 1.0f
        const val ROCKET_HEAD_DIAMETER = 6f
        const val ROCKET_TAIL_DIAMETER = 3.5f
        const val ROCKET_ALPHA = 225
        const val ROCKET_TAIL_ALPHA = 130
        const val ROCKET_TRAIL_SHARE = 0.06f
        const val LAUNCH_DEPTH = 40f

        // Центры вспышек — по бокам от центра экрана, где текст не закрывает небо.
        const val ZONE_INSET = 235f
        const val ZONE_WIDTH = 250f
        const val ZONE_TOP = 185f
        const val ZONE_BOTTOM = 400f
        const val BURST_SPREAD = 200f

        // Быстрый разлёт с сильным торможением: вспышка раскрывается за полсекунды и замирает.
        const val SPARKS_PER_BURST_MIN = 90
        const val SPARKS_PER_BURST_MAX = 120
        const val SPARK_ANGLE_JITTER = 0.10f
        const val SPARK_SPEED_MIN = 340f
        const val SPARK_SPEED_MAX = 620f
        const val AIR_DRAG = 2.2
        const val GRAVITY = 120f
        const val SPARK_LIFE_MIN = 2.2f
        const val SPARK_LIFE_MAX = 3.0f
        const val SPARK_ALPHA = 255f
        const val FADE_POWER = 1.4f
        const val SPARK_MIN_DIAMETER = 3.2f
        const val SPARK_MAX_DIAMETER = 8.0f
        const val TAIL_SIZE_SHARE = 0.65f
        const val TAIL_ALPHA_SHARE = 0.55f
        const val TRAIL_SECONDS = 0.045f
        const val TWINKLE_FROM = 0.55f
        const val TWINKLE_SPEED = 30f

        const val FLASH_LIFE = 0.24f
        const val FLASH_RADIUS_START = 12f
        const val FLASH_RADIUS_END = 150f
        const val FLASH_ALPHA = 235
    }
}
