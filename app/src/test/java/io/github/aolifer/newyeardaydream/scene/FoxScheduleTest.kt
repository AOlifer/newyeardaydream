package io.github.aolifer.newyeardaydream.scene

import io.github.aolifer.newyeardaydream.scene.Fox.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Расписание лисёнка: паузы, чередование сторон, забег к месту сна и побег.
 *
 * Места сна проверяются против геометрии сцены: прямоугольников, в которых стоят
 * ёлка с подарками, снеговик, дети и домик, и линии ходьбы Деда Мороза.
 */
class FoxScheduleTest {

    /** Прямоугольник на виртуальном холсте 1920 × 1080; верх у стоящих фигур не важен. */
    private class Box(val name: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun overlaps(other: Box): Boolean =
            left < other.right && right > other.left && top < other.bottom && bottom > other.top
    }

    private val timeline = Fox.Timeline(LEFT, RIGHT)

    @Test
    fun hiddenBeforeFirstVisitAndBetweenVisits() {
        for (t in floatArrayOf(0f, 12f, 24.9f)) {
            assertNull("В момент $t лисёнка на поляне быть не должно", timeline.stateAt(t))
        }
        assertNull("При отрицательном времени сцены лисёнок тоже не рисуется", timeline.stateAt(-1f))
        for (visit in 0 until 6) {
            assertNull("После визита $visit нужна пауза", timeline.stateAt(timeline.visitEnd(visit) + 1f))
            assertNull("Перед визитом ${visit + 1} лисёнок ещё за кадром", timeline.stateAt(timeline.visitStart(visit + 1) + 24f))
        }
    }

    @Test
    fun visitsAlternateSidesAndKeepTheRunDepth() {
        for (visit in 0 until VISITS) {
            val states = sample(visit)
            val sleeping = states.filter { it.mode == Mode.SLEEPING }
            assertEquals("Визит $visit", visit % 2 == 0, sleeping.first().fromLeft)
            assertEquals("За визит $visit лисёнок спит в одном месте", 1, sleeping.map { it.x to it.y }.toSet().size)
            assertEquals("Забег и побег идут на той же глубине, что и место сна", 1, states.map { it.y }.toSet().size)
        }
    }

    @Test
    fun everyBedIsBehindTheWalkingLineAndClearOfSceneObjects() {
        val beds = ArrayList<Pair<Float, Float>>()
        for (visit in 0 until VISITS) {
            val state = timeline.stateAt((timeline.visitStart(visit) + timeline.visitEnd(visit)) / 2f)!!
            assertEquals(Mode.SLEEPING, state.mode)
            assertBedIsFine(state.x, state.y)
            beds += state.x to state.y
        }
        // Соседние визиты не спят на одном участке: место каждый раз другое.
        val areas = beds.map { (x, _) -> Fox.BED_AREAS.indexOfFirst { x >= it.left && x <= it.right } }
        assertTrue("Каждое место сна лежит в своём участке", areas.all { it >= 0 })
        assertTrue("Соседние визиты спят на разных участках", areas.zipWithNext().all { (a, b) -> a != b })
        assertEquals("За долгое время используются все участки", Fox.BED_AREAS.size, areas.toSet().size)
    }

    @Test
    fun everyPointOfEveryAreaIsFine() {
        for (area in Fox.BED_AREAS) {
            for (ix in 0..STEPS) for (iy in 0..STEPS) {
                val x = area.left + (area.right - area.left) * ix / STEPS
                val y = area.top + (area.bottom - area.top) * iy / STEPS
                assertBedIsFine(x, y)
            }
        }
    }

    @Test
    fun runsGoFromEdgeToBedAndBackWithoutTurning() {
        for (visit in 0 until 12) {
            val states = sample(visit)
            val bed = states.first { it.mode == Mode.SLEEPING }.x
            val fromLeft = visit % 2 == 0
            val enter = if (fromLeft) LEFT else RIGHT
            val exit = if (fromLeft) RIGHT else LEFT

            val runningIn = states.takeWhile { it.mode == Mode.RUNNING_IN }
            val runningOut = states.dropWhile { it.mode != Mode.RUNNING_OUT }
            assertTrue("Визит $visit начинается с забега", runningIn.size >= MIN_RUN_SAMPLES)
            assertTrue("Визит $visit заканчивается побегом", runningOut.size >= MIN_RUN_SAMPLES)
            assertEquals("Забег начинается за кадром", enter, runningIn.first().x, EDGE_TOLERANCE)
            assertEquals("Побег заканчивается за кадром", exit, runningOut.last().x, EDGE_TOLERANCE)

            // Визит слева направо: и забег, и побег идут только вправо; справа налево — только влево.
            fun forward(a: Float, b: Float) = if (fromLeft) b >= a else b <= a
            assertTrue("На забеге визита $visit лисёнок не пятится", runningIn.zipWithNext().all { (a, b) -> forward(a.x, b.x) })
            assertTrue("На побеге визита $visit лисёнок не пятится", runningOut.zipWithNext().all { (a, b) -> forward(a.x, b.x) })
            assertTrue("Забег визита $visit заканчивается у места сна", abs(runningIn.last().x - bed) < 1f)
            assertTrue("Побег визита $visit начинается от места сна", abs(runningOut.first().x - bed) < 60f)
        }
    }

    @Test
    fun runsStayWithinTheirTimeLimits() {
        for (visit in 0 until 40) {
            val states = sample(visit)
            val firstSleep = states.indexOfFirst { it.mode == Mode.SLEEPING }
            val firstRunOut = states.indexOfFirst { it.mode == Mode.RUNNING_OUT }
            val runIn = firstSleep * SAMPLE_STEP
            val runOut = (states.size - firstRunOut) * SAMPLE_STEP
            assertTrue("Забег визита $visit короче минимума: $runIn", runIn >= Fox.MIN_RUN_SECONDS - 2 * SAMPLE_STEP)
            assertTrue("Забег визита $visit дольше максимума: $runIn", runIn <= Fox.MAX_RUN_SECONDS + SAMPLE_STEP)
            assertTrue("Побег визита $visit короче минимума: $runOut", runOut >= Fox.MIN_RUN_SECONDS - 2 * SAMPLE_STEP)
            assertTrue("Побег визита $visit дольше максимума: $runOut", runOut <= Fox.MAX_RUN_SECONDS + SAMPLE_STEP)
        }
    }

    @Test
    fun stateDependsOnlyOnTime() {
        val forward = Fox.Timeline(LEFT, RIGHT)
        val jumpy = Fox.Timeline(LEFT, RIGHT)
        jumpy.stateAt(20_000f) // расписание достроено далеко вперёд до вопросов о начале
        for (t in floatArrayOf(26f, 40f, 160f, 333.3f, 2_000f, 20_000f)) {
            val a = forward.stateAt(t)
            val b = jumpy.stateAt(t)
            assertEquals("В момент $t", a?.mode, b?.mode)
            if (a != null) {
                assertEquals(a.x, b!!.x, 0f)
                assertEquals(a.y, b.y, 0f)
                assertEquals(a.fromLeft, b.fromLeft)
            }
        }
    }

    /** Состояния визита с шагом [SAMPLE_STEP]; лисёнок появляется не сразу, поэтому список начинается с забега. */
    private fun sample(visit: Int): List<Fox.State> {
        val result = ArrayList<Fox.State>()
        var t = timeline.visitStart(visit)
        val end = timeline.visitEnd(visit)
        while (t < end) {
            timeline.stateAt(t)?.let(result::add)
            t += SAMPLE_STEP
        }
        return result
    }

    /**
     * Спящий лисёнок в точке ([x], [y]) занимает 116 пикселей в ширину, 76 выше точки опоры
     * (уши) и 8 ниже (хвост). Этот прямоугольник не задевает ни одну фигуру сцены
     * и целиком остаётся выше валенка Деда Мороза.
     */
    private fun assertBedIsFine(x: Float, y: Float) {
        val fox = Box("лисёнок", x - FOX_HALF_WIDTH, y - FOX_ABOVE, x + FOX_HALF_WIDTH, y + FOX_BELOW)
        val message = "Место сна ($x, $y)"
        assertTrue("$message лежит на линии ходьбы Деда Мороза", fox.bottom <= DED_BOOT_TOP)
        for (box in SCENE_OBJECTS) {
            assertFalse("$message перекрывает: ${box.name}", fox.overlaps(box))
        }
        assertTrue("$message не помещается на экране", fox.left >= 0f && fox.right <= Stage.DESIGN_WIDTH)
    }

    private companion object {
        const val LEFT = -140f
        const val RIGHT = 2060f
        const val VISITS = 400
        const val STEPS = 12
        const val SAMPLE_STEP = 0.1f
        const val MIN_RUN_SAMPLES = 20
        const val EDGE_TOLERANCE = 15f
        const val FOX_HALF_WIDTH = 58f
        const val FOX_ABOVE = 76f
        const val FOX_BELOW = 8f

        /** Выше поднятого валенка Деда Мороза ничего нет: он идёт по y = 985. */
        const val DED_BOOT_TOP = DedMoroz.DEFAULT_GROUND_Y - DedMoroz.STEP_LIFT - DedMoroz.BOOT_HEIGHT

        /** Геометрия сцены: ёлка, подарки, снеговик, дети и домик — от верха холста до точки опоры. */
        val SCENE_OBJECTS = listOf(
            Box("нижние ветви ёлки", 225f, -1000f, 575f, 845f),
            Box("ствол ёлки", 378f, -1000f, 422f, 905f),
            Box("подарки", 558f, -1000f, 675f, 905f),
            Box("снеговик", 712f, -1000f, 908f, 905f),
            Box("девочка в сиреневом", 955f, -1000f, 1085f, 960f),
            Box("мальчик", 1104f, -1000f, 1216f, 960f),
            Box("малышка", 1250f, -1000f, 1326f, 975f),
            Box("домик", 1290f, -1000f, 1730f, 905f),
        )
    }
}
