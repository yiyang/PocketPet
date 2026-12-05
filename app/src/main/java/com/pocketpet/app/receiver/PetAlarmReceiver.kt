package com.pocketpet.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.pocketpet.app.R

/**
 * 定时主动唤醒：宠物会偶尔"想你了"，发一条通知。
 * 不联网、不后台常驻推理——只在被唤醒时短暂活动。
 */
class PetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val messages = listOf(
            "主人，在干嘛呀？",
            "我好像睡了很久……想你了",
            "今天有没有什么好玩的事？",
            "刚发了一会儿呆，你来得正好。",
            "你怎么还不来找我聊天？",
        )
        // 通知标题用当前宠物的名字，而不是写死
        val store = com.pocketpet.app.pet.PersonaStore(context)
        val petName = store.load().name
        val msg = messages.random()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel(CHANNEL_ID, "小竹", NotificationManager.IMPORTANCE_DEFAULT).also {
                nm.createNotificationChannel(it)
            }
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_panda)
            .setContentTitle(petName)
            .setContentText(msg)
            .setAutoCancel(true)
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    context, 0,
                    context.packageManager.getLaunchIntentForPackage(context.packageName),
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()
        nm.notify(1, notification)
    }

    companion object {
        const val CHANNEL_ID = "pocketpet"
    }
}
