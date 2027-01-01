// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Feeling
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Prediction
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Behaviour
import uk.jj.minddiary.logic.Body
import uk.jj.minddiary.logic.Context
import uk.jj.minddiary.logic.CrisisPhrases
import uk.jj.minddiary.logic.DAY_MS
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Prompts
import uk.jj.minddiary.logic.ThoughtOrFeeling
import uk.jj.minddiary.logic.Traps
import uk.jj.minddiary.logic.Wheel
import uk.jj.minddiary.logic.WhenToWrite
import uk.jj.minddiary.logic.checkDay
import uk.jj.minddiary.logic.daysAhead
import uk.jj.minddiary.logic.epochDay
import uk.jj.minddiary.logic.localDate

enum class Step(val label: String) {
    MIND("Your thought"), SITUATION("Situation"), THOUGHTS("Thoughts"), FEELINGS("Feelings"), BODY("Body and actions"),
    TRAPS("Thinking traps"), EVIDENCE("Evidence"), BALANCED("Balanced thought"), RERATE("Re-rate"), PREDICT("Prediction"),
}

fun stepsFor(kind: Kind): List<Step> = when (kind) {
    Kind.QUICK -> listOf(Step.MIND)
    Kind.RECORD -> listOf(Step.SITUATION, Step.THOUGHTS, Step.FEELINGS, Step.BODY)
    Kind.DEEP -> listOf(Step.SITUATION, Step.THOUGHTS, Step.FEELINGS, Step.BODY, Step.TRAPS, Step.EVIDENCE, Step.BALANCED, Step.RERATE, Step.PREDICT)
}

/** Everything being written, kept while the person moves between steps. */
class Draft(e: Entry?, now: Long, kind: Kind, preset: Int? = null) {
    var kind by mutableStateOf(e?.kind?.let { if (it.ordinal < kind.ordinal) kind else it } ?: kind)
    var id = e?.id
    var time by mutableStateOf(e?.time ?: now)
    var situation by mutableStateOf(e?.situation ?: "")
    val where: SnapshotStateList<String> = mutableStateListOf<String>().apply { addAll(e?.where.orEmpty()) }
    var thoughts by mutableStateOf(e?.thoughts ?: "")
    var hot by mutableStateOf(e?.hotThought ?: "")
    var belief by mutableIntStateOf(e?.beliefBefore ?: 70)
    var beliefTouched by mutableStateOf(e?.beliefBefore != null)
    var beliefAfter by mutableIntStateOf(e?.beliefAfter ?: (e?.beliefBefore ?: 70))
    val feelings: SnapshotStateList<Feeling> = mutableStateListOf<Feeling>().apply { addAll(e?.feelings.orEmpty()) }
    val body: SnapshotStateList<String> = mutableStateListOf<String>().apply { addAll(e?.body.orEmpty()) }
    val sensations: SnapshotStateList<String> = mutableStateListOf<String>().apply { addAll(e?.sensations.orEmpty()) }
    val urges: SnapshotStateList<String> = mutableStateListOf<String>().apply { addAll(e?.urges.orEmpty()) }
    var did by mutableStateOf(e?.did ?: "")
    var helpful by mutableStateOf(e?.helpful ?: "")
    val traps: SnapshotStateList<String> = mutableStateListOf<String>().apply { addAll(e?.traps.orEmpty()) }
    var evidenceFor by mutableStateOf(e?.evidenceFor.orEmpty())
    var evidenceAgainst by mutableStateOf(e?.evidenceAgainst.orEmpty())
    /** Evidence typed but not yet added with +. It's kept rather than lost when the person moves on. */
    var pendingFor by mutableStateOf("")
    var pendingAgainst by mutableStateOf("")

    /** A feeling typed but not picked or added yet. */
    var pendingFeeling by mutableStateOf("")
    /** The time follows when the writing began, unless the person says otherwise. */
    var timed by mutableStateOf(false)
    var began by mutableStateOf(false)
    var whenIdx by mutableIntStateOf(0)

    /** What a typed feeling would be saved as, or null when it's only a search or reads like a thought. */
    fun typedFeeling(): Pair<String, String>? {
        val q = pendingFeeling.trim()
        if (q.isEmpty()) return null
        val found = Wheel.search(q)
        found.firstOrNull { it.first.equals(q, ignoreCase = true) }?.let { return it }
        return if (found.isEmpty() && !ThoughtOrFeeling.looksLikeThought(q)) q.replaceFirstChar { it.uppercase() } to "other" else null
    }

    fun words(): org.json.JSONObject = org.json.JSONObject().apply {
        fun list(l: List<String>) = org.json.JSONArray(l)
        put("kind", kind.name); id?.let { put("id", it) }; put("time", time); put("timed", timed); put("began", began); put("when", whenIdx)
        put("situation", situation); put("where", list(where)); put("thoughts", thoughts); put("hot", hot); put("belief", belief); put("touched", beliefTouched); put("after", beliefAfter)
        put("feelings", org.json.JSONArray().apply { feelings.forEach { put(it.toJson()) } }); put("body", list(body)); put("sens", list(sensations)); put("urges", list(urges))
        put("did", did); put("helpful", helpful); put("traps", list(traps)); put("for", list(evidenceFor)); put("against", list(evidenceAgainst))
        put("typedFor", pendingFor); put("typedAgainst", pendingAgainst); put("typedFeeling", pendingFeeling); put("balanced", balanced)
        put("pred", predText); put("likely", predLikely); put("bad", predBad); put("days", predDays); put("predTouched", predTouched); put("quick", quickLevel)
    }

    fun read(o: org.json.JSONObject) {
        fun list(k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getString(it) } }
        fun SnapshotStateList<String>.fill(k: String) { val l = list(k); clear(); addAll(l) }
        kind = Kind.valueOf(o.getString("kind")); id = if (o.has("id")) o.getLong("id") else id; time = o.getLong("time"); timed = o.getBoolean("timed"); began = o.getBoolean("began"); whenIdx = o.getInt("when")
        situation = o.getString("situation"); where.fill("where"); thoughts = o.getString("thoughts"); hot = o.getString("hot"); belief = o.getInt("belief"); beliefTouched = o.getBoolean("touched"); beliefAfter = o.getInt("after")
        val f = o.getJSONArray("feelings").let { a -> (0 until a.length()).map { Feeling.fromJson(a.getJSONObject(it)) } }; feelings.clear(); feelings.addAll(f)
        body.fill("body"); sensations.fill("sens"); urges.fill("urges"); did = o.getString("did"); helpful = o.getString("helpful"); traps.fill("traps"); evidenceFor = list("for"); evidenceAgainst = list("against")
        pendingFor = o.getString("typedFor"); pendingAgainst = o.getString("typedAgainst"); pendingFeeling = o.getString("typedFeeling"); balanced = o.getString("balanced")
        predText = o.getString("pred"); predLikely = o.getInt("likely"); predBad = o.getInt("bad"); predDays = o.getInt("days"); predTouched = o.getBoolean("predTouched"); quickLevel = o.getInt("quick")
    }

    fun commitPending() {
        typedFeeling()?.let { (w, f) -> if (feelings.none { it.word == w }) feelings.add(Feeling(w, f, defaultLevel)); pendingFeeling = "" }
        if (pendingFor.isNotBlank()) { evidenceFor = evidenceFor + pendingFor.trim(); pendingFor = "" }
        if (pendingAgainst.isNotBlank()) { evidenceAgainst = evidenceAgainst + pendingAgainst.trim(); pendingAgainst = "" }
    }
    var balanced by mutableStateOf(e?.balanced ?: "")
    var predText by mutableStateOf(e?.prediction?.text ?: "")
    var predLikely by mutableIntStateOf(e?.prediction?.likelihood ?: 70)
    var predBad by mutableIntStateOf(e?.prediction?.badness ?: 7)
    /** How many days ahead to check. For an entry being edited, the choice it was saved with. */
    var predDays by mutableIntStateOf(e?.prediction?.takeIf { !it.checked }?.let { daysAhead(e.time, it.checkAt) } ?: 1)
    var predTouched by mutableStateOf(false)
    var quickLevel by mutableIntStateOf(preset ?: e?.feelings?.firstOrNull()?.before ?: 6)
    /** The starting rating for a feeling picked on the wheel: the "Right now" level if writing came from there. */
    val defaultLevel = preset ?: 6
    private val original = e

    /** The thought worked on in the Deep Dive. */
    val focusThought: String get() = hot.takeIf { it.isNotBlank() && thoughts.contains(it) } ?: thoughts.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    fun hasContent() = pendingFeeling.isNotBlank() || pendingFor.isNotBlank() || pendingAgainst.isNotBlank() || situation.isNotBlank() || thoughts.isNotBlank() || feelings.isNotEmpty() || balanced.isNotBlank()

    /** True when an entry being edited has been changed. */
    fun changedFrom(e: Entry): Boolean = toEntry(e.id, e.edited).copy(edited = 0) != e.copy(edited = 0)

    fun toEntry(id: Long, now: Long): Entry {
        val deep = kind == Kind.DEEP
        val typed = predText.trim()
        val checkedBefore = original?.prediction?.takeIf { it.checked }
        // A checked prediction is a record of what happened. Clearing it removes it (as the button says);
        // writing a different fear starts a new prediction rather than carrying the old result over to it.
        val pred = if (checkedBefore != null && deep) {
            when {
                typed.isEmpty() -> null
                typed == checkedBefore.text -> checkedBefore.copy(likelihood = predLikely, badness = predBad)
                else -> Prediction(typed, predLikely, predBad, checkDay(now, predDays))
            }
        } else typed.takeIf { deep && it.isNotEmpty() }?.let {
                val keep = original?.prediction?.takeIf { p -> p.text == it && !predTouched }
                Prediction(it, predLikely, predBad, keep?.checkAt ?: checkDay(now, predDays))
            }
        val hotNow = hot.trim().takeIf { it.isNotEmpty() && thoughts.contains(it) }.orEmpty()
        return Entry(
            id = id, time = time, kind = kind,
            situation = situation.trim(), where = where.toList(), thoughts = thoughts.trim(), hotThought = hotNow,
            beliefBefore = if (kind != Kind.QUICK && (beliefTouched || thoughts.isNotBlank())) belief else null,
            beliefAfter = if (deep) beliefAfter else null,
            feelings = feelings.map { if (deep) it.copy(after = it.after ?: it.before) else it.copy(after = null) },
            body = body.toList(), sensations = sensations.toList(), urges = urges.toList(), did = did.trim(), helpful = helpful.trim(),
            helpfulDoneAt = original?.takeIf { it.helpful == helpful.trim() }?.helpfulDoneAt ?: 0,
            helpfulSkipped = original?.takeIf { it.helpful == helpful.trim() }?.helpfulSkipped ?: false,
            traps = if (deep) traps.toList() else original?.traps.orEmpty(),
            evidenceFor = if (deep) evidenceFor else original?.evidenceFor.orEmpty(),
            evidenceAgainst = if (deep) evidenceAgainst else original?.evidenceAgainst.orEmpty(),
            balanced = if (deep) balanced.trim() else original?.balanced.orEmpty(),
            prediction = if (deep) pred else original?.prediction,
            edited = if (original != null) now else 0,
        )
    }

    fun allText() = listOf(situation, thoughts, hot, did, helpful, balanced, predText).plus(evidenceFor).plus(evidenceAgainst).plus(feelings.map { it.word }).joinToString("\n")
}

@Composable
fun WriteFlow(store: Store, platform: Platform, nav: Nav, kind: Kind, editId: Long?, deepen: Boolean, preset: Int?) {
    val p = LocalPalette.current
    val existing = remember(editId) { editId?.let { id -> store.entries.value.firstOrNull { it.id == id } } }
    val draft = rememberDraft("entry") { Draft(existing, platform.now(), if (deepen) Kind.DEEP else kind, preset) }
    val steps = stepsFor(draft.kind)
    var index by rememberDraft("step") { mutableIntStateOf(if (deepen) steps.indexOf(Step.TRAPS).coerceAtLeast(0) else 0) }
    var forward by remember { mutableStateOf(true) }
    var confirmLeave by remember { mutableStateOf(false) }
    val step = steps[index.coerceIn(0, steps.lastIndex)]
    val isLast = index >= steps.lastIndex

    // Shown once for each entry that needs it, so a mistaken match earlier in the day never holds back the card
    // for a later entry, and the same entry doesn't bring it up again at every step.
    var crisisShown by rememberDraft("crisisShown") { mutableStateOf(false) }
    fun checkCrisis() {
        if (!crisisShown && CrisisPhrases.matches(draft.allText())) {
            crisisShown = true
            store.updateSettings { it.copy(crisisCardShownDay = epochDay(platform.now())) }
            nav.support = true
        }
    }

    val saveScope = androidx.compose.runtime.rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    fun save() {
        if (saving) return
        draft.commitPending()
        // Something typed as a feeling that reads like a thought is kept as one, as the page suggests, rather than lost.
        if (ThoughtOrFeeling.looksLikeThought(draft.pendingFeeling)) draft.thoughts = (draft.thoughts.trimEnd() + "\n" + ThoughtOrFeeling.asThought(draft.pendingFeeling)).trim()
        draft.pendingFeeling = ""
        checkCrisis()
        val now = platform.now()
        val e = draft.toEntry(draft.id ?: store.nextId(), now)
        if (draft.id == null) draft.id = e.id
        store.saveEntry(e)
        saving = true
        // "Saved" only once the entry is really in storage. If it isn't, the writing stays on screen to try again.
        saveScope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { store.flush() }
            saving = false
            if (!ok) {
                platform.toast("Your entry couldn't be saved to the phone's storage. It's still here: tap Save to try again.")
                return@launch
            }
            val newlyDeep = e.kind == Kind.DEEP && existing?.kind != Kind.DEEP
            if (existing != null && !newlyDeep && e.kind == existing.kind) nav.back() else nav.replace(Route.Saved(e.id))
        }
    }

    fun next() { draft.commitPending(); checkCrisis(); forward = true; index++ }
    fun wouldLose() = if (existing == null) draft.hasContent() else (draft.changedFrom(existing) || draft.pendingFeeling.isNotBlank() || draft.pendingFor.isNotBlank() || draft.pendingAgainst.isNotBlank())
    fun leave() { if (wouldLose()) confirmLeave = true else nav.back() }
    fun back() { draft.commitPending(); if (index > 0 && !(deepen && steps[index] == Step.TRAPS && existing == null)) { forward = false; index-- } else leave() }

    BackHandler { back() }
    val kept = LocalDraft.current
    val lose = wouldLose()
    // Timed from when something is first written, not from when the page was opened.
    val starting = existing == null && !draft.began && draft.hasContent()
    androidx.compose.runtime.SideEffect {
        kept?.unsaved = lose
        if (starting) { draft.began = true; if (!draft.timed) draft.time = platform.now() }
    }
    val reduceMotion = LocalReduceMotion.current

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(draft.kind.label, onBack = { leave() }, closeIcon = Icons.Outlined.Close)
        if (steps.size > 1) {
            val frac by animateFloatAsState((index + 1f) / steps.size, tween(420), label = "progress")
            Column(Modifier.padding(horizontal = 24.dp)) {
                ProgressLine(frac, p.accent, Modifier.fillMaxWidth())
                Gap(8.dp)
                Text("Step ${index + 1} of ${steps.size} · ${step.label}", style = Type.small, color = p.inkSoft)
            }
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (forward) 1 else -1
                if (reduceMotion) fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                else (slideInHorizontally(tween(340)) { dir * it / 5 } + fadeIn(tween(300))) togetherWith (slideOutHorizontally(tween(260)) { -dir * it / 5 } + fadeOut(tween(180)))
            },
            modifier = Modifier.weight(1f), label = "step",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 18.dp, bottom = 24.dp)) {
                when (s) {
                    Step.MIND -> MindStep(draft)
                    Step.SITUATION -> SituationStep(draft, platform.now())
                    Step.THOUGHTS -> ThoughtsStep(draft)
                    Step.FEELINGS -> FeelingsStep(draft)
                    Step.BODY -> BodyStep(draft)
                    Step.TRAPS -> TrapsStep(draft)
                    Step.EVIDENCE -> EvidenceStep(draft)
                    Step.BALANCED -> BalancedStep(draft)
                    Step.RERATE -> RerateStep(draft)
                    Step.PREDICT -> PredictStep(draft)
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(p.bg).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            when {
                draft.kind == Kind.QUICK -> {
                    PrimaryButton("Save", Modifier.fillMaxWidth().testTag("save"), enabled = draft.thoughts.isNotBlank()) { save() }
                    Gap(8.dp)
                    SecondaryButton("Go further: a full thought record", Modifier.fillMaxWidth().testTag("further")) {
                        draft.kind = Kind.RECORD; forward = true; index = 0
                    }
                }
                draft.kind == Kind.RECORD && isLast -> {
                    PrimaryButton("Save", Modifier.fillMaxWidth().testTag("save")) { save() }
                    Gap(8.dp)
                    SecondaryButton("Go further: test the thought", Modifier.fillMaxWidth().testTag("further")) {
                        draft.kind = Kind.DEEP; forward = true; index++
                    }
                }
                isLast -> PrimaryButton(if (draft.predText.isBlank()) "Save without a prediction" else "Save", Modifier.fillMaxWidth().testTag("save")) { save() }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (step == Step.BODY || step == Step.PREDICT) { TextButtonCalm("Skip") { next() }; Spacer(Modifier.width(8.dp)) }
                    PrimaryButton("Next", Modifier.weight(1f).testTag("next"), enabled = canGo(step, draft)) { next() }
                }
            }
        }
    }

    if (confirmLeave && !LocalLocked.current) AlertDialog(
        onDismissRequest = { confirmLeave = false }, containerColor = p.surface,
        title = { Text("Leave without saving?", style = Type.heading, color = p.ink) },
        text = { Text(if (existing == null) "What you've written so far won't be kept." else "Your changes to this entry won't be kept.", style = Type.body, color = p.inkSoft) },
        confirmButton = { TextButtonCalm("Leave", color = p.danger) { confirmLeave = false; checkCrisis(); nav.back() } },
        dismissButton = { TextButtonCalm("Keep writing", color = p.ink) { confirmLeave = false } },
    )
}

private fun canGo(step: Step, d: Draft): Boolean = when (step) {
    Step.THOUGHTS -> d.thoughts.isNotBlank()
    Step.FEELINGS -> d.feelings.isNotEmpty() || d.typedFeeling() != null
    else -> true
}

@Composable
private fun MindStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("What is going through my mind?", "Write it just as it comes. No need for full sentences.")
    Field(d.thoughts, { d.thoughts = it }, "I keep thinking that…", minHeight = 160.dp, tag = "mind")
    Nudge(ThoughtOrFeeling.thoughtDressedAsFeeling(d.thoughts), "\"I feel that…\" is usually a thought, not a feeling. That's fine here: it's exactly what to catch.")
    SectionLabel("How strong is the feeling? (optional)")
    ChipFlow {
        Wheel.quick.forEach { (w, f) ->
            val on = d.feelings.any { it.word == w }
            SelectChip(w, on, tint = familyColor(f, p.dark)) {
                if (on) d.feelings.removeAll { it.word == w } else d.feelings.add(Feeling(w, f, d.quickLevel))
            }
        }
    }
    if (d.feelings.isNotEmpty()) {
        Gap(16.dp)
        RatingRow(levelWord(d.quickLevel), d.quickLevel, 10, p.level(d.quickLevel)) { v ->
            d.quickLevel = v
            val copy = d.feelings.map { it.copy(before = v) }; d.feelings.clear(); d.feelings.addAll(copy)
        }
    }
    Gap(20.dp)
    BannerLine()
}

@Composable
private fun SituationStep(d: Draft, now: Long) {
    StepHeader("What was happening?", "Where were you, who with, what were you doing? Just the facts, as a camera would see them.")
    Field(d.situation, { d.situation = it }, "I was at…", minHeight = 120.dp, tag = "situation")
    SectionLabel("Where or who (optional)")
    ChipFlow { Context.tags.forEach { t -> SelectChip(t, t in d.where) { if (t in d.where) d.where.remove(t) else d.where.add(t) } } }
    SectionLabel("When")
    if (d.id != null) {
        // An entry being edited keeps the time it was written.
        Text("${Dates.dayLabel(d.time, now)} at ${Dates.clock(d.time)}", style = Type.body, color = LocalPalette.current.ink)
    } else {
        val opts = listOf("Just now", "Earlier today", "Yesterday")
        fun timeFor(i: Int): Long = when (i) {
            0 -> now
            1 -> maxOf(now - 3 * 3_600_000L, localDate(now).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
            // One calendar day back at the same clock time, so a clock change never lands on the wrong day.
            else -> java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).minusDays(1).toInstant().toEpochMilli()
        }
        Segmented(opts, d.whenIdx) { i -> d.whenIdx = i; d.timed = i != 0; d.time = timeFor(i) }
    }
}

@Composable
private fun ThoughtsStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("What went through my mind?", "The thoughts or pictures that popped up. They're often quick and automatic.")
    Field(d.thoughts, { d.thoughts = it }, "I thought…", minHeight = 140.dp, tag = "thoughts")
    Nudge(ThoughtOrFeeling.thoughtDressedAsFeeling(d.thoughts), "\"I feel that…\" is a thought dressed as a feeling. Write it as the thought: you'll name the feeling next.",
        action = "Tidy it") { d.thoughts = ThoughtOrFeeling.asThought(d.thoughts) }
    val lines = d.thoughts.split(Regex("[\\n.!?]+")).map { it.trim() }.filter { it.length > 3 }.distinct()
    if (lines.size > 1) {
        SectionLabel("Which thought upsets you most?")
        Text("This is the \"hot thought\": the one carrying the strongest feeling.", style = Type.small, color = p.inkSoft)
        Gap(10.dp)
        ChipFlow { lines.take(6).forEach { l -> SelectChip(l, d.hot == l) { d.hot = if (d.hot == l) "" else l } } }
    }
    SectionLabel("How much do I believe it right now?")
    RatingRow(beliefWord(d.belief), d.belief, 100, p.accent, suffix = "%") { d.belief = it; d.beliefTouched = true; d.beliefAfter = it }
    Gap(18.dp)
    BannerLine()
}

fun beliefWord(v: Int) = when {
    v >= 90 -> "Completely"
    v >= 65 -> "Strongly"
    v >= 35 -> "Partly"
    v > 0 -> "A little"
    else -> "Not at all"
}

@Composable
private fun FeelingsStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("What did I feel?", "Pick as many as fit, then rate each one. Feelings are usually one word.")
    var q by d::pendingFeeling
    Field(q, { q = it }, "Search feelings", single = true, tag = "feeling_search")
    val found = Wheel.search(q)
    if (q.isNotBlank()) {
        Gap(10.dp)
        if (found.isNotEmpty()) ChipFlow {
            found.take(10).forEach { (w, f) -> SelectChip(w, d.feelings.any { it.word == w }, tint = familyColor(f, p.dark)) { toggleFeeling(d, w, f); q = "" } }
        }
        val looks = ThoughtOrFeeling.looksLikeThought(q)
        Nudge(looks, "That sounds more like a thought than a feeling. Move it to your thoughts?", action = "Move") {
            d.thoughts = (d.thoughts.trimEnd() + "\n" + ThoughtOrFeeling.asThought(q)).trim(); q = ""
        }
        if (found.isEmpty() && !looks) {
            Gap(10.dp)
            SecondaryButton("Add \"${q.trim()}\"", Modifier.fillMaxWidth()) { toggleFeeling(d, q.trim().replaceFirstChar { it.uppercase() }, "other"); q = "" }
        }
    }
    Gap(14.dp)
    FeelingsWheel(d.feelings.map { it.word }.toSet(), { w, f -> toggleFeeling(d, w, f) })
    if (d.feelings.isNotEmpty()) {
        SectionLabel("How strong is each one?")
        d.feelings.forEachIndexed { i, f ->
            CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).animateContentSize(), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(familyColor(f.family, p.dark), 12.dp); Spacer(Modifier.width(10.dp))
                    Text(f.word, style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                    Text("${f.before}/10", style = Type.heading, color = p.level(f.before))
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { d.feelings.removeAt(i) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, "Remove ${f.word}", tint = p.inkSoft, modifier = Modifier.size(18.dp))
                    }
                }
                LevelSlider(f.before.toFloat(), familyColor(f.family, p.dark), { v -> d.feelings[i] = f.copy(before = Math.round(v), after = null) })
            }
        }
    } else {
        Gap(8.dp)
        Text("Tap a family on the wheel, then the words that fit.", style = Type.small, color = p.inkFaint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

private fun toggleFeeling(d: Draft, w: String, f: String) {
    if (d.feelings.any { it.word == w }) d.feelings.removeAll { it.word == w } else d.feelings.add(Feeling(w, f, d.defaultLevel))
}

@Composable
private fun BodyStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("Body and actions", "Optional. Noticing your body and what you felt like doing completes the picture.")
    Text("WHERE DID I FEEL IT?", style = Type.label, color = p.inkSoft)
    Gap(8.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BodyMap(d.body.toSet(), { id -> if (id in d.body) d.body.remove(id) else d.body.add(id) })
    }
    Gap(8.dp)
    ChipFlow { Body.areas.forEach { a -> SelectChip(a.name, a.id in d.body) { if (a.id in d.body) d.body.remove(a.id) else d.body.add(a.id) } } }
    SectionLabel("What did I notice?")
    ChipFlow { Body.sensations.forEach { s -> SelectChip(s, s in d.sensations) { if (s in d.sensations) d.sensations.remove(s) else d.sensations.add(s) } } }
    SectionLabel("What did I feel like doing?")
    ChipFlow { Behaviour.urges.forEach { s -> SelectChip(s, s in d.urges) { if (s in d.urges) d.urges.remove(s) else d.urges.add(s) } } }
    SectionLabel("What did I actually do?")
    Field(d.did, { d.did = it }, "I…", minHeight = 80.dp, tag = "did")
    SectionLabel("One helpful thing I could add")
    Text(WhenToWrite.reminders[0], style = Type.small, color = p.inkSoft)
    Gap(10.dp)
    ChipFlow { Behaviour.helpful.forEach { s -> SelectChip(s, d.helpful == s) { d.helpful = if (d.helpful == s) "" else s } } }
    Gap(10.dp)
    Field(if (d.helpful in Behaviour.helpful) "" else d.helpful, { d.helpful = it }, "Or write your own", single = true)
}

@Composable
private fun TrapsStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("Spot the thinking traps", "Our minds take shortcuts when we're upset. Which ones might be at work here? Pick any that fit.")
    QuoteCard(d.focusThought)
    Gap(16.dp)
    val suggested = remember(d.focusThought, d.thoughts) { Traps.suggest(d.thoughts + "\n" + d.hot).take(3) }
    val ordered = Traps.all.sortedBy { if (it.id in suggested) suggested.indexOf(it.id) else 99 }
    ordered.forEach { t ->
        val on = t.id in d.traps
        var open by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(22.dp))
                .background(if (on) p.accentSoft else p.surface).border(if (on) 1.5.dp else 1.dp, if (on) p.accent else p.line, RoundedCornerShape(22.dp))
                .toggleable(on, role = androidx.compose.ui.semantics.Role.Checkbox) { if (on) d.traps.remove(t.id) else d.traps.add(t.id) }.testTag("trap_${t.id}")
                .padding(16.dp).animateContentSize(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.name, style = Type.bodyMedium, color = p.ink)
                        if (t.id in suggested) { Spacer(Modifier.width(8.dp)); Pill("Might fit", p.accent) }
                    }
                    Text(t.what, style = Type.small, color = p.inkSoft)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { open = !open }, contentAlignment = Alignment.Center) {
                    Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, "More about ${t.name}", tint = p.inkSoft)
                }
            }
            if (open) {
                Gap(8.dp)
                Text("For example: ${t.example}", style = Type.small, color = p.inkSoft)
                Gap(4.dp)
                Text("Ask yourself: ${t.ask}", style = Type.smallMedium, color = p.ink)
            }
        }
    }
}

@Composable
private fun EvidenceStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("Weigh the evidence", "Like a fair judge: facts, not feelings. What supports the thought, and what doesn't fit?")
    QuoteCard(d.focusThought)
    SectionLabel("What supports it?")
    Text(Prompts.forIt.joinToString("  ·  "), style = Type.small, color = p.inkSoft)
    Gap(10.dp)
    ListEditor(d.evidenceFor, { d.evidenceFor = it }, "A fact that backs it up", "for", p.high, d.pendingFor) { d.pendingFor = it }
    SectionLabel("What doesn't fit?")
    var prompt by remember { mutableIntStateOf(0) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.accentSoft).clickable { prompt = (prompt + 1) % Prompts.against.size }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(Prompts.against[prompt], style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text("Next ›", style = Type.smallMedium, color = p.accent)
    }
    Gap(10.dp)
    ListEditor(d.evidenceAgainst, { d.evidenceAgainst = it }, "Something that doesn't fit the thought", "against", p.low, d.pendingAgainst) { d.pendingAgainst = it }
}

@Composable
private fun BalancedStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("A more balanced thought", "Not forced positivity: a fairer way of seeing it that takes all the evidence into account.")
    QuoteCard(d.focusThought, "The original thought")
    Gap(14.dp)
    if (d.evidenceAgainst.isNotEmpty()) {
        Text("WHAT DOESN'T FIT", style = Type.label, color = p.inkSoft); Gap(6.dp)
        d.evidenceAgainst.take(4).forEach { Text("•  $it", style = Type.small, color = p.inkSoft) }
        Gap(14.dp)
    }
    ChipFlow { Prompts.balancedStarters.forEach { s -> SelectChip(s, false) { d.balanced = if (d.balanced.isBlank()) "$s " else d.balanced.trimEnd() + " " + s.lowercase() + " " } } }
    Gap(12.dp)
    Field(d.balanced, { d.balanced = it }, "A fairer way to see it is…", minHeight = 140.dp, tag = "balanced")
    Gap(18.dp)
    BannerLine()
}

@Composable
private fun RerateStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("How do I feel now?", "Re-rate each feeling. Any change counts, and so does none: it's honest data.")
    d.feelings.forEachIndexed { i, f ->
        val after = f.after ?: f.before
        CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(familyColor(f.family, p.dark), 12.dp); Spacer(Modifier.width(10.dp))
                Text(f.word, style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                Text("was ${f.before}", style = Type.small, color = p.inkFaint)
                Spacer(Modifier.width(10.dp))
                Text("$after/10", style = Type.heading, color = p.level(after))
            }
            LevelSlider(after.toFloat(), familyColor(f.family, p.dark), { v -> d.feelings[i] = f.copy(after = Math.round(v)) })
        }
    }
    if (d.focusThought.isNotBlank()) {
        SectionLabel("How much do I believe the original thought now?")
        QuoteCard(d.focusThought, "The original thought")
        Gap(12.dp)
        RatingRow(beliefWord(d.beliefAfter), d.beliefAfter, 100, p.accent, suffix = "%", before = d.belief) { d.beliefAfter = it }
    }
}

@Composable
private fun PredictStep(d: Draft) {
    val p = LocalPalette.current
    StepHeader("Is there something I'm afraid will happen?", "Optional. Write down the fear, then check later what really happened. Over time this shows how often fears come true.")
    Field(d.predText, { d.predText = it }, "I'm afraid that…", minHeight = 100.dp, tag = "prediction")
    AnimatedVisibility(d.predText.isNotBlank()) {
        Column {
            Gap(16.dp)
            RatingRow("How likely does it feel?", d.predLikely, 100, p.high, suffix = "%") { d.predLikely = it }
            Gap(8.dp)
            RatingRow("How bad would it be?", d.predBad, 10, p.level(d.predBad)) { d.predBad = it }
            SectionLabel("When should I check?")
            val opts = listOf("Tomorrow" to 1, "In 3 days" to 3, "In a week" to 7, "In 2 weeks" to 14)
            Segmented(opts.map { it.first }, opts.indexOfFirst { it.second == d.predDays }.coerceAtLeast(0)) { d.predDays = opts[it].second; d.predTouched = true }
            Gap(8.dp)
            Text("It'll wait for you on Today when it's time.", style = Type.small, color = p.inkSoft)
        }
    }
}

@Composable
fun BannerLine(text: String = "Just because I think something doesn't make it true.") {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.inset).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Butterfly(30.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = Type.small.copy(fontFamily = Serif, fontSize = Type.small.fontSize * 1.08f), color = p.ink)
    }
}
