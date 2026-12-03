package io.github.aolifer.newyeardaydream.scene

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import io.github.aolifer.newyeardaydream.R
import kotlin.math.PI
import kotlin.math.sin

/** Дети на переднем плане: мягко дышат и покачиваются, моргают каждый в своём ритме. */
internal class Children(context: Context) {

    private val children: Array<Child>

    init {
        // Атлас без density-масштабирования; декодирование и разрезание — только при создании сцены.
        val atlas = checkNotNull(BitmapFactory.decodeResource(context.resources, R.drawable.children_atlas))
        children = arrayOf(
            Child(
                atlas, Rect(160, 12, 578, 1012), 1020f, 960f, 310f,
                phase = 0.3f, blinkPeriod = 5.3f, blinkOffset = 1.2f,
                leftEye = Eye(182f, 138f, 17f, 7f, 0xFFD89974.toInt(), 0xFFECA984.toInt()),
                rightEye = Eye(250f, 133f, 17f, 7f, 0xFFE9B290.toInt(), 0xFFEEAD8B.toInt()),
            ),
            Child(
                atlas, Rect(592, 76, 980, 1012), 1160f, 960f, 290f,
                phase = 2.5f, blinkPeriod = 4.7f, blinkOffset = 2.8f,
                leftEye = Eye(158f, 120f, 19f, 8f, 0xFFC48663.toInt(), 0xFFF2AF8A.toInt()),
                rightEye = Eye(226f, 124f, 19f, 8f, 0xFFD49270.toInt(), 0xFFF7B694.toInt()),
            ),
            Child(
                atlas, Rect(1038, 338, 1378, 1012), 1288f, 975f, 195f,
                phase = 4.3f, blinkPeriod = 4.1f, blinkOffset = 0.4f,
                leftEye = Eye(117f, 123f, 11f, 5f, 0xFFCE9373.toInt(), 0xFFEEBAA2.toInt()),
                rightEye = Eye(162f, 117f, 12f, 5f, 0xFFCD9276.toInt(), 0xFFDAA187.toInt()),
            ),
        )
        // Каждая фигура владеет своим bitmap; большой исходный атлас больше не нужен.
        atlas.recycle()
    }

    fun draw(canvas: Canvas, t: Float) {
        for (child in children) child.draw(canvas, t)
    }

    private class Eye(
        val x: Float,
        val y: Float,
        val halfWidth: Float,
        val halfHeight: Float,
        skinTop: Int,
        skinBottom: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                x, y - halfHeight, x, y + halfHeight,
                skinTop, skinBottom, Shader.TileMode.CLAMP,
            )
        }
    }

    private class Child(
        atlas: Bitmap,
        crop: Rect,
        private val centerX: Float,
        private val groundY: Float,
        height: Float,
        private val phase: Float,
        private val blinkPeriod: Float,
        private val blinkOffset: Float,
        private val leftEye: Eye,
        private val rightEye: Eye,
    ) {
        private val bitmap = Bitmap.createBitmap(atlas, crop.left, crop.top, crop.width(), crop.height())
        private val scale = height / bitmap.height
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val lash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(97, 67, 57)
            style = Paint.Style.STROKE
            strokeWidth = 1.7f
            strokeCap = Paint.Cap.ROUND
        }
        private val path = Path()
        private val vertices = FloatArray((MESH_COLUMNS + 1) * (MESH_ROWS + 1) * 2)
        private val shadowWidth = height * 0.14f
        private var headX = 0f
        private var headY = 0f

        fun draw(canvas: Canvas, t: Float) {
            GroundShadow.draw(canvas, centerX, groundY, shadowWidth)
            updateMesh(t)
            canvas.save()
            canvas.translate(centerX - bitmap.width * scale / 2f, groundY - bitmap.height * scale)
            canvas.scale(scale, scale)
            canvas.drawBitmapMesh(bitmap, MESH_COLUMNS, MESH_ROWS, vertices, 0, null, 0, paint)

            // Верхние ряды сетки двигаются целиком: лицо не растягивается, веки следуют за глазами.
            val blinkPhase = (t + blinkOffset) % blinkPeriod
            if (blinkPhase < BLINK_SECONDS) {
                val closure = sin(blinkPhase / BLINK_SECONDS * PI).toFloat()
                canvas.save()
                canvas.translate(headX, headY)
                drawEyelid(canvas, leftEye, closure)
                drawEyelid(canvas, rightEye, closure)
                canvas.restore()
            }
            canvas.restore()
        }

        /** Нижняя четверть неподвижна: стопы не скользят, тень остаётся под ногами. */
        private fun updateMesh(t: Float) {
            headX = sin(t * 0.68f + phase) * 1.05f / scale
            headY = -sin(t * 1.7f + phase) * 0.85f / scale
            val breath = sin(t * 1.7f + phase) * 0.65f / scale
            var index = 0
            for (row in 0..MESH_ROWS) {
                val fraction = row.toFloat() / MESH_ROWS
                // Верхние три ряда (голова и шея) жёсткие; грудь и пояс плавно принимают движение.
                val blend = ((0.75f - fraction) / 0.5f).coerceIn(0f, 1f)
                val influence = blend * blend * (3f - 2f * blend)
                val chest = if (fraction >= 0.25f && fraction <= 0.75f) sin((fraction - 0.25f) * TAU) else 0f
                for (column in 0..MESH_COLUMNS) {
                    val side = column.toFloat() / MESH_COLUMNS * 2f - 1f
                    vertices[index++] = bitmap.width * column.toFloat() / MESH_COLUMNS +
                        influence * headX + side * chest * breath
                    vertices[index++] = bitmap.height * fraction + influence * headY
                }
            }
        }

        /** Закрывается только глаз, без смещения бровей, оправы и остального лица. */
        private fun drawEyelid(canvas: Canvas, eye: Eye, closure: Float) {
            val left = eye.x - eye.halfWidth * 1.1f
            val right = eye.x + eye.halfWidth * 1.1f
            // У квадратичной кривой вершина вдвое ближе, чем управляющая точка.
            val upper = eye.y - eye.halfHeight * 2.3f
            val lower = upper + eye.halfHeight * 4.6f * closure
            path.rewind()
            path.moveTo(left, eye.y)
            path.quadTo(eye.x, upper, right, eye.y)
            path.quadTo(eye.x, lower, left, eye.y)
            path.close()
            canvas.drawPath(path, eye.paint)
            path.rewind()
            path.moveTo(eye.x - eye.halfWidth, eye.y)
            // При закрытии линия ложится почти посередине глаза, а не под пустым белком.
            val lashY = upper + (eye.y + eye.halfHeight * 0.5f - upper) * closure
            path.quadTo(eye.x, lashY, eye.x + eye.halfWidth, eye.y)
            canvas.drawPath(path, lash)
        }
    }

    private companion object {
        const val MESH_COLUMNS = 2
        const val MESH_ROWS = 8
        const val BLINK_SECONDS = 0.18f
    }
}
