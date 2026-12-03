package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/**
 * Снеговик в шапке Санты: покачивается, моргает и время от времени машет правой рукой.
 * Все размеры заданы смещениями от точки, где он стоит на земле.
 */
internal class Snowman(
    private val centerX: Float = DEFAULT_CENTER_X,
    private val groundY: Float = Stage.GROUND_Y,
) {

    private class Ball(val centerY: Float, val radius: Float)

    // Кисти создаются один раз: внутри draw() никаких выделений памяти — это важно для плавности.
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, HEAD_Y - HEAD_RADIUS, 0f, BOTTOM_Y + BOTTOM_RADIUS,
            Palette.SNOW, Palette.SNOW_LOWER,
            Shader.TileMode.CLAMP,
        )
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = OUTLINE_WIDTH
        color = Palette.SNOW_OUTLINE
    }
    private val coalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.COAL }
    private val cheekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.withAlpha(Palette.ROSE, CHEEK_ALPHA) }
    private val carrotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CARROT }
    private val hatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.HAT }
    private val scarfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SCARF }
    private val scarfStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.SCARF_DARK
        strokeWidth = 3f
    }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW }
    private val stickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.STICK
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
    }
    private val twigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.STICK
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
    }

    private val balls = listOf(Ball(BOTTOM_Y, BOTTOM_RADIUS), Ball(MIDDLE_Y, MIDDLE_RADIUS), Ball(HEAD_Y, HEAD_RADIUS))
    private val rect = RectF()
    private val path = Path()

    fun draw(canvas: Canvas, t: Float) {
        // Тень лежит на снегу и не должна качаться вместе со снеговиком.
        GroundShadow.draw(canvas, centerX, groundY, (BOTTOM_RADIUS * 1.05f))

        canvas.save()
        canvas.translate(centerX, groundY + sin(t * BOB_SPEED) * BOB_RANGE)

        // Руки рисуются до туловища, чтобы их основания спрятались под снежными комами.
        drawArms(canvas, t)

        for (ball in balls) {
            canvas.drawCircle(0f, ball.centerY, ball.radius, bodyPaint)
            canvas.drawCircle(0f, ball.centerY, ball.radius - OUTLINE_WIDTH / 2f, outlinePaint)
        }
        drawButtons(canvas)
        drawFace(canvas, t)
        drawScarf(canvas)
        drawHat(canvas)

        canvas.restore()
    }

    /** Руки-веточки: левая поднята и неподвижна, правая машет — поворачивается вокруг плеча. */
    private fun drawArms(canvas: Canvas, t: Float) {
        canvas.drawLine(-SHOULDER_X, SHOULDER_Y, -HAND_X, HAND_Y, stickPaint)
        canvas.drawLine(-HAND_X, HAND_Y, -HAND_X - TWIG_LONG, HAND_Y - TWIG_SHORT, twigPaint)
        canvas.drawLine(-HAND_X, HAND_Y, -HAND_X - TWIG_SHORT, HAND_Y + TWIG_SHORT, twigPaint)

        canvas.save()
        canvas.rotate(waveAngle(t), SHOULDER_X, SHOULDER_Y)
        canvas.drawLine(SHOULDER_X, SHOULDER_Y, HAND_X, HAND_Y, stickPaint)
        canvas.drawLine(HAND_X, HAND_Y, HAND_X + TWIG_LONG, HAND_Y - TWIG_SHORT, twigPaint)
        canvas.drawLine(HAND_X, HAND_Y, HAND_X + TWIG_SHORT, HAND_Y + TWIG_SHORT, twigPaint)
        canvas.restore()
    }

    /**
     * Угол правой руки: несколько секунд снеговик машет, затем отдыхает до следующего раза.
     * Огибающая sin(pi * phase) делает начало и конец взмаха плавными.
     */
    private fun waveAngle(t: Float): Float {
        val phase = (t % WAVE_PERIOD) / WAVE_DURATION
        if (phase >= 1f) return 0f
        val envelope = sin(phase * PI).toFloat()
        return -sin(phase * WAVE_SWINGS * TAU) * WAVE_DEGREES * envelope
    }

    private fun drawButtons(canvas: Canvas) {
        var y = FIRST_BUTTON_Y
        repeat(BUTTON_COUNT) {
            canvas.drawCircle(0f, y, BUTTON_RADIUS, coalPaint)
            y += BUTTON_SPACING
        }
    }

    private fun drawFace(canvas: Canvas, t: Float) {
        // Глаза моргают: на долю секунды превращаются в полоски.
        val blinkPhase = (t + BLINK_OFFSET) % BLINK_PERIOD
        val eyeHalfHeight = if (blinkPhase < BLINK_DURATION) EYE_RADIUS * BLINK_SQUINT else EYE_RADIUS
        for (i in 0..1) {
            val sign = if (i == 0) -1f else 1f
            rect.set(
                sign * EYE_X - EYE_RADIUS, HEAD_Y + EYE_DY - eyeHalfHeight,
                sign * EYE_X + EYE_RADIUS, HEAD_Y + EYE_DY + eyeHalfHeight,
            )
            canvas.drawOval(rect, coalPaint)
        }

        canvas.drawCircle(-CHEEK_X, HEAD_Y + CHEEK_DY, CHEEK_RADIUS, cheekPaint)
        canvas.drawCircle(CHEEK_X, HEAD_Y + CHEEK_DY, CHEEK_RADIUS, cheekPaint)

        // Морковка смотрит вправо.
        path.reset()
        path.moveTo(NOSE_X, HEAD_Y + NOSE_DY - NOSE_HALF_HEIGHT)
        path.lineTo(NOSE_TIP_X, HEAD_Y + NOSE_DY)
        path.lineTo(NOSE_X, HEAD_Y + NOSE_DY + NOSE_HALF_HEIGHT)
        path.close()
        canvas.drawPath(path, carrotPaint)

        // Улыбка — пять угольков по дуге.
        for (i in 0 until SMILE_DOTS) {
            val degrees = SMILE_START_DEGREES + (SMILE_END_DEGREES - SMILE_START_DEGREES) * i / (SMILE_DOTS - 1)
            val angle = Math.toRadians(degrees.toDouble())
            canvas.drawCircle(
                (Math.cos(angle) * SMILE_RADIUS).toFloat(),
                HEAD_Y + SMILE_DY + (Math.sin(angle) * SMILE_RADIUS).toFloat(),
                SMILE_DOT_RADIUS, coalPaint,
            )
        }
    }

    private fun drawScarf(canvas: Canvas) {
        // Сначала хвост: его верхний конец окажется под воротником.
        rect.set(SCARF_TAIL_X, NECK_Y + SCARF_TAIL_TOP, SCARF_TAIL_X + SCARF_TAIL_WIDTH, NECK_Y + SCARF_TAIL_LENGTH)
        canvas.drawRoundRect(rect, 8f, 8f, scarfPaint)

        rect.set(-NECK_HALF_WIDTH, NECK_Y - BAND_HALF_HEIGHT, NECK_HALF_WIDTH, NECK_Y + BAND_HALF_HEIGHT)
        canvas.drawRoundRect(rect, BAND_HALF_HEIGHT, BAND_HALF_HEIGHT, scarfPaint)

        // Полоски-бахрома на конце хвоста.
        var y = NECK_Y + SCARF_TAIL_LENGTH - FRINGE_INSET
        repeat(FRINGE_COUNT) {
            canvas.drawLine(SCARF_TAIL_X + 3f, y, SCARF_TAIL_X + SCARF_TAIL_WIDTH - 3f, y, scarfStripePaint)
            y -= FRINGE_SPACING
        }
    }

    private fun drawHat(canvas: Canvas) {
        path.reset()
        path.moveTo(-CAP_BASE_HALF, HEAD_Y + CAP_BASE_DY)
        path.cubicTo(-46f, HEAD_Y - 88f, 4f, HEAD_Y - 116f, CAP_TIP_X, HEAD_Y + CAP_TIP_DY)
        path.lineTo(CAP_BASE_HALF, HEAD_Y + CAP_BASE_DY)
        path.close()
        canvas.drawPath(path, hatPaint)

        canvas.drawCircle(CAP_TIP_X, HEAD_Y + CAP_TIP_DY, POMPOM_RADIUS, snowPaint)

        rect.set(-BRIM_HALF_WIDTH, HEAD_Y + BRIM_TOP_DY, BRIM_HALF_WIDTH, HEAD_Y + BRIM_BOTTOM_DY)
        canvas.drawRoundRect(rect, BRIM_HALF_HEIGHT, BRIM_HALF_HEIGHT, snowPaint)
    }

    private companion object {
        const val DEFAULT_CENTER_X = 810f

        // Комья — снизу вверх. Смещения по вертикали отрицательные: ось Y на холсте направлена вниз.
        const val BOTTOM_Y = -93f
        const val BOTTOM_RADIUS = 93f
        const val MIDDLE_Y = -225f
        const val MIDDLE_RADIUS = 70f
        const val HEAD_Y = -327f
        const val HEAD_RADIUS = 50f

        const val OUTLINE_WIDTH = 3.5f

        const val SHOULDER_X = 52f
        const val SHOULDER_Y = -238f
        const val HAND_X = 130f
        const val HAND_Y = -285f
        const val TWIG_LONG = 22f
        const val TWIG_SHORT = 13f
        const val WAVE_PERIOD = 9f
        const val WAVE_DURATION = 2.4f
        const val WAVE_SWINGS = 2f
        const val WAVE_DEGREES = 24f

        const val BUTTON_COUNT = 3
        const val FIRST_BUTTON_Y = -252f
        const val BUTTON_SPACING = 28f
        const val BUTTON_RADIUS = 5f

        const val EYE_X = 18f
        const val EYE_DY = -11f
        const val EYE_RADIUS = 5.8f
        const val BLINK_PERIOD = 4.6f
        const val BLINK_DURATION = 0.14f
        const val BLINK_OFFSET = 1.3f
        const val BLINK_SQUINT = 0.15f

        const val CHEEK_X = 31f
        const val CHEEK_DY = 9f
        const val CHEEK_RADIUS = 9.5f
        const val CHEEK_ALPHA = 110

        const val NOSE_X = 4f
        const val NOSE_DY = 5f
        const val NOSE_TIP_X = 52f
        const val NOSE_HALF_HEIGHT = 8f

        const val SMILE_DOTS = 5
        const val SMILE_DY = 4f
        const val SMILE_RADIUS = 27f
        const val SMILE_START_DEGREES = 38f
        const val SMILE_END_DEGREES = 142f
        const val SMILE_DOT_RADIUS = 2.8f

        const val NECK_Y = -292f
        const val NECK_HALF_WIDTH = 64f
        const val BAND_HALF_HEIGHT = 12f
        const val SCARF_TAIL_X = 24f
        const val SCARF_TAIL_TOP = 4f
        const val SCARF_TAIL_WIDTH = 26f
        const val SCARF_TAIL_LENGTH = 70f
        const val FRINGE_COUNT = 3
        const val FRINGE_INSET = 8f
        const val FRINGE_SPACING = 9f

        const val CAP_BASE_HALF = 50f
        const val CAP_BASE_DY = -35f
        const val CAP_TIP_X = 46f
        const val CAP_TIP_DY = -105f
        const val POMPOM_RADIUS = 11f
        const val BRIM_HALF_WIDTH = 56f
        const val BRIM_TOP_DY = -45f
        const val BRIM_BOTTOM_DY = -25f
        const val BRIM_HALF_HEIGHT = 10f

        const val BOB_SPEED = 1.5f
        const val BOB_RANGE = 3f
    }
}
