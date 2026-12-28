# CatchUp v1.0.0 — Debug Release Notes

First debug build of **CatchUp**: a private, on-device notification organizer and persistent reminder app.

## Highlights

- **Smart Notification Capture** — Automatically reads incoming notifications locally via `NotificationListenerService`, skipping ongoing/silent system notifications and deduplicating rapid repeats.
- **Automatic Categorization & Date Detection** — Detects **Exams**, **Class Updates**, **Meetings**, **Dates & Deadlines**, **Urgent Alerts**, and **Beneficial Offers** (scholarships, fee waivers, discounts, cashback, vouchers, `% off` deals, and expiring rewards), extracting relative dates (`today`, `tomorrow`, weekdays), calendar dates, and times.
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
