package com.deadmansswitch.app

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Core dead man's switch logic, shared by the UI, the notification action and the worker. */
object Switch {
    private const val WORK_NAME = "dead-mans-switch-check"
    private const val HOUR = 60L * 60L * 1000L

    fun checkIn(context: Context) {
        val p = Prefs(context)
        val now = System.currentTimeMillis()
        p.lastCheckIn = now
        p.deadline = now + p.intervalHours * HOUR
        p.reminderShownFor = 0L
        Notifications.cancelReminder(context)
    }

    fun arm(context: Context) {
        val p = Prefs(context)
        p.armed = true
        p.firedAt = 0L
        p.lastError = ""
        checkIn(context)
        schedule(context)
    }

    fun disarm(context: Context) {
        Prefs(context).armed = false
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        Notifications.cancelReminder(context)
    }

    /** Make sure the periodic check is scheduled (idempotent). WorkManager survives reboots. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Runs on a background thread. Sends the email if the deadline has passed. */
    fun evaluate(context: Context) {
        val p = Prefs(context)
        if (!p.armed) return
        val now = System.currentTimeMillis()

        if (now >= p.deadline) {
            val result = ResendClient.send(
                apiKey = p.apiKey,
                from = p.from,
                to = listOf(p.to1, p.to2),
                subject = p.subject,
                text = p.body,
                idempotencyKey = "dms-${p.deadline}",
            )
            when (result) {
                is ResendClient.Result.Ok -> {
                    p.armed = false
                    p.firedAt = now
                    p.lastError = ""
                    WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
                    Notifications.cancelReminder(context)
                    Notifications.showSent(context)
                }
                // Leave armed; the next periodic run (~15 min) retries with the same idempotency key.
                is ResendClient.Result.Err -> p.lastError = result.message
            }
            return
        }

        val reminderAt = p.deadline - p.reminderHours * HOUR
        if (p.reminderHours > 0 && now >= reminderAt && p.reminderShownFor != p.deadline) {
            p.reminderShownFor = p.deadline
            Notifications.showReminder(context, p.deadline)
        }
    }

    class CheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
        override fun doWork(): Result {
            evaluate(applicationContext)
            return Result.success()
        }
    }
}
