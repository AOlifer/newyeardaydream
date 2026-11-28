package io.github.aolifer.newyeardaydream.dream

import android.content.ComponentName

/**
 * Помогает узнать, выбрана ли наша заставка в настройках устройства.
 *
 * Имена настроек заставок отсутствуют в публичном SDK — это скрытая часть `Settings.Secure`,
 * — но читать настройки по имени можно без дополнительных разрешений.
 */
object DreamSettings {

    const val KEY_ENABLED = "screensaver_enabled"
    const val KEY_COMPONENTS = "screensaver_components"

    private const val COMPONENT_SEPARATOR = ':'

    /**
     * True, если [componentsValue] — список выбранных заставок через двоеточие — содержит [dream].
     *
     * Система может записать имя компонента в полной форме («пакет/пакет.Класс») или в краткой
     * («пакет/.Класс»), а одна и та же заставка в разных формах выглядит разными строками.
     * Поэтому сравниваем распакованные имена, а не текст.
     */
    fun isDreamSelected(componentsValue: String?, dream: ComponentName): Boolean =
        componentsValue
            ?.split(COMPONENT_SEPARATOR)
            ?.any { ComponentName.unflattenFromString(it) == dream } == true
}
