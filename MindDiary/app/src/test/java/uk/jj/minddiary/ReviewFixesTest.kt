// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Feeling
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Prediction
import uk.jj.minddiary.data.Sealer
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.data.Win
import uk.jj.minddiary.logic.BackupCrypto
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Patterns
import uk.jj.minddiary.logic.Wins
import uk.jj.minddiary.logic.checkDay
import uk.jj.minddiary.logic.daysAhead
import uk.jj.minddiary.logic.localDate
import uk.jj.minddiary.report.BitmapSink
import uk.jj.minddiary.report.Report
import uk.jj.minddiary.report.ReportData
import uk.jj.minddiary.report.ReportOptions
import uk.jj.minddiary.ui.Draft
import uk.jj.minddiary.ui.Nav
import uk.jj.minddiary.ui.Route
import java.io.File
import java.nio.file.Files
import java.time.ZoneId

/** Checks for the fixes made in the full review before 1.0.1. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ReviewFixesTest {
    private val zone = ZoneId.systemDefault()
    private val now = java.time.LocalDate.now().atTime(20, 15).atZone(zone).toInstant().toEpochMilli()

    private fun tmp() = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")

    @Test fun neverWritesPlainTextWhenSealingFails() {
        val f = tmp()
        val good = Store(f, PlainSealer()); good.saveEntry(Entry(1, now, Kind.QUICK, thoughts = "First")); good.flush()
        val before = f.readBytes()
        val broken = object : Sealer {
            override fun seal(plain: ByteArray): ByteArray = throw IllegalStateException("keystore unavailable")
            override fun open(sealed: ByteArray): ByteArray = PlainSealer().open(sealed)
        }
        val s = Store(f, broken)
        assertEquals("First", s.entries.value.single().thoughts)
        s.saveEntry(Entry(2, now, Kind.QUICK, thoughts = "A private thought")); s.flush()
        val after = f.readBytes()
        assertTrue("the last good encrypted file is kept", after.contentEquals(before))
        assertFalse(String(after, Charsets.ISO_8859_1).contains("A private thought"))
    }

    @Test fun deleteEverythingKeepsPreferences() {
        val s = Store(tmp(), PlainSealer())
        s.updateSettings { it.copy(onboarded = true, name = "Jon", reduceMotion = true, autoCards = false, lessonsRead = listOf("traps")) }
        s.saveEntry(Entry(1, now, Kind.QUICK, thoughts = "x")); s.saveWin(Win(2, now, "y"))
        s.clearAll()
        assertTrue(s.entries.value.isEmpty()); assertTrue(s.wins.value.isEmpty())
        val st = s.settings.value
        assertEquals("Jon", st.name); assertTrue(st.reduceMotion); assertFalse(st.autoCards); assertEquals(listOf("traps"), st.lessonsRead)
    }

    @Test fun datesWorkWithoutAndroid14Calls() {
        assertEquals(java.time.LocalDate.now(), localDate(now, zone))
        assertEquals("Today", Dates.dayLabel(now, now))
        assertEquals("Tomorrow", Dates.dayLabel(now + DAY_MS, now))
        assertEquals("tomorrow", Dates.relative(now + DAY_MS, now))
        val later = now + 3 * DAY_MS
        val rel = Dates.relative(later, now)
        assertTrue(rel, rel.startsWith("on ") && rel[3].isUpperCase()) // "on Sunday 6 December", weekday not lower-cased
    }

    @Test fun checkDatesStartTheChosenDay() {
        val tomorrow = checkDay(now, 1, zone)
        assertEquals(localDate(now, zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), tomorrow)
        assertEquals(1, daysAhead(now, tomorrow, zone))
        assertEquals(7, daysAhead(now, checkDay(now, 7, zone), zone))
        // Editing keeps the saved choice, and changing it moves the date
        val e = Entry(5, now, Kind.DEEP, thoughts = "They'll laugh", beliefBefore = 80, beliefAfter = 50, feelings = listOf(Feeling("Anxious", "fearful", 7, 5)),
            prediction = Prediction("They'll laugh", 70, 7, checkDay(now, 7, zone)))
        val d = Draft(e, now + 60_000, Kind.DEEP)
        assertEquals(7, d.predDays)
        assertEquals(e.prediction!!.checkAt, d.toEntry(5, now + 60_000).prediction!!.checkAt)
        assertFalse("nothing changed", d.changedFrom(e))
        d.predDays = 14; d.predTouched = true
        assertEquals(checkDay(now + 60_000, 14, zone), d.toEntry(5, now + 60_000).prediction!!.checkAt)
        assertTrue(d.changedFrom(e))
    }

    @Test fun staleHotThoughtIsDropped() {
        val d = Draft(null, now, Kind.RECORD).apply { thoughts = "They hate me. I'll be sacked"; hot = "I'll be sacked" }
        assertEquals("I'll be sacked", d.toEntry(1, now).hotThought)
        d.thoughts = "They hate me"
        assertEquals("", d.toEntry(1, now).hotThought)
        assertEquals("They hate me", d.focusThought)
    }

    @Test fun rightNowLevelSeedsFeelingRatings() {
        val d = Draft(null, now, Kind.RECORD, preset = 8)
        assertEquals(8, d.defaultLevel)
        assertEquals(6, Draft(null, now, Kind.RECORD).defaultLevel)
    }

    @Test fun winsSayWhatReallyHappened() {
        val worse = Entry(1, now, Kind.DEEP, thoughts = "x", prediction = Prediction("The talk goes badly", 80, 6, now, Outcome.YES, actualBadness = 8, coped = 7, checkedAt = now))
        val easier = Entry(2, now, Kind.DEEP, thoughts = "x", prediction = Prediction("I freeze", 80, 8, now, Outcome.PARTLY, actualBadness = 3, coped = 6, checkedAt = now))
        val eased = Entry(3, now, Kind.DEEP, thoughts = "x", feelings = listOf(Feeling("Anxious", "fearful", 9, 5), Feeling("Sad", "sad", 3)))
        val w = Wins.all(listOf(worse, easier, eased), listOf(Win(9, now, "Did: Go for a ten-minute walk"), Win(10, now, "Spoke up")))
        val c1 = w.first { it.key == "c1" }.detail
        assertTrue(c1, c1.contains("8/10") && !c1.contains("not the"))
        assertTrue(w.first { it.key == "c2" }.detail.contains("not the 8/10 I feared"))
        assertEquals("Eased from 9 to 5", w.first { it.key == "e3" }.title)
        val walk = w.first { it.key == "o9" }
        assertEquals(Wins.Type.ACTION, walk.type); assertEquals("Go for a ten-minute walk", walk.title)
        assertEquals(Wins.Type.OWN, w.first { it.key == "o10" }.type)
    }

    @Test fun betterThanFearedUsesTheRealRating() {
        val e = Entry(1, now, Kind.DEEP, thoughts = "x", prediction = Prediction("It'll be awful", 70, 8, now, Outcome.BETTER, actualBadness = 2, checkedAt = now))
        val r = Patterns.reality(listOf(e))!!
        assertEquals(2f, r.avgActualBadness)
    }

    @Test fun backupHeaderRejectsAbsurdWorkFactors() {
        val salt = BackupCrypto.newSalt()
        val ok = BackupCrypto.seal("{}".toByteArray(), BackupCrypto.deriveKey("secret1", salt, 10_000), salt, 10_000)
        assertTrue(BackupCrypto.isBackup(ok))
        val bad = ok.copyOf()
        val at = 8 + 1 + 1 + salt.size
        java.nio.ByteBuffer.wrap(bad).putInt(at, Int.MAX_VALUE)
        assertFalse(BackupCrypto.isBackup(bad))
    }

    @Test fun fadingScreenDoesNotGoBackTwice() {
        val nav = Nav()
        nav.tab = 1
        nav.go(Route.Detail(7))
        nav.back()                      // the entry was deleted: back to the Diary tab
        nav.backFrom(Route.Detail(7))   // the old screen, still fading out, finds its entry gone
        assertEquals(1, nav.tab)
        assertEquals(1, nav.stack.size)
    }

    @Test fun reportFlowsLongTextAndRespectsChoices() {
        val long = (1..400).joinToString(" ") { "word$it" }
        val e1 = Entry(1, now - 3_600_000, Kind.DEEP, situation = "At the office", where = listOf("Work"), thoughts = long,
            feelings = listOf(Feeling("Anxious", "fearful", 8, 4)), prediction = Prediction("SECRET FEAR", 70, 7, now, Outcome.NO, checkedAt = now))
        val e2 = Entry(2, now - 7_200_000, Kind.DEEP, thoughts = "Shown", where = listOf("Home"), feelings = listOf(Feeling("Sad", "sad", 6, 3)),
            prediction = Prediction("Visible fear", 60, 6, now, Outcome.PARTLY, actualBadness = 3, coped = 6, checkedAt = now))
        val sans = Typeface.SANS_SERIF
        val sink = BitmapSink(1f)
        Report(Typeface.SERIF, sans, Typeface.DEFAULT_BOLD).render(sink, ReportData(listOf(e1, e2) + (3L..12L).map { Entry(it, now - it * 60_000, Kind.DEEP, thoughts = long, feelings = listOf(Feeling("Sad", "sad", 6, 4))) }, emptyList(), emptyList()),
            ReportOptions(30, includeSituations = false, excluded = setOf(1L)), now)
        assertTrue(sink.pages.size >= 3)
        // What gets written: the left-out entry's fear and the where-or-who tags stay out
        val words = TextSink()
        Report(Typeface.SERIF, sans, Typeface.DEFAULT_BOLD).render(words, ReportData(listOf(e1, e2), emptyList(), emptyList()),
            ReportOptions(30, includeSituations = false, excluded = setOf(1L)), now)
        val all = words.text.toString()
        assertTrue(all.contains("Visible fear"))
        assertFalse(all.contains("SECRET FEAR"))
        assertFalse(all.contains("Where or who"))
        assertTrue(all.contains("left out by choice"))
        // Text never runs past the footer line on any page
        sink.pages.forEach { b ->
            for (yy in (842 - 39)..(842 - 30)) for (x in 60 until 400 step 3) {
                val px = b.getPixel(x, yy); val dark = (px shr 16 and 0xFF) < 120 && (px shr 8 and 0xFF) < 120
                assertFalse("text ran into the footer at y=$yy", dark && yy in (842 - 38)..(842 - 31))
            }
        }
    }
}

/** Collects every bit of text a report draws. */
class TextSink : uk.jj.minddiary.report.PageSink {
    val text = StringBuilder()
    private val bmp = android.graphics.Bitmap.createBitmap(595, 842, android.graphics.Bitmap.Config.ARGB_8888)
    override fun begin(number: Int): android.graphics.Canvas = object : android.graphics.Canvas(bmp) {
        override fun drawText(t: String, x: Float, y: Float, paint: android.graphics.Paint) { text.append(t).append('\n') }
        override fun drawText(t: CharArray, index: Int, count: Int, x: Float, y: Float, paint: android.graphics.Paint) { text.append(t, index, count).append('\n') }
        override fun drawText(t: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: android.graphics.Paint) { text.append(t, start, end).append('\n') }
        override fun drawTextRun(t: CharArray, index: Int, count: Int, cs: Int, cc: Int, x: Float, y: Float, rtl: Boolean, paint: android.graphics.Paint) { text.append(t, index, count).append('\n') }
        override fun drawTextRun(t: CharSequence, start: Int, end: Int, cs: Int, ce: Int, x: Float, y: Float, rtl: Boolean, paint: android.graphics.Paint) { text.append(t, start, end).append('\n') }
    }
    override fun end() {}
}
