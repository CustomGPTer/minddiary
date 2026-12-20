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
import uk.jj.minddiary.data.Sealer
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.CrisisPhrases
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Insights
import uk.jj.minddiary.logic.Pin
import uk.jj.minddiary.logic.ThoughtOrFeeling
import uk.jj.minddiary.logic.Traps
import uk.jj.minddiary.logic.Wheel
import uk.jj.minddiary.ui.Draft
import java.io.File
import java.nio.file.Files

class PlainSealer : Sealer {
    override fun seal(plain: ByteArray) = plain.reversedArray()
    override fun open(sealed: ByteArray) = sealed.reversedArray()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LogicTest {
    private val now = 1_764_770_000_000L

    @Test fun crisisPhrases() {
        listOf("I want to end it all", "sometimes I think about suicide", "I don't want to be here anymore", "I want to hurt myself", "I can't go on").forEach {
            assertTrue(it, CrisisPhrases.matches(it))
        }
        listOf("This headache is killing me", "I want to end it with my landlord", "I nearly died laughing", "Work was hard today").forEach {
            assertFalse(it, CrisisPhrases.matches(it))
        }
    }

    @Test fun trapSuggestions() {
        val s = Traps.suggest("I'll mess up the talk and everyone thinks I'm useless. I should be better than this.")
        assertTrue(s.containsAll(listOf("fortune", "mind", "label", "should")))
        assertTrue(Traps.suggest("Had a sandwich").isEmpty())
        assertEquals("fortune", Traps.suggest("I'm going to get a warning").first())
        assertEquals(12, Traps.all.size)
        assertEquals(Traps.all.size, Traps.all.map { it.id }.toSet().size)
    }

    @Test fun thoughtOrFeeling() {
        assertTrue(ThoughtOrFeeling.looksLikeThought("that nobody likes me"))
        assertTrue(ThoughtOrFeeling.looksLikeThought("like I'm going to fail this"))
        assertFalse(ThoughtOrFeeling.looksLikeThought("Anxious"))
        assertFalse(ThoughtOrFeeling.looksLikeThought("on edge"))
        assertTrue(ThoughtOrFeeling.thoughtDressedAsFeeling("I feel that my partner doesn't appreciate me"))
        assertFalse(ThoughtOrFeeling.thoughtDressedAsFeeling("My partner doesn't appreciate me"))
        assertEquals("My partner doesn't appreciate me", ThoughtOrFeeling.asThought("I feel that my partner doesn't appreciate me"))
        assertEquals("Everyone will laugh", ThoughtOrFeeling.asThought("feel like everyone will laugh"))
        assertEquals("They'll sack me", ThoughtOrFeeling.asThought("that they'll sack me"))
        assertEquals("Nobody listens", ThoughtOrFeeling.asThought("Nobody listens"))
    }

    @Test fun wheelWordsAreUnique() {
        val words = Wheel.allWords.map { it.first.lowercase() }
        assertEquals(words.size, words.toSet().size)
        assertEquals(7, Wheel.families.size)
        Wheel.quick.forEach { assertNotNull(Wheel.familyOf(it.first)) }
        assertEquals("fearful", Wheel.familyOf("anxious"))
        assertTrue(Wheel.search("anx").first().first == "Anxious")
    }

    @Test fun pin() {
        val salt = Pin.newSalt()
        val h = Pin.hash("2468", salt)
        assertTrue(Pin.check("2468", salt, h))
        assertFalse(Pin.check("2469", salt, h))
    }

    private fun entry(id: Long, daysAgo: Int, kind: Kind = Kind.DEEP, before: Int = 8, after: Int? = 5, pred: Prediction? = null) = Entry(
        id, now - daysAgo * DAY_MS, kind, situation = "At work", thoughts = "They think I'm useless", hotThought = "They think I'm useless",
        beliefBefore = 90, beliefAfter = if (after != null) 50 else null,
        feelings = listOf(Feeling("Anxious", "fearful", before, after), Feeling("Ashamed", "sad", before - 2, after?.minus(1))),
        traps = listOf("mind"), prediction = pred,
    )

    @Test fun shiftAndBelief() {
        val e = entry(1, 0)
        assertEquals(2.5f, e.shift!!, 0.01f)
        assertEquals(40, e.beliefShift)
        assertNull(entry(2, 0, Kind.RECORD, after = null).shift)
    }

    @Test fun insightsSummary() {
        val list = listOf(
            entry(1, 0, pred = Prediction("I'll be sacked", 80, 9, now - DAY_MS, Outcome.NO)),
            entry(2, 2, pred = Prediction("They'll laugh", 70, 6, now - DAY_MS, Outcome.YES, actualBadness = 3, coped = 7)),
            entry(3, 3, pred = Prediction("I'll panic", 60, 7, now - 1000)),
            entry(4, 5, pred = Prediction("Later", 60, 7, now + DAY_MS)),
            entry(5, 20, Kind.QUICK, after = null),
        )
        val s = Insights.summary(list, now)
        assertEquals(5, s.entries)
        assertEquals(4, s.thisWeek)
        assertEquals(2, s.predictionsChecked)
        assertEquals(1, s.didntHappen)
        assertEquals(1, s.happened)
        assertEquals(1, s.coped)
        assertEquals(listOf(3L), Insights.due(list, now).map { it.id })
        assertEquals(listOf(4L), Insights.waiting(list, now).map { it.id })
        assertEquals("1 of 2 fears you've checked didn't come true as feared.", Insights.headline(list, now))
        assertEquals("Anxious", Insights.topFeelings(list).first().first)
    }

    @Test fun headlineIsHonest() {
        assertNull(Insights.headline(emptyList(), now))
        // Two old deep dives with no change: nothing true and encouraging to claim, so no headline.
        val noChange = listOf(entry(1, 20, before = 6, after = 6), entry(2, 21, before = 6, after = 6))
        assertNull(Insights.headline(noChange, now))
    }

    @Test fun storeRoundTripIsSealed() {
        val f = File(Files.createTempDirectory("md").toFile(), "minddiary.dat")
        val s = Store(f, PlainSealer())
        val e = entry(1, 0, pred = Prediction("I'll be sacked", 80, 9, now + DAY_MS))
        s.saveEntry(e)
        s.saveMood(Mood(9, now, 6))
        s.updateSettings { it.copy(onboarded = true, name = "Jon", lockEnabled = true, pinHash = "h", pinSalt = "s") }
        s.flush()
        assertEquals('E'.code.toByte(), f.readBytes()[0])
        assertFalse(String(f.readBytes(), Charsets.UTF_8).contains("sacked"))
        val again = Store(f, PlainSealer())
        assertEquals(e, again.entries.value.single())
        assertEquals(6, again.moods.value.single().level)
        assertEquals("Jon", again.settings.value.name)
        again.clearAll(); again.flush()
        assertTrue(again.entries.value.isEmpty())
        assertTrue(again.settings.value.lockEnabled)
        assertEquals("h", again.settings.value.pinHash)
    }

    @Test fun draftToEntry() {
        val quick = Draft(null, now, Kind.QUICK).apply { thoughts = "I always get it wrong"; feelings.add(Feeling("Sad", "sad", 7)) }
        val q = quick.toEntry(1, now)
        assertEquals(Kind.QUICK, q.kind); assertNull(q.beliefBefore); assertNull(q.feelings.single().after)

        val deep = Draft(null, now, Kind.DEEP).apply {
            thoughts = "They'll laugh at me"; belief = 80; beliefAfter = 40
            feelings.add(Feeling("Anxious", "fearful", 8, 4)); feelings.add(Feeling("Scared", "fearful", 6))
            evidenceAgainst = listOf("Last time nobody laughed"); balanced = "Even if someone laughs, I'll cope"
            predText = "They'll laugh"; predDays = 3
        }
        val d = deep.toEntry(2, now)
        assertEquals(80, d.beliefBefore); assertEquals(40, d.beliefAfter)
        assertEquals(6, d.feelings[1].after) // unrated feelings keep their first rating
        assertEquals(uk.jj.minddiary.logic.checkDay(now, 3), d.prediction!!.checkAt)
        assertEquals("They'll laugh at me", d.headline)

        // Re-opening a checked prediction keeps its outcome
        val checked = d.copy(prediction = d.prediction!!.copy(outcome = Outcome.NO, checkedAt = now))
        val again = Draft(checked, now, Kind.DEEP).toEntry(2, now + 5)
        assertEquals(Outcome.NO, again.prediction!!.outcome)
        assertEquals(now + 5, again.edited)
    }
}
