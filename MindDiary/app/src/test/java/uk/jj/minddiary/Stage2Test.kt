// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Feeling
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Prediction
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.data.Win
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Patterns
import uk.jj.minddiary.logic.Wins
import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Stage2Test {
    private val now = 1_764_770_000_000L
    private val utc = ZoneOffset.UTC

    private fun pred(text: String, o: Outcome?, bad: Int = 8, actual: Int? = null, coped: Int? = null, likely: Int = 80) =
        Prediction(text, likely, bad, now - DAY_MS, o, actual, coped, checkedAt = if (o != null) now - 1000 else 0)

    private fun deep(id: Long, daysAgo: Int, before: Int, after: Int, p: Prediction? = null, balanced: String = "", where: List<String> = emptyList()) =
        Entry(id, now - daysAgo * DAY_MS, Kind.DEEP, thoughts = "t$id", feelings = listOf(Feeling("Anxious", "fearful", before, after)), prediction = p, balanced = balanced, where = where)

    @Test fun reality() {
        val list = listOf(
            deep(1, 1, 8, 4, pred("a", Outcome.NO, bad = 9, likely = 90)),
            deep(2, 2, 8, 4, pred("b", Outcome.BETTER, bad = 8, actual = 2, likely = 70)),
            deep(3, 3, 8, 4, pred("c", Outcome.PARTLY, bad = 7, actual = 3, coped = 7, likely = 60)),
            deep(4, 4, 8, 4, pred("d", Outcome.YES, bad = 6, actual = 6, coped = 3, likely = 80)),
            deep(5, 5, 8, 4, pred("e", null)),
        )
        val r = Patterns.reality(list)!!
        assertEquals(4, r.checked)
        assertEquals(2, r.didntHappen)
        assertEquals(2, r.happened)
        assertEquals(1, r.coped)
        assertEquals(75, r.avgLikelihood)
        assertEquals(38, r.actualRate) // (1 + 0.5) / 4
        assertEquals(7.5f, r.avgFearedBadness, 0.01f)
        assertEquals(2.75f, r.avgActualBadness, 0.01f) // 0 + 2 + 3 + 6
        assertNull(Patterns.reality(listOf(deep(9, 0, 5, 5))))
    }

    @Test fun winsComeFromRealEvents() {
        val list = listOf(
            deep(1, 1, 8, 4, pred("I'll be sacked", Outcome.NO)),
            deep(2, 2, 6, 5, pred("They'll laugh", Outcome.YES, actual = 4, coped = 8)),
            deep(3, 3, 5, 5, pred("Panic", Outcome.YES, actual = 8, coped = 2)),
            Entry(4, now - DAY_MS, Kind.RECORD, helpful = "Go for a walk", helpfulDoneAt = now - 500, feelings = listOf(Feeling("Sad", "sad", 7))),
        )
        val w = Wins.all(list, listOf(Win(9, now, "Went to the party")))
        val types = w.map { it.type }
        assertTrue(Wins.Type.FEAR in types)
        assertEquals(1, types.count { it == Wins.Type.COPED }) // the hard one isn't dressed up as a win
        assertEquals(1, types.count { it == Wins.Type.EASED }) // only entry 1 eased by 2 or more
        assertTrue(Wins.Type.ACTION in types)
        assertTrue(Wins.Type.WROTE in types) // wrote it down at 8 or 7
        assertEquals("Went to the party", w.first { it.type == Wins.Type.OWN }.title)
    }

    @Test fun patterns() {
        val morning = java.time.LocalDate.of(2026, 12, 1).atTime(8, 0).toInstant(utc).toEpochMilli()
        val night = java.time.LocalDate.of(2026, 12, 1).atTime(23, 30).toInstant(utc).toEpochMilli()
        val es = listOf(
            deep(1, 0, 9, 4, where = listOf("Work")).copy(time = night),
            deep(2, 0, 7, 4, where = listOf("Work", "Family")).copy(time = night + 60_000),
            deep(3, 0, 3, 2, where = listOf("Home")).copy(time = morning),
        )
        val parts = Patterns.byPartOfDay(es, utc)
        assertEquals(2, parts.first { it.first == Patterns.Part.NIGHT }.second)
        assertEquals(8f, parts.first { it.first == Patterns.Part.NIGHT }.third!!, 0.01f)
        assertEquals("Work", Patterns.byContext(es).first().first)
        val best = Patterns.bestBalanced(es.map { it.copy(balanced = "b${it.id}") })
        assertEquals(1L, best.first().id)
        val moods = listOf(Mood(1, morning, 6), Mood(2, morning + 1000, 4), Mood(3, morning + DAY_MS, 3))
        assertEquals(listOf(5f, 3f), Patterns.moodByDay(moods, utc).map { it.second })
    }

    @Test fun ranges() {
        val es = listOf(deep(1, 0, 5, 4), deep(2, 10, 5, 4), deep(3, 40, 5, 4))
        assertEquals(1, Patterns.inRange(es, Patterns.Range.WEEK, now).size)
        assertEquals(2, Patterns.inRange(es, Patterns.Range.MONTH, now).size)
        assertEquals(3, Patterns.inRange(es, Patterns.Range.ALL, now).size)
    }

    @Test fun pendingAction() {
        val e = Entry(1, now - DAY_MS, Kind.RECORD, helpful = "Text a friend")
        assertNotNull(Patterns.pendingAction(listOf(e), now))
        assertNull(Patterns.pendingAction(listOf(e.copy(helpfulDoneAt = now)), now))
        assertNull(Patterns.pendingAction(listOf(e.copy(helpfulSkipped = true)), now))
        assertNull(Patterns.pendingAction(listOf(e.copy(time = now - 4 * DAY_MS)), now))
        assertEquals(1 to 0, Patterns.actions(listOf(e)))
    }

    @Test fun balancedThoughtsBecomeCards() {
        val f = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")
        val s = Store(f, PlainSealer())
        s.saveEntry(deep(1, 0, 8, 4, balanced = "Even if it goes badly, I can cope"))
        assertEquals("Even if it goes badly, I can cope", s.cards.value.single().text)
        s.saveEntry(deep(1, 0, 8, 4, balanced = "I can cope"))
        assertEquals("I can cope", s.cards.value.single().text) // edited, not duplicated
        s.deleteCard(s.cards.value.single().id)
        s.saveEntry(deep(1, 0, 8, 4, balanced = "I can cope"))
        assertTrue(s.cards.value.isEmpty()) // removed cards don't come back
        s.updateSettings { it.copy(autoCards = false) }
        s.saveEntry(deep(2, 0, 8, 4, balanced = "Another"))
        assertTrue(s.cards.value.isEmpty())
        s.saveWin(Win(5, now, "Did: walk"))
        s.flush()
        val again = Store(f, PlainSealer())
        assertEquals(1, again.wins.value.size)
        assertFalse(again.settings.value.autoCards)
        assertEquals(listOf(1L), again.settings.value.hiddenCardEntries)
    }
}
