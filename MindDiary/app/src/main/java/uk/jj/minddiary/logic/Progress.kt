// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Win
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Things the person has got through, drawn from the diary plus anything they've added themselves. */
object Wins {
    enum class Type(val label: String) { FEAR("Fear didn't happen"), COPED("Faced it and coped"), EASED("Feelings eased"), ACTION("Helpful action"), WROTE("Wrote it down"), OWN("My own") }
    const val DID = "Did: "
    data class Item(val key: String, val time: Long, val type: Type, val title: String, val detail: String, val entryId: Long = 0, val winId: Long = 0)

    fun all(entries: List<Entry>, own: List<Win>): List<Item> {
        val out = mutableListOf<Item>()
        entries.forEach { e ->
            val p = e.prediction
            if (p != null && p.checked) {
                when (p.outcome) {
                    Outcome.NO -> out += Item("f${e.id}", p.checkedAt.takeIf { it > 0 } ?: e.time, Type.FEAR, "It didn't happen", "I feared: ${p.text}", e.id)
                    Outcome.BETTER -> out += Item("f${e.id}", p.checkedAt.takeIf { it > 0 } ?: e.time, Type.FEAR, "Better than I feared", "I feared: ${p.text}", e.id)
                    else -> if ((p.coped ?: 0) >= 5) {
                        val real = p.actualBadness ?: p.badness
                        val how = if (real < p.badness) "It was $real/10, not the ${p.badness}/10 I feared." else "It was $real/10, and I coped (${p.coped}/10)."
                        out += Item("c${e.id}", p.checkedAt.takeIf { it > 0 } ?: e.time, Type.COPED, "I faced it and coped", "${p.text.trimEnd('.', ' ')}. $how", e.id)
                    }
                }
            }
            val sh = e.shift
            if (sh != null && sh >= 2f) {
                val hard = e.difficultRated
                val title = if (hard.isNotEmpty()) {
                    val before = hard.map { it.before }.average(); val after = hard.map { it.after!! }.average()
                    "Eased from ${Insights.fmt1(before.toFloat())} to ${Insights.fmt1(after.toFloat())}"
                } else "Felt better by ${Insights.fmt1(sh)} points"
                out += Item("e${e.id}", e.time, Type.EASED, title, e.headline.ifBlank { "Deep dive" }, e.id)
            }
            if (e.helpful.isNotBlank() && e.helpfulDoneAt > 0) out += Item("a${e.id}", e.helpfulDoneAt, Type.ACTION, e.helpful, "One helpful thing, done", e.id)
            val peak = e.peakBefore
            if (peak != null && peak >= 7) out += Item("w${e.id}", e.time, Type.WROTE, "Wrote it down at $peak/10", "Catching a thought when it's loud is the hardest time to do it.", e.id)
        }
        own.forEach {
            // Ticked on the Helpful actions screen: kept as the person's own win, shown as the action it was.
            if (it.text.startsWith(DID)) out += Item("o${it.id}", it.time, Type.ACTION, it.text.removePrefix(DID), "Helpful action, done", winId = it.id)
            else out += Item("o${it.id}", it.time, Type.OWN, it.text, "Added by me", winId = it.id)
        }
        return out.sortedByDescending { it.time }
    }
}

/** Patterns across the diary. Every figure comes from real entries; small numbers are labelled as such. */
object Patterns {
    enum class Range(val label: String, val days: Int?) { WEEK("7 days", 7), MONTH("30 days", 30), ALL("All time", null) }

    fun inRange(entries: List<Entry>, range: Range, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Entry> {
        val d = range.days ?: return entries
        val start = localDate(now, zone).minusDays((d - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        return entries.filter { it.time >= start }
    }

    fun moodsInRange(moods: List<Mood>, range: Range, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Mood> {
        val d = range.days ?: return moods
        val start = localDate(now, zone).minusDays((d - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        return moods.filter { it.time >= start }
    }

    /** Fears compared with what really happened. */
    data class Reality(
        val checked: Int,
        val didntHappen: Int,        // didn't happen + better than feared
        val happened: Int,           // partly + yes
        val coped: Int,
        val avgLikelihood: Int,      // how likely they felt, %
        val actualRate: Int,         // how often they came true, %, partly counts half
        val avgFearedBadness: Float,
        val avgActualBadness: Float, // 0 for fears that didn't happen
        val points: List<Pair<Int, Int>>, // feared badness -> actual badness, per fear, oldest first
    )

    fun reality(entries: List<Entry>): Reality? {
        val ps = entries.mapNotNull { it.prediction }.filter { it.checked }.sortedBy { it.checkedAt }
        if (ps.isEmpty()) return null
        val didnt = ps.count { it.outcome == Outcome.NO || it.outcome == Outcome.BETTER }
        val partly = ps.count { it.outcome == Outcome.PARTLY }
        val yes = ps.count { it.outcome == Outcome.YES }
        val actual = ps.map { p -> when (p.outcome) { Outcome.NO -> 0; Outcome.BETTER -> (p.actualBadness ?: (p.badness / 2)); else -> p.actualBadness ?: p.badness } }
        return Reality(
            checked = ps.size, didntHappen = didnt, happened = partly + yes,
            coped = ps.count { (it.outcome == Outcome.PARTLY || it.outcome == Outcome.YES) && (it.coped ?: 0) >= 5 },
            avgLikelihood = ps.map { it.likelihood }.average().roundToInt(),
            actualRate = (((yes + partly * 0.5) / ps.size) * 100).roundToInt(),
            avgFearedBadness = ps.map { it.badness }.average().toFloat(),
            avgActualBadness = actual.average().toFloat(),
            points = ps.zip(actual).map { (p, a) -> p.badness to a },
        )
    }

    enum class Part(val label: String) { MORNING("Morning"), AFTERNOON("Afternoon"), EVENING("Evening"), NIGHT("Night") }
    fun part(t: Long, zone: ZoneId = ZoneId.systemDefault()): Part = when (Instant.ofEpochMilli(t).atZone(zone).hour) {
        in 5..11 -> Part.MORNING
        in 12..16 -> Part.AFTERNOON
        in 17..21 -> Part.EVENING
        else -> Part.NIGHT
    }

    /** How many entries in each part of the day, and their average strongest feeling. */
    fun byPartOfDay(entries: List<Entry>, zone: ZoneId = ZoneId.systemDefault()): List<Triple<Part, Int, Float?>> =
        Part.entries.map { pt ->
            val es = entries.filter { part(it.time, zone) == pt }
            Triple(pt, es.size, es.mapNotNull { it.peakBefore }.takeIf { it.isNotEmpty() }?.average()?.toFloat())
        }

    /** Where or who, most often first, with the average strongest feeling. */
    fun byContext(entries: List<Entry>): List<Triple<String, Int, Float?>> =
        entries.flatMap { e -> e.where.map { it to e } }.groupBy({ it.first }, { it.second })
            .map { (tag, es) -> Triple(tag, es.size, es.mapNotNull { it.peakBefore }.takeIf { it.isNotEmpty() }?.average()?.toFloat()) }
            .sortedByDescending { it.second }

    /** The balanced thoughts that brought the biggest easing. */
    fun bestBalanced(entries: List<Entry>, n: Int = 3): List<Entry> =
        entries.filter { it.kind == Kind.DEEP && it.balanced.isNotBlank() && (it.shift ?: 0f) > 0f }.sortedByDescending { it.shift }.take(n)

    /** Daily average of "Right now" ratings, oldest first. */
    fun moodByDay(moods: List<Mood>, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, Float>> =
        moods.groupBy { localDate(it.time, zone) }.map { (d, ms) -> d to ms.map { it.level }.average().toFloat() }.sortedBy { it.first }

    /** Body areas named most. */
    fun topBody(entries: List<Entry>, n: Int = 4): List<Pair<String, Int>> =
        entries.flatMap { it.body }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }

    /** Helpful actions planned and done. */
    fun actions(entries: List<Entry>): Pair<Int, Int> {
        val planned = entries.filter { it.helpful.isNotBlank() }
        return planned.size to planned.count { it.helpfulDoneAt > 0 }
    }

    /** The most recent planned helpful action not yet done or skipped, within the last 3 days. */
    fun pendingAction(entries: List<Entry>, now: Long): Entry? =
        entries.firstOrNull { it.helpful.isNotBlank() && it.helpfulDoneAt == 0L && !it.helpfulSkipped && now - it.time < 3 * DAY_MS }
}
