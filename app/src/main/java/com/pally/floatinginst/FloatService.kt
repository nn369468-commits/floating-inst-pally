package com.pally.floatinginst

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast

class FloatService : Service() {

    private lateinit var wm: WindowManager
    private val windows = ArrayList<FloatWindow>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundCompat()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_STICKY
        val action = intent.action
        if (action == ACTION_CLOSE_ALL) {
            closeAll()
            stopSelf()
            return START_NOT_STICKY
        }
        var target = intent.getStringExtra(EXTRA_URL)
        if (target == null) target = Web.firstUrl(intent.getStringExtra(EXTRA_TEXT))
        openWindow(target ?: Prefs.HOME_URL)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        closeAll()
    }

    private fun openWindow(target: String) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, getString(R.string.overlay_needed), Toast.LENGTH_LONG).show()
            if (windows.isEmpty()) stopSelf()
            return
        }
        if (windows.size >= MAX_WINDOWS) {
            Toast.makeText(this, getString(R.string.limit_windows), Toast.LENGTH_SHORT).show()
            return
        }
        val win = FloatWindow(this, wm, windows.size)
        windows.add(win)
        win.onClose = { removeWindow(win) }
        try {
            win.attach()
            win.addTab(target)
        } catch (e: Exception) {
            windows.remove(win)
            Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
            if (windows.isEmpty()) stopSelf()
        }
    }

    private fun removeWindow(win: FloatWindow) {
        windows.remove(win)
        if (windows.isEmpty()) stopSelf()
    }

    private fun closeAll() {
        val copy = ArrayList<FloatWindow>(windows)
        windows.clear()
        for (w in copy) {
            try {
                w.closeSilently()
            } catch (e: Exception) {
            }
        }
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.setShowBadge(false)
        nm.createNotificationChannel(channel)

        val openIntent = Intent(this, MainActivity::class.java)
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val closeIntent = Intent(this, FloatService::class.java)
        closeIntent.action = ACTION_CLOSE_ALL
        val closePending = PendingIntent.getService(
            this, 2, closeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val action = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_close),
            getString(R.string.close_all),
            closePending
        ).build()

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(action)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TEXT = "text"
        const val ACTION_OPEN = "com.pally.floatinginst.action.OPEN"
        const val ACTION_CLOSE_ALL = "com.pally.floatinginst.action.CLOSE_ALL"
        const val MAX_WINDOWS = 8
        private const val NOTIF_ID = 41
        private const val CHANNEL_ID = "floating_inst_windows"

        fun canDraw(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

        fun openUrl(ctx: Context, url: String) {
            val i = Intent(ctx, FloatService::class.java)
            i.action = ACTION_OPEN
            i.putExtra(EXTRA_URL, url)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i)
            } else {
                ctx.startService(i)
            }
        }
    }
}
