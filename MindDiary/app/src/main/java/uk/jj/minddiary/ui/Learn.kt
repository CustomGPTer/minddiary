// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Measure
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Lessons
import uk.jj.minddiary.logic.Measures
import uk.jj.minddiary.logic.ReminderRules

@Composable
fun LearnScreen(store: Store, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    val read = s.lessonsRead.count { id -> Lessons.all.any { it.id == id } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Learn", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    val frac = read / Lessons.all.size.toFloat()
                    Canvas(Modifier.fillMaxSize()) {
                        val sw = 8.dp.toPx()
                        drawArc(p.inset, 0f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                        drawArc(p.accent, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text("$read/${Lessons.all.size}", style = Type.bodyMedium, color = p.ink)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ten short lessons", style = Type.heading, color = p.ink)
                    Text("The ideas behind your diary, each in a few minutes, with one small thing to try.", style = Type.small, color = p.inkSoft)
                }
            }
            Gap(18.dp)
            Lessons.all.forEachIndexed { i, l ->
                val done = l.id in s.lessonsRead
                val c = familyColor(l.family, p.dark)
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("lesson_${l.id}"), onClick = {
                    if (l.id == Lessons.FIRST) { store.markLesson(l.id); nav.go(Route.Lesson) } else nav.go(Route.LessonRead(l.id))
                }, padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                            if (done) Icon(Icons.Outlined.CheckCircle, "Read", tint = c) else Text("${i + 1}", style = Type.bodyMedium, color = c)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(l.title, style = Type.bodyMedium, color = p.ink)
                            Text(l.sub, style = Type.small, color = p.inkSoft)
                        }
                        Pill("${l.minutes} min")
                    }
                }
            }
            Gap(24.dp)
        }
    }
}

@Composable
fun LessonReader(store: Store, nav: Nav, id: String) {
    val p = LocalPalette.current
    val l = Lessons.get(id) ?: run { LaunchedEffect(Unit) { nav.backFrom(Route.LessonRead(id)) }; return }
    val c = familyColor(l.family, p.dark)
    Column(Modifier.fillMaxSize()) {
        TopBar(l.title, onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.copy(alpha = 0.14f)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.sub, style = Type.heading, color = p.ink)
                    Text("${l.minutes} minute read", style = Type.small, color = p.inkSoft)
                }
                Butterfly(60.dp, flutter = true)
            }
            Gap(20.dp)
            l.parts.forEach { part ->
                Text(part.title, style = Type.heading, color = p.ink)
                Gap(6.dp)
                Text(part.body, style = Type.body, color = p.inkSoft)
                Gap(18.dp)
            }
            l.example?.let { (thought, answer) ->
                CalmCard(Modifier.fillMaxWidth()) {
                    Text("FOR EXAMPLE", style = Type.label, color = p.inkSoft)
                    Gap(6.dp)
                    Text(thought, style = Type.body.copy(fontFamily = Serif), color = p.ink)
                    Gap(8.dp)
                    Text(answer, style = Type.body, color = p.low)
                }
                Gap(18.dp)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.accentSoft).padding(16.dp)) {
                Icon(Icons.Outlined.Lightbulb, null, tint = p.accent)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("TRY THIS", style = Type.label, color = p.accent)
                    Gap(4.dp)
                    Text(l.tryIt, style = Type.body, color = p.ink)
                }
            }
            Gap(24.dp)
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            val s by store.settings.collectAsState()
            PrimaryButton(if (id in s.lessonsRead) "Done" else "Mark as read", Modifier.fillMaxWidth().testTag("lesson_done")) { store.markLesson(id); nav.back() }
        }
    }
}

/** The optional weekly questionnaires: history, and a way in. */
@Composable
fun MeasuresScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    val all by store.measures.collectAsState()
    val now = seenNow(platform)
    var removing by remember { mutableStateOf<Measure?>(null) }
    removing?.let { m -> DeleteDialog("Remove these answers?", "Your ${Measures.title(m.kind)} answers from ${Dates.short(m.time)}. They can't be brought back.", "Remove", { removing = null }) { store.deleteMeasure(m.id); removing = null } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Weekly questions", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(
                "Two short questionnaires used across NHS Talking Therapies: the PHQ-9 for mood and the GAD-7 for anxiety. Doing them once a week shows how things are changing, and many therapists find the scores useful.",
                style = Type.body, color = p.inkSoft,
            )
            Gap(14.dp)
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                SwitchRow(null, "Weekly questions", if (s.measuresOn) "On · a gentle nudge on Today each week" else "Off", s.measuresOn) { v -> store.updateSettings { it.copy(measuresOn = v) }; platform.scheduleReminders() }
            }
            Gap(16.dp)
            PrimaryButton(if (Measures.due(all, now)) "Answer this week's questions" else "Answer them again", Modifier.fillMaxWidth().testTag("start_measures")) { nav.go(Route.Questions()) }
            Text("About 2 minutes. 17 questions: 16 that are scored, and one about how much they get in the way.", style = Type.small, color = p.inkFaint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            listOf(Measures.PHQ9, Measures.GAD7).forEach { kind ->
                val list = all.filter { it.kind == kind }.sortedBy { it.time }
                SectionLabel(Measures.title(kind))
                CalmCard(Modifier.fillMaxWidth()) {
                    val last = list.lastOrNull()
                    if (last == null) Text("No answers yet.", style = Type.body, color = p.inkSoft)
                    else {
                        val band = Measures.band(kind, last.score)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${last.score}", style = Type.title, color = bandColor(band.level))
                            Text(" / ${Measures.max(kind)}", style = Type.body, color = p.inkSoft)
                            Spacer(Modifier.weight(1f))
                            Pill(band.name, bandColor(band.level))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(Dates.short(last.time), style = Type.small, color = p.inkFaint, modifier = Modifier.weight(1f))
                            TextButtonCalm("Remove", Modifier.testTag("remove_$kind")) { removing = last }
                        }
                        if (list.size >= 2) { Gap(12.dp); ScoreChart(list, kind) }
                        Measures.change(last, list.getOrNull(list.size - 2))?.let { Gap(8.dp); Text(it, style = Type.smallMedium, color = p.ink) }
                    }
                }
            }
            Gap(14.dp)
            Text("These are questionnaires, not a diagnosis. If you're worried about your scores, talk to your GP or NHS Talking Therapies.", style = Type.small, color = p.inkFaint)
            Gap(24.dp)
        }
    }
}

@Composable
fun bandColor(level: Int) = LocalPalette.current.let { p -> when (level) { 0 -> p.low; 1 -> p.low; 2 -> p.mid; else -> p.high } }

@Composable
private fun ScoreChart(list: List<Measure>, kind: String) {
    val p = LocalPalette.current
    val max = Measures.max(kind).toFloat()
    Canvas(Modifier.fillMaxWidth().height(100.dp)) {
        val n = list.size
        val step = size.width / (n - 1).coerceAtLeast(1)
        // Band thresholds as faint lines
        listOf(5f, 10f, 15f).forEach { b -> val y = size.height - size.height * b / max; drawLine(p.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f) }
        for (i in 1 until n) drawLine(p.accent, Offset(step * (i - 1), size.height - size.height * list[i - 1].score / max), Offset(step * i, size.height - size.height * list[i].score / max), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        list.forEachIndexed { i, m -> drawCircle(p.accent, 4.5.dp.toPx(), Offset(step * i, size.height - size.height * m.score / max)) }
    }
}

/** PHQ-9, its difficulty question, then GAD-7: one question at a time, tap to answer. */
@Composable
fun QuestionsFlow(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val phq = rememberDraft("phq") { mutableStateListOf<Int>() }
    val gad = rememberDraft("gad") { mutableStateListOf<Int>() }
    var difficulty by rememberDraft("difficulty") { mutableStateOf<Int?>(null) }
    var step by rememberDraft("step") { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var saved by rememberDraft("saved") { mutableStateOf<Pair<Measure, Measure>?>(null) }
    /** The answer to the PHQ-9's last question that the support card was last shown for. */
    var supportedFor by rememberDraft("supportedFor") { mutableStateOf<Int?>(null) }
    val total = 9 + 1 + 7
    fun answer(v: Int) {
        Taps.moved()
        forward = true
        when {
            step < 9 -> {
                if (phq.size > step) phq[step] = v else phq.add(v)
                // Any answer above "Not at all" to the last mood question brings up the support card straight away,
                // not after the rest of the questions.
                if (step == 8 && v > 0 && supportedFor != v) { supportedFor = v; nav.support = true }
                if (step == 8 && v == 0) supportedFor = null
            }
            step == 9 -> difficulty = v
            else -> { val g = step - 10; if (gad.size > g) gad[g] = v else gad.add(v) }
        }
        if (step == total - 1) {
            val now = platform.now()
            val a = Measure(store.nextId(), now, Measures.PHQ9, phq.toList(), difficulty)
            val b = Measure(store.nextId(), now, Measures.GAD7, gad.toList())
            store.saveMeasures(listOf(a, b))
            saved = a to b
            // Already shown at the question itself; the result screen keeps the support options in reach.
            if (Measures.needsSupport(a) && supportedFor == null) nav.support = true
        } else step++
    }
    val done = saved
    val stepBack: (() -> Unit)? = if (done == null && step > 0) ({ forward = false; step-- }) else null
    val close = leaving(done == null && phq.isNotEmpty(), stepBack) { nav.back() }
    fun goBack() { stepBack?.invoke() ?: close() }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (done == null) "Weekly questions" else "Your answers", onBack = { goBack() })
        if (done == null) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                ProgressLine((step + 1f) / total, p.accent, Modifier.fillMaxWidth())
                Gap(8.dp)
                Text(if (step < 10) "Mood · ${step + 1} of 10" else "Anxiety · ${step - 9} of 7", style = Type.small, color = p.inkSoft)
            }
            val reduceMotion = LocalReduceMotion.current
            AnimatedContent(step, transitionSpec = {
                val d = if (forward) 1 else -1
                if (reduceMotion) fadeIn(tween(120)) togetherWith fadeOut(tween(80)) else (slideInHorizontally(tween(320)) { d * it / 5 } + fadeIn(tween(280))) togetherWith (slideOutHorizontally(tween(220)) { -d * it / 5 } + fadeOut(tween(160)))
            }, modifier = Modifier.weight(1f), label = "q") { st ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 18.dp)) {
                    val (question, options, chosen) = when {
                        st < 9 -> Triple(Measures.phq9[st], Measures.answers, phq.getOrNull(st))
                        st == 9 -> Triple(Measures.DIFFICULTY_Q, Measures.difficulty, difficulty)
                        else -> Triple(Measures.gad7[st - 10], Measures.answers, gad.getOrNull(st - 10))
                    }
                    if (st != 9) Text(Measures.INTRO, style = Type.small, color = p.inkSoft)
                    Gap(10.dp)
                    Text(question, style = Type.title, color = p.ink)
                    Gap(22.dp)
                    options.forEachIndexed { i, o ->
                        CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("answer_$i"), onClick = { answer(i) },
                            border = if (chosen == i) p.accent else null, color = if (chosen == i) p.accentSoft else null, padding = PaddingValues(18.dp), selected = chosen == i) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(26.dp).clip(CircleShape).background(if (chosen == i) p.accent else p.inset), contentAlignment = Alignment.Center) {
                                    Text("$i", style = Type.smallMedium, color = if (chosen == i) p.onInk else p.inkSoft)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(o, style = Type.bodyMedium, color = p.ink)
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Gap(8.dp)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Butterfly(100.dp, flutter = true) }
                Gap(14.dp)
                Text("Thank you for answering.", style = Type.display, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Gap(18.dp)
                val all by store.measures.collectAsState()
                listOf(done.first, done.second).forEach { m ->
                    val band = Measures.band(m.kind, m.score)
                    CalmCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Text(Measures.title(m.kind).uppercase(), style = Type.label, color = p.inkSoft)
                        Gap(6.dp)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${m.score}", style = Type.display, color = bandColor(band.level))
                            Text(" / ${Measures.max(m.kind)}", style = Type.body, color = p.inkSoft)
                            Spacer(Modifier.weight(1f))
                            Pill(band.name, bandColor(band.level))
                        }
                        Gap(6.dp)
                        Text(band.meaning, style = Type.small, color = p.inkSoft)
                        Measures.change(m, Measures.previous(all, m.kind))?.let { Gap(6.dp); Text(it, style = Type.smallMedium, color = p.ink) }
                    }
                }
                if (Measures.needsSupport(done.first)) {
                    CalmCard(Modifier.fillMaxWidth(), border = p.accent) {
                        Text("You said you've had thoughts of being better off dead or of hurting yourself.", style = Type.bodyMedium, color = p.ink)
                        Gap(6.dp)
                        Text("Please talk to someone about this today: your GP, NHS 111 (option 2), or one of these lines.", style = Type.small, color = p.inkSoft)
                        Gap(12.dp)
                        HelpLines(platform)
                    }
                }
                Gap(10.dp)
                Text("These are questionnaires, not a diagnosis.", style = Type.small, color = p.inkFaint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Gap(20.dp)
            }
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) { PrimaryButton("Done", Modifier.fillMaxWidth().testTag("done")) { nav.back() } }
        }
    }
}

/** Reminders: all off until turned on, discreet wording, never more than two a day, quiet hours respected. */
@Composable
fun RemindersScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    val r = s.reminders
    var blocked by remember { mutableStateOf(emptySet<uk.jj.minddiary.logic.ReminderRules.Kind>()) }
    fun look() { blocked = uk.jj.minddiary.logic.ReminderRules.Kind.entries.filterNot { platform.reminderAllowed(it) }.toSet() }
    androidx.lifecycle.compose.LifecycleResumeEffect(platform) { look(); onPauseOrDispose {} }
    val held = listOf(r.daily to uk.jj.minddiary.logic.ReminderRules.Kind.DAILY, r.checks to uk.jj.minddiary.logic.ReminderRules.Kind.CHECK, (r.measures && s.measuresOn) to uk.jj.minddiary.logic.ReminderRules.Kind.MEASURE).any { (on, k) -> on && k in blocked }
    fun set(f: (uk.jj.minddiary.data.ReminderSettings) -> uk.jj.minddiary.data.ReminderSettings) {
        store.updateSettings { it.copy(reminders = f(it.reminders)) }; platform.scheduleReminders()
    }
    fun turnOn(f: (uk.jj.minddiary.data.ReminderSettings) -> uk.jj.minddiary.data.ReminderSettings) {
        platform.requestNotifications { ok -> if (ok) set(f) else platform.toast("Notifications are turned off for this app in your phone's settings.") }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Reminders", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("All reminders are off unless you turn them on. They never mention thoughts or feelings, so nothing private shows on your lock screen.", style = Type.body, color = p.inkSoft)
            Gap(16.dp)
            if (held) {
                CalmCard(Modifier.fillMaxWidth().testTag("reminders_blocked"), border = p.accent, padding = PaddingValues(16.dp)) {
                    Text("Android is holding these back", style = Type.bodyMedium, color = p.ink)
                    Text("Notifications are off for this app in your phone's settings, so a reminder that's on here can't appear.", style = Type.small, color = p.inkSoft)
                }
                Gap(12.dp)
            }
            ReminderCard("Daily moment", "\"A moment for you, whenever you're ready.\" Skipped on days you've already written.", r.daily, r.dailyMinute, "rem_daily",
                onToggle = { v -> if (v) turnOn { it.copy(daily = true) } else set { it.copy(daily = false) } }, onTime = { m -> set { it.copy(dailyMinute = m) } })
            Gap(10.dp)
            ReminderCard("Prediction check-ins", "When something you feared is ready to check.", r.checks, r.checksMinute, "rem_checks",
                onToggle = { v -> if (v) turnOn { it.copy(checks = true) } else set { it.copy(checks = false) } }, onTime = { m -> set { it.copy(checksMinute = m) } })
            if (s.measuresOn) {
                Gap(10.dp)
                CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                    SwitchRow(Icons.Outlined.NotificationsNone, "Weekly questions", "At your daily moment time, when they're due", r.measures) { v -> if (v) turnOn { it.copy(measures = true) } else set { it.copy(measures = false) } }
                }
            }
            SectionLabel("Quiet hours")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("No reminders between these times.", style = Type.small, color = p.inkSoft)
                Gap(10.dp)
                TimeStepper("From", r.quietStart) { m -> set { it.copy(quietStart = m) } }
                Gap(8.dp)
                TimeStepper("Until", r.quietEnd) { m -> set { it.copy(quietEnd = m) } }
            }
            Gap(12.dp)
            Text("At most two reminders a day.", style = Type.small, color = p.inkFaint)
            Gap(24.dp)
        }
    }
}

@Composable
private fun ReminderCard(title: String, sub: String, on: Boolean, minute: Int, tag: String, onToggle: (Boolean) -> Unit, onTime: (Int) -> Unit) {
    val p = LocalPalette.current
    CalmCard(Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.toggleable(on, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onToggle), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.bodyMedium, color = p.ink)
                Text(sub, style = Type.small, color = p.inkSoft)
            }
            Spacer(Modifier.width(10.dp))
            CalmSwitch(on, null)
        }
        if (on) { Gap(12.dp); TimeStepper("Time", minute, onTime) }
    }
}

@Composable
private fun TimeStepper(label: String, minute: Int, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.body, color = p.inkSoft, modifier = Modifier.weight(1f))
        Box(Modifier.size(40.dp).clip(CircleShape).background(p.inset).clickable(onClickLabel = "15 minutes earlier") { onChange((minute - 15 + 1440) % 1440) }, contentAlignment = Alignment.Center) { Text("−", style = Type.heading, color = p.ink) }
        Text(ReminderRules.clock(minute), style = Type.heading, color = p.ink, modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
        Box(Modifier.size(40.dp).clip(CircleShape).background(p.inset).clickable(onClickLabel = "15 minutes later") { onChange((minute + 15) % 1440) }, contentAlignment = Alignment.Center) { Text("+", style = Type.heading, color = p.ink) }
    }
}

