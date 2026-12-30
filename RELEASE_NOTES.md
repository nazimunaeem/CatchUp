# CatchUp v1.0.2 — Debug Release Notes

Updated debug build of **CatchUp**: a private, on-device notification organizer and persistent reminder app.

## What's New in v1.0.2

- **Noise Shield (Weather, Facebook Reactions & Spam Filter)** — Automatically filters out social reactions (`reacted to your`, `liked your`, `রিয়াক্ট`, `লাইক দিয়েছেন`), weather forecasts (`weather`, `forecast`, `heavy rain`, `আবহাওয়া`, `তাপমাত্রা`), and system chatter—while still letting critical alerts break through (e.g., *"Exam postponed due to heavy rain"*).
- **One-Tap Easy Trainer** — Tap the thumbs-down icon on any alert in **Inbox** or open **Rules → Train** to mark items as **Junk** or **Keep**, block suggested phrases in one tap, mute noisy apps entirely, toggle quick blockers (*Social*, *Weather*, *System*), and manage muted phrases under **Mute**.
- **Active Tray Scan** — Automatically scans notifications still sitting in your tray when Notification Access connects (including earlier today before install), plus an on-demand **Scan Current Notification Tray** button in **Settings**.
- **Smart Notification Capture** — Automatically reads incoming notifications locally via `NotificationListenerService`, skipping ongoing/silent system notifications and deduplicating rapid repeats.
- **Automatic Categorization & Date Detection (English, বাংলা & Banglish)** — Detects **Exams**, **Class Updates**, **Meetings**, **Dates & Deadlines**, **Urgent Alerts**, and **Beneficial Offers** (including `% ছাড়`, `বৃত্তি`, `britti`, `char`, `class hobe na`, `pichano`, `porikkha`, `জমা`, `মিটিং`, `জরুরি`), converts Bengali digits (`০-৯`), and extracts dates and times like `কাল বিকাল ৪ টায়`, `kal sokal 10 tay`, `১৫ জানুয়ারি`, and `tomorrow 10:30 AM`.
- **Persistent Reminders Until "Got It"** — Doze-safe repeating alarms (`AlarmManager`) with **✅ Got It**, **💤 15m**, and **⏰ 1h** actions straight from the notification shade, plus reboot restoration.
- **Minimal Emoji & Colored Notifications** — Clean category emojis, accent tinting, and bold color-highlighted dates and matched keywords in both notifications and in-app alert cards.
- **Organized Agenda & Smart Rules** — Switch between **Timeline** and **By Topic** views, customize keyword rules, set per-app capture modes, and test message parsing live.
- **Quiet Hours & History** — Optional overnight pause (with critical alert override), pin-in-tray toggle, custom repeat intervals (`1m`–`1h`), sound/vibration controls, and restorable history.

## Notes for Debug Testers

- Signed with the project **debug keystore**.
- On first launch, enable **Notification Access** (*CatchUp Smart Capture*) and allow **Alert Notifications**.
- Use **Test Ping** in **Inbox** or **Settings** to immediately verify the repeating notification and **Got It / Snooze** actions.
- All notifications and rules stay strictly on your device — no login or internet connection required.

## Known Caveats

- Some OEM Android skins aggressively pause background alarms; if reminders feel delayed, set battery usage for **CatchUp** to *Unrestricted* in system app settings.
