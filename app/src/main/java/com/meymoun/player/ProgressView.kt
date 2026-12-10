package com.meymoun.player

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.sin

class ProgressView(c: Context) : View(c) {
    var p = 0f; var demo = false; var touching = false; var onSeek: ((Float) -> Unit)? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val d = resources.displayMetrics.density
    init { layoutDirection = LAYOUT_DIRECTION_LTR }
    private var live = true
    private var gcL = -1f; private var gcR = -1f; private var ga = 0; private var gb = 0; private var gShader: LinearGradient? = null
    /** يوقف الحركة أثناء تمرير الفيديوهات ليبقى التمرير سلساً */
    fun setLive(on: Boolean) { live = on; if (on) invalidate() }
    private fun grad(l: Float, r: Float, a1: Int, a2: Int): LinearGradient {
        val s = gShader
        if (s != null && gcL == l && gcR == r && ga == a1 && gb == a2) return s
        val n = LinearGradient(l, 0f, r, 0f, a1, a2, Shader.TileMode.CLAMP); gShader = n; gcL = l; gcR = r; ga = a1; gb = a2; return n
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val t = System.nanoTime() / 1e9f
        val l = 8 * d; val r = w - 8 * d; val pr = if (demo) (t * 0.2f) % 1f else p
        val x = l + pr * (r - l); val cy = h / 2; val gr = if (touching) 1.6f else 1f
        val a1 = T.acc(); val a2 = T.acc2()
        val g = grad(l, r, a1, a2)
        val faint = if (demo && T.light()) 0x44000000 else 0x44FFFFFF
        paint.reset(); paint.isAntiAlias = true; paint.strokeCap = Paint.Cap.ROUND
        fun stroke(wd: Float, col: Int, sh: Shader? = null) { paint.style = Paint.Style.STROKE; paint.strokeWidth = wd; paint.shader = sh; paint.color = col }
        fun fill(col: Int, sh: Shader? = null) { paint.style = Paint.Style.FILL; paint.shader = sh; paint.color = col }
        when (T.prog) {
            "wave" -> {
                path.reset(); path.moveTo(l, cy); var xx = l
                while (xx <= r) { path.lineTo(xx, cy + sin(xx / (30 * d) + t * 4) * 5 * d * gr); xx += 3 * d }
                stroke(3 * d, faint); cv.drawPath(path, paint)
                cv.save(); cv.clipRect(0f, 0f, x, h); stroke(3 * d, Color.WHITE, g); cv.drawPath(path, paint); cv.restore()
            }
            "bars" -> {
                val n = 36; val bw = (r - l) / n
                for (i in 0 until n) {
                    val bx = l + i * bw + bw / 2; val pl = bx <= x
                    val amp = if (pl) 0.35f + 0.65f * abs(sin(i * 0.6f + t * 4f)) else 0.18f
                    val bh = h * 0.8f * amp * minOf(gr, 1.2f)
                    if (pl) stroke(bw * .55f, Color.WHITE, g) else stroke(bw * .55f, faint)
                    cv.drawLine(bx, cy - bh / 2, bx, cy + bh / 2, paint)
                }
            }
            "dots" -> {
                val n = 20; val s = (r - l) / (n - 1)
                for (i in 0 until n) {
                    val dx = l + i * s; val pl = dx <= x; val near = abs(dx - x) < s
                    val rad = (if (pl) 4f else 3f) * d + (if (near) 3f * d * (0.5f + 0.5f * sin(t * 8)) else 0f)
                    if (pl) fill(Color.WHITE, g) else fill(faint)
                    cv.drawCircle(dx, cy, rad, paint)
                }
            }
            "stripes" -> {
                val bh = 10 * d * gr; val rect = RectF(l, cy - bh / 2, r, cy + bh / 2)
                fill(faint); cv.drawRoundRect(rect, bh / 2, bh / 2, paint)
                cv.save(); cv.clipRect(0f, 0f, x, h); fill(Color.WHITE, g); cv.drawRoundRect(rect, bh / 2, bh / 2, paint)
                stroke(5 * d, 0x66FFFFFF); paint.strokeCap = Paint.Cap.BUTT
                var sx = l - h + (t * 30 * d) % (16 * d)
                while (sx < r) { cv.drawLine(sx, cy + bh / 2, sx + bh, cy - bh / 2, paint); sx += 16 * d }
                cv.restore()
            }
            "cap" -> {
                val bh = 16 * d * gr; val rect = RectF(l, cy - bh / 2, r, cy + bh / 2)
                fill(0x40000000); cv.drawRoundRect(rect, bh / 2, bh / 2, paint)
                cv.save(); cv.clipRect(0f, 0f, x, h)
                fill(Color.WHITE, LinearGradient(0f, cy - bh / 2, 0f, cy + bh / 2, intArrayOf(0xFFD6F7FF.toInt(), a1, a2), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP))
                cv.drawRoundRect(rect, bh / 2, bh / 2, paint)
                fill(0x66FFFFFF); cv.drawRoundRect(RectF(l + 4 * d, cy - bh / 2 + 2 * d, r - 4 * d, cy - bh / 2 + bh * .38f), 3 * d, 3 * d, paint)
                cv.restore()
                fill(Color.WHITE, RadialGradient(x - 3 * d, cy - 3 * d, 14 * d * gr, intArrayOf(Color.WHITE, a1, a2), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP))
                cv.drawCircle(x, cy, 10 * d * gr, paint)
            }
            "rocket" -> {
                stroke(3 * d, faint); paint.pathEffect = DashPathEffect(floatArrayOf(10 * d, 8 * d), -t * 40 * d); cv.drawLine(l, cy, r, cy, paint)
                paint.pathEffect = null; stroke(3 * d, Color.WHITE, g); cv.drawLine(l, cy, x, cy, paint)
                for (k in 1..5) { fill(Color.argb(200 - k * 33, 255, 150, 40)); cv.drawCircle(x - 14 * d - k * 8 * d, cy, (6 - k) * d * (0.8f + 0.2f * sin(t * 20 + k)), paint) }
                paint.shader = null; paint.style = Paint.Style.FILL
                cv.save(); cv.translate(x, cy); cv.rotate(90f)
                Ic.draw(cv, "rocket", 0f, 0f, 30 * d * gr, paint, 0xFFFFFFFF.toInt(), 0xFFB9C4FF.toInt(), shadow = true)
                fill(0xFF1B2A6B.toInt()); cv.drawCircle(0f, -30 * d * gr * .13f, 30 * d * gr * .075f, paint)
                cv.restore()
            }
            "segments" -> {
                val n = 24; val gap = 3 * d; val sw = (r - l - gap * (n - 1)) / n
                for (i in 0 until n) {
                    val sx = l + i * (sw + gap); val pl = sx + sw / 2 <= x
                    val hh = (8 * d + (if (pl) 4 * d * abs(sin(t * 3 + i * .5f)) else 0f)) * gr
                    if (pl) fill(Color.WHITE, g) else fill(faint)
                    cv.drawRoundRect(RectF(sx, cy - hh / 2, sx + sw, cy + hh / 2), sw / 2, sw / 2, paint)
                }
            }
            "ecg" -> {
                path.reset(); path.moveTo(l, cy); var xx = l
                while (xx <= r) { val dx = xx - x; val sp = if (abs(dx) < 30 * d) sin(dx / (30 * d) * 9.4248f) * 14 * d * (1 - abs(dx) / (30 * d)) else 0f; path.lineTo(xx, cy - sp); xx += 2 * d }
                stroke(2.5f * d, faint); cv.drawPath(path, paint)
                cv.save(); cv.clipRect(0f, 0f, x, h); stroke(2.5f * d, Color.WHITE, g); cv.drawPath(path, paint); cv.restore()
                fill(Color.WHITE); cv.drawCircle(x, cy, 5 * d * gr, paint)
            }
            "comet" -> {
                stroke(3 * d, faint); cv.drawLine(l, cy, r, cy, paint)
                val tl = maxOf(l, x - 110 * d)
                stroke(4 * d * gr, Color.WHITE, LinearGradient(tl, 0f, x + 1f, 0f, a1 and 0x00FFFFFF, a1, Shader.TileMode.CLAMP)); cv.drawLine(tl, cy, x, cy, paint)
                fill(a2 and 0x00FFFFFF or 0x55000000); cv.drawCircle(x, cy, (13 + 2 * sin(t * 6)) * d * gr, paint)
                fill(Color.WHITE); cv.drawCircle(x, cy, 5 * d * gr, paint)
            }
            "hearts" -> {
                val n = 10; val s = (r - l) / n; val hs = 20 * d * gr
                for (i in 0 until n) Ic.draw(cv, "heart", l + s * (i + .5f), cy, hs, paint, faint, faint, alpha = faint ushr 24)
                cv.save(); cv.clipRect(0f, 0f, x, h)
                for (i in 0 until n) { val cx = l + s * (i + .5f); val k = 1 + .15f * sin(t * 6 + i); cv.save(); cv.scale(k, k, cx, cy)
                    Ic.draw(cv, "heart", cx, cy, hs, paint, 0xFFFF8FA3.toInt(), 0xFFFF1744.toInt()); cv.restore() }
                cv.restore()
            }
            else -> { // خط متوهج
                stroke(4 * d * gr, faint); cv.drawLine(l, cy, r, cy, paint)
                stroke(4 * d * gr, Color.WHITE, g); cv.drawLine(l, cy, x, cy, paint)
                fill(a1 and 0x00FFFFFF or 0x55000000); cv.drawCircle(x, cy, (12 + 2 * sin(t * 5)) * d * gr, paint)
                fill(Color.WHITE); cv.drawCircle(x, cy, 6 * d * gr, paint)
            }
        }
        if (live) postInvalidateDelayed(33)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { touching = true; parent?.requestDisallowInterceptTouchEvent(true); seek(e.x) }
            MotionEvent.ACTION_MOVE -> seek(e.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touching = false
        }
        return true
    }
    private fun seek(x: Float) { val l = 8 * d; p = ((x - l) / (width - 2 * l)).coerceIn(0f, 1f); onSeek?.invoke(p) }
}
