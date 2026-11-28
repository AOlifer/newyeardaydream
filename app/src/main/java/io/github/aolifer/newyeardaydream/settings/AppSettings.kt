package io.github.aolifer.newyeardaydream.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Интенсивность снегопада. Заодно служит переключателем «щадящего» режима:
 * слабым телевизорам проще рисовать меньше снежинок и 30 кадров в секунду вместо 60.
 */
enum class SnowIntensity {
    AUTO,
    LIGHT,
    HEAVY,
    ;

    /** Следующий вариант по кругу — для кнопки-переключателя, которой пользуются с пульта. */
    fun next(): SnowIntensity = entries[(ordinal + 1) % entries.size]
}

/** Настройки приложения. Значения по умолчанию подобраны для обычного Full HD телевизора. */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var snowIntensity: SnowIntensity
        get() {
            val stored = prefs.getString(KEY_SNOW_INTENSITY, SnowIntensity.AUTO.name)
            return SnowIntensity.entries.firstOrNull { it.name == stored } ?: SnowIntensity.AUTO
        }
        set(value) {
            prefs.edit().putString(KEY_SNOW_INTENSITY, value.name).apply()
        }

    private companion object {
        const val PREFS_NAME = "settings"
        const val KEY_SNOW_INTENSITY = "snow_intensity"
    }
}
