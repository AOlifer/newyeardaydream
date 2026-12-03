package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas

/** Полный оборот в радианах. */
internal const val TAU = 6.2831855f

/** Линейная интерполяция: при [fraction] равном 0 возвращает [from], при 1 — [to]. */
internal fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction

/**
 * Сцена рисуется в «виртуальном» холсте 1920×1080, который затем целиком масштабируется на экран.
 * Благодаря этому все размеры и координаты задаются в одних и тех же единицах
 * независимо от разрешения телевизора.
 */
internal class Stage(width: Float, height: Float) {

    /** Во сколько раз виртуальный холст увеличен на экране. */
    val scale = minOf(width / DESIGN_WIDTH, height / DESIGN_HEIGHT)

    /** Смещение виртуального холста внутри экрана. */
    val offsetX = (width - DESIGN_WIDTH * scale) / 2f

    // Холст прижат к нижнему краю: всё «лишнее» место на экранах другого соотношения сторон уходит в небо.
    val offsetY = height - DESIGN_HEIGHT * scale

    /**
     * Видимая часть виртуального холста. На экранах с соотношением сторон отличным от 16:9
     * она шире и/или выше макета, поэтому небо, звёзды и снег рисуют с запасом за его пределами.
     */
    val left = -offsetX / scale
    val top = -offsetY / scale
    val right = left + width / scale

    /** Вписывает виртуальный холст в экран. Вызывать внутри пары save()/restore(). */
    fun apply(canvas: Canvas) {
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
    }

    companion object {
        const val DESIGN_WIDTH = 1920f
        const val DESIGN_HEIGHT = 1080f

        /** Уровень земли: здесь «стоят» ёлка, снеговик и домик. */
        const val GROUND_Y = 905f

        /** Высота гребней дальних холмов. Выше — небо. */
        const val HILL_LINE = 600f
    }
}
