package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import io.github.aolifer.newyeardaydream.countdown.TimeSource
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.awt.image.BufferedImage
import java.io.Closeable
import java.io.File
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode
import javax.imageio.stream.FileImageOutputStream

/**
 * Проверка поз детей и необязательное анимированное превью настоящей Android Canvas сцены.
 *
 * PowerShell:
 * $env:NEW_YEAR_ANIMATION_PREVIEW = "1"
 * .\gradlew.bat :app:testDebugUnitTest --tests "*ChildrenPreviewTest" --rerun-tasks
 *
 * Результаты: app/build/reports/preview/children-*.gif и children-closeup-*.png.
 * Долгий GIF-экспорт без переменной окружения пропускается; четыре позы в children-poses/
 * рисуются при обычном запуске тестов, чтобы быстро проверить глаза без снега перед лицом.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChildrenPreviewTest {

    /** Быстрая проверка всех трёх пар век без снега, который мог бы закрыть лицо на снимке. */
    @Test
    fun rendersBlinkPoses() {
        val output = File("build/reports/preview/children-poses").apply { mkdirs() }
        val children = Children(RuntimeEnvironment.getApplication())
        val poses = listOf(
            "neutral" to 3f,
            "christina-blink" to 4.19f,
            "sasha-blink" to 6.69f,
            "vasilisa-blink" to 3.79f,
        )
        val bitmap = Bitmap.createBitmap(CLOSEUP_WIDTH, CLOSEUP_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            for ((name, t) in poses) {
                bitmap.eraseColor(Palette.HILL_NEAR)
                canvas.save()
                canvas.scale(CLOSEUP_SCALE, CLOSEUP_SCALE)
                canvas.translate(-CLOSEUP_LEFT, -CLOSEUP_TOP)
                children.draw(canvas, t)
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

    @Test
    fun exportsSceneAndCloseupAnimations() {
        assumeTrue("Для экспорта установите NEW_YEAR_ANIMATION_PREVIEW=1", System.getenv("NEW_YEAR_ANIMATION_PREVIEW") == "1")

        val output = File("build/reports/preview").apply { mkdirs() }
        val sceneGif = File(output, "children-scene.gif")
        val closeupGif = File(output, "children-closeup.gif")
        val neutralPng = File(output, "children-closeup-neutral.png")
        val blinkPng = File(output, "children-closeup-blink.png")
        val now = GregorianCalendar(TimeZone.getTimeZone("Europe/Moscow"), Locale.US).apply {
            clear()
            set(2026, Calendar.DECEMBER, 1, 12, 0, 0)
        }.timeInMillis
        val scene = NewYearScene(RuntimeEnvironment.getApplication()).apply {
            timeSource = TimeSource { now }
            resize(Stage.DESIGN_WIDTH.toInt(), Stage.DESIGN_HEIGHT.toInt())
        }

        // Одна Android bitmap, один массив пикселей и одно AWT-хранилище на оба ракурса.
        // getSubimage создаёт лишь представления того же растра, не копии кадров.
        val bitmap = Bitmap.createBitmap(SCENE_WIDTH, CLOSEUP_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(SCENE_WIDTH * CLOSEUP_HEIGHT)
        val backingImage = BufferedImage(SCENE_WIDTH, CLOSEUP_HEIGHT, BufferedImage.TYPE_INT_RGB)
        val sceneImage = backingImage.getSubimage(0, 0, SCENE_WIDTH, SCENE_HEIGHT)
        val closeupImage = backingImage.getSubimage(0, 0, CLOSEUP_WIDTH, CLOSEUP_HEIGHT)

        fun render(t: Float, dt: Float, closeup: Boolean, copyPixels: Boolean = true) {
            val width = if (closeup) CLOSEUP_WIDTH else SCENE_WIDTH
            val height = if (closeup) CLOSEUP_HEIGHT else SCENE_HEIGHT
            val scale = if (closeup) CLOSEUP_SCALE else SCENE_SCALE
            bitmap.eraseColor(Palette.SKY_TOP)
            canvas.save()
            canvas.clipRect(0, 0, width, height)
            canvas.scale(scale, scale)
            if (closeup) canvas.translate(-CLOSEUP_LEFT, -CLOSEUP_TOP)
            scene.draw(canvas, t, dt)
            canvas.restore()
            if (copyPixels) {
                bitmap.getPixels(pixels, 0, SCENE_WIDTH, 0, 0, width, height)
                backingImage.setRGB(0, 0, width, height, pixels, 0, SCENE_WIDTH)
            }
        }

        try {
            repeat(WARM_UP_FRAMES) { frame -> render(frame * FRAME_SECONDS, FRAME_SECONDS, closeup = false, copyPixels = false) }
            StreamingGif(sceneGif, sceneImage).use { sceneWriter ->
                StreamingGif(closeupGif, closeupImage).use { closeupWriter ->
                    repeat(FRAME_COUNT) { frame ->
                        val t = WARM_UP_SECONDS + frame * FRAME_SECONDS
                        render(t, FRAME_SECONDS, closeup = false)
                        sceneWriter.write(sceneImage)
                        // Второй ракурс того же момента не продвигает снег и частицы повторно.
                        render(t, 0f, closeup = true)
                        closeupWriter.write(closeupImage)
                        if (frame == 0) assertTrue("Не удалось записать нейтральный PNG", ImageIO.write(closeupImage, "png", neutralPng))
                        // t=4.20: Христина почти полностью закрывает глаза (пик в 4.19 с).
                        if (frame == BLINK_FRAME) assertTrue("Не удалось записать PNG моргания", ImageIO.write(closeupImage, "png", blinkPng))
                    }
                }
            }
            for (file in listOf(sceneGif, closeupGif, neutralPng, blinkPng)) {
                assertTrue("Превью ${file.name} не записалось", file.length() > 0L)
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Кадры сразу уходят на диск: коллекция изображений в памяти не накапливается. */
    private class StreamingGif(target: File, image: BufferedImage) : Closeable {
        private val writer = ImageIO.getImageWritersByFormatName("gif").asSequence().first()
        private val parameters = writer.defaultWriteParam
        private val output = FileImageOutputStream(target)
        private val metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image), parameters).apply {
            val root = getAsTree(GIF_METADATA_FORMAT) as IIOMetadataNode
            child(root, "GraphicControlExtension").apply {
                setAttribute("disposalMethod", "none")
                setAttribute("userInputFlag", "FALSE")
                setAttribute("transparentColorFlag", "FALSE")
                setAttribute("delayTime", GIF_DELAY_CENTISECONDS.toString())
                setAttribute("transparentColorIndex", "0")
            }
            child(root, "ApplicationExtensions").appendChild(IIOMetadataNode("ApplicationExtension").apply {
                setAttribute("applicationID", "NETSCAPE")
                setAttribute("authenticationCode", "2.0")
                userObject = byteArrayOf(1, 0, 0) // Бесконечный повтор.
            })
            setFromTree(GIF_METADATA_FORMAT, root)
        }

        init {
            writer.output = output
            writer.prepareWriteSequence(null)
        }

        fun write(image: BufferedImage) {
            writer.writeToSequence(IIOImage(image, null, metadata), parameters)
        }

        override fun close() {
            try {
                writer.endWriteSequence()
            } finally {
                try {
                    output.close()
                } finally {
                    writer.dispose()
                }
            }
        }

        private fun child(parent: IIOMetadataNode, name: String): IIOMetadataNode {
            for (index in 0 until parent.length) {
                val node = parent.item(index)
                if (node.nodeName == name) return node as IIOMetadataNode
            }
            return IIOMetadataNode(name).also(parent::appendChild)
        }
    }

    private companion object {
        const val SCENE_WIDTH = 960
        const val SCENE_HEIGHT = 540
        const val SCENE_SCALE = 0.5f
        const val CLOSEUP_WIDTH = 800
        const val CLOSEUP_HEIGHT = 742
        const val CLOSEUP_LEFT = 945f
        const val CLOSEUP_TOP = 620f
        const val CLOSEUP_SCALE = CLOSEUP_WIDTH / 410f
        const val FRAME_SECONDS = 1f / 20f
        const val FRAME_COUNT = 160
        const val WARM_UP_SECONDS = 3f
        const val WARM_UP_FRAMES = 60
        const val BLINK_FRAME = 24
        const val GIF_DELAY_CENTISECONDS = 5
        const val GIF_METADATA_FORMAT = "javax_imageio_gif_image_1.0"
    }
}
