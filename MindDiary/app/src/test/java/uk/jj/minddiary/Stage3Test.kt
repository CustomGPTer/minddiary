// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uk.jj.minddiary.data.Measure
import uk.jj.minddiary.data.ReminderSettings
import uk.jj.minddiary.data.Settings
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Lessons
import uk.jj.minddiary.logic.Measures
import uk.jj.minddiary.logic.ReminderRules
import uk.jj.minddiary.logic.ReminderRules.Kind
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Stage3Test {
    private val now = 1_764_770_000_000L

    @Test fun questionnaires() {
        assertEquals(9, Measures.phq9.size)
        assertEquals(7, Measures.gad7.size)
        val m = Measure(1, now, Measures.PHQ9, listOf(1, 2, 1, 2, 0, 1, 1, 0, 0), 1)
        assertEquals(8, m.score)
        assertEquals("Mild", Measures.band(Measures.PHQ9, 8).name)
        assertEquals("Moderately severe", Measures.band(Measures.PHQ9, 15).name)
        assertEquals("Severe", Measures.band(Measures.PHQ9, 27).name)
        assertEquals("Moderate", Measures.band(Measures.GAD7, 10).name)
        assertEquals("Severe", Measures.band(Measures.GAD7, 21).name)
        for (sc in 0..27) Measures.band(Measures.PHQ9, sc)
        for (sc in 0..21) Measures.band(Measures.GAD7, sc)
        assertFalse(Measures.needsSupport(m))
        assertTrue(Measures.needsSupport(m.copy(answers = listOf(0, 0, 0, 0, 0, 0, 0, 0, 1))))
        assertFalse(Measures.needsSupport(Measure(2, now, Measures.GAD7, listOf(3, 3, 3, 3, 3, 3, 3))))
    }

    @Test fun reliableChange() {
        val a = Measure(1, now - 7 * DAY_MS, Measures.PHQ9, List(9) { 2 })   // 18
        val b = Measure(2, now, Measures.PHQ9, List(9) { 1 })                // 9
        assertTrue(Measures.change(b, a)!!.contains("real improvement"))
        val c = Measure(3, now, Measures.PHQ9, listOf(2, 2, 2, 2, 2, 2, 2, 1, 0)) // 15, -3 from 18
        assertTrue(Measures.change(c, a)!!.startsWith("Slightly lower"))
        val g1 = Measure(4, now - 7 * DAY_MS, Measures.GAD7, List(7) { 2 })  // 14
        val g2 = Measure(5, now, Measures.GAD7, listOf(1, 1, 1, 1, 2, 2, 2)) // 10
        assertTrue(Measures.change(g2, g1)!!.contains("real improvement"))
        assertNull(Measures.change(g2, null))
    }

    @Test fun due() {
        assertTrue(Measures.due(emptyList(), now))
        assertFalse(Measures.due(listOf(Measure(1, now - 3 * DAY_MS, Measures.PHQ9, List(9) { 0 })), now))
        assertTrue(Measures.due(listOf(Measure(1, now - 7 * DAY_MS, Measures.PHQ9, List(9) { 0 })), now))
    }

    @Test fun reminderRules() {
        val on = Settings(reminders = ReminderSettings(daily = true, checks = true, measures = true), measuresOn = true)
        assertTrue(ReminderRules.allowed(Kind.DAILY, on, 20 * 60, 5, wroteToday = false, checksDue = false, measureDue = false))
        assertFalse(ReminderRules.allowed(Kind.DAILY, on, 20 * 60, 5, wroteToday = true, checksDue = false, measureDue = false))
        assertFalse(ReminderRules.allowed(Kind.DAILY, on, 23 * 60, 5, wroteToday = false, checksDue = false, measureDue = false)) // quiet
        assertFalse(ReminderRules.allowed(Kind.DAILY, on, 6 * 60, 5, wroteToday = false, checksDue = false, measureDue = false))  // quiet across midnight
        assertFalse(ReminderRules.allowed(Kind.CHECK, on, 10 * 60, 5, wroteToday = false, checksDue = false, measureDue = false))
        assertTrue(ReminderRules.allowed(Kind.CHECK, on, 10 * 60, 5, wroteToday = false, checksDue = true, measureDue = false))
        assertFalse(ReminderRules.allowed(Kind.MEASURE, on.copy(measuresOn = false), 20 * 60, 5, wroteToday = false, checksDue = false, measureDue = true))
        var s = on
        s = ReminderRules.afterShown(s, 5); s = ReminderRules.afterShown(s, 5)
        assertFalse(ReminderRules.allowed(Kind.CHECK, s, 10 * 60, 5, wroteToday = false, checksDue = true, measureDue = false)) // two a day
        assertTrue(ReminderRules.allowed(Kind.CHECK, s, 10 * 60, 6, wroteToday = false, checksDue = true, measureDue = false))  // new day
        assertFalse(ReminderRules.allowed(Kind.DAILY, Settings(), 20 * 60, 5, wroteToday = false, checksDue = true, measureDue = true)) // off by default
        assertEquals("07:05", ReminderRules.clock(425))
    }

    @Test fun lessonsAreComplete() {
        assertEquals(10, Lessons.all.size)
        assertEquals(Lessons.all.size, Lessons.all.map { it.id }.toSet().size)
        Lessons.all.drop(1).forEach { l -> assertTrue(l.id, l.parts.size >= 3 && l.tryIt.isNotBlank()) }
    }

    @Test fun storeKeepsMeasuresAndLessons() {
        val f = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")
        val s = Store(f, PlainSealer())
        s.saveMeasure(Measure(1, now, Measures.GAD7, List(7) { 1 }))
        s.markLesson("catching"); s.markLesson("catching")
        s.updateSettings { it.copy(measuresOn = true, reminders = it.reminders.copy(daily = true, dailyMinute = 1230)) }
        s.flush()
        val again = Store(f, PlainSealer())
        assertEquals(7, again.measures.value.single().score)
        assertEquals(listOf("catching"), again.settings.value.lessonsRead)
        assertEquals(1230, again.settings.value.reminders.dailyMinute)
        assertTrue(again.settings.value.measuresOn)
        again.clearAll()
        assertTrue(again.measures.value.isEmpty())
        assertTrue(again.settings.value.reminders.daily) // reminder choices stay
    }
}
