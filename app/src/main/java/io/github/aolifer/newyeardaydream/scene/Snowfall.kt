package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.sin
import kotlin.random.Random
import io.github.aolifer.newyeardaydream.settings.SnowIntensity

/**
 * Снегопад из четырёх слоёв: дальние снежинки мелкие и медленные, ближние — крупные и быстрые.
 * Слой рисуется одним вызовом drawPoints, поэтому даже сотни снежинок стоят дёшево.
 */
internal class Snowfall(seed: Int = DEFAULT_SEED) {

    private class Layer(val radius: Float, val alpha: Int, val speedMin: Float, val speedMax: Float, val sway: Float)

    private val random = Random(seed)
    private val layers = listOf(
        Layer(2.2f, 120, 35f, 60f, 18f),
        Layer(3.6f, 170, 60f, 100f, 26f),
        Layer(5.2f, 215, 100f, 150f, 34f),
        Layer(7.5f, 245, 150f, 215f, 44f),
    )
    private val paints = layers.map { layer ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Palette.SNOW
            alpha = layer.alpha
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = layer.radius * 2f
        }
    }

    /** Количество снежинок в каждом слое в режиме «Авто» — подобрано для Full HD. */
    private val autoCounts = intArrayOf(60, 55, 40, 25)
    private var counts = IntArray(layers.size)

    /** Снежинки пачками по четыре числа: x, y, скорость падения, фаза покачивания. */
    private var flakes = FloatArray(0)

    /** Буфер точек для отрисовки одного слоя. */
    private var points = FloatArray(0)

    private var left = 0f
    private var top = 0f
    private var right = Stage.DESIGN_WIDTH
    private var bottom = Stage.DESIGN_HEIGHT
    fun resize(stage: Stage, intensity: SnowIntensity) {
        left = stage.left
        top = stage.top
        right = stage.right
        // Низ виртуального холста всегда совпадает с нижним краем экрана: холст прижат к нему.
        bottom = Stage.DESIGN_HEIGHT

        // Число снежинок масштабируется вместе с площадью экрана.
        val widthShare = (right - left) / Stage.DESIGN_WIDTH
        val factor = when (intensity) {
            SnowIntensity.AUTO -> 1f
            SnowIntensity.LIGHT -> LIGHT_FACTOR
            SnowIntensity.HEAVY -> HEAVY_FACTOR
        }
        counts = IntArray(layers.size) { (autoCounts[it] * widthShare * factor).toInt() }

        flakes = FloatArray(counts.sum() * NUMBERS_PER_FLAKE)
        points = FloatArray((counts.maxOrNull() ?: 0) * COORDINATES_PER_POINT)

        var i = 0
        for (layerIndex in layers.indices) {
            val layer = layers[layerIndex]
            repeat(counts[layerIndex]) {
                flakes[i] = left + random.nextFloat() * (right - left)
                flakes[i + 1] = top + random.nextFloat() * (bottom - top)
                flakes[i + 2] = layer.speedMin + random.nextFloat() * (layer.speedMax - layer.speedMin)
                flakes[i + 3] = random.nextFloat() * TAU
                i += NUMBERS_PER_FLAKE
            }
        }
    }

    fun draw(canvas: Canvas, t: Float, dt: Float) {
        // Ветер медленно меняется и чуть сносит снег вправо.
        val wind = sin(t * WIND_SPEED) * WIND_RANGE + WIND_DRIFT
        val wrapWidth = right - left + MARGIN * 2f

        var flakeOffset = 0
        for (layerIndex in layers.indices) {
            val layer = layers[layerIndex]
            val count = counts[layerIndex]
            var pointOffset = 0
            for (i in 0 until count) {
                val base = flakeOffset + i * NUMBERS_PER_FLAKE
                var x = flakes[base] + (sin(t * SWAY_SPEED + flakes[base + 3]) * layer.sway + wind) * dt
                var y = flakes[base + 1] + flakes[base + 2] * dt

                // Упавшую снежинку возвращаем наверх, вылетевшую за боковую кромку — заворачиваем.
                if (y - layer.radius > bottom) {
                    y = top - layer.radius
                    x = left + random.nextFloat() * (right - left)
                }
                if (x < left - MARGIN) {
                    x += wrapWidth
                } else if (x > right + MARGIN) {
                    x -= wrapWidth
                }

                flakes[base] = x
                flakes[base + 1] = y
                points[pointOffset] = x
                points[pointOffset + 1] = y
                pointOffset += COORDINATES_PER_POINT
            }
            canvas.drawPoints(points, 0, count * COORDINATES_PER_POINT, paints[layerIndex])
            flakeOffset += count * NUMBERS_PER_FLAKE
        }
    }

    private companion object {
        const val DEFAULT_SEED = 3
        const val LIGHT_FACTOR = 0.4f
        const val HEAVY_FACTOR = 1.9f

        const val NUMBERS_PER_FLAKE = 4
        const val COORDINATES_PER_POINT = 2
        const val MARGIN = 20f
        const val WIND_SPEED = 0.13f
        const val WIND_RANGE = 22f
        const val WIND_DRIFT = 10f
        const val SWAY_SPEED = 0.8f
    }
}
