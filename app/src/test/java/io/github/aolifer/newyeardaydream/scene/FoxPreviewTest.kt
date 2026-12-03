package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Проверка фигуры лисёнка: позы бега и сна крупным планом, оба направления забега.
 *
 * Моменты снимков не записаны числами: у лисёнка случайные места сна и разные по длине
 * забеги, поэтому тест сам ищет первый подходящий момент по тому же расписанию, что и сцена.
 *
 * Результаты: app/build/reports/preview/fox-poses/. С переменной окружения
 * NEW_YEAR_ANIMATION_PREVIEW тест дополнительно раскладывает на PNG цикл галопа
 * и долгий сон с дыханием и подрагиванием уха.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FoxPreviewTest {

    private lateinit var fox: Fox

    @Before
    fun setUp() {
        fox = Fox().apply { resize(Stage(Stage.DESIGN_WIDTH, Stage.DESIGN_HEIGHT)) }
    }

    @Test
    fun rendersKeyPoses() {
        val output = File(OUTPUT_DIR).apply { mkdirs() }
        val poses = listOf(
            // Первый забег идёт слева направо: фигура без зеркального отражения.
            "1_running_from_left" to firstMoment { it.mode == Fox.Mode.RUNNING_IN && it.fromLeft },
            // Следующий визит — справа налево: та же фигура зеркально.
            "2_running_from_right" to firstMoment { it.mode == Fox.Mode.RUNNING_IN && !it.fromLeft },
            // Побег через открытый снег слева от ёлки.
            "3_running_out" to firstMoment { it.mode == Fox.Mode.RUNNING_OUT && it.x in 100f..150f },
            // Сон в спокойной фазе.
            "4_sleeping" to firstMoment { it.mode == Fox.Mode.SLEEPING } + 10f,
            // Сон в момент подрагивания уха: всплеск приходится на (t + 3.2) mod 7 ≈ 0.22.
            "5_ear_twitch" to firstMoment { state, t ->
                state.mode == Fox.Mode.SLEEPING && (t + Fox.TWITCH_OFFSET) % Fox.TWITCH_PERIOD in 0.2f..0.25f
            },
        )

        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            for ((name, t) in poses) {
                val state = fox.stateAt(t)
                assertTrue("В момент $t лисёнок должен быть на поляне", state != null)
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - state!!.x, ANCHOR_Y / POSE_SCALE - state.y)
                fox.draw(canvas, t)
                canvas.restore()
                val target = File(output, "$name.png")
                target.outputStream().use { stream ->
                    assertTrue("Не удалось записать позу $name", bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                }
                assertTrue("Кадр $name не записался", target.length() > 0L)
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Цикл галопа и долгий сон. Запускается только с NEW_YEAR_ANIMATION_PREVIEW=1. */
    @Test
    fun exportsAnimations() {
        assumeTrue("Для экспорта установите NEW_YEAR_ANIMATION_PREVIEW=1", System.getenv("NEW_YEAR_ANIMATION_PREVIEW") == "1")

        val output = File(OUTPUT_DIR).apply { mkdirs() }
        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            fun renderAt(t: Float, target: File) {
                val state = fox.stateAt(t)!!
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - state.x, ANCHOR_Y / POSE_SCALE - state.y)
                fox.draw(canvas, t)
                canvas.restore()
                target.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            }

            // Полтора цикла галопа: шаги лап, подскоки и волна хвоста.
            val runStart = firstMoment { it.mode == Fox.Mode.RUNNING_IN } + 0.4f
            val frameCount = (RUN_EXPORT_SECONDS / RUN_EXPORT_STEP).toInt()
            for (frame in 0 until frameCount) {
                renderAt(runStart + frame * RUN_EXPORT_STEP, File(output, "run-%02d.png".format(frame)))
            }

            // Восемь секунд сна: два дыхания и одно подрагивание уха.
            val sleepStart = firstMoment { it.mode == Fox.Mode.SLEEPING } + 20f
            val sleepCount = (SLEEP_EXPORT_SECONDS / SLEEP_EXPORT_STEP).toInt()
            for (frame in 0 until sleepCount) {
                renderAt(sleepStart + frame * SLEEP_EXPORT_STEP, File(output, "sleep-%02d.png".format(frame)))
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Первый момент времени сцены, когда лисёнок в нужном состоянии. */
    private fun firstMoment(condition: (Fox.State) -> Boolean): Float = firstMoment { state, _ -> condition(state) }

    private fun firstMoment(condition: (Fox.State, Float) -> Boolean): Float {
        var t = 0f
        while (t < SEARCH_SECONDS) {
            fox.stateAt(t)?.let { if (condition(it, t)) return t }
            t += SEARCH_STEP
        }
        error("За первые $SEARCH_SECONDS секунд не найден подходящий момент")
    }

    private companion object {
        const val OUTPUT_DIR = "build/reports/preview/fox-poses"
        const val POSE_WIDTH = 900
        const val POSE_HEIGHT = 700
        const val POSE_SCALE = 3f
        const val ANCHOR_X = POSE_WIDTH * 0.5f
        const val ANCHOR_Y = POSE_HEIGHT * 0.9f

        /** Три визита лисёнка: их хватает, чтобы встретить забег с обеих сторон и побег. */
        const val SEARCH_SECONDS = 700f
        const val SEARCH_STEP = 0.05f

        const val RUN_EXPORT_SECONDS = 0.7f
        const val RUN_EXPORT_STEP = 1f / 24f
        const val SLEEP_EXPORT_SECONDS = 8f
        const val SLEEP_EXPORT_STEP = 0.5f
    }
}
