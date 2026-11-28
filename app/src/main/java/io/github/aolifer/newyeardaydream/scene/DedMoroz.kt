package io.github.aolifer.newyeardaydream.scene

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Дед Мороз с мешком подарков за плечами.
 *
 * Раз в несколько минут он неспешно проходит через весь экран: сначала слева направо,
 * в следующий раз справа налево — и так всю смену. Между проходами его на поляне нет.
 *
 * Расписание выводится прямо из времени сцены [t][draw], поэтому кадр не зависит от того,
 * какие кадры рисовали до него. Фигура нарисована примитивами Canvas, как снеговик и домик:
 * кисти и пути создаются один раз, в кадре нет выделений памяти.
 */
internal class DedMoroz(private val groundY: Float = DEFAULT_GROUND_Y) {

    /** Границы прохода: чуть за краем видимой части, чтобы Дед Мороз целиком скрывался за кадром. */
    private var walkLeft = -OFF_SCREEN_MARGIN
    private var walkRight = Stage.DESIGN_WIDTH + OFF_SCREEN_MARGIN

    fun resize(stage: Stage) {
        walkLeft = stage.left - OFF_SCREEN_MARGIN
        walkRight = stage.right + OFF_SCREEN_MARGIN
    }

    fun draw(canvas: Canvas, t: Float) {
        val x = positionAt(t, walkLeft, walkRight) ?: return
        val phase = t * STRIDE_OMEGA
        val movesRight = (t / CYCLE_SECONDS).toInt() % 2 == 0

        GroundShadow.draw(canvas, x, groundY, SHADOW_HALF_WIDTH)

        canvas.save()
        canvas.translate(x, groundY)
        // Фигура нарисована идущей вправо; на обратном пути просто отражаем её.
        if (!movesRight) canvas.scale(-1f, 1f)
        canvas.rotate(LEAN_DEGREES)

        // Ноги стоят на снегу: корпус качается и «подскакивает», стопы остаются у земли.
        // Переносимая стопа приподнята, опорная — на снегу.
        val swing = sin(phase)
        drawLeg(canvas, -swing, maxOf(0f, -cos(phase)) * STEP_LIFT, far = true)
        drawLeg(canvas, swing, maxOf(0f, cos(phase)) * STEP_LIFT, far = false)

        val bob = -BOB_AMPLITUDE * (1f + cos(2f * phase)) / 2f
        canvas.save()
        canvas.translate(0f, bob)
        // Плечи уходят в противоход бёдрам — лёгкое «переваливание» вместо жёсткой куклы.
        canvas.rotate(SWAY_DEGREES * sin(phase), 0f, HIP_Y)

        drawSack(canvas, phase)
        drawCoat(canvas)
        drawHead(canvas, phase)
        drawArm(canvas)

        canvas.restore()
        canvas.restore()
    }

    /** Штаны и валенок: штаны — толстая линия от бедра до щиколотки, поверх — валенок с белым верхом. */
    private fun drawLeg(canvas: Canvas, swing: Float, lift: Float, far: Boolean) {
        val footX = swing * STEP_SWING
        val footBottom = -2f - lift
        val bootTop = footBottom - BOOT_HEIGHT

        legPaint.color = if (far) Palette.DED_COAT_DARK else Palette.DED_COAT
        canvas.drawLine(0f, HIP_Y + LEG_TOP_MARGIN, footX, bootTop + LEG_BOTTOM_MARGIN, legPaint)

        bootRect.set(footX - BOOT_HEEL, bootTop, footX + BOOT_TOE, footBottom)
        bootPaint.color = if (far) Palette.DED_BOOT_DARK else Palette.DED_BOOT
        canvas.drawRoundRect(bootRect, BOOT_CORNER, BOOT_CORNER, bootPaint)

        cuffRect.set(footX - BOOT_HEEL - 2f, bootTop - CUFF_HEIGHT, footX + BOOT_TOE - 6f, bootTop + 6f)
        cuffPaint.color = if (far) Palette.SNOW_LOWER else Palette.TREE_SNOW
        canvas.drawRoundRect(cuffRect, CUFF_CORNER, CUFF_CORNER, cuffPaint)
    }

    /** Мешок за спиной: тяжёлая «груша», выглядывающая из-за плеча; из верхнего края — подарки. */
    private fun drawSack(canvas: Canvas, phase: Float) {
        canvas.save()
        // Мешок чуть запаздывает за корпусом: покачивается, как будто тяжёлый.
        canvas.rotate(SACK_SWAY_DEGREES * sin(phase - SACK_LAG), SACK_PIVOT_X, SACK_PIVOT_Y)

        // Тело мешка: верх поднимается за спиной почти до шапки, угол у плеча держит рука.
        sackBodyPath.rewind()
        sackBodyPath.moveTo(-40f, -336f)
        sackBodyPath.quadTo(-84f, -382f, -114f, -338f)
        sackBodyPath.quadTo(-136f, -296f, -124f, -240f)
        sackBodyPath.quadTo(-112f, -196f, -68f, -190f)
        sackBodyPath.quadTo(-30f, -194f, -26f, -238f)
        sackBodyPath.quadTo(-26f, -292f, -40f, -336f)
        sackBodyPath.close()
        canvas.drawPath(sackBodyPath, sackPaint)

        // Тень по нижнему краю, чтобы мешок читался объёмным.
        sackShadePath.rewind()
        sackShadePath.moveTo(-124f, -240f)
        sackShadePath.quadTo(-112f, -196f, -68f, -190f)
        sackShadePath.quadTo(-42f, -192f, -32f, -214f)
        sackShadePath.quadTo(-56f, -208f, -84f, -206f)
        sackShadePath.quadTo(-108f, -206f, -124f, -240f)
        sackShadePath.close()
        canvas.drawPath(sackShadePath, sackShadePaint)

        // Тёмный проём у верхнего края мешка: овал выступает над кромкой ровно там,
        // откуда торчат подарки, а правый край проёма прижимает варежка.
        canvas.save()
        canvas.translate(MOUTH_X, MOUTH_Y)
        canvas.rotate(MOUTH_DEGREES)
        mouthRect.set(-MOUTH_HALF_WIDTH, -MOUTH_HALF_HEIGHT, MOUTH_HALF_WIDTH, MOUTH_HALF_HEIGHT)
        canvas.drawOval(mouthRect, mouthPaint)
        canvas.restore()

        // Подарки сидят в проёме, между ними видна тёмная глубина мешка.
        drawGift(canvas, -74f, -352f, -14f, backGift = true)
        drawGift(canvas, -54f, -346f, -8f, backGift = false)

        canvas.restore()
    }

    /** Подарок в горловине: коробка с лентой крест-накрест, чуть повёрнутая. */
    private fun drawGift(canvas: Canvas, centerX: Float, centerY: Float, degrees: Float, backGift: Boolean) {
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(degrees)
        giftRect.set(-GIFT_HALF_WIDTH, -GIFT_HALF_HEIGHT, GIFT_HALF_WIDTH, GIFT_HALF_HEIGHT)
        canvas.drawRoundRect(giftRect, 3f, 3f, if (backGift) backGiftPaint else giftPaint)
        canvas.drawRect(-RIBBON_HALF_WIDTH, -GIFT_HALF_HEIGHT, RIBBON_HALF_WIDTH, GIFT_HALF_HEIGHT, ribbonPaint)
        canvas.drawRect(-GIFT_HALF_WIDTH, -RIBBON_HALF_WIDTH, GIFT_HALF_WIDTH, RIBBON_HALF_WIDTH, ribbonPaint)
        canvas.restore()
    }

    /** Шуба до ниже колена: тёплая, с опушкой по подолу и притенённой спиной. */
    private fun drawCoat(canvas: Canvas) {
        canvas.drawPath(coatPath, coatPaint)
        canvas.drawPath(coatShadePath, coatDarkPaint)

        hemRect.set(-68f, -146f, 62f, -120f)
        canvas.drawRoundRect(hemRect, HEM_CORNER, HEM_CORNER, furPaint)
        hemRect.set(-68f, -132f, 62f, -120f)
        canvas.drawRoundRect(hemRect, HEM_CORNER, HEM_CORNER, furShadePaint)
    }

    /** Голова: лицо, борода до груди, усы, нос, шапка с отворотом. */
    private fun drawHead(canvas: Canvas, phase: Float) {
        canvas.drawCircle(FACE_X, FACE_Y, FACE_RADIUS, skinPaint)

        // Борода чуть отстаёт от головы: при шаге «полощется» по ветру.
        canvas.save()
        canvas.translate(sin(phase - BEARD_LAG) * BEARD_SWAY, 0f)
        canvas.drawPath(beardPath, beardPaint)
        canvas.restore()

        drawMustache(canvas, MUSTACHE_FAR_X, MUSTACHE_FAR_Y, MUSTACHE_FAR_DEGREES)
        drawMustache(canvas, MUSTACHE_NEAR_X, MUSTACHE_NEAR_Y, MUSTACHE_NEAR_DEGREES)

        canvas.drawCircle(NOSE_X, NOSE_Y, NOSE_RADIUS, nosePaint)
        canvas.drawCircle(CHEEK_X, CHEEK_Y, CHEEK_RADIUS, cheekPaint)

        eyeRect.set(EYE_X - EYE_HALF_WIDTH, EYE_Y - EYE_HALF_HEIGHT, EYE_X + EYE_HALF_WIDTH, EYE_Y + EYE_HALF_HEIGHT)
        canvas.drawOval(eyeRect, eyePaint)

        canvas.drawPath(browPath, browPaint)

        canvas.drawPath(hatCrownPath, coatPaint)
        canvas.drawPath(hatTipPath, coatDarkPaint)
        canvas.drawCircle(HAT_POMPOM_X, HAT_POMPOM_Y, HAT_POMPOM_RADIUS, beardPaint)
        // Прямая опушка лежит на круглом лице: её края совпадают с изгибом головы,
        // поэтому нигде не остаётся щели фона между опушкой и лицом.
        hatBandRect.set(HAT_BAND_LEFT, HAT_BAND_TOP, HAT_BAND_RIGHT, HAT_BAND_BOTTOM)
        canvas.drawRoundRect(hatBandRect, HAT_BAND_CORNER, HAT_BAND_CORNER, furPaint)
    }

    private fun drawMustache(canvas: Canvas, centerX: Float, centerY: Float, degrees: Float) {
        canvas.save()
        canvas.rotate(degrees, centerX, centerY)
        mustacheRect.set(centerX - MUSTACHE_HALF_LENGTH, centerY - MUSTACHE_HALF_HEIGHT, centerX + MUSTACHE_HALF_LENGTH, centerY + MUSTACHE_HALF_HEIGHT)
        canvas.drawOval(mustacheRect, beardPaint)
        canvas.restore()
    }

    /** Ближняя рука держит горловину мешка: рукав идёт от пояса к плечу, варежка — на завязке. */
    private fun drawArm(canvas: Canvas) {
        // Сначала рукав потемнее и пошире — получается контур, отделяющий рукав от шубы и бороды.
        armPaint.color = Palette.DED_COAT_DARK
        armPaint.strokeWidth = ARM_WIDTH + ARM_OUTLINE
        canvas.drawPath(sleevePath, armPaint)
        armPaint.color = Palette.DED_COAT
        armPaint.strokeWidth = ARM_WIDTH
        canvas.drawPath(sleevePath, armPaint)

        canvas.drawCircle(CUFF_X, CUFF_Y, CUFF_RADIUS, furPaint)
        canvas.drawCircle(MITTEN_X, MITTEN_Y, MITTEN_RADIUS, beardPaint)
        canvas.drawCircle(MITTEN_X + THUMB_DX, MITTEN_Y + THUMB_DY, THUMB_RADIUS, beardPaint)
    }

    // Шуба, шапка, борода, бровь и рукав не меняют форму — пути собраны один раз.
    private val coatPath = Path().apply {
        moveTo(-62f, -128f)
        quadTo(-66f, -220f, -54f, -296f)
        quadTo(-46f, -316f, -18f, -320f)
        quadTo(14f, -322f, 30f, -302f)
        quadTo(48f, -276f, 50f, -232f)
        quadTo(56f, -196f, 52f, -160f)
        quadTo(50f, -140f, 56f, -128f)
        quadTo(-4f, -112f, -62f, -128f)
        close()
    }
    private val coatShadePath = Path().apply {
        moveTo(-62f, -128f)
        quadTo(-66f, -220f, -54f, -296f)
        quadTo(-42f, -288f, -44f, -232f)
        quadTo(-46f, -172f, -42f, -128f)
        close()
    }
    private val beardPath = Path().apply {
        moveTo(58f, -346f)
        quadTo(64f, -318f, 58f, -284f)
        quadTo(56f, -252f, 62f, -232f)
        quadTo(40f, -216f, 18f, -224f)
        quadTo(2f, -212f, -12f, -226f)
        quadTo(-28f, -214f, -36f, -232f)
        quadTo(-42f, -266f, -34f, -300f)
        quadTo(-28f, -330f, -22f, -346f)
        close()
    }
    private val browPath = Path().apply {
        moveTo(14f, -377f)
        quadTo(28f, -384f, 42f, -376f)
    }
    private val hatCrownPath = Path().apply {
        moveTo(-26f, -410f)
        cubicTo(-38f, -452f, -16f, -478f, 10f, -474f)
        cubicTo(36f, -470f, 46f, -442f, 44f, -410f)
        close()
    }
    private val hatTipPath = Path().apply {
        moveTo(-22f, -412f)
        quadTo(-54f, -438f, -74f, -426f)
        quadTo(-88f, -416f, -76f, -402f)
        quadTo(-52f, -390f, -22f, -402f)
        close()
    }
    private val sleevePath = Path().apply {
        // Рукав идёт от пояса к плечу: пересекает только нижнюю часть бороды, лицо остаётся открытым.
        moveTo(30f, -212f)
        quadTo(0f, -292f, -32f, -316f)
    }
    private val sackBodyPath = Path()
    private val sackShadePath = Path()

    private val coatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_COAT }
    private val coatDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_COAT_DARK }
    private val sackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_SACK }
    private val sackShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_SACK_DARK }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_SACK_MOUTH }
    private val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_SKIN }
    private val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.DED_NOSE }
    private val cheekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.withAlpha(Palette.ROSE, CHEEK_ALPHA) }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.COAL }
    private val giftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.GIFT_BLUE }
    private val backGiftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.GIFT_PURPLE }
    private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW }
    private val furPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TREE_SNOW }
    private val furShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW_LOWER }
    private val beardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SNOW }
    private val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TREE_SNOW
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    private val legPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = LEG_WIDTH
        strokeCap = Paint.Cap.ROUND
    }
    private val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ARM_WIDTH
        strokeCap = Paint.Cap.ROUND
    }
    private val bootPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cuffPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val bootRect = RectF()
    private val cuffRect = RectF()
    private val hemRect = RectF()
    private val eyeRect = RectF()
    private val mustacheRect = RectF()
    private val hatBandRect = RectF()
    private val giftRect = RectF()
    private val mouthRect = RectF()

    internal companion object {

        /** Пауза между проходами: пару минуты на поляне никого нет. */
        const val PAUSE_SECONDS = 120f

        /** Один проход через весь экран. */
        const val WALK_SECONDS = 50f

        /** Пауза и проход вместе. */
        const val CYCLE_SECONDS = PAUSE_SECONDS + WALK_SECONDS

        /** Дед Мороз выходит из-за кадра и уходит за него с запасом на мешок и бороду. */
        const val OFF_SCREEN_MARGIN = 170f

        /**
         * Полный цикл шага (две ступни) длится 2.2 секунды. Размах ноги при этом подобран
         * к скорости прохода: опорная стопа почти не скользит по снегу, а шаг остаётся неспешным.
         */
        const val STRIDE_OMEGA = TAU / 2.2f

        /**
         * Где Дед Мороз стоит в момент [t]: координата [x] либо `null`, когда он за кадром.
         * Чётные проходы — слева направо, нечётные — справа налево.
         */
        fun positionAt(t: Float, walkLeft: Float, walkRight: Float): Float? {
            if (t < 0f) return null
            val cycle = t % CYCLE_SECONDS
            if (cycle < PAUSE_SECONDS) return null
            val progress = (cycle - PAUSE_SECONDS) / WALK_SECONDS
            return if ((t / CYCLE_SECONDS).toInt() % 2 == 0) {
                lerp(walkLeft, walkRight, progress)
            } else {
                lerp(walkRight, walkLeft, progress)
            }
        }

        const val DEFAULT_GROUND_Y = 985f

        const val STEP_SWING = 22f
        const val STEP_LIFT = 15f
        const val HIP_Y = -160f
        const val LEG_WIDTH = 22f
        const val LEG_TOP_MARGIN = 10f
        const val LEG_BOTTOM_MARGIN = 6f
        const val BOOT_HEIGHT = 32f
        const val BOOT_HEEL = 13f
        const val BOOT_TOE = 26f
        const val BOOT_CORNER = 9f
        const val CUFF_HEIGHT = 10f
        const val CUFF_CORNER = 6f

        const val BOB_AMPLITUDE = 4.5f
        const val SWAY_DEGREES = 2.2f
        const val LEAN_DEGREES = 3.5f
        const val SACK_SWAY_DEGREES = 1.6f
        const val SACK_LAG = 0.8f
        const val SACK_PIVOT_X = -40f
        const val SACK_PIVOT_Y = -300f

        const val BEARD_SWAY = 3f
        const val BEARD_LAG = 0.9f

        const val FACE_X = 14f
        const val FACE_Y = -358f
        const val FACE_RADIUS = 46f
        const val NOSE_X = 52f
        const val NOSE_Y = -347f
        const val NOSE_RADIUS = 8.5f
        const val CHEEK_X = 36f
        const val CHEEK_Y = -361f
        const val CHEEK_RADIUS = 9f
        const val CHEEK_ALPHA = 100
        const val EYE_X = 28f
        const val EYE_Y = -368f
        const val EYE_HALF_WIDTH = 4.5f
        const val EYE_HALF_HEIGHT = 5.5f

        const val MUSTACHE_FAR_X = 28f
        const val MUSTACHE_FAR_Y = -336f
        const val MUSTACHE_FAR_DEGREES = -6f
        const val MUSTACHE_NEAR_X = 48f
        const val MUSTACHE_NEAR_Y = -338f
        const val MUSTACHE_NEAR_DEGREES = 14f
        const val MUSTACHE_HALF_LENGTH = 14f
        const val MUSTACHE_HALF_HEIGHT = 7f

        // Прямая опушка лежит на круглом лице: её края совпадают с изгибом головы,
        // поэтому нигде не остаётся щели фона между опушкой и лицом.
        const val HAT_BAND_LEFT = -26f
        const val HAT_BAND_TOP = -416f
        const val HAT_BAND_RIGHT = 54f
        const val HAT_BAND_BOTTOM = -386f
        const val HAT_BAND_CORNER = 15f
        const val HAT_POMPOM_X = -80f
        const val HAT_POMPOM_Y = -408f
        const val HAT_POMPOM_RADIUS = 10f

        const val ARM_WIDTH = 20f
        const val ARM_OUTLINE = 5f
        const val CUFF_X = -38f
        const val CUFF_Y = -318f
        const val CUFF_RADIUS = 10f
        const val MITTEN_X = -48f
        const val MITTEN_Y = -328f
        const val MITTEN_RADIUS = 11f
        const val THUMB_DX = 8f
        const val THUMB_DY = -8f
        const val THUMB_RADIUS = 5.5f

        const val HEM_CORNER = 12f
        const val SHADOW_HALF_WIDTH = 70f

        // Проём мешка: тёмный овал, чуть выступающий над кромкой, куда «упакованы» подарки.
        const val MOUTH_X = -62f
        const val MOUTH_Y = -344f
        const val MOUTH_DEGREES = -6f
        const val MOUTH_HALF_WIDTH = 28f
        const val MOUTH_HALF_HEIGHT = 14f

        const val GIFT_HALF_WIDTH = 11f
        const val GIFT_HALF_HEIGHT = 9.5f
        const val RIBBON_HALF_WIDTH = 2.2f
    }
}
