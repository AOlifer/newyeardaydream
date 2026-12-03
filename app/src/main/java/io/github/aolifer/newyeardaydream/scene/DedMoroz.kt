package io.github.aolifer.newyeardaydream.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Дед Мороз с мешком подарков за плечами.
 *
 * Раз в несколько минут он неспешно проходит через весь экран: сначала слева направо,
 * в следующий раз справа налево — и так всю смену. Между проходами его на поляне нет.
 *
 * Расписание выводится прямо из времени сцены [t][draw], поэтому кадр не зависит от того,
 * какие кадры рисовали до него.
 *
 * Фигура собрана из примитивов Canvas, как снеговик и домик, но в кадре они не рисуются:
 * сорок векторных фигур за кадр стоили телевизору около 6 % кадров. Они один раз, при смене
 * размера сцены, собираются в шесть растровых слоёв — две ноги, мешок, корпус, борода
 * и голова с рукой, — и кадр сводится к шести быстрым drawBitmap с поворотами и сдвигами.
 * В кадре нет выделений памяти.
 */
internal class DedMoroz(private val groundY: Float = DEFAULT_GROUND_Y) {

    /** Растровый слой фигуры: рисунок и его прямоугольник в координатах фигуры (точка опоры — ноль). */
    private class Layer(val bitmap: Bitmap, val bounds: RectF)

    /** Слои в порядке удаления от зрителя: ноги под корпусом, мешок за спиной, борода между корпусом и головой. */
    private class Layers(
        val farLeg: Layer,
        val nearLeg: Layer,
        val sack: Layer,
        val body: Layer,
        val beard: Layer,
        val head: Layer,
    )

    /** Границы прохода: чуть за краем видимой части, чтобы Дед Мороз целиком скрывался за кадром. */
    private var walkLeft = -OFF_SCREEN_MARGIN
    private var walkRight = Stage.DESIGN_WIDTH + OFF_SCREEN_MARGIN

    /** Во сколько раз слои крупнее своих размеров: единица — до Full HD, двойка — на 4K. */
    private var layerScale = 1f
    private var layers: Layers? = null

    fun resize(stage: Stage) {
        walkLeft = stage.left - OFF_SCREEN_MARGIN
        walkRight = stage.right + OFF_SCREEN_MARGIN
        val scale = if (stage.scale > FULL_HD_SCALE_MAX) UHD_LAYER_SCALE else 1f
        if (scale != layerScale || layers == null) {
            layerScale = scale
            layers = buildLayers()
        }
    }

    fun draw(canvas: Canvas, t: Float) {
        val x = positionAt(t, walkLeft, walkRight) ?: return
        val parts = layers ?: buildLayers().also { layers = it }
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
        drawLeg(canvas, parts.farLeg, -swing, maxOf(0f, -cos(phase)) * STEP_LIFT)
        drawLeg(canvas, parts.nearLeg, swing, maxOf(0f, cos(phase)) * STEP_LIFT)

        val bob = -BOB_AMPLITUDE * (1f + cos(2f * phase)) / 2f
        canvas.save()
        canvas.translate(0f, bob)
        // Плечи уходят в противоход бёдрам — лёгкое «переваливание» вместо жёсткой куклы.
        canvas.rotate(SWAY_DEGREES * sin(phase), 0f, HIP_Y)

        // Мешок чуть запаздывает за корпусом: покачивается, как будто тяжёлый.
        canvas.save()
        canvas.rotate(SACK_SWAY_DEGREES * sin(phase - SACK_LAG), SACK_PIVOT_X, SACK_PIVOT_Y)
        drawLayer(canvas, parts.sack)
        canvas.restore()

        drawLayer(canvas, parts.body)

        // Борода чуть отстаёт от головы: при шаге «полощется» по ветру.
        canvas.save()
        canvas.translate(sin(phase - BEARD_LAG) * BEARD_SWAY, 0f)
        drawLayer(canvas, parts.beard)
        canvas.restore()

        drawLayer(canvas, parts.head)

        canvas.restore()
        canvas.restore()
    }

    /**
     * Нога поворачивается вокруг бедра на угол, при котором стопа уходит на [swing] · [STEP_SWING] в сторону.
     * Сдвиг применяется к уже повёрнутой ноге и идёт строго по вертикали: подъём стопы на дуге
     * компенсируется, чтобы стопа ходила по прямой, а переносная ещё и приподнята на [lift].
     */
    private fun drawLeg(canvas: Canvas, leg: Layer, swing: Float, lift: Float) {
        val footX = swing * STEP_SWING
        canvas.save()
        canvas.translate(0f, LEG_LENGTH - sqrt(LEG_LENGTH * LEG_LENGTH - footX * footX) - lift)
        canvas.rotate(-Math.toDegrees(asin(footX / LEG_LENGTH).toDouble()).toFloat(), 0f, HIP_TOP_Y)
        drawLayer(canvas, leg)
        canvas.restore()
    }

    private fun drawLayer(canvas: Canvas, layer: Layer) {
        canvas.drawBitmap(layer.bitmap, null, layer.bounds, bitmapPaint)
    }

    /** Собирает слои: каждый рисуется в свой растр один раз, координаты фигуры — с запасом на сглаживание краёв. */
    private fun buildLayers(): Layers {
        val scale = layerScale
        fun layer(left: Float, top: Float, right: Float, bottom: Float, draw: (Canvas) -> Unit): Layer {
            val bitmap = Bitmap.createBitmap(
                ceil((right - left) * scale).toInt(), ceil((bottom - top) * scale).toInt(),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            canvas.translate(-left, -top)
            draw(canvas)
            // Размеры берутся из растра: на экране слой ложится пиксель в пиксель, без пересчёта.
            return Layer(bitmap, RectF(left, top, left + bitmap.width / scale, top + bitmap.height / scale))
        }

        return Layers(
            farLeg = layer(LEG_LEFT, LEG_TOP, LEG_RIGHT, LEG_BOTTOM) { drawLegShape(it, far = true) },
            nearLeg = layer(LEG_LEFT, LEG_TOP, LEG_RIGHT, LEG_BOTTOM) { drawLegShape(it, far = false) },
            sack = layer(SACK_LEFT, SACK_TOP, SACK_RIGHT, SACK_BOTTOM) { drawSackShape(it) },
            body = layer(BODY_LEFT, BODY_TOP, BODY_RIGHT, BODY_BOTTOM) { drawBodyShape(it) },
            beard = layer(BEARD_LEFT, BEARD_TOP, BEARD_RIGHT, BEARD_BOTTOM) { canvas ->
                canvas.drawPath(beardPath, beardPaint)
            },
            head = layer(HEAD_LEFT, HEAD_TOP, HEAD_RIGHT, HEAD_BOTTOM) { drawHeadShape(it) },
        )
    }

    // Далее — части фигуры в координатах фигуры. Рисуются только при сборке слоёв.

    /** Нога в нейтральной позе: штаны — толстая линия от бедра до щиколотки, валенок с белым верхом. */
    private fun drawLegShape(canvas: Canvas, far: Boolean) {
        legPaint.color = if (far) Palette.DED_COAT_DARK else Palette.DED_COAT
        canvas.drawLine(0f, HIP_TOP_Y, 0f, ANKLE_Y, legPaint)

        val bootTop = ANKLE_Y - LEG_BOTTOM_MARGIN
        bootPaint.color = if (far) Palette.DED_BOOT_DARK else Palette.DED_BOOT
        bootRect.set(-BOOT_HEEL, bootTop, BOOT_TOE, bootTop + BOOT_HEIGHT)
        canvas.drawRoundRect(bootRect, BOOT_CORNER, BOOT_CORNER, bootPaint)

        cuffPaint.color = if (far) Palette.SNOW_LOWER else Palette.TREE_SNOW
        cuffRect.set(-BOOT_HEEL - CUFF_HEEL_EXTRA, bootTop - CUFF_HEIGHT, BOOT_TOE - CUFF_TOE_INSET, bootTop + LEG_BOTTOM_MARGIN)
        canvas.drawRoundRect(cuffRect, CUFF_CORNER, CUFF_CORNER, cuffPaint)
    }

    /** Мешок за спиной: тяжёлая «груша», выглядывающая из-за плеча; из верхнего края — подарки. */
    private fun drawSackShape(canvas: Canvas) {
        canvas.drawPath(sackBodyPath, sackPaint)

        // Тень по нижнему краю, чтобы мешок читался объёмным.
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

    /** Корпус: шуба до ниже колена с опушкой по подолу и притенённой спиной; лицо лежит под бородой. */
    private fun drawBodyShape(canvas: Canvas) {
        canvas.drawPath(coatPath, coatPaint)
        canvas.drawPath(coatShadePath, coatDarkPaint)

        hemRect.set(-68f, -146f, 62f, -120f)
        canvas.drawRoundRect(hemRect, HEM_CORNER, HEM_CORNER, furPaint)
        hemRect.set(-68f, -132f, 62f, -120f)
        canvas.drawRoundRect(hemRect, HEM_CORNER, HEM_CORNER, furShadePaint)

        canvas.drawCircle(FACE_X, FACE_Y, FACE_RADIUS, skinPaint)
    }

    /** Голова поверх бороды: усы, нос, щека, глаз, шапка; поверх — ближняя рука. */
    private fun drawHeadShape(canvas: Canvas) {
        drawMustache(canvas, MUSTACHE_FAR_X, MUSTACHE_FAR_Y, MUSTACHE_FAR_DEGREES)
        drawMustache(canvas, MUSTACHE_NEAR_X, MUSTACHE_NEAR_Y, MUSTACHE_NEAR_DEGREES)

        canvas.drawCircle(NOSE_X, NOSE_Y, NOSE_RADIUS, nosePaint)
        canvas.drawCircle(CHEEK_X, CHEEK_Y, CHEEK_RADIUS, cheekPaint)

        eyeRect.set(EYE_X - EYE_HALF_WIDTH, EYE_Y - EYE_HALF_HEIGHT, EYE_X + EYE_HALF_WIDTH, EYE_Y + EYE_HALF_HEIGHT)
        canvas.drawOval(eyeRect, eyePaint)

        canvas.drawPath(browPath, browPaint)

        canvas.drawPath(hatPath, coatPaint)
        canvas.drawCircle(HAT_POMPOM_X, HAT_POMPOM_Y, HAT_POMPOM_RADIUS, beardPaint)
        // Прямая опушка лежит на круглом лице: её края совпадают с изгибом головы,
        // поэтому нигде не остаётся щели фона между опушкой и лицом.
        hatBandRect.set(HAT_BAND_LEFT, HAT_BAND_TOP, HAT_BAND_RIGHT, HAT_BAND_BOTTOM)
        canvas.drawRoundRect(hatBandRect, HAT_BAND_CORNER, HAT_BAND_CORNER, furPaint)

        // Ближняя рука держит горловину мешка: рукав идёт от пояса к плечу, варежка — на завязке.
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

    private fun drawMustache(canvas: Canvas, centerX: Float, centerY: Float, degrees: Float) {
        canvas.save()
        canvas.rotate(degrees, centerX, centerY)
        mustacheRect.set(centerX - MUSTACHE_HALF_LENGTH, centerY - MUSTACHE_HALF_HEIGHT, centerX + MUSTACHE_HALF_LENGTH, centerY + MUSTACHE_HALF_HEIGHT)
        canvas.drawOval(mustacheRect, beardPaint)
        canvas.restore()
    }

    // Шуба, мешок, шапка, борода, бровь и рукав не меняют форму — пути собраны один раз.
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
    private val sackBodyPath = Path().apply {
        // Тело мешка: верх поднимается за спиной почти до шапки, угол у плеча держит рука.
        moveTo(-40f, -336f)
        quadTo(-84f, -382f, -114f, -338f)
        quadTo(-136f, -296f, -124f, -240f)
        quadTo(-112f, -196f, -68f, -190f)
        quadTo(-30f, -194f, -26f, -238f)
        quadTo(-26f, -292f, -40f, -336f)
        close()
    }
    private val sackShadePath = Path().apply {
        moveTo(-124f, -240f)
        quadTo(-112f, -196f, -68f, -190f)
        quadTo(-42f, -192f, -32f, -214f)
        quadTo(-56f, -208f, -84f, -206f)
        quadTo(-108f, -206f, -124f, -240f)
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
    // Шапка — один замкнутый контур: тулья и свисающий за затылок кончик составляют единую фигуру,
    // а не две шапки, положенные друг на другую.
    private val hatPath = Path().apply {
        moveTo(-26f, -410f)                                    // задний нижний угол тульи, над опушкой
        quadTo(-28f, -432f, -34f, -452f)                       // затылок тульи до ложбинки
        quadTo(-46f, -448f, -46f, -438f)                       // внутренняя сторона кончика вниз
        cubicTo(-44f, -418f, -68f, -418f, -66f, -438f)         // скруглённый конец кончика
        cubicTo(-60f, -484f, -24f, -492f, 6f, -488f)           // внешняя сторона кончика до вершины
        cubicTo(26f, -486f, 42f, -450f, 44f, -410f)            // передний скат тульи
        close()
    }
    private val sleevePath = Path().apply {
        // Рукав идёт от пояса к плечу: пересекает только нижнюю часть бороды, лицо остаётся открытым.
        moveTo(30f, -212f)
        quadTo(0f, -292f, -32f, -316f)
    }

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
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

        // Нога в нейтральной позе: бедро, щиколотка и длина от бедра до щиколотки;
        // валенок заканчивается на [FOOT_CLEARANCE] выше точки опоры.
        const val HIP_TOP_Y = HIP_Y + LEG_TOP_MARGIN
        const val FOOT_CLEARANCE = 2f
        const val LEG_BOTTOM_MARGIN = 6f
        const val BOOT_HEIGHT = 32f
        const val ANKLE_Y = -FOOT_CLEARANCE - BOOT_HEIGHT + LEG_BOTTOM_MARGIN
        const val LEG_LENGTH = ANKLE_Y - HIP_TOP_Y

        const val BOOT_HEEL = 13f
        const val BOOT_TOE = 26f
        const val BOOT_CORNER = 9f
        const val CUFF_HEIGHT = 10f
        const val CUFF_HEEL_EXTRA = 2f
        const val CUFF_TOE_INSET = 6f
        const val CUFF_CORNER = 6f

        // Прямоугольники слоёв в координатах фигуры, с запасом в несколько пикселей на сглаживание краёв.
        const val LEG_LEFT = -18f
        const val LEG_TOP = -164f
        const val LEG_RIGHT = 30f
        const val LEG_BOTTOM = 0f

        const val SACK_LEFT = -140f
        const val SACK_TOP = -378f
        const val SACK_RIGHT = -16f
        const val SACK_BOTTOM = -180f

        const val BODY_LEFT = -72f
        const val BODY_TOP = -408f
        const val BODY_RIGHT = 64f
        const val BODY_BOTTOM = -108f

        const val BEARD_LEFT = -46f
        const val BEARD_TOP = -352f
        const val BEARD_RIGHT = 68f
        const val BEARD_BOTTOM = -210f

        const val HEAD_LEFT = -94f
        const val HEAD_TOP = -496f
        const val HEAD_RIGHT = 66f
        const val HEAD_BOTTOM = -196f

        /** До такого масштаба виртуального холста хватает слоёв в единицу; крупнее — впритык к 4K нужны вдвое плотнее. */
        const val FULL_HD_SCALE_MAX = 1.25f
        const val UHD_LAYER_SCALE = 2f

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
        const val HAT_POMPOM_X = -56f
        const val HAT_POMPOM_Y = -422f
        const val HAT_POMPOM_RADIUS = 10.5f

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
