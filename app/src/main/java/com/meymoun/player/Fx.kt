package com.meymoun.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** قائمة حركات الإعجاب المتاحة (المفتاح، الاسم) */
object LikeFx {
    val styles = listOf(
        "classic" to "كلاسيكي", "float" to "قلوب صاعدة", "burst" to "انفجار", "fireworks" to "ألعاب نارية", "confetti" to "قصاصات",
        "rain" to "مطر القلوب", "sparkle" to "بريق", "ripple" to "موجات نيون", "bubbles" to "فقاعات", "spiral" to "دوامة",
        "flip" to "قلب 3D", "rays" to "أشعة", "stars" to "نجوم صاعدة", "meteor" to "شهب", "heartbeat" to "نبضات", "none" to "بدون حركة")
}

/** طبقة جسيمات خفيفة (لا تلتقط اللمس) ترسم تأثيرات الإعجاب. الإحداثيات بالبكسل داخل هذا العنصر. */
class FxView(c: Context) : View(c) {
    private class P {
        var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var gy = 0f; var drag = 0f
        var delay = 0f; var age = 0f; var life = 1f; var size = 10f; var rot = 0f; var vrot = 0f
        var color = 0; var shape = 0; var pop = false; var twinkle = false; var grow = 1f
        var wob = 0f; var wobF = 0f; var spin = 0f; var grad = false; var glow = false; var stroke = 0f
        var fadeStart = .6f; var fill = false
        var orbit = false; var cx = 0f; var cy = 0f; var ang = 0f; var angV = 0f; var rad = 0f; var radV = 0f
    }
    // الأشكال: 0 قلب، 2 دائرة، 3 قصاصة، 4 حلقة، 5 بريق، 6 شعاع، 7 قلب ثلاثي الأبعاد
    private val ps = ArrayList<P>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var last = 0L
    private val reds = intArrayOf(0xFFFF2D55.toInt(), 0xFFFF5C7C.toInt(), 0xFFFF8FA3.toInt(), 0xFFFF1744.toInt())
    private val multi = intArrayOf(0xFFFF2D55.toInt(), 0xFFFF6B8A.toInt(), 0xFFFFD54F.toInt(), 0xFF5CE1FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF8B5CFF.toInt(), 0xFF2DE2C8.toInt())
    private val neon = intArrayOf(0xFF5CE1FF.toInt(), 0xFFFF4FA3.toInt(), 0xFFFFD54F.toInt(), 0xFF8B5CFF.toInt())

    private fun rnd(a: Float, b: Float) = a + Random.nextFloat() * (b - a)
    private fun pick(a: IntArray) = a[Random.nextInt(a.size)]
    private fun mk(shape: Int, x: Float, y: Float, size: Float, life: Float, color: Int, block: P.() -> Unit = {}): P {
        val p = P(); p.shape = shape; p.x = x; p.y = y; p.size = size; p.life = life; p.color = color; p.block(); ps.add(p); return p
    }

    /** k = حجم التأثير (1 للنقر المزدوج، أصغر عند الضغط على الزر) */
    fun play(style: String, x: Float, y: Float, k: Float = 1f) {
        if (style == "none") return
        val u = resources.displayMetrics.density * k
        val W = if (width > 0) width.toFloat() else 900f; val H = if (height > 0) height.toFloat() else 1600f
        fun hero(withGlow: Boolean = true) { mk(0, x, y, 112 * u, 1.0f, reds[0]) { pop = true; vy = -70 * u; rot = rnd(-18f, 18f); grad = true; glow = withGlow; fadeStart = .55f } }
        fun ring(sz: Float, dly: Float, col: Int, gr: Float = 5f, lf: Float = .7f) {
            mk(4, x, y, sz, lf, col) { delay = dly; grow = gr; stroke = 3 * u; fadeStart = .2f; fill = true }
        }
        when (style) {
            "float" -> {
                hero()
                for (i in 0 until 9) mk(0, x + rnd(-14f, 14f) * u, y, rnd(9f, 17f) * u, rnd(1.3f, 2.0f), pick(reds)) {
                    vy = -rnd(130f, 270f) * u; vx = rnd(-30f, 30f) * u; wob = rnd(14f, 34f) * u; wobF = rnd(3f, 6f); delay = i * .07f; grow = 1.3f; fadeStart = .7f }
            }
            "burst" -> {
                hero()
                for (i in 0 until 26) { val a = rnd(0f, 6.283f); val sp = rnd(220f, 520f) * u
                    mk(if (i % 4 == 0) 5 else 0, x, y, rnd(8f, 20f) * u, rnd(.8f, 1.3f), pick(multi)) { vx = cos(a) * sp; vy = sin(a) * sp; drag = 2.6f; gy = 260 * u; vrot = rnd(-200f, 200f); fadeStart = .5f } }
            }
            "fireworks" -> {
                for (b in 0 until 3) {
                    val bx = x + (b - 1) * 80 * u + rnd(-14f, 14f) * u; val by = y - (50 + b * 30) * u + rnd(-20f, 20f) * u
                    val base = pick(multi); val dl = b * .24f
                    mk(4, bx, by, 18 * u, .4f, Color.WHITE) { delay = dl; grow = 6f; stroke = 2.5f * u; fadeStart = .1f }
                    for (i in 0 until 30) { val a = i * 6.283f / 30 + rnd(-.1f, .1f); val sp = rnd(150f, 340f) * u
                        mk(if (i % 3 == 0) 5 else 2, bx, by, rnd(5f, 10f) * u, rnd(.9f, 1.4f), if (i % 5 == 0) Color.WHITE else base) {
                            delay = dl; vx = cos(a) * sp; vy = sin(a) * sp; drag = 1.7f; gy = 230 * u; fadeStart = .45f; twinkle = false } }
                }
            }
            "confetti" -> {
                for (i in 0 until 46) mk(3, x, y, rnd(8f, 14f) * u, rnd(1.5f, 2.4f), pick(multi)) {
                    vx = rnd(-300f, 300f) * u; vy = -rnd(320f, 780f) * u; gy = 950 * u; drag = .7f; rot = rnd(0f, 360f); vrot = rnd(-420f, 420f); spin = rnd(6f, 13f); fadeStart = .75f }
                mk(0, x, y, 70 * u, .7f, reds[0]) { pop = true; grad = true; fadeStart = .4f }
            }
            "rain" -> {
                mk(0, x, y, 80 * u, .8f, reds[0]) { pop = true; grad = true; glow = true; fadeStart = .5f }
                for (i in 0 until 32) { val sp = rnd(380f, 700f) * u; val y0 = -rnd(20f, 200f) * u
                    mk(0, rnd(0f, W), y0, rnd(10f, 26f) * u, (H - y0) / sp + .3f, pick(reds)) {
                        vy = sp; vx = rnd(-40f, 40f) * u; wob = rnd(8f, 18f) * u; wobF = rnd(2f, 5f); delay = rnd(0f, .9f); fadeStart = .85f; rot = rnd(-25f, 25f) } }
            }
            "sparkle" -> {
                hero(false)
                for (i in 0 until 26) mk(5, x + rnd(-100f, 100f) * u, y + rnd(-100f, 100f) * u, rnd(8f, 24f) * u, rnd(.6f, 1.2f), pick(intArrayOf(0xFFFFD54F.toInt(), Color.WHITE, 0xFFFF8FA3.toInt(), 0xFF5CE1FF.toInt()))) {
                    twinkle = true; delay = rnd(0f, .55f); vrot = rnd(-120f, 120f); vy = -rnd(0f, 50f) * u; fadeStart = 1f }
            }
            "ripple" -> {
                hero(true)
                for (i in 0 until 4) ring(30 * u, i * .14f, if (i % 2 == 0) 0xFFFF4FA3.toInt() else 0xFF5CE1FF.toInt(), 7f, .9f)
            }
            "bubbles" -> {
                for (i in 0 until 20) mk(4, x + rnd(-24f, 24f) * u, y + rnd(-10f, 10f) * u, rnd(12f, 34f) * u, rnd(1.3f, 2.4f), pick(intArrayOf(0xFFFF8FA3.toInt(), 0xFF5CE1FF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF4FA3.toInt()))) {
                    vy = -rnd(90f, 220f) * u; vx = rnd(-30f, 30f) * u; wob = rnd(10f, 26f) * u; wobF = rnd(2f, 4f); delay = rnd(0f, .5f); grow = 1.25f; stroke = 2f * u; fill = true; fadeStart = .7f }
                mk(0, x, y, 80 * u, .8f, reds[0]) { pop = true; grad = true; fadeStart = .5f }
            }
            "spiral" -> {
                hero(false)
                for (i in 0 until 28) mk(0, x, y, rnd(9f, 17f) * u, 1.1f, pick(multi)) {
                    orbit = true; cx = x; cy = y; ang = i * .35f; angV = 7f; radV = rnd(120f, 175f) * u; delay = i * .022f; fadeStart = .6f; rot = rnd(-30f, 30f) }
            }
            "flip" -> {
                mk(7, x, y, 124 * u, 1.3f, reds[0]) { pop = true; vy = -60 * u; spin = 9f; fadeStart = .7f }
                for (i in 0 until 10) { val a = rnd(0f, 6.283f); val sp = rnd(120f, 260f) * u
                    mk(5, x, y, rnd(8f, 18f) * u, rnd(.7f, 1.1f), pick(multi)) { vx = cos(a) * sp; vy = sin(a) * sp; drag = 2.2f; delay = .1f; twinkle = true } }
            }
            "stars" -> {
                hero(false)
                for (i in 0 until 30) mk(5, x + rnd(-60f, 60f) * u, y, rnd(10f, 26f) * u, rnd(1.0f, 1.8f), pick(intArrayOf(0xFFFFD54F.toInt(), Color.WHITE, 0xFFFF8FA3.toInt(), 0xFF5CE1FF.toInt()))) {
                    vy = -rnd(120f, 380f) * u; vx = rnd(-60f, 60f) * u; twinkle = true; vrot = rnd(-150f, 150f); delay = rnd(0f, .5f); fadeStart = 1f }
            }
            "meteor" -> {
                hero(true)
                for (i in 0 until 12) mk(6, W * rnd(.3f, 1f), -rnd(0f, 120f) * u, 1f, 1.1f, pick(neon)) {
                    vx = -800 * u; vy = 900 * u; stroke = rnd(2.5f, 4.5f) * u; delay = rnd(0f, .6f); fadeStart = .7f }
            }
            "heartbeat" -> {
                for (i in 0 until 3) {
                    mk(0, x, y, 100 * u, .55f, reds[0]) { pop = true; delay = i * .32f; grad = true; glow = true; fadeStart = .5f }
                    ring(40 * u, i * .32f, 0xFFFF5C7C.toInt(), 4f, .55f)
                }
            }
            "rays" -> {
                hero(true)
                for (i in 0 until 18) { val a = i * 6.283f / 18 + rnd(-.1f, .1f); val sp = rnd(420f, 640f) * u
                    mk(6, x, y, 1f, rnd(.35f, .6f), pick(neon)) { vx = cos(a) * sp; vy = sin(a) * sp; drag = 3.2f; stroke = rnd(2.5f, 4.5f) * u; delay = .05f; fadeStart = .3f } }
                ring(26 * u, 0f, 0xFF5CE1FF.toInt(), 6f, .6f)
            }
            else -> { // classic
                hero()
                ring(44 * u, 0f, 0xFFFF5C7C.toInt()); ring(44 * u, .12f, 0xFFFF5C7C.toInt())
                for (i in 0 until 14) { val a = i * 6.283f / 14 + rnd(-.2f, .2f); val sp = rnd(180f, 320f) * u
                    mk(if (i % 3 == 0) 5 else 0, x, y, rnd(10f, 22f) * u, rnd(.9f, 1.3f), pick(multi)) { vx = cos(a) * sp; vy = sin(a) * sp - 60 * u; drag = 2.2f; gy = 300 * u; vrot = rnd(-120f, 120f); fadeStart = .55f } }
            }
        }
        invalidate()
    }

    private fun drawPath(cv: Canvas, path: android.graphics.Path, px: Float, py: Float, k: Float, rot: Float, sx: Float = 1f) {
        cv.save(); cv.translate(px, py); if (rot != 0f) cv.rotate(rot); cv.scale(k * sx, k); cv.translate(-12f, -12.3f); cv.drawPath(path, paint); cv.restore()
    }

    override fun onDraw(cv: Canvas) {
        val now = System.nanoTime(); var dt = if (last == 0L) .016f else (now - last) / 1e9f; last = now; if (dt > .05f) dt = .05f
        val it = ps.iterator()
        while (it.hasNext()) {
            val p = it.next(); p.age += dt
            val a = p.age - p.delay
            if (a < 0f) continue
            if (a > p.life) { it.remove(); continue }
            if (p.orbit) { p.ang += p.angV * dt; p.rad += p.radV * dt; p.x = p.cx + cos(p.ang) * p.rad; p.y = p.cy + sin(p.ang) * p.rad }
            else { val kk = (1f - p.drag * dt).coerceAtLeast(0f); p.vx *= kk; p.vy *= kk; p.vy += p.gy * dt; p.x += p.vx * dt; p.y += p.vy * dt }
            val t = a / p.life
            val al = if (t > p.fadeStart) (1f - (t - p.fadeStart) / (1f - p.fadeStart).coerceAtLeast(.01f)).coerceIn(0f, 1f) else 1f
            val s = when {
                p.twinkle -> sin(PI.toFloat() * t)
                p.pop -> if (t < .18f) t / .18f * 1.25f else if (t < .3f) 1.25f - .25f * ((t - .18f) / .12f) else 1f
                else -> 1f + (p.grow - 1f) * t }
            val px = p.x + (if (p.wob != 0f) sin(a * p.wobF * 2f) * p.wob else 0f); val py = p.y
            val ia = (255 * al).toInt().coerceIn(0, 255)
            paint.shader = null; paint.style = Paint.Style.FILL; paint.color = p.color; paint.alpha = ia
            when (p.shape) {
                0 -> {
                    val k = p.size * s / 24f; val rot = p.rot + p.vrot * a
                    if (p.glow) { paint.style = Paint.Style.FILL_AND_STROKE; paint.strokeWidth = 5f; paint.strokeJoin = Paint.Join.ROUND; paint.alpha = (ia * .28f).toInt(); drawPath(cv, Ic.heartPath, px, py, k * 1.1f, rot); paint.style = Paint.Style.FILL; paint.alpha = ia }
                    if (p.grad) paint.shader = LinearGradient(0f, 3f, 0f, 21f, 0xFFFF9AAE.toInt(), 0xFFFF1744.toInt(), Shader.TileMode.CLAMP)
                    drawPath(cv, Ic.heartPath, px, py, k, rot); paint.shader = null
                }
                5 -> drawPath(cv, Ic.sparkPath, px, py, p.size * s / 24f, p.rot + p.vrot * a)
                2 -> cv.drawCircle(px, py, p.size * s / 2f, paint)
                3 -> { cv.save(); cv.translate(px, py); cv.rotate(p.rot + p.vrot * a); val fl = abs(cos(a * p.spin)); val w = p.size * s
                    rect.set(-w / 2f, -w * .28f * fl, w / 2f, w * .28f * fl); cv.drawRect(rect, paint); cv.restore() }
                4 -> {
                    val r = p.size * s / 2f
                    if (p.fill) { paint.alpha = (ia * .18f).toInt(); cv.drawCircle(px, py, r, paint); paint.alpha = ia }
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = p.stroke; cv.drawCircle(px, py, r, paint)
                }
                6 -> { paint.style = Paint.Style.STROKE; paint.strokeWidth = p.stroke; paint.strokeCap = Paint.Cap.ROUND; cv.drawLine(px, py, px - p.vx * .06f, py - p.vy * .06f, paint) }
                7 -> {
                    val ang = p.spin * a; val cs = cos(ang); val sn = sin(ang); val k = p.size * s / 24f
                    val dark = Ic.mix(p.color, 0xFF3A0010.toInt(), .6f)
                    for (i in 7 downTo 1) { paint.color = Ic.mix(p.color, dark, i / 7f); paint.alpha = ia
                        cv.save(); cv.translate(px + sn * i * k * .9f, py); cv.rotate(p.rot); cv.scale(k * cs, k); cv.translate(-12f, -12.3f); cv.drawPath(Ic.heartPath, paint); cv.restore() }
                    paint.shader = LinearGradient(0f, 3f, 0f, 21f, 0xFFFF9AAE.toInt(), 0xFFFF1744.toInt(), Shader.TileMode.CLAMP); paint.alpha = ia
                    cv.save(); cv.translate(px, py); cv.rotate(p.rot); cv.scale(k * cs, k); cv.translate(-12f, -12.3f); cv.drawPath(Ic.heartPath, paint); cv.restore(); paint.shader = null
                }
            }
        }
        if (ps.isEmpty()) last = 0L else postInvalidateOnAnimation()
    }
}
