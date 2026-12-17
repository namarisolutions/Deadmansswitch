# Dead Man's Switch (Android)

Check in once a day. If you don't, the app sends **one email to two recipients** via [Resend](https://resend.com), then disarms.

## How it works
- **Arm** the switch → a deadline is set `interval` hours from now (default 24).
- Tap **I'm OK** (in the app, or on the reminder notification) to push the deadline out another `interval` hours.
- A reminder notification appears `reminder` hours before the deadline (default 2).
- A background job (WorkManager) checks roughly every 15 minutes. Once the deadline has passed it
  POSTs to `https://api.resend.com/emails` with both recipients in `to`. On success the switch disarms
  and you get a "fired" notification. On failure (e.g. no network) it retries on the next run,
  using an `Idempotency-Key` so the email is never sent twice.
- The schedule survives reboots.

## Setup
1. In Resend: verify a sending domain and create an API key (a "Sending access" key is enough).
   `onboarding@resend.dev` only delivers to your own Resend account address, so use your domain for real recipients.
2. Install the app, fill in API key, From, both recipients, subject and message.
3. Tap **Send test email** to confirm delivery, then **Arm switch**.
4. Tap **Disable battery optimization** and set the app to *Unrestricted*. Some vendors
   (Samsung, Xiaomi, OnePlus, Huawei) kill background jobs aggressively — see https://dontkillmyapp.com.

## Build
Open in Android Studio, or:
```
./gradlew assembleDebug        # needs JDK 17–21 and an Android SDK (ANDROID_HOME or local.properties)
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Caveats
- Timing is approximate: Android may delay background work by up to ~15 min (longer in deep Doze).
- The email can only go out while the phone is on and has had network at some point after the deadline.
  If the phone is destroyed or permanently offline, nothing is sent — for that you'd need a server-side switch.
- The API key is stored in the app's private storage (not backed up).
