package com.meymoun.player

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

/** فقاعات حوار أنيقة بدل نوافذ النظام: بطاقة مدوّرة بحدّ متوهّج + أيقونة دائرية نابضة + أزرار متدرجة */
object Bubble {
    private fun dp(a: Activity, v: Int) = (v * a.resources.displayMetrics.density).toInt()
    private fun grad(a: Activity, r: Int) = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(T.acc(), T.acc2())).apply { cornerRadius = dp(a, r).toFloat() }

    /** يبني الإطار (البطاقة + الشارة) ويعيد الحوار وصندوق المحتوى */
    private fun frame(a: Activity, icon: String, cancelable: Boolean, fill: (LinearLayout) -> Unit): Dialog {
        val d = Dialog(a)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setCancelable(cancelable)
        val cardColor = if (T.light()) 0xFFFFFFFF.toInt() else T.bg2()
        val wrap = FrameLayout(a).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; clipChildren = false; clipToPadding = false; setPadding(dp(a, 24), dp(a, 4), dp(a, 24), dp(a, 4)) }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(a, 22), dp(a, 52), dp(a, 22), dp(a, 20))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(cardColor, T.bg1())).apply {
                cornerRadius = dp(a, 30).toFloat(); setStroke(dp(a, 1), (T.acc() and 0x00FFFFFF) or 0x88000000.toInt()) }
            elevation = dp(a, 18).toFloat()
        }
        fill(card)
        wrap.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(a, 38) })
        val badge = FrameLayout(a).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(T.acc(), T.acc2())).apply { shape = GradientDrawable.OVAL; setStroke(dp(a, 4), cardColor) }
            addView(IconView(a, icon).apply { forceFlat = true; c1 = Color.WHITE }, FrameLayout.LayoutParams(dp(a, 34), dp(a, 34), Gravity.CENTER))
        }
        wrap.addView(badge, FrameLayout.LayoutParams(dp(a, 78), dp(a, 78), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        d.setContentView(wrap)
        d.window?.apply { setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setLayout(MATCH_PARENT, WRAP_CONTENT); setDimAmount(.68f) }
        // حركة الدخول + نبض خفيف للشارة
        card.alpha = 0f; card.scaleX = .82f; card.scaleY = .82f; badge.scaleX = 0f; badge.scaleY = 0f
        var pulse: ObjectAnimator? = null
        d.setOnShowListener {
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(1.15f)).start()
            badge.animate().scaleX(1f).scaleY(1f).setStartDelay(140).setDuration(420).setInterpolator(OvershootInterpolator(2.4f)).withEndAction {
                pulse = ObjectAnimator.ofPropertyValuesHolder(badge, PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.09f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.09f)).apply {
                    duration = 900; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start() } }.start()
        }
        d.setOnDismissListener { pulse?.cancel(); badge.animate().cancel() }
        return d
    }

    private fun titleTv(a: Activity, t: String) = TextView(a).apply { text = t; textSize = 21f; typeface = Typeface.DEFAULT_BOLD; setTextColor(T.fg()); gravity = Gravity.CENTER }
    private fun btn(a: Activity, label: String, main: Boolean, f: () -> Unit) = TextView(a).apply {
        text = label; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(a, 10), dp(a, 13), dp(a, 10), dp(a, 13))
        if (main) { setTextColor(Color.WHITE); background = grad(a, 18) }
        else { setTextColor(T.fg()); background = GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = dp(a, 18).toFloat(); setStroke(dp(a, 1), (T.fg() and 0x00FFFFFF) or 0x44000000) } }
        setOnClickListener { f() } }

    /** حوار رسالة/تأكيد. extra = عنصر إضافي (مثل حقل إدخال) يظهر تحت النص */
    fun show(a: Activity, title: String, msg: String, ok: String = "حسناً", cancel: String? = null, icon: String = "info",
             extra: View? = null, cancelable: Boolean = true, onOk: () -> Unit = {}): Dialog {
        lateinit var dlg: Dialog
        dlg = frame(a, icon, cancelable) { card ->
            card.addView(titleTv(a, title), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            if (msg.isNotEmpty()) {
                val tv = TextView(a).apply { text = msg; textSize = 15f; setTextColor(T.mut().let { if (T.light()) it else 0xE6FFFFFF.toInt() }); setLineSpacing(0f, 1.3f); gravity = Gravity.START }
                card.addView(ScrollView(a).apply { isVerticalScrollBarEnabled = false; addView(tv) }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(a, 12) })
            }
            if (extra != null) card.addView(extra, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(a, 14) })
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(btn(a, ok, true) { dlg.dismiss(); onOk() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            if (cancel != null) row.addView(btn(a, cancel, false) { dlg.dismiss() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(a, 10) })
            card.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(a, 20) })
        }
        dlg.show(); return dlg
    }

    /** فقاعة انتظار (غير قابلة للإغلاق) */
    fun loading(a: Activity, msg: String): Dialog {
        val d = frame(a, "film", false) { card ->
            card.addView(ProgressBar(a).apply { isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(T.acc()) }, LinearLayout.LayoutParams(dp(a, 42), dp(a, 42)))
            card.addView(TextView(a).apply { text = msg; textSize = 15.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(T.fg()); gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(a, 14); bottomMargin = dp(a, 6) })
        }
        d.show(); return d
    }
}
