# CatchUp

**Never miss what matters.** CatchUp reads incoming Android notifications privately on your device, organizes important updates automatically, and keeps sending persistent reminder notifications until you tap **Got It**.

## What It Catches

- 📝 **Exam Updates** — midterms, finals, quizzes, viva, hall tickets, seating & results
- 📢 **Class Updates** — postponed, rescheduled, cancelled classes & room changes
- 🤝 **Meetings** — team syncs, Zoom/Google Meet calls, interviews & appointments
- 📅 **Dates & Deadlines** — assignments, submissions, registrations & due dates
- 🚨 **Urgent Alerts** — time-critical notices requiring action
- 🎁 **Beneficial Offers** — scholarships, fee waivers, stipends, student discounts, cashback, vouchers, `% off` deals & expiring reward points

## Features

- **English, Bangla (বাংলা) & Banglish** — Understands Bengali script, Bengali digits (`০-৯`), Banglish keywords (`porikkha`, `class hobe na`, `pichano`, `joma`, `joruri`, `britti`, `char`), and local date/time phrases (`কাল সকাল ১০ টায়`, `ajke`, `kal`, `porshu`, `বিকাল ৪ টা`).
- **Persistent "Until Got It" Reminders** — Repeats unacknowledged alerts via AlarmManager (survives Doze mode and reboots) with **✅ Got It**, **💤 15m**, and **⏰ 1h** actions directly in the notification shade.
- **Minimal, Colored Notifications** — Relevant category emojis, tinted accents, and bold color-highlighted dates and keywords in collapsed and expanded notifications.
- **Organized Agenda** — View active alerts grouped by **Timeline** (*Today, Tomorrow, This Week, Upcoming*) or **By Topic**.
- **Smart On-Device Rules** — Customizable keyword rules, per-app tracking modes (*Smart Filter*, *Always Track*, *Ignore*), and a built-in **Live Message Tester** with presets.
- **In-App Updater** — Checks GitHub Releases directly from **Settings → App Updates**, previews release notes, verifies SHA-256 & package identity, and installs downloaded APKs (zero background polling).
- **Battery Efficient** — Fast synchronous pre-filtering, in-memory rule/mute/label caches, 5-minute coalesced Doze-friendly alarm windows, adaptive repeat backoff, and full overnight sleep during Quiet Hours.
- **100% Private & Local Alerts** — Notification data and rules stay strictly on your device in Room & DataStore. Internet is used only when checking or downloading app updates.
- **Flexible Controls** — Configurable repeat intervals (`1m` to `1h`), pin-in-tray toggle, sound/vibration toggles, quiet hours with critical override, and resolved history with restore.

## Permissions Required

- **Notification Access** — Lets CatchUp read incoming notifications to detect important updates.
- **Alert Notifications (`POST_NOTIFICATIONS`)** — Required on Android 13+ to send repeating reminders.
- **Boot Completed (`RECEIVE_BOOT_COMPLETED`)** — Restores pending reminder alarms after a restart.
- **Internet (`INTERNET`) & Install Packages (`REQUEST_INSTALL_PACKAGES`)** — Used only for checking, downloading, and installing app updates from GitHub Releases.

## Quick Setup

1. Install the latest debug APK from the **Releases** page (or build locally).
2. Open **CatchUp** and tap **Enable Access** → turn on **CatchUp Smart Capture**.
3. Tap **Allow Alerts** to permit reminder notifications.
4. *(Optional)* Tap **Test Ping** in Inbox or Settings to preview the persistent notification loop.

## Building Locally

Requirements: **JDK 17** and Android SDK matching `compileSdk = 37` (`minSdk = 24`).

```bash
# Restore debug keystore (if building with the repo key)
base64 --decode debug.keystore.base64 > debug.keystore

# Build the debug APK
./gradlew :app:assembleDebug

# Run unit tests
./gradlew :app:testDebugUnitTest
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## Automated Debug Releases

The workflow at `.github/workflows/release-debug-apk.yml` builds and publishes a debug APK on:

- Every push to `main` (updates the `debug-latest` pre-release)
- Every `v*` tag push (creates a versioned release, e.g., `v1.0.0`)
- Manual trigger via **Actions → Release Debug APK → Run workflow**

Each release automatically attaches the compiled APK and uses `RELEASE_NOTES.md` as the release description.
