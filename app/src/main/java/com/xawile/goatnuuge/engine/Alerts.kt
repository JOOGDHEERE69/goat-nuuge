package com.xawile.goatnuuge.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.xawile.goatnuuge.MainActivity
import com.xawile.goatnuuge.R

/** Notification channels and the alerts the customer must not miss. */
object Alerts {
    /** The limit alert, word for word (CLAUDE.md §4). */
    const val LIMIT_TEXT = "lambarkan xaddigii wuu gaadhee iska badal"

    const val CHANNEL_RUNNING = "running"
    const val CHANNEL_ALERTS = "alerts"
    const val ID_RUNNING = 1
    private const val ID_ALERT = 2

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, "Running", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while Goat nuuge is buying, with a Stop button"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Daily limit reached, shillings ran out, stopped"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 600)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            },
        )
    }

    fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun running(context: Context, text: String): Notification {
        val stop = PendingIntent.getService(
            context, 1,
            Intent(context, RunService::class.java).setAction(RunService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_goat)
            .setContentTitle("Goat nuuge is buying")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent(context))
            .addAction(0, "Stop", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun limit(context: Context) = alert(context, "Daily limit", LIMIT_TEXT)

    fun shillingsOut(context: Context, balance: Long, amount: Long) = alert(
        context,
        "Shillings ran out",
        "${com.xawile.goatnuuge.core.Numbers.formatThousands(balance)} shillings left, " +
            "${com.xawile.goatnuuge.core.Numbers.formatThousands(amount)} per buy. Stopped.",
    )

    fun stopped(context: Context, text: String) = alert(context, "Goat nuuge stopped", text)

    private fun alert(context: Context, title: String, text: String) {
        if (!Guards.hasNotifications(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_goat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(ID_ALERT, n)
        } catch (_: SecurityException) {
            // Notifications were refused; the in-app dialog still shows.
        }
    }
}
