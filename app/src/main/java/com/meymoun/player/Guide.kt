package com.meymoun.player

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** تعليمات الأزرار: تظهر أول مرة يُفتح فيها التطبيق (الرئيسية) وأول مرة يُفتح فيها المشغّل، ويمكن عرضها من الإعدادات */
object Guide {
    private class MaxScroll(c: Context, private val maxPx: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST)) }
    }

    private class Item(val icon: String, val title: String, val desc: String)

    private fun list(a: Activity, items: List<Item>): View {
        fun dp(v: Int) = Ui.dp(a, v)
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        items.forEach { it ->
            val row = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(7)) }
            val ic = FrameLayout(a).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(T.acc(), T.acc2())).apply { shape = GradientDrawable.OVAL }
                addView(IconView(a, it.icon).apply { forceFlat = true; c1 = Color.WHITE }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)) }
            row.addView(ic, LinearLayout.LayoutParams(dp(42), dp(42)))
            val tx = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
            tx.addView(TextView(a).apply { text = it.title; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(T.fg()) })
            tx.addView(TextView(a).apply { text = it.desc; textSize = 13f; setTextColor(if (T.light()) T.mut() else 0xCCFFFFFF.toInt()); setLineSpacing(0f, 1.2f) })
            row.addView(tx, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            box.addView(row, MATCH_PARENT, WRAP_CONTENT)
        }
        return MaxScroll(a, (a.resources.displayMetrics.heightPixels * .52f).toInt()).apply { isVerticalScrollBarEnabled = false; addView(box) }
    }

    private fun once(a: Activity, key: String, force: Boolean): Boolean {
        val sp = a.getSharedPreferences("guide", Context.MODE_PRIVATE)
        if (!force && sp.getBoolean(key, false)) return false
        sp.edit().putBoolean(key, true).apply(); return true
    }

    fun showMain(a: Activity, force: Boolean = false) {
        if (!once(a, "main", force)) return
        Bubble.show(a, "أهلاً بك في التطبيق", "", ok = "ابدأ", icon = "spark", extra = list(a, listOf(
            Item("plus", "رفع فيديوهات", "ارفع فيديوهاتك ومجلداتك إلى قسم «${Klash.LABEL}»."),
            Item("search", "بحث", "ابحث عن فيديو أو مجلد بالاسم."),
            Item("grid", "طريقة العرض", "بدّل بين القائمة والشبكة وشبكة تيك توك."),
            Item("shuffle", "تشغيل عشوائي", "شغّل فيديوهات القسم بترتيب عشوائي."),
            Item("user", "الملف الشخصي", "نبذة عن المطوّر وطرق التواصل."),
            Item("spark", "الإعدادات", "الثيم وشريط التقدم وحركة الإعجاب وصورة الزر الجانبي."),
            Item("tune", "العرض والفرز", "رتّب الفيديوهات وأظهر أو أخفِ المعلومات."),
            Item("play", "الزر العائم", "يكمل آخر فيديو شغّلته."))))
    }

    fun showReels(a: Activity, force: Boolean = false) {
        if (!once(a, "reels", force)) return
        Bubble.show(a, "تعليمات المشغّل", "", ok = "فهمت", icon = "film", extra = list(a, listOf(
            Item("film", "الإيماءات", "اسحب للأعلى للتالي وللأسفل للسابق. نقرة = إيقاف/تشغيل، نقرتان = إعجاب، ضغطة مطولة = سرعة 2x."),
            Item("user", "صورة الحساب", "اضغطها لفتح الملف الشخصي، و«+» للمتابعة، واضغط عليها مطولاً لتغيير صورتها من المعرض."),
            Item("heart", "إعجاب", "تجد ما أعجبك في «المفضلة»."),
            Item("share", "مشاركة", "أرسل الفيديو لأي تطبيق."),
            Item("volume", "الصوت", "كتم الصوت أو تشغيله."),
            Item("gear", "الإعدادات", "الثيم والسرعة ومؤقت النوم وغيرها."),
            Item("info", "معلومات", "تفاصيل الفيديو."),
            Item("headphones", "التشغيل في الخلفية", "الزر أعلى اليسار: يكمل الصوت بعد الخروج من التطبيق."))))
    }
}
