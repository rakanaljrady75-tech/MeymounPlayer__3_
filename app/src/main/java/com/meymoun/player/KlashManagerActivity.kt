package com.meymoun.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** إدارة قسم "ريلزاتي": رفع فيديوهات أو مجلدات، إنشاء مجلدات، حذف، وتصدير الكل لوضعه في assets/KLASH */
class KlashManagerActivity : Activity() {
    private lateinit var base: File
    private lateinit var cur: File
    private lateinit var list: LinearLayout
    private lateinit var pathTv: TextView
    private var busy: android.app.Dialog? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun isVid(f: File) = f.isDirectory || Klash.exts.contains(f.extension.lowercase())
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        T.load(this)
        base = Klash.uploadsDir(this); cur = base
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; fitsSystemWindows = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(T.bg1(), T.bg2())) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(8), dp(16), dp(4)) }
        head.addView(IconButton(this, "back", 42).apply { rotation = 180f; setOnClickListener { onBackPressed() } })
        head.addView(TextView(this).apply { text = "رفع الفيديوهات - ${Klash.LABEL}"; textSize = 20f; setTextColor(T.acc()); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(8), 0, 0, 0) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(head, MATCH_PARENT, WRAP_CONTENT)
        pathTv = TextView(this).apply { textSize = 12.5f; setTextColor(T.mut()); setPadding(dp(18), 0, dp(18), dp(6)) }
        root.addView(pathTv, MATCH_PARENT, WRAP_CONTENT)
        val row = LinearLayout(this).apply { setPadding(dp(12), 0, dp(12), dp(6)) }
        fun btn(label: String, f: () -> Unit) = row.addView(TextView(this).apply {
            text = label; setTextColor(Color.WHITE); textSize = 13.5f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(T.acc(), T.acc2())).apply { cornerRadius = dp(14).toFloat() }
            setOnClickListener { f() } }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(4), 0, dp(4), 0) })
        btn("رفع فيديوهات") { pickVideos() }; btn("رفع مجلد") { pickFolder() }; btn("مجلد جديد") { newFolder() }; btn("تثبيت") { installApp() }; btn("تصدير") { export() }
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }, MATCH_PARENT, WRAP_CONTENT)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), dp(24)) }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
        refresh()
        // فقاعة التنبيه عند فتح القسم
        Bubble.show(this, "قبل أن ترفع", "الفيديوهات التي ترفعها هنا تُحفظ داخل التطبيق وتظهر في قسم «${Klash.LABEL}».\n\n" +
            "هي محفوظة على جهازك. ولتصير جزءاً من التطبيق نفسه اضغط «تثبيت».",
            ok = "فهمت", cancelable = false)
    }

    private fun refresh() {
        list.removeAllViews()
        pathTv.text = if (cur == base) "الجذر" else "الجذر / " + cur.relativeTo(base).path.replace(File.separatorChar, '/').replace("/", " / ")
        val items = (cur.listFiles() ?: emptyArray()).filter { isVid(it) }.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        if (items.isEmpty()) list.addView(TextView(this).apply { text = "لا يوجد شيء هنا. ارفع فيديوهات أو أنشئ مجلداً."; setTextColor(T.mut()); textSize = 14f; gravity = Gravity.CENTER; setPadding(0, dp(40), 0, 0) })
        items.forEach { f ->
            val card = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(12), dp(10), dp(12))
                background = GradientDrawable().apply { setColor(T.card()); cornerRadius = dp(16).toFloat() } }
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            tx.addView(TextView(this).apply { text = (if (f.isDirectory) "📁  " else "") + f.name; setTextColor(T.fg()); textSize = 15f; maxLines = 2; typeface = android.graphics.Typeface.DEFAULT_BOLD })
            val sub = if (f.isDirectory) "${f.walkTopDown().count { it.isFile && isVid(it) }} فيديو" else "%.1f ميغابايت".format(f.length() / 1048576.0)
            tx.addView(TextView(this).apply { text = sub; setTextColor(T.mut()); textSize = 12f })
            card.addView(tx, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            card.addView(TextView(this).apply { text = "حذف"; setTextColor(0xFFFF5470.toInt()); textSize = 14f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(14), dp(8), dp(14), dp(8)); setOnClickListener { confirmDelete(f) } })
            card.setOnClickListener { if (f.isDirectory) { cur = f; refresh() } else play(f) }
            list.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        }
    }

    private fun confirmDelete(f: File) {
        Bubble.show(this, "حذف", "هل تريد حذف «${f.name}»" + (if (f.isDirectory) " مع كل ما بداخله؟" else "؟"), ok = "حذف", cancel = "إلغاء", icon = "close") {
            f.deleteRecursively(); refresh(); toast("تم الحذف") }
    }

    private fun safe(n: String): String { val s = n.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim(); return if (s.isEmpty() || s == "." || s == "..") "مجلد" else s }
    private fun unique(dir: File, name: String): File {
        var f = File(dir, name); var i = 1
        val b = name.substringBeforeLast('.', name); val e = name.substringAfterLast('.', "")
        while (f.exists()) { f = File(dir, if (e.isEmpty() || b == name) "$name ($i)" else "$b ($i).$e"); i++ }
        return f
    }

    private fun newFolder() {
        val et = EditText(this).apply { hint = "اسم المجلد"; isSingleLine = true; setTextColor(T.fg()); setHintTextColor(T.mut()); textSize = 16f; setPadding(dp(18), dp(12), dp(18), dp(12))
            background = GradientDrawable().apply { setColor(T.chip()); cornerRadius = dp(16).toFloat() } }
        Bubble.show(this, "مجلد جديد", "", ok = "إنشاء", cancel = "إلغاء", icon = "folder", extra = et) { File(cur, safe(et.text.toString())).mkdirs(); refresh() }
    }

    private fun pickVideos() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "video/*"; putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true) }, 11)
    }
    private fun pickFolder() { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 12) }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 13) { if (android.os.Build.VERSION.SDK_INT >= 26 && packageManager.canRequestPackageInstalls()) install(); return }
        if (res != RESULT_OK || data == null) return
        val target = cur
        if (req == 11) {
            val uris = ArrayList<Uri>()
            data.clipData?.let { cd -> for (i in 0 until cd.itemCount) uris.add(cd.getItemAt(i).uri) }
            if (uris.isEmpty()) data.data?.let { uris.add(it) }
            work("جاري رفع ${uris.size} فيديو…", { var n = 0; uris.forEach { u -> if (copyUri(u, target, null)) n++ }; n }) { n -> toast("تم رفع $n فيديو") }
        } else if (req == 12) {
            val t = data.data ?: return
            work("جاري رفع المجلد…", {
                val d = DocumentFile.fromTreeUri(this, t)
                if (d == null) 0 else copyTree(d, unique(target, safe(d.name ?: "مجلد")))
            }) { n -> toast("تم رفع $n فيديو") }
        }
    }

    private fun copyUri(u: Uri, dir: File, name: String?): Boolean {
        var n = name
        if (n == null) try { contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) n = c.getString(0) } } catch (e: Exception) {}
        var nm = safe(n ?: "video.mp4")
        if (!Klash.exts.contains(nm.substringAfterLast('.', "").lowercase())) nm += ".mp4"
        val f = unique(dir, nm)
        return try { dir.mkdirs(); contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } } != null } catch (e: Exception) { f.delete(); false }
    }
    private fun copyTree(d: DocumentFile, out: File): Int {
        out.mkdirs(); var n = 0
        for (c in d.listFiles()) {
            val nm = c.name ?: continue
            if (c.isDirectory) n += copyTree(c, unique(out, safe(nm)))
            else if ((c.type ?: "").startsWith("video/") || Klash.exts.contains(nm.substringAfterLast('.', "").lowercase())) { if (copyUri(c.uri, out, nm)) n++ }
        }
        return n
    }

    private fun installApp() {
        if (base.walkTopDown().none { it.isFile && isVid(it) }) { toast("ارفع فيديوهات أولاً"); return }
        Bubble.show(this, "تثبيت", "سيُبنى التطبيق من جديد وبداخله الفيديوهات المرفوعة، ثم تظهر نافذة التثبيت. قد يستغرق وقتاً حسب حجم الفيديوهات.",
            ok = "ابدأ", cancel = "إلغاء", icon = "spark") {
            val apk = builtApk()
            work("جاري تجهيز التثبيت…", { ApkPack.build(this, apk) }) { n -> if (n > 0 && apk.exists()) install() else toast("تعذّر بناء التطبيق") }
        }
    }
    private fun builtApk() = File(File(cacheDir, "export"), "KlashPlayer.apk")
    /** يفتح نافذة التثبيت، ويطلب أولاً إذن "تثبيت التطبيقات" إن لم يكن ممنوحاً */
    private fun install() {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            toast("فعّل «السماح من هذا المصدر» ثم ارجع")
            startActivityForResult(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")), 13)
            return
        }
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(FileProvider.getUriForFile(this@KlashManagerActivity, "$packageName.fp", builtApk()), "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
    }

    /** تشغيل فيديوهات المجلد الحالي: السحب للأعلى = التالي، للأسفل = السابق */
    private fun play(f: File) {
        val files = (cur.listFiles() ?: emptyArray()).filter { it.isFile && isVid(it) }.sortedBy { it.name.lowercase() }
        val folder = if (cur == base) "" else cur.relativeTo(base).path.substringBefore(File.separatorChar)
        Store.list = files.map { Video(Uri.fromFile(it), it.name, folder, it.length(), date = it.lastModified() / 1000, mime = "video/*", special = true) }
        Store.base = Store.list; Store.fav = false; Store.special = true; Store.start = files.indexOf(f).coerceAtLeast(0)
        startActivity(Intent(this, ReelsActivity::class.java))
    }

    private fun export() {
        if (base.walkTopDown().none { it.isFile && isVid(it) }) { toast("لا توجد فيديوهات مرفوعة لتصديرها"); return }
        var zip: File? = null
        work("جاري تجهيز الملف…", {
            val dir = File(cacheDir, "export").also { it.mkdirs() }; val z = File(dir, "KLASH.zip"); z.delete()
            var n = 0
            ZipOutputStream(z.outputStream().buffered()).use { zo ->
                zo.setLevel(Deflater.NO_COMPRESSION)
                base.walkTopDown().filter { it.isFile && isVid(it) }.forEach { f ->
                    zo.putNextEntry(ZipEntry(f.relativeTo(base).path.replace(File.separatorChar, '/')))
                    f.inputStream().use { it.copyTo(zo) }; zo.closeEntry(); n++
                }
            }
            zip = z; n
        }) { n ->
            val z = zip
            if (n > 0 && z != null) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this, "$packageName.fp", z)); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "تصدير KLASH.zip"))
            else toast("تعذّر التصدير")
        }
    }

    /** ينفّذ مهمة ثقيلة في خيط خلفي مع نافذة انتظار */
    private fun work(msg: String, task: () -> Int, done: (Int) -> Unit) {
        busy = Bubble.loading(this, msg)
        Thread {
            var err = ""
            val n = try { task() } catch (e: Throwable) { err = e.toString(); -1 }
            runOnUiThread { busy?.dismiss(); busy = null; if (!isFinishing) { refresh(); if (n < 0) toast("حدث خطأ أثناء العملية: $err") else done(n) } }
        }.start()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (cur != base) { cur = cur.parentFile ?: base; refresh() } else super.onBackPressed() }
    override fun onDestroy() { super.onDestroy(); busy?.dismiss() }
}
