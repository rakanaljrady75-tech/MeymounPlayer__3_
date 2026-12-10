package com.meymoun.player

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide

class ReelHolder(val root: FrameLayout, val pv: PlayerView, val poster: ImageView, val fx: FxView, val heart: IconButton, val count: TextView,
                 val share: IconButton, val mute: IconButton, val gear: IconButton, val name: TextView,
                 val info: IconButton, val chrome: List<View>) : RecyclerView.ViewHolder(root) {
    // عناصر واجهة تيك توك
    lateinit var avatar: FrameLayout; lateinit var face: TextView; lateinit var plus: TextView
    lateinit var disc: FrameLayout; lateinit var discLabel: TextView; lateinit var discAnim: ObjectAnimator; var discOn = false
    lateinit var user: TextView; lateinit var music: TextView; lateinit var copy: TextView
    lateinit var lblAlways: List<TextView>; lateinit var lblExtra: List<TextView>
}

class ReelsActivity : Activity() {
    private lateinit var pager: ViewPager2
    private lateinit var player: ExoPlayer
    private lateinit var prefs: SharedPreferences
    private lateinit var posPrefs: SharedPreferences
    private lateinit var progress: ProgressView
    private lateinit var badge: PlayBadge
    private lateinit var timeTv: TextView
    private lateinit var counter: TextView
    private lateinit var bgBtn: IconButton
    private var ctrlRelease: (() -> Unit)? = null
    private var ready = false
    private lateinit var back: IconButton
    private val items = Store.list
    private val likes = mutableSetOf<String>()
    private var bound: ReelHolder? = null
    private var loadedPos = -1
    private var firstFrame = false
    private var userPaused = false
    private var muted = false
    private var fast = false
    private var following = false
    private val allDiscs = ArrayList<ObjectAnimator>()
    private lateinit var tabs: LinearLayout
    private lateinit var tabFav: TextView
    private lateinit var tabAll: TextView
    private lateinit var nav: LinearLayout
    private val loadH = Handler(Looper.getMainLooper())
    private var pendingPos = -1
    private val loadRun = Runnable { applyPage(pendingPos) }
    private val sleeper = Handler(Looper.getMainLooper())
    private val sleepRun = Runnable { player.pause(); userPaused = true; badge.show(true) }
    private var lastSec = -1L; private var lastDur = -1L
    private val ticker = Handler(Looper.getMainLooper())
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    /** واجهة تيك توك: بالإعداد، أو دائماً للقسم المستقل */
    private val tkOn get() = T.ui != "classic" || Store.special
    private val tick = object : Runnable { override fun run() {
        if (player.duration > 0) {
            if (!progress.touching) progress.p = player.currentPosition.toFloat() / player.duration
            val sec = player.currentPosition / 1000; val dur = player.duration
            if (sec != lastSec || dur != lastDur) { lastSec = sec; lastDur = dur; timeTv.text = fmt(player.currentPosition) + "  /  " + fmt(dur) }
        }
        bound?.let { b -> if (b.poster.visibility == View.VISIBLE && player.isPlaying && player.currentPosition > 500) b.poster.visibility = View.GONE; spinDisc(b) }
        ticker.postDelayed(this, 33) } }
    private fun fmt(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

    private val plListener = object : Player.Listener {
        override fun onRenderedFirstFrame() { firstFrame = true; bound?.poster?.visibility = View.GONE }
        // قائمة التشغيل مرتبة بنفس ترتيب الصفحات، فالانتقال التلقائي يكون بنفس اتجاه السحب للأعلى
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return
            val i = player.currentMediaItemIndex
            if (ready && i >= 0 && i < items.size && i != pager.currentItem) pager.setCurrentItem(i, true)
        }
        override fun onPlaybackStateChanged(state: Int) {
            // نهاية آخر فيديو مع التشغيل التلقائي: العودة لأول فيديو
            if (state == Player.STATE_ENDED && T.autoNext && items.size > 1 && ready) pager.setCurrentItem(0, false)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        T.load(this)
        if (items.isEmpty()) { startActivity(Intent(this, MainActivity::class.java)); finish(); return }
        prefs = getSharedPreferences("likes", MODE_PRIVATE)
        likes.addAll(prefs.getStringSet("set", emptySet())!!)
        posPrefs = getSharedPreferences("pos", MODE_PRIVATE)
        player = Pl.get(this)
        Pl.owner = this
        following = getSharedPreferences("ui", MODE_PRIVATE).getBoolean("follow", false)
        player.addListener(plListener)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        // ---- التمرير العمودي: اسحب للأعلى = الفيديو التالي، للأسفل = السابق ----
        pager = ViewPager2(this).apply { orientation = ViewPager2.ORIENTATION_VERTICAL; adapter = Adapter(); offscreenPageLimit = 1 }
        root.addView(pager, MATCH_PARENT, MATCH_PARENT)

        badge = PlayBadge(this)
        root.addView(badge, FrameLayout.LayoutParams(dp(260), dp(300), Gravity.CENTER))

        // ---- الشريط العلوي: تشغيل بالخلفية / عداد / رجوع ----
        bgBtn = IconButton(this, "headphones", 44).apply { setOnClickListener {
            T.bg = !T.bg; T.save(this@ReelsActivity); styleBg()
            if (T.bg) { try { startService(Intent(this@ReelsActivity, PlaybackService::class.java)) } catch (e: Exception) {}; connectController(); askBattery() }
            else { ctrlRelease?.invoke(); ctrlRelease = null; try { stopService(Intent(this@ReelsActivity, PlaybackService::class.java)) } catch (e: Exception) {} }
            Toast.makeText(this@ReelsActivity, if (T.bg) "التشغيل في الخلفية: مفعّل" else "التشغيل في الخلفية: متوقف", Toast.LENGTH_SHORT).show() } }
        root.addView(bgBtn, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.LEFT).apply { topMargin = dp(6); leftMargin = dp(6) })
        styleBg()
        counter = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12.5f; gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(14), 0, dp(14), 0); background = pillBg(0x73000000) }
        root.addView(counter, FrameLayout.LayoutParams(WRAP_CONTENT, dp(38), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(12) })
        back = IconButton(this, "back", 44).apply { setOnClickListener { finish() } }
        root.addView(back, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.RIGHT).apply { topMargin = dp(6); rightMargin = dp(6) })
        // ---- تبويبات تيك توك: المفضلة | لك ----
        tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun tab(txt: String, fav: Boolean) = TextView(this).apply { text = txt; textSize = 16.5f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(12), dp(8), dp(12), dp(8)); setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()); setOnClickListener { switchTab(fav) } }
        tabFav = tab("المفضلة", true); tabAll = tab("لك", false)
        tabs.addView(tabAll); tabs.addView(View(this).apply { setBackgroundColor(0x66FFFFFF) }, LinearLayout.LayoutParams(dp(1), dp(14))); tabs.addView(tabFav)
        root.addView(tabs, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(6) })

        // ---- الزمن + شريط التقدم ----
        timeTv = TextView(this).apply { setTextColor(0xE6FFFFFF.toInt()); textSize = 12f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setShadowLayer(6f, 0f, 2f, 0x99000000.toInt()); text = "0:00  /  0:00" }
        root.addView(timeTv, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.RIGHT).apply { bottomMargin = dp(50); rightMargin = dp(16) })
        progress = ProgressView(this).apply { onSeek = { f -> if (player.duration > 0) player.seekTo((f * player.duration).toLong()) } }
        root.addView(progress, FrameLayout.LayoutParams(MATCH_PARENT, dp(48), Gravity.BOTTOM).apply { bottomMargin = dp(4) })
        // ---- شريط التنقل السفلي بنمط تيك توك (يظهر مع واجهة تيك توك) ----
        fun navItem(icon: String, label: String, on: Boolean, click: () -> Unit): View {
            val colr = if (on) Color.WHITE else 0xFFBBBBBB.toInt()
            return LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setOnClickListener { click() }
                addView(IconView(this@ReelsActivity, icon).apply { forceFlat = true; c1 = colr }, LinearLayout.LayoutParams(dp(25), dp(25)))
                addView(TextView(this@ReelsActivity).apply { text = label; textSize = 10.5f; setTextColor(colr); gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0)
                    if (on) typeface = android.graphics.Typeface.DEFAULT_BOLD }) }
        }
        val plusBtn = FrameLayout(this).apply { setOnClickListener { finish() }
            addView(View(this@ReelsActivity).apply { background = GradientDrawable().apply { setColor(0xFF25F4EE.toInt()); cornerRadius = dp(9).toFloat() }; translationX = -dp(5).toFloat() }, FrameLayout.LayoutParams(dp(40), dp(30), Gravity.CENTER))
            addView(View(this@ReelsActivity).apply { background = GradientDrawable().apply { setColor(0xFFFE2C55.toInt()); cornerRadius = dp(9).toFloat() }; translationX = dp(5).toFloat() }, FrameLayout.LayoutParams(dp(40), dp(30), Gravity.CENTER))
            addView(View(this@ReelsActivity).apply { background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(9).toFloat() } }, FrameLayout.LayoutParams(dp(40), dp(30), Gravity.CENTER))
            addView(IconView(this@ReelsActivity, "plus").apply { forceFlat = true; c1 = Color.BLACK }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)) }
        nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL; setBackgroundColor(Color.BLACK) }
        fun navAdd(v: View) = nav.addView(v, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        navAdd(navItem("home", "الرئيسية", !Store.fav) { if (Store.fav) switchTab(false) else if (pager.currentItem != 0) pager.setCurrentItem(0, true) })
        navAdd(navItem("heart", "المفضلة", Store.fav) { switchTab(true) })
        navAdd(plusBtn)
        navAdd(navItem("gear", "الإعدادات", false) { T.settings(this@ReelsActivity) { restyle() } })
        navAdd(navItem("user", "الملف الشخصي", false) { startActivity(Intent(this@ReelsActivity, ProfileActivity::class.java)) })
        root.addView(nav, FrameLayout.LayoutParams(MATCH_PARENT, dp(56), Gravity.BOTTOM))
        applyTop()
        setContentView(root)

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) { select(position) }
            // أثناء التمرير نوقف حركة شريط التقدم لتبقى الحركة سلسة
            override fun onPageScrollStateChanged(state: Int) { progress.setLive(state == ViewPager2.SCROLL_STATE_IDLE) }
        })
        pager.setCurrentItem(idx(Store.start.coerceIn(0, items.size - 1)), false); ready = true
        // قائمة التشغيل بنفس ترتيب صفحات المشغّل (رقم الفيديو في المشغّل = رقم الصفحة)
        val list = (if (rev) items.reversed() else items).map { v -> MediaItem.Builder().setUri(v.uri).setMediaMetadata(MediaMetadata.Builder().setTitle(v.name).setArtist("ميمون الجرادي").build()).build() }
        val st = Store.start.coerceIn(0, items.size - 1)
        val sp = if (T.remember) posPrefs.getLong(items[st].uri.toString(), 0L) else 0L
        player.setMediaItems(list, idx(st), sp); player.prepare(); player.playWhenReady = true
        syncBg()
        if (T.bg) connectController()
        val ask = getSharedPreferences("ui", MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !ask.getBoolean("askedNotif", false)) {
            ask.edit().putBoolean("askedNotif", true).apply(); requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)
        }
        pager.post { applyPage(pager.currentItem); Guide.showReels(this) }
        applyPlayback()
        ticker.post(tick)
    }

    /** يطابق خدمة الخلفية مع حالة الزر: مفعّل = خدمة + إشعار، متوقف = لا شيء */
    private fun syncBg() {
        if (T.bg) { try { startService(Intent(this, PlaybackService::class.java)) } catch (e: Exception) {}; connectController() }
        else { ctrlRelease?.invoke(); ctrlRelease = null; try { stopService(Intent(this, PlaybackService::class.java)) } catch (e: Exception) {} }
    }
    private fun connectController() {
        if (ctrlRelease != null) return
        try {
            val fut = MediaController.Builder(this, SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))).buildAsync()
            ctrlRelease = { MediaController.releaseFuture(fut) }
        } catch (e: Exception) {}
    }

    /** يطلب استثناء التطبيق من توفير البطارية حتى لا يقتل النظام الصوت في الخلفية */
    private fun askBattery() {
        try {
            val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:$packageName")))
        } catch (e: Exception) {}
    }
    private fun styleBg() { val c = if (T.bg) T.acc() else null; bgBtn.icon.c1 = c; bgBtn.icon.c2 = c; bgBtn.icon.invalidate() }
    private fun pillBg(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = 2000f; setStroke(dp(1), 0x33FFFFFF) }

    private fun applyPlayback() {
        player.repeatMode = if (T.autoNext && items.size > 1) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
        if (!fast) player.setPlaybackSpeed(T.speed)
        sleeper.removeCallbacks(sleepRun); if (T.sleepMin > 0) sleeper.postDelayed(sleepRun, T.sleepMin * 60000L)
    }
    private fun updateCounter() { counter.text = if (fast) "السرعة 2x" else "${if (loadedPos < 0) 0 else idx(loadedPos) + 1} / ${items.size}" }

    private fun findHolder(pos: Int): ReelHolder? = (pager.getChildAt(0) as? RecyclerView)?.findViewHolderForAdapterPosition(pos) as? ReelHolder

    /** اختيار صفحة: عند التمرير السريع ننتظر لحظة قصيرة حتى لا نعيد تهيئة المفكّك (decoder) مع كل صفحة تمر (سبب التعليق) */
    private fun select(pos: Int) {
        loadH.removeCallbacks(loadRun); pendingPos = pos
        if (pos == player.currentMediaItemIndex) pager.post { applyPage(pos) } else loadH.postDelayed(loadRun, 140)
    }
    private fun applyPage(pos: Int) { if (pos != pager.currentItem) return; loadMedia(pos); bindSurface(findHolder(pos)) }

    /** تحميل الفيديو الحالي وتشغيله فوراً (pos = رقم الصفحة) */
    private fun loadMedia(pos: Int) {
        if (pos < 0 || pos >= items.size || pos == loadedPos) return
        savePos(); loadedPos = pos; firstFrame = false; userPaused = false
        val v = items[idx(pos)]
        if (player.currentMediaItemIndex != pos) { val start = if (T.remember) posPrefs.getLong(v.uri.toString(), 0L) else 0L; player.seekTo(pos, start) }
        player.playWhenReady = true
        getSharedPreferences("last", MODE_PRIVATE).edit().putString("uri", v.uri.toString()).apply()
        progress.p = 0f; lastSec = -1; badge.hide()
        updateCounter()
    }

    /** ربط سطح العرض بالصفحة الحالية (آمن للاستدعاء عدة مرات) */
    private fun bindSurface(h: ReelHolder?) {
        if (h == null || h.bindingAdapterPosition != pager.currentItem) return
        if (bound !== h) { bound?.let { if (it.discOn) { it.discOn = false; it.discAnim.pause() } }; bound?.pv?.player = null; bound?.poster?.visibility = View.VISIBLE; h.pv.player = player; bound = h; firstFrame = false }
        h.poster.visibility = if (firstFrame) View.GONE else View.VISIBLE
    }

    private fun savePos() {
        if (Pl.owner !== this || !T.remember || loadedPos < 0 || loadedPos >= items.size || player.currentMediaItemIndex != loadedPos || player.duration <= 0) return
        val p = player.currentPosition; val key = items[idx(loadedPos)].uri.toString()
        if (p > 3000 && p < player.duration - 3000) posPrefs.edit().putLong(key, p).apply() else posPrefs.edit().remove(key).apply()
    }
    private fun buzz(v: View) { if (T.haptic) v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
    private fun showInfo(h: ReelHolder) {
        val bp = h.bindingAdapterPosition; if (bp < 0) return; val pos = idx(bp)
        val v = items[pos]
        SheetDialog(this, "معلومات الفيديو", { _ ->
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            fun row(lab: String, value: String) {
                box.addView(TextView(this).apply { text = lab; setTextColor(T.acc()); textSize = 12f; setPadding(0, dp(12), 0, 0) })
                box.addView(TextView(this).apply { text = value; setTextColor(T.fg()); textSize = 15f })
            }
            row("الاسم", v.name); if (!v.special) row("المجلد", v.folder)
            if (v.dur > 0) row("المدة", fmt(v.dur))
            row("الحجم", "%.1f ميغابايت".format(v.size / 1048576.0))
            if (v.w > 0) row("الدقة", "${v.w} × ${v.h}")
            if (v.mime.isNotEmpty()) row("النوع", v.mime)
            if (v.path.isNotEmpty() && !v.special) row("المسار", v.path)
            box
        }, {}, {}, "إغلاق", false).show()
    }
    // الترتيب معكوس: السحب من أعلى الشاشة لأسفلها = الفيديو التالي
    // قسم ريلزاتي: الصفحة = ترتيب الفيديو، فالسحب من الأسفل للأعلى = التالي والعكس = السابق.
    // الأقسام الأخرى تبقى على الترتيب المعكوس القديم.
    private val rev = false   // false = الصفحة تطابق ترتيب الفيديو: السحب للأعلى = التالي (كل الأقسام)
    private fun idx(p: Int) = if (rev) items.size - 1 - p else p
    private fun next() { if (pager.currentItem > 0) pager.setCurrentItem(pager.currentItem - 1, true) }
    private fun prev() { if (pager.currentItem < items.size - 1) pager.setCurrentItem(pager.currentItem + 1, true) }
    private fun nextWrap() { if (pager.currentItem < items.size - 1) next() else if (items.size > 1) pager.setCurrentItem(0, false) }

    private fun togglePlay() {
        val willPlay = !player.playWhenReady
        bound?.let { buzz(it.root) }
        player.playWhenReady = willPlay; userPaused = !willPlay
        badge.show(!willPlay)
    }

    // ---------- الإعجاب ----------
    private fun paintLike(h: ReelHolder, on: Boolean) {
        h.heart.icon.c1 = if (on) 0xFFFF8FA3.toInt() else null; h.heart.icon.c2 = if (on) 0xFFFF1744.toInt() else null
        h.heart.icon.invalidate(); h.count.text = if (on) "1" else "إعجاب"
    }
    private fun relCenter(v: View, root: View): FloatArray {
        val a = IntArray(2); val b = IntArray(2); v.getLocationInWindow(a); root.getLocationInWindow(b)
        return floatArrayOf(a[0] - b[0] + v.width / 2f, a[1] - b[1] + v.height / 2f)
    }
    private fun setLike(h: ReelHolder, on: Boolean, x: Float?, y: Float?) {
        val bp = h.bindingAdapterPosition; if (bp < 0) return; val pos = idx(bp)
        val key = items[pos].uri.toString(); val was = likes.contains(key)
        if (on) likes.add(key) else likes.remove(key)
        prefs.edit().putStringSet("set", likes.toSet()).apply(); paintLike(h, on)
        if (was != on) roll(h.count, if (on) "1" else "إعجاب")
        val ic = h.heart.icon
        if (!on) { ic.animate().cancel(); ic.animate().scaleX(.7f).scaleY(.7f).rotation(-14f).setDuration(110).withEndAction { ic.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(260).setInterpolator(OvershootInterpolator(2f)).start() }.start(); return }
        ic.animate().cancel(); ic.scaleX = .5f; ic.scaleY = .5f; ic.rotation = -12f
        ic.animate().scaleX(1.5f).scaleY(1.5f).rotation(10f).setDuration(140).withEndAction { ic.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(380).setInterpolator(OvershootInterpolator(3.5f)).start() }.start()
        buzz(h.root)
        if (x != null && y != null) h.fx.play(T.like, x, y, 1f)
        else { val c = relCenter(h.heart, h.root); h.fx.play(T.like, c[0], c[1], .6f) }
    }
    private fun roll(tv: TextView, t: String) {
        tv.animate().cancel()
        tv.animate().translationY(-dp(10).toFloat()).alpha(0f).setDuration(110).withEndAction {
            tv.text = t; tv.translationY = dp(10).toFloat(); tv.animate().translationY(0f).alpha(1f).setDuration(160).start() }.start()
    }
    private fun shareUri(v: Video): android.net.Uri = if (!v.special) v.uri else
        try { androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", java.io.File(v.uri.path!!)) } catch (e: Exception) { v.uri }
    private fun shareIt(h: ReelHolder) {
        val bp = h.bindingAdapterPosition; if (bp < 0) return; val pos = idx(bp)
        val i = Intent(Intent.ACTION_SEND).apply { type = "video/*"; putExtra(Intent.EXTRA_STREAM, shareUri(items[pos])); putExtra(Intent.EXTRA_TEXT, "© ميمون الجرادي"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        startActivity(Intent.createChooser(i, "مشاركة"))
    }
    private fun eachHolder(f: (ReelHolder) -> Unit) { (pager.getChildAt(0) as? RecyclerView)?.let { rv -> for (i in 0 until rv.childCount) (rv.getChildViewHolder(rv.getChildAt(i)) as? ReelHolder)?.let(f) } }
    private fun toggleMute() { muted = !muted; player.volume = if (muted) 0f else 1f; bound?.let { styleMute(it) }; eachHolder { styleMute(it) } }
    private fun toggleFollow() {
        following = !following
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("follow", following).apply()
        eachHolder { it.plus.visibility = if (following) View.GONE else View.VISIBLE }
        bound?.let { buzz(it.root) }
        Toast.makeText(this, if (following) "تمت متابعة ميمون الجرادي" else "تم إلغاء المتابعة", Toast.LENGTH_SHORT).show()
    }
    private fun accGrad() = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(T.acc(), T.acc2())).apply { shape = GradientDrawable.OVAL }

    /** تدوير القرص أثناء التشغيل فقط */
    private fun spinDisc(b: ReelHolder) {
        val want = b.disc.visibility == View.VISIBLE && player.isPlaying
        if (want == b.discOn) return
        b.discOn = want
        if (want) { if (b.discAnim.isStarted) b.discAnim.resume() else b.discAnim.start() } else if (b.discAnim.isStarted) b.discAnim.pause()
    }

    /** تبويب "المفضلة / لك" بنمط تيك توك */
    private fun switchTab(fav: Boolean) {
        if (fav == Store.fav) return
        val src = if (Store.base.isEmpty()) items else Store.base
        val l = if (fav) src.filter { likes.contains(it.uri.toString()) } else src
        if (l.isEmpty()) { Toast.makeText(this, "لا توجد فيديوهات في المفضلة، اضغط على القلب أولاً", Toast.LENGTH_SHORT).show(); return }
        savePos(); Store.list = l; Store.fav = fav; Store.start = 0
        startActivity(Intent(this, ReelsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)); finish()
    }
    private fun paintTabs() {
        fun st(tv: TextView, on: Boolean) { tv.setTextColor(if (on) Color.WHITE else 0x99FFFFFF.toInt()); tv.paintFlags = if (on) tv.paintFlags or Paint.UNDERLINE_TEXT_FLAG else tv.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv() }
        st(tabFav, Store.fav); st(tabAll, !Store.fav)
    }
    private fun applyTop() {
        val showTabs = tkOn && T.tkTabs && !T.clean
        tabs.visibility = if (showTabs) View.VISIBLE else View.GONE
        (counter.layoutParams as FrameLayout.LayoutParams).topMargin = if (showTabs) dp(52) else dp(12)
        counter.requestLayout(); paintTabs()
        val navOn = tkOn && T.tkNav && !T.clean
        nav.visibility = if (navOn) View.VISIBLE else View.GONE
        (progress.layoutParams as FrameLayout.LayoutParams).bottomMargin = if (navOn) dp(56) else dp(4)
        (timeTv.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin = if (navOn) dp(96) else dp(50); gravity = if (navOn) Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL else Gravity.BOTTOM or Gravity.RIGHT }
        progress.requestLayout(); timeTv.requestLayout()
    }
    private fun ago(sec: Long): String {
        if (sec <= 0) return ""
        val m = (System.currentTimeMillis() / 1000 - sec) / 60
        return when { m < 60 -> "منذ ${maxOf(m, 1)} د"; m < 1440 -> "منذ ${m / 60} س"; m < 43200 -> "منذ ${m / 1440} ي"; m < 525600 -> "منذ ${m / 43200} ش"; else -> "منذ ${m / 525600} سنة" }
    }
    private fun userLine(v: Video): CharSequence {
        val a = ago(v.date); val sb = android.text.SpannableStringBuilder("ميمون الجرادي")
        if (a.isNotEmpty()) { val st = sb.length; sb.append("  ·  ").append(a); sb.setSpan(android.text.style.ForegroundColorSpan(0xB3FFFFFF.toInt()), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        return sb
    }
    private fun applyUi(h: ReelHolder) {
        val t = tkOn
        h.avatar.visibility = if (t && T.tkAvatar) View.VISIBLE else View.GONE
        applyAvatar(h)
        h.plus.visibility = if (following) View.GONE else View.VISIBLE
        h.disc.visibility = if (t && T.tkDisc) View.VISIBLE else View.GONE
        h.discLabel.background = accGrad()
        val always = !t || T.tkLabels
        h.lblAlways.forEach { it.visibility = if (always) View.VISIBLE else View.GONE }
        h.lblExtra.forEach { it.visibility = if (t) View.GONE else View.VISIBLE }
        val cap = t && T.tkCap
        h.user.visibility = if (cap) View.VISIBLE else View.GONE
        h.music.visibility = h.user.visibility
        h.copy.visibility = if (cap) View.GONE else View.VISIBLE
        h.name.maxLines = 2; h.name.isClickable = t
        // التخطيط (مثل تيك توك العربي): الأزرار يسار والنص يمين في كل الأنماط
        val nb = if (t && T.tkNav) dp(56) else 0
        val sideLp = h.chrome[0].layoutParams as FrameLayout.LayoutParams
        sideLp.gravity = Gravity.LEFT or Gravity.BOTTOM
        sideLp.rightMargin = 0; sideLp.leftMargin = dp(6); sideLp.bottomMargin = dp(96) + nb
        h.chrome[0].layoutParams = sideLp
        val capLp = h.chrome[1].layoutParams as FrameLayout.LayoutParams
        capLp.gravity = Gravity.RIGHT or Gravity.BOTTOM; capLp.bottomMargin = dp(76) + nb
        h.chrome[1].layoutParams = capLp
        h.chrome[1].setPadding(dp(92), 0, dp(16), 0)
        (h.chrome[1] as LinearLayout).gravity = Gravity.RIGHT
    }
    /** صورة الزر: من المعرض (مقصوصة) إن وُجدت، وإلا الحرف الافتراضي */
    private fun applyAvatar(h: ReelHolder) {
        val bm = Avatar.load(this)
        if (bm != null) {
            val rd = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(resources, bm); rd.isCircular = true
            val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT); setStroke(dp(2), Color.WHITE) }
            h.face.text = ""; h.face.background = android.graphics.drawable.LayerDrawable(arrayOf(rd, ring))
        } else { h.face.text = "م"; h.face.background = accGrad().apply { setStroke(dp(2), Color.WHITE) } }
    }
    private fun changeAvatar() {
        val rm = if (Avatar.exists(this)) TextView(this).apply { text = "إزالة الصورة الحالية"; setTextColor(0xFFFF5470.toInt()); textSize = 14f; gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(6)) } else null
        var dlg: android.app.Dialog? = null
        rm?.setOnClickListener { Avatar.clear(this); dlg?.dismiss(); restyle() }
        dlg = Bubble.show(this, "صورة الزر", "اختر صورة من المعرض ثم قصّها وحدّد مقاسها لتظهر على هذا الزر.", ok = "اختيار من المعرض", cancel = "إلغاء", icon = "user", extra = rm) {
            startActivityForResult(Intent(this, CropActivity::class.java), 51) }
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) { super.onActivityResult(req, res, data); if (req == 51 && res == RESULT_OK) restyle() }

    private fun styleMute(h: ReelHolder) { h.mute.icon.id = if (muted) "volume_off" else "volume"; h.mute.icon.invalidate() }

    private fun restyle() {
        back.restyle(); bgBtn.restyle(); styleBg(); progress.invalidate(); applyPlayback(); applyTop(); syncBg()
        pager.adapter?.notifyDataSetChanged()
        pager.post { bindSurface(findHolder(pager.currentItem)) }
    }

    inner class Adapter : RecyclerView.Adapter<ReelHolder>() {
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): ReelHolder {
            val c = p.context
            val f = FrameLayout(c).apply { layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT); setBackgroundColor(Color.BLACK) }
            val pv = PlayerView(c).apply { useController = false }
            val poster = ImageView(c).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK) }
            val topScrim = View(c).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x99000000.toInt(), 0x00000000)) }
            val botScrim = View(c).apply { background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xDD000000.toInt(), 0x00000000)) }
            val fx = FxView(c)
            fun lbl(txt: String) = TextView(c).apply { text = txt; textSize = 11.5f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()); setPadding(0, dp(2), 0, 0) }
            val heart = IconButton(c, "heart", 52); val info = IconButton(c, "info", 46); val share = IconButton(c, "share", 46); val mute = IconButton(c, "volume", 46); val gear = IconButton(c, "gear", 46)
            val count = lbl("إعجاب"); val shareLbl = lbl("مشاركة"); val muteLbl = lbl("الصوت"); val gearLbl = lbl("الإعدادات"); val infoLbl = lbl("معلومات")
            // صورة القناة + زر المتابعة
            val face = TextView(c).apply { text = "م"; setTextColor(Color.WHITE); textSize = 20f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }
            val plus = TextView(c).apply { text = "+"; setTextColor(Color.WHITE); textSize = 14f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; includeFontPadding = false
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFFF2D55.toInt()) } }
            val avatar = FrameLayout(c).apply {
                addView(face, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
                addView(plus, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)) }
            // القرص الدوّار
            val vinyl = View(c).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF121212.toInt()); setStroke(dp(3), 0xFF3A3A3A.toInt()) } }
            val dlabel = TextView(c).apply { text = "♪"; setTextColor(Color.WHITE); textSize = 11f; gravity = Gravity.CENTER; includeFontPadding = false }
            val disc = FrameLayout(c).apply { addView(vinyl, MATCH_PARENT, MATCH_PARENT); addView(dlabel, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)) }
            val discAnim = ObjectAnimator.ofFloat(disc, View.ROTATION, 0f, 360f).apply { duration = 5200; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator() }
            allDiscs.add(discAnim)
            val side = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            fun add(v: View, top: Int) = side.addView(v, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(top) })
            side.addView(avatar, LinearLayout.LayoutParams(dp(48), dp(58)).apply { bottomMargin = dp(14) })
            add(heart, 0); add(count, 2); add(share, 16); add(shareLbl, 2); add(mute, 16); add(muteLbl, 2); add(gear, 16); add(gearLbl, 2); add(info, 16); add(infoLbl, 2)
            side.addView(disc, LinearLayout.LayoutParams(dp(44), dp(44)).apply { topMargin = dp(20) })
            // النص السفلي: @القناة + العنوان + الصوت (يظهر بنمط تيك توك) أو العنوان + الحقوق (الواجهة الحالية)
            val user = TextView(c).apply { text = "@ميمون_الجرادي"; setTextColor(Color.WHITE); textSize = 15.5f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()) }
            val name = TextView(c).apply { setTextColor(Color.WHITE); textSize = 16.5f; typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 2; setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()) }
            val music = TextView(c).apply { text = "♫  الصوت الأصلي - ميمون الجرادي"; setTextColor(0xEEFFFFFF.toInt()); textSize = 12.5f; isSingleLine = true; ellipsize = TextUtils.TruncateAt.MARQUEE; marqueeRepeatLimit = -1; isSelected = true; setPadding(0, dp(6), 0, 0); setShadowLayer(6f, 0f, 2f, 0xAA000000.toInt()) }
            val copy = TextView(c).apply { text = "© ميمون الجرادي"; setTextColor(0xBBFFFFFF.toInt()); textSize = 12f }
            val capBox = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.RIGHT; setPadding(dp(92), 0, dp(16), 0) }
            listOf(user, name, music, copy).forEach { capBox.addView(it, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)) }
            f.addView(pv, MATCH_PARENT, MATCH_PARENT)
            f.addView(poster, MATCH_PARENT, MATCH_PARENT)
            f.addView(topScrim, FrameLayout.LayoutParams(MATCH_PARENT, dp(130), Gravity.TOP))
            f.addView(botScrim, FrameLayout.LayoutParams(MATCH_PARENT, dp(300), Gravity.BOTTOM))
            f.addView(fx, MATCH_PARENT, MATCH_PARENT)
            f.addView(capBox, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.RIGHT).apply { bottomMargin = dp(76) })
            f.addView(side, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.LEFT or Gravity.BOTTOM).apply { leftMargin = dp(6); bottomMargin = dp(96) })
            val h = ReelHolder(f, pv, poster, fx, heart, count, share, mute, gear, name, info, listOf(side, capBox))
            h.avatar = avatar; h.face = face; h.plus = plus; h.disc = disc; h.discLabel = dlabel; h.discAnim = discAnim
            h.user = user; h.music = music; h.copy = copy; h.lblAlways = listOf(count, shareLbl); h.lblExtra = listOf(muteLbl, gearLbl, infoLbl)
            face.setOnClickListener { startActivity(Intent(this@ReelsActivity, ProfileActivity::class.java)) }
            face.setOnLongClickListener { changeAvatar(); true }
            plus.setOnClickListener { toggleFollow() }
            name.setOnClickListener { name.maxLines = if (name.maxLines <= 2) 8 else 2 }
            // نقرة = إيقاف/تشغيل ، نقرتان = إعجاب. اللمس على الأزرار تتعامل معه الأزرار نفسها.
            val gd = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent) = true
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean { togglePlay(); return true }
                override fun onDoubleTap(e: MotionEvent): Boolean { setLike(h, true, e.x, e.y); return true }
                override fun onLongPress(e: MotionEvent) { fast = true; player.setPlaybackSpeed(2f); updateCounter() }
            })
            f.setOnTouchListener { _, e ->
                gd.onTouchEvent(e)
                if ((e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) && fast) { fast = false; player.setPlaybackSpeed(T.speed); updateCounter() }
                true }
            heart.setOnClickListener { val bp = h.bindingAdapterPosition; if (bp >= 0) setLike(h, !likes.contains(items[idx(bp)].uri.toString()), null, null) }
            share.setOnClickListener { shareIt(h) }
            mute.setOnClickListener { toggleMute() }
            info.setOnClickListener { showInfo(h) }
            gear.setOnClickListener { T.settings(this@ReelsActivity) { restyle() } }
            return h
        }
        override fun onBindViewHolder(h: ReelHolder, i: Int) {
            h.name.text = items[idx(i)].name; h.user.text = userLine(items[idx(i)]); paintLike(h, likes.contains(items[idx(i)].uri.toString()))
            h.heart.restyle(); h.share.restyle(); h.mute.restyle(); h.gear.restyle(); h.info.restyle(); styleMute(h)
            applyUi(h)
            h.chrome.forEach { it.visibility = if (T.clean) View.GONE else View.VISIBLE }
            h.pv.resizeMode = if (T.fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            h.poster.scaleType = if (T.fill) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
            h.poster.visibility = View.VISIBLE
            Glide.with(h.poster).load(items[idx(i)].uri).fitCenter().override(540, 960).dontAnimate().into(h.poster)
        }
        override fun onViewAttachedToWindow(h: ReelHolder) { bindSurface(h) }
    }

    override fun onPause() { super.onPause(); if (::player.isInitialized && Pl.owner === this) { savePos(); if (!T.bg) player.pause() } }
    override fun onResume() {
        super.onResume()
        if (::player.isInitialized && Pl.owner === this) {
            // رجعت للتطبيق والفيديو موقوف: زر التشغيل بالخلفية يرجع متوقفاً (لا يبقى مفعّلاً من الجلسة السابقة)
            if (T.bg && !player.playWhenReady) { T.bg = false; T.save(this); styleBg(); syncBg() }
            if (!userPaused && !T.bg) player.play()
        }
    }
    override fun onDestroy() {
        super.onDestroy()
        loadH.removeCallbacksAndMessages(null); allDiscs.forEach { it.cancel() }
        if (::player.isInitialized) {
            val mine = Pl.owner === this
            if (mine) savePos()
            player.removeListener(plListener); bound?.pv?.player = null
            // لا نمسح القائمة إذا كانت شاشة جديدة (تبويب المفضلة) قد استلمت المشغّل
            if (mine) { if (!(T.bg && player.playWhenReady)) { player.pause(); player.clearMediaItems(); T.bg = false; T.save(this); try { stopService(Intent(this, PlaybackService::class.java)) } catch (e: Exception) {} }; Pl.owner = null }
        }
        ticker.removeCallbacksAndMessages(null); sleeper.removeCallbacks(sleepRun)
        ctrlRelease?.invoke()
    }
}
