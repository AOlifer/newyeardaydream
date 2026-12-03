package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.sin
import kotlin.random.Random

/** Заснеженные холмы: два дальних плана и блёстки на снегу, вспыхивающие в темноте. */
internal class Landscape {

    private val farPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.HILL_FAR }
    private val nearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.HILL_NEAR }
    private val glitter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW }
    private val farPath = Path()
    private val nearPath = Path()

    /** Блёстки пачками по четыре числа: x, y, фаза, скорость. */
    private var sparkles = FloatArray(0)

    fun resize(stage: Stage) {
        buildHill(farPath, stage.left, stage.right, FAR_BASE_Y, FAR_AMPLITUDE, FAR_WAVE_LENGTH, FAR_PHASE)
        buildHill(nearPath, stage.left, stage.right, NEAR_BASE_Y, NEAR_AMPLITUDE, NEAR_WAVE_LENGTH, NEAR_PHASE)

        val rnd = Random(SPARKLE_SEED)
        sparkles = FloatArray(SPARKLE_COUNT * NUMBERS_PER_SPARKLE)
        var i = 0
        repeat(SPARKLE_COUNT) {
            val x = stage.left + rnd.nextFloat() * (stage.right - stage.left)
            val hillY = hillY(x, NEAR_BASE_Y, NEAR_AMPLITUDE, NEAR_WAVE_LENGTH, NEAR_PHASE)
            sparkles[i] = x
            sparkles[i + 1] = hillY + SPARKLE_TOP_MARGIN + rnd.nextFloat() * (Stage.DESIGN_HEIGHT - hillY - SPARKLE_BOTTOM_MARGIN)
            sparkles[i + 2] = rnd.nextFloat() * TAU
            sparkles[i + 3] = 0.7f + rnd.nextFloat() * 1.8f
            i += NUMBERS_PER_SPARKLE
        }
    }

    fun drawFar(canvas: Canvas) {
        canvas.drawPath(farPath, farPaint)
    }

    fun drawNear(canvas: Canvas) {
        canvas.drawPath(nearPath, nearPaint)
    }

    /** Блёстки поверх ближнего холма. */
    fun drawGlitter(canvas: Canvas, t: Float) {
        var i = 0
        while (i < sparkles.size) {
            val wave = 0.5f + 0.5f * sin(t * sparkles[i + 3] + sparkles[i + 2])
            glitter.alpha = (wave * wave * wave * GLITTER_ALPHA).toInt()
            canvas.drawCircle(sparkles[i], sparkles[i + 1], GLITTER_RADIUS, glitter)
            i += NUMBERS_PER_SPARKLE
        }
    }

    /** Высота гребня холма в точке [x]: две синусоиды разной длины дают естественную, «некомпьютерную» линию. */
    private fun hillY(x: Float, base: Float, amplitude: Float, waveLength: Float, phase: Float): Float =
        base + amplitude * (
            sin(x / waveLength * TAU + phase) +
                HARMONIC_SHARE * sin(x / (waveLength * HARMONIC_LENGTH) * TAU + phase * HARMONIC_PHASE)
            )

    private fun buildHill(
        path: Path,
        left: Float,
        right: Float,
        base: Float,
        amplitude: Float,
        waveLength: Float,
        phase: Float,
    ) {
        path.reset()
        path.moveTo(left, FILL_BOTTOM)
        var x = left
        while (x < right) {
            path.lineTo(x, hillY(x, base, amplitude, waveLength, phase))
            x += HILL_STEP
        }
        path.lineTo(right, hillY(right, base, amplitude, waveLength, phase))
        path.lineTo(right, FILL_BOTTOM)
        path.close()
    }

    private companion object {
        const val FAR_BASE_Y = 600f
        const val FAR_AMPLITUDE = 46f
        const val FAR_WAVE_LENGTH = 1500f
        const val FAR_PHASE = 0.6f

        const val NEAR_BASE_Y = 770f
        const val NEAR_AMPLITUDE = 34f
        const val NEAR_WAVE_LENGTH = 1900f
        const val NEAR_PHASE = 2.1f

        const val HARMONIC_SHARE = 0.35f
        const val HARMONIC_LENGTH = 0.41f
        const val HARMONIC_PHASE = 1.7f
        const val HILL_STEP = 24f
        const val FILL_BOTTOM = 1500f

        const val SPARKLE_SEED = 5
        const val SPARKLE_COUNT = 44
        const val NUMBERS_PER_SPARKLE = 4
        const val SPARKLE_TOP_MARGIN = 30f
        const val SPARKLE_BOTTOM_MARGIN = 40f
        const val GLITTER_RADIUS = 2.6f
        const val GLITTER_ALPHA = 235f
    }
}
