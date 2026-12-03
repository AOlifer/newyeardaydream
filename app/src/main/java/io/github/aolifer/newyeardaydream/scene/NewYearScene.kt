package io.github.aolifer.newyeardaydream.scene

import android.content.Context
import android.graphics.Canvas
import io.github.aolifer.newyeardaydream.countdown.CountdownCalculator
import io.github.aolifer.newyeardaydream.countdown.CountdownPhase
import io.github.aolifer.newyeardaydream.countdown.CountdownState
import io.github.aolifer.newyeardaydream.countdown.SystemTimeSource
import io.github.aolifer.newyeardaydream.countdown.TimeSource
import io.github.aolifer.newyeardaydream.settings.SnowIntensity

/**
 * Новогодняя сцена целиком: расставляет слои в нужном порядке и следит за временем.
 * Ничего не знает ни про View, ни про Service — только холст, поэтому её можно нарисовать и в тесте.
 */
internal class NewYearScene(context: Context) {

    var timeSource: TimeSource = SystemTimeSource

    var snowIntensity: SnowIntensity = SnowIntensity.AUTO
        set(value) {
            if (field == value) return
            field = value
            stage?.let { snowfall.resize(it, value) }
        }

    /** Щадящий режим: меньше снежинок и 30 кадров в секунду вместо 60 — для слабых телевизоров. */
    val isEconomical: Boolean
        get() = snowIntensity == SnowIntensity.LIGHT

    private val panel = CountdownPanel(context)
    private val sky = Sky()
    private val fireworks = Fireworks()
    private val landscape = Landscape()
    private val house = House()
    private val tree = Tree()
    private val snowman = Snowman()
    private val children = Children(context)
    private val fox = Fox()
    private val dedMoroz = DedMoroz()
    private val snowfall = Snowfall()

    private var stage: Stage? = null
    private var viewWidth = 0f
    private var viewHeight = 0f
    private var state = CountdownState(CountdownPhase.WAITING, 0)
    private var lastStateSecond = -1L

    fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val newStage = Stage(width.toFloat(), height.toFloat())
        stage = newStage
        viewWidth = width.toFloat()
        viewHeight = height.toFloat()
        sky.resize(viewWidth, viewHeight, newStage)
        fireworks.resize(newStage)
        landscape.resize(newStage)
        fox.resize(newStage)
        dedMoroz.resize(newStage)
        snowfall.resize(newStage, snowIntensity)
    }

    /**
     * Рисует один кадр.
     *
     * @param t время с начала показа сцены, секунды
     * @param dt длительность прошедшего кадра, секунды
     */
    fun draw(canvas: Canvas, t: Float, dt: Float) {
        val currentStage = stage ?: return
        updateState()

        // В праздник салют идёт почти непрерывно, в обычные дни — лишь изредка.
        fireworks.autoLaunch = if (state.phase == CountdownPhase.CELEBRATING) CELEBRATION_INTERVAL else AMBIENT_INTERVAL

        sky.drawBackground(canvas)

        canvas.save()
        currentStage.apply(canvas)
        sky.drawStars(canvas, t, dt)
        fireworks.update(t, dt)
        fireworks.draw(canvas)
        sky.drawMoon(canvas)
        landscape.drawFar(canvas)
        landscape.drawNear(canvas)
        landscape.drawGlitter(canvas, t)
        // Домик, ёлка и снеговик стоят перед ближним холмом, а не утопают в нём.
        house.draw(canvas, t)
        tree.draw(canvas, t)
        snowman.draw(canvas, t)
        children.draw(canvas, t)
        // Лисёнок и Дед Мороз ходят по переднему краю поляны; Дед Мороз — поверх спящего лисёнка.
        fox.draw(canvas, t)
        // Дед Мороз проходит перед детьми и снеговиком, но под падающим снегом.
        dedMoroz.draw(canvas, t)
        snowfall.draw(canvas, t, dt)
        panel.draw(canvas, state, t)
        canvas.restore()
    }

    /** Запускает одну ракету — например, по нажатию ОК на пульте. */
    fun launchFirework() {
        fireworks.launch()
    }

    /** Состояние отсчёта пересчитывается раз в секунду, а не на каждом кадре. */
    private fun updateState() {
        val now = timeSource.nowMillis()
        if (now / MILLIS_PER_SECOND == lastStateSecond) return
        lastStateSecond = now / MILLIS_PER_SECOND

        val fresh = CountdownCalculator.compute(now)
        // Первый кадр праздника открываем залпом.
        if (fresh.phase == CountdownPhase.CELEBRATING && state.phase != CountdownPhase.CELEBRATING) {
            fireworks.volley(CELEBRATION_VOLLEY)
        }
        state = fresh
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val CELEBRATION_VOLLEY = 4
        val AMBIENT_INTERVAL = 40f..75f
        val CELEBRATION_INTERVAL = 0.6f..1.2f
    }
}
