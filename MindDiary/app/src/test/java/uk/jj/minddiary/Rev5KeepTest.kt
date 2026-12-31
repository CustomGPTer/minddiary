// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.ReminderSettings
import uk.jj.minddiary.logic.ReminderRules
import uk.jj.minddiary.ui.Nav
import uk.jj.minddiary.ui.Route
import java.time.Instant
import java.time.ZoneId

/** Reminders that are due but not yet delivered, and the widget tapped while something's half written. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 31, 35])
class Rev5KeepTest {
    private val app get() = ApplicationProvider.getApplicationContext<MindDiaryApp>()
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
    private val notes get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private fun ago(m: Int) = (System.currentTimeMillis() / 60_000L - m) * 60_000L
    private fun minute(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }
    private fun daily(t: Long) { shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS"); app.store.updateSettings { it.copy(onboarded = true, reminders = ReminderSettings(daily = true, dailyMinute = minute(t), quietStart = 0, quietEnd = 0)) } }
    private fun booked(t: Long) = app.getSharedPreferences("alarms", 0).edit().putLong("DAILY", t).commit()
    private fun ring() = ReminderReceiver().onReceive(app, Intent(app, ReminderReceiver::class.java).putExtra("kind", "DAILY"))
    private fun clear() = app.getSystemService(NotificationManager::class.java).cancelAll()

    @Test fun openingTheAppDoesntLoseAReminderThatsOnItsWay() {
        daily(ago(3)); Reminders.scheduleAll(app); assertEquals(2, alarms.size)
        booked(ago(3)); val before = alarms.map { it.triggerAtTime }
        Reminders.scheduleAll(app); assertEquals(before, alarms.map { it.triggerAtTime }); assertEquals(0, notes.size())
        ring(); assertEquals("shown", 1, notes.size()); clear(); ring(); assertEquals("twice", 0, notes.size())
        assertTrue(alarms.all { it.triggerAtTime > System.currentTimeMillis() + 3_600_000L }); assertEquals(2, alarms.size)
    }

    @Test fun oneMissedWhileThePhoneRestartedIsShown() {
        daily(ago(12)); booked(ago(12)); Reminders.scheduleAll(app); assertEquals(1, notes.size()); assertEquals(2, alarms.size); clear()
        booked(ago(300)); Reminders.scheduleAll(app); booked(ago(20)); Reminders.scheduleAll(app); assertEquals(0, notes.size())
    }

    @Test fun turningOneOnAfterItsTimeDoesntRingToday() { daily(ago(5)); Reminders.scheduleAll(app); assertEquals(0, notes.size()); assertTrue(alarms.all { it.triggerAtTime > System.currentTimeMillis() }) }

    @Test fun aFewMinutesLateIsStillOnTime() { assertEquals(1319, ReminderRules.minuteFor(1326, 1319)); assertEquals(1400, ReminderRules.minuteFor(1400, 1319)) }
}
