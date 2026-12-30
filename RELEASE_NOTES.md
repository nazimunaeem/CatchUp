# CatchUp v1.0.3 — Debug Release Notes

Updated debug build of **CatchUp**: a private, battery-friendly, on-device notification organizer and persistent reminder app.

## What's New in v1.0.3

- **In-App Updater (GitHub Releases)** — Check for new releases, read release notes, download the APK with live progress, verify its SHA-256 digest and package identity, and install straight from **Settings → App Updates**. Builds from GitHub Actions automatically know their release repository; you can also edit `owner/repo` anytime. Zero background polling — checks run only on tap, or optionally once per day on app open.
- **Major Battery Efficiency Upgrades**:
  - **Smart Battery Saver (Windowed & Coalesced Alarms)** — Groups non-critical reminders into 5-minute Doze-friendly windows so multiple pending alerts share a single wake-up.
  - **Adaptive Repeat Backoff** — Gradually slows non-critical repeats after 3 ignored pings (up to 1 hour) while keeping critical exams & deadlines sharp.
  - **Quiet Hours Deep Sleep** — Sleeps straight until morning instead of waking every few minutes overnight.
  - **Fast Local Pre-Filtering & Caching** — Caches keyword rules, muted phrases, ignored apps, and app labels in memory, skipping live progress bars, media controls, and ignored apps before touching the database.
  - **Alarm Leak Fix** — Muting an app now properly cancels any scheduled reminders and tray notifications for that app.
  - **System Battery Row** — Check your optimization status and jump straight to system battery settings from **Settings → Battery Efficiency**.

## Previous Highlights (v1.0.0 – v1.0.2)

- **Noise Shield & One-Tap Easy Trainer** — Automatically filters social reactions, weather forecasts, and system chatter while letting critical alerts (e.g., *"Exam postponed due to heavy rain"*) break through, with one-tap **Junk / Keep** training in **Inbox** and **Rules → Train**.
- **Active Tray Scan** — Scans notifications still in your tray on connect and on demand from **Settings**.
- **English, বাংলা & Banglish Detection** — Automatic categorization for **Exams**, **Class Updates**, **Meetings**, **Dates & Deadlines**, **Urgent Alerts**, and **Beneficial Offers**, with Bengali digit normalization (`০-৯`) and local date/time extraction.
- **Persistent Reminders Until "Got It"** — Repeating notifications with **✅ Got It**, **💤 15m**, and **⏰ 1h** actions, quiet hours override, and reboot restoration.

## Notes for Debug Testers

- Signed with the project **debug keystore**.
- On Android 8+, you'll be asked once to allow **CatchUp** to install updates when installing the first downloaded APK.
- When **Auto-check on app open** is off (default), CatchUp uses zero internet unless you tap **Check for Updates**.

## Known Caveats

- Some OEM Android skins aggressively pause background alarms; if reminders feel delayed, open **Settings → Battery Efficiency → Battery** and set **CatchUp** to *Unrestricted*.
