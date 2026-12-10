package com.meymoun.player

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout

/** سطح "طيني" ثلاثي الأبعاد (للثيم الأبيض العميق): ظل سفلي ناعم متعدد الطبقات + توهج علوي أبيض. يرسم داخل حدوده فقط. */
class ClayDrawable(private val radius: Float, private val top: Int, private val bottom: Int, private val depth: Float,
                   private val shadow: Int = 0xFF7F8DB8.toInt()) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val f = RectF()
    private val q = RectF()
    companion object { fun insetFor(depth: Float) = depth * 1.75f }

    override fun draw(c: Canvas) {
        val b = bounds; val ins = insetFor(depth)
        f.set(b.left + ins, b.top + ins, b.right - ins, b.bottom - ins)
        if (f.width() <= 0f || f.height() <= 0f) return
        val half = minOf(f.width(), f.height()) / 2f
        val rad = if (radius < 0f) half else minOf(radius, half)
        p.style = Paint.Style.FILL; p.shader = null
        val n = 9
        for (i in 0 until n) {
            val t = (i + 1f) / n; val g = depth * 1.1f * (1f - t)
            q.set(f); q.offset(depth * .25f, depth * .6f); q.inset(-g, -g)
            p.color = (shadow and 0x00FFFFFF) or ((9 + 9 * t).toInt() shl 24)
            c.drawRoundRect(q, rad + g, rad + g, p)
        }
        for (i in 0 until 5) {
            val t = (i + 1f) / 5; val g = depth * .7f * (1f - t)
            q.set(f); q.offset(-depth * .45f, -depth * .45f); q.inset(-g, -g)
            p.color = ((20 + 40 * t).toInt() shl 24) or 0x00FFFFFF
            c.drawRoundRect(q, rad + g, rad + g, p)
        }
        p.shader = LinearGradient(f.left, f.top, f.left, f.bottom, top, bottom, Shader.TileMode.CLAMP)
        p.color = Color.WHITE
        c.drawRoundRect(f, rad, rad, p)
        val lw = maxOf(1f, depth * .28f)
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = lw; p.color = 0xB0FFFFFF.toInt()
        q.set(f); q.inset(lw / 2f, lw / 2f)
        c.drawRoundRect(q, maxOf(0f, rad - lw / 2f), maxOf(0f, rad - lw / 2f), p)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

object T {
    const val CARD = 0; const val CHIP = 1; const val CHIP_ON = 2; const val BTN = 3
    var theme = "night"; var prog = "glow"; var like = "classic"; var autoNext = false; var speed = 1f; var fill = false; var sleepMin = 0; var remember = true; var haptic = true; var clean = false; var bg = false
    // واجهة تيك توك
    var ui = "classic"; var tkAvatar = true; var tkDisc = true; var tkLabels = true; var tkTabs = true; var tkCap = true; var tkNav = true
    val uis = listOf("classic" to "الواجهة الحالية", "tiktok" to "تيك توك", "reels" to "ريلز")
    fun tkArray() = booleanArrayOf(tkAvatar, tkDisc, tkLabels, tkTabs, tkCap, tkNav)
    fun setTk(a: BooleanArray) { tkAvatar = a[0]; tkDisc = a[1]; tkLabels = a[2]; tkTabs = a[3]; tkCap = a[4]; tkNav = a[5] }
    fun applyUi(k: String) { ui = k; when (k) { "tiktok" -> setTk(booleanArrayOf(true, true, true, true, true, true)); "reels" -> setTk(booleanArrayOf(false, false, false, false, true, false)) } }
    val themes = listOf("night" to "ليلي", "day" to "نهاري", "anim" to "متحرك", "d3" to "3D", "deep" to "عميق", "w3d" to "أبيض 3D عميق", "sunset" to "غروب", "ocean" to "محيط")
    val progs = listOf("glow" to "خط متوهج", "wave" to "موجة", "bars" to "أعمدة", "dots" to "نقاط", "stripes" to "مخطط", "cap" to "كبسولة 3D", "rocket" to "صاروخ", "hearts" to "قلوب", "segments" to "مقاطع", "ecg" to "نبض", "comet" to "مذنّب")

    fun load(c: Context) {
        val p = c.getSharedPreferences("ui", 0)
        theme = p.getString("theme", "night")!!; if (themes.none { it.first == theme }) theme = "night"
        prog = p.getString("prog", "glow")!!; like = p.getString("like", "classic")!!; autoNext = p.getBoolean("autoNext", false)
        speed = p.getFloat("speed", 1f); fill = p.getBoolean("fill", false); sleepMin = p.getInt("sleepMin", 0)
        remember = p.getBoolean("remember", true); haptic = p.getBoolean("haptic", true); clean = p.getBoolean("clean", false); bg = false  /* التشغيل بالخلفية لا يُحفظ: يبدأ متوقفاً دائماً */
        ui = p.getString("ui", "classic")!!; if (uis.none { it.first == ui }) ui = "classic"
        tkAvatar = p.getBoolean("tkAvatar", true); tkDisc = p.getBoolean("tkDisc", true); tkLabels = p.getBoolean("tkLabels", true); tkTabs = p.getBoolean("tkTabs", true); tkCap = p.getBoolean("tkCap", true); tkNav = p.getBoolean("tkNav", true)
    }
    fun save(c: Context) { c.getSharedPreferences("ui", 0).edit().putString("theme", theme).putString("prog", prog).putString("like", like).putBoolean("autoNext", autoNext).putFloat("speed", speed).putBoolean("fill", fill).putInt("sleepMin", sleepMin).putBoolean("remember", remember).putBoolean("haptic", haptic).putBoolean("clean", clean).putBoolean("bgOn", bg)
        .putString("ui", ui).putBoolean("tkAvatar", tkAvatar).putBoolean("tkDisc", tkDisc).putBoolean("tkLabels", tkLabels).putBoolean("tkTabs", tkTabs).putBoolean("tkCap", tkCap).putBoolean("tkNav", tkNav).apply() }

    fun light(k: String = theme) = k == "day" || k == "w3d"
    fun clay() = theme == "w3d"

    fun bg1(k: String = theme) = when (k) { "day" -> 0xFFF4F7FF; "anim" -> 0xFF1A0B3B; "d3" -> 0xFF10131F; "deep" -> 0xFF020617; "w3d" -> 0xFFF8FAFF; "sunset" -> 0xFF2B0B2E; "ocean" -> 0xFF03242E; else -> 0xFF070A14 }.toInt()
    fun bg2(k: String = theme) = when (k) { "day" -> 0xFFDDE6FF; "anim" -> 0xFF3A0B5E; "d3" -> 0xFF1B2140; "deep" -> 0xFF0A1B3D; "w3d" -> 0xFFDDE3F3; "sunset" -> 0xFF7A1F4B; "ocean" -> 0xFF0A4A5C; else -> 0xFF0E1330 }.toInt()
    fun card(k: String = theme) = when (k) { "day" -> 0xFFFFFFFF; "anim" -> 0x33FFFFFF; "d3" -> 0xFF1C2340; "deep" -> 0xCC0B1A3A; "w3d" -> 0xFFFFFFFF; "sunset" -> 0x33FFFFFF; "ocean" -> 0x33FFFFFF; else -> 0xFF121830 }.toInt()
    fun chip(k: String = theme) = if (k == "day") 0xFFE3E9FA.toInt() else if (k == "w3d") 0xFFFFFFFF.toInt() else if (k == "anim" || k == "sunset" || k == "ocean") 0x33FFFFFF else 0xFF1B2342.toInt()
    fun fg(k: String = theme) = if (k == "day") 0xFF0B1020.toInt() else if (k == "w3d") 0xFF1C2340.toInt() else Color.WHITE
    fun mut(k: String = theme) = if (k == "day") 0xFF5B6385.toInt() else if (k == "w3d") 0xFF7A84A6.toInt() else 0xFF8A93B2.toInt()
    fun acc(k: String = theme) = when (k) { "day" -> 0xFF0A84FF; "anim" -> 0xFFFFD54F; "deep" -> 0xFF2DE2C8; "w3d" -> 0xFF6F7CFF; "sunset" -> 0xFFFFB86B; "ocean" -> 0xFF5CF0E0; else -> 0xFF5CE1FF }.toInt()
    fun acc2(k: String = theme) = when (k) { "anim" -> 0xFFFF4FA3; "deep" -> 0xFF6A8BFF; "w3d" -> 0xFFA06BFF; "sunset" -> 0xFFFF5E7E; "ocean" -> 0xFF4C8DFF; else -> 0xFF8B5CFF }.toInt()
    fun sheet() = when (theme) { "day" -> 0xFFF4F7FF; "anim" -> 0xFF220A45; "d3" -> 0xFF161B33; "deep" -> 0xFF061226; "w3d" -> 0xFFF3F5FC; "sunset" -> 0xFF2B0B2E; "ocean" -> 0xFF03242E; else -> 0xFF0B1022 }.toInt()
    /** لون النص فوق الأزرار المتدرجة */
    fun onAcc() = if (light()) Color.WHITE else 0xFF04101F.toInt()
    /** ألوان الأيقونات */
    fun ico1() = when (theme) { "day" -> 0xFF0B1020; "w3d" -> 0xFF7C8CFF; else -> 0xFFFFFFFF }.toInt()
    fun ico2() = when (theme) { "day" -> 0xFF0B1020; "w3d" -> 0xFF5A4BE8; else -> 0xFFFFFFFF }.toInt()

    fun depth(c: Context, kind: Int): Float = (when (kind) { CARD -> 7f; BTN -> 5f; else -> 3.5f }) * c.resources.displayMetrics.density
    /** الهامش الداخلي الذي تحتاجه الأسطح الطينية لرسم ظلها (0 في بقية الثيمات) */
    fun inset(c: Context, kind: Int): Int = if (clay()) ClayDrawable.insetFor(depth(c, kind)).toInt() else 0

    /** خلفية الأسطح حسب الثيم. rDp < 0 تعني كبسولة/دائرة كاملة */
    fun surface(c: Context, kind: Int, rDp: Int): Drawable {
        val d = c.resources.displayMetrics.density
        if (clay()) {
            val rad = if (rDp < 0) -1f else rDp * d
            return when (kind) {
                CHIP_ON -> ClayDrawable(rad, 0xFF8793FF.toInt(), 0xFF5A67F0.toInt(), depth(c, kind), 0xFF5A67B8.toInt())
                CARD -> ClayDrawable(rad, 0xFFFFFFFF.toInt(), 0xFFF0F3FB.toInt(), depth(c, kind))
                BTN -> ClayDrawable(rad, 0xFFFFFFFF.toInt(), 0xFFE9EDF8.toInt(), depth(c, kind))
                else -> ClayDrawable(rad, 0xFFFFFFFF.toInt(), 0xFFEAEEF9.toInt(), depth(c, kind))
            }
        }
        val g = if (kind == CHIP_ON) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(acc(), acc2())) else GradientDrawable()
        val stroke = if (light()) 0x14000000 else 0x22FFFFFF
        when (kind) {
            CARD -> { g.setColor(card()); g.setStroke(d.toInt().coerceAtLeast(1), stroke) }
            CHIP -> { g.setColor(chip()); g.setStroke(d.toInt().coerceAtLeast(1), stroke) }
            BTN -> if (theme == "day") { g.setColor(0xEEFFFFFF.toInt()); g.setStroke(d.toInt().coerceAtLeast(1), 0x14000000) }
                   else { g.setColor(0x55000000); g.setStroke(d.toInt().coerceAtLeast(1), 0x44FFFFFF) }
        }
        g.cornerRadius = if (rDp < 0) 2000f else rDp * d
        return g
    }

    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    /** خلفيات الثيمات: متحرك (ألوان متدرجة) + عميق (كرات مضيئة) + أبيض 3D (كرات زجاجية عائمة على أعماق مختلفة) */
    fun decorate(c: Context, root: FrameLayout) {
        val anims = mutableListOf<Animator>()
        if (theme == "anim") {
            anims.add(ValueAnimator.ofFloat(0f, 360f).apply { duration = 12000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
                addUpdateListener { val h = it.animatedValue as Float
                    root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.HSVToColor(floatArrayOf(h, .7f, .35f)), Color.HSVToColor(floatArrayOf((h + 80) % 360, .8f, .2f)))) }; start() })
        }
        if (theme == "deep") {
            val cols = intArrayOf(0xFF2DE2C8.toInt(), 0xFF6A8BFF.toInt(), 0xFF8B5CFF.toInt(), 0xFF2DE2C8.toInt())
            val sizes = intArrayOf(260, 320, 220, 180); val gx = intArrayOf(-60, 160, 20, 220); val gy = intArrayOf(80, 260, 520, 640)
            for (i in 0..3) {
                val v = View(c)
                v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = dp(c, sizes[i]) / 2f
                    colors = intArrayOf((cols[i] and 0x00FFFFFF) or 0x66000000, 0x00000000) }
                root.addView(v, FrameLayout.LayoutParams(dp(c, sizes[i]), dp(c, sizes[i]), Gravity.TOP or Gravity.LEFT).apply { leftMargin = dp(c, gx[i]); topMargin = dp(c, gy[i]) })
                anims.add(ObjectAnimator.ofFloat(v, "translationY", 0f, dp(c, 60).toFloat()).apply { duration = 6000L + i * 1500; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start() })
            }
        }
        if (theme == "w3d") {
            val sizes = intArrayOf(190, 120, 76, 150, 54, 96); val gx = intArrayOf(-70, 250, 30, 220, 150, -20)
            val gy = intArrayOf(40, 170, 330, 470, 600, 690); val al = floatArrayOf(.9f, .7f, .55f, .8f, .5f, .65f)
            val pal = arrayOf(intArrayOf(0xFFFFFFFF.toInt(), 0xFFC9D2FF.toInt(), 0xFF8F9DF0.toInt()), intArrayOf(0xFFFFFFFF.toInt(), 0xFFE6CCFF.toInt(), 0xFFB99BF2.toInt()),
                intArrayOf(0xFFFFFFFF.toInt(), 0xFFCFE8FF.toInt(), 0xFF9CC8F5.toInt()))
            for (i in sizes.indices) {
                val s = dp(c, sizes[i])
                val v = View(c)
                v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = s * .78f
                    setGradientCenter(.32f, .28f); colors = pal[i % pal.size] }
                v.alpha = al[i]
                root.addView(v, FrameLayout.LayoutParams(s, s, Gravity.TOP or Gravity.LEFT).apply { leftMargin = dp(c, gx[i]); topMargin = dp(c, gy[i]) })
                val amp = dp(c, 14 + (sizes[i] / 8)).toFloat()
                anims.add(ObjectAnimator.ofFloat(v, "translationY", -amp, amp).apply { duration = 4200L + i * 900; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; interpolator = android.view.animation.AccelerateDecelerateInterpolator(); start() })
                anims.add(ObjectAnimator.ofFloat(v, "translationX", amp / 2, -amp / 2).apply { duration = 5600L + i * 700; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; interpolator = android.view.animation.AccelerateDecelerateInterpolator(); start() })
            }
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { anims.forEach { it.cancel() } } })
    }

    /** نافذة الإعدادات: الثيم + شريط التقدم + حركة الإعجاب (مع معاينة حية) */
    fun settings(a: Activity, done: () -> Unit) = Settings.show(a, done)
}
