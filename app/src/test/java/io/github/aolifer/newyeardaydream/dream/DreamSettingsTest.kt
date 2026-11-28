package io.github.aolifer.newyeardaydream.dream

import android.content.ComponentName
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Распознавание «наша ли заставка выбрана».
 *
 * Система записывает имя компонента в одной из двух форм, и на настоящем телевизоре
 * проверка по строкам однажды ответила «не выбрана» про выбранную заставку —
 * поэтому обе формы проверены явно.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class DreamSettingsTest {

    private val packageRoot = "io.github.aolifer.newyeardaydream"
    private val ours = ComponentName(packageRoot, "$packageRoot.dream.NewYearDreamService")

    @Test
    fun `имя в краткой форме`() {
        assertTrue(DreamSettings.isDreamSelected("$packageRoot/.dream.NewYearDreamService", ours))
    }

    @Test
    fun `имя в полной форме`() {
        assertTrue(DreamSettings.isDreamSelected("$packageRoot/$packageRoot.dream.NewYearDreamService", ours))
    }

    @Test
    fun `наша заставка среди нескольких выбранных`() {
        val list = "com.google.android.backdrop/.Backdrop:$packageRoot/.dream.NewYearDreamService"
        assertTrue(DreamSettings.isDreamSelected(list, ours))
    }

    @Test
    fun `чужая заставка не считается нашей`() {
        assertFalse(DreamSettings.isDreamSelected("com.android.dreams.basic/.Colors", ours))
        assertFalse(DreamSettings.isDreamSelected("other.app/.dream.NewYearDreamService", ours))
    }

    @Test
    fun `пустой список не считается выбранным`() {
        assertFalse(DreamSettings.isDreamSelected(null, ours))
        assertFalse(DreamSettings.isDreamSelected("", ours))
    }
}
