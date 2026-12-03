package io.github.aolifer.newyeardaydream.countdown

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

class CountdownCalculatorTest {

    private val moscow = TimeZone.getTimeZone("Europe/Moscow")

    /** Момент времени в московском поясе. */
    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
        second: Int = 0,
        millis: Int = 0,
    ): Long = GregorianCalendar(moscow, Locale.US).apply {
        clear()
        set(year, month, day, hour, minute, second)
        set(Calendar.MILLISECOND, millis)
    }.timeInMillis

    @Test
    fun `за месяц до праздника отсчитывает все четыре величины`() {
        val state = CountdownCalculator.compute(at(2026, Calendar.DECEMBER, 1, 12, 30, 15), moscow)

        assertEquals(CountdownPhase.WAITING, state.phase)
        assertEquals(2027, state.year)
        assertEquals(30, state.days)
        assertEquals(11, state.hours)
        assertEquals(29, state.minutes)
        assertEquals(45, state.seconds)
    }

    @Test
    fun `в последний день плитка дней обнуляется`() {
        // До полуночи 45 секунд: ни дней, ни часов, ни минут.
        val state = CountdownCalculator.compute(at(2026, Calendar.DECEMBER, 31, 23, 59, 15), moscow)

        assertEquals(0, state.days)
        assertEquals(0, state.hours)
        assertEquals(0, state.minutes)
        assertEquals(45, state.seconds)
        assertEquals(45, state.totalSeconds)
    }

    @Test
    fun `неполная секунда считается целой чтобы ноль наступил ровно в полночь`() {
        val state = CountdownCalculator.compute(at(2026, Calendar.DECEMBER, 31, 23, 59, 59, 500), moscow)

        assertEquals(1, state.totalSeconds)
        assertEquals(1, state.seconds)
        assertEquals(0, state.minutes)
    }

    @Test
    fun `ровно в полночь включается праздничный режим`() {
        val state = CountdownCalculator.compute(at(2027, Calendar.JANUARY, 1), moscow)

        assertEquals(CountdownPhase.CELEBRATING, state.phase)
        assertEquals(2027, state.year)
        assertEquals(0, state.totalSeconds)
    }

    @Test
    fun `праздничный режим длится семь суток`() {
        val lastMoment = CountdownCalculator.compute(at(2027, Calendar.JANUARY, 7, 23, 59, 59), moscow)
        val nextMoment = CountdownCalculator.compute(at(2027, Calendar.JANUARY, 8), moscow)

        assertEquals(CountdownPhase.CELEBRATING, lastMoment.phase)
        assertEquals(2027, lastMoment.year)
        assertEquals(CountdownPhase.WAITING, nextMoment.phase)
        assertEquals(2028, nextMoment.year)
    }

    @Test
    fun `после праздников считает до следующего года`() {
        val state = CountdownCalculator.compute(at(2027, Calendar.FEBRUARY, 1, 10), moscow)

        assertEquals(CountdownPhase.WAITING, state.phase)
        assertEquals(2028, state.year)
        assertEquals(333, state.days)
        assertEquals(14, state.hours)
    }

    @Test
    fun `отсчёт зависит от часового пояса устройства`() {
        // 31 декабря 23:30 по Москве — в Токио в этот момент уже 1 января 05:30.
        val instant = at(2026, Calendar.DECEMBER, 31, 23, 30)

        val inMoscow = CountdownCalculator.compute(instant, moscow)
        val inTokyo = CountdownCalculator.compute(instant, TimeZone.getTimeZone("Asia/Tokyo"))

        assertEquals(CountdownPhase.WAITING, inMoscow.phase)
        assertEquals(30, inMoscow.minutes)
        assertEquals(CountdownPhase.CELEBRATING, inTokyo.phase)
        assertEquals(2027, inTokyo.year)
    }

    @Test
    fun `демо-часы показывают последние секунды и праздник`() {
        val leadSeconds = 10L
        val justBefore = CountdownCalculator.compute(DemoTimeSource.secondsBeforeNewYear(leadSeconds, moscow).nowMillis(), moscow)
        val justAfter = CountdownCalculator.compute(DemoTimeSource.celebrating(moscow).nowMillis(), moscow)

        assertEquals(CountdownPhase.WAITING, justBefore.phase)
        assertEquals(leadSeconds, justBefore.totalSeconds)
        assertEquals(CountdownPhase.CELEBRATING, justAfter.phase)
    }
}
