package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/**
 * Деревянный домик со снежной крышей: тёплые окна, гирлянда по скатам, сосульки и дым из трубы.
 * Все размеры заданы смещениями от середины стены по уровню земли.
 */
internal class House(
    private val centerX: Float = DEFAULT_CENTER_X,
    private val groundY: Float = Stage.GROUND_Y,
) {

    private class RoofLight(val x: Float, val y: Float, val index: Int)

    private class WindowGlow(val x: Float, val paint: Paint)

    private val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.WALL }
    private val logPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.withAlpha(Palette.WALL_LINE, LOG_LINE_ALPHA)
        strokeWidth = 3f
    }
    private val windowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.WINDOW }
    private val windowFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.WINDOW_FRAME
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val windowCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.WINDOW_FRAME
        strokeWidth = 5f
    }
    private val doorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DOOR }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.STAR }
    private val wreathPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TREE_LIGHT
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val bowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.HAT }
    private val roofPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.ROOF }
    private val chimneyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CHIMNEY }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TREE_SNOW }
    private val roofSnowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TREE_SNOW
        style = Paint.Style.STROKE
        strokeWidth = 16f
        strokeCap = Paint.Cap.ROUND
    }
    private val iciclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.withAlpha(Palette.TREE_SNOW, ICICLE_ALPHA)
    }
    private val smokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SMOKE }
    private val bulbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glows = Lights.glowPaints(ROOF_BULB_GLOW_RADIUS)

    /** Мягкий свет, который каждое окно отбрасывает на брёвна. */
    private val windowGlows = floatArrayOf(WINDOW_LEFT_X, WINDOW_RIGHT_X).map { x ->
        WindowGlow(
            x,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    x, WINDOW_MIDDLE_Y, WINDOW_GLOW_RADIUS,
                    Palette.withAlpha(Palette.WINDOW, WINDOW_GLOW_ALPHA),
                    Palette.withAlpha(Palette.WINDOW, 0),
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    private val rect = RectF()
    private val roofPath = Path()
    private val doorPath = Path()
    private val iciclePath = Path()
    private val roofLights = ArrayList<RoofLight>()

    init {
        roofPath.moveTo(0f, ROOF_APEX_Y)
        roofPath.lineTo(EAVE_LEFT, EAVE_Y)
        roofPath.lineTo(EAVE_RIGHT, EAVE_Y)
        roofPath.close()

        // Дверь с полукруглым верхом.
        doorPath.moveTo(-DOOR_HALF_WIDTH, 0f)
        doorPath.lineTo(-DOOR_HALF_WIDTH, -DOOR_HEIGHT + DOOR_HALF_WIDTH)
        rect.set(-DOOR_HALF_WIDTH, -DOOR_HEIGHT, DOOR_HALF_WIDTH, -DOOR_HEIGHT + DOOR_HALF_WIDTH * 2f)
        doorPath.arcTo(rect, 180f, 180f, false)
        doorPath.lineTo(DOOR_HALF_WIDTH, 0f)
        doorPath.close()

        // Сосульки вдоль карниза; длины чередуются, чтобы ряд не выглядел механическим.
        var x = EAVE_LEFT + ICICLE_FIRST_OFFSET
        var i = 0
        while (x < EAVE_RIGHT - ICICLE_FIRST_OFFSET) {
            val length = ICICLE_MIN_LENGTH + (i % ICICLE_LENGTHS) * ICICLE_LENGTH_STEP
            iciclePath.moveTo(x - ICICLE_HALF_WIDTH, ICICLE_BASE_Y)
            iciclePath.lineTo(x, ICICLE_BASE_Y - length)
            iciclePath.lineTo(x + ICICLE_HALF_WIDTH, ICICLE_BASE_Y)
            iciclePath.close()
            x += ICICLE_SPACING
            i++
        }

        // Гирлянда идёт параллельно скатам, чуть ниже кромки крыши.
        for (light in 1 until ROOF_LIGHTS_PER_SIDE + 1) {
            val share = light.toFloat() / (ROOF_LIGHTS_PER_SIDE + 1)
            val lightX = EAVE_RIGHT * share
            val lightY = ROOF_APEX_Y + (EAVE_Y - ROOF_APEX_Y) * share + ROOF_LIGHT_DROP
            roofLights.add(RoofLight(-lightX, lightY, light))
            roofLights.add(RoofLight(lightX, lightY, light))
        }
    }

    fun draw(canvas: Canvas, t: Float) {
        GroundShadow.draw(canvas, centerX, groundY - 2f, EAVE_RIGHT)

        canvas.save()
        canvas.translate(centerX, groundY)

        // Труба рисуется до крыши: её нижняя часть спрячется под скатом.
        rect.set(CHIMNEY_LEFT, CHIMNEY_TOP, CHIMNEY_RIGHT, CHIMNEY_BOTTOM)
        canvas.drawRect(rect, chimneyPaint)
        rect.set(
            CHIMNEY_LEFT - CHIMNEY_SNOW_OVERHANG, CHIMNEY_TOP - CHIMNEY_SNOW_HEIGHT,
            CHIMNEY_RIGHT + CHIMNEY_SNOW_OVERHANG, CHIMNEY_TOP,
        )
        canvas.drawRoundRect(rect, 6f, 6f, snowPaint)

        rect.set(BODY_LEFT, BODY_TOP, BODY_RIGHT, 0f)
        canvas.drawRect(rect, wallPaint)

        var logY = FIRST_LOG_Y
        while (logY < 0f) {
            canvas.drawLine(BODY_LEFT, logY, BODY_RIGHT, logY, logPaint)
            logY += LOG_SPACING
        }

        for (glow in windowGlows) {
            canvas.drawCircle(glow.x, WINDOW_MIDDLE_Y, WINDOW_GLOW_RADIUS, glow.paint)
        }

        // Свет в окнах едва заметно колеблется, как от огня.
        windowPaint.alpha = WINDOW_BASE_ALPHA +
            (WINDOW_FLICKER_RANGE * sin(t * WINDOW_FLICKER_SPEED) * sin(t * WINDOW_FLICKER_SPEED * SECOND_FLICKER_RATIO)).toInt()
        drawWindow(canvas, WINDOW_LEFT_X)
        drawWindow(canvas, WINDOW_RIGHT_X)

        canvas.drawPath(doorPath, doorPaint)
        canvas.drawCircle(DOOR_KNOB_X, DOOR_KNOB_Y, DOOR_KNOB_RADIUS, knobPaint)
        canvas.drawCircle(0f, WREATH_Y, WREATH_RADIUS, wreathPaint)
        canvas.drawCircle(0f, WREATH_Y + WREATH_RADIUS, BOW_RADIUS, bowPaint)

        canvas.drawPath(roofPath, roofPaint)
        canvas.drawLine(0f, ROOF_APEX_Y - ROOF_SNOW_LIFT, EAVE_LEFT, EAVE_Y - ROOF_SNOW_LIFT, roofSnowPaint)
        canvas.drawLine(0f, ROOF_APEX_Y - ROOF_SNOW_LIFT, EAVE_RIGHT, EAVE_Y - ROOF_SNOW_LIFT, roofSnowPaint)
        canvas.drawPath(iciclePath, iciclePaint)

        drawRoofLights(canvas, t)
        drawSmoke(canvas, t)

        canvas.restore()
    }

    private fun drawWindow(canvas: Canvas, windowCenterX: Float) {
        rect.set(windowCenterX - WINDOW_HALF_WIDTH, WINDOW_TOP, windowCenterX + WINDOW_HALF_WIDTH, WINDOW_BOTTOM)
        canvas.drawRoundRect(rect, WINDOW_RADIUS, WINDOW_RADIUS, windowPaint)
        canvas.drawRoundRect(rect, WINDOW_RADIUS, WINDOW_RADIUS, windowFramePaint)
        canvas.drawLine(windowCenterX, WINDOW_TOP, windowCenterX, WINDOW_BOTTOM, windowCrossPaint)
        canvas.drawLine(
            windowCenterX - WINDOW_HALF_WIDTH, WINDOW_MIDDLE_Y,
            windowCenterX + WINDOW_HALF_WIDTH, WINDOW_MIDDLE_Y,
            windowCrossPaint,
        )
    }

    private fun drawRoofLights(canvas: Canvas, t: Float) {
        for (light in roofLights) {
            val brightness = Lights.chase(t, light.index, ROOF_LIGHT_OFFSET)
            val colorIndex = (light.index + 1) % Palette.BULBS.size

            canvas.save()
            canvas.translate(light.x, light.y)
            val glow = glows[colorIndex]
            glow.alpha = Lights.alpha(brightness, ROOF_GLOW_MIN_ALPHA, ROOF_GLOW_MAX_ALPHA)
            canvas.drawCircle(0f, 0f, ROOF_BULB_GLOW_RADIUS, glow)
            canvas.restore()

            bulbPaint.color = Palette.withAlpha(
                Palette.BULBS[colorIndex],
                Lights.alpha(brightness, ROOF_BULB_MIN_ALPHA, OPAQUE),
            )
            canvas.drawCircle(light.x, light.y, ROOF_BULB_RADIUS, bulbPaint)
        }
    }

    /** Дым: несколько клубов по очереди поднимаются из трубы, растут и тают. */
    private fun drawSmoke(canvas: Canvas, t: Float) {
        for (i in 0 until SMOKE_COUNT) {
            val age = (t * SMOKE_SPEED + i.toFloat() / SMOKE_COUNT) % 1f
            smokePaint.alpha = (sin(age * PI) * SMOKE_ALPHA).toInt()
            canvas.drawCircle(
                CHIMNEY_CENTER_X + sin(age * SMOKE_SWAY_SPEED + i * SMOKE_SWAY_STEP) * SMOKE_SWAY + age * SMOKE_DRIFT,
                CHIMNEY_TOP - CHIMNEY_SNOW_HEIGHT - age * SMOKE_RISE,
                SMOKE_RADIUS_START + age * SMOKE_RADIUS_GROWTH,
                smokePaint,
            )
        }
    }

    private companion object {
        const val DEFAULT_CENTER_X = 1510f
        const val OPAQUE = 255

        // Стена
        const val BODY_LEFT = -190f
        const val BODY_RIGHT = 190f
        const val BODY_TOP = -205f
        const val FIRST_LOG_Y = -178f
        const val LOG_SPACING = 28f
        const val LOG_LINE_ALPHA = 110

        // Крыша и труба
        const val ROOF_APEX_Y = -333f
        const val EAVE_LEFT = -220f
        const val EAVE_RIGHT = 220f
        const val EAVE_Y = -193f
        const val ROOF_SNOW_LIFT = 6f
        const val CHIMNEY_LEFT = 102f
        const val CHIMNEY_RIGHT = 146f
        const val CHIMNEY_CENTER_X = 124f
        const val CHIMNEY_TOP = -309f
        const val CHIMNEY_BOTTOM = -240f
        const val CHIMNEY_SNOW_OVERHANG = 4f
        const val CHIMNEY_SNOW_HEIGHT = 12f

        // Окна
        const val WINDOW_LEFT_X = -80f
        const val WINDOW_RIGHT_X = 125f
        const val WINDOW_HALF_WIDTH = 45f
        const val WINDOW_TOP = -160f
        const val WINDOW_BOTTOM = -75f
        const val WINDOW_MIDDLE_Y = (WINDOW_TOP + WINDOW_BOTTOM) / 2f
        const val WINDOW_RADIUS = 6f
        const val WINDOW_GLOW_RADIUS = 115f
        const val WINDOW_GLOW_ALPHA = 70
        const val WINDOW_BASE_ALPHA = 240
        const val WINDOW_FLICKER_RANGE = 15f
        const val WINDOW_FLICKER_SPEED = 6.1f
        const val SECOND_FLICKER_RATIO = 0.37f

        // Дверь
        const val DOOR_HALF_WIDTH = 32f
        const val DOOR_HEIGHT = 115f
        const val DOOR_KNOB_X = 20f
        const val DOOR_KNOB_Y = -58f
        const val DOOR_KNOB_RADIUS = 4f
        const val WREATH_Y = -78f
        const val WREATH_RADIUS = 14f
        const val BOW_RADIUS = 4.5f

        // Сосульки
        const val ICICLE_BASE_Y = -186f
        const val ICICLE_FIRST_OFFSET = 20f
        const val ICICLE_SPACING = 44f
        const val ICICLE_HALF_WIDTH = 6f
        const val ICICLE_MIN_LENGTH = 12f
        const val ICICLE_LENGTHS = 3
        const val ICICLE_LENGTH_STEP = 7f
        const val ICICLE_ALPHA = 235

        // Гирлянда на крыше
        const val ROOF_LIGHTS_PER_SIDE = 7
        const val ROOF_LIGHT_DROP = 14f
        const val ROOF_LIGHT_OFFSET = 0.4f
        const val ROOF_BULB_RADIUS = 6f
        const val ROOF_BULB_GLOW_RADIUS = 16f
        const val ROOF_BULB_MIN_ALPHA = 100
        const val ROOF_GLOW_MIN_ALPHA = 30
        const val ROOF_GLOW_MAX_ALPHA = 170

        // Дым
        const val SMOKE_COUNT = 4
        const val SMOKE_SPEED = 0.22f
        const val SMOKE_RISE = 150f
        const val SMOKE_DRIFT = 22f
        const val SMOKE_SWAY = 10f
        const val SMOKE_SWAY_SPEED = 7f
        const val SMOKE_SWAY_STEP = 2f
        const val SMOKE_RADIUS_START = 7f
        const val SMOKE_RADIUS_GROWTH = 15f
        const val SMOKE_ALPHA = 80f
    }
}
