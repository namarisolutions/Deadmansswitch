package com.deadmansswitch.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Minimal client for https://resend.com/docs/api-reference/emails/send-email. Call off the main thread. */
object ResendClient {

    sealed class Result {
        data class Ok(val id: String) : Result()
        data class Err(val message: String) : Result()
    }

    fun send(
        apiKey: String,
        from: String,
        to: List<String>,
        subject: String,
        text: String,
        idempotencyKey: String? = null,
    ): Result {
        val payload = JSONObject()
            .put("from", from)
            .put("to", JSONArray(to))
            .put("subject", subject)
            .put("text", text)
            .toString()

        return try {
            val conn = (URL("https://api.resend.com/emails").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "DeadMansSwitch-Android/1.0")
                // Resend de-duplicates requests with the same key for 24h, so a retry after a
                // lost response can't send the email twice.
                if (idempotencyKey != null) setRequestProperty("Idempotency-Key", idempotencyKey)
            }
            try {
                conn.outputStream.use { it.write(payload.toByteArray()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    Result.Ok(runCatching { JSONObject(response).optString("id") }.getOrDefault(""))
                } else {
                    val msg = runCatching { JSONObject(response).optString("message") }.getOrNull()
                    Result.Err("HTTP $code: ${msg?.takeIf { it.isNotBlank() } ?: response.take(200)}")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Result.Err(e.javaClass.simpleName + ": " + (e.message ?: "network error"))
        }
    }
}
