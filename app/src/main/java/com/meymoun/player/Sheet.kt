package com.meymoun.player

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** عناصر واجهة مشتركة */
object Ui {
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun head(c: Context, label: String) = TextView(c).apply {
        text = label; setTextColor(T.acc()); textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(c, 4), dp(c, 16), dp(c, 4), dp(c, 8)) }

    fun chip(c: Context, label: String, on: Boolean, icon: String? = null, onClick: () -> Unit): LinearLayout {
        val kind = if (on) T.CHIP_ON else T.CHIP
        val e = T.inset(c, kind); val col = if (on) T.onAcc() else T.fg()
        return LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = T.surface(c, kind, 20)
            setPadding(dp(c, 14) + e, dp(c, 8) + e, dp(c, 14) + e, dp(c, 8) + e)
            if (icon != null) addView(IconView(c, icon).apply { forceFlat = true; c1 = col }, LinearLayout.LayoutParams(dp(c, 18), dp(c, 18)).apply { marginEnd = dp(c, 6) })
            addView(TextView(c).apply { text = label; setTextColor(col); textSize = 14f; gravity = Gravity.CENTER }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            setOnClickListener { onClick() }
        }
    }

    /** صف خيارات يلتف تلقائياً. onPick يُستدعى بعد تغيير القيمة */
    fun chips(c: Context, opts: List<Pair<String, String>>, sel: () -> String, set: (String) -> Unit, onPick: () -> Unit): FlowLayout {
        val f = FlowLayout(c, dp(c, 4), dp(c, 4))
        opts.forEach { (k, l) -> f.addView(chip(c, l, sel() == k) { set(k); onPick() }) }
        return f
    }

    fun toggleRow(c: Context, label: String, on: Boolean, onChange: (Boolean) -> Unit): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6))
        addView(TextView(c).apply { text = label; setTextColor(T.fg()); textSize = 15f }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(ToggleView(c, on), LinearLayout.LayoutParams(dp(c, 54), dp(c, 34)))
        setOnClickListener { onChange(!on) }
    }

    fun pill(c: Context, label: String, primary: Boolean, onClick: () -> Unit): TextView {
        val kind = if (primary) T.CHIP_ON else T.CHIP; val e = T.inset(c, kind)
        return TextView(c).apply {
            text = label; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setTextColor(if (primary) T.onAcc() else T.fg()); background = T.surface(c, kind, -1)
            setPadding(dp(c, 18) + e, dp(c, 12) + e, dp(c, 18) + e, dp(c, 12) + e); setOnClickListener { onClick() } }
    }
}

/** تخطيط يلتف (Flow) يراعي الاتجاه RTL */
class FlowLayout(c: Context, private val hs: Int, private val vs: Int) : ViewGroup(c) {
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val maxW = MeasureSpec.getSize(wSpec) - paddingLeft - paddingRight
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i); if (v.visibility == GONE) continue
            v.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val w = v.measuredWidth; val h = v.measuredHeight
            if (x > 0 && x + w > maxW) { x = 0; y += rowH + vs; rowH = 0 }
            x += w + hs; rowH = maxOf(rowH, h)
        }
        setMeasuredDimension(MeasureSpec.getSize(wSpec), y + rowH + paddingTop + paddingBottom)
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL; val maxW = r - l - paddingLeft - paddingRight
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i); if (v.visibility == GONE) continue
            val w = v.measuredWidth; val h = v.measuredHeight
            if (x > 0 && x + w > maxW) { x = 0; y += rowH + vs; rowH = 0 }
            val left = if (rtl) paddingLeft + maxW - x - w else paddingLeft + x
            v.layout(left, paddingTop + y, left + w, paddingTop + y + h)
            x += w + hs; rowH = maxOf(rowH, h)
        }
    }
}

/** مفتاح تشغيل/إيقاف مرسوم */
class ToggleView(c: Context, private val on: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = c.resources.displayMetrics.density
    private val rf = RectF()
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val th = 26 * d; val tw = 46 * d
        rf.set((w - tw) / 2f, (h - th) / 2f, (w + tw) / 2f, (h + th) / 2f)
        p.style = Paint.Style.FILL
        if (on) p.shader = LinearGradient(rf.left, 0f, rf.right, 0f, T.acc(), T.acc2(), Shader.TileMode.CLAMP) else { p.shader = null; p.color = if (T.light()) 0x33000000 else 0x44808080 }
        cv.drawRoundRect(rf, th / 2f, th / 2f, p); p.shader = null
        val kr = th / 2f - 3 * d; val kx = if (on) rf.right - th / 2f else rf.left + th / 2f
        for (i in 0 until 4) { p.color = (0x14 shl 24); cv.drawCircle(kx, rf.centerY() + (2 + i) * d * .6f, kr + (3 - i) * d * .5f, p) }
        p.color = Color.WHITE; cv.drawCircle(kx, rf.centerY(), kr, p)
    }
}

/** معاينة صغيرة للثيم */
class ThemeSwatch(c: Context, private val key: String, private val label: String, private val sel: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = c.resources.displayMetrics.density
    private val rf = RectF()
    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension((100 * d).toInt(), (120 * d).toInt()) }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = 18 * d
        rf.set(3 * d, 3 * d, w - 3 * d, h - 3 * d)
        p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, rf.top, 0f, rf.bottom, T.bg1(key), T.bg2(key), Shader.TileMode.CLAMP); cv.drawRoundRect(rf, r, r, p)
        p.shader = null
        if (key == "w3d") { p.color = 0x22000000; rf.set(13 * d, 20 * d, w - 9 * d, 60 * d); cv.drawRoundRect(rf, 10 * d, 10 * d, p) }
        rf.set(12 * d, 16 * d, w - 12 * d, 54 * d)
        p.color = T.card(key); cv.drawRoundRect(rf, 10 * d, 10 * d, p)
        p.shader = LinearGradient(rf.left, 0f, rf.right, 0f, T.acc(key), T.acc2(key), Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(rf.left + 8 * d, rf.top + 9 * d, rf.left + 44 * d, rf.top + 15 * d), 3 * d, 3 * d, p)
        p.shader = null; p.color = T.mut(key); p.alpha = 150
        cv.drawRoundRect(RectF(rf.left + 8 * d, rf.top + 22 * d, rf.right - 12 * d, rf.top + 26 * d), 2 * d, 2 * d, p)
        cv.drawRoundRect(RectF(rf.left + 8 * d, rf.top + 30 * d, rf.right - 28 * d, rf.top + 34 * d), 2 * d, 2 * d, p)
        p.alpha = 255
        p.shader = LinearGradient(w - 38 * d, 66 * d, w - 14 * d, 90 * d, T.acc(key), T.acc2(key), Shader.TileMode.CLAMP)
        cv.drawCircle(w - 26 * d, 78 * d, 12 * d, p); p.shader = null
        p.color = T.fg(key); p.textSize = 12 * d; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        cv.drawText(label, w / 2f, h - 12 * d, p)
        if (sel) { p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = T.acc(key); rf.set(3 * d, 3 * d, w - 3 * d, h - 3 * d); cv.drawRoundRect(rf, r, r, p) }
    }
}

/** نافذة سفلية (Bottom Sheet) قابلة لإعادة البناء، متوافقة مع كل الثيمات */
class SheetDialog(private val a: Activity, private val title: String, private val body: (SheetDialog) -> View,
                  private val onSave: () -> Unit, private val onCancel: () -> Unit,
                  private val saveLabel: String = "حفظ", private val showCancel: Boolean = true) {
    private val dlg = Dialog(a, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
    private var scroll: ScrollView? = null
    private var finished = false
    private fun dp(v: Int) = Ui.dp(a, v)

    private fun build(): View {
        val r = dp(28).toFloat()
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply { setColor(T.sheet()); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        }
        val head = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(10), dp(12), dp(0)) }
        head.addView(TextView(a).apply { text = title; setTextColor(T.fg()); textSize = 20f; typeface = Typeface.DEFAULT_BOLD }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        head.addView(IconButton(a, "close", 38).apply { setOnClickListener { cancel() } }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        root.addView(head, MATCH_PARENT, WRAP_CONTENT)
        val sv = ScrollView(a).apply { isVerticalScrollBarEnabled = false; clipToPadding = false }
        val inner = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), dp(12)); clipChildren = false; clipToPadding = false }
        inner.addView(body(this), MATCH_PARENT, WRAP_CONTENT)
        sv.addView(inner, MATCH_PARENT, WRAP_CONTENT); scroll = sv
        root.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val foot = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), dp(6), dp(14), dp(14)); gravity = Gravity.CENTER }
        foot.addView(Ui.pill(a, saveLabel, true) { save() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (showCancel) foot.addView(Ui.pill(a, "إلغاء", false) { cancel() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(foot, MATCH_PARENT, WRAP_CONTENT)
        return root
    }

    private fun save() { if (finished) return; finished = true; onSave(); dlg.dismiss() }
    private fun cancel() { if (finished) return; finished = true; onCancel(); dlg.dismiss() }

    fun rebuild() {
        val y = scroll?.scrollY ?: 0
        dlg.setContentView(build())
        scroll?.post { scroll?.scrollTo(0, y) }
    }

    fun show() {
        dlg.setOnCancelListener { cancel() }
        dlg.setCanceledOnTouchOutside(true)
        dlg.setContentView(build())
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setGravity(Gravity.BOTTOM)
            setLayout(MATCH_PARENT, (a.resources.displayMetrics.heightPixels * 0.9f).toInt()); setDimAmount(.55f)
        }
        dlg.show()
        dlg.window?.decorView?.let { v -> v.translationY = dp(80).toFloat(); v.alpha = 0f; v.animate().translationY(0f).alpha(1f).setDuration(260).start() }
    }
}

/** نافذة الإعدادات: الثيم + شريط التقدم + حركة الإعجاب + التشغيل التلقائي */
object Settings {
    fun show(a: Activity, done: () -> Unit) {
        val oT = T.theme; val oP = T.prog; val oL = T.like; val oA = T.autoNext; val oS = T.speed; val oF = T.fill; val oM = T.sleepMin; val oR = T.remember; val oH = T.haptic; val oC = T.clean; val oB = T.bg
        val oU = T.ui; val oK = T.tkArray()
        SheetDialog(a, "الإعدادات", { s -> body(a, s) }, { T.save(a); done() }, { T.theme = oT; T.prog = oP; T.like = oL; T.autoNext = oA; T.speed = oS; T.fill = oF; T.sleepMin = oM; T.remember = oR; T.haptic = oH; T.clean = oC; T.bg = oB; T.ui = oU; T.setTk(oK) }).show()
    }

    private fun body(a: Activity, s: SheetDialog): View {
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }
        fun dp(v: Int) = Ui.dp(a, v)
        // --- الثيم ---
        col.addView(Ui.head(a, "الثيم"))
        val fl = FlowLayout(a, dp(10), dp(10))
        T.themes.forEach { (k, l) -> fl.addView(ThemeSwatch(a, k, l, T.theme == k).apply { setOnClickListener { T.theme = k; s.rebuild() } }) }
        col.addView(fl, MATCH_PARENT, WRAP_CONTENT)
        // --- واجهة تيك توك ---
        col.addView(Ui.head(a, "واجهة المشغّل (نمط تيك توك)"))
        col.addView(Ui.chips(a, T.uis, { T.ui }, { T.applyUi(it) }) { s.rebuild() }, MATCH_PARENT, WRAP_CONTENT)
        if (T.ui != "classic") {
            col.addView(Ui.toggleRow(a, "صورة القناة + زر المتابعة (+)", T.tkAvatar) { T.tkAvatar = it; s.rebuild() })
            col.addView(Ui.toggleRow(a, "القرص الدوّار (الموسيقى)", T.tkDisc) { T.tkDisc = it; s.rebuild() })
            col.addView(Ui.toggleRow(a, "أسماء تحت الأزرار الجانبية", T.tkLabels) { T.tkLabels = it; s.rebuild() })
            col.addView(Ui.toggleRow(a, "تبويبات الأعلى: لك / المفضلة", T.tkTabs) { T.tkTabs = it; s.rebuild() })
            col.addView(Ui.toggleRow(a, "نص بنمط تيك توك (القناة + الوقت + الصوت الأصلي)", T.tkCap) { T.tkCap = it; s.rebuild() })
            col.addView(Ui.toggleRow(a, "شريط التنقل السفلي (الرئيسية، المفضلة، الإعدادات، الملف الشخصي)", T.tkNav) { T.tkNav = it; s.rebuild() })
        }
        // --- شريط التقدم ---
        col.addView(Ui.head(a, "شكل شريط التقدم"))
        col.addView(Ui.chips(a, T.progs, { T.prog }, { T.prog = it }) { s.rebuild() }, MATCH_PARENT, WRAP_CONTENT)
        col.addView(ProgressView(a).apply { demo = true }, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { topMargin = dp(8) })
        // --- حركة الإعجاب ---
        col.addView(Ui.head(a, "حركة الإعجاب"))
        val stage = FrameLayout(a).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0B1022.toInt(), 0xFF1B2140.toInt())).apply { cornerRadius = dp(22).toFloat() } }
        val heart = IconButton(a, "heart", 56).apply { icon.c1 = 0xFFFF8FA3.toInt(); icon.c2 = 0xFFFF1744.toInt() }
        stage.addView(heart, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        val fx = FxView(a); stage.addView(fx, MATCH_PARENT, MATCH_PARENT)
        stage.addView(TextView(a).apply { text = "اضغط القلب أو انقر مرتين للمعاينة"; setTextColor(0x99FFFFFF.toInt()); textSize = 11f },
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(8) })
        fun preview(k: Float) { fx.play(T.like, stage.width / 2f, stage.height / 2f, k) }
        heart.setOnClickListener { heart.icon.animate().scaleX(1.3f).scaleY(1.3f).setDuration(120).withEndAction { heart.icon.animate().scaleX(1f).scaleY(1f).setDuration(200).start() }.start(); preview(.6f) }
        val gd = android.view.GestureDetector(a, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onDoubleTap(e: MotionEvent): Boolean { fx.play(T.like, e.x, e.y, 1f); return true } })
        stage.setOnTouchListener { _, e -> gd.onTouchEvent(e); true }
        col.addView(stage, LinearLayout.LayoutParams(MATCH_PARENT, dp(170)).apply { bottomMargin = dp(10) })
        col.addView(Ui.chips(a, LikeFx.styles, { T.like }, { T.like = it }) { s.rebuild() }, MATCH_PARENT, WRAP_CONTENT)
        stage.post { if (stage.width > 0) preview(.8f) }
        // --- التشغيل ---
        col.addView(Ui.head(a, "التشغيل"))
        col.addView(Ui.toggleRow(a, "الانتقال تلقائياً للفيديو التالي عند انتهاء الفيديو", T.autoNext) { T.autoNext = it; s.rebuild() })
        col.addView(Ui.toggleRow(a, "ملء الشاشة (قص الأطراف)", T.fill) { T.fill = it; s.rebuild() })
        col.addView(Ui.head(a, "سرعة التشغيل"))
        col.addView(Ui.chips(a, listOf("0.5" to "0.5x", "0.75" to "0.75x", "1.0" to "عادية", "1.25" to "1.25x", "1.5" to "1.5x", "2.0" to "2x"), { T.speed.toString() }, { T.speed = it.toFloat() }) { s.rebuild() }, MATCH_PARENT, WRAP_CONTENT)
        col.addView(Ui.head(a, "مؤقت النوم (إيقاف تلقائي)"))
        col.addView(Ui.chips(a, listOf("0" to "بدون", "15" to "15 دقيقة", "30" to "30 دقيقة", "60" to "ساعة"), { T.sleepMin.toString() }, { T.sleepMin = it.toInt() }) { s.rebuild() }, MATCH_PARENT, WRAP_CONTENT)
        col.addView(Ui.head(a, "إضافات"))
        col.addView(Ui.toggleRow(a, "التشغيل في الخلفية (إشعار + شاشة القفل)", T.bg) { T.bg = it; s.rebuild() })
        col.addView(Ui.toggleRow(a, "تذكّر موضع التوقف في كل فيديو", T.remember) { T.remember = it; s.rebuild() })
        col.addView(Ui.toggleRow(a, "اهتزاز خفيف عند الإعجاب والإيقاف", T.haptic) { T.haptic = it; s.rebuild() })
        col.addView(Ui.toggleRow(a, "وضع نظيف (إخفاء الأزرار الجانبية والعنوان)", T.clean) { T.clean = it; s.rebuild() })
        col.addView(Ui.head(a, "صورة الزر الجانبي"))
        val pl = { LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) } }
        col.addView(Ui.pill(a, "اختيار صورة من المعرض وقصّها", true) { a.startActivityForResult(android.content.Intent(a, CropActivity::class.java), 51) }, pl())
        if (Avatar.exists(a)) col.addView(Ui.pill(a, "إزالة الصورة", false) { Avatar.clear(a); s.rebuild() }, pl())
        col.addView(Ui.head(a, "مساعدة"))
        col.addView(Ui.pill(a, "عرض التعليمات", false) { if (a is ReelsActivity) Guide.showReels(a, true) else Guide.showMain(a, true) }, pl())
        return col
    }
}
