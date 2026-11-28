package io.github.aolifer.newyeardaydream.scene

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import io.github.aolifer.newyeardaydream.R
import io.github.aolifer.newyeardaydream.countdown.TimeSource
import io.github.aolifer.newyeardaydream.settings.AppSettings
import kotlin.math.min

/**
 * Полноэкранный вид, который показывает сцену.
 *
 * Пока сцена запущена, кадры запрашиваются у Choreographer: он подстраивает ритм под частоту экрана
 * и не тратит заряд впустую, если экран не готов к отрисовке.
 */
class SceneView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val scene = NewYearScene(context).apply {
        snowIntensity = AppSettings(context).snowIntensity
    }

    /** Откуда сцена берёт «сейчас»: системные часы или демо-вариант. */
    var timeSource: TimeSource
        get() = scene.timeSource
        set(value) {
            scene.timeSource = value
        }

    /** Показывать подсказку про управление — для режима, который открыли вручную. */
    var showHint = false

    private var running = false
    private var animTime = 0f
    private var lastDrawnAnimTime = 0f

    /** Время последнего отрисованного кадра по часам Choreographer. */
    private var lastFrameNanos = 0L

    /** Минимальный интервал между кадрами; ноль — без ограничения. */
    private var maxFrameNanos = 0L
    private var hintStartedAt = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (!running) return
            if (lastFrameNanos == 0L) {
                // Первый кадр после запуска — только точка отсчёта.
                lastFrameNanos = nanos
            } else if (nanos - lastFrameNanos >= maxFrameNanos) {
                // Берём всё время с прошлого отрисованного кадра, а не с прошлого «тика»:
                // иначе при ограничении частоты анимация замедлилась бы.
                animTime += secondsSince(lastFrameNanos, nanos)
                lastFrameNanos = nanos
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val hintBackground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.withAlpha(Color.BLACK, HINT_BACKGROUND_ALPHA)
    }
    private val hintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TEXT
        textAlign = Paint.Align.CENTER
    }
    private val hintRect = RectF()

    /** Запускает анимацию. Повторный вызов ничего не делает. */
    fun start() {
        if (running) return
        running = true
        maxFrameNanos = if (scene.isEconomical) FRAME_30_FPS_NANOS else 0L
        lastFrameNanos = 0L
        hintStartedAt = animTime
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    fun launchFirework() {
        scene.launchFirework()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        scene.resize(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val dt = (animTime - lastDrawnAnimTime).coerceIn(0f, MAX_FRAME_DELTA_SECONDS)
        lastDrawnAnimTime = animTime

        scene.draw(canvas, animTime, dt)
        if (showHint) drawHint(canvas)
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun drawHint(canvas: Canvas) {
        val elapsed = animTime - hintStartedAt
        if (elapsed < 0f || elapsed > HINT_DURATION) return

        // Появляется и исчезает плавно.
        val visibility = min(elapsed / HINT_FADE, 1f) * ((HINT_DURATION - elapsed) / HINT_FADE).coerceAtMost(1f)

        val hint = resources.getString(R.string.scene_hint)
        val textSize = height * HINT_TEXT_HEIGHT_SHARE
        hintText.textSize = textSize
        hintText.alpha = (visibility * OPAQUE).toInt()

        val halfWidth = hintText.measureText(hint) / 2f + textSize
        val pillHeight = textSize * HINT_PILL_HEIGHT_FACTOR
        val pillBottom = height - height * HINT_BOTTOM_MARGIN_SHARE
        hintRect.set(width / 2f - halfWidth, pillBottom - pillHeight, width / 2f + halfWidth, pillBottom)
        hintBackground.alpha = (visibility * HINT_BACKGROUND_ALPHA).toInt()
        canvas.drawRoundRect(hintRect, pillHeight / 2f, pillHeight / 2f, hintBackground)
        canvas.drawText(hint, width / 2f, pillBottom - pillHeight * HINT_BASELINE_SHARE, hintText)
    }

    private fun secondsSince(fromNanos: Long, toNanos: Long): Float =
        ((toNanos - fromNanos) / NANOS_PER_SECOND).coerceAtMost(MAX_FRAME_DELTA_SECONDS.toDouble()).toFloat()

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val MAX_FRAME_DELTA_SECONDS = 0.1f
        const val FRAME_30_FPS_NANOS = 33_333_333L
        const val OPAQUE = 255f

        const val HINT_DURATION = 6f
        const val HINT_FADE = 0.6f
        const val HINT_TEXT_HEIGHT_SHARE = 0.034f
        const val HINT_PILL_HEIGHT_FACTOR = 1.9f
        const val HINT_BOTTOM_MARGIN_SHARE = 0.04f
        const val HINT_BASELINE_SHARE = 0.316f
        const val HINT_BACKGROUND_ALPHA = 170
    }
}
