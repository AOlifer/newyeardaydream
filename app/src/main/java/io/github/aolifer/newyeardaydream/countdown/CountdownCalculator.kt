package io.github.aolifer.newyeardaydream.countdown

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** Этап, в котором находится отсчёт. */
enum class CountdownPhase {

    /** Идёт отсчёт до полуночи 1 января. */
    WAITING,

    /** Праздник наступил — показываем поздравление и салют. */
    CELEBRATING,
}

/**
 * Снимок отсчёта для конкретного момента времени.
 *
 * В этапе [CountdownPhase.WAITING] заполнены остатки времени, в этапе [CountdownPhase.CELEBRATING] они равны нулю.
 * Поле [year] — год, к которому идёт отсчёт, либо год, который уже наступил.
 */
data class CountdownState(
    val phase: CountdownPhase,
    val year: Int,
    val days: Int = 0,
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0,
) {
    /** Всего секунд до праздника; ноль, если праздник уже наступил. */
    val totalSeconds: Long
        get() = days * SECONDS_PER_DAY + hours * SECONDS_PER_HOUR + minutes * SECONDS_PER_MINUTE + seconds.toLong()

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
        const val SECONDS_PER_HOUR = 60 * SECONDS_PER_MINUTE
        const val SECONDS_PER_DAY = 24 * SECONDS_PER_HOUR
    }
}

/**
 * Считает, сколько осталось до Нового года в местном времени.
 *
 * С 1 по 7 января включительно включается праздничный режим, а 8 января отсчёт начинается заново —
 * до следующего года.
 */
object CountdownCalculator {

    /** Сколько суток после 1 января продолжается праздничный режим. */
    const val CELEBRATION_DAYS = 7

    private const val MILLIS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 60 * SECONDS_PER_MINUTE
    private const val SECONDS_PER_DAY = 24 * SECONDS_PER_HOUR

    /** Состояние отсчёта для момента [nowMillis] в часовом поясе [zone]. */
    fun compute(nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): CountdownState {
        val currentYear = calendar(nowMillis, zone).get(Calendar.YEAR)
        val yearStart = startOfYear(currentYear, zone)
        val celebrationEnd = addDays(yearStart, CELEBRATION_DAYS, zone)

        return if (nowMillis >= yearStart && nowMillis < celebrationEnd) {
            CountdownState(CountdownPhase.CELEBRATING, currentYear)
        } else {
            val left = remainingSeconds(startOfYear(currentYear + 1, zone) - nowMillis)
            CountdownState(
                phase = CountdownPhase.WAITING,
                year = currentYear + 1,
                days = (left / SECONDS_PER_DAY).toInt(),
                hours = (left % SECONDS_PER_DAY / SECONDS_PER_HOUR).toInt(),
                minutes = (left % SECONDS_PER_HOUR / SECONDS_PER_MINUTE).toInt(),
                seconds = (left % SECONDS_PER_MINUTE).toInt(),
            )
        }
    }

    /** Момент полуночи 1 января года [year] в поясе [zone]. */
    fun startOfYear(year: Int, zone: TimeZone): Long {
        val cal = GregorianCalendar(zone, Locale.US)
        cal.clear()
        cal.set(year, Calendar.JANUARY, 1, 0, 0, 0)
        return cal.timeInMillis
    }

    /**
     * Сколько секунд остаётся. Остаток округляется вверх, чтобы счётчик дошёл до нуля ровно
     * в момент праздника, а не за долю секунды до него.
     */
    internal fun remainingSeconds(remainingMillis: Long): Long =
        if (remainingMillis <= 0) 0 else (remainingMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND

    private fun calendar(timeMillis: Long, zone: TimeZone): GregorianCalendar =
        GregorianCalendar(zone, Locale.US).apply { timeInMillis = timeMillis }

    /** Прибавляет сутки календарём, а не числом миллисекунд: так переход летнего времени не сдвинет границу. */
    private fun addDays(timeMillis: Long, days: Int, zone: TimeZone): Long {
        val cal = calendar(timeMillis, zone)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return cal.timeInMillis
    }
}
