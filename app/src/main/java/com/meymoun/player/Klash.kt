package com.meymoun.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File

/**
 * قسم "ريلزاتي": مقاطع مدمجة في assets/KLASH (تُنسخ للتخزين الداخلي لأن المشغّل يحتاج ملفات حقيقية)
 * + مقاطع رفعها المستخدم من داخل التطبيق (filesDir/k/u، بمجلدات). لا يظهر أي مسار أو ذكر لـ assets.
 */
object Klash {
    const val LABEL = "ريلزاتي"   // غيّر اسم القسم من هنا
    val exts = setOf("mp4", "mkv", "webm", "3gp", "mov", "m4v", "avi", "ts")
    fun uploadsDir(c: Context) = File(c.filesDir, "k/u").also { it.mkdirs() }

    private fun walk(c: Context, p: String, acc: MutableList<String>) {
        val l = try { c.assets.list(p) } catch (e: Exception) { null } ?: return
        if (l.isEmpty()) acc.add(p) else l.sorted().forEach { walk(c, "$p/$it", acc) }
    }

    private fun meta(f: File): Triple<Long, Int, Int> {
        var dur = 0L; var w = 0; var h = 0
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(f.path)
            dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (e: Exception) {} finally { try { r.release() } catch (e: Exception) {} }
        return Triple(dur, w, h)
    }

    /** استدعِها من خيط خلفي */
    @Synchronized
    fun load(c: Context): List<Video> {
        val dir = File(c.filesDir, "k"); dir.mkdirs()
        val paths = ArrayList<String>(); walk(c, "KLASH", paths)
        val vids = paths.filter { exts.contains(it.substringAfterLast('.', "").lowercase()) }
        val stamp = try { c.packageManager.getPackageInfo(c.packageName, 0).lastUpdateTime } catch (e: Exception) { 0L }
        val sp = c.getSharedPreferences("klash", Context.MODE_PRIVATE)
        val fresh = sp.getLong("stamp", -1L) != stamp   // تحديث/تثبيت جديد = إعادة النسخ
        val keep = HashSet<String>(); val out = ArrayList<Video>()
        for (p in vids) {
            val rel = p.removePrefix("KLASH/")
            val f = File(dir, rel.replace('/', '_')); keep.add(f.name)
            if (fresh || !f.exists() || f.length() == 0L) {
                try { c.assets.open(p).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Exception) { f.delete(); continue }
            }
            val (dur, w, h) = meta(f)
            val top0 = if (rel.contains('/')) rel.substringBefore('/') else ""
            out.add(Video(Uri.fromFile(f), rel.substringAfterLast('/'), top0, f.length(), dur, f.lastModified() / 1000, w, h, "video/*", "", true))
        }
        dir.listFiles()?.forEach { if (it.isFile && !keep.contains(it.name)) it.delete() }   // حذف ما أُزيل من assets
        sp.edit().putLong("stamp", stamp).apply()
        // المرفوعات (مع المجلدات): folder = أول مجلد في المسار، وفارغ إن كان الملف في الجذر
        val ud = uploadsDir(c)
        ud.walkTopDown().filter { it.isFile && exts.contains(it.extension.lowercase()) }.sortedBy { it.path }.forEach { f ->
            val rel = f.relativeTo(ud).path.replace(File.separatorChar, '/')
            // صار مدمجاً في التطبيق بعد «تثبيت»: لا نعرضه مرتين
            if ("KLASH/$rel" in vids && File(dir, rel.replace('/', '_')).length() == f.length()) return@forEach
            val top = if (rel.contains('/')) rel.substringBefore('/') else ""
            val (dur, w, h) = meta(f)
            out.add(Video(Uri.fromFile(f), f.name, top, f.length(), dur, f.lastModified() / 1000, w, h, "video/*", "", true))
        }
        return out
    }
}
