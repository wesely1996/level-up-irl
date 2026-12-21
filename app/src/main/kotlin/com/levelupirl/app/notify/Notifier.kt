package com.levelupirl.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.levelupirl.app.MainActivity
import com.levelupirl.app.R

/** The three kinds of notifications, each with its own channel and setting. */
enum class NotificationKind(val channelId: String, val channelName: String, val id: Int) {
    HABITS("habits", "Habit reminders", 1),
    DECAY("decay", "Stat decay warnings", 2),
    GOALS("goals", "Goal planning", 3),
}

object Notifier {
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        NotificationKind.entries.forEach {
            manager.createNotificationChannel(NotificationChannel(it.channelId, it.channelName, NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, kind: NotificationKind, title: String, text: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, kind.id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, kind.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(kind.id, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }
}
