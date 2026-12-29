package com.laluan.my

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import java.time.*

internal fun SharedPreferences.schedule()=Schedule(getInt("days",31),getInt("morning",480),getInt("evening",1020))

/** An inexact, local reminder. Only the visible activity can request GPS or start a trip. */
class CommuteReminder:BroadcastReceiver(){
    companion object {
        private const val ACTION="com.laluan.my.COMMUTE"
        private const val ID=73
        private fun prefs(ctx:Context)=ctx.getSharedPreferences(MainActivity::class.java.simpleName,Context.MODE_PRIVATE)
        fun clear(ctx:Context)=ctx.getSystemService(NotificationManager::class.java).cancel(ID)
        fun scheduleNext(ctx:Context){
            val prefs=prefs(ctx)
            val alarm=ctx.getSystemService(AlarmManager::class.java)
            val intent=Intent(ctx,CommuteReminder::class.java).setAction(ACTION)
            val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val now=LocalDateTime.now()
            val schedule=prefs.schedule()
            val next=schedule.candidates(now).filter{it.centre>now && schedule.current(it.centre)==it}
                .minByOrNull{it.centre}
            if(!prefs.getBoolean("commute",false) || !prefs.getBoolean("notifyTrip",false) || next==null){
                alarm.cancel(PendingIntent.getBroadcast(ctx,ID,intent,flags))
                clear(ctx)
                return
            }
            val action=PendingIntent.getBroadcast(ctx,ID,intent.putExtra("slot",next.slot),flags)
            alarm.set(AlarmManager.RTC_WAKEUP,next.centre.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),action)
        }
    }
    override fun onReceive(context:Context,intent:Intent){
        scheduleNext(context)
        if(intent.action!=ACTION)return
        val prefs=prefs(context)
        val now=LocalDateTime.now()
        val trip=prefs.schedule().current(now)?:return
        if(trip.slot!=intent.getStringExtra("slot") || !prefs.getBoolean("commute",false) ||
            !prefs.getBoolean("notifyTrip",false) || prefs.getString("usedSlot",null)==trip.slot ||
            (prefs.getString("laterSlot",null)==trip.slot && System.currentTimeMillis()<prefs.getLong("laterUntil",0)) ||
            prefs.getString("skipDay",null)==now.toLocalDate().toString() || TripForegroundService.running ||
            prefs.getLong("activeStarted",0L)>0 || prefs.getString("Home","[]")=="[]" || prefs.getString("Work","[]")=="[]")return
        if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        val code=prefs.getString("language","system")?.takeUnless{it=="system"}?:Language.resolve(context.resources.configuration.locales)
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("commute",Language.text(code,"Smart commute"),NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(context,ID,Intent(context,MainActivity::class.java).setAction(Intent.ACTION_MAIN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(ID,Notification.Builder(context,"commute").setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("Laluan MY").setContentText(Language.text(code,if(trip.work)"Commute to work" else "Commute home"))
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(Duration.between(now,trip.centre.plusMinutes(61)).toMillis().coerceAtLeast(1)).build())
    }
}
