package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Проверка фигуры лисёнка: позы бега и сна крупным планом, оба направления забега.
 *
 * Результаты: app/build/reports/preview/fox-poses/. С переменной окружения
 * NEW_YEAR_ANIMATION_PREVIEW тест дополнительно раскладывает на PNG один цикл
 * галопа и долгий сон с дыханием и подрагиванием уха.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FoxPreviewTest {

    @Test
    fun rendersKeyPoses() {
        val output = File(OUTPUT_DIR).apply { mkdirs() }
        val fox = Fox()
        fox.resize(Stage(Stage.DESIGN_WIDTH, Stage.DESIGN_HEIGHT))

        val poses = listOf(
            // Середина забега слева направо — нарисованная фигура без зеркального отражения.
            "1_running_left" to Fox.HIDDEN_SECONDS + 1.8f,
            // Тот же забег, но из-за правого края: фигура отражается.
            "2_running_right" to Fox.CYCLE_SECONDS + Fox.HIDDEN_SECONDS + 1.8f,
            // Побег в правую сторону: между ёлочкой и краем экрана.
            "3_running_out" to Fox.CYCLE_SECONDS - 1.5f,
            // Сон под ёлочкой в спокойной фазе.
            "4_sleeping" to 90f,
            // Сон в момент подрагивания уха (всплеск приходится на t≈88.05).
            "5_ear_twitch" to 88.05f,
        )

        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            for ((name, t) in poses) {
                assertNotNull("В момент $t лисёнок должен быть на поляне", Fox.stateAt(t, WALK_LEFT, WALK_RIGHT))
                val state = Fox.stateAt(t, WALK_LEFT, WALK_RIGHT)!!
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - state.x, ANCHOR_Y / POSE_SCALE - Fox.DEFAULT_GROUND_Y)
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
        val fox = Fox()
        fox.resize(Stage(Stage.DESIGN_WIDTH, Stage.DESIGN_HEIGHT))
        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            fun renderAt(t: Float, target: File) {
                val state = Fox.stateAt(t, WALK_LEFT, WALK_RIGHT)!!
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - state.x, ANCHOR_Y / POSE_SCALE - Fox.DEFAULT_GROUND_Y)
                fox.draw(canvas, t)
                canvas.restore()
                target.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            }

            // Полтора цикла галопа: шаги лап, подскоки и волна хвоста.
            val frameCount = (RUN_EXPORT_SECONDS / RUN_EXPORT_STEP).toInt()
            for (frame in 0 until frameCount) {
                renderAt(Fox.HIDDEN_SECONDS + 0.6f + frame * RUN_EXPORT_STEP, File(output, "run-%02d.png".format(frame)))
            }

            // Восемь секунд сна: два дыхания и одно подрагивание уха.
            val sleepCount = (SLEEP_EXPORT_SECONDS / SLEEP_EXPORT_STEP).toInt()
            for (frame in 0 until sleepCount) {
                renderAt(85f + frame * SLEEP_EXPORT_STEP, File(output, "sleep-%02d.png".format(frame)))
            }
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val OUTPUT_DIR = "build/reports/preview/fox-poses"
        const val POSE_WIDTH = 900
        const val POSE_HEIGHT = 700
        const val POSE_SCALE = 3f
        const val ANCHOR_X = POSE_WIDTH * 0.5f
        const val ANCHOR_Y = POSE_HEIGHT * 0.9f

        const val RUN_EXPORT_SECONDS = 0.7f
        const val RUN_EXPORT_STEP = 1f / 24f
        const val SLEEP_EXPORT_SECONDS = 8f
        const val SLEEP_EXPORT_STEP = 0.5f

        // Stage 1920×1080: walkLeft/walkRight после Fox.resize.
        const val WALK_LEFT = -Fox.OFF_SCREEN_MARGIN
        const val WALK_RIGHT = Stage.DESIGN_WIDTH + Fox.OFF_SCREEN_MARGIN
    }
}
