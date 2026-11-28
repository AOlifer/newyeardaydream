package io.github.aolifer.newyeardaydream.scene

import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

/** Общее для всех гирлянд: закон «бегущих огней» и заготовки свечения для ламп. */
internal object Lights {

    private const val PERIOD = 3.6f
    private const val WAVE = 1.9f
    private const val STEP_PER_BULB = 0.75f
    private const val WAVE_SPEED = 2.4f

    /**
     * Яркость лампы от 0 до 1: по цепочке бегут «волны» света.
     * [index] — номер лампы в цепочке, [offset] — сдвиг волны, чтобы соседние цепочки не мигали вразнобой.
     */
    fun chase(t: Float, index: Int, offset: Float): Float {
        val distance = (index * STEP_PER_BULB + offset - t * WAVE_SPEED).mod(PERIOD)
        return (1f - distance / WAVE).coerceIn(0f, 1f)
    }

    /** Прозрачность от [minAlpha] до [maxAlpha] в зависимости от яркости лампы. */
    fun alpha(brightness: Float, minAlpha: Int, maxAlpha: Int): Int =
        (minAlpha + (maxAlpha - minAlpha) * brightness).toInt()

    /**
     * По одной кисти на каждый цвет гирлянды: круглое цветное свечение вокруг лампы.
     * Свечение центрировано в нуле — рисовать внутри save() / translate(x, y) / restore().
     */
    fun glowPaints(radius: Float): List<Paint> = Palette.BULBS.map { color ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, radius,
                Palette.withAlpha(color, 255), Palette.withAlpha(color, 0),
                Shader.TileMode.CLAMP,
            )
        }
    }
}
