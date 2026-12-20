// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Numbers drawn from the diary. Every figure is real data: nothing is hidden or made up. */
object Insights {

    data class Summary(
        val entries: Int,
        val thisWeek: Int,
        val reframed: Int,              // entries with a re-rating
        val avgShift: Float?,           // average fall in feeling strength, points
        val avgBeliefShift: Int?,       // average fall in belief, %
        val predictionsChecked: Int,
        val didntHappen: Int,           // Didn't happen or better than feared
        val coped: Int,                 // of the ones that happened at least partly, coped at 5+
        val happened: Int,              // happened at least partly
    )

    fun summary(entries: List<Entry>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Summary {
        val weekStart = localDate(now, zone).minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val shifts = entries.mapNotNull { it.shift }
        val beliefs = entries.mapNotNull { it.beliefShift }
        val checked = entries.mapNotNull { it.prediction }.filter { it.checked }
        val happened = checked.filter { it.outcome == Outcome.PARTLY || it.outcome == Outcome.YES }
        return Summary(
            entries = entries.size,
            thisWeek = entries.count { it.time >= weekStart },
            reframed = shifts.size,
            avgShift = shifts.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            avgBeliefShift = beliefs.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            predictionsChecked = checked.size,
            didntHappen = checked.count { it.outcome == Outcome.NO || it.outcome == Outcome.BETTER },
            coped = happened.count { (it.coped ?: 0) >= 5 },
            happened = happened.size,
        )
    }

    /** Predictions whose check date has come and that haven't been checked yet, oldest first. */
    fun due(entries: List<Entry>, now: Long): List<Entry> =
        entries.filter { val p = it.prediction; p != null && !p.checked && p.checkAt <= now }.sortedBy { it.prediction!!.checkAt }

    fun waiting(entries: List<Entry>, now: Long): List<Entry> =
        entries.filter { val p = it.prediction; p != null && !p.checked && p.checkAt > now }.sortedBy { it.prediction!!.checkAt }

    /** Most-named feelings, with how often. */
    fun topFeelings(entries: List<Entry>, n: Int = 5): List<Pair<String, Int>> =
        entries.flatMap { e -> e.feelings.map { it.word } }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }

    fun topTraps(entries: List<Entry>, n: Int = 5): List<Pair<String, Int>> =
        entries.flatMap { it.traps }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }

    /** One encouraging, true sentence for Today. Null when there isn't enough to say honestly. */
    fun headline(entries: List<Entry>, now: Long): String? {
        val s = summary(entries, now)
        return when {
            s.predictionsChecked >= 1 && s.didntHappen > 0 ->
                if (s.didntHappen == s.predictionsChecked) "None of the ${plural(s.predictionsChecked, "fear")} you've checked came true as feared."
                else "${s.didntHappen} of ${s.predictionsChecked} fears you've checked didn't come true as feared."
            s.avgShift != null && s.avgShift >= 0.5f && s.reframed >= 2 ->
                "Writing it through has eased your feelings by ${fmt1(s.avgShift)} points on average."
            s.thisWeek >= 2 -> "You've written ${s.thisWeek} entries this week. That's real practice."
            s.entries == 1 -> "Your first entry is in. That's the hardest one."
            else -> null
        }
    }

    fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
    fun fmt1(f: Float): String = if (abs(f - f.roundToInt()) < 0.05f) f.roundToInt().toString() else String.format(Locale.UK, "%.1f", f)

    fun latestMood(moods: List<Mood>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Mood? =
        moods.firstOrNull { epochDay(it.time, zone) == epochDay(now, zone) }
}

object Dates {
    private val day = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)
    private val dayShort = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

    fun zone(): ZoneId = ZoneId.systemDefault()
    fun dayLabel(t: Long, now: Long, zone: ZoneId = zone()): String {
        val d = localDate(t, zone)
        val today = localDate(now, zone)
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            today.plusDays(1) -> "Tomorrow"
            else -> if (d.year == today.year) day.format(d) else day.format(d) + " " + d.year
        }
    }
    /** For the middle of a sentence: "today", "tomorrow", "yesterday" or "on Sunday 6 December". */
    fun relative(t: Long, now: Long, zone: ZoneId = zone()): String = when (val l = dayLabel(t, now, zone)) {
        "Today", "Tomorrow", "Yesterday" -> l.lowercase()
        else -> "on $l"
    }
    fun long(t: Long, zone: ZoneId = zone()): String = day.format(Instant.ofEpochMilli(t).atZone(zone))
    fun short(t: Long, zone: ZoneId = zone()): String = dayShort.format(Instant.ofEpochMilli(t).atZone(zone))
    fun clock(t: Long, zone: ZoneId = zone()): String = time.format(Instant.ofEpochMilli(t).atZone(zone))
    fun greeting(now: Long, zone: ZoneId = zone()): String = when (Instant.ofEpochMilli(now).atZone(zone).hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
