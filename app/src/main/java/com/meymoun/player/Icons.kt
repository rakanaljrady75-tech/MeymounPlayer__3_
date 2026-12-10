package com.meymoun.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** أيقونة مرسومة بالكود على شبكة 24×24 (جزء مملوء + جزء خطي) */
class Glyph(val fill: Path?, val stroke: Path?, val sw: Float = 2.2f)

object Ic {
    private fun P(b: Path.() -> Unit) = Path().apply(b)
    private fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float) = Path().apply { addRoundRect(RectF(l, t, r, b), rad, rad, Path.Direction.CW) }

    val heartPath: Path = P {
        moveTo(12f, 21f)
        cubicTo(11f, 20.2f, 2.5f, 14.8f, 2.5f, 8.8f)
        cubicTo(2.5f, 5.6f, 4.9f, 3.6f, 7.6f, 3.6f)
        cubicTo(9.5f, 3.6f, 11.2f, 4.7f, 12f, 6.4f)
        cubicTo(12.8f, 4.7f, 14.5f, 3.6f, 16.4f, 3.6f)
        cubicTo(19.1f, 3.6f, 21.5f, 5.6f, 21.5f, 8.8f)
        cubicTo(21.5f, 14.8f, 13f, 20.2f, 12f, 21f)
        close()
    }
    val sparkPath: Path = P {
        moveTo(12f, 2f); cubicTo(12.6f, 8.2f, 15.8f, 11.4f, 22f, 12f)
        cubicTo(15.8f, 12.6f, 12.6f, 15.8f, 12f, 22f); cubicTo(11.4f, 15.8f, 8.2f, 12.6f, 2f, 12f)
        cubicTo(8.2f, 11.4f, 11.4f, 8.2f, 12f, 2f); close()
    }

    private fun gearOuter() = P {
        val n = 8; val ro = 10f; val ri = 7.7f
        val offs = doubleArrayOf(-0.33, -0.2, 0.2, 0.33); val rs = floatArrayOf(ri, ro, ro, ri)
        var first = true
        for (i in 0 until n) {
            val a = i * 2 * PI / n
            for (k in 0..3) {
                val x = 12f + rs[k] * cos(a + offs[k]).toFloat(); val y = 12f + rs[k] * sin(a + offs[k]).toFloat()
                if (first) { moveTo(x, y); first = false } else lineTo(x, y)
            }
        }
        close()
    }

    private val glyphs: Map<String, Glyph> by lazy {
        val m = HashMap<String, Glyph>()
        m["heart"] = Glyph(heartPath, null)
        m["spark"] = Glyph(sparkPath, null)
        m["share"] = Glyph(P { addCircle(6f, 12f, 2.8f, Path.Direction.CW); addCircle(18f, 5.8f, 2.8f, Path.Direction.CW); addCircle(18f, 18.2f, 2.8f, Path.Direction.CW) },
            P { moveTo(8.5f, 10.8f); lineTo(15.5f, 6.9f); moveTo(8.5f, 13.2f); lineTo(15.5f, 17.1f) }, 2f)
        m["gear"] = Glyph(P { fillType = Path.FillType.EVEN_ODD; addPath(gearOuter()); addCircle(12f, 12f, 3.5f, Path.Direction.CW) }, gearOuter(), 1.3f)
        m["play"] = Glyph(P { moveTo(8f, 5.5f); lineTo(19f, 12f); lineTo(8f, 18.5f); close() }, P { moveTo(8f, 5.5f); lineTo(19f, 12f); lineTo(8f, 18.5f); close() }, 2.6f)
        m["pause"] = Glyph(P { addRoundRect(RectF(6.2f, 4.8f, 10.6f, 19.2f), 1.8f, 1.8f, Path.Direction.CW); addRoundRect(RectF(13.4f, 4.8f, 17.8f, 19.2f), 1.8f, 1.8f, Path.Direction.CW) }, null)
        m["mic"] = Glyph(rr(9f, 3f, 15f, 14f, 3f), P { addArc(RectF(6f, 5f, 18f, 17f), 0f, 180f); moveTo(12f, 17f); lineTo(12f, 21f); moveTo(8.5f, 21f); lineTo(15.5f, 21f) }, 2f)
        m["mic_off"] = Glyph(rr(9f, 3f, 15f, 14f, 3f), P { addArc(RectF(6f, 5f, 18f, 17f), 0f, 180f); moveTo(12f, 17f); lineTo(12f, 21f); moveTo(8.5f, 21f); lineTo(15.5f, 21f); moveTo(4.5f, 3.5f); lineTo(19.5f, 20.5f) }, 2f)
        m["volume"] = Glyph(P { moveTo(3.5f, 9.5f); lineTo(7.5f, 9.5f); lineTo(12.5f, 5.5f); lineTo(12.5f, 18.5f); lineTo(7.5f, 14.5f); lineTo(3.5f, 14.5f); close() },
            P { addArc(RectF(9.5f, 7.5f, 19.5f, 16.5f), -50f, 100f); addArc(RectF(7f, 4.5f, 22f, 19.5f), -50f, 100f) }, 1.9f)
        m["volume_off"] = Glyph(P { moveTo(3.5f, 9.5f); lineTo(7.5f, 9.5f); lineTo(12.5f, 5.5f); lineTo(12.5f, 18.5f); lineTo(7.5f, 14.5f); lineTo(3.5f, 14.5f); close() },
            P { moveTo(16f, 9.5f); lineTo(21f, 14.5f); moveTo(21f, 9.5f); lineTo(16f, 14.5f) }, 2f)
        m["back"] = Glyph(null, P { moveTo(9f, 4.5f); lineTo(16.5f, 12f); lineTo(9f, 19.5f) }, 2.6f)
        m["search"] = Glyph(null, P { addCircle(10.5f, 10.5f, 6f, Path.Direction.CW); moveTo(15f, 15f); lineTo(20.5f, 20.5f) }, 2.4f)
        m["grid"] = Glyph(P { addRoundRect(RectF(4f, 4f, 10.5f, 10.5f), 1.8f, 1.8f, Path.Direction.CW); addRoundRect(RectF(13.5f, 4f, 20f, 10.5f), 1.8f, 1.8f, Path.Direction.CW)
            addRoundRect(RectF(4f, 13.5f, 10.5f, 20f), 1.8f, 1.8f, Path.Direction.CW); addRoundRect(RectF(13.5f, 13.5f, 20f, 20f), 1.8f, 1.8f, Path.Direction.CW) }, null)
        m["list"] = Glyph(P { addCircle(5f, 6f, 1.6f, Path.Direction.CW); addCircle(5f, 12f, 1.6f, Path.Direction.CW); addCircle(5f, 18f, 1.6f, Path.Direction.CW) },
            P { moveTo(9f, 6f); lineTo(20f, 6f); moveTo(9f, 12f); lineTo(20f, 12f); moveTo(9f, 18f); lineTo(20f, 18f) }, 2.3f)
        m["folder"] = Glyph(P { addRoundRect(RectF(3f, 8f, 21f, 19.5f), 2.5f, 2.5f, Path.Direction.CW)
            moveTo(3f, 8.5f); lineTo(3f, 7f); quadTo(3f, 5f, 5f, 5f); lineTo(9f, 5f); lineTo(11.5f, 8.5f); close() }, null)
        m["film"] = Glyph(P { moveTo(10.5f, 9f); lineTo(15f, 12f); lineTo(10.5f, 15f); close() }, P { addRoundRect(RectF(4f, 5f, 20f, 19f), 2.8f, 2.8f, Path.Direction.CW) }, 2.1f)
        m["layers"] = Glyph(P { moveTo(12f, 3.5f); lineTo(21f, 8f); lineTo(12f, 12.5f); lineTo(3f, 8f); close() },
            P { moveTo(3.5f, 12f); lineTo(12f, 16.3f); lineTo(20.5f, 12f); moveTo(3.5f, 16f); lineTo(12f, 20.3f); lineTo(20.5f, 16f) }, 2f)
        m["close"] = Glyph(null, P { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }, 2.6f)
        m["check"] = Glyph(null, P { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }, 2.8f)
        m["tune"] = Glyph(P { addCircle(9f, 7f, 2.7f, Path.Direction.CW); addCircle(15.5f, 17f, 2.7f, Path.Direction.CW) },
            P { moveTo(4f, 7f); lineTo(20f, 7f); moveTo(4f, 17f); lineTo(20f, 17f) }, 2.2f)
        m["headphones"] = Glyph(P { addRoundRect(RectF(3f, 13f, 7.2f, 20f), 1.8f, 1.8f, Path.Direction.CW); addRoundRect(RectF(16.8f, 13f, 21f, 20f), 1.8f, 1.8f, Path.Direction.CW) },
            P { addArc(RectF(4f, 3.5f, 20f, 19.5f), 180f, 180f); moveTo(4f, 11.5f); lineTo(4f, 14f); moveTo(20f, 11.5f); lineTo(20f, 14f) }, 2.2f)
        m["shuffle"] = Glyph(null, P { moveTo(3.5f, 7f); lineTo(7f, 7f); cubicTo(12f, 7f, 10f, 17f, 15f, 17f); lineTo(20f, 17f); moveTo(3.5f, 17f); lineTo(7f, 17f); cubicTo(8.5f, 17f, 9.5f, 16.2f, 10.3f, 15f)
            moveTo(13.2f, 9f); cubicTo(14f, 7.8f, 14.8f, 7f, 16f, 7f); lineTo(20f, 7f); moveTo(17.5f, 4.5f); lineTo(20f, 7f); lineTo(17.5f, 9.5f); moveTo(17.5f, 14.5f); lineTo(20f, 17f); lineTo(17.5f, 19.5f) }, 2.1f)
        m["info"] = Glyph(P { addCircle(12f, 7.4f, 1.4f, Path.Direction.CW) }, P { addCircle(12f, 12f, 9f, Path.Direction.CW); moveTo(12f, 11f); lineTo(12f, 17f) }, 2.2f)
        m["home"] = Glyph(P { moveTo(12f, 3f); lineTo(21.5f, 11.5f); lineTo(19f, 11.5f); lineTo(19f, 20.5f); lineTo(14.5f, 20.5f); lineTo(14.5f, 14.5f); lineTo(9.5f, 14.5f); lineTo(9.5f, 20.5f); lineTo(5f, 20.5f); lineTo(5f, 11.5f); lineTo(2.5f, 11.5f); close() }, null)
        m["user"] = Glyph(P { addCircle(12f, 8f, 4.4f, Path.Direction.CW); moveTo(3.5f, 21f); cubicTo(3.5f, 15.5f, 8f, 14f, 12f, 14f); cubicTo(16f, 14f, 20.5f, 15.5f, 20.5f, 21f); close() }, null)
        m["plus"] = Glyph(null, P { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }, 3f)
        m["chat"] = Glyph(P { addRoundRect(RectF(3f, 3.5f, 21f, 17f), 4.5f, 4.5f, Path.Direction.CW); moveTo(8f, 16f); lineTo(6f, 21.5f); lineTo(13f, 16f); close() }, null)
        m["rocket"] = Glyph(P {
            moveTo(12f, 2f); cubicTo(15.6f, 5f, 16.8f, 9.5f, 15.6f, 15f); lineTo(8.4f, 15f); cubicTo(7.2f, 9.5f, 8.4f, 5f, 12f, 2f); close()
            moveTo(8.6f, 11.5f); lineTo(5f, 16f); lineTo(5f, 18.5f); lineTo(9f, 16.2f); close()
            moveTo(15.4f, 11.5f); lineTo(19f, 16f); lineTo(19f, 18.5f); lineTo(15f, 16.2f); close()
            moveTo(10f, 16.5f); lineTo(12f, 22f); lineTo(14f, 16.5f); close() }, null)
        m
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb((Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(), (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt())
    }

    private fun pass(cv: Canvas, g: Glyph, p: Paint, sh: Shader?, col: Int, dx: Float, dy: Float) {
        cv.save(); if (dx != 0f || dy != 0f) cv.translate(dx, dy)
        p.shader = sh; p.color = col; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        g.fill?.let { p.style = Paint.Style.FILL; cv.drawPath(it, p) }
        g.stroke?.let { p.style = Paint.Style.STROKE; p.strokeWidth = g.sw; cv.drawPath(it, p) }
        p.shader = null; cv.restore()
    }

    /** يرسم الأيقونة [id] مركزها (cx,cy) بحجم [size]. extrude = بروز ثلاثي الأبعاد، shadow = ظل خفيف */
    fun draw(cv: Canvas, id: String, cx: Float, cy: Float, size: Float, p: Paint, c1: Int, c2: Int, extrude: Boolean = false, shadow: Boolean = false, alpha: Int = 255) {
        val g = glyphs[id] ?: return
        cv.save(); cv.translate(cx - size / 2f, cy - size / 2f); cv.scale(size / 24f, size / 24f)
        if (extrude) {
            val deep = mix(c2, 0xFF141A52.toInt(), .55f)
            for (i in 6 downTo 1) pass(cv, g, p, null, (alpha shl 24) or (mix(c2, deep, i / 6f) and 0x00FFFFFF), i * 0.13f, i * 0.24f)
        } else if (shadow) pass(cv, g, p, null, ((alpha * 0.4f).toInt() shl 24), 0f, 0.5f)
        val sh = if (c1 == c2) null else LinearGradient(0f, 3f, 0f, 21f, c1, c2, Shader.TileMode.CLAMP)
        pass(cv, g, p, sh, (alpha shl 24) or (c1 and 0x00FFFFFF), 0f, 0f)
        cv.restore()
    }
}

class IconView(c: Context, var id: String) : View(c) {
    var c1: Int? = null; var c2: Int? = null; var forceFlat = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val aw = width - paddingLeft - paddingRight; val ah = height - paddingTop - paddingBottom
        val s = minOf(aw, ah).toFloat(); if (s <= 0f) return
        val a = c1 ?: T.ico1(); val b = c2 ?: (c1 ?: T.ico2())
        Ic.draw(cv, id, paddingLeft + aw / 2f, paddingTop + ah / 2f, s, p, a, b, extrude = T.clay() && !forceFlat, shadow = !T.clay() && !forceFlat && !T.light())
    }
}

/** زر دائري (زجاجي أو طيني حسب الثيم) بأيقونة مرسومة */
class IconButton(c: Context, id: String, private val faceDp: Int) : FrameLayout(c) {
    val icon = IconView(c, id)
    private val d = c.resources.displayMetrics.density
    init {
        clipChildren = false; clipToPadding = false
        val s = (faceDp * .5f * d).toInt()
        addView(icon, LayoutParams(s, s, Gravity.CENTER))
        background = T.surface(c, T.BTN, -1)
        setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(.9f).scaleY(.9f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }
            false
        }
    }
    override fun onMeasure(w: Int, h: Int) {
        val s = (faceDp * d).toInt() + T.inset(context, T.BTN) * 2
        super.onMeasure(MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY))
    }
    fun restyle() { background = T.surface(context, T.BTN, -1); icon.invalidate(); requestLayout() }
}
