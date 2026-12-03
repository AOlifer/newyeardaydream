package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Маленький лисёнок: прибежит с края экрана, свернётся клубком где-нибудь на поляне
 * и проспит пару минут, а потом умчится в противоположную сторону — и через паузу
 * снова прибежит, уже в другое место.
 *
 * Место сна для каждого визита выбирается заново из открытых участков снега ([BED_AREAS]):
 * там лисёнка не закрывают ни ёлка с подарками, ни снеговик, ни дети, ни домик,
 * и там он не путается под ногами у Деда Мороза — тот идёт по переднему краю поляны,
 * а все места сна лежат дальше в глубину, за линией его ходьбы.
 *
 * Состояние в момент [t] — функция времени и границ экрана ([Timeline]), поэтому кадр
 * не зависит от того, какие кадры рисовали до него. Фигура собрана из примитивов Canvas,
 * как снеговик и домик: кисти и пути создаются один раз, в кадре нет выделений памяти.
 */
internal class Fox {

    internal enum class Mode { RUNNING_IN, SLEEPING, RUNNING_OUT }

    /** Где лисёнок находится в момент [t]: точка опоры на снегу и с какой стороны он прибежал. */
    internal class State internal constructor(val mode: Mode, val x: Float, val y: Float, val fromLeft: Boolean)

    /** Участок снега, где лисёнку ничто не мешает спать: диапазоны точки опоры по горизонтали и по вертикали. */
    internal class BedArea(val left: Float, val right: Float, val top: Float, val bottom: Float)

    private var timeline = Timeline(-OFF_SCREEN_MARGIN, Stage.DESIGN_WIDTH + OFF_SCREEN_MARGIN)

    fun resize(stage: Stage) {
        val left = stage.left - OFF_SCREEN_MARGIN
        val right = stage.right + OFF_SCREEN_MARGIN
        if (left != timeline.runLeft || right != timeline.runRight) timeline = Timeline(left, right)
    }

    internal fun stateAt(t: Float): State? = timeline.stateAt(t)

    fun draw(canvas: Canvas, t: Float) {
        val state = stateAt(t) ?: return
        // Тень остаётся на снегу и не участвует в прыжках и зеркальном отражении.
        GroundShadow.draw(
            canvas, state.x, state.y,
            if (state.mode == Mode.SLEEPING) SLEEP_SHADOW_HALF_WIDTH else RUN_SHADOW_HALF_WIDTH,
        )

        canvas.save()
        canvas.translate(state.x, state.y)
        // Фигура нарисована смотрящей вправо. Визит слева направо рисуется как есть,
        // визит справа налево — зеркально; спит лисёнок в обе стороны поочерёдно.
        if (!state.fromLeft) canvas.scale(-1f, 1f)

        if (state.mode == Mode.SLEEPING) drawSleeping(canvas, t) else drawRunning(canvas, t * RUN_OMEGA)

        canvas.restore()
    }

    /** Галоп: всё тело подскакивает, передние и задние лапы работают в противофазе, хвост стелется. */
    private fun drawRunning(canvas: Canvas, phase: Float) {
        canvas.save()
        canvas.translate(0f, -abs(sin(phase)) * BOUNCE)

        // Хвост — толстый штрих с плавным изгибом; белый кончик крупнее штриха и
        // сдвинут внутрь, чтобы хвост явно «втекал» в него, а не прыгал рядом.
        val tailWave = sin(phase * TAIL_WAVE_SPEED) * TAIL_WAVE_AMPLITUDE
        tailPath.rewind()
        tailPath.moveTo(-30f, -38f)
        tailPath.quadTo(-62f, -34f, -86f, -58f + tailWave)
        canvas.drawPath(tailPath, tailPaint)
        canvas.drawCircle(-84f, -58f + tailWave, TAIL_TIP_RADIUS, snowPaint)

        drawLeg(canvas, -26f, phase + FAR_BACK_PHASE, farLegPaint)
        drawLeg(canvas, 34f, phase + FAR_FRONT_PHASE, farLegPaint)

        bodyRect.set(-38f, -55f, 40f, -15f)
        canvas.drawOval(bodyRect, foxPaint)
        chestRect.set(-2f, -36f, 36f, -15f)
        canvas.drawOval(chestRect, snowPaint)

        drawLeg(canvas, -18f, phase + NEAR_BACK_PHASE, nearLegPaint)
        drawLeg(canvas, 40f, phase + NEAR_FRONT_PHASE, nearLegPaint)

        canvas.drawCircle(50f, -60f, 16f, foxPaint)
        canvas.drawPath(runEarFarPath, darkFoxPaint)
        canvas.drawPath(runEarNearPath, foxPaint)
        canvas.drawPath(runSnoutPath, snowPaint)
        canvas.drawCircle(NOSE_RUN_X, NOSE_RUN_Y, NOSE_RADIUS, coalPaint)
        eyeRect.set(51.5f, -65f, 56.5f, -59f)
        canvas.drawOval(eyeRect, coalPaint)

        canvas.restore()
    }

    /** Лапа — толстый штрих от бедра до земли; при фазе «вперёд» стопа взлетает над снегом. */
    private fun drawLeg(canvas: Canvas, hipX: Float, phase: Float, paint: Paint) {
        val swing = sin(phase)
        val lift = if (cos(phase) > 0f) cos(phase) else 0f
        canvas.drawLine(hipX, HIP_Y, hipX + swing * LEG_SWING, -2f - lift * LEG_LIFT, paint)
    }

    /** Свернулся клубком: дышит, изредка подрагивает ухо; нос у кончика хвоста. */
    private fun drawSleeping(canvas: Canvas, t: Float) {
        // Дыхание: вся свернувшаяся фигура чуть вздымается, а снег под ней остаётся на месте.
        canvas.save()
        canvas.scale(1f, 1f + sin(t * BREATH_SPEED) * BREATH_AMPLITUDE)

        // Хвост идёт из-за спины, огибает клубок по снегу и поднимается кончиком к носу.
        // Он нарисован под телом, но весь путь — снаружи овала, поэтому читается целиком.
        tailPath.rewind()
        tailPath.moveTo(-44f, -26f)
        tailPath.quadTo(-14f, 12f, 18f, 4f)
        tailPath.quadTo(44f, -2f, 50f, -30f)
        canvas.drawPath(tailPath, tailPaint)
        canvas.drawCircle(50f, -30f, TAIL_TIP_RADIUS, snowPaint)

        bodyRect.set(-46f, -60f, 46f, 0f)
        canvas.drawOval(bodyRect, foxPaint)

        canvas.drawCircle(32f, -42f, 15f, foxPaint)
        canvas.drawPath(sleepEarFarPath, darkFoxPaint)
        canvas.save()
        canvas.rotate(earTwitchAngle(t), EAR_PIVOT_X, EAR_PIVOT_Y)
        canvas.drawPath(sleepEarNearPath, foxPaint)
        canvas.restore()

        canvas.drawPath(sleepSnoutPath, snowPaint)
        canvas.drawCircle(NOSE_SLEEP_X, NOSE_SLEEP_Y, NOSE_RADIUS, coalPaint)
        cheekRect.set(19f, -34f, 33f, -24f)
        canvas.drawOval(cheekRect, snowPaint)

        // Закрытый глаз — короткая тёмная дуга.
        canvas.drawPath(sleepEyePath, lashPaint)

        canvas.restore()
    }

    /**
     * Угол подрагивания уха: несколько секунд тишины, затем короткое вздрагивание.
     * Огибающая sin(pi * phase) делает начало и конец плавными.
     */
    private fun earTwitchAngle(t: Float): Float {
        val phase = (t + TWITCH_OFFSET) % TWITCH_PERIOD
        if (phase >= TWITCH_SECONDS) return 0f
        return sin(phase / TWITCH_SECONDS * PI).toFloat() * TWITCH_DEGREES
    }

    /**
     * Расписание визитов: пауза, забег, сон, побег — и снова, уже с другим местом сна.
     *
     * Визиты генерируются по цепочке от нуля с фиксированного зерна, поэтому состояние
     * в момент [t] всегда одно и то же для данных границ экрана, какие бы моменты ни
     * запрашивали до него. Начала визитов запоминаются: кадр ищет свой визит двоичным
     * поиском, а при выходе за последний достраивает следующий. Соседние визиты всегда
     * приходят с разных сторон и не спят дважды подряд на одном участке.
     */
    internal class Timeline(internal val runLeft: Float, internal val runRight: Float) {

        private class Visit(
            val start: Float,
            val bedX: Float,
            val bedY: Float,
            val fromLeft: Boolean,
            runLeft: Float,
            runRight: Float,
        ) {
            val enterX = if (fromLeft) runLeft else runRight
            val exitX = if (fromLeft) runRight else runLeft
            val runInSeconds = runSeconds(abs(enterX - bedX))
            val sleepStart = start + HIDDEN_SECONDS + runInSeconds
            val runOutSeconds = runSeconds(abs(exitX - bedX))
            val end = sleepStart + SLEEP_SECONDS + runOutSeconds
        }

        private val random = Random(BED_SEED)
        private val visits = ArrayList<Visit>()
        private var lastArea = -1

        fun stateAt(t: Float): State? {
            if (t < 0f) return null
            val visit = visitAt(t)
            return when {
                t < visit.start + HIDDEN_SECONDS -> null
                t < visit.sleepStart -> State(
                    Mode.RUNNING_IN,
                    lerp(visit.enterX, visit.bedX, ease((t - visit.start - HIDDEN_SECONDS) / visit.runInSeconds)),
                    visit.bedY,
                    visit.fromLeft,
                )
                t < visit.sleepStart + SLEEP_SECONDS -> State(Mode.SLEEPING, visit.bedX, visit.bedY, visit.fromLeft)
                else -> State(
                    Mode.RUNNING_OUT,
                    lerp(visit.bedX, visit.exitX, ease((t - visit.sleepStart - SLEEP_SECONDS) / visit.runOutSeconds)),
                    visit.bedY,
                    visit.fromLeft,
                )
            }
        }

        /** Начало визита [index] по счёту от запуска сцены; достраивает расписание, если визит ещё не создан. */
        internal fun visitStart(index: Int): Float {
            while (visits.size <= index) addVisit()
            return visits[index].start
        }

        /** Конец визита [index]: момент, когда лисёнок скрылся за краем. */
        internal fun visitEnd(index: Int): Float {
            while (visits.size <= index) addVisit()
            return visits[index].end
        }

        private fun visitAt(t: Float): Visit {
            while (visits.isEmpty() || visits.last().end <= t) addVisit()
            var low = 0
            var high = visits.size - 1
            while (low < high) {
                val middle = (low + high + 1) / 2
                if (visits[middle].start <= t) low = middle else high = middle - 1
            }
            return visits[low]
        }

        private fun addVisit() {
            val index = visits.size
            // Участок не повторяется подряд: раз за разом лисёнок спит в разных местах.
            var area = random.nextInt(BED_AREAS.size)
            if (area == lastArea) area = (area + 1 + random.nextInt(BED_AREAS.size - 1)) % BED_AREAS.size
            lastArea = area
            val bed = BED_AREAS[area]
            visits += Visit(
                start = visits.lastOrNull()?.end ?: 0f,
                bedX = lerp(bed.left, bed.right, random.nextFloat()),
                bedY = lerp(bed.top, bed.bottom, random.nextFloat()),
                fromLeft = index % 2 == 0,
                runLeft = runLeft,
                runRight = runRight,
            )
        }
    }

    // Уши, мордочки и глаза меняют только положение, не форму — пути собраны один раз.
    private val runEarFarPath = Path().apply {
        moveTo(42f, -72f)
        lineTo(24f, -88f)
        lineTo(36f, -62f)
        close()
    }
    private val runEarNearPath = Path().apply {
        moveTo(54f, -74f)
        lineTo(46f, -92f)
        lineTo(40f, -68f)
        close()
    }
    private val runSnoutPath = Path().apply {
        moveTo(56f, -66f)
        lineTo(78f, -53f)
        lineTo(54f, -48f)
        close()
    }
    private val sleepEarFarPath = Path().apply {
        moveTo(22f, -52f)
        lineTo(13f, -70f)
        lineTo(30f, -54f)
        close()
    }
    private val sleepEarNearPath = Path().apply {
        moveTo(34f, -55f)
        lineTo(40f, -76f)
        lineTo(44f, -52f)
        close()
    }
    private val sleepSnoutPath = Path().apply {
        moveTo(42f, -48f)
        lineTo(58f, -40f)
        lineTo(40f, -33f)
        close()
    }
    private val sleepEyePath = Path().apply {
        moveTo(28f, -44f)
        quadTo(33f, -39.5f, 38f, -44f)
    }
    private val tailPath = Path()

    private val foxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.FOX }
    private val darkFoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.FOX_DARK }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TREE_SNOW }
    private val coalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.COAL }
    private val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.FOX
        style = Paint.Style.STROKE
        strokeWidth = TAIL_WIDTH
        strokeCap = Paint.Cap.ROUND
    }
    private val farLegPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.FOX_DARK
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    private val nearLegPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.FOX
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
    }
    private val lashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.COAL
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
        strokeCap = Paint.Cap.ROUND
    }

    private val bodyRect = RectF()
    private val chestRect = RectF()
    private val cheekRect = RectF()
    private val eyeRect = RectF()

    internal companion object {

        /** Пауза перед появлением и между визитами. */
        const val HIDDEN_SECONDS = 25f

        /** Сон на поляне: «пару минуток». */
        const val SLEEP_SECONDS = 120f

        /** Забег идёт с постоянной скоростью, но не короче и не длиннее: короткие перебежки не суетливы, длинные не затягиваются. */
        const val RUN_SPEED = 170f
        const val MIN_RUN_SECONDS = 2.5f
        const val MAX_RUN_SECONDS = 8f

        /** Лисёнок выбегает из-за кадра и убегает за него с запасом на хвост. */
        const val OFF_SCREEN_MARGIN = 140f

        /** Зерно выбора мест: одно и то же при каждом запуске сцены, поэтому расписание воспроизводимо. */
        const val BED_SEED = 2026

        /**
         * Открытые участки снега, где может спать лисёнок: диапазоны точки опоры.
         *
         * Все они лежат между линией, где стоят ёлка, снеговик и домик (y = 905), и линией
         * ног Деда Мороза (он идёт по y = 985, валенок поднимается до 936): лисёнок целиком
         * помещается в этой полосе и остаётся за спиной у идущего. Тело спящего лисёнка
         * занимает 116 пикселей в ширину и от 76 выше до 8 ниже точки опоры.
         *
         * - слева у края: до тени ёлки, уши не достают до ветвей;
         * - слева от ёлки: до ствола (x = 378); здесь уши уже под кромкой нижних ветвей
         *   (y = 845, ёлка покачивается), поэтому полоса всего в пару пикселей;
         * - справа от домика: за краем стены (x = 1700) и крыши (x = 1730).
         * Между ёлкой с подарками, снеговиком, детьми и домиком просветов такой ширины нет.
         */
        val BED_AREAS = listOf(
            BedArea(left = 80f, right = 165f, top = 912f, bottom = 926f),
            BedArea(left = 215f, right = 308f, top = 925f, bottom = 926f),
            BedArea(left = 1800f, right = 1842f, top = 912f, bottom = 926f),
        )

        private fun runSeconds(distance: Float): Float = (distance / RUN_SPEED).coerceIn(MIN_RUN_SECONDS, MAX_RUN_SECONDS)

        /** Плавный разгон и торможение на краях забега. */
        private fun ease(fraction: Float): Float = fraction * fraction * (3f - 2f * fraction)

        /** Полный цикл галопа — 0.45 секунды: лисёнок бежит быстро. */
        const val RUN_OMEGA = TAU / 0.45f

        const val HIP_Y = -18f
        const val LEG_SWING = 15f
        const val LEG_LIFT = 7f
        const val NEAR_FRONT_PHASE = 0f
        const val NEAR_BACK_PHASE = 2.9f
        const val FAR_FRONT_PHASE = 0.5f
        const val FAR_BACK_PHASE = 2.2f
        const val BOUNCE = 5f

        const val TAIL_WIDTH = 14f
        const val TAIL_TIP_RADIUS = 8f
        const val TAIL_WAVE_SPEED = 0.8f
        const val TAIL_WAVE_AMPLITUDE = 5f

        const val NOSE_RUN_X = 76f
        const val NOSE_RUN_Y = -53f
        const val NOSE_SLEEP_X = 55f
        const val NOSE_SLEEP_Y = -40f
        const val NOSE_RADIUS = 3.2f

        const val BREATH_SPEED = 1.35f
        const val BREATH_AMPLITUDE = 0.02f
        const val TWITCH_PERIOD = 7f
        const val TWITCH_SECONDS = 0.45f
        const val TWITCH_OFFSET = 3.2f
        const val TWITCH_DEGREES = 14f
        const val EAR_PIVOT_X = 36f
        const val EAR_PIVOT_Y = -53f

        const val RUN_SHADOW_HALF_WIDTH = 42f
        const val SLEEP_SHADOW_HALF_WIDTH = 52f
    }
}
