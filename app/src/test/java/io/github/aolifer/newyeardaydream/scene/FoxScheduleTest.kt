package io.github.aolifer.newyeardaydream.scene

import io.github.aolifer.newyeardaydream.scene.Fox.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Расписание лисёнка: паузы, забеги к ёлочке, сон и побеги в противоположную сторону. */
class FoxScheduleTest {

    private val left = -140f
    private val right = 2060f

    @Test
    fun hiddenAtStartAndBetweenVisits() {
        for (t in floatArrayOf(0f, 12f, 24.9f)) {
            assertNull("В момент $t лисёнка на поляне быть не должно", Fox.stateAt(t, left, right))
        }
        assertNull("Между визитами лисёнок отдыхает за кадром", Fox.stateAt(Fox.CYCLE_SECONDS + 10f, left, right))
        assertNull(Fox.stateAt(Fox.CYCLE_SECONDS * 2f + 24f, left, right))
    }

    @Test
    fun firstVisitComesFromLeftAndLeavesRight() {
        val start = Fox.stateAt(Fox.HIDDEN_SECONDS, left, right)!!
        assertEquals(Mode.RUNNING_IN, start.mode)
        assertEquals(left, start.x, 0.001f)
        assertTrue("Первый забег — слева направо", start.fromLeft)

        val sleep = Fox.stateAt(Fox.HIDDEN_SECONDS + Fox.RUN_SECONDS + 60f, left, right)!!
        assertEquals(Mode.SLEEPING, sleep.mode)
        assertEquals("Спит под ёлочкой, у ствола", Fox.BED_X, sleep.x, 0.001f)

        val end = Fox.stateAt(Fox.CYCLE_SECONDS - 0.01f, left, right)!!
        assertEquals(Mode.RUNNING_OUT, end.mode)
        assertTrue("Убегает в правую сторону экрана", end.x > right - 1f)
    }

    @Test
    fun secondVisitComesFromRightAndLeavesLeft() {
        val base = Fox.CYCLE_SECONDS
        val start = Fox.stateAt(base + Fox.HIDDEN_SECONDS, left, right)!!
        assertTrue("Второй забег — справа налево", !start.fromLeft)
        assertEquals(right, start.x, 0.001f)

        val sleep = Fox.stateAt(base + Fox.HIDDEN_SECONDS + Fox.RUN_SECONDS + 60f, left, right)!!
        assertEquals("И во второй раз спит под той же ёлочкой", Fox.BED_X, sleep.x, 0.001f)

        val end = Fox.stateAt(base * 2f - 0.01f, left, right)!!
        assertTrue("Теперь убегает в левую сторону экрана", end.x < left + 1f)
    }

    @Test
    fun runsAreSmoothAndReachTheBed() {
        var previous = Fox.stateAt(Fox.HIDDEN_SECONDS, left, right)!!.x
        var t = Fox.HIDDEN_SECONDS + 0.2f
        while (t < Fox.HIDDEN_SECONDS + Fox.RUN_SECONDS) {
            val current = Fox.stateAt(t, left, right)!!.x
            assertTrue("Лисёнок не должен пятиться на забеге (t=$t)", current >= previous - 0.001f)
            previous = current
            t += 0.2f
        }
        // Замер обрывается чуть раньше конца забега, а финиш сглажен — допуск 5 пикселей.
        assertEquals("К концу забега лисёнок у ёлочки", Fox.BED_X, previous, 5f)
    }

    @Test
    fun sleepHoldsTheSpot() {
        var t = Fox.HIDDEN_SECONDS + Fox.RUN_SECONDS
        while (t < Fox.HIDDEN_SECONDS + Fox.RUN_SECONDS + Fox.SLEEP_SECONDS) {
            val state = Fox.stateAt(t, left, right)!!
            assertEquals(Mode.SLEEPING, state.mode)
            assertEquals(Fox.BED_X, state.x, 0.001f)
            t += 17f
        }
    }
}
