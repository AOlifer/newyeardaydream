package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/**
 * Мягкая тень под предметом, который стоит на снегу.
 * Без неё белые фигуры — снеговик, снег на ёлке — сливаются с белым ближним холмом.
 */
internal object GroundShadow {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.withAlpha(Palette.SNOW_SHADOW, ALPHA)
    }
    private val rect = RectF()

    /**
     * Рисует тень-овал. [centerX] и [groundY] — точка опоры предмета,
     * [halfWidth] — полуширина предмета у земли.
     */
    fun draw(canvas: Canvas, centerX: Float, groundY: Float, halfWidth: Float) {
        val halfHeight = halfWidth * HEIGHT_SHARE
        rect.set(centerX - halfWidth, groundY - halfHeight, centerX + halfWidth, groundY + halfHeight)
        canvas.drawOval(rect, paint)
    }

    private const val ALPHA = 75
    const val HEIGHT_SHARE = 0.11f
}
