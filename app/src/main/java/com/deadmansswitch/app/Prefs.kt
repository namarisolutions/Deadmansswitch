package com.deadmansswitch.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** All app state lives in private SharedPreferences (not backed up — see allowBackup=false). */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("switch", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit { putString("apiKey", v) }
    var from: String
        get() = sp.getString("from", "") ?: ""
        set(v) = sp.edit { putString("from", v) }
    var to1: String
        get() = sp.getString("to1", "") ?: ""
        set(v) = sp.edit { putString("to1", v) }
    var to2: String
        get() = sp.getString("to2", "") ?: ""
        set(v) = sp.edit { putString("to2", v) }
    var subject: String
        get() = sp.getString("subject", "") ?: ""
        set(v) = sp.edit { putString("subject", v) }
    var body: String
        get() = sp.getString("body", "") ?: ""
        set(v) = sp.edit { putString("body", v) }
    var intervalHours: Int
        get() = sp.getInt("intervalHours", 24)
        set(v) = sp.edit { putInt("intervalHours", v) }
    var reminderHours: Int
        get() = sp.getInt("reminderHours", 2)
        set(v) = sp.edit { putInt("reminderHours", v) }

    var armed: Boolean
        get() = sp.getBoolean("armed", false)
        set(v) = sp.edit { putBoolean("armed", v) }
    /** Epoch millis when the email goes out unless the user checks in. */
    var deadline: Long
        get() = sp.getLong("deadline", 0L)
        set(v) = sp.edit { putLong("deadline", v) }
    /** The deadline for which a reminder notification was already shown. */
    var reminderShownFor: Long
        get() = sp.getLong("reminderShownFor", 0L)
        set(v) = sp.edit { putLong("reminderShownFor", v) }
    var lastCheckIn: Long
        get() = sp.getLong("lastCheckIn", 0L)
        set(v) = sp.edit { putLong("lastCheckIn", v) }
    var firedAt: Long
        get() = sp.getLong("firedAt", 0L)
        set(v) = sp.edit { putLong("firedAt", v) }
    var lastError: String
        get() = sp.getString("lastError", "") ?: ""
        set(v) = sp.edit { putString("lastError", v) }

    /** Returns a human-readable problem, or null if the configuration is complete. */
    fun validate(): String? = when {
        apiKey.isBlank() -> "Resend API key is missing"
        from.isBlank() -> "From address is missing"
        to1.isBlank() || to2.isBlank() -> "Both recipients are required"
        subject.isBlank() -> "Subject is missing"
        body.isBlank() -> "Message is missing"
        intervalHours < 1 -> "Interval must be at least 1 hour"
        else -> null
    }
}
