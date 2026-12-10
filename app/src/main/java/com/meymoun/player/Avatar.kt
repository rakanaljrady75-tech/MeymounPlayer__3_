package com.meymoun.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/** صورة الزر الجانبي (صورة الحساب) المقصوصة من المعرض */
object Avatar {
    private var cache: Bitmap? = null
    private var stamp = -1L
    fun file(c: Context) = File(c.filesDir, "avatar.png")
    fun exists(c: Context) = file(c).exists()
    fun load(c: Context): Bitmap? {
        val f = file(c)
        if (!f.exists()) { cache = null; stamp = -1L; return null }
        if (cache == null || stamp != f.lastModified()) { cache = try { BitmapFactory.decodeFile(f.path) } catch (e: Throwable) { null }; stamp = f.lastModified() }
        return cache
    }
    fun clear(c: Context) { file(c).delete(); cache = null; stamp = -1L }
}
