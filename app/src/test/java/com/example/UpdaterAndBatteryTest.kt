package com.example

import com.example.notifications.ReminderScheduler
import com.example.updater.AppUpdater
import com.example.updater.UpdateVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterAndBatteryTest {

    @Test
    fun `version comparator handles v prefixes and multi-digit segments`() {
        assertTrue(UpdateVersionComparator.compare("v1.0.3", "1.0.2") > 0)
        assertTrue(UpdateVersionComparator.compare("v1.10.0", "1.9.9") > 0)
        assertEquals(0, UpdateVersionComparator.compare("v1.0.3", "1.0.3"))
        assertTrue(UpdateVersionComparator.compare("1.0.2", "v1.0.3") < 0)
        assertTrue(UpdateVersionComparator.compare("debug-latest", "1.0.3") < 0)
    }

    @Test
    fun `normalize repo accepts owner repo and github urls only`() {
        assertEquals("alice/CatchUp", AppUpdater.normalizeRepo("alice/CatchUp"))
        assertEquals("alice/CatchUp", AppUpdater.normalizeRepo("https://github.com/alice/CatchUp"))
        assertEquals("alice/CatchUp", AppUpdater.normalizeRepo("https://github.com/alice/CatchUp.git"))
        assertNull(AppUpdater.normalizeRepo("just-a-name"))
        assertNull(AppUpdater.normalizeRepo("https://evil.example.com/a/b/../../c"))
    }

    @Test
    fun `allowed https url enforces scheme and github host allowlist`() {
        assertTrue(AppUpdater.isAllowedHttpsUrl("https://api.github.com/repos/a/b/releases/latest"))
        assertTrue(AppUpdater.isAllowedHttpsUrl("https://objects.githubusercontent.com/some/app.apk"))
        assertTrue(AppUpdater.isAllowedHttpsUrl("https://github.com/a/b/releases/download/v1.0.3/CatchUp.apk"))
        assertFalse(AppUpdater.isAllowedHttpsUrl("http://github.com/a/b/releases/download/v1.0.3/CatchUp.apk"))
        assertFalse(AppUpdater.isAllowedHttpsUrl("https://evil.com/CatchUp.apk"))
        assertFalse(AppUpdater.isAllowedHttpsUrl("https://github.com.evil.com/CatchUp.apk"))
    }

    @Test
    fun `adaptive backoff stretches non critical alerts but preserves critical`() {
        assertEquals(10, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 2, isCritical = false, adaptiveBackoffEnabled = true))
        assertEquals(15, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 4, isCritical = false, adaptiveBackoffEnabled = true))
        assertEquals(20, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 7, isCritical = false, adaptiveBackoffEnabled = true))
        assertEquals(30, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 12, isCritical = false, adaptiveBackoffEnabled = true))
        assertEquals(60, ReminderScheduler.computeAdaptiveIntervalMinutes(30, remindCount = 12, isCritical = false, adaptiveBackoffEnabled = true))
        // Critical alerts never back off
        assertEquals(10, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 15, isCritical = true, adaptiveBackoffEnabled = true))
        // Disabled toggle never backs off
        assertEquals(10, ReminderScheduler.computeAdaptiveIntervalMinutes(10, remindCount = 15, isCritical = false, adaptiveBackoffEnabled = false))
    }

    @Test
    fun `align trigger coalesces non critical alerts to 5 minute boundary`() {
        val oneMin = 60_000L
        val raw = 12L * oneMin + 30_000L // 12m30s
        val aligned = ReminderScheduler.alignTriggerMillis(
            rawTriggerAtMillis = raw,
            intervalMinutes = 10,
            batterySaverEnabled = true,
            isCritical = false,
        )
        assertEquals(15L * oneMin, aligned)

        // Critical alerts stay exact
        assertEquals(
            raw,
            ReminderScheduler.alignTriggerMillis(
                rawTriggerAtMillis = raw,
                intervalMinutes = 10,
                batterySaverEnabled = true,
                isCritical = true,
            ),
        )
    }
}
