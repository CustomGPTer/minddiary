// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

import uk.jj.minddiary.data.Measure
import uk.jj.minddiary.data.Settings

/**
 * The PHQ-9 (Kroenke, Spitzer and Williams, 2001) and GAD-7 (Spitzer, Kroenke, Williams and Löwe, 2006).
 * Both are free to use without permission, and are the measures NHS Talking Therapies uses.
 * Optional, off until turned on, and never a diagnosis.
 */
object Measures {
    const val PHQ9 = "phq9"
    const val GAD7 = "gad7"

    const val INTRO = "Over the last 2 weeks, how often have you been bothered by any of the following problems?"
    val answers = listOf("Not at all", "Several days", "More than half the days", "Nearly every day")

    val phq9 = listOf(
        "Little interest or pleasure in doing things",
        "Feeling down, depressed, or hopeless",
        "Trouble falling or staying asleep, or sleeping too much",
        "Feeling tired or having little energy",
        "Poor appetite or overeating",
        "Feeling bad about yourself, or that you are a failure or have let yourself or your family down",
        "Trouble concentrating on things, such as reading the newspaper or watching television",
        "Moving or speaking so slowly that other people could have noticed. Or the opposite: being so fidgety or restless that you have been moving around a lot more than usual",
        "Thoughts that you would be better off dead, or of hurting yourself in some way",
    )

    val gad7 = listOf(
        "Feeling nervous, anxious, or on edge",
        "Not being able to stop or control worrying",
        "Worrying too much about different things",
        "Trouble relaxing",
        "Being so restless that it is hard to sit still",
        "Becoming easily annoyed or irritable",
        "Feeling afraid, as if something awful might happen",
    )

    const val DIFFICULTY_Q = "If you checked off any problems, how difficult have these problems made it for you to do your work, take care of things at home, or get along with other people?"
    val difficulty = listOf("Not difficult at all", "Somewhat difficult", "Very difficult", "Extremely difficult")

    const val DUE_DAYS = 7L

    data class Band(val name: String, val range: IntRange, val level: Int, val meaning: String)

    val phqBands = listOf(
        Band("Minimal", 0..4, 0, "Your answers suggest low mood isn't getting in the way much at the moment."),
        Band("Mild", 5..9, 1, "Your answers suggest some low mood. Diary work like this is a good fit for this level."),
        Band("Moderate", 10..14, 2, "Your answers suggest low mood is having a real effect. Talking to your GP or NHS Talking Therapies could help, alongside your diary."),
        Band("Moderately severe", 15..19, 3, "Your answers suggest low mood is having a big effect. Please consider talking to your GP or NHS Talking Therapies."),
        Band("Severe", 20..27, 4, "Your answers suggest low mood is having a very big effect on your life. Please talk to your GP soon. You don't have to manage this on your own."),
    )

    val gadBands = listOf(
        Band("Minimal", 0..4, 0, "Your answers suggest anxiety isn't getting in the way much at the moment."),
        Band("Mild", 5..9, 1, "Your answers suggest some anxiety. Diary work like this is a good fit for this level."),
        Band("Moderate", 10..14, 2, "Your answers suggest anxiety is having a real effect. Talking to your GP or NHS Talking Therapies could help, alongside your diary."),
        Band("Severe", 15..21, 4, "Your answers suggest anxiety is having a big effect on your life. Please consider talking to your GP or NHS Talking Therapies."),
    )

    fun questions(kind: String) = if (kind == PHQ9) phq9 else gad7
    fun max(kind: String) = if (kind == PHQ9) 27 else 21
    fun title(kind: String) = if (kind == PHQ9) "Mood (PHQ-9)" else "Anxiety (GAD-7)"
    fun band(kind: String, score: Int): Band = (if (kind == PHQ9) phqBands else gadBands).first { score in it.range }

    /** Any answer above "Not at all" to the PHQ-9's last question means the support card should show straight away. */
    fun needsSupport(m: Measure): Boolean = m.kind == PHQ9 && m.answers.size == 9 && m.answers[8] > 0

    fun latest(all: List<Measure>, kind: String) = all.filter { it.kind == kind }.maxByOrNull { it.time }
    fun previous(all: List<Measure>, kind: String) = all.filter { it.kind == kind }.sortedByDescending { it.time }.getOrNull(1)

    /** A new pair is due a week after the last, or straight away if there's none yet. */
    fun due(all: List<Measure>, now: Long): Boolean {
        val last = all.maxByOrNull { it.time } ?: return true
        return now - last.time >= DUE_DAYS * DAY_MS
    }

    /**
     * Plain-English change. In NHS Talking Therapies a fall of 6 or more on the PHQ-9, or 4 or more on the GAD-7,
     * counts as a reliable improvement; smaller changes are described as slight.
     */
    fun change(current: Measure, previous: Measure?): String? {
        previous ?: return null
        val d = current.score - previous.score
        val reliable = if (current.kind == PHQ9) 6 else 4
        return when {
            d <= -reliable -> "${-d} points lower than last time: a real improvement."
            d >= reliable -> "$d points higher than last time. It may be a harder stretch. Be kind to yourself, and think about talking to someone."
            d < 0 -> "Slightly lower than last time (${previous.score})."
            d > 0 -> "Slightly higher than last time (${previous.score})."
            else -> "The same as last time."
        }
    }
}

/** When a reminder may show. Kept apart from Android so it can be tested. */
object ReminderRules {
    const val DAILY_CAP = 2

    enum class Kind { DAILY, CHECK, MEASURE }

    fun inQuiet(minute: Int, start: Int, end: Int): Boolean = when {
        start == end -> false
        start < end -> minute in start until end
        else -> minute >= start || minute < end
    }

    /** One that Android delivers a few minutes late still counts as its own time, so it isn't lost to quiet hours that have just begun. */
    fun minuteFor(now: Int, booked: Int): Int = if (now - booked in 0..15) booked else now

    fun shownToday(s: Settings, today: Long) = if (s.reminders.shownDay == today) s.reminders.shownCount else 0

    /**
     * A reminder shows only if it's turned on, still needed, outside quiet hours and within two a day.
     * The daily nudge is skipped on days something was already written.
     */
    fun allowed(kind: Kind, s: Settings, minuteNow: Int, today: Long, wroteToday: Boolean, checksDue: Boolean, measureDue: Boolean): Boolean {
        val r = s.reminders
        val wanted = when (kind) {
            Kind.DAILY -> r.daily && !wroteToday
            Kind.CHECK -> r.checks && checksDue
            Kind.MEASURE -> r.measures && s.measuresOn && measureDue
        }
        if (!wanted) return false
        if (inQuiet(minuteNow, r.quietStart, r.quietEnd)) return false
        return shownToday(s, today) < DAILY_CAP
    }

    fun afterShown(s: Settings, today: Long): Settings =
        s.copy(reminders = s.reminders.copy(shownDay = today, shownCount = shownToday(s, today) + 1))

    fun clock(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)
}
