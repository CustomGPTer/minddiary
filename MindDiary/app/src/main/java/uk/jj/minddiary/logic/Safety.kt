// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Spots crisis language in free text. Whole phrases only, so everyday sayings such as
 * "this headache is killing me" or "I want to end it with my landlord" do not trigger it.
 */
object CrisisPhrases {

    private val patterns: List<Regex> = listOf(
        // "kms" as in the slang, not a distance ("I walked 5 kms").
        "suicide", "suicidal", "(?<![0-9])(?<![0-9] )kms",
        "kill(ing)? my ?self", "end(ing)? my (own )?life", "end(ing)? it all", "take my (own )?life",
        "end it(?! with| between| for (the|my|our) (relationship|friendship|contract|tenancy))(\\s*(now|tonight|today|soon))?\\s*([.!]|$)",
        "end it now", "end it tonight",
        "(want|wanna) to die", "wanna die", "wish i could die", "wish i (was|were) dead", "better off dead",
        "better off without me", "(do not|don't|dont) want to (be here|be alive|live|wake up)( any ?more)?",
        "no (reason|point) (to|in) (live|living|being alive|going on)", "not worth living",
        "(hurt|harm|cut|cutting|hurting|harming) my ?self", "self[- ]?harm(ing)?",
        "overdos(e|ed|ing)", "(can't|cant|cannot|can not) go on", "no way out",
        "not be here any ?more", "disappear for ?ever", "say goodbye for ?ever", "goodbye for ?ever",
        "(planning|plan) to (end|take) my (own )?life",
        // Whole words at both ends: "want to die" must not match "want to diet", nor "plan to take it" match "take it easy".
    ).map { Regex("(^|[^a-z])(?:$it)(?![a-z])", RegexOption.IGNORE_CASE) }

    fun normalise(text: String): String = text
        .lowercase()
        .replace('’', '\'').replace('‘', '\'')
        .replace(Regex("\\s+"), " ")
        .trim()

    fun matches(text: String): Boolean {
        if (text.isBlank()) return false
        val t = normalise(text)
        return patterns.any { it.containsMatchIn(t) }
    }
}

const val DAY_MS = 24L * 60 * 60 * 1000

fun epochDay(t: Long, zone: ZoneId = ZoneId.systemDefault()): Long = localDate(t, zone).toEpochDay()

/** The calendar day a moment falls on. (LocalDate.ofInstant needs Android 14, so this works on every version.) */
fun localDate(t: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()


/** A prediction is ready to check from the start of the day chosen: "Tomorrow" means from first thing tomorrow. */
fun checkDay(now: Long, days: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
    localDate(now, zone).plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()

/** Which of the check choices (1, 3, 7 or 14 days) a saved check date is closest to. */
fun daysAhead(written: Long, checkAt: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    val d = (localDate(checkAt, zone).toEpochDay() - localDate(written, zone).toEpochDay()).toInt()
    return listOf(1, 3, 7, 14).minByOrNull { kotlin.math.abs(it - d) } ?: 1
}
