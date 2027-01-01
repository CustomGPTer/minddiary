// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Body
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Traps

/** Everything an entry can be found by: the words written and the labels picked (where, body, feelings, traps). */
internal fun searchText(e: uk.jj.minddiary.data.Entry): String = listOf(
    e.allText(),
    e.feelings.joinToString(" ") { it.word },
    e.where.joinToString(" "),
    e.body.joinToString(" ") { uk.jj.minddiary.logic.Body.name(it) },
    e.sensations.joinToString(" "),
    e.urges.joinToString(" "),
    e.traps.joinToString(" ") { uk.jj.minddiary.logic.Traps.name(it) },
).joinToString("\n")

@Composable
fun DiaryScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val now = seenNow(platform)
    var filter by nav::diaryFilter
    var searching by nav::diarySearching
    var q by nav::diaryQuery
    val filters = listOf("All", "Quick", "Records", "Deep dives", "Predictions")
    val shown = entries.filter { e ->
        when (filter) {
            1 -> e.kind == Kind.QUICK
            2 -> e.kind == Kind.RECORD
            3 -> e.kind == Kind.DEEP
            4 -> e.prediction != null
            else -> true
        }
    }.filter { e -> q.isBlank() || searchText(e).contains(q.trim(), ignoreCase = true) }
    val grouped = shown.groupBy { Dates.dayLabel(it.time, now) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Diary", style = Type.display, color = p.ink, modifier = Modifier.weight(1f))
            IconButton(onClick = { searching = !searching; if (!searching) q = "" }, modifier = Modifier.testTag("search")) { Icon(Icons.Outlined.Search, "Search", tint = p.ink) }
        }
        AnimatedVisibility(searching) { Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) { Field(q, { q = it }, "Search your diary", single = true, tag = "search_field") } }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.forEachIndexed { i, f -> SelectChip(f, filter == i) { filter = i } }
        }
        if (entries.isEmpty()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                EmptyState("Your diary is ready", "When a thought gets loud, write it down. Each entry you make shows up here.")
                PrimaryButton("Write my first entry", Modifier.fillMaxWidth()) { nav.go(Route.Write(Kind.RECORD)) }
            }
        } else if (shown.isEmpty()) {
            Text("Nothing matches.", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
        } else LazyColumn(Modifier.fillMaxSize(), state = nav.diaryList, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            grouped.forEach { (day, list) ->
                item(key = "h_$day") { SectionLabel(day) }
                items(list, key = { it.id }) { e -> EntryCard(e, now, Modifier.padding(bottom = 10.dp)) { nav.go(Route.Detail(e.id)) } }
            }
        }
    }
}

@Composable
fun DetailScreen(store: Store, platform: Platform, nav: Nav, id: Long) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val e = entries.firstOrNull { it.id == id }
    var confirm by remember { mutableStateOf(false) }
    if (e == null) { LaunchedEffect(Unit) { nav.backFrom(Route.Detail(id)) }; return }
    val now = seenNow(platform)
    Column(Modifier.fillMaxSize()) {
        TopBar(e.kind.label, onBack = { nav.back() }) {
            IconButton(onClick = { nav.go(Route.Write(e.kind, editId = e.id)) }, modifier = Modifier.testTag("edit")) { Icon(Icons.Outlined.Edit, "Edit", tint = p.ink) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text("${Dates.dayLabel(e.time, now)} at ${Dates.clock(e.time)}", style = Type.small, color = p.inkSoft)
            if (e.where.isNotEmpty()) { Gap(8.dp); ChipFlow { e.where.forEach { Pill(it) } } }
            if (e.situation.isNotBlank()) Section("Situation") { Text(e.situation, style = Type.body, color = p.ink) }
            if (e.thoughts.isNotBlank()) Section("Thoughts") {
                Text(e.thoughts, style = Type.body, color = p.ink)
                if (e.hotThought.isNotBlank() && e.hotThought != e.thoughts) { Gap(10.dp); QuoteCard(e.hotThought, "Hot thought") }
                if (e.beliefBefore != null) { Gap(8.dp); Text("Believed ${e.beliefBefore}%" + (e.beliefAfter?.let { " at first, $it% after" } ?: ""), style = Type.small, color = p.inkSoft) }
            }
            if (e.feelings.isNotEmpty()) Section("Feelings") {
                e.feelings.forEach { f ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(familyColor(f.family, p.dark), 10.dp); Spacer(Modifier.width(10.dp))
                        Text(f.word, style = Type.bodyMedium, color = p.ink, modifier = Modifier.width(110.dp))
                        Box(Modifier.weight(1f)) {
                            ProgressLine(f.before / 10f, familyColor(f.family, p.dark).copy(alpha = if (f.after != null) 0.3f else 1f), Modifier.fillMaxWidth(), height = 8.dp)
                            if (f.after != null) ProgressLine(f.after / 10f, familyColor(f.family, p.dark), Modifier.fillMaxWidth(), track = androidx.compose.ui.graphics.Color.Transparent, height = 8.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(if (f.after != null) "${f.before}→${f.after}" else "${f.before}", style = Type.smallMedium, color = p.inkSoft)
                    }
                }
            }
            if (e.body.isNotEmpty() || e.sensations.isNotEmpty()) Section("Body") {
                Text((e.body.map { Body.name(it) } + e.sensations).joinToString(" · "), style = Type.body, color = p.ink)
            }
            if (e.urges.isNotEmpty() || e.did.isNotBlank() || e.helpful.isNotBlank()) Section("Actions") {
                if (e.urges.isNotEmpty()) Text("Felt like: " + e.urges.joinToString(", ").lowercase(), style = Type.body, color = p.ink)
                if (e.did.isNotBlank()) Text("Did: ${e.did}", style = Type.body, color = p.ink)
                if (e.helpful.isNotBlank()) {
                    Text("Helpful thing to add: ${e.helpful}", style = Type.body, color = p.ink)
                    Gap(8.dp)
                    if (e.helpfulDoneAt > 0) Pill("Done ${Dates.relative(e.helpfulDoneAt, now)}", p.low)
                    else SecondaryButton("I did it", Modifier.fillMaxWidth().testTag("detail_action_done")) { store.saveEntry(e.copy(helpfulDoneAt = platform.now(), helpfulSkipped = false)) }
                }
            }
            if (e.traps.isNotEmpty()) Section("Thinking traps") { ChipFlow { e.traps.forEach { Pill(Traps.name(it), p.accent) } } }
            if (e.evidenceFor.isNotEmpty() || e.evidenceAgainst.isNotEmpty()) Section("Evidence") {
                if (e.evidenceFor.isNotEmpty()) { Text("Supports it", style = Type.smallMedium, color = p.inkSoft); e.evidenceFor.forEach { Text("•  $it", style = Type.body, color = p.ink) }; Gap(8.dp) }
                if (e.evidenceAgainst.isNotEmpty()) { Text("Doesn't fit", style = Type.smallMedium, color = p.inkSoft); e.evidenceAgainst.forEach { Text("•  $it", style = Type.body, color = p.ink) } }
            }
            if (e.balanced.isNotBlank()) Section("Balanced thought") { QuoteCard(e.balanced, "A fairer view") }
            e.prediction?.let { pr ->
                Section("Prediction") {
                    Text(pr.text, style = Type.body, color = p.ink)
                    Gap(4.dp)
                    Text("Felt ${pr.likelihood}% likely, ${pr.badness}/10 bad", style = Type.small, color = p.inkSoft)
                    Gap(8.dp)
                    if (pr.checked) {
                        Pill(pr.outcome!!.label, if (pr.outcome == Outcome.NO || pr.outcome == Outcome.BETTER) p.low else p.mid)
                        pr.actualBadness?.let { Text("Actually $it/10 bad", style = Type.small, color = p.inkSoft) }
                        pr.coped?.let { Text("Coped $it/10", style = Type.small, color = p.inkSoft) }
                        if (pr.note.isNotBlank()) Text(pr.note, style = Type.body, color = p.ink)
                        Gap(8.dp)
                        SecondaryButton("Change what happened", Modifier.fillMaxWidth().testTag("recheck")) { nav.go(Route.Check(e.id)) }
                    } else {
                        SecondaryButton(if (pr.checkAt <= now) "What really happened?" else "Check early", Modifier.fillMaxWidth()) { nav.go(Route.Check(e.id)) }
                    }
                }
            }
            Gap(20.dp)
            if (e.kind != Kind.DEEP) {
                PrimaryButton("Go further: test the thought", Modifier.fillMaxWidth().testTag("deepen")) { nav.go(Route.Write(Kind.DEEP, editId = e.id, deepen = e.kind == Kind.RECORD)) }
                Gap(10.dp)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)), horizontalArrangement = Arrangement.Center) {
                TextButtonCalm("Delete entry", color = p.danger) { confirm = true }
            }
            Gap(24.dp)
        }
    }
    if (confirm && !LocalLocked.current) AlertDialog(
        onDismissRequest = { confirm = false }, containerColor = p.surface,
        icon = { Icon(Icons.Outlined.DeleteOutline, null, tint = p.danger) },
        title = { Text("Delete this entry?", style = Type.heading, color = p.ink) },
        text = { Text("It will be removed from this phone for good, with any coping card still in its words.", style = Type.body, color = p.inkSoft) },
        confirmButton = { TextButtonCalm("Delete", color = p.danger) {
            confirm = false; store.deleteEntry(e.id)
            if (!store.flush()) platform.toast("Deleted here, but the change couldn't be written to storage yet. It will be tried again.")
            nav.back()
        } },
        dismissButton = { TextButtonCalm("Keep it", color = p.ink) { confirm = false } },
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    SectionLabel(title)
    CalmCard(Modifier.fillMaxWidth()) { content() }
}

/** Checking a prediction: did the feared thing happen, and how did I cope? */
@Composable
fun CheckScreen(store: Store, platform: Platform, nav: Nav, id: Long) {
    val p = LocalPalette.current
    val e = remember(id) { store.entries.value.firstOrNull { it.id == id } }
    val pr = e?.prediction
    if (e == null || pr == null) { LaunchedEffect(Unit) { nav.backFrom(Route.Check(id)) }; return }
    var outcome by rememberDraft("outcome") { mutableStateOf(pr.outcome) }
    var bad by rememberDraft("bad") { mutableIntStateOf(pr.actualBadness ?: (pr.badness / 2)) }
    var coped by rememberDraft("coped") { mutableIntStateOf(pr.coped ?: 6) }
    var note by rememberDraft("note") { mutableStateOf(pr.note) }
    var done by remember { mutableStateOf(false) }
    val altered = changed(outcome, bad, coped, note)
    val close = leaving(altered && !done) { nav.back() }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (pr.checked) "What happened" else "Check a prediction", onBack = close)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            if (!done) {
                QuoteCard(pr.text, "On ${Dates.short(e.time)} I was afraid that")
                Gap(6.dp)
                Text("It felt ${pr.likelihood}% likely and ${pr.badness}/10 bad.", style = Type.small, color = p.inkSoft)
                SectionLabel("What really happened?")
                Outcome.entries.forEach { o ->
                    val c = if (o == Outcome.NO || o == Outcome.BETTER) p.low else p.mid
                    CalmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("outcome_${o.name}"), onClick = { outcome = o }, border = if (outcome == o) c else null, color = if (outcome == o) c.copy(alpha = 0.10f) else null, padding = PaddingValues(16.dp), selected = outcome == o) {
                        Text(o.label, style = Type.bodyMedium, color = p.ink)
                    }
                }
                AnimatedVisibility(outcome == Outcome.BETTER || outcome == Outcome.PARTLY || outcome == Outcome.YES) {
                    Column {
                        Gap(10.dp)
                        RatingRow("How bad was it really?", bad, 10, p.level(bad), before = pr.badness, beforeWord = "feared") { bad = it }
                        AnimatedVisibility(outcome != Outcome.BETTER) {
                            Column {
                                Gap(6.dp)
                                RatingRow("How well did I cope?", coped, 10, p.low) { coped = it }
                            }
                        }
                    }
                }
                SectionLabel("Anything to remember? (optional)")
                Field(note, { note = it }, "What I learned…", minHeight = 90.dp)
            } else {
                Gap(30.dp)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Butterfly(120.dp, flutter = true)
                    Gap(16.dp)
                    // Every sentence here matches what was actually recorded.
                    val howBad = when {
                        bad < pr.badness -> "It was $bad/10 in the end, not the ${pr.badness}/10 you feared"
                        bad == pr.badness -> "It was as hard as you expected, $bad/10"
                        else -> "It was harder than you expected, $bad/10"
                    }
                    val (t, b) = when (outcome) {
                        Outcome.NO -> "It didn't happen." to "Your mind predicted something that didn't come true. Worth remembering next time it sounds just as sure."
                        Outcome.BETTER -> "Better than you feared." to "$howBad. The real thing was kinder than the prediction, and that's useful evidence."
                        Outcome.PARTLY -> if (coped >= 5) "Part of it happened, and you coped." to "$howBad, and you got through it." else "Part of it happened." to "You've faced it and written it down. That takes courage, and it's useful evidence too."
                        else -> if (coped >= 5) "It happened, and you coped." to "$howBad, and you got through it. You can handle more than your mind expects." else "It happened, and it was hard." to "Thank you for being honest. Hard things do happen, and noticing how you got through is part of the work."
                    }
                    Text(t, style = Type.display, color = p.ink, textAlign = TextAlign.Center)
                    Gap(8.dp)
                    Text(b, style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center)
                }
            }
            Gap(24.dp)
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            if (!done) PrimaryButton("Save", Modifier.fillMaxWidth().testTag("save"), enabled = outcome != null) {
                val happened = outcome == Outcome.PARTLY || outcome == Outcome.YES
                val rated = happened || outcome == Outcome.BETTER
                val latest = store.entries.value.firstOrNull { it.id == e.id } ?: e
                store.saveEntry(latest.copy(prediction = pr.copy(outcome = outcome, actualBadness = if (rated) bad else null, coped = if (happened) coped else null, note = note.trim(), checkedAt = if (pr.checked) pr.checkedAt else platform.now())))
                nav.listen(note)
                if (pr.checked) nav.back() else done = true
            } else PrimaryButton("Done", Modifier.fillMaxWidth().testTag("done")) { nav.back() }
        }
    }
}
