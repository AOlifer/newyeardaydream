package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Наряженная ёлка: три яруса, гирлянды с бегущими огнями, звезда и подарки.
 * Все размеры заданы смещениями от точки, где ствол стоит на земле.
 */
internal class Tree(
    private val centerX: Float = DEFAULT_CENTER_X,
    private val groundY: Float = Stage.GROUND_Y,
) {

    private class Tier(val halfWidth: Float, val baseOffset: Float, val apexOffset: Float) {
        val path = Path()
        lateinit var shader: LinearGradient
    }

    /** Провисающий провод гирлянды: квадратичная кривая Безье от [startX] до [endX]. */
    private class Wire(
        val startX: Float,
        val startY: Float,
        val controlX: Float,
        val controlY: Float,
        val endX: Float,
        val endY: Float,
    )

    private class Bulb(val x: Float, val y: Float, val chain: Int, val index: Int)

    private class SnowPatch(val xOffset: Float, val yOffset: Float, val halfWidth: Float, val halfHeight: Float)

    private class Gift(
        val xOffset: Float,
        val yOffset: Float,
        val width: Float,
        val height: Float,
        val color: Int,
        val ribbon: Int,
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trunkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TRUNK }
    private val wirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.WIRE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
    }
    private val bulbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TREE_SNOW }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.STAR }
    private val starGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, STAR_GLOW_RADIUS,
            Palette.withAlpha(Palette.STAR, 255), Palette.withAlpha(Palette.STAR, 0),
            Shader.TileMode.CLAMP,
        )
    }
    private val giftPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glows = Lights.glowPaints(BULB_GLOW_RADIUS)

    private val wirePath = Path()
    private val starPath = Path()
    private val rect = RectF()

    private val tiers = listOf(
        Tier(halfWidth = 175f, baseOffset = -60f, apexOffset = -255f),
        Tier(halfWidth = 140f, baseOffset = -135f, apexOffset = -305f),
        Tier(halfWidth = 105f, baseOffset = -205f, apexOffset = -400f),
    )
    private val wires = ArrayList<Wire>()
    private val bulbs = ArrayList<Bulb>()

    /** Снежные «шапки» на нижних краях ярусов. */
    private val snowPatches = listOf(
        SnowPatch(-92f, -58f, 54f, 12f),
        SnowPatch(76f, -56f, 44f, 11f),
        SnowPatch(-66f, -133f, 42f, 10f),
        SnowPatch(52f, -132f, 36f, 9f),
        SnowPatch(-40f, -203f, 32f, 9f),
        SnowPatch(34f, -202f, 27f, 8f),
    )

    /** Подарки лежат справа от ствола; третий стоит сверху на первом. */
    private val gifts = listOf(
        Gift(190f, -27f, 64f, 54f, Palette.HAT, Palette.STAR),
        Gift(250f, -22f, 50f, 44f, Palette.GIFT_BLUE, Palette.SNOW),
        Gift(190f, -71f, 40f, 34f, Palette.GIFT_PURPLE, Palette.SNOW),
    )

    init {
        val lights = intArrayOf(Palette.TREE_LIGHT, Palette.TREE_MID_LIGHT, Palette.TREE_TOP_LIGHT)
        val darks = intArrayOf(Palette.TREE_DARK, Palette.TREE_MID_DARK, Palette.TREE_TOP_DARK)
        tiers.forEachIndexed { index, tier ->
            buildTierPath(tier)
            tier.shader = LinearGradient(
                centerX - tier.halfWidth, 0f, centerX + tier.halfWidth, 0f,
                lights[index], darks[index],
                Shader.TileMode.CLAMP,
            )
        }
        GARLANDS.forEachIndexed { chain, spec -> buildGarland(chain, spec.first, spec.second) }
        buildStar(starPath)
    }

    fun draw(canvas: Canvas, t: Float) {
        GroundShadow.draw(canvas, centerX, groundY, (175f + TRUNK_HALF_WIDTH) / 2f + 60f)

        canvas.save()
        // Елка едва заметно покачивается, словно от ветра.
        canvas.rotate(sin(t * SWAY_SPEED) * SWAY_DEGREES, centerX, groundY)

        rect.set(centerX - TRUNK_HALF_WIDTH, groundY + TRUNK_TOP_OFFSET, centerX + TRUNK_HALF_WIDTH, groundY + TRUNK_SINK)
        canvas.drawRoundRect(rect, 8f, 8f, trunkPaint)

        tiers.forEach { tier ->
            fill.shader = tier.shader
            canvas.drawPath(tier.path, fill)
        }

        for (patch in snowPatches) {
            rect.set(
                centerX + patch.xOffset - patch.halfWidth, groundY + patch.yOffset - patch.halfHeight,
                centerX + patch.xOffset + patch.halfWidth, groundY + patch.yOffset + patch.halfHeight,
            )
            canvas.drawOval(rect, snowPaint)
        }

        drawGarlands(canvas, t)
        drawStar(canvas, t)
        canvas.restore()

        drawGifts(canvas)
    }

    /**
     * Крона яруса — треугольник с вогнутыми сторонами (как у настоящей ели)
     * и слегка провисшей нижней кромкой.
     */
    private fun buildTierPath(tier: Tier) {
        val apexY = groundY + tier.apexOffset
        val baseY = groundY + tier.baseOffset
        val controlY = apexY + (baseY - apexY) * SIDE_BOW_HEIGHT
        val left = centerX - tier.halfWidth
        val right = centerX + tier.halfWidth

        tier.path.reset()
        tier.path.moveTo(centerX, apexY)
        tier.path.quadTo(centerX - tier.halfWidth * SIDE_BOW, controlY, left, baseY)
        tier.path.quadTo(centerX, baseY + EDGE_SAG, right, baseY)
        tier.path.quadTo(centerX + tier.halfWidth * SIDE_BOW, controlY, centerX, apexY)
        tier.path.close()
    }

    /** Строит провод и лампы одной гирлянды. Гирлянда подвешена на высоте [heightFraction] яруса [tierIndex]. */
    private fun buildGarland(chain: Int, tierIndex: Int, heightFraction: Float) {
        val tier = tiers[tierIndex]
        val baseY = groundY + tier.baseOffset
        val apexY = groundY + tier.apexOffset
        val edgeY = baseY - (baseY - apexY) * heightFraction
        val reach = tier.halfWidth * (1f - heightFraction) * EDGE_INSET
        val startX = centerX - reach
        val endX = centerX + reach
        val sag = (endX - startX) * SAG_SHARE

        wires.add(Wire(startX, edgeY, centerX, edgeY + sag, endX, edgeY))

        val count = ((endX - startX) / BULB_SPACING).roundToInt().coerceAtLeast(MIN_BULBS)
        for (i in 0 until count) {
            // Точка на квадратичной кривой Безье.
            val s = (i + 0.5f) / count
            val k = 1f - s
            bulbs.add(
                Bulb(
                    x = k * k * startX + 2 * k * s * centerX + s * s * endX,
                    y = k * k * edgeY + 2 * k * s * (edgeY + sag) + s * s * edgeY,
                    chain = chain,
                    index = i,
                )
            )
        }
    }

    private fun buildStar(path: Path) {
        path.reset()
        for (i in 0 until STAR_POINTS * 2) {
            val radius = if (i % 2 == 0) STAR_OUTER_RADIUS else STAR_INNER_RADIUS
            val angle = -PI / 2 + i * PI / STAR_POINTS
            val x = (cos(angle) * radius).toFloat()
            val y = (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun drawGarlands(canvas: Canvas, t: Float) {
        wirePath.reset()
        for (wire in wires) {
            wirePath.moveTo(wire.startX, wire.startY)
            wirePath.quadTo(wire.controlX, wire.controlY, wire.endX, wire.endY)
        }
        canvas.drawPath(wirePath, wirePaint)

        for (bulb in bulbs) {
            val brightness = Lights.chase(t, bulb.index, bulb.chain * CHAIN_OFFSET)
            val colorIndex = (bulb.index + bulb.chain) % Palette.BULBS.size

            canvas.save()
            canvas.translate(bulb.x, bulb.y)
            val glow = glows[colorIndex]
            glow.alpha = Lights.alpha(brightness, GLOW_MIN_ALPHA, GLOW_MAX_ALPHA)
            canvas.drawCircle(0f, 0f, BULB_GLOW_RADIUS, glow)
            canvas.restore()

            bulbPaint.color = Palette.withAlpha(Palette.BULBS[colorIndex], Lights.alpha(brightness, BULB_MIN_ALPHA, 255))
            canvas.drawCircle(bulb.x, bulb.y, BULB_RADIUS, bulbPaint)
        }
    }

    private fun drawStar(canvas: Canvas, t: Float) {
        val pulse = 0.5f + 0.5f * sin(t * STAR_PULSE_SPEED)
        val scale = 1f + STAR_PULSE_SCALE * pulse

        canvas.save()
        canvas.translate(centerX, groundY + STAR_Y_OFFSET)
        canvas.scale(scale, scale)
        starGlowPaint.alpha = STAR_GLOW_MIN_ALPHA + ((STAR_GLOW_MAX_ALPHA - STAR_GLOW_MIN_ALPHA) * pulse).toInt()
        canvas.drawCircle(0f, 0f, STAR_GLOW_RADIUS, starGlowPaint)
        canvas.rotate(sin(t * STAR_TILT_SPEED) * STAR_TILT_DEGREES)
        canvas.drawPath(starPath, starPaint)
        canvas.restore()
    }

    private fun drawGifts(canvas: Canvas) {
        for (gift in gifts) {
            val left = centerX + gift.xOffset - gift.width / 2f
            val top = groundY + gift.yOffset - gift.height / 2f

            rect.set(left, top, left + gift.width, top + gift.height)
            giftPaint.color = gift.color
            canvas.drawRoundRect(rect, 6f, 6f, giftPaint)

            ribbonPaint.color = gift.ribbon
            val stripe = gift.width * RIBBON_SHARE
            rect.set(centerX + gift.xOffset - stripe / 2f, top, centerX + gift.xOffset + stripe / 2f, top + gift.height)
            canvas.drawRoundRect(rect, 2f, 2f, ribbonPaint)

            // Бант — два «ушка» на крышке.
            val ear = gift.width * BOW_EAR_SHARE
            canvas.drawCircle(centerX + gift.xOffset - ear, top, ear, ribbonPaint)
            canvas.drawCircle(centerX + gift.xOffset + ear, top, ear, ribbonPaint)
        }
    }

    private companion object {
        const val DEFAULT_CENTER_X = 400f

        const val TRUNK_HALF_WIDTH = 22f
        const val TRUNK_TOP_OFFSET = -70f
        const val TRUNK_SINK = 4f

        const val SIDE_BOW = 0.22f
        const val SIDE_BOW_HEIGHT = 0.62f
        const val EDGE_SAG = 14f

        /** Гирлянды: номер яруса и высота подвеса (доля высоты яруса). */
        val GARLANDS = listOf(0 to 0.25f, 1 to 0.25f, 2 to 0.22f, 2 to 0.60f)
        const val EDGE_INSET = 0.88f
        const val SAG_SHARE = 0.18f
        const val BULB_SPACING = 42f
        const val MIN_BULBS = 3
        const val BULB_RADIUS = 8.5f
        const val BULB_GLOW_RADIUS = 24f
        const val BULB_MIN_ALPHA = 95
        const val GLOW_MIN_ALPHA = 35
        const val GLOW_MAX_ALPHA = 190
        const val CHAIN_OFFSET = 1.3f

        const val SWAY_SPEED = 0.6f
        const val SWAY_DEGREES = 0.7f

        const val STAR_POINTS = 5
        const val STAR_OUTER_RADIUS = 28f
        const val STAR_INNER_RADIUS = 12f
        const val STAR_Y_OFFSET = -415f
        const val STAR_GLOW_RADIUS = 64f
        const val STAR_GLOW_MIN_ALPHA = 110
        const val STAR_GLOW_MAX_ALPHA = 215
        const val STAR_PULSE_SPEED = 2.6f
        const val STAR_PULSE_SCALE = 0.08f
        const val STAR_TILT_SPEED = 0.9f
        const val STAR_TILT_DEGREES = 6f

        const val RIBBON_SHARE = 0.16f
        const val BOW_EAR_SHARE = 0.10f
    }
}
