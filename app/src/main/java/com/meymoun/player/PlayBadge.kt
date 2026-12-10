package com.meymoun.player

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.sin

/** زر الإيقاف / التشغيل الفخم في منتصف الشاشة: هالة متوهجة + حلقة دوّارة + قرص زجاجي (أو طيني) + أيقونة بارزة */
class PlayBadge(c: Context) : View(c) {
    private var isPause = true
    private var appear = 0f
    private var t0 = System.nanoTime()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = c.resources.displayMetrics.density
    private var appearAnim: ValueAnimator? = null
    private var fadeAnim: ValueAnimator? = null
    private val rf = RectF()

    init { visibility = GONE; alpha = 0f; isClickable = false }

    private fun fadeTo(target: Float, delay: Long, dur: Long, endGone: Boolean) {
        fadeAnim?.cancel()
        val a = ValueAnimator.ofFloat(alpha, target)
        a.startDelay = delay; a.duration = dur
        a.addUpdateListener { alpha = it.animatedValue as Float }
        a.addListener(object : AnimatorListenerAdapter() {
            private var canceled = false
            override fun onAnimationCancel(an: Animator) { canceled = true }
            override fun onAnimationEnd(an: Animator) { if (endGone && !canceled) visibility = GONE }
        })
        fadeAnim = a; a.start()
    }

    /** pause = true: يظهر زر الإيقاف ويبقى طالما الفيديو متوقف. false: يظهر زر التشغيل لحظة ثم يختفي */
    fun show(pause: Boolean) {
        isPause = pause; t0 = System.nanoTime()
        fadeAnim?.cancel(); appearAnim?.cancel()
        visibility = VISIBLE; alpha = 1f; appear = 0f
        appearAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 520; interpolator = OvershootInterpolator(1.9f)
            addUpdateListener { appear = it.animatedValue as Float; invalidate() }; start() }
        if (!pause) fadeTo(0f, 650, 380, true)
        postInvalidateOnAnimation()
    }

    fun hide() {
        appearAnim?.cancel()
        if (visibility == VISIBLE) fadeTo(0f, 0, 160, true)
    }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); appearAnim?.cancel(); fadeAnim?.cancel() }

    private fun withA(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)

    override fun onDraw(cv: Canvas) {
        val t = (System.nanoTime() - t0) / 1e9f
        val cx = width / 2f; val cy = height / 2f - 14 * d; val R = 46 * d
        val light = T.light(); val a1 = T.acc(); val a2 = T.acc2()
        val sc = (.35f + .65f * appear) * (1f + .025f * sin(t * 2.4f))
        cv.save(); cv.scale(sc, sc, cx, cy)
        // الهالة
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(cx, cy, R * 2.3f, intArrayOf(withA(a1, 0x66), withA(a2, 0x26), 0x00000000), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, R * 2.3f, p)
        // حلقة دوّارة متدرجة
        cv.save(); cv.rotate(t * 70f, cx, cy)
        p.shader = SweepGradient(cx, cy, intArrayOf(a1, a2, 0x00000000, 0x00000000, a1), floatArrayOf(0f, .35f, .6f, .85f, 1f))
        p.style = Paint.Style.STROKE; p.strokeWidth = 3.4f * d; p.strokeCap = Paint.Cap.ROUND
        cv.drawCircle(cx, cy, R * 1.2f, p); cv.restore()
        cv.save(); cv.rotate(-t * 40f, cx, cy)
        p.shader = SweepGradient(cx, cy, intArrayOf(withA(a2, 0x00), withA(a1, 0x99), withA(a2, 0x00)), floatArrayOf(0f, .5f, 1f))
        p.strokeWidth = 1.6f * d; cv.drawCircle(cx, cy, R * 1.36f, p); cv.restore()
        // ظل القرص
        p.shader = null; p.style = Paint.Style.FILL
        for (i in 0 until 8) { p.color = ((if (light) 0x14 else 0x1C) shl 24) or (if (light) 0x5A6490 else 0x000000)
            cv.drawCircle(cx + 2 * d, cy + (10 - i) * d * .9f + 6 * d, R * (1f + (8 - i) * .018f), p) }
        // وجه القرص
        p.shader = if (light) RadialGradient(cx - R * .3f, cy - R * .45f, R * 1.7f, 0xFFFFFFFF.toInt(), 0xFFD9E0F4.toInt(), Shader.TileMode.CLAMP)
                   else RadialGradient(cx - R * .3f, cy - R * .45f, R * 1.7f, 0xFF3A4580.toInt(), 0xFF090D22.toInt(), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, R, p)
        // حافة لامعة علوية + سفلية خافتة
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 2f * d; p.strokeCap = Paint.Cap.ROUND
        rf.set(cx - R + 3 * d, cy - R + 3 * d, cx + R - 3 * d, cy + R - 3 * d)
        p.color = if (light) 0xFFFFFFFF.toInt() else 0x66FFFFFF; cv.drawArc(rf, 195f, 150f, false, p)
        p.color = withA(a1, if (light) 0x55 else 0x80); cv.drawArc(rf, 20f, 110f, false, p)
        // الأيقونة
        val ix = cx + (if (isPause) 0f else 2.2f * d)
        Ic.draw(cv, if (isPause) "pause" else "play", ix, cy, R * 1.12f, p, if (light) a1 else Color.WHITE, if (light) a2 else a1, extrude = light, shadow = !light)
        cv.restore()
        // شارة النص
        val label = if (isPause) "متوقف مؤقتاً" else "تشغيل"
        p.reset(); p.isAntiAlias = true; p.textSize = 13.5f * d; p.typeface = android.graphics.Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
        val tw = p.measureText(label); val ph = 30 * d; val py = cy + R * 1.62f
        rf.set(cx - tw / 2f - 16 * d, py - ph / 2f, cx + tw / 2f + 16 * d, py + ph / 2f)
        val ap = appear.coerceIn(0f, 1f)
        p.color = if (light) withA(0xFFFFFF, (0xF0 * ap).toInt()) else withA(0x000000, (0x88 * ap).toInt()); cv.drawRoundRect(rf, ph / 2f, ph / 2f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = if (light) withA(0x6F7CFF, (0x55 * ap).toInt()) else withA(0xFFFFFF, (0x44 * ap).toInt()); cv.drawRoundRect(rf, ph / 2f, ph / 2f, p)
        p.style = Paint.Style.FILL; p.color = if (light) withA(0x2B3160, (0xFF * ap).toInt()) else withA(0xFFFFFF, (0xFF * ap).toInt())
        cv.drawText(label, cx, py + 5 * d, p)
        if (visibility == VISIBLE) postInvalidateOnAnimation()
    }
}
