package io.github.aolifer.newyeardaydream.countdown

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** Источник «сейчас» для сцены. Настоящие часы или демо-вариант, сдвинутый к празднику. */
fun interface TimeSource {
    fun nowMillis(): Long
}

/** Системные часы устройства. */
object SystemTimeSource : TimeSource {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/**
 * Демо-часы: идут с настоящей скоростью, но «сейчас» сдвинуто относительно праздника.
 * Нужны, чтобы показать последние секунды отсчёта или салют, не дожидаясь 31 декабря.
 */
class DemoTimeSource private constructor(private val offsetMillis: Long) : TimeSource {

    override fun nowMillis(): Long = System.currentTimeMillis() + offsetMillis

    companion object {

        private const val MILLIS_PER_SECOND = 1000L
        private const val MILLIS_PER_HOUR = 60L * 60 * MILLIS_PER_SECOND

        /** Часы, на которых до Нового года остаётся [leadSeconds] секунд. */
        fun secondsBeforeNewYear(leadSeconds: Long, zone: TimeZone = TimeZone.getDefault()): DemoTimeSource {
            val target = CountdownCalculator.startOfYear(currentYear(zone) + 1, zone)
            return DemoTimeSource(target - System.currentTimeMillis() - leadSeconds * MILLIS_PER_SECOND)
        }

        /** Часы, на которых Новый год наступил час назад. */
        fun celebrating(zone: TimeZone = TimeZone.getDefault()): DemoTimeSource {
            val newYearStart = CountdownCalculator.startOfYear(currentYear(zone), zone) + MILLIS_PER_HOUR
            return DemoTimeSource(newYearStart - System.currentTimeMillis())
        }

        private fun currentYear(zone: TimeZone): Int =
            GregorianCalendar(zone, Locale.US).apply { timeInMillis = System.currentTimeMillis() }
                .get(Calendar.YEAR)
    }
}
