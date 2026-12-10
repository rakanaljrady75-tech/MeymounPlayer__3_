package com.meymoun.player

import android.content.Context
import com.android.apksig.ApkSigner
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.security.KeyFactory
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * يبني نسخة جديدة من التطبيق نفسه فيها المقاطع المرفوعة داخل assets/KLASH، ويوقّعها بمفتاح مدمج (assets/sign).
 * هكذا تصير المقاطع "جزءاً من التطبيق" عند مشاركة هذه النسخة. استدعِه من خيط خلفي.
 * ملاحظة: المفتاح مختلف عن مفتاح البناء الأصلي، فلا تُثبَّت النسخة فوق الأصلية على نفس الجهاز.
 */
object ApkPack {
    private class Counting(o: OutputStream) : FilterOutputStream(o) {
        var n = 0L
        override fun write(b: Int) { out.write(b); n++ }
        override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); n += len }
    }

    /** يعيد عدد المقاطع المضافة */
    fun build(c: Context, outApk: File): Int {
        val ud = Klash.uploadsDir(c)
        val files = ud.walkTopDown().filter { it.isFile && Klash.exts.contains(it.extension.lowercase()) }.sortedBy { it.path }.toList()
        if (files.isEmpty()) return 0
        outApk.parentFile?.mkdirs(); outApk.delete()
        val unsigned = File(outApk.parentFile, "unsigned.apk"); unsigned.delete()
        try {
            ZipFile(c.applicationInfo.sourceDir).use { src ->
                val cnt = Counting(BufferedOutputStream(FileOutputStream(unsigned), 1 shl 16))
                val zo = ZipOutputStream(cnt)
                val taken = HashMap<String, Long>()
                val en = src.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    val nm = e.name
                    if (e.isDirectory) continue
                    // نحذف توقيع النسخة الأصلية (سنوقّع من جديد)
                    if (nm == "META-INF/MANIFEST.MF" || (nm.startsWith("META-INF/") && (nm.endsWith(".SF") || nm.endsWith(".RSA") || nm.endsWith(".DSA") || nm.endsWith(".EC")))) continue
                    taken[nm] = e.size
                    if (e.method == ZipEntry.STORED) {
                        // ملفات غير مضغوطة (مثل resources.arsc) يجب أن تبقى محاذاة لـ 4 بايت (أو 4096 للمكتبات)
                        val ne = ZipEntry(nm); ne.method = ZipEntry.STORED; ne.size = e.size; ne.compressedSize = e.size; ne.crc = e.crc
                        val al = if (nm.endsWith(".so")) 4096L else 4L
                        val pad = ((al - (cnt.n + 30 + nm.toByteArray(Charsets.UTF_8).size) % al) % al).toInt()
                        if (pad > 0) ne.extra = ByteArray(pad)
                        zo.putNextEntry(ne)
                    } else {
                        zo.setLevel(Deflater.DEFAULT_COMPRESSION)
                        zo.putNextEntry(ZipEntry(nm))
                    }
                    src.getInputStream(e).use { it.copyTo(zo, 1 shl 16) }
                    zo.closeEntry()
                }
                // المقاطع المرفوعة → assets/KLASH/... (بدون ضغط لأنها مضغوطة أصلاً)
                zo.setLevel(Deflater.NO_COMPRESSION)
                for (f in files) {
                    val rel = f.relativeTo(ud).path.replace(File.separatorChar, '/')
                    var nm = "assets/KLASH/$rel"
                    if (taken[nm] == f.length()) continue   // موجود مسبقاً من تثبيت سابق
                    while (taken.containsKey(nm)) nm = nm.substringBeforeLast('/') + "/u_" + nm.substringAfterLast('/')
                    taken[nm] = f.length()
                    zo.putNextEntry(ZipEntry(nm))
                    f.inputStream().use { it.copyTo(zo, 1 shl 16) }
                    zo.closeEntry()
                }
                zo.finish(); zo.close()
            }
            val key = c.assets.open("sign/key.pk8").use { it.readBytes() }
            val pk = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(key))
            val cert = c.assets.open("sign/cert.der").use { CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate }
            val sc = ApkSigner.SignerConfig.Builder("klash", pk, listOf(cert)).build()
            ApkSigner.Builder(listOf(sc)).setInputApk(unsigned).setOutputApk(outApk)
                .setMinSdkVersion(24).setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(false).build().sign()
        } finally { unsigned.delete() }
        return files.size
    }
}
