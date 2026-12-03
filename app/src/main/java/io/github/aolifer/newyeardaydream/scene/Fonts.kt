package io.github.aolifer.newyeardaydream.scene

import android.content.Context
import android.graphics.Typeface
import android.os.Build

/**
 * Скруглённый шрифт Nunito — им набраны цифры отсчёта и заголовки.
 * Файл лежит в assets/fonts вместе с текстом лицензии (SIL Open Font License 1.1).
 *
 * Nunito — переменный шрифт: на Android 8 и новее у него запрашивается самое жирное начертание.
 * Более старые системы умеют загрузить только «обычное» начертание, поэтому там жирность
 * цифрам добавляет обводка (см. [CountdownPanel]).
 */
internal object Fonts {

    private const val FILE = "fonts/Nunito-VariableFont_wght.ttf"
    private const val WEIGHT_BLACK = "'wght' 1000"

    @Volatile
    private var cached: Typeface? = null

    /** Шрифт для крупных надписей. Если файл не читается, тихо берётся системный жирный. */
    fun display(context: Context): Typeface {
        cached?.let { return it }
        val typeface = load(context)
        cached = typeface
        return typeface
    }

    private fun load(context: Context): Typeface = try {
        val assets = context.assets
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Typeface.Builder(assets, FILE).setFontVariationSettings(WEIGHT_BLACK).build()
        } else {
            Typeface.createFromAsset(assets, FILE)
        }
    } catch (e: RuntimeException) {
        Typeface.DEFAULT_BOLD
    }
}
