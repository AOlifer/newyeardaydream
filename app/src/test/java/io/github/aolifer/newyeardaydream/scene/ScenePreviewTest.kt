package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import io.github.aolifer.newyeardaydream.countdown.TimeSource
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * Рендерит ключевые моменты сцены в PNG: app/build/reports/preview/.
 *
 * Это не сравнение «пиксель в пиксель», а способ увидеть картинку без телевизора:
 * после правок в рисовании достаточно запустить тест и открыть файлы.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScenePreviewTest {

    private data class Frame(
        val name: String,
        val nowMillis: Long,
        val width: Int = FULL_HD_WIDTH,
        val height: Int = FULL_HD_HEIGHT,
        val warmUpFromSeconds: Float = 0f,
        val warmUpSeconds: Float = WARM_UP_SECONDS,
    )

    private val moscow = TimeZone.getTimeZone("Europe/Moscow")

    @Test
    fun rendersKeyMoments() {
        val output = File(OUTPUT_DIR).apply { mkdirs() }
        val frames = listOf(
            Frame("1_month_before", at(2026, Calendar.DECEMBER, 1, 12)),
            Frame("2_last_minute", at(2026, Calendar.DECEMBER, 31, 23, 59, 15)),
            Frame("3_last_seconds", at(2026, Calendar.DECEMBER, 31, 23, 59, 57)),
            Frame("4_celebration", at(2027, Calendar.JANUARY, 1, 0, 0, 20)),
            // Экран 4:3: проверяем, что всё важное осталось в кадре.
            Frame("5_screen_4x3", at(2026, Calendar.DECEMBER, 1, 12), width = 1440),
            // Дед Мороз проходит перед снеговиком: t = пауза + путь до x=810 при ходе слева направо.
            // Прогрев короткий — снег и так распределён по кадру равномерно с первого кадра.
            Frame(
                "6_ded_moroz",
                at(2026, Calendar.DECEMBER, 1, 12),
                warmUpFromSeconds = DED_MOROZ_WARM_UP_FROM,
                warmUpSeconds = DED_MOROZ_WARM_UP_TO,
            ),
            // Лисёнок спит под ёлочкой: t = пауза 25 c + забег 5 c + минута сна.
            Frame(
                "7_fox_sleeping",
                at(2026, Calendar.DECEMBER, 1, 12),
                warmUpFromSeconds = FOX_SLEEP_WARM_UP_FROM,
                warmUpSeconds = FOX_SLEEP_WARM_UP_TO,
            ),
            // Лисёнок убегает вправо мимо детей; заодно проверяем соседство с Дедом Морозом.
            Frame(
                "8_fox_running",
                at(2026, Calendar.DECEMBER, 1, 12),
                warmUpFromSeconds = FOX_RUN_WARM_UP_FROM,
                warmUpSeconds = FOX_RUN_WARM_UP_TO,
            ),
        )

        for (frame in frames) {
            val file = File(output, "${frame.name}.png")
            render(frame, file)
            assertTrue("Кадр ${frame.name} не записался", file.length() > 0)
        }
    }

    /** Прокручивает анимацию несколько секунд — чтобы снег разлетелся и салют успел запуститься — и сохраняет последний кадр. */
    private fun render(frame: Frame, target: File) {
        val context = RuntimeEnvironment.getApplication()
        val scene = NewYearScene(context).apply { timeSource = TimeSource { frame.nowMillis } }
        scene.resize(frame.width, frame.height)

        val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        var t = frame.warmUpFromSeconds
        while (t < frame.warmUpSeconds) {
            scene.draw(canvas, t, FRAME_SECONDS)
            t += FRAME_SECONDS
        }
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    /** Момент времени в московском поясе. */
    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0, second: Int = 0): Long =
        GregorianCalendar(moscow, Locale.US).apply {
            clear()
            set(year, month, day, hour, minute, second)
        }.timeInMillis

    private companion object {
        const val OUTPUT_DIR = "build/reports/preview"
        const val FULL_HD_WIDTH = 1920
        const val FULL_HD_HEIGHT = 1080
        const val FRAME_SECONDS = 1f / 30f
        const val WARM_UP_SECONDS = 12f

        // Дед Мороз у снеговика (x=810): пауза 120 с плюс путь до снеговика при ходе слева направо.
        const val DED_MOROZ_WARM_UP_FROM = 140.7f
        const val DED_MOROZ_WARM_UP_TO = 141.7f

        // Лисёнок спит под ёлочкой: пауза 25 c, забег 5 c, минута сна от 30-й секунды.
        const val FOX_SLEEP_WARM_UP_FROM = 89f
        const val FOX_SLEEP_WARM_UP_TO = 90.5f

        // Лисёнок убегает вправо (с 150-й секунды): к концу окна он у x≈900, перед снеговиком.
        const val FOX_RUN_WARM_UP_FROM = 150.65f
        const val FOX_RUN_WARM_UP_TO = 151.7f
    }
}
