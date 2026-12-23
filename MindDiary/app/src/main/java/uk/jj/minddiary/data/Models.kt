// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.data

import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Quick Thought, a 3-step Thought Record, or the full 7-step Deep Dive. */
enum class Kind(val label: String) { QUICK("Quick thought"), RECORD("Thought record"), DEEP("Deep dive") }

/** What actually happened to a prediction. */
enum class Outcome(val label: String) {
    NO("Didn't happen"), BETTER("Better than I feared"), PARTLY("Partly happened"), YES("It happened")
}

/** One feeling, rated 0 to 10 before writing and, after the Deep Dive, again afterwards. */
data class Feeling(val word: String, val family: String, val before: Int, val after: Int? = null) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("w", word); put("f", family); put("b", before); after?.let { put("a", it) }
    }
    companion object {
        fun fromJson(o: JSONObject) = Feeling(
            o.optString("w"), o.optString("f"), o.optInt("b", 5),
            if (o.has("a")) o.optInt("a") else null,
        )
    }
}

/** Something the person is afraid will happen, checked against what really happened later. */
data class Prediction(
    val text: String,
    val likelihood: Int = 70,        // 0..100 %
    val badness: Int = 7,            // 0..10, how bad it would be
    val checkAt: Long,
    val outcome: Outcome? = null,
    val actualBadness: Int? = null,  // 0..10, only when it happened at least partly
    val coped: Int? = null,          // 0..10, how well I coped
    val note: String = "",
    val checkedAt: Long = 0,
) {
    val checked get() = outcome != null
    fun toJson(): JSONObject = JSONObject().apply {
        put("t", text); put("l", likelihood); put("b", badness); put("at", checkAt)
        outcome?.let { put("o", it.name) }; actualBadness?.let { put("ab", it) }; coped?.let { put("c", it) }
        put("n", note); put("ca", checkedAt)
    }
    companion object {
        fun fromJson(o: JSONObject) = Prediction(
            text = o.optString("t"), likelihood = o.optInt("l", 70), badness = o.optInt("b", 7), checkAt = o.optLong("at"),
            outcome = o.optString("o").takeIf { it.isNotEmpty() }?.let { n -> Outcome.entries.firstOrNull { it.name == n } },
            actualBadness = if (o.has("ab")) o.optInt("ab") else null, coped = if (o.has("c")) o.optInt("c") else null,
            note = o.optString("n"), checkedAt = o.optLong("ca"),
        )
    }
}

/** One diary entry. Which parts are filled in depends on how far the person went. */
data class Entry(
    val id: Long,
    val time: Long,
    val kind: Kind,
    val situation: String = "",
    val where: List<String> = emptyList(),      // quick context tags: Work, Home, ...
    val thoughts: String = "",
    val hotThought: String = "",
    val beliefBefore: Int? = null,              // 0..100 %
    val beliefAfter: Int? = null,
    val feelings: List<Feeling> = emptyList(),
    val body: List<String> = emptyList(),       // body areas
    val sensations: List<String> = emptyList(),
    val urges: List<String> = emptyList(),      // what I felt like doing
    val did: String = "",                       // what I actually did
    val helpful: String = "",                   // one helpful action to add
    val helpfulDoneAt: Long = 0,                // when the helpful action was done (0 = not yet)
    val helpfulSkipped: Boolean = false,        // "not this time": stops asking, no judgement
    val traps: List<String> = emptyList(),
    val evidenceFor: List<String> = emptyList(),
    val evidenceAgainst: List<String> = emptyList(),
    val balanced: String = "",
    val prediction: Prediction? = null,
    val edited: Long = 0,
) {
    /** The strongest feeling before writing, 0..10. */
    val peakBefore: Int? get() = feelings.maxOfOrNull { it.before }
    /**
     * Average change for the better after the Deep Dive, in points (positive = better). A difficult feeling
     * getting weaker is better; a pleasant one (hopeful, calm, proud…) getting stronger is better, so a fall
     * in hope never counts as progress.
     */
    val shift: Float? get() {
        val rated = feelings.filter { it.after != null }
        if (rated.isEmpty()) return null
        return rated.map { f ->
            val change = (f.before - f.after!!).toFloat()
            if (uk.jj.minddiary.logic.Wheel.isPleasant(f.family)) -change else change
        }.average().toFloat()
    }

    /** The difficult feelings only (those that ease when things get better), for "eased from … to …". */
    val difficultRated: List<Feeling> get() = feelings.filter { it.after != null && !uk.jj.minddiary.logic.Wheel.isPleasant(it.family) }
    val beliefShift: Int? get() = if (beliefBefore != null && beliefAfter != null) beliefBefore - beliefAfter else null
    val headline: String get() = hotThought.ifBlank { thoughts }.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    fun allText(): String = listOf(situation, thoughts, hotThought, did, helpful, balanced, prediction?.text.orEmpty(), prediction?.note.orEmpty())
        .plus(evidenceFor).plus(evidenceAgainst).joinToString("\n")

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("time", time); put("kind", kind.name)
        put("situation", situation); put("where", JSONArray(where)); put("thoughts", thoughts); put("hot", hotThought)
        beliefBefore?.let { put("bb", it) }; beliefAfter?.let { put("ba", it) }
        put("feelings", JSONArray().apply { feelings.forEach { put(it.toJson()) } })
        put("body", JSONArray(body)); put("sens", JSONArray(sensations)); put("urges", JSONArray(urges))
        put("did", did); put("helpful", helpful); put("hdone", helpfulDoneAt); put("hskip", helpfulSkipped); put("traps", JSONArray(traps))
        put("for", JSONArray(evidenceFor)); put("against", JSONArray(evidenceAgainst)); put("balanced", balanced)
        prediction?.let { put("pred", it.toJson()) }
        put("edited", edited)
    }

    companion object {
        fun fromJson(o: JSONObject) = Entry(
            id = o.optLong("id"), time = o.optLong("time"),
            kind = Kind.entries.firstOrNull { it.name == o.optString("kind") } ?: Kind.QUICK,
            situation = o.optString("situation"), where = o.optJSONArray("where").strings(),
            thoughts = o.optString("thoughts"), hotThought = o.optString("hot"),
            beliefBefore = if (o.has("bb")) o.optInt("bb") else null, beliefAfter = if (o.has("ba")) o.optInt("ba") else null,
            feelings = o.optJSONArray("feelings").objects().map { Feeling.fromJson(it) },
            body = o.optJSONArray("body").strings(), sensations = o.optJSONArray("sens").strings(), urges = o.optJSONArray("urges").strings(),
            did = o.optString("did"), helpful = o.optString("helpful"), helpfulDoneAt = o.optLong("hdone"), helpfulSkipped = o.optBoolean("hskip"),
            traps = o.optJSONArray("traps").strings(),
            evidenceFor = o.optJSONArray("for").strings(), evidenceAgainst = o.optJSONArray("against").strings(),
            balanced = o.optString("balanced"), prediction = o.optJSONObject("pred")?.let { Prediction.fromJson(it) },
            edited = o.optLong("edited"),
        )
    }
}

/** A coping card: a balanced thought, or the person's own words, to read again when it's hard. */
data class Card(val id: Long, val text: String, val created: Long, val entryId: Long = 0, val favourite: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().apply { put("id", id); put("text", text); put("created", created); put("entry", entryId); put("fav", favourite) }
    companion object {
        fun fromJson(o: JSONObject) = Card(o.optLong("id"), o.optString("text"), o.optLong("created"), o.optLong("entry"), o.optBoolean("fav"))
    }
}

/** Something the person has got through, written in their own words. */
data class Win(val id: Long, val time: Long, val text: String) {
    fun toJson(): JSONObject = JSONObject().apply { put("id", id); put("time", time); put("text", text) }
    companion object { fun fromJson(o: JSONObject) = Win(o.optLong("id"), o.optLong("time"), o.optString("text")) }
}

/** One PHQ-9 or GAD-7 questionnaire. Scores are simply the sum of the answers (0 to 3 each). */
data class Measure(val id: Long, val time: Long, val kind: String, val answers: List<Int>, val difficulty: Int? = null) {
    val score get() = answers.sum()
    fun toJson(): JSONObject = JSONObject().apply { put("id", id); put("time", time); put("kind", kind); put("answers", JSONArray(answers)); difficulty?.let { put("diff", it) } }
    companion object {
        fun fromJson(o: JSONObject) = Measure(
            o.optLong("id"), o.optLong("time"), o.optString("kind"),
            o.optJSONArray("answers")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList(),
            if (o.has("diff")) o.optInt("diff") else null,
        )
    }
}

/** Gentle reminders. All off until the person turns them on. Wording never mentions feelings or thoughts. */
data class ReminderSettings(
    val daily: Boolean = false,
    val dailyMinute: Int = 20 * 60,
    val checks: Boolean = false,
    val checksMinute: Int = 10 * 60,
    val measures: Boolean = false,
    val quietStart: Int = 22 * 60,
    val quietEnd: Int = 7 * 60,
    val shownDay: Long = -1,
    val shownCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("daily", daily); put("dailyMinute", dailyMinute); put("checks", checks); put("checksMinute", checksMinute); put("measures", measures)
        put("quietStart", quietStart); put("quietEnd", quietEnd); put("shownDay", shownDay); put("shownCount", shownCount)
    }
    companion object {
        fun fromJson(o: JSONObject?) = if (o == null) ReminderSettings() else ReminderSettings(
            o.optBoolean("daily"), o.optInt("dailyMinute", 20 * 60), o.optBoolean("checks"), o.optInt("checksMinute", 10 * 60), o.optBoolean("measures"),
            o.optInt("quietStart", 22 * 60), o.optInt("quietEnd", 7 * 60), o.optLong("shownDay", -1), o.optInt("shownCount"),
        )
    }
}

/** "How are you right now?" from the Today screen. */
data class Mood(val id: Long, val time: Long, val level: Int) {
    fun toJson(): JSONObject = JSONObject().apply { put("id", id); put("time", time); put("level", level) }
    companion object { fun fromJson(o: JSONObject) = Mood(o.optLong("id"), o.optLong("time"), o.optInt("level")) }
}

data class Settings(
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Int = 0,
    val reduceMotion: Boolean = false,
    val screenPrivacy: Boolean = true,
    val appTitle: String = "Mind Diary",
    val launcherIcon: String = "teal",
    val launcherName: String = "minddiary",
    val lockEnabled: Boolean = false,
    val lockBiometric: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val pinLength: Int = 4,
    val crisisCardShownDay: Long = -1,
    val name: String = "",
    val autoCards: Boolean = true,
    val hiddenCardEntries: List<Long> = emptyList(),
    val measuresOn: Boolean = false,
    val reminders: ReminderSettings = ReminderSettings(),
    val lessonsRead: List<String> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("onboarded", onboarded); put("theme", theme.name); put("accent", accent); put("reduceMotion", reduceMotion)
        put("screenPrivacy", screenPrivacy); put("appTitle", appTitle); put("launcherIcon", launcherIcon); put("launcherName", launcherName)
        put("lockEnabled", lockEnabled); put("lockBiometric", lockBiometric); put("pinHash", pinHash); put("pinSalt", pinSalt); put("pinLength", pinLength)
        put("crisisCardShownDay", crisisCardShownDay); put("name", name)
        put("autoCards", autoCards); put("hiddenCards", JSONArray(hiddenCardEntries))
        put("measuresOn", measuresOn); put("reminders", reminders.toJson()); put("lessonsRead", JSONArray(lessonsRead))
    }
    companion object {
        fun fromJson(o: JSONObject) = Settings(
            onboarded = o.optBoolean("onboarded"),
            theme = ThemeMode.entries.firstOrNull { it.name == o.optString("theme") } ?: ThemeMode.SYSTEM,
            accent = o.optInt("accent", 0), reduceMotion = o.optBoolean("reduceMotion"), screenPrivacy = o.optBoolean("screenPrivacy", true),
            appTitle = o.optString("appTitle", "Mind Diary").ifBlank { "Mind Diary" },
            launcherIcon = o.optString("launcherIcon", "teal"), launcherName = o.optString("launcherName", "minddiary"),
            lockEnabled = o.optBoolean("lockEnabled"), lockBiometric = o.optBoolean("lockBiometric"),
            pinHash = o.optString("pinHash"), pinSalt = o.optString("pinSalt"), pinLength = o.optInt("pinLength", 4),
            crisisCardShownDay = o.optLong("crisisCardShownDay", -1), name = o.optString("name"),
            autoCards = o.optBoolean("autoCards", true),
            hiddenCardEntries = o.optJSONArray("hiddenCards")?.let { a -> (0 until a.length()).map { a.optLong(it) } } ?: emptyList(),
            measuresOn = o.optBoolean("measuresOn"), reminders = ReminderSettings.fromJson(o.optJSONObject("reminders")),
            lessonsRead = o.optJSONArray("lessonsRead").strings(),
        )
    }
}

fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }
fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
