package io.github.aolifer.newyeardaydream

import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Формы множественного числа в подписях отсчёта.
 *
 * В русском три формы зависят от числа: «1 день», «2 дня», «5 дней» — и исключения на «11…14».
 * Дети такую ошибку замечают сразу, поэтому правила проверены явно.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "ru")
class PluralsTest {

    private val resources: Resources = RuntimeEnvironment.getApplication().resources

    @Test
    fun `дни согласуются с числом`() {
        assertEquals("день", days(1))
        assertEquals("дня", days(2))
        assertEquals("дня", days(4))
        assertEquals("дней", days(5))
        assertEquals("дней", days(11))
        assertEquals("дней", days(14))
        assertEquals("дней", days(20))
        assertEquals("день", days(21))
        assertEquals("дня", days(22))
        assertEquals("дней", days(25))
        assertEquals("дней", days(100))
    }

    @Test
    fun `часы минуты и секунды согласуются с числом`() {
        assertEquals("час", hours(1))
        assertEquals("часа", hours(2))
        assertEquals("часов", hours(5))
        assertEquals("часов", hours(12))
        assertEquals("час", hours(21))

        assertEquals("минута", minutes(1))
        assertEquals("минуты", minutes(2))
        assertEquals("минут", minutes(5))
        assertEquals("минут", minutes(10))
        assertEquals("минута", minutes(21))
        assertEquals("минуты", minutes(22))

        assertEquals("секунда", seconds(1))
        assertEquals("секунды", seconds(2))
        assertEquals("секунд", seconds(5))
        assertEquals("секунд", seconds(30))
        assertEquals("секунда", seconds(21))
        assertEquals("секунды", seconds(42))
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `в английском две формы`() {
        assertEquals("day", days(1))
        assertEquals("days", days(2))
        assertEquals("hour", hours(1))
        assertEquals("hours", hours(21))
        assertEquals("minute", minutes(1))
        assertEquals("second", seconds(1))
        assertEquals("seconds", seconds(0))
    }

    private fun days(amount: Int) = resources.getQuantityString(R.plurals.unit_days, amount, amount)
    private fun hours(amount: Int) = resources.getQuantityString(R.plurals.unit_hours, amount, amount)
    private fun minutes(amount: Int) = resources.getQuantityString(R.plurals.unit_minutes, amount, amount)
    private fun seconds(amount: Int) = resources.getQuantityString(R.plurals.unit_seconds, amount, amount)
}
