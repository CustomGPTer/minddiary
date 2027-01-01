// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uk.jj.minddiary.data.*
import uk.jj.minddiary.logic.*
import uk.jj.minddiary.ui.*
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private class P10 : Sealer {
    override fun seal(plain: ByteArray) = plain
    override fun open(sealed: ByteArray) = sealed
}

private val zone: ZoneId = ZoneId.systemDefault()
private const val MIN = 60_000L
private const val HOUR = 60 * MIN
private val NOW = LocalDateTime.of(LocalDate.now().minusDays(2), java.time.LocalTime.of(20, 0)).atZone(zone).toInstant().toEpochMilli()

private fun diary(onboarded: Boolean = true, file: File = File(Files.createTempDirectory("r4").toFile(), "minddiary.dat")) =
    Store(file, P10()).also { s -> if (onboarded) s.updateSettings { it.copy(onboarded = true, reduceMotion = true, theme = ThemeMode.LIGHT) } }

private class Phone(var clock: Long) : Platform by FakePlatform(clock) { override fun now() = clock }

/** Reminders and files: the parts that work outside the app's own screens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 31, 35])
class Rev5OutsideTest {
    private val app get() = ApplicationProvider.getApplicationContext<MindDiaryApp>()
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test fun backupNamesWorkInAnyAlphabet() {
        val d = LocalDate.of(2026, 12, 31)
        assertEquals("Дневник-backup-2026-12-31.dat", BackupCrypto.fileName("Дневник", d))
        assertEquals("My-Journal-backup-2026-12-31.dat", BackupCrypto.fileName("My Journal", d))
        assertFalse(BackupCrypto.fileName("🌿", d).startsWith("-"))
    }

    @Test fun remindersHaveASecondChanceToBeOnTime() {
        app.store.updateSettings { it.copy(onboarded = true, reminders = ReminderSettings(daily = true)) }
        Reminders.scheduleAll(app); Reminders.scheduleAll(app)
        assertEquals(2, alarms.size); assertEquals(1, alarms.map { it.triggerAtTime }.toSet().size)
        app.store.updateSettings { it.copy(reminders = ReminderSettings()) }; Reminders.scheduleAll(app); assertEquals(0, alarms.size)
    }

    @Test fun aDiaryThatCantBeReadIsKeptOnceAndGoesWithEverythingElse() {
        val f = File(Files.createTempDirectory("r4").toFile(), "minddiary.dat").apply { writeBytes("Eabc".toByteArray()) }
        val s = Store(f, P10()); repeat(3) { Thread.sleep(3); s.retryOpen() }; assertTrue(s.openFailed.value)
        fun copies() = f.parentFile!!.listFiles()!!.count { ".unreadable-" in it.name }
        assertEquals(1, copies()); s.startAfresh(); assertTrue(copies() >= 1); s.clearAll(); s.flush(); assertEquals(0, copies())
    }

    @Test fun notificationsTurnedOffInThePhoneAreNoticed() {
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)); shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS"); n.setNotificationsEnabled(false)
        val a = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val p = MainActivity::class.java.getDeclaredField("platform").apply { isAccessible = true }.get(a) as Platform
        var ok: Boolean? = null; p.requestNotifications { ok = it }; assertEquals(false, ok)
        n.setNotificationsEnabled(true); p.requestNotifications { ok = it }; assertEquals(true, ok)
    }
}

/** Going back, screen readers, the day changing, and places where writing could be lost. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-xhdpi", sdk = [30, 35])
class Rev5InsideTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @org.junit.Before fun quick() = quickTaps(0)
    private val now = NOW

    private fun show(s: Store, nav: Nav = Nav(), phone: Platform = Phone(now), gate: LockGate = LockGate()) {
        compose.mainClock.autoAdvance = false
        compose.setContent { MindDiaryRoot(s, phone, gate, nav, showSplash = false) }
        settle()
    }
    private fun settle(ms: Long = 1500) { compose.waitForIdle(); repeat(3) { compose.mainClock.advanceTimeByFrame() }; compose.waitForIdle(); compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }
    private fun back() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; settle() }
    private fun go(nav: Nav, r: Route) { compose.runOnUiThread { nav.go(r) }; settle() }
    private fun type(tag: String, t: String) { compose.onNodeWithTag(tag).performTextInput(t); settle(300) }
    private fun leave() { settle(); compose.onNodeWithText("Leave without saving?").assertExists(); compose.onNodeWithText("Leave").performClick(); settle() }
    private fun away(phone: Phone, ms: Long) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED); compose.mainClock.advanceTimeBy(ms); phone.clock += ms
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED); settle()
    }

    @Test fun backGoesBackAStepInSetup() {
        val s = diary(false); show(s)
        compose.onNodeWithTag("begin").performClick(); settle(); compose.onNodeWithTag("continue").performClick(); settle(); compose.onNodeWithText("When to write").assertExists()
        back(); assertFalse("closed", compose.activity.isFinishing); compose.onNodeWithText("It's not just what happens").assertExists()
        back(); compose.onNodeWithTag("begin").assertExists()
    }

    @Test fun nothingTypedClosesStraightAway() {
        val nav = Nav(); val s = diary(); s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, thoughts = "x", prediction = Prediction("I'll freeze", 70, 7, now - HOUR))); show(s, nav)
        for (r in listOf(Route.Cards, Route.Wins, Route.Check(1), Route.Report, Route.Questions())) { go(nav, r); back(); assertEquals("$r", Route.Tabs, nav.top) }
    }

    @Test fun whatsTypedAsksBeforeItsLost() {
        val nav = Nav(); val s = diary(); s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, thoughts = "x", prediction = Prediction("I'll freeze", 70, 7, now - HOUR))); show(s, nav)
        go(nav, Route.Cards); compose.onNodeWithTag("add_card").performClick(); settle(); type("card_text", "I've got through this before"); back(); leave()
        go(nav, Route.Wins); type("win_text", "Rang the dentist"); back(); compose.onNodeWithText("Stay").performClick(); settle(); compose.onNodeWithText("Rang the dentist").assertExists(); back(); leave()
        go(nav, Route.Check(1)); compose.onNode(hasSetTextAction()).performTextInput("It was fine"); settle(300); back(); leave()
        go(nav, Route.Report); type("report_questions", "Sleep"); back(); leave()
        assertEquals(Route.Tabs, nav.top); assertEquals(0, s.cards.value.size + s.wins.value.size)
    }

    @Test fun everySwitchHasItsName() {
        val nav = Nav(); val s = diary(); s.updateSettings { it.copy(measuresOn = true) }; nav.go(Route.Settings); show(s, nav)
        for (t in listOf("Reduce motion", "App lock", "Screen privacy")) compose.onNode(isToggleable() and hasText(t)).assertExists()
        go(nav, Route.Reminders); for (t in listOf("Daily moment", "Prediction check-ins", "Weekly questions")) compose.onNode(isToggleable() and hasText(t)).assertExists()
        go(nav, Route.Report); for (t in listOf("Include situations", "Include quick thoughts")) compose.onNode(isToggleable() and hasText(t)).assertExists()
        go(nav, Route.Cards); compose.onNode(isToggleable() and hasText("Add balanced thoughts automatically")).assertExists()
    }

    @Test fun whatsChosenCanBeHeard() {
        val nav = Nav(); val s = diary(); s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, thoughts = "x", prediction = Prediction("I'll freeze", 70, 7, now - HOUR))); show(s, nav)
        compose.onNode(hasText("Today") and isSelected() and hasClickAction()).assertExists()
        go(nav, Route.Settings); compose.onNode(hasText("Light") and isSelected()).assertExists(); compose.onNode(hasText("Dark") and isNotSelected()).assertExists()
        go(nav, Route.Check(1)); compose.onNodeWithTag("outcome_NO").assertIsNotSelected().performClick(); settle(); compose.onNodeWithTag("outcome_NO").assertIsSelected()
    }

    @Test fun theNextDayStartsAfresh() {
        val s = diary(); val phone = Phone(now); s.saveMood(Mood(1, now - HOUR, 6)); show(s, phone = phone)
        compose.onNodeWithTag("log_mood").assertDoesNotExist(); compose.onNodeWithText("Good evening", substring = true).assertExists()
        away(phone, 13 * HOUR)
        compose.onNodeWithTag("log_mood").assertExists(); compose.onNodeWithText("Good morning", substring = true).assertExists()
    }

    @Test fun justNowStaysJustNow() {
        val nav = Nav(); val s = diary(); val phone = Phone(now); nav.go(Route.Write(Kind.RECORD)); show(s, nav, phone)
        type("situation", "At work"); away(phone, 5 * MIN); compose.onNodeWithTag("next").performClick(); settle(); back()
        compose.onNode(hasText("Just now") and hasClickAction()).assertExists()
        compose.onNode(hasText("Just now") and isSelected()).assertExists()
    }

    @Test fun anEntryLeftOpenIsDatedWhenItsWritten() {
        val nav = Nav(); val s = diary(); val phone = Phone(now); nav.go(Route.Write(Kind.QUICK)); show(s, nav, phone)
        away(phone, 13 * HOUR); type("mind", "I can't do this"); compose.onNodeWithTag("save").performClick(); Thread.sleep(300); settle()
        assertEquals(phone.clock, s.entries.value.single().time)
    }
}
