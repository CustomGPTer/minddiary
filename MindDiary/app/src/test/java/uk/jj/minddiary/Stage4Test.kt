// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
import uk.jj.minddiary.logic.BackupCrypto
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Measures
import uk.jj.minddiary.report.BitmapSink
import uk.jj.minddiary.report.Report
import uk.jj.minddiary.report.ReportData
import uk.jj.minddiary.report.ReportOptions
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class Stage4Test {
    private val now = System.currentTimeMillis()

    private fun store(): Store {
        val f = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")
        return Store(f, PlainSealer())
    }

    private fun seed(s: Store) {
        s.saveEntry(Entry(1, now - 2 * DAY_MS, Kind.DEEP, situation = "Manager asked to see me at 4pm", where = listOf("Work"),
            thoughts = "I've done something wrong. I'm going to get a warning.", hotThought = "I'm going to get a warning", beliefBefore = 85, beliefAfter = 35,
            feelings = listOf(Feeling("Anxious", "fearful", 8, 4), Feeling("Ashamed", "sad", 6, 3)), body = listOf("chest"), sensations = listOf("Tight"),
            urges = listOf("Avoid it"), helpful = "Go for a ten-minute walk", helpfulDoneAt = now - DAY_MS, traps = listOf("fortune", "catastrophe"),
            evidenceFor = listOf("She didn't say why"), evidenceAgainst = listOf("My last review was good"),
            balanced = "It's possible it's a normal catch-up. Even if not, I can handle it.",
            prediction = Prediction("I'll get a written warning", 75, 8, now - DAY_MS, Outcome.NO, checkedAt = now - DAY_MS)))
        s.saveEntry(Entry(2, now - 5 * DAY_MS, Kind.RECORD, situation = "Friend didn't reply", thoughts = "They're fed up with me", feelings = listOf(Feeling("Hurt", "sad", 6))))
        s.saveEntry(Entry(3, now - 6 * DAY_MS, Kind.DEEP, thoughts = "Everyone will notice I'm nervous", feelings = listOf(Feeling("Nervous", "fearful", 9, 5)),
            prediction = Prediction("I'll freeze", 80, 9, now - 3 * DAY_MS, Outcome.PARTLY, actualBadness = 3, coped = 7, checkedAt = now - 3 * DAY_MS)))
        s.saveEntry(Entry(4, now - 3 * DAY_MS, Kind.QUICK, thoughts = "Why can't I just be normal"))
        listOf(7, 6, 6, 5, 4, 4).forEachIndexed { i, l -> s.saveMood(Mood(20L + i, now - (6 - i) * DAY_MS, l)) }
        s.saveMeasure(Measure(30, now - 8 * DAY_MS, Measures.PHQ9, List(9) { if (it == 8) 0 else 2 }))
        s.saveMeasure(Measure(31, now - 8 * DAY_MS, Measures.GAD7, List(7) { 2 }))
        s.saveMeasure(Measure(32, now - DAY_MS, Measures.PHQ9, List(9) { if (it == 8) 0 else 1 }))
        s.saveMeasure(Measure(33, now - DAY_MS, Measures.GAD7, List(7) { 1 }))
    }

    @Test fun backupRoundTrip() {
        val a = store(); seed(a)
        a.updateSettings { it.copy(onboarded = true, name = "Jon", lockEnabled = true, pinHash = "h", pinSalt = "s") }
        val salt = BackupCrypto.newSalt()
        val file = BackupCrypto.seal(a.exportJson(), BackupCrypto.deriveKey("correct horse", salt), salt)
        assertTrue(BackupCrypto.isBackup(file))
        assertFalse(String(file, Charsets.ISO_8859_1).contains("warning"))
        assertFalse(String(a.exportJson()).contains("\"pinHash\":\"h\""))
        assertTrue(runCatching { BackupCrypto.openWithPassword(file, "wrong one") }.exceptionOrNull() is BackupCrypto.WrongPassword)
        assertFalse(BackupCrypto.isBackup("hello".toByteArray()))

        val b = store()
        b.updateSettings { it.copy(onboarded = true, launcherIcon = "night", lockEnabled = true, pinHash = "x", pinSalt = "y") }
        assertTrue(b.importJson(BackupCrypto.openWithPassword(file, "correct horse")))
        assertEquals(4, b.entries.value.size)
        assertEquals(4, b.measures.value.size)
        assertEquals("Jon", b.settings.value.name)
        assertEquals("night", b.settings.value.launcherIcon) // this phone's choices stay
        assertEquals("x", b.settings.value.pinHash)
        assertTrue(b.undoImport())
        assertTrue(b.entries.value.isEmpty())
        assertFalse(b.importJson("{\"app\":\"other\"}".toByteArray()))
    }

    @Test fun reportRenders() {
        val s = store(); seed(s)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bf = BitmapFactory.decodeResource(ctx.resources, R.drawable.butterfly)
        val sink = BitmapSink(1.6f)
        Report(Typeface.SERIF, Typeface.SANS_SERIF, Typeface.DEFAULT_BOLD, bf).render(
            sink, ReportData(s.entries.value, s.moods.value, s.measures.value), ReportOptions(30, "Jon", "Why do I always expect the worst at work?"), now,
        )
        assertTrue(sink.pages.size >= 2)
        File("build/shots").mkdirs()
        sink.pages.forEachIndexed { i, b -> FileOutputStream("build/shots/110_report_page${i + 1}.png").use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

        // Leaving out situations and an entry
        val sink2 = BitmapSink(1f)
        Report(Typeface.SERIF, Typeface.SANS_SERIF, Typeface.DEFAULT_BOLD, null).render(
            sink2, ReportData(s.entries.value, s.moods.value, s.measures.value), ReportOptions(null, includeSituations = false, excluded = setOf(1L)), now,
        )
        assertTrue(sink2.pages.isNotEmpty())
    }
}
