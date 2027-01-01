// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Feeling
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Measure
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Prediction
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.data.ThemeMode
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.ui.LockGate
import uk.jj.minddiary.ui.MindDiaryRoot
import uk.jj.minddiary.ui.Nav
import uk.jj.minddiary.ui.Platform
import uk.jj.minddiary.ui.Route
import java.io.File
import java.nio.file.Files

class FakePlatform(var clock: Long) : Platform {
    val dialled = mutableListOf<String>()
    val urls = mutableListOf<String>()
    override fun dial(number: String) { dialled += number }
    override fun text(number: String, body: String) { dialled += "sms:$number" }
    override fun openUrl(url: String) { urls += url }
    override fun applyLauncher(icon: String, name: String) {}
    override fun canUseBiometric() = false
    override fun askBiometric(onSuccess: () -> Unit) {}
    override fun toast(text: String) {}
    override fun now() = clock
    override val versionName = "0.1.0"
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class ScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @org.junit.Before fun quick() = quickTaps(0)

    private val out = "build/shots"
    private val now = java.time.LocalDate.now().atTime(19, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun store(onboarded: Boolean = true, seed: Boolean = true, theme: ThemeMode = ThemeMode.LIGHT, reduce: Boolean = true): Store {
        val f = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")
        val s = Store(f, PlainSealer())
        s.updateSettings { it.copy(onboarded = onboarded, theme = theme, reduceMotion = reduce, name = if (onboarded) "Jon" else "") }
        if (seed) seed(s)
        return s
    }

    private fun seed(s: Store) {
        s.saveEntry(Entry(1, now - 2 * 3_600_000, Kind.DEEP, situation = "Manager asked to see me at 4pm, no reason given.", where = listOf("Work"),
            thoughts = "I've done something wrong. I'm going to get a warning.", hotThought = "I'm going to get a warning",
            beliefBefore = 85, beliefAfter = 35,
            feelings = listOf(Feeling("Anxious", "fearful", 8, 4), Feeling("Ashamed", "sad", 6, 3)),
            body = listOf("chest", "stomach"), sensations = listOf("Tight", "Butterflies"), urges = listOf("Avoid it"),
            traps = listOf("fortune", "catastrophe"), evidenceFor = listOf("She didn't say why"),
            evidenceAgainst = listOf("My last review was good", "She often has catch-ups with no warning"),
            balanced = "It's possible it's a normal catch-up. Even if there's a problem, I can listen and sort it out.",
            prediction = Prediction("I'll get a written warning", 75, 8, now + DAY_MS)))
        s.saveEntry(Entry(2, now - DAY_MS, Kind.RECORD, situation = "Friend read my message and didn't reply", thoughts = "They're fed up with me",
            beliefBefore = 70, feelings = listOf(Feeling("Hurt", "sad", 6), Feeling("Lonely", "sad", 5))))
        s.saveEntry(Entry(3, now - 3 * DAY_MS, Kind.DEEP, thoughts = "Everyone will notice I'm nervous", hotThought = "Everyone will notice I'm nervous",
            beliefBefore = 90, beliefAfter = 40, feelings = listOf(Feeling("Nervous", "fearful", 9, 5)), traps = listOf("mind"),
            prediction = Prediction("I'll freeze in the meeting", 80, 9, now - DAY_MS, Outcome.NO, checkedAt = now - DAY_MS)))
        s.saveEntry(Entry(4, now - 4 * DAY_MS, Kind.DEEP, thoughts = "I'll never get on top of this", feelings = listOf(Feeling("Overwhelmed", "drained", 7, 4)),
            traps = listOf("always"), prediction = Prediction("The deadline will slip and I'll be blamed", 65, 7, now - 2 * DAY_MS)))
        s.saveEntry(Entry(5, now - 5 * DAY_MS, Kind.QUICK, thoughts = "Why can't I just be normal", feelings = listOf(Feeling("Sad", "sad", 6))))
        s.saveEntry(Entry(6, now - 6 * DAY_MS, Kind.DEEP, thoughts = "They only said it to be nice", feelings = listOf(Feeling("Insecure", "fearful", 6, 3), Feeling("Proud", "happy", 2, 5)),
            traps = listOf("discount", "fortune"), prediction = Prediction("They'll ask me to redo it", 60, 6, now - 3 * DAY_MS, Outcome.YES, actualBadness = 3, coped = 8, checkedAt = now - 3 * DAY_MS)))
        listOf(7, 6, 6, 5, 6, 4, 5, 4, 3, 4).forEachIndexed { i, l -> s.saveMood(Mood(60L + i, now - (9 - i) * DAY_MS - 7_200_000, l)) }
        s.saveMood(Mood(50, now - 3_600_000, 4))
        s.saveEntry(Entry(7, now - 5 * 3_600_000, Kind.RECORD, situation = "Long day", thoughts = "I can't keep up", where = listOf("Work"),
            feelings = listOf(Feeling("Stressed", "drained", 7)), helpful = "Go for a ten-minute walk"))
        s.saveEntry(Entry(8, now - 7 * DAY_MS, Kind.DEEP, thoughts = "Nobody will come to my birthday", where = listOf("Friends"),
            feelings = listOf(Feeling("Lonely", "sad", 8, 3)), balanced = "People have said they're coming. Even if fewer come, the ones there matter.",
            prediction = Prediction("Hardly anyone will turn up", 85, 8, now - 2 * DAY_MS, Outcome.NO, checkedAt = now - 2 * DAY_MS)))
        s.saveWin(uk.jj.minddiary.data.Win(90, now - 2 * DAY_MS, "Went to the gym even though I didn't want to"))
    }

    private fun show(s: Store, nav: Nav = Nav(), gate: LockGate = LockGate(), splash: Boolean = false): FakePlatform {
        val p = FakePlatform(now)
        compose.mainClock.autoAdvance = false
        compose.setContent { MindDiaryRoot(s, p, gate, nav, showSplash = splash) }
        compose.mainClock.advanceTimeBy(if (splash) 16 else 1200)
        return p
    }

    private fun settle(ms: Long = 900) { compose.waitForIdle(); repeat(3) { compose.mainClock.advanceTimeByFrame() }; compose.waitForIdle(); compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }
    private fun shot(name: String, ms: Long = 900) { settle(ms); compose.onRoot().captureRoboImage("$out/$name.png") }
    private fun type(tag: String, text: String) { compose.onNodeWithTag(tag).performTextInput(text); settle(500) }
    private fun tap(tag: String) { compose.onNodeWithTag(tag).performClick(); settle(700) }
    private fun tapText(t: String) { compose.onNodeWithText(t).performClick(); settle(500) }

    @Test fun opening() {
        show(store(reduce = false), splash = true)
        compose.mainClock.advanceTimeBy(500); compose.onRoot().captureRoboImage("$out/00a_opening_start.png")
        compose.mainClock.advanceTimeBy(600); compose.onRoot().captureRoboImage("$out/00b_opening_mid.png")
        compose.mainClock.advanceTimeBy(850); compose.onRoot().captureRoboImage("$out/00c_opening_end.png")
    }

    @Test fun openingDark() {
        show(store(reduce = false, theme = ThemeMode.DARK), splash = true)
        compose.mainClock.advanceTimeBy(1950); compose.onRoot().captureRoboImage("$out/00d_opening_dark.png")
    }

    @Test fun onboarding() {
        val s = store(onboarded = false, seed = false)
        show(s)
        shot("10_onb_welcome")
        tap("begin"); shot("11_onb_how")
        tap("continue"); shot("12_onb_when")
        tap("continue"); shot("13_onb_private")
        tap("continue"); shot("14_onb_honest")
        tap("understand"); shot("15_onb_name")
        type("name", "Jon")
        tap("done"); shot("16_after_onboarding")
        s.flush()
        assertTrue(s.settings.value.onboarded)
        assertEquals("Jon", s.settings.value.name)
    }

    @Test fun today() { show(store()); shot("01_today") }

    @Test @Config(qualifiers = "w411dp-h2300dp-xxhdpi") fun todayFull() { show(store()); shot("02_today_full") }

    @Test @Config(qualifiers = "w411dp-h2300dp-xxhdpi") fun todayDark() { show(store(theme = ThemeMode.DARK)); shot("03_today_dark") }

    @Test fun todayEmpty() { show(store(seed = false)); shot("04_today_empty") }

    @Test fun quickThought() {
        val s = store(seed = false)
        val nav = Nav()
        show(s, nav)
        tap("write_quick"); shot("20_quick")
        type("mind", "I feel that nobody at work rates me")
        tapText("Anxious"); shot("21_quick_filled")
        tap("save"); shot("22_quick_saved")
        s.flush()
        assertEquals(Kind.QUICK, s.entries.value.single().kind)
        assertEquals("Anxious", s.entries.value.single().feelings.single().word)
    }

    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi") fun deepDive() {
        val s = store(seed = false)
        show(s)
        tap("write_deep"); shot("30_situation")
        type("situation", "My manager asked to see me at 4pm.")
        tapText("Work"); tap("next")
        type("thoughts", "I've done something wrong. I'm going to get a warning.")
        shot("31_thoughts")
        tapText("I'm going to get a warning"); tap("next"); shot("32_feelings")
        compose.onNodeWithTag("wheel").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.80f, height * 0.36f)) }
        shot("33_wheel_family")
        type("feeling_search", "anx")
        tapText("Anxious"); shot("34_feelings_rated")
        type("feeling_search", "that they'll sack me")
        shot("35_feeling_is_thought")
        tapText("Move")
        tap("next"); shot("36_body")
        compose.onNodeWithTag("bodymap").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.30f)) }
        tapText("Tight"); tapText("Avoid it"); shot("37_body_filled")
        tap("next"); shot("38_traps")
        tap("trap_fortune"); tap("trap_catastrophe")
        tap("next"); shot("39_evidence")
        type("for", "She didn't say why"); tap("for_add")
        type("against", "My last review was good"); tap("against_add")
        type("against", "She often has catch-ups")   // typed but not added with +: still kept
        shot("40_evidence_filled")
        tap("next")
        type("balanced", "It could be a normal catch-up. Even if not, I can handle it.")
        shot("41_balanced")
        tap("next"); shot("42_rerate")
        tap("next")
        type("prediction", "I'll get a written warning")
        shot("43_prediction")
        tap("save"); shot("44_saved", 1600)
        s.flush()
        val e = s.entries.value.single()
        assertEquals(Kind.DEEP, e.kind)
        assertEquals("I'm going to get a warning", e.hotThought)
        assertTrue(e.thoughts.contains("They'll sack me"))
        assertEquals(listOf("fortune", "catastrophe"), e.traps)
        assertEquals(listOf("chest"), e.body)
        assertEquals("I'll get a written warning", e.prediction!!.text)
        assertEquals(listOf("My last review was good", "She often has catch-ups"), e.evidenceAgainst)
    }

    @Test fun recordThenSave() {
        val s = store(seed = false)
        show(s)
        tap("write_record")
        type("situation", "Friend didn't reply")
        tap("next")
        type("thoughts", "They're fed up with me")
        tap("next")
        type("feeling_search", "hurt")
        tapText("Hurt")
        tap("next"); shot("50_record_last")
        tap("save"); shot("51_record_saved", 1600)
        s.flush()
        assertEquals(Kind.RECORD, s.entries.value.single().kind)
    }

    @Test fun crisisCard() {
        val s = store(seed = false)
        val nav = Nav()
        val p = show(s, nav)
        tap("write_quick")
        type("mind", "I can't go on like this")
        tap("save"); shot("60_support")
        tapText("Samaritans")
        assertEquals(listOf("116123"), p.dialled)
        tap("support_close"); shot("61_after_support")
        s.flush()
        assertEquals(1, s.entries.value.size)
    }

    @Test fun checkBetterThanFeared() {
        val s = store()
        show(s, Nav())
        tap("due_4")
        tap("outcome_BETTER"); shot("75_check_better")
        tap("save"); shot("76_check_better_done", 1500)
        s.flush()
        val pr = s.entries.value.first { it.id == 4L }.prediction!!
        assertEquals(Outcome.BETTER, pr.outcome)
        assertTrue(pr.actualBadness != null)
        assertEquals(null, pr.coped)
    }

    @Test fun deleteFromDiaryStaysOnDiary() {
        val s = store()
        val nav = Nav().apply { tab = 1 }
        show(s, nav)
        compose.onNodeWithTag("entry_2").performClick(); settle(700)
        tapText("Delete entry"); shot("77_delete_confirm")
        compose.onNodeWithText("Delete").performClick(); settle(1200)
        assertEquals(1, nav.tab)
        assertEquals(1, nav.stack.size)
        assertTrue(s.entries.value.none { it.id == 2L })
        shot("78_after_delete")
    }

    @Test fun diary() { val nav = Nav().apply { tab = 1 }; show(store(), nav); shot("70_diary") }

    @Test @Config(qualifiers = "w411dp-h2400dp-xxhdpi") fun detail() { val nav = Nav().apply { go(Route.Detail(1)) }; show(store(), nav); shot("71_detail") }

    @Test fun checkPrediction() {
        val s = store()
        val nav = Nav()
        show(s, nav)
        tap("due_4"); shot("72_check")
        tap("outcome_PARTLY"); shot("73_check_partly")
        tap("save"); shot("74_check_done", 1500)
        s.flush()
        assertEquals(Outcome.PARTLY, s.entries.value.first { it.id == 4L }.prediction!!.outcome)
    }

    @Test @Config(qualifiers = "w411dp-h1800dp-xxhdpi") fun insights() { val nav = Nav().apply { tab = 2 }; show(store(), nav); shot("80_insights", 1500) }

    @Test fun insightsEmpty() { val nav = Nav().apply { tab = 2 }; show(store(seed = false), nav); shot("81_insights_empty") }

    @Test fun tools() { val nav = Nav().apply { tab = 3 }; show(store(), nav); shot("82_tools") }

    @Test @Config(qualifiers = "w411dp-h2400dp-xxhdpi") fun lesson() {
        val nav = Nav().apply { go(Route.Lesson) }; show(store(), nav)
        tapText("\"They're probably busy at work.\""); shot("83_lesson")
    }

    @Test fun traps() { val nav = Nav().apply { go(Route.Traps) }; show(store(), nav); tapText("Mind reading"); shot("84_traps") }

    @Test @Config(qualifiers = "w411dp-h2400dp-xxhdpi") fun settings() { val nav = Nav().apply { go(Route.Settings) }; show(store(), nav); shot("90_settings") }

    @Test fun appIcon() { val nav = Nav().apply { go(Route.AppIcon) }; show(store(), nav); shot("91_app_icon") }

    @Test fun lock() {
        val s = store()
        s.updateSettings { it.copy(lockEnabled = true, pinSalt = uk.jj.minddiary.logic.Pin.newSalt(), pinLength = 4) }
        val salt = s.settings.value.pinSalt
        s.updateSettings { it.copy(pinHash = uk.jj.minddiary.logic.Pin.hash("1234", salt)) }
        val gate = LockGate().apply { locked = true }
        show(s, gate = gate); shot("92_lock")
        listOf("1", "2", "3", "4").forEach { tapText(it) }
        settle()
        assertTrue(!gate.locked)
    }

    @Test @Config(qualifiers = "w411dp-h2600dp-xxhdpi") fun insightsStage2() { val nav = Nav().apply { tab = 2 }; show(store(), nav); shot("87_insights_full", 1500) }

    @Test @Config(qualifiers = "w411dp-h2600dp-xxhdpi") fun todayStage2() {
        val s = store()
        show(s); shot("05_today_stage2")
        tap("action_done"); s.flush()
        assertTrue(s.entries.value.first { it.id == 7L }.helpfulDoneAt > 0)
    }

    @Test fun cards() {
        val s = store()
        val nav = Nav().apply { go(Route.Cards) }
        show(s, nav); shot("93_cards")
        tap("add_card"); type("card_text", "When I feel like this, it passes. It always has."); shot("94_card_new")
        tap("card_save"); shot("95_cards_after")
        s.flush()
        assertEquals(3, s.cards.value.size)
    }

    @Test @Config(qualifiers = "w411dp-h1600dp-xxhdpi") fun wins() {
        val s = store()
        val nav = Nav().apply { go(Route.Wins) }
        show(s, nav); shot("96_wins", 1300)
        type("win_text", "Spoke up in the meeting"); tap("win_add"); s.flush()
        assertEquals(2, s.wins.value.size)
    }

    @Test fun actions() {
        val s = store()
        val nav = Nav().apply { go(Route.Actions) }
        show(s, nav); tap("action_0"); shot("97_actions")
        s.flush()
        assertTrue(s.wins.value.any { it.text == "Did: Go for a ten-minute walk" })
    }

    @Test fun learn() { val s = store(); s.markLesson("catching"); val nav = Nav().apply { go(Route.Learn) }; show(s, nav); shot("100_learn") }

    @Test @Config(qualifiers = "w411dp-h2000dp-xxhdpi") fun lessonReader() {
        val s = store(); val nav = Nav().apply { go(Route.LessonRead("evidence")) }; show(s, nav); shot("101_lesson_evidence")
        tap("lesson_done"); s.flush(); assertTrue("evidence" in s.settings.value.lessonsRead)
    }

    @Test fun questionnaire() {
        val s = store()
        s.updateSettings { it.copy(measuresOn = true) }
        s.saveMeasure(Measure(1, now - 14 * DAY_MS, uk.jj.minddiary.logic.Measures.PHQ9, List(9) { if (it == 8) 0 else 2 }))
        s.saveMeasure(Measure(2, now - 14 * DAY_MS, uk.jj.minddiary.logic.Measures.GAD7, List(7) { 2 }))
        s.saveMeasure(Measure(3, now - 7 * DAY_MS, uk.jj.minddiary.logic.Measures.PHQ9, List(9) { if (it == 8) 0 else 1 }.mapIndexed { i, v -> if (i < 4) 2 else v }))
        s.saveMeasure(Measure(4, now - 7 * DAY_MS, uk.jj.minddiary.logic.Measures.GAD7, List(7) { 1 }))
        val nav = Nav().apply { go(Route.Measures) }
        show(s, nav); shot("102_measures")
        tap("start_measures"); shot("103_question")
        repeat(17) { i -> tap(if (i == 8) "answer_0" else "answer_1") }
        shot("104_results")
        s.flush()
        assertEquals(6, s.measures.value.size)
        assertEquals(8, s.measures.value.first { it.kind == uk.jj.minddiary.logic.Measures.PHQ9 && it.time == now }.score)
        assertTrue(!nav.support)
    }

    @Test fun questionnaireSupport() {
        val s = store(seed = false)
        val nav = Nav().apply { go(Route.Questions()) }
        show(s, nav)
        repeat(17) { i -> tap(if (i == 8) "answer_2" else "answer_0") }
        assertTrue(nav.support)
        tap("support_close"); shot("105_results_support")
    }

    @Test fun reminders() { val nav = Nav().apply { go(Route.Reminders) }; val s = store(); show(s, nav); tap("rem_daily"); shot("106_reminders") }

    @Test @Config(qualifiers = "w411dp-h1800dp-xxhdpi") fun report() {
        val nav = Nav().apply { go(Route.Report) }; show(store(), nav)
        tap("choose_entries"); shot("111_report_screen", 2500)
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi") fun backup() {
        val nav = Nav().apply { go(Route.Backup) }; show(store(), nav)
        type("bk_pw", "secret1"); type("bk_pw2", "secret1"); shot("112_backup")
    }

    @Test fun whenToWrite() { val nav = Nav().apply { go(Route.WhenToWrite) }; show(store(), nav); shot("85_when") }
    @Test fun privacy() { val nav = Nav().apply { go(Route.Privacy) }; show(store(), nav); shot("86_privacy") }
}
