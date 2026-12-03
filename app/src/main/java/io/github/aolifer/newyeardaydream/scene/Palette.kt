package io.github.aolifer.newyeardaydream.scene

/** Цвета сцены. Все собраны в одном месте, чтобы стиль было легко менять. */
internal object Palette {
    // Небо
    const val SKY_TOP = 0xFF0A1440.toInt()
    const val SKY_MIDDLE = 0xFF1E2A78.toInt()
    const val SKY_HORIZON = 0xFF5A4BB5.toInt()

    // Луна
    const val MOON = 0xFFFFF3B0.toInt()
    const val MOON_CRATER = 0xFFE3CF7A.toInt()

    // Холмы
    const val HILL_FAR = 0xFF8FA9DC.toInt()
    const val HILL_NEAR = 0xFFE3EEFF.toInt()

    // Ёлка: каждый ярус чуть светлее предыдущего, чтобы крона читалась объёмной
    const val TREE_DARK = 0xFF0C4629.toInt()
    const val TREE_LIGHT = 0xFF1B7A4B.toInt()
    const val TREE_MID_DARK = 0xFF11613A.toInt()
    const val TREE_MID_LIGHT = 0xFF22915A.toInt()
    const val TREE_TOP_DARK = 0xFF157043.toInt()
    const val TREE_TOP_LIGHT = 0xFF2AA868.toInt()
    const val TREE_SNOW = 0xFFF4F9FF.toInt()
    const val TRUNK = 0xFF6B4423.toInt()
    const val WIRE = 0xFF22392C.toInt()
    const val STAR = 0xFFFFD84D.toInt()

    // Снеговик
    const val SNOW = 0xFFFFFFFF.toInt()
    const val SNOW_LOWER = 0xFFC9DCF7.toInt()
    const val SNOW_OUTLINE = 0xFF9FBFE8.toInt()
    const val SNOW_SHADOW = 0xFF7FA3D8.toInt()
    const val COAL = 0xFF1B2A41.toInt()
    const val CARROT = 0xFFFF8C42.toInt()
    const val ROSE = 0xFFFF8FA3.toInt()
    const val HAT = 0xFFE63946.toInt()
    const val SCARF = 0xFFE63946.toInt()
    const val SCARF_DARK = 0xFFC1121F.toInt()
    const val STICK = 0xFF6B4423.toInt()

    // Дед Мороз: шуба чуть глубже красного шапки снеговика, чтобы фигура читалась объёмной;
    // опушку и бороду берут уже существующие TREE_SNOW, SNOW и SNOW_LOWER
    const val DED_COAT = 0xFFCE4348.toInt()
    const val DED_COAT_DARK = 0xFFA93238.toInt()
    const val DED_SKIN = 0xFFE9B48C.toInt()
    const val DED_NOSE = 0xFFE59A85.toInt()
    const val DED_SACK = 0xFFC89B62.toInt()
    const val DED_SACK_DARK = 0xFFA87D4C.toInt()
    const val DED_SACK_MOUTH = 0xFF7E5427.toInt()
    const val DED_BOOT = 0xFF3A4560.toInt()
    const val DED_BOOT_DARK = 0xFF2C3550.toInt()

    // Лисёнок: рыжий чуть теплее морковки снеговика; белые пятна берут TREE_SNOW
    const val FOX = 0xFFF0924F.toInt()
    const val FOX_DARK = 0xFFDB7B38.toInt()

    // Домик
    const val WALL = 0xFFB9804A.toInt()
    const val WALL_LINE = 0xFF8A5A30.toInt()
    const val ROOF = 0xFF7A3B2E.toInt()
    const val DOOR = 0xFF4A2C17.toInt()
    const val WINDOW = 0xFFFFD36B.toInt()
    const val WINDOW_FRAME = 0xFF5A3825.toInt()
    const val CHIMNEY = 0xFF8A4B3A.toInt()
    const val SMOKE = 0xFFE8EEF7.toInt()

    // Подарки
    const val GIFT_BLUE = 0xFF4CC9F0.toInt()
    const val GIFT_PURPLE = 0xFFB388EB.toInt()

    // Текст
    const val TEXT = 0xFFFFFFFF.toInt()

    /** Цвета ламп гирлянд. По ним же разлетаются искры салюта — так сцена выглядит единой. */
    val BULBS = intArrayOf(
        0xFFFF5E5B.toInt(),
        0xFFFFD166.toInt(),
        0xFF3DDC97.toInt(),
        0xFF4CC9F0.toInt(),
        0xFFB388EB.toInt(),
    )

    /** Акцентные цвета плиток отсчёта: дни, часы, минуты, секунды. */
    val TILE_ACCENTS = intArrayOf(
        0xFFFFD166.toInt(),
        0xFF3DDC97.toInt(),
        0xFF4CC9F0.toInt(),
        0xFFFF8FB1.toInt(),
    )

    /** Тот же цвет, но с заданной прозрачностью: 0 — невидим, 255 — непрозрачный. */
    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
}
