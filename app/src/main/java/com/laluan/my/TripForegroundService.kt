package com.laluan.my

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Keeps the live activity-owned GPS trip eligible while a system call covers the app. */
class TripForegroundService : Service() {
    companion object {
        @Volatile var running = false
            private set
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("trip", "Active navigation", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val preferred=getSharedPreferences(MainActivity::class.java.simpleName,MODE_PRIVATE).getString("language","system")
        val code=preferred?.takeUnless{it=="system"}?:Language.resolve(resources.configuration.locales)
        val notification = Notification.Builder(this, "trip").setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(Language.text(code,"Laluan MY navigation"))
            .setContentText(Language.text(code,"Tap to return to guidance")).setContentIntent(open)
            .setOngoing(true).build()
        try { startForeground(71, notification); running = true } catch (_: Exception) { stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() { running = false; super.onDestroy() }
}
