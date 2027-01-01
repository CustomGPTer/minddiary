// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uk.jj.minddiary.data.*
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Emergency
import uk.jj.minddiary.logic.Help
import uk.jj.minddiary.logic.ReminderRules
import uk.jj.minddiary.ui.*
import java.io.File
import java.nio.file.Files

/** What 1.0.4 added or changed, beyond the faults in FaultsTest. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class FixesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @org.junit.Before fun quick() = quickTaps(0)
    private val now = java.time.LocalDate.now().atTime(8, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pl = FakePlatform(now); private val dir = Files.createTempDirectory("fx").toFile(); private val gate = LockGate()
    private class Shift : Sealer { override fun seal(plain: ByteArray) = plain.map { (it + 1).toByte() }.toByteArray(); override fun open(sealed: ByteArray) = sealed.map { (it - 1).toByte() }.toByteArray() }
    private val s = Store(File(dir, "minddiary.dat"), Shift()).also { it.updateSettings { x -> x.copy(onboarded = true, reduceMotion = true, theme = ThemeMode.LIGHT) } }
    private val shownNav = androidx.compose.runtime.mutableStateOf(Nav())
    private var nav: Nav get() = shownNav.value; set(v) { shownNav.value = v }
    private fun show(p: Platform = pl) { compose.setContent { androidx.compose.runtime.key(shownNav.value) { MindDiaryRoot(s, p, gate, shownNav.value, showSplash = false) } }; compose.waitForIdle() }
    private fun go(r: Route) { compose.runOnIdle { nav.go(r) }; compose.waitForIdle() }
    private fun phoneBack() { compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
    private fun close() { compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle() }
    private fun press(t: String) { compose.onNodeWithText(t).performClick(); compose.waitForIdle() }
    private fun tap(tag: String) { compose.onNodeWithTag(tag).performClick(); compose.waitForIdle() }
    private fun scrollTap(tag: String) { compose.onNodeWithTag(tag).performScrollTo(); tap(tag) }
    private fun type(tag: String, t: String) { compose.onNodeWithTag(tag).performTextInput(t); compose.waitForIdle() }
    private fun shown(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(n: String) { compose.waitForIdle(); compose.onAllNodes(isRoot()).let { r -> r[r.fetchSemanticsNodes().size - 1] }.captureRoboImage("build/shots/fx_$n.png") }
    private fun finish() { compose.waitUntil(10_000) { compose.waitForIdle(); nav.top !is Route.Write } }
    /** As if Android had closed the app and opened it again. */
    private fun reopened(): Nav { val text = nav.pack()!!; s.keepDraft(text); assertFalse(File(dir, "minddiary.dat.draft").readText().contains("screens")); val n = Nav(); n.unpack(s.takeDraft()!!); assertNull("only once", s.takeDraft()); nav = n; compose.waitForIdle(); return n }

    @Test fun a_deep_dive_outlasts_android_closing_the_app() {
        show(); go(Route.Write(Kind.DEEP)); type("situation", "Called in \"at 4\"\nno reason"); press("Yesterday"); val y = pl.clock - DAY_MS; tap("next"); type("thoughts", "I'll be sacked. Everyone knows."); tap("next"); type("feeling_search", "Anx"); press("Anxious"); tap("next"); tap("next"); compose.onNodeWithTag("trap_fortune").performScrollTo(); tap("trap_fortune"); tap("next")
        compose.onNodeWithTag("for").performScrollTo(); type("for", "She was short"); val n = reopened(); assertEquals(Route.Write(Kind.DEEP), n.top); assertTrue(n.unsaved); assertTrue(shown("Step 6 of 9")); compose.onNodeWithTag("for").assertTextContains("She was short"); tap("next"); type("balanced", "It may be fine"); tap("next"); tap("next"); tap("save"); finish()
        val e = s.entries.value.single(); assertEquals("Called in \"at 4\"\nno reason", e.situation); assertEquals(listOf("Anxious"), e.feelings.map { it.word }); assertEquals(listOf("fortune"), e.traps); assertEquals(listOf("She was short"), e.evidenceFor); assertTrue("the day that was chosen", kotlin.math.abs(e.time - y) < 2 * 3_600_000L); assertFalse(nav.unsaved)
    }
    @Test fun half_answered_questions_outlast_it_too() { show(); go(Route.Questions()); repeat(5) { tap("answer_1") }; reopened(); assertTrue(shown("6 of 10")); phoneBack(); assertTrue(shown("5 of 10")); repeat(5) { phoneBack() }; press("Leave"); assertEquals(Route.Tabs, nav.top); assertTrue(s.measures.value.isEmpty()) }
    @Test fun an_edit_outlasts_it_and_keeps_its_time() { s.saveEntry(Entry(7, now - DAY_MS, Kind.QUICK, thoughts = "Old")); show(); go(Route.Detail(7)); go(Route.Write(Kind.QUICK, editId = 7)); type("mind", "er"); pl.clock += 3_600_000; assertEquals(listOf(Route.Tabs, Route.Detail(7), Route.Write(Kind.QUICK, editId = 7)), reopened().stack.toList()); tap("save"); finish(); val e = s.entries.value.single(); assertTrue(e.thoughts.contains("er")); assertEquals(now - DAY_MS, e.time) }
    @Test fun nothing_is_kept_when_there_is_nothing_to_lose() { show(); go(Route.Write(Kind.QUICK)); assertNull(nav.pack()); s.keepDraft("x"); s.clearAll(); assertNull(s.takeDraft()); val n = Nav(); n.unpack("rubbish"); n.unpack("{\"version\":1,\"screens\":[]}"); assertEquals(1, n.stack.size) }

    @Test fun an_entry_keeps_the_time_it_was_begun() { show(); go(Route.Write(Kind.QUICK)); pl.clock += 600_000; type("mind", "I can't"); val begun = pl.clock; pl.clock += 1_800_000; type("mind", "do this"); tap("save"); finish(); assertEquals(begun, s.entries.value.single().time) }
    @Test fun a_search_is_not_taken_for_a_feeling_and_a_thought_is_kept_as_one() {
        show(); go(Route.Write(Kind.RECORD)); type("situation", "At work"); tap("next"); type("thoughts", "I can't"); tap("next"); compose.onNodeWithTag("next").assertIsNotEnabled(); type("feeling_search", "wobbly"); compose.onNodeWithTag("next").assertIsEnabled(); tap("next"); phoneBack(); type("feeling_search", "sa"); tap("next"); phoneBack(); compose.onNodeWithTag("feeling_search").performTextReplacement("I feel like everyone hates me"); compose.waitForIdle(); tap("next"); tap("save"); finish()
        val e = s.entries.value.single(); assertEquals(listOf("Wobbly"), e.feelings.map { it.word }); assertTrue(e.thoughts, e.thoughts.startsWith("I can't") && e.thoughts.contains("Everyone hates me"))
    }
    @Test fun a_checked_prediction_can_be_put_right() {
        s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, thoughts = "They'll laugh", prediction = Prediction("They'll laugh", 70, 7, now - DAY_MS, Outcome.YES, 9, 2, "Awful", now - 5000))); show(); go(Route.Detail(1)); compose.onNodeWithTag("recheck").performScrollTo(); shot("recheck"); tap("recheck"); close(); assertEquals("nothing changed, nothing asked", Route.Detail(1), nav.top); scrollTap("recheck"); tap("outcome_NO"); tap("save"); assertEquals(Route.Detail(1), nav.top)
        val p = s.entries.value.single().prediction!!; assertEquals(Outcome.NO, p.outcome); assertNull(p.actualBadness); assertEquals(now - 5000, p.checkedAt)
    }
    @Test fun a_rating_and_a_questionnaire_can_be_removed() {
        s.saveMood(Mood(1, now, 6)); s.saveMeasures(listOf(Measure(2, now, "phq9", List(9) { 1 }, 1), Measure(3, now, "gad7", List(7) { 1 }))); show(); shot("mood"); tap("remove_mood"); assertTrue(s.moods.value.isEmpty()); compose.onNodeWithTag("log_mood").assertExists(); tap("log_mood"); assertEquals(1, s.moods.value.size)
        go(Route.Measures); compose.onNodeWithTag("remove_gad7").performScrollTo(); shot("measures"); tap("remove_gad7"); shot("remove"); press("Keep it"); assertEquals(2, s.measures.value.size); tap("remove_gad7"); compose.onAllNodesWithText("Remove").onLast().performClick(); compose.waitForIdle(); assertEquals(listOf("phq9"), s.measures.value.map { it.kind })
    }
    @Test fun reminders_say_when_android_holds_them_back() {
        s.updateSettings { it.copy(reminders = it.reminders.copy(daily = true)) }; val p = object : Platform by pl { override fun reminderAllowed(kind: ReminderRules.Kind) = kind != ReminderRules.Kind.DAILY }; show(p); go(Route.Reminders); compose.onNodeWithTag("reminders_blocked").assertExists(); shot("blocked"); compose.runOnIdle { s.updateSettings { it.copy(reminders = it.reminders.copy(daily = false, checks = true)) } }; compose.waitForIdle(); compose.onNodeWithTag("reminders_blocked").assertDoesNotExist()
    }
    @Test fun a_card_can_be_left_or_kept() {
        s.saveCard(Card(5, "I've done this before", now)); show(); go(Route.Cards); scrollTap("edit_card"); type("card_text", "!"); shot("card"); close(); press("Stay"); reopened(); compose.onNodeWithTag("card_text").assertTextContains("I've done this before", substring = true); scrollTap("card_save"); assertTrue(s.cards.value.single().text.contains("!")); assertEquals(5L, s.cards.value.single().id); close(); assertEquals(Route.Tabs, nav.top)
    }
    @Test fun touches_and_questions_never_get_past_the_lock() {
        s.updateSettings { it.copy(lockEnabled = true, pinSalt = "AAAAAAAAAAAAAAAAAAAAAA==", pinHash = "AAAAAAAAAAAAAAAAAAAAAA==") }; s.saveWin(Win(3, now, "Went out")); show(); go(Route.Wins); type("win_text", "More"); close(); assertTrue(shown("Leave without saving?")); compose.runOnIdle { gate.locked = true }; compose.waitForIdle(); assertFalse(shown("Leave without saving?")); assertFalse(shown("Went out")); val h = compose.activity.window.decorView; for (y in 40 until h.height step 80) compose.onAllNodes(isRoot())[0].performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, y.toFloat().coerceAtMost(height - 2f))) }; compose.waitForIdle(); assertEquals(Route.Wins, nav.top); assertEquals(1, s.wins.value.size); assertTrue(gate.locked)
    }
    @Test fun outside_the_uk_the_local_emergency_number_shows() {
        mapOf("GB" to "999", "" to "999", "US" to "911", "PE" to "106", "AU" to "000", "FR" to "112", "XX" to "112").forEach { (k, v) -> assertEquals(k, v, Emergency.numberFor(k)) }; assertEquals(Help.lines, Help.linesFor("GB")); assertEquals(listOf("911", "116123", "111", "85258"), Help.linesFor("US").map { it.number })
        val us = object : Platform by pl { override val country = "US" }; show(us); go(Route.Help); shot("help_us"); press("911"); assertEquals("911", pl.dialled.last()); assertFalse(shown("999"))
    }
}
