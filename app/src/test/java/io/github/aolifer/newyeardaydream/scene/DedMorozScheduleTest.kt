package io.github.aolifer.newyeardaydream.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Расписание проходов Деда Мороза: пауза, направление, движение внутри прохода. */
class DedMorozScheduleTest {

    private val left = -100f
    private val right = 2020f

    @Test
    fun hiddenDuringFirstPause() {
        for (t in floatArrayOf(0f, 30f, 60f, 119.99f)) {
            assertNull("В момент $t Деда Мороза на поляне быть не должно", DedMoroz.positionAt(t, left, right))
        }
    }

    @Test
    fun firstWalkGoesLeftToRight() {
        assertEquals(left, DedMoroz.positionAt(DedMoroz.PAUSE_SECONDS, left, right)!!, 0.001f)
        assertEquals((left + right) / 2f, DedMoroz.positionAt(DedMoroz.PAUSE_SECONDS + DedMoroz.WALK_SECONDS / 2f, left, right)!!, 0.001f)
        assertEquals(right, DedMoroz.positionAt(DedMoroz.CYCLE_SECONDS - 0.001f, left, right)!!, 0.1f)
    }

    @Test
    fun walkIsSmoothAndMonotonic() {
        var previous = DedMoroz.positionAt(DedMoroz.PAUSE_SECONDS, left, right)!!
        val step = DedMoroz.WALK_SECONDS / 40f
        var t = DedMoroz.PAUSE_SECONDS + step
        while (t < DedMoroz.CYCLE_SECONDS) {
            val current = DedMoroz.positionAt(t, left, right)!!
            assertTrue("На проходе Дед Мороз не должен пятиться (t=$t)", current > previous)
            previous = current
            t += step
        }
    }

    @Test
    fun secondWalkGoesRightToLeft() {
        val secondWalkStart = DedMoroz.CYCLE_SECONDS + DedMoroz.PAUSE_SECONDS
        assertEquals(right, DedMoroz.positionAt(secondWalkStart, left, right)!!, 0.001f)
        assertTrue(
            "К концу второго прохода Дед Мороз должен быть у левого края",
            DedMoroz.positionAt(DedMoroz.CYCLE_SECONDS * 2f - 0.001f, left, right)!! < left + 1f,
        )
    }

    @Test
    fun directionAlternatesEveryWalk() {
        // Каждый проход начинается у своего края: чётные — у левого, нечётные — у правого.
        fun walkStart(walk: Int) = DedMoroz.positionAt(DedMoroz.CYCLE_SECONDS * walk + DedMoroz.PAUSE_SECONDS, left, right)!!
        assertEquals(left, walkStart(0), 0.001f)
        assertEquals(right, walkStart(1), 0.001f)
        assertEquals(left, walkStart(2), 0.001f)
        assertEquals(right, walkStart(3), 0.001f)
    }

    @Test
    fun hiddenBetweenWalks() {
        assertNull(DedMoroz.positionAt(DedMoroz.CYCLE_SECONDS + 60f, left, right))
        assertNull(DedMoroz.positionAt(DedMoroz.CYCLE_SECONDS * 3f + 119f, left, right))
    }
}
