package com.deadmansswitch.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.text.DateFormat
import java.util.Date

object Notifications {
    private const val CHANNEL = "switch"
    private const val REMINDER_ID = 1
    private const val SENT_ID = 2

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Check-in reminders", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun showReminder(context: Context, deadline: Long) {
        ensureChannel(context)
        val checkIn = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, CheckInReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(deadline))
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_switch)
            .setContentTitle("Check in before $time")
            .setContentText("Your email will be sent if you don't check in.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(context))
            .addAction(0, "I'm OK", checkIn)
            .setOngoing(true)
            .build()
        notify(context, REMINDER_ID, n)
    }

    fun showSent(context: Context) {
        ensureChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_switch)
            .setContentTitle("Dead man's switch fired")
            .setContentText("The email was sent. The switch is now disarmed.")
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        notify(context, SENT_ID, n)
    }

    fun cancelReminder(context: Context) {
        NotificationManagerCompat.from(context).cancel(REMINDER_ID)
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 1,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notify(context: Context, id: Int, n: android.app.Notification) {
        val nm = NotificationManagerCompat.from(context)
        if (nm.areNotificationsEnabled()) {
            try {
                nm.notify(id, n)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS revoked; nothing else to do.
            }
        }
    }
}
