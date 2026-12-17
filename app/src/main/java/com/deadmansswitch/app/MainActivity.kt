package com.deadmansswitch.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var status: TextView
    private lateinit var countdown: TextView
    private lateinit var detail: TextView
    private lateinit var checkInButton: Button
    private lateinit var armButton: Button
    private lateinit var apiKey: EditText
    private lateinit var from: EditText
    private lateinit var to1: EditText
    private lateinit var to2: EditText
    private lateinit var subject: EditText
    private lateinit var body: EditText
    private lateinit var interval: EditText
    private lateinit var reminder: EditText

    private val ticker = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        Notifications.ensureChannel(this)

        status = findViewById(R.id.status)
        countdown = findViewById(R.id.countdown)
        detail = findViewById(R.id.detail)
        checkInButton = findViewById(R.id.checkInButton)
        armButton = findViewById(R.id.armButton)
        apiKey = findViewById(R.id.apiKey)
        from = findViewById(R.id.from)
        to1 = findViewById(R.id.to1)
        to2 = findViewById(R.id.to2)
        subject = findViewById(R.id.subject)
        body = findViewById(R.id.body)
        interval = findViewById(R.id.interval)
        reminder = findViewById(R.id.reminder)

        loadFields()

        checkInButton.setOnClickListener {
            Switch.checkIn(this)
            toast("Checked in — timer reset")
            render()
        }
        armButton.setOnClickListener {
            if (prefs.armed) {
                Switch.disarm(this)
                toast("Disarmed")
            } else {
                if (!saveFields()) return@setOnClickListener
                prefs.validate()?.let { toast(it); return@setOnClickListener }
                Switch.arm(this)
                toast("Armed")
            }
            render()
        }
        findViewById<Button>(R.id.saveButton).setOnClickListener {
            if (saveFields()) toast(prefs.validate() ?: "Saved")
        }
        findViewById<Button>(R.id.testButton).setOnClickListener { sendTest() }
        findViewById<Button>(R.id.batteryButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        // Re-assert the schedule in case it was lost (e.g. app data restored / force-stopped).
        if (prefs.armed) Switch.schedule(this)
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun render() {
        val now = System.currentTimeMillis()
        val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        checkInButton.isEnabled = prefs.armed
        armButton.text = if (prefs.armed) "Disarm switch" else "Arm switch"

        val lines = mutableListOf<String>()
        if (prefs.armed) {
            val left = prefs.deadline - now
            if (left > 0) {
                status.text = "Armed"
                countdown.text = formatDuration(left)
                lines += "Email sends at ${fmt.format(Date(prefs.deadline))} unless you check in."
            } else {
                status.text = "Deadline passed — sending…"
                countdown.text = "00:00:00"
                lines += "The background check runs about every 15 minutes."
            }
            if (prefs.lastCheckIn > 0) lines += "Last check-in: ${fmt.format(Date(prefs.lastCheckIn))}"
        } else {
            status.text = "Disarmed"
            countdown.text = "--:--:--"
            if (prefs.firedAt > 0) lines += "Email was sent ${fmt.format(Date(prefs.firedAt))}."
        }
        if (prefs.lastError.isNotBlank()) lines += "Last send error: ${prefs.lastError}"
        detail.text = lines.joinToString("\n")
    }

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    }

    private fun loadFields() {
        apiKey.setText(prefs.apiKey)
        from.setText(prefs.from)
        to1.setText(prefs.to1)
        to2.setText(prefs.to2)
        subject.setText(prefs.subject)
        body.setText(prefs.body)
        interval.setText(prefs.intervalHours.toString())
        reminder.setText(prefs.reminderHours.toString())
    }

    private fun saveFields(): Boolean {
        val hours = interval.text.toString().trim().toIntOrNull()
        val remind = reminder.text.toString().trim().toIntOrNull()
        if (hours == null || hours < 1) { toast("Interval must be a whole number of hours ≥ 1"); return false }
        if (remind == null || remind < 0 || remind >= hours) { toast("Reminder must be between 0 and the interval"); return false }
        prefs.apiKey = apiKey.text.toString().trim()
        prefs.from = from.text.toString().trim()
        prefs.to1 = to1.text.toString().trim()
        prefs.to2 = to2.text.toString().trim()
        prefs.subject = subject.text.toString().trim()
        prefs.body = body.text.toString()
        prefs.intervalHours = hours
        prefs.reminderHours = remind
        return true
    }

    private fun sendTest() {
        if (!saveFields()) return
        prefs.validate()?.let { toast(it); return }
        toast("Sending test…")
        val p = prefs
        io.execute {
            val r = ResendClient.send(
                p.apiKey, p.from, listOf(p.to1, p.to2),
                "[TEST] ${p.subject}", p.body,
            )
            runOnUiThread {
                when (r) {
                    is ResendClient.Result.Ok -> toast("Test sent (id ${r.id})")
                    is ResendClient.Result.Err -> toast("Failed: ${r.message}")
                }
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
