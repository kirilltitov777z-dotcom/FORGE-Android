package com.forge.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun dp(context: Context, value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

class SkinArtView(context: Context, private val skin: Skin) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = min(width / 120f, height / 64f)
        if (s <= 0f) return
        val ox = (width - 120f * s) / 2f
        val oy = (height - 64f * s) / 2f
        val shapes = weaponShapes(skin.weapon)
        val base = Palette.hsl(skin.hue, skin.sat, skin.light)
        val light = Palette.hsl(skin.hue, skin.sat, min(92, skin.light + 16))
        val dark = Palette.hsl(skin.hue + 20, skin.sat, maxOf(10, skin.light - 16))
        for (i in shapes.indices) {
            val pts = shapes[i]
            val path = Path()
            path.moveTo(ox + pts[0].first * s, oy + pts[0].second * s)
            for (j in 1 until pts.size) path.lineTo(ox + pts[j].first * s, oy + pts[j].second * s)
            path.close()
            paint.color = when (i % 3) {
                1 -> light
                2 -> dark
                else -> base
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun p(vararg xy: Float): List<Pair<Float, Float>> {
        val out = mutableListOf<Pair<Float, Float>>()
        var i = 0
        while (i < xy.size) {
            out.add(xy[i] to xy[i + 1])
            i += 2
        }
        return out
    }

    private fun weaponShapes(weapon: String): List<List<Pair<Float, Float>>> = when (weapon) {
        "pistol" -> listOf(
            p(16f, 22f, 82f, 22f, 82f, 33f, 16f, 33f),
            p(56f, 33f, 69f, 36f, 62f, 61f, 45f, 58f, 53f, 40f),
            p(42f, 34f, 54f, 34f, 54f, 38f, 42f, 38f)
        )
        "sniper" -> listOf(
            p(4f, 28f, 26f, 28f, 33f, 23f, 83f, 23f, 89f, 28f, 116f, 28f, 116f, 35f, 89f, 35f, 83f, 41f, 35f, 41f, 28f, 46f, 4f, 46f),
            p(39f, 16f, 77f, 16f, 77f, 23f, 39f, 23f)
        )
        "smg" -> listOf(
            p(13f, 25f, 71f, 25f, 71f, 37f, 13f, 37f),
            p(50f, 37f, 64f, 37f, 67f, 56f, 53f, 56f),
            p(68f, 28f, 90f, 28f, 90f, 33f, 68f, 33f)
        )
        "shotgun" -> listOf(
            p(4f, 27f, 90f, 27f, 90f, 34f, 4f, 34f),
            p(26f, 34f, 52f, 34f, 52f, 43f, 26f, 43f),
            p(87f, 24f, 107f, 24f, 107f, 37f, 87f, 37f)
        )
        "knife" -> listOf(
            p(10f, 31f, 68f, 14f, 87f, 18f, 23f, 37f),
            p(66f, 36f, 82f, 31f, 93f, 41f, 79f, 49f)
        )
        "carbine" -> listOf(
            p(10f, 29f, 26f, 29f, 33f, 23f, 68f, 23f, 74f, 29f, 104f, 29f, 104f, 35f, 76f, 35f, 70f, 39f, 56f, 39f, 49f, 53f, 41f, 53f, 45f, 39f, 25f, 39f, 19f, 44f, 12f, 44f),
            p(44f, 18f, 66f, 18f, 66f, 22f, 44f, 22f)
        )
        "revolver" -> listOf(
            p(18f, 23f, 80f, 23f, 80f, 32f, 18f, 32f),
            p(63f, 37f, 72f, 37f, 72f, 46f, 63f, 46f),
            p(56f, 43f, 68f, 46f, 61f, 63f, 44f, 60f, 52f, 46f)
        )
        "axe" -> listOf(
            p(56f, 8f, 64f, 8f, 60f, 58f, 52f, 58f),
            p(60f, 9f, 94f, 18f, 84f, 35f, 60f, 29f),
            p(60f, 12f, 35f, 8f, 43f, 26f, 60f, 29f)
        )
        "bat" -> listOf(
            p(16f, 44f, 86f, 14f, 98f, 20f, 28f, 50f),
            p(86f, 14f, 98f, 20f, 106f, 16f, 94f, 10f)
        )
        else -> listOf(
            p(6f, 29f, 24f, 29f, 32f, 22f, 71f, 22f, 79f, 29f, 114f, 29f, 114f, 35f, 81f, 35f, 74f, 39f, 59f, 39f, 51f, 55f, 42f, 55f, 46f, 39f, 33f, 39f, 27f, 44f, 10f, 44f),
            p(43f, 17f, 73f, 17f, 73f, 22f, 43f, 22f)
        )
    }
}

class CaseArtView(context: Context, private val hue: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = min(width / 80f, height / 80f)
        val ox = (width - 80f * s) / 2f
        val oy = (height - 80f * s) / 2f
        drawPoly(canvas, s, ox, oy, floatArrayOf(40f, 6f, 72f, 24f, 40f, 42f, 8f, 24f), Palette.hsl(hue, 85, 68))
        drawPoly(canvas, s, ox, oy, floatArrayOf(8f, 24f, 40f, 42f, 40f, 76f, 8f, 58f), Palette.hsl(hue, 65, 43))
        drawPoly(canvas, s, ox, oy, floatArrayOf(72f, 24f, 40f, 42f, 40f, 76f, 72f, 58f), Palette.hsl(hue, 75, 55))
    }

    private fun drawPoly(canvas: Canvas, s: Float, ox: Float, oy: Float, xy: FloatArray, color: Int) {
        val path = Path()
        path.moveTo(ox + xy[0] * s, oy + xy[1] * s)
        var i = 2
        while (i < xy.size) {
            path.lineTo(ox + xy[i] * s, oy + xy[i + 1] * s)
            i += 2
        }
        path.close()
        paint.color = color
        canvas.drawPath(path, paint)
    }
}

class WheelView(context: Context, var chance: Float) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun updateChance(value: Float) {
        chance = value.coerceIn(0f, 100f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) * 0.42f
        if (r <= 0f) return

        paint.style = Paint.Style.FILL
        paint.color = Palette.SURFACE2
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = Palette.BG
        canvas.drawCircle(cx, cy, r * 0.86f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Palette.LINE
        paint.strokeWidth = dp(context, 2f).toFloat()
        canvas.drawCircle(cx, cy, r, paint)

        for (i in 0..20 step 5) {
            val a = Math.PI.toFloat() / 2f - i / 20f * Math.PI.toFloat()
            val d = cos(a) to sin(a)
            paint.color = if (i % 25 == 0) Palette.ACCENT else Palette.MUTED
            paint.strokeWidth = if (i % 25 == 0) 3f else 1.5f
            canvas.drawLine(cx + d.first * (r - 4f), cy + d.second * (r - 4f),
                cx + d.first * (r - 16f), cy + d.second * (r - 16f), paint)
        }

        val needle = Math.PI.toFloat() / 2f - chance / 100f * Math.PI.toFloat()
        val nd = cos(needle) to sin(needle)
        paint.color = Palette.ACCENT
        paint.strokeWidth = dp(context, 3f).toFloat()
        canvas.drawLine(cx, cy, cx + nd.first * r * 0.78f, cy + nd.second * r * 0.78f, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, dp(context, 6f).toFloat(), paint)

        paint.color = Palette.MUTED
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = dp(context, 12f).toFloat()
        canvas.drawText("100%", cx, cy - r + dp(context, 20f), paint)
        canvas.drawText("50%", cx - r + dp(context, 20f), cy, paint)
        canvas.drawText("50%", cx + r - dp(context, 20f), cy, paint)
        canvas.drawText("0%", cx, cy + r - dp(context, 10f), paint)
        canvas.drawText("ШАНС", cx, cy - dp(context, 6f), paint)
        paint.color = Palette.ACCENT
        paint.textSize = dp(context, 26f).toFloat()
        canvas.drawText("${chance.toInt()}%", cx, cy + dp(context, 26f), paint)
    }
}
