package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Маленький лисёнок: то забежит под ёлочку и свернётся там на пару минут,
 * то умчится в другую сторону экрана — а через паузу снова прибежит,
 * теперь уже с другой стороны.
 *
 * Расписание выводится прямо из времени сцены [t][draw], поэтому кадр не зависит
 * от того, какие кадры рисовали до него. Фигура собрана из примитивов Canvas,
 * как снеговик и домик: кисти и пути создаются один раз, в кадре нет выделений памяти.
 */
internal class Fox(private val groundY: Float = DEFAULT_GROUND_Y) {

    internal enum class Mode { RUNNING_IN, SLEEPING, RUNNING_OUT }

    /** Где лисёнок находится в момент [t] и куда смотрит. */
    internal class State internal constructor(val mode: Mode, val x: Float, val fromLeft: Boolean)

    /** Границы забега: чуть за краем видимой части, чтобы лисёнок целиком скрывался за кадром. */
    private var runLeft = -OFF_SCREEN_MARGIN
    private var runRight = Stage.DESIGN_WIDTH + OFF_SCREEN_MARGIN

    fun resize(stage: Stage) {
        runLeft = stage.left - OFF_SCREEN_MARGIN
        runRight = stage.right + OFF_SCREEN_MARGIN
    }

    fun draw(canvas: Canvas, t: Float) {
        val state = stateAt(t, runLeft, runRight) ?: return
        // Тень остаётся на снегу и не участвует в прыжках и зеркальном отражении.
        GroundShadow.draw(
            canvas, state.x, groundY,
            if (state.mode == Mode.SLEEPING) SLEEP_SHADOW_HALF_WIDTH else RUN_SHADOW_HALF_WIDTH,
        )

        canvas.save()
        canvas.translate(state.x, groundY)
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

        /** Пауза перед появлением и между побегами. */
        const val HIDDEN_SECONDS = 25f

        /** Забег с края экрана до ёлочки — или от ёлочки до края. */
        const val RUN_SECONDS = 5f

        /** Сон под ёлочкой: «пару минуток». */
        const val SLEEP_SECONDS = 120f

        /** Пауза, забег, сон и побег вместе. */
        const val CYCLE_SECONDS = HIDDEN_SECONDS + RUN_SECONDS + SLEEP_SECONDS + RUN_SECONDS

        /** Лисёнок выбегает из-за кадра и убегает за него с запасом на хвост. */
        const val OFF_SCREEN_MARGIN = 140f

        /** Место сна: у ствола ёлки (x=400), чуть левее подарков. */
        const val BED_X = 505f

        const val DEFAULT_GROUND_Y = 985f

        /** Полный цикл галопа — 0.45 секунды: лисёнок бежит быстро. */
        const val RUN_OMEGA = TAU / 0.45f

        /**
         * Где лисёнок в момент [t]: [State] либо `null`, когда его не видно.
         * Чётные циклы начинаются слева и заканчиваются убеганием вправо,
         * нечётные — наоборот.
         */
        fun stateAt(t: Float, runLeft: Float, runRight: Float): State? {
            if (t < 0f) return null
            val cycle = t % CYCLE_SECONDS
            if (cycle < HIDDEN_SECONDS) return null
            val fromLeft = (t / CYCLE_SECONDS).toInt() % 2 == 0
            val enterX = if (fromLeft) runLeft else runRight
            val exitX = if (fromLeft) runRight else runLeft
            return when {
                cycle < HIDDEN_SECONDS + RUN_SECONDS -> {
                    val progress = ease((cycle - HIDDEN_SECONDS) / RUN_SECONDS)
                    State(Mode.RUNNING_IN, lerp(enterX, BED_X, progress), fromLeft)
                }
                cycle < HIDDEN_SECONDS + RUN_SECONDS + SLEEP_SECONDS -> State(Mode.SLEEPING, BED_X, fromLeft)
                else -> {
                    val progress = ease((cycle - HIDDEN_SECONDS - RUN_SECONDS - SLEEP_SECONDS) / RUN_SECONDS)
                    State(Mode.RUNNING_OUT, lerp(BED_X, exitX, progress), fromLeft)
                }
            }
        }

        /** Плавный разгон и торможение на краях забега. */
        private fun ease(fraction: Float): Float = fraction * fraction * (3f - 2f * fraction)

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
