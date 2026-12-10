package com.meymoun.player

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT as MP
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT as WC
import android.widget.*
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

data class Video(val uri: Uri, val name: String, val folder: String, val size: Long = 0, val dur: Long = 0,
                 val date: Long = 0, val w: Int = 0, val h: Int = 0, val mime: String = "", val path: String = "", val special: Boolean = false)
object Store { var list: List<Video> = emptyList(); var start = 0; var base: List<Video> = emptyList(); var fav = false; var special = false }
class Row(val title: String, val thumb: Uri?, val badge: String?, val sub: String, val date: Long, val size: Long,
          val dur: Long, val res: Long, val type: String, val path: String, val click: () -> Unit)

class MainActivity : Activity() {
    private val BG1 get() = T.bg1(); private val BG2 get() = T.bg2(); private val CARD get() = T.card()
    private val ACC get() = T.acc(); private val ACC2 get() = T.acc2(); private val MUT get() = T.mut(); private val FG get() = T.fg(); private val CHIP get() = T.chip()
    private var appliedTheme = ""
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(c: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }
    private fun grad(r: Int) = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACC, ACC2)).apply { cornerRadius = dp(r).toFloat() }

    private lateinit var prefs: SharedPreferences
    private lateinit var rv: RecyclerView
    private lateinit var title: TextView
    private lateinit var search: EditText
    private lateinit var chipRow: LinearLayout
    private lateinit var layBtn: IconButton
    private var all = listOf<Video>()
    private var kl = listOf<Video>()   // مقاطع القسم المستقل
    private var rows = listOf<Row>()
    private var openFolder: String? = null
    private var query = ""
    private var layoutMode = "list"; private var display = "folders"; private var sortKey = "date"; private var asc = false
    private var fSize = true; private var fDur = true; private var fPath = false; private var fRes = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        T.load(this); appliedTheme = T.theme
        prefs = getSharedPreferences("ui", MODE_PRIVATE)
        layoutMode = prefs.getString("layout", "list")!!; display = prefs.getString("display", "folders")!!
        sortKey = prefs.getString("sort", "date")!!; asc = prefs.getBoolean("asc", false)
        fSize = prefs.getBoolean("fSize", true); fDur = prefs.getBoolean("fDur", true); fPath = prefs.getBoolean("fPath", false); fRes = prefs.getBoolean("fRes", false)

        val root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(BG1, BG2)); layoutDirection = View.LAYOUT_DIRECTION_RTL; fitsSystemWindows = true }
        T.decorate(this, root)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // الشريط العلوي
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(6)) }
        title = TextView(this).apply { visibility = View.GONE; setPadding(dp(20), dp(4), dp(20), dp(2)); textSize = 22f; setTextColor(ACC); typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        fun icon(id: String, f: () -> Unit) = IconButton(this, id, 42).apply { setOnClickListener { f() } }
        fun put(v: View) = bar.addView(FrameLayout(this).apply { addView(v, FrameLayout.LayoutParams(WC, WC, Gravity.CENTER)) }, LinearLayout.LayoutParams(0, WC, 1f))
        put(icon("plus") { startActivity(Intent(this, KlashManagerActivity::class.java)) })
        put(icon("search") { search.visibility = if (search.visibility == View.VISIBLE) View.GONE else View.VISIBLE })
        layBtn = icon("grid") { layoutMode = when (layoutMode) { "list" -> "grid"; "grid" -> "tiktok"; else -> "list" }; prefs.edit().putString("layout", layoutMode).apply(); applyLayout() }
        put(layBtn)
        put(icon("shuffle") { val l = (if (openFolder != null) all.filter { it.folder == openFolder } else if (display == "special") kl else all).shuffled(); openReels(l, 0) })
        put(icon("user") { startActivity(Intent(this, ProfileActivity::class.java)) })
        put(icon("spark") { T.settings(this) { recreate() } })
        put(icon("tune") { showOptions() })
        col.addView(bar, MP, WC)
        col.addView(title, MP, WC)
        search = EditText(this).apply {
            hint = "ابحث عن فيديو أو مجلد…"; setHintTextColor(MUT); setTextColor(FG); visibility = View.GONE; background = rounded(CARD, 16, if (T.light()) 0x22000000 else 0x33FFFFFF); setPadding(dp(16), dp(10), dp(16), dp(10)); isSingleLine = true
            addTextChangedListener(object : TextWatcher { override fun afterTextChanged(s: Editable?) { query = s.toString(); refresh() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}; override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} })
        }
        col.addView(search, LinearLayout.LayoutParams(MP, WC).apply { setMargins(dp(16), dp(4), dp(16), dp(8)) })
        // شرائح طريقة العرض
        chipRow = LinearLayout(this).apply { setPadding(dp(12), 0, dp(12), dp(6)) }
        col.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chipRow) }, MP, WC)
        rv = RecyclerView(this).apply { clipToPadding = false; setPadding(dp(8), dp(4), dp(8), dp(96)) }
        col.addView(rv, MP, 0).also { (rv.layoutParams as LinearLayout.LayoutParams).weight = 1f }
        root.addView(col, MP, MP)
        // زر التشغيل العائم
        val fab = IconView(this, "play").apply { forceFlat = true; c1 = Color.WHITE; setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ACC, ACC2)).apply { shape = GradientDrawable.OVAL }
            elevation = dp(if (T.clay()) 16 else 8).toFloat(); setOnClickListener {
                val last = getSharedPreferences("last", MODE_PRIVATE).getString("uri", null)
                val a = ordered(all); val k = ordered(kl)
                val ia = if (last != null) a.indexOfFirst { it.uri.toString() == last } else -1
                val ik = if (last != null) k.indexOfFirst { it.uri.toString() == last } else -1
                if (ia >= 0) openReels(a, ia) else if (ik >= 0) openReels(k, ik) else openReels(ordered(if (openFolder != null) all.filter { it.folder == openFolder } else if (display == "special") kl else all), 0) } }
        root.addView(fab, FrameLayout.LayoutParams(dp(66), dp(66), Gravity.BOTTOM or Gravity.RIGHT).apply { setMargins(dp(20), 0, dp(20), dp(28)) })
        val foot = TextView(this).apply { text = "© ميمون الجرادي"; setTextColor(MUT); textSize = 11f; setPadding(dp(20), dp(10), dp(20), dp(10)); setOnClickListener { startActivity(Intent(this@MainActivity, ProfileActivity::class.java)) } }
        root.addView(foot, FrameLayout.LayoutParams(WC, WC, Gravity.BOTTOM or Gravity.LEFT))
        setContentView(root)
        applyLayout(); paintChips(); refresh(); loadKlash()
        root.post { Guide.showMain(this) }
        val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) load() else requestPermissions(arrayOf(perm), 1)
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        if (r.isNotEmpty() && r[0] == PackageManager.PERMISSION_GRANTED) load()
        else Toast.makeText(this, "الصلاحية مطلوبة لعرض الفيديوهات", Toast.LENGTH_LONG).show()
    }

    /** يحمّل مقاطع assets/KLASH في خيط خلفي (لا تحتاج صلاحية) */
    private fun loadKlash() {
        Thread {
            val k = try { Klash.load(applicationContext) } catch (e: Throwable) { emptyList() }
            runOnUiThread { if (isFinishing) return@runOnUiThread; kl = k; if (k.isEmpty() && display == "special") display = "folders"; paintChips(); refresh() }
        }.start()
    }

    private fun load() {
        val out = mutableListOf<Video>(); val M = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.BUCKET_DISPLAY_NAME, MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.WIDTH, MediaStore.Video.Media.HEIGHT, MediaStore.Video.Media.MIME_TYPE, MediaStore.Video.Media.DATA)
        contentResolver.query(M, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) out.add(Video(Uri.withAppendedPath(M, c.getLong(0).toString()), c.getString(1) ?: "فيديو", c.getString(2) ?: "غير معروف",
                c.getLong(3), c.getLong(4), c.getLong(5), c.getInt(6), c.getInt(7), c.getString(8) ?: "", c.getString(9) ?: ""))
        }
        all = out; refresh()
    }

    private fun fmtSize(b: Long) = when { b >= 1L shl 30 -> "%.1f غيغابايت".format(b / 1073741824.0); b >= 1L shl 20 -> "${b shr 20} ميغابايت"; else -> "${b shr 10} كيلوبايت" }
    private fun fmtDur(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
    private fun sub(size: Long, dur: Long, path: String, w: Int, h: Int): String {
        val p = mutableListOf<String>()
        if (fSize) p.add(fmtSize(size)); if (fDur && dur > 0) p.add(fmtDur(dur)); if (fRes && w > 0) p.add("${w}×${h}")
        if (fPath && path.isNotEmpty()) p.add(path.substringBeforeLast('/')); return p.joinToString(" • ")
    }

    private fun sorted(l: List<Row>): List<Row> {
        val c: Comparator<Row> = when (sortKey) {
            "title" -> compareBy<Row> { it.title.lowercase() }; "size" -> compareBy<Row> { it.size }; "dur" -> compareBy<Row> { it.dur }
            "res" -> compareBy<Row> { it.res }; "type" -> compareBy<Row> { it.type }; "path" -> compareBy<Row> { it.path }; else -> compareBy<Row> { it.date } }
        return l.sortedWith(if (asc) c else c.reversed())
    }

    /** نفس ترتيب القائمة الظاهرة، حتى يكون السحب للأعلى = الفيديو الذي تحته في القائمة */
    private fun ordered(l: List<Video>): List<Video> =
        sorted(l.map { v -> Row(v.name, v.uri, null, "", v.date, v.size, v.dur, v.w.toLong() * v.h, v.mime, v.path) {} })
            .let { rs -> val m = l.associateBy { it.uri }; rs.mapNotNull { m[it.thumb] } }

    private fun refresh() {
        val q = query.trim().lowercase()
        if (display == "special") {
            // قسم المقاطع الخاصة: مجلدات (المرفوعة) + ملفات الجذر
            val v0 = if (openFolder != null) kl.filter { it.folder == openFolder } else if (q.isNotEmpty()) kl else kl.filter { it.folder.isEmpty() }
            val vs0 = ordered(v0.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.folder.lowercase().contains(q) })
            val fr = vs0.map { v -> Row(v.name, v.uri, null, sub(v.size, v.dur, v.path, v.w, v.h), v.date, v.size, v.dur, v.w.toLong() * v.h, v.mime, v.path) { openReels(vs0, vs0.indexOf(v)) } }
            val dr = if (openFolder == null && q.isEmpty()) kl.filter { it.folder.isNotEmpty() }.groupBy { it.folder }.map { (n, vs) -> Row(n, vs.first().uri, "${vs.size} فيديو", sub(vs.sumOf { it.size }, vs.sumOf { it.dur }, "", 0, 0),
                vs.maxOf { it.date }, vs.sumOf { it.size }, vs.sumOf { it.dur }, vs.maxOf { it.w.toLong() * it.h }, "", "") { openFolder = n; paintChips(); refresh() } } else emptyList()
            rows = sorted(dr) + sorted(fr)
            title.text = openFolder ?: ""; title.visibility = if (openFolder != null) View.VISIBLE else View.GONE
            rv.adapter?.notifyDataSetChanged(); return
        }
        val liked = getSharedPreferences("likes", MODE_PRIVATE).getStringSet("set", emptySet())!!
        val base = if (openFolder != null) all.filter { it.folder == openFolder } else if (display == "special") kl else if (display == "fav") (all + kl).filter { liked.contains(it.uri.toString()) } else all
        val vids = ordered(base.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.folder.lowercase().contains(q) })
        val mode = if (openFolder != null || display == "fav" || display == "special") "files" else display
        val fileRows = vids.map { v -> Row(v.name, v.uri, null, sub(v.size, v.dur, v.path, v.w, v.h), v.date, v.size, v.dur, v.w.toLong() * v.h, v.mime, v.path) { openReels(vids, vids.indexOf(v)) } }
        val folderRows = vids.groupBy { it.folder }.map { (n, vs) -> Row(n, vs.first().uri, "${vs.size} فيديو", sub(vs.sumOf { it.size }, vs.sumOf { it.dur }, vs.first().path, 0, 0),
            vs.maxOf { it.date }, vs.sumOf { it.size }, vs.sumOf { it.dur }, vs.maxOf { it.w.toLong() * it.h }, "", vs.first().path) { openFolder = n; paintChips(); refresh() } }
        rows = when (mode) { "files" -> sorted(fileRows); "all" -> sorted(folderRows) + sorted(fileRows); else -> sorted(folderRows) }
        title.text = openFolder ?: ""; title.visibility = if (openFolder != null) View.VISIBLE else View.GONE
        rv.adapter?.notifyDataSetChanged()
    }

    private fun paintChips() {
        chipRow.removeAllViews()
        fun add(v: View) = chipRow.addView(v, LinearLayout.LayoutParams(WC, WC).apply { setMargins(dp(4), 0, dp(4), 0) })
        if (openFolder != null) { add(Ui.chip(this, "رجوع", false, "back") { openFolder = null; paintChips(); refresh() }); return }
        if (display == "special") add(Ui.chip(this, "رفع فيديوهات", false, "plus") { startActivity(Intent(this, KlashManagerActivity::class.java)) })
        val chips = mutableListOf(Triple("fav", "المفضلة", "heart"), Triple("folders", "المجلدات", "folder"), Triple("files", "الملفات", "film"), Triple("all", "الكل", "layers"))
        if (kl.isNotEmpty()) chips.add(0, Triple("special", Klash.LABEL, "spark"))
        chips.forEach { (k, l, ic) ->
            add(Ui.chip(this, l, display == k, ic) { display = k; prefs.edit().putString("display", k).apply(); paintChips(); refresh() }) }
    }

    private fun applyLayout() {
        val mode = if (layoutMode == "grid" || layoutMode == "tiktok") layoutMode else "list"
        rv.layoutManager = GridLayoutManager(this, when (mode) { "tiktok" -> 3; "grid" -> 2; else -> 1 })
        rv.adapter = Ad(mode); layBtn.icon.id = when (mode) { "list" -> "grid"; "grid" -> "film"; else -> "list" }; layBtn.icon.invalidate()
    }

    inner class VH(v: View, val img: ImageView, val t: TextView, val s: TextView, val bd: TextView) : RecyclerView.ViewHolder(v)
    inner class Ad(val mode: String) : RecyclerView.Adapter<VH>() {
        private val grid = mode != "list"
        private val tk = mode == "tiktok"
        override fun getItemCount() = rows.size
        override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH {
            if (tk) {
                // بلاطات عمودية على نمط شبكة تيك توك: صورة كاملة + مدة/عنوان فوق تدرّج أسود
                val tile = FrameLayout(this@MainActivity).apply { layoutParams = RecyclerView.LayoutParams(MP, dp(190)).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) }; background = rounded(CHIP, 4); clipToOutline = true }
                val img = ImageView(this@MainActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                val scrim = View(this@MainActivity).apply { background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xCC000000.toInt(), 0x00000000)) }
                val bd = TextView(this@MainActivity).apply { textSize = 10.5f; setTextColor(0xFFFFFFFF.toInt()); setPadding(dp(6), dp(2), dp(6), dp(2)); background = rounded(0xAA000000.toInt(), 8) }
                val t = TextView(this@MainActivity).apply { setTextColor(0xFFFFFFFF.toInt()); textSize = 11.5f; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; typeface = android.graphics.Typeface.DEFAULT_BOLD }
                val s = TextView(this@MainActivity).apply { setTextColor(0xCCFFFFFF.toInt()); textSize = 10f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                val box = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(6), 0, dp(6), dp(6)); addView(t); addView(s) }
                tile.addView(img, MP, MP)
                tile.addView(scrim, FrameLayout.LayoutParams(MP, dp(90), Gravity.BOTTOM))
                tile.addView(box, FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM))
                tile.addView(bd, FrameLayout.LayoutParams(WC, WC, Gravity.TOP or Gravity.START).apply { setMargins(dp(5), dp(5), dp(5), dp(5)) })
                return VH(tile, img, t, s, bd)
            }
            val e = T.inset(this@MainActivity, T.CARD)
            val card = LinearLayout(this@MainActivity).apply { orientation = if (grid) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; gravity = if (grid) Gravity.START else Gravity.CENTER_VERTICAL
                setPadding(dp(10) + e, dp(10) + e, dp(10) + e, dp(10) + e); background = T.surface(this@MainActivity, T.CARD, 20)
                layoutParams = RecyclerView.LayoutParams(MP, WC).apply { val m = if (e > 0) 0 else dp(6); setMargins(m, m, m, m) } }
            val fl = FrameLayout(this@MainActivity)
            val img = ImageView(this@MainActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(CHIP, 14); clipToOutline = true }
            val bd = TextView(this@MainActivity).apply { textSize = 11f; setTextColor(0xFFFFFFFF.toInt()); setPadding(dp(8), dp(2), dp(8), dp(2)); background = rounded(0xAA000000.toInt(), 10) }
            fl.addView(img, MP, MP); fl.addView(bd, FrameLayout.LayoutParams(WC, WC, Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
            card.addView(fl, if (grid) LinearLayout.LayoutParams(MP, dp(110)) else LinearLayout.LayoutParams(dp(100), dp(70)))
            val tx = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(if (grid) 0 else dp(12), if (grid) dp(8) else 0, 0, 0) }
            val t = TextView(this@MainActivity).apply { setTextColor(FG); textSize = 15f; maxLines = if (grid) 2 else 1; ellipsize = TextUtils.TruncateAt.END; typeface = android.graphics.Typeface.DEFAULT_BOLD }
            val s = TextView(this@MainActivity).apply { setTextColor(MUT); textSize = 12f; maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
            tx.addView(t); tx.addView(s); card.addView(tx, if (grid) LinearLayout.LayoutParams(MP, WC) else LinearLayout.LayoutParams(0, WC, 1f))
            return VH(card, img, t, s, bd)
        }
        override fun onBindViewHolder(h: VH, i: Int) {
            val r = rows[i]; h.t.text = r.title; h.s.text = r.sub; h.s.visibility = if (r.sub.isEmpty()) View.GONE else View.VISIBLE
            h.bd.text = r.badge ?: ""; h.bd.visibility = if (r.badge == null) View.GONE else View.VISIBLE
            Glide.with(this@MainActivity).load(r.thumb).centerCrop().override(if (tk) 360 else 480, if (tk) 640 else 360).into(h.img); h.itemView.setOnClickListener { r.click() }
            val deep = !tk && (T.theme == "d3" || T.theme == "deep" || T.theme == "w3d")
            h.itemView.elevation = if (deep && !T.clay()) dp(12).toFloat() else 0f
            if (deep) {
                h.itemView.cameraDistance = dp(9000).toFloat()
                h.itemView.setOnTouchListener { v, e ->
                    when (e.action) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { v.rotationY = (e.x / v.width - .5f) * -18f; v.rotationX = (e.y / v.height - .5f) * 18f; v.scaleX = .97f; v.scaleY = .97f }
                        MotionEvent.ACTION_UP -> { v.performClick(); v.animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f).setDuration(250).start() }
                        MotionEvent.ACTION_CANCEL -> v.animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f).setDuration(250).start()
                    }; true }
            } else { h.itemView.setOnTouchListener(null); h.itemView.rotationX = 0f; h.itemView.rotationY = 0f; h.itemView.scaleX = 1f; h.itemView.scaleY = 1f }
        }
    }

    private fun showOptions() {
        var l = layoutMode; var d = display; var s = sortKey; var a = asc; var fs = fSize; var fd = fDur; var fp = fPath; var fr = fRes
        SheetDialog(this, "طريقة العرض", { sd ->
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }
            val again = { sd.rebuild() }
            box.addView(Ui.head(this, "التصميم")); box.addView(Ui.chips(this, listOf("tiktok" to "تيك توك", "grid" to "شبكة", "list" to "قائمة"), { l }, { l = it }, again), MP, WC)
            box.addView(Ui.head(this, "طريقة العرض")); box.addView(Ui.chips(this, (if (kl.isNotEmpty()) listOf("special" to Klash.LABEL) else emptyList()) + listOf("fav" to "المفضلة", "all" to "كافة المجلدات", "files" to "ملفات", "folders" to "مجلدات"), { d }, { d = it }, again), MP, WC)
            box.addView(Ui.head(this, "فرز"))
            box.addView(Ui.chips(this, listOf("dur" to "المدة", "date" to "التاريخ", "title" to "العنوان", "size" to "الحجم", "res" to "الدقة", "type" to "النوع", "path" to "المسار"), { s }, { s = it }, again), MP, WC)
            box.addView(Ui.chips(this, listOf("asc" to "الأقدم أولاً", "desc" to "الأجدد أولاً"), { if (a) "asc" else "desc" }, { a = it == "asc" }, again), LinearLayout.LayoutParams(MP, WC).apply { topMargin = dp(6) })
            box.addView(Ui.head(this, "الحقول"))
            box.addView(Ui.toggleRow(this, "الحجم", fs) { fs = it; sd.rebuild() }); box.addView(Ui.toggleRow(this, "المدة", fd) { fd = it; sd.rebuild() })
            box.addView(Ui.toggleRow(this, "الدقة", fr) { fr = it; sd.rebuild() }); box.addView(Ui.toggleRow(this, "المسار", fp) { fp = it; sd.rebuild() })
            box
        }, {
            if (d != display) openFolder = null
            layoutMode = l; display = d; sortKey = s; asc = a; fSize = fs; fDur = fd; fPath = fp; fRes = fr
            prefs.edit().putString("layout", l).putString("display", d).putString("sort", s).putBoolean("asc", a).putBoolean("fSize", fs).putBoolean("fDur", fd).putBoolean("fPath", fp).putBoolean("fRes", fr).apply()
            applyLayout(); paintChips(); refresh()
        }, {}).show()
    }

    private fun openReels(list: List<Video>, start: Int) {
        if (list.isEmpty()) { Toast.makeText(this, "لا توجد فيديوهات", Toast.LENGTH_SHORT).show(); return }
        Store.list = list; Store.base = list; Store.fav = false; Store.special = list.isNotEmpty() && list.all { it.special }; Store.start = start.coerceAtLeast(0)
        startActivity(Intent(this, ReelsActivity::class.java))
    }

    private var resumedOnce = false
    override fun onResume() { super.onResume(); if (resumedOnce) loadKlash(); resumedOnce = true; if (appliedTheme.isNotEmpty() && appliedTheme != T.theme) recreate() else if (display == "fav") refresh() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (openFolder != null) { openFolder = null; paintChips(); refresh() } else super.onBackPressed() }
}
