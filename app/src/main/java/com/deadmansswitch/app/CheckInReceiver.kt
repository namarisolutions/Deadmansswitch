package com.deadmansswitch.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Handles the "I'm OK" action on the reminder notification. */
class CheckInReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs(context).armed) return
        Switch.checkIn(context)
        Toast.makeText(context, "Checked in — timer reset", Toast.LENGTH_SHORT).show()
    }
}
