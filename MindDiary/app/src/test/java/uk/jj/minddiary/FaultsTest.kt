// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uk.jj.minddiary.data.*
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.ui.*
import java.io.File
import java.nio.file.Files

/** Faults Mind Diary shared with a sister app, each checked the way someone would come across it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class FaultsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @org.junit.Before fun quick() = quickTaps(0)
    private val now = java.time.LocalDate.now().atTime(8, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pl = FakePlatform(now); private val nav = Nav(); private val gate = LockGate()
    private val s = Store(File(Files.createTempDirectory("fa").toFile(), "minddiary.dat"), PlainSealer()).also { it.updateSettings { x -> x.copy(onboarded = true, reduceMotion = true, theme = ThemeMode.LIGHT) } }
    private fun show() { compose.setContent { MindDiaryRoot(s, pl, gate, nav, showSplash = false) }; compose.waitForIdle() }
    private fun go(r: Route) { compose.runOnIdle { nav.go(r) }; compose.waitForIdle() }
    private fun phoneBack() { compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
    private fun close() { compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle() }
    private fun tap(tag: String) { compose.onNodeWithTag(tag).performClick(); compose.waitForIdle() }
    private fun type(tag: String, t: String) { compose.onNodeWithTag(tag).performTextInput(t); compose.waitForIdle() }
    private fun finish() { compose.waitUntil(10_000) { compose.waitForIdle(); nav.top !is Route.Write } }

    @Test fun an_entry_gets_the_time_it_was_written() { show(); go(Route.Write(Kind.QUICK)); pl.clock += 3 * 3_600_000L; type("mind", "I can't do this"); tap("save"); finish(); assertEquals(pl.clock, s.entries.value.single().time) }
    @Test fun a_feeling_typed_but_not_added_is_kept() {
        show(); go(Route.Write(Kind.RECORD)); type("situation", "At work"); tap("next"); type("thoughts", "I can't do this"); tap("next"); type("feeling_search", "Anx"); compose.onNodeWithText("Anxious").performClick(); compose.waitForIdle(); type("feeling_search", "wobbly"); tap("next"); tap("save"); finish()
        assertEquals(listOf("Anxious", "Wobbly"), s.entries.value.single().feelings.map { it.word })
    }
    private fun feared() = s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, thoughts = "They'll laugh", prediction = Prediction("They'll laugh", 70, 7, now - DAY_MS)))
    @Test fun closing_a_half_checked_prediction_asks() { feared(); show(); go(Route.Check(1)); tap("outcome_YES"); close(); assertEquals(Route.Check(1), nav.top) }
    @Test fun leaving_half_answered_questions_asks() { show(); go(Route.Questions()); repeat(3) { tap("answer_1") }; repeat(4) { phoneBack() }; assertEquals(Route.Questions(), nav.top) }
    @Test fun closing_a_half_written_card_asks() { show(); go(Route.Cards); compose.onNodeWithTag("add_card").performScrollTo(); tap("add_card"); type("card_text", "This passes"); close(); assertEquals(Route.Cards, nav.top) }
    @Test fun a_half_written_card_outlasts_a_tap_on_another() {
        s.saveCard(Card(5, "I've done this before", now)); show(); go(Route.Cards); compose.onNodeWithTag("add_card").performScrollTo(); tap("add_card"); type("card_text", "This passes"); compose.onNodeWithContentDescription("Edit").performScrollTo().performClick(); compose.waitForIdle(); compose.onNodeWithTag("card_text").assertTextContains("This passes")
    }
    @Test fun closing_a_half_written_win_asks() { show(); go(Route.Wins); type("win_text", "Went out"); close(); assertEquals(Route.Wins, nav.top) }
    @Test fun a_win_is_not_removed_by_one_tap() { s.saveWin(Win(3, now, "Went out")); show(); go(Route.Wins); compose.onNodeWithContentDescription("Remove").performScrollTo().performClick(); compose.waitForIdle(); assertEquals(1, s.wins.value.size) }
    @Test fun closing_a_changed_name_and_icon_asks() { show(); go(Route.AppIcon); compose.onNodeWithText("Notes").performScrollTo().performClick(); close(); assertEquals(Route.AppIcon, nav.top) }
    @Test fun coming_back_the_next_day_shows_that_day() { s.saveMood(Mood(1, now, 6)); show(); compose.onNodeWithTag("log_mood").assertDoesNotExist(); val a = compose.activityRule.scenario; a.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); pl.clock += DAY_MS; a.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); compose.waitForIdle(); compose.onNodeWithTag("log_mood").assertExists() }
    @Test fun a_new_day_can_be_rated_with_the_app_left_open() { s.saveMood(Mood(1, now, 6)); show(); compose.onNodeWithTag("log_mood").assertDoesNotExist(); pl.clock += DAY_MS; compose.runOnIdle { s.updateSettings { it.copy(name = "Sam") } }; compose.waitForIdle(); compose.onNodeWithTag("log_mood").assertExists() }
}

/** The app itself, as Android runs it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [29, 35], application = MindDiaryApp::class)
class FaultsPhoneTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<MindDiaryApp>()
    private fun navOf(a: MainActivity): Nav = runCatching { MainActivity::class.java.getDeclaredMethod("getNav").apply { isAccessible = true }.invoke(a) as Nav }.getOrElse { MainActivity::class.java.getDeclaredField("nav").apply { isAccessible = true }.get(a) as Nav }
    private fun ready() { Store::class.java.getDeclaredField("sealer").apply { isAccessible = true }.set(app.store, null); app.store.updateSettings { it.copy(onboarded = true, reduceMotion = true) } }
    private fun open() = Robolectric.buildActivity(MainActivity::class.java, Intent(app, MainActivity::class.java).putExtra(Reminders.EXTRA_OPEN, "none"))
    private fun write(a: MainActivity) { compose.runOnIdle { navOf(a).go(Route.Write(Kind.QUICK)) }; compose.onNodeWithTag("mind").performTextInput("I can't do this"); compose.waitForIdle() }

    @Test fun a_change_of_text_size_keeps_a_half_written_entry() { ready(); val c = open().setup(); write(c.get()); c.recreate(); compose.waitForIdle(); assertEquals(Route.Write(Kind.QUICK), navOf(c.get()).top); compose.onNodeWithTag("mind").assertTextContains("I can't do this") }
    @Test fun android_closing_the_app_keeps_a_half_written_entry() {
        ready(); val c = open().setup(); write(c.get()); val b = android.os.Bundle(); c.saveInstanceState(b).pause().stop(); val e = open().create(b).start().postCreate(b).resume().visible(); compose.waitForIdle(); assertEquals(Route.Write(Kind.QUICK), navOf(e.get()).top)
    }
    @Test fun a_reminder_never_wipes_a_half_written_win() {
        ready(); val c = open().setup(); compose.runOnIdle { navOf(c.get()).go(Route.Wins) }; compose.onNodeWithTag("win_text").performTextInput("Went out"); compose.waitForIdle(); c.newIntent(Intent(app, MainActivity::class.java).putExtra(Reminders.EXTRA_OPEN, Reminders.OPEN_MEASURE)); compose.waitForIdle(); assertEquals(Route.Wins, navOf(c.get()).top); compose.onNodeWithTag("win_text").assertTextContains("Went out")
    }
    @Test fun a_reminder_opens_its_page_when_nothing_would_be_lost() { ready(); val c = open().setup(); compose.runOnIdle { navOf(c.get()).go(Route.Write(Kind.QUICK)) }; compose.waitForIdle(); c.newIntent(Intent(app, MainActivity::class.java).putExtra(Reminders.EXTRA_OPEN, Reminders.OPEN_MEASURE)); compose.waitForIdle(); assertEquals(Route.Measures, navOf(c.get()).top) }
}
