package com.meymoun.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** مشغل واحد مشترك بين الشاشة والخدمة، ليستمر التشغيل في الخلفية */
object Pl {
    private var p: ExoPlayer? = null
    /** الشاشة المالكة حالياً للمشغّل (تمنع شاشة قديمة من مسح قائمة شاشة جديدة) */
    @JvmField var owner: Any? = null
    fun get(c: Context): ExoPlayer {
        p?.let { return it }
        // بفر صغير: يمنع استهلاك الذاكرة الكبير مع فيديوهات عالية الدقة (سبب التعليق في الأجهزة الضعيفة)
        val lc = DefaultLoadControl.Builder().setBufferDurationsMs(2000, 6000, 400, 800).setBackBuffer(0, false).build()
        val rf = DefaultRenderersFactory(c.applicationContext).setEnableDecoderFallback(true)
        val n = ExoPlayer.Builder(c.applicationContext, rf).setLoadControl(lc)
            .setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).setUsage(C.USAGE_MEDIA).build(), true)
            .setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build()
        p = n; return n
    }
}

/** خدمة الوسائط: إشعار التحكم + شاشة القفل + أزرار السماعات */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        val provider = DefaultMediaNotificationProvider.Builder(this).build()
        provider.setSmallIcon(R.drawable.ic_notif)
        setMediaNotificationProvider(provider)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, Pl.get(this)).setSessionActivity(open).build()
    }
    /**
     * زر التشغيل في الإشعار/السماعة يشغّل الخدمة بـ startForegroundService، ولازم تستدعي startForeground فوراً
     * وإلا ينهار التطبيق (ForegroundServiceDidNotStartInTimeException)، خصوصاً إذا ماكو فيديو محمّل.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val button = intent?.action == Intent.ACTION_MEDIA_BUTTON
        if (button) goForeground()
        val r = super.onStartCommand(intent, flags, startId)
        if (button && Pl.get(this).mediaItemCount == 0) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf()
        }
        return r
    }
    /** إشعار مؤقت بنفس رقم وقناة إشعار media3، فيحلّ إشعار التشغيل مكانه */
    private fun goForeground() {
        val ch = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(ch) == null) nm.createNotificationChannel(NotificationChannel(ch, "التشغيل", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, ch).setSmallIcon(R.drawable.ic_notif).setContentTitle("مشغل ريلزات").setSilent(true).build()
        try {
            ServiceCompat.startForeground(this, DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        } catch (e: Exception) {}
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
    override fun onTaskRemoved(rootIntent: Intent?) { val p = Pl.get(this); if (!p.playWhenReady || p.mediaItemCount == 0) stopSelf() }
    override fun onDestroy() { session?.release(); session = null; super.onDestroy() }
}
