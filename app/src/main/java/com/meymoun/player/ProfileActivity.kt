package com.meymoun.player

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** صفحة المطوّر: نبذة + أزرار مراسلة واتساب (الأرقام مخفية عن الواجهة) */
class ProfileActivity : Activity() {
    private val anims = ArrayList<Animator>()
    private fun dp(v: Int) = Ui.dp(this, v)

    // أرقام التواصل: تُستخدم داخل الرابط فقط ولا تظهر للمستخدم
    private val phones = listOf("967780577378", "967780130580")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        T.load(this)
        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(T.bg1(), T.bg2()))
            layoutDirection = View.LAYOUT_DIRECTION_RTL; fitsSystemWindows = true
        }
        T.decorate(this, root)
        val sv = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(56), dp(20), dp(32)) }
        sv.addView(col, MATCH_PARENT, WRAP_CONTENT)
        root.addView(sv, MATCH_PARENT, MATCH_PARENT)
        root.addView(IconButton(this, "back", 44).apply { setOnClickListener { finish() } },
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.RIGHT).apply { topMargin = dp(6); rightMargin = dp(6) })

        // ---- الصورة الرمزية: حلقة متدرجة تدور ببطء ----
        val ring = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(T.acc(), T.acc2(), T.acc())).apply { shape = GradientDrawable.OVAL } }
        val face = TextView(this).apply {
            text = "م"; textSize = 46f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(T.fg()); includeFontPadding = false
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(T.sheet()) }
        }
        val avatar = FrameLayout(this)
        avatar.addView(ring, FrameLayout.LayoutParams(dp(124), dp(124), Gravity.CENTER))
        avatar.addView(face, FrameLayout.LayoutParams(dp(114), dp(114), Gravity.CENTER))
        anims.add(ObjectAnimator.ofFloat(ring, View.ROTATION, 0f, 360f).apply { duration = 9000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); start() })
        col.addView(avatar, LinearLayout.LayoutParams(dp(124), dp(124)))

        col.addView(TextView(this).apply { text = "ميمون الجرادي"; textSize = 27f; typeface = Typeface.DEFAULT_BOLD; setTextColor(T.fg()); gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(14) })
        col.addView(Ui.chip(this, "مطوّر ومصمّم التطبيق", true, "spark") {}.also { it.isClickable = false }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(8) })

        // ---- نبذة ----
        val about = card()
        about.addView(Ui.head(this, "نبذة عن المطوّر"))
        about.addView(TextView(this).apply {
            text = "ميمون الجرادي مطوّر يعشق التفاصيل الصغيرة التي تصنع فرقاً كبيراً. يصمّم تطبيقاته بعناية ليجمع بين الجمال والسرعة والبساطة، " +
                "ويؤمن أن البرنامج الجيد هو الذي يمنح المستخدم الراحة من أول لمسة.\n\n" +
                "مشغل ريلزات ثمرة هذا الشغف: حركات ناعمة، ثيمات فاخرة، وتحكّم كامل في تجربة المشاهدة، صُنع بحب ليكون رفيقك اليومي مع فيديوهاتك.\n\n" +
                "يسعده دائماً سماع آرائكم واقتراحاتكم لتطوير التطبيق أكثر وأكثر."
            textSize = 15f; setTextColor(T.fg()); setLineSpacing(0f, 1.25f)
        })
        col.addView(about, cardLp())

        // ---- مميزات التطبيق ----
        val feats = card()
        feats.addView(Ui.head(this, "ماذا يقدّم مشغل ريلزات؟"))
        val fl = FlowLayout(this, dp(6), dp(6))
        listOf("ثيمات فاخرة" to "spark", "واجهة تيك توك" to "film", "حركات إعجاب" to "heart", "تشغيل بالخلفية" to "headphones",
            "شريط تقدم متحرك" to "play", "سرعة ومؤقت نوم" to "tune").forEach { (l, ic) -> fl.addView(Ui.chip(this, l, false, ic) {}.also { it.isClickable = false }) }
        feats.addView(fl, MATCH_PARENT, WRAP_CONTENT)
        col.addView(feats, cardLp())

        // ---- التواصل ----
        val contact = card()
        contact.addView(Ui.head(this, "تواصل مع المطوّر"))
        contact.addView(TextView(this).apply { text = "للاستفسار أو الاقتراح أو الدعم، راسلني مباشرة على واتساب"; textSize = 14f; setTextColor(T.mut()); setPadding(dp(4), 0, dp(4), dp(10)) })
        contact.addView(waButton("مراسلة عبر واتساب", phones[0], 0xFF25D366.toInt(), 0xFF128C7E.toInt()), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        contact.addView(waButton("مراسلة على الرقم الثاني", phones[1], 0xFF2DE2C8.toInt(), 0xFF25D366.toInt()), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        col.addView(contact, cardLp())

        col.addView(TextView(this).apply { text = "© ميمون الجرادي - جميع الحقوق محفوظة"; textSize = 12f; setTextColor(T.mut()); gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(22) })
        setContentView(root)

        // ظهور متتابع للعناصر
        for (i in 0 until col.childCount) {
            val v = col.getChildAt(i); v.alpha = 0f; v.translationY = dp(24).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 80L).setDuration(380).start()
        }
    }

    private fun card(): LinearLayout {
        val e = T.inset(this, T.CARD)
        return LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = T.surface(this@ProfileActivity, T.CARD, 22); setPadding(dp(16) + e, dp(8) + e, dp(16) + e, dp(16) + e) }
    }
    private fun cardLp() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) }

    private fun waButton(label: String, phone: String, g1: Int, g2: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(dp(20), dp(15), dp(20), dp(15))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(g1, g2)).apply { cornerRadius = 2000f }
            elevation = dp(6).toFloat()
        }
        row.addView(IconView(this, "chat").apply { forceFlat = true; c1 = Color.WHITE }, LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(10) })
        row.addView(TextView(this).apply { text = label; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
        row.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(.96f).scaleY(.96f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }
            false
        }
        row.setOnClickListener { openWa(phone) }
        return row
    }

    private fun openWa(phone: String) {
        val msg = Uri.encode("السلام عليكم أستاذ ميمون، راسلتك من تطبيق مشغل ريلزات")
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone?text=$msg"))) }
        catch (e: Exception) { Toast.makeText(this, "تعذّر فتح واتساب", Toast.LENGTH_SHORT).show() }
    }

    override fun onDestroy() { super.onDestroy(); anims.forEach { it.cancel() } }
}
