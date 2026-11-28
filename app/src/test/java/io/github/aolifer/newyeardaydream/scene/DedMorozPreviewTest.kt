package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Проверка фигуры Деда Мороза: ключевые фазы шага крупным планом и оба направления прохода.
 *
 * Результаты: app/build/reports/preview/ded-moroz-poses/. С переменной окружения
 * NEW_YEAR_ANIMATION_PREVIEW тест дополнительно раскладывает на PNG целый шаг и серию
 * кадров сцены с проходом через поляну — так удобно проверять походку без телевизора.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DedMorozPreviewTest {

    @Test
    fun rendersWalkPoses() {
        val output = File(OUTPUT_DIR).apply { mkdirs() }
        val dedMoroz = DedMoroz()
        dedMoroz.resize(Stage(Stage.DESIGN_WIDTH, Stage.DESIGN_HEIGHT))

        // Четверть цикла шага: позы «ступни вместе», «широкий шаг» и промежуточные.
        val quarterStride = (TAU / DedMoroz.STRIDE_OMEGA) / 4f
        val poses = listOf(
            "1_stride_start" to DedMoroz.PAUSE_SECONDS,
            "2_stride_quarter" to DedMoroz.PAUSE_SECONDS + quarterStride,
            "3_stride_half" to DedMoroz.PAUSE_SECONDS + 2f * quarterStride,
            "4_stride_three_quarters" to DedMoroz.PAUSE_SECONDS + 3f * quarterStride,
            "5_walking_left" to DedMoroz.CYCLE_SECONDS + DedMoroz.PAUSE_SECONDS + DedMoroz.WALK_SECONDS / 2f,
        )

        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            for ((name, t) in poses) {
                assertNotNull("В момент $t Дед Мороз должен быть на поляне", DedMoroz.positionAt(t, WALK_LEFT, WALK_RIGHT))
                val x = DedMoroz.positionAt(t, WALK_LEFT, WALK_RIGHT)!!
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - x, ANCHOR_Y / POSE_SCALE - DedMoroz.DEFAULT_GROUND_Y)
                dedMoroz.draw(canvas, t)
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

    /** Кадры походки и прохода через всю сцену. Запускается только с NEW_YEAR_ANIMATION_PREVIEW=1. */
    @Test
    fun exportsWalkAnimation() {
        assumeTrue("Для экспорта установите NEW_YEAR_ANIMATION_PREVIEW=1", System.getenv("NEW_YEAR_ANIMATION_PREVIEW") == "1")

        val output = File(OUTPUT_DIR).apply { mkdirs() }
        renderStrideFrames(output)
        renderSceneFrames(output)
    }

    /** Полтора цикла шага: достаточно, чтобы увидеть чередование ног и покачивание. */
    private fun renderStrideFrames(output: File) {
        val dedMoroz = DedMoroz()
        dedMoroz.resize(Stage(Stage.DESIGN_WIDTH, Stage.DESIGN_HEIGHT))
        val bitmap = Bitmap.createBitmap(POSE_WIDTH, POSE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strideSeconds = TAU / DedMoroz.STRIDE_OMEGA
        try {
            val frameCount = (STRIDE_EXPORT_SECONDS / STRIDE_EXPORT_STEP).toInt()
            for (frame in 0 until frameCount) {
                val t = DedMoroz.PAUSE_SECONDS + frame * STRIDE_EXPORT_STEP
                val x = DedMoroz.positionAt(t, WALK_LEFT, WALK_RIGHT)!!
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(POSE_SCALE, POSE_SCALE)
                canvas.translate(ANCHOR_X / POSE_SCALE - x, ANCHOR_Y / POSE_SCALE - DedMoroz.DEFAULT_GROUND_Y)
                dedMoroz.draw(canvas, t)
                canvas.restore()
                val target = File(output, "stride-%02d.png".format(frame))
                target.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Проход через сцену слева направо: восемь моментов от края до края. */
    private fun renderSceneFrames(output: File) {
        val scene = NewYearScene(RuntimeEnvironment.getApplication())
        scene.resize(Stage.DESIGN_WIDTH.toInt(), Stage.DESIGN_HEIGHT.toInt())
        val bitmap = Bitmap.createBitmap(SCENE_WIDTH, SCENE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            val frameCount = 8
            for (frame in 0 until frameCount) {
                val share = (frame + 0.5f) / frameCount
                val t = DedMoroz.PAUSE_SECONDS + DedMoroz.WALK_SECONDS * share
                bitmap.eraseColor(Palette.SKY_TOP)
                canvas.save()
                canvas.scale(SCENE_SCALE, SCENE_SCALE)
                scene.draw(canvas, t, FRAME_SECONDS)
                canvas.restore()
                val target = File(output, "scene-%02d.png".format(frame))
                target.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val OUTPUT_DIR = "build/reports/preview/ded-moroz-poses"
        const val POSE_WIDTH = 860
        const val POSE_HEIGHT = 840
        const val POSE_SCALE = 1.5f
        const val ANCHOR_X = POSE_WIDTH * 0.45f
        const val ANCHOR_Y = POSE_HEIGHT * 0.9f

        const val SCENE_WIDTH = 960
        const val SCENE_HEIGHT = 540
        const val SCENE_SCALE = 0.5f
        const val FRAME_SECONDS = 1f / 30f

        const val STRIDE_EXPORT_SECONDS = 1.9f
        const val STRIDE_EXPORT_STEP = 1f / 12f

        // Stage 1920×1080: walkLeft/walkRight после resize(DedMoroz).
        const val WALK_LEFT = -DedMoroz.OFF_SCREEN_MARGIN
        const val WALK_RIGHT = Stage.DESIGN_WIDTH + DedMoroz.OFF_SCREEN_MARGIN
    }
}
