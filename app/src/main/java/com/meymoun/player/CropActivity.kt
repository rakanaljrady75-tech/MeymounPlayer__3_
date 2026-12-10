package com.meymoun.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.FileOutputStream

/** يختار صورة من المعرض ثم يقصّها (تحريك + تكبير بإصبعين + شريط لتغيير مقاس القص) ويحفظها كصورة للزر الجانبي */
class CropActivity : Activity() {
    private lateinit var cv: CropView
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        T.load(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; fitsSystemWindows = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(T.bg1(), T.bg2())) }
        root.addView(TextView(this).apply { text = "قصّ الصورة"; textSize = 21f; setTextColor(T.acc()); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(20), dp(12), dp(20), dp(4)) }, MATCH_PARENT, WRAP_CONTENT)
        root.addView(TextView(this).apply { text = "اسحب الصورة لتحريكها، وبإصبعين للتكبير والتصغير"; textSize = 13f; setTextColor(T.mut()); setPadding(dp(20), 0, dp(20), dp(8)) }, MATCH_PARENT, WRAP_CONTENT)
        cv = CropView(this)
        root.addView(cv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(TextView(this).apply { text = "مقاس القص"; textSize = 14f; setTextColor(T.fg()); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(20), dp(12), dp(20), 0) }, MATCH_PARENT, WRAP_CONTENT)
        val seek = SeekBar(this).apply { max = 100; progress = 55; progressTintList = ColorStateList.valueOf(T.acc()); thumbTintList = ColorStateList.valueOf(T.acc())
            setPadding(dp(24), dp(10), dp(24), dp(10))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { cv.setFrac(.3f + .65f * p / 100f) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        root.addView(seek, MATCH_PARENT, WRAP_CONTENT)
        val row = LinearLayout(this).apply { setPadding(dp(14), dp(4), dp(14), dp(14)) }
        fun put(v: View) = row.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        put(Ui.pill(this, "تدوير", false) { cv.rotate() })
        put(Ui.pill(this, "إلغاء", false) { setResult(RESULT_CANCELED); finish() })
        put(Ui.pill(this, "قص وحفظ", true) { save() })
        root.addView(row, MATCH_PARENT, WRAP_CONTENT)
        setContentView(root)
        cv.setFrac(.3f + .65f * 55 / 100f)
        val u = intent.data
        if (u != null) load(u) else if (b == null) pick()
    }

    private fun pick() {
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) }, 41)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val u = data?.data
        if (req == 41 && res == RESULT_OK && u != null) load(u) else if (req == 41) finish()
    }

    private fun load(u: Uri) {
        val bm = decode(u)
        if (bm == null) { Toast.makeText(this, "تعذّر فتح الصورة", Toast.LENGTH_LONG).show(); finish(); return }
        cv.setBitmap(bm)
    }

    private fun decode(u: Uri): Bitmap? {
        try {
            val bo = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bo) }
            var ss = 1
            while (maxOf(bo.outWidth, bo.outHeight) / ss > 2048) ss *= 2
            val o = BitmapFactory.Options().apply { inSampleSize = ss }
            var bm = contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
            val deg = try { contentResolver.openInputStream(u)?.use { s ->
                when (ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90; 3 -> 180; 8 -> 270; else -> 0 } } ?: 0 } catch (e: Throwable) { 0 }
            if (deg != 0) { val m = Matrix().apply { postRotate(deg.toFloat()) }; bm = Bitmap.createBitmap(bm, 0, 0, bm.width, bm.height, m, true) }
            return bm
        } catch (e: Throwable) { return null }
    }

    private fun save() {
        val r = cv.crop(512)
        if (r == null) { Toast.makeText(this, "اختر صورة أولاً", Toast.LENGTH_SHORT).show(); return }
        try { FileOutputStream(Avatar.file(this)).use { r.compress(Bitmap.CompressFormat.PNG, 100, it) } } catch (e: Throwable) { Toast.makeText(this, "تعذّر الحفظ", Toast.LENGTH_LONG).show(); return }
        Avatar.load(this)
        setResult(RESULT_OK); finish()
    }
}

/** منطقة القص: دائرة (مثل الزر) فوق الصورة؛ الصورة تتحرك وتكبر خلفها وتبقى دائماً مغطّية للدائرة */
class CropView(c: Context) : View(c) {
    private var bmp: Bitmap? = null
    private val m = Matrix()
    private var frac = .7f
    private var fitted = false
    private val d = c.resources.displayMetrics.density
    private val pb = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dim = Paint().apply { color = 0xCC000000.toInt() }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f * d; color = Color.WHITE }
    private val path = Path()
    private val rect = RectF()
    private var lx = 0f; private var ly = 0f

    private fun diam() = minOf(width, height) * frac
    private fun cx() = width / 2f
    private fun cy() = height / 2f

    fun setBitmap(b: Bitmap) { bmp = b; fitted = false; fit(); invalidate() }
    fun setFrac(f: Float) { frac = f; ensure(); invalidate() }
    fun rotate() {
        val b = bmp ?: return
        bmp = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(90f) }, true)
        fitted = false; fit(); invalidate()
    }

    private fun fit() {
        val b = bmp ?: return
        if (width == 0 || height == 0) return
        val s = maxOf(diam() / b.width, diam() / b.height)
        m.reset(); m.postScale(s, s); m.postTranslate(cx() - b.width * s / 2f, cy() - b.height * s / 2f)
        fitted = true
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); if (!fitted) fit() else ensure() }

    private fun scaleNow(): Float { val v = FloatArray(9); m.getValues(v); return v[Matrix.MSCALE_X] }

    /** يضمن أن الصورة تغطي الدائرة بالكامل وأن التكبير ضمن حدود معقولة */
    private fun ensure() {
        val b = bmp ?: return
        if (width == 0) return
        val dm = diam(); val minS = maxOf(dm / b.width, dm / b.height)
        val s = scaleNow()
        if (s < minS) m.postScale(minS / s, minS / s, cx(), cy()) else if (s > minS * 8f) m.postScale(minS * 8f / s, minS * 8f / s, cx(), cy())
        rect.set(0f, 0f, b.width.toFloat(), b.height.toFloat()); m.mapRect(rect)
        val l = cx() - dm / 2f; val r = cx() + dm / 2f; val t = cy() - dm / 2f; val bt = cy() + dm / 2f
        var dx = 0f; var dy = 0f
        if (rect.left > l) dx = l - rect.left else if (rect.right < r) dx = r - rect.right
        if (rect.top > t) dy = t - rect.top else if (rect.bottom < bt) dy = bt - rect.bottom
        if (dx != 0f || dy != 0f) m.postTranslate(dx, dy)
    }

    private val sg = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(g: ScaleGestureDetector): Boolean { m.postScale(g.scaleFactor, g.scaleFactor, g.focusX, g.focusY); ensure(); invalidate(); return true } })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        sg.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y }
            MotionEvent.ACTION_POINTER_DOWN -> { lx = e.getX(0); ly = e.getY(0) }
            MotionEvent.ACTION_POINTER_UP -> { val i = if (e.actionIndex == 0) 1 else 0; lx = e.getX(i); ly = e.getY(i) }
            MotionEvent.ACTION_MOVE -> if (!sg.isInProgress && e.pointerCount == 1) {
                m.postTranslate(e.x - lx, e.y - ly); lx = e.x; ly = e.y; ensure(); invalidate() }
        }
        return true
    }

    override fun onDraw(cv: Canvas) {
        val b = bmp ?: return
        cv.drawBitmap(b, m, pb)
        path.reset(); path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        path.addCircle(cx(), cy(), diam() / 2f, Path.Direction.CW)
        cv.drawPath(path, dim)
        cv.drawCircle(cx(), cy(), diam() / 2f, ring)
    }

    /** الناتج مربع بمقاس out (يُعرض دائرياً على الزر) */
    fun crop(out: Int): Bitmap? {
        val b = bmp ?: return null
        val dm = diam(); if (dm <= 0f) return null
        val res = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888)
        val mm = Matrix(m); mm.postTranslate(-(cx() - dm / 2f), -(cy() - dm / 2f)); mm.postScale(out / dm, out / dm)
        Canvas(res).drawBitmap(b, mm, pb)
        return res
    }
}
