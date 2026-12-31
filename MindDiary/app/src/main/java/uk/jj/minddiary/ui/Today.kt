// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Banners
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Help
import uk.jj.minddiary.logic.Insights
import uk.jj.minddiary.logic.WhenToWrite
import uk.jj.minddiary.logic.epochDay
import kotlin.math.roundToInt

@Composable
fun TodayScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val moods by store.moods.collectAsState()
    val s by store.settings.collectAsState()
    val now = seenNow(platform)
    val todays = Insights.latestMood(moods, now)
    var level by remember(epochDay(now), todays?.id) { mutableIntStateOf(todays?.level ?: 3) }
    var logged by remember(epochDay(now), todays?.id) { mutableStateOf(todays != null) }
    val due = Insights.due(entries, now)
    val headline = Insights.headline(entries, now)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Dates.long(now), style = Type.small, color = p.inkSoft)
                Text(Dates.greeting(now) + (if (s.name.isNotBlank()) ", ${s.name}" else ""), style = Type.title, color = p.ink)
            }
            IconButton(onClick = { nav.go(Route.Settings) }, modifier = Modifier.testTag("settings")) { Icon(Icons.Outlined.Settings, "Settings", tint = p.ink) }
        }
        Gap(16.dp)

        // Right now
        val (skyTop, skyBottom) = skyColours(p.dark)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(skyTop, skyBottom)))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("RIGHT NOW", style = Type.label, color = if (p.dark) Color(0xFFD5CDE3) else Color(0xFF4A5A58))
                    Gap(4.dp)
                    Text("How strong are difficult feelings?", style = Type.heading, color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433))
                }
                Butterfly(64.dp, flutter = true)
            }
            Gap(8.dp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$level", style = Type.bigNumber.copy(fontSize = Type.bigNumber.fontSize * 0.7f), color = p.level(level))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.padding(bottom = 14.dp)) {
                    Text("/10", style = Type.body, color = if (p.dark) Color(0xFFD5CDE3) else Color(0xFF5A5263))
                    Text(levelWord(level), style = Type.bodyMedium, color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433))
                }
            }
            LevelSlider(level.toFloat(), p.level(level), { level = Math.round(it); logged = false })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (logged && todays != null) "Logged at ${Dates.clock(todays.time)}" else "0 is none, 10 is overwhelming",
                    style = Type.small, color = if (p.dark) Color(0xFFD5CDE3) else Color(0xFF4A4350), modifier = Modifier.weight(1f),
                )
                if (logged && todays != null) TextButtonCalm("Remove", Modifier.testTag("remove_mood"), color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433)) { store.deleteMood(todays.id) }
                if (!logged) Box(
                    Modifier.clip(CircleShape).background(if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433)).clickable {
                        val m = Mood(todays?.id ?: store.nextId(), platform.now(), level)
                        store.saveMood(m); logged = true
                    }.testTag("log_mood").padding(horizontal = 18.dp, vertical = 10.dp),
                ) { Text("Log it", style = Type.smallMedium, color = if (p.dark) Color(0xFF2A2433) else Color.White) }
            }
            AnimatedVisibility(level >= 7, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = if (p.dark) 0.12f else 0.6f))
                        .clickable { nav.go(Route.Write(Kind.RECORD, preset = level)) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("7 or more is a good time to write it down.", style = Type.smallMedium, color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433), modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Write it down", tint = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433))
                }
            }
        }

        Gap(14.dp)
        BannerLine(Banners.forDay(epochDay(now)))

        if (due.isNotEmpty()) {
            SectionLabel("Time to check")
            due.take(3).forEach { e ->
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("due_${e.id}"), onClick = { nav.go(Route.Check(e.id)) }, border = p.accent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Outlined.EventAvailable, 40.dp, tint = p.accent, bg = p.accentSoft)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("You were afraid that…", style = Type.small, color = p.inkSoft)
                            Text(e.prediction!!.text, style = Type.bodyMedium, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Gap(10.dp)
                    Text("What really happened? →", style = Type.smallMedium, color = p.accent)
                }
            }
        }

        val measures by store.measures.collectAsState()
        if (s.measuresOn && uk.jj.minddiary.logic.Measures.due(measures, now)) {
            SectionLabel("This week")
            CalmCard(Modifier.fillMaxWidth().testTag("measures_due"), onClick = { nav.go(Route.Questions()) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Outlined.EventAvailable, 40.dp, tint = p.accent, bg = p.accentSoft)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Your weekly questions are ready", style = Type.bodyMedium, color = p.ink)
                        Text("About 2 minutes", style = Type.small, color = p.inkSoft)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = p.inkSoft)
                }
            }
        }

        val pending = uk.jj.minddiary.logic.Patterns.pendingAction(entries, now)
        if (pending != null) {
            SectionLabel("Your helpful action")
            CalmCard(Modifier.fillMaxWidth().testTag("pending_action")) {
                Text("You planned to:", style = Type.small, color = p.inkSoft)
                Text(pending.helpful, style = Type.heading, color = p.ink)
                Gap(12.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("I did it", Modifier.weight(1f).testTag("action_done"), color = p.low) { store.saveEntry(pending.copy(helpfulDoneAt = platform.now())) }
                    Spacer(Modifier.width(8.dp))
                    TextButtonCalm("Not this time") { store.saveEntry(pending.copy(helpfulSkipped = true)) }
                }
            }
        }

        SectionLabel("Write it down")
        WriteCard(Icons.Outlined.Bolt, "Quick thought", "Catch it in ten seconds", "10 sec", familyColor("surprised", p.dark), "write_quick") { nav.go(Route.Write(Kind.QUICK)) }
        Gap(10.dp)
        WriteCard(Icons.Outlined.EditNote, "Thought record", "Situation, thought, feeling", "3 min", familyColor("fearful", p.dark), "write_record") { nav.go(Route.Write(Kind.RECORD)) }
        Gap(10.dp)
        WriteCard(Icons.Outlined.Balance, "Deep dive", "Test the thought against the facts", "8 min", familyColor("angry", p.dark), "write_deep") { nav.go(Route.Write(Kind.DEEP)) }

        val cards by store.cards.collectAsState()
        TodayDeck(cards, nav)

        if (headline != null) {
            SectionLabel("What your diary shows")
            CalmCard(Modifier.fillMaxWidth(), onClick = { nav.tab = 2 }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Outlined.Favorite, 40.dp, tint = p.low, bg = p.low.copy(alpha = 0.14f))
                    Spacer(Modifier.width(14.dp))
                    Text(headline, style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                }
            }
        }

        SectionLabel("When to write")
        CalmCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route.WhenToWrite) }) {
            WhenToWrite.triggers.forEachIndexed { i, t ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(p.accentSoft), contentAlignment = Alignment.Center) { Text("${i + 1}", style = Type.smallMedium, color = p.accent) }
                    Spacer(Modifier.width(12.dp))
                    Text(t, style = Type.small, color = p.ink, modifier = Modifier.weight(1f))
                }
            }
        }

        val recent = entries.take(3)
        if (recent.isNotEmpty()) {
            SectionLabel("Recent", trailing = { TextButtonCalm("See all") { nav.tab = 1 } })
            recent.forEach { e -> EntryCard(e, now, Modifier.padding(bottom = 10.dp)) { nav.go(Route.Detail(e.id)) } }
        }
        Gap(24.dp)
    }
}

@Composable
private fun WriteCard(icon: ImageVector, title: String, sub: String, time: String, tint: Color, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    CalmCard(Modifier.fillMaxWidth().testTag(tag), onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, 50.dp, tint = tint, bg = tint.copy(alpha = 0.15f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.bodyMedium, color = p.ink)
                Text(sub, style = Type.small, color = p.inkSoft)
            }
            Pill(time)
        }
    }
}

/** One diary entry as a card: when, the thought, the feelings and what changed. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EntryCard(e: Entry, now: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    CalmCard(modifier.fillMaxWidth().testTag("entry_${e.id}"), onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${Dates.dayLabel(e.time, now)} · ${Dates.clock(e.time)}", style = Type.small, color = p.inkSoft, modifier = Modifier.weight(1f))
            Pill(e.kind.label)
        }
        Gap(8.dp)
        Text(e.headline.ifBlank { e.situation.ifBlank { "No words written" } }, style = Type.bodyMedium, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (e.feelings.isNotEmpty()) {
            Gap(10.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                e.feelings.take(3).forEach { f ->
                    Row(Modifier.clip(CircleShape).background(familyColor(f.family, p.dark).copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(familyColor(f.family, p.dark), 8.dp); Spacer(Modifier.width(6.dp))
                        Text(if (f.after != null && f.after != f.before) "${f.word} ${f.before}→${f.after}" else "${f.word} ${f.before}", style = Type.small, color = p.ink, maxLines = 1)
                    }
                }
                if (e.feelings.size > 3) Text("+${e.feelings.size - 3}", style = Type.small, color = p.inkSoft, modifier = Modifier.padding(top = 5.dp))
            }
        }
        val badges = mutableListOf<Pair<String, Color>>()
        e.shift?.let { if (it >= 0.5f) badges += "Eased ${Insights.fmt1(it)}" to p.low }
        e.prediction?.let { pr ->
            when (pr.outcome) {
                Outcome.NO -> badges += "Fear didn't happen" to p.low
                Outcome.BETTER -> badges += "Better than feared" to p.low
                Outcome.PARTLY -> badges += "Partly happened${if ((pr.coped ?: 0) >= 5) " · coped" else ""}" to p.mid
                Outcome.YES -> badges += (if ((pr.coped ?: 0) >= 5) "Happened · I coped" else "Happened") to p.mid
                null -> badges += (if (pr.checkAt <= now) "Ready to check" else "Check " + Dates.dayLabel(pr.checkAt, now).let { if (it == "Tomorrow" || it == "Today") it.lowercase() else Dates.short(pr.checkAt) }) to p.accent
            }
        }
        if (badges.isNotEmpty()) {
            Gap(10.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { badges.forEach { (t, c) -> Pill(t, c) } }
        }
    }
}

/** Shown after saving. A Deep Dive gets its before-and-after shift. */
@Composable
fun SavedScreen(store: Store, platform: Platform, nav: Nav, id: Long) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val e = entries.firstOrNull { it.id == id }
    val reduce = LocalReduceMotion.current
    val a = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(id) { if (!reduce) a.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    val t = a.value
    if (e == null) { LaunchedEffect(Unit) { nav.backFrom(Route.Saved(id)) }; return }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Gap(if (e.kind == Kind.QUICK) 140.dp else 36.dp)
            Box(Modifier.alpha((t * 3f).coerceIn(0f, 1f))) { Butterfly(130.dp, open = if (reduce) 1f else overshoot((t * 1.4f).coerceIn(0f, 1f)), flutter = t >= 1f) }
            Gap(20.dp)
            val (title, body) = when (e.kind) {
                Kind.QUICK -> "Caught." to "Noticing a thought is the first skill in CBT. You've done it."
                Kind.RECORD -> "Saved to your diary." to "You've separated what happened, what you thought and how you felt. That's the thinking-feeling connection in action."
                Kind.DEEP -> {
                    val sh = e.shift
                    when {
                        sh != null && sh >= 0.5f -> "Your feelings shifted for the better." to "Taking the thought to court made a real difference."
                        else -> "Well done for working it through." to "Feelings don't always shift straight away. Each time you test a thought, the skill grows."
                    }
                }
            }
            Text(title, style = Type.display, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.alpha(((t - 0.3f) / 0.4f).coerceIn(0f, 1f)))
            Gap(8.dp)
            Text(body, style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.alpha(((t - 0.45f) / 0.4f).coerceIn(0f, 1f)))
            Gap(24.dp)
            val cards by store.cards.collectAsState()
            if (e.kind == Kind.DEEP) ShiftPanel(e, ((t - 0.35f) / 0.65f).coerceIn(0f, 1f), platform.now(), cards.any { it.entryId == e.id })
            if (e.kind == Kind.RECORD) TriadPanel(e)
            Gap(24.dp)
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            when (e.kind) {
                Kind.QUICK -> {
                    PrimaryButton("Done", Modifier.fillMaxWidth().testTag("done")) { nav.back() }
                    Gap(8.dp)
                    SecondaryButton("Turn it into a thought record", Modifier.fillMaxWidth()) { nav.replace(Route.Write(Kind.RECORD, editId = e.id)) }
                }
                Kind.RECORD -> {
                    PrimaryButton("Done", Modifier.fillMaxWidth().testTag("done")) { nav.back() }
                    Gap(8.dp)
                    SecondaryButton("Go further: test the thought", Modifier.fillMaxWidth()) { nav.replace(Route.Write(Kind.DEEP, editId = e.id, deepen = true)) }
                }
                Kind.DEEP -> PrimaryButton("Done", Modifier.fillMaxWidth().testTag("done")) { nav.back() }
            }
        }
    }
}

@Composable
private fun ShiftPanel(e: Entry, t: Float, now: Long, hasCard: Boolean) {
    val p = LocalPalette.current
    val rated = e.feelings.filter { it.after != null }.ifEmpty { e.feelings }
    val before = rated.map { it.before }.average().toFloat()
    val after = rated.map { it.after ?: it.before }.average().toFloat()
    val shown = before + (after - before) * ease(t)
    CalmCard(Modifier.fillMaxWidth()) {
        Text("FEELINGS, OUT OF 10", style = Type.label, color = p.inkSoft)
        Gap(12.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Insights.fmt1(before), style = Type.bigNumber.copy(fontSize = Type.bigNumber.fontSize * 0.55f), color = p.inkFaint)
                Text("Before", style = Type.small, color = p.inkSoft)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = p.inkFaint)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Insights.fmt1((shown * 10).roundToInt() / 10f), style = Type.bigNumber.copy(fontSize = Type.bigNumber.fontSize * 0.55f), color = p.level(shown))
                Text("After", style = Type.small, color = p.inkSoft)
            }
        }
        Gap(14.dp)
        e.feelings.forEach { f ->
            val aft = f.after ?: f.before
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(f.word, style = Type.small, color = p.ink, modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f)) {
                    ProgressLine(f.before / 10f, familyColor(f.family, p.dark).copy(alpha = 0.25f), Modifier.fillMaxWidth(), height = 10.dp)
                    ProgressLine((f.before + (aft - f.before) * ease(t)) / 10f, familyColor(f.family, p.dark), Modifier.fillMaxWidth(), track = Color.Transparent, height = 10.dp)
                }
                Spacer(Modifier.width(10.dp))
                Text("${f.before}→$aft", style = Type.smallMedium, color = p.inkSoft)
            }
        }
        if (e.beliefBefore != null && e.beliefAfter != null) {
            Gap(12.dp)
            Text("Belief in the thought: ${e.beliefBefore}% → ${e.beliefAfter}%", style = Type.bodyMedium, color = p.ink)
        }
    }
    if (e.balanced.isNotBlank()) {
        Gap(14.dp); QuoteCard(e.balanced, "Your balanced thought")
        if (hasCard) { Gap(6.dp); Text("Saved to your coping cards.", style = Type.small, color = p.inkSoft) }
    }
    e.prediction?.takeIf { !it.checked }?.let { pr ->
        Gap(14.dp)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.accentSoft).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EventAvailable, null, tint = p.accent); Spacer(Modifier.width(10.dp))
            Text("You'll check what really happened ${Dates.relative(pr.checkAt, now)}.", style = Type.small, color = p.ink)
        }
    }
}

/** Situation → thought → feeling, the heart of the thinking-feeling connection. */
@Composable
fun TriadPanel(e: Entry) {
    val p = LocalPalette.current
    CalmCard(Modifier.fillMaxWidth()) {
        TriadRow("Situation", e.situation.ifBlank { "—" }, familyColor("drained", p.dark))
        Box(Modifier.padding(start = 15.dp).width(2.dp).size(2.dp, 14.dp).background(p.line))
        TriadRow("Thought", e.headline.ifBlank { "—" }, familyColor("fearful", p.dark))
        Box(Modifier.padding(start = 15.dp).width(2.dp).size(2.dp, 14.dp).background(p.line))
        TriadRow("Feeling", e.feelings.joinToString { "${it.word} ${it.before}" }.ifBlank { "—" }, familyColor("happy", p.dark))
    }
}

@Composable
private fun TriadRow(label: String, text: String, c: Color) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(c.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) { Dot(c, 10.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), style = Type.label, color = p.inkSoft)
            Text(text, style = Type.body, color = p.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Shown straight away when something written suggests the person may be in crisis. */
@Composable
fun SupportSheet(platform: Platform, onClose: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Gap(36.dp)
            IconBubble(Icons.Outlined.Favorite, 56.dp, tint = p.accent, bg = p.accentSoft)
            Gap(18.dp)
            Text("You don't have to carry this alone", style = Type.display, color = p.ink)
            Gap(10.dp)
            Text(
                "Some of what you've written sounds really heavy. If you're thinking about ending your life or hurting yourself, " +
                    "please reach out to someone now. Talking helps, and these people are there for exactly this.",
                style = Type.body, color = p.inkSoft,
            )
            Gap(20.dp)
            HelpLines(platform)
            Gap(16.dp)
            Text("Your diary will be right here when you come back to it.", style = Type.small, color = p.inkFaint)
            Gap(20.dp)
        }
        Box(Modifier.padding(20.dp)) { PrimaryButton("Back to my diary", Modifier.fillMaxWidth().testTag("support_close"), onClick = onClose) }
    }
}

@Composable
fun HelpLines(platform: Platform) {
    val p = LocalPalette.current
    if (!uk.jj.minddiary.logic.Emergency.isUk(platform.country)) Text("Samaritans, NHS 111 and Shout are UK services.", style = Type.small, color = p.inkSoft, modifier = Modifier.padding(bottom = 10.dp))
    Help.linesFor(platform.country).forEach { l ->
        CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = { if (l.action == "call") platform.dial(l.number) else platform.text(l.number, "SHOUT") }, padding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(if (l.action == "call") Icons.Outlined.Call else Icons.Outlined.Sms, 44.dp, tint = p.accent, bg = p.accentSoft)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.name, style = Type.bodyMedium, color = p.ink)
                    Text(l.detail, style = Type.small, color = p.inkSoft)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (l.action == "call") (if (l.number == "116123") "116 123" else l.number) else "Text", style = Type.smallMedium, color = p.accent)
            }
        }
    }
}
