// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uk.jj.minddiary.data.Card
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Feeling
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.CrisisPhrases
import uk.jj.minddiary.logic.Wheel
import java.io.File
import java.nio.file.Files

/** Checks for the fixes made in 1.0.3. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Rev3FixesTest {
    private val now = 1_766_000_000_000L
    private fun tmp() = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")

    @Test fun supportPhrasesNeedWholeWords() {
        listOf("I want to diet", "I plan to take it easy", "I walked 5 kms").forEach { assertFalse(it, CrisisPhrases.matches(it)) }
        listOf("I want to die", "kms", "I took an overdose", "I plan to take my life").forEach { assertTrue(it, CrisisPhrases.matches(it)) }
    }

    @Test fun aFallInHopeIsNotProgress() {
        val lessHope = Entry(1, now, Kind.DEEP, feelings = listOf(Feeling("Hopeful", "happy", 8, 2)))
        assertTrue(lessHope.shift!! < 0f)
        val mixed = Entry(2, now, Kind.DEEP, feelings = listOf(Feeling("Anxious", "fearful", 8, 2), Feeling("Hopeful", "happy", 2, 8)))
        assertEquals(6f, mixed.shift!!, 0.001f)
    }

    @Test fun idsAskedForTogetherNeverMatch() {
        val s = Store(tmp(), PlainSealer())
        val ids = (1..5000).map { s.nextId() }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun deletingAnEntryTakesItsUntouchedCardOnly() {
        val s = Store(tmp(), PlainSealer())
        s.saveEntry(Entry(1, now, Kind.DEEP, balanced = "One balanced thought"))
        s.saveEntry(Entry(2, now, Kind.DEEP, balanced = "Another balanced thought"))
        val edited = s.cards.value.first { it.entryId == 2L }
        s.saveCard(edited.copy(text = "My own words"))
        s.deleteEntry(1); s.deleteEntry(2)
        assertFalse(s.cards.value.any { it.text == "One balanced thought" })
        assertTrue(s.cards.value.any { it.text == "My own words" && it.entryId == 0L })
    }

    @Test fun anEditedCardIsNotOverwrittenWhenTheEntryIsSavedAgain() {
        val s = Store(tmp(), PlainSealer())
        val e = Entry(1, now, Kind.DEEP, balanced = "Balanced")
        s.saveEntry(e)
        s.saveCard(s.cards.value.single().copy(text = "Reworded"))
        s.saveEntry(e.copy(helpfulDoneAt = now))
        assertEquals("Reworded", s.cards.value.single().text)
    }

    @Test fun aBackupOfTheWrongShapeChangesNothing() {
        val s = Store(tmp(), PlainSealer())
        s.saveEntry(Entry(1, now, Kind.QUICK, thoughts = "Keep me")); s.flush()
        val bad = JSONObject().put("app", "minddiary").put("entries", "not a list")
        assertFalse(s.importJson(bad.toString().toByteArray()))
        val badAccent = JSONObject(String(s.exportJson())).apply { getJSONObject("settings").put("accent", 99) }
        assertFalse(s.importJson(badAccent.toString().toByteArray()))
        assertEquals("Keep me", s.entries.value.single().thoughts)
    }

    @Test fun aDiaryThatCannotBeOpenedIsNeverWrittenOver() {
        val f = tmp()
        val good = Store(f, PlainSealer()); good.saveEntry(Entry(1, now, Kind.QUICK, thoughts = "Mine")); good.flush()
        val before = f.readBytes()
        val failing = object : uk.jj.minddiary.data.Sealer {
            override fun seal(plain: ByteArray) = PlainSealer().seal(plain)
            override fun open(sealed: ByteArray): ByteArray = throw IllegalStateException("not yet")
        }
        val s = Store(f, failing)
        assertTrue(s.openFailed.value)
        s.updateSettings { it.copy(onboarded = true, name = "New") }
        assertFalse(s.flush())
        assertTrue(f.readBytes().contentEquals(before))
    }

    @Test fun everyQuickFeelingResolves() {
        assertEquals(12, Wheel.quick.size)
        assertEquals("sad", Wheel.quick.first { it.first == "Sad" }.second)
    }

    @Test fun savesReportWhetherTheyReachedStorage() {
        val s = Store(tmp(), PlainSealer())
        s.saveEntry(Entry(1, now, Kind.QUICK, thoughts = "x"))
        assertTrue(s.flush())
        assertNotEquals(0, s.entries.value.size)
    }
}
