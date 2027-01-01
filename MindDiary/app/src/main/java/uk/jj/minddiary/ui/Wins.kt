// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.data.Win
import uk.jj.minddiary.logic.Behaviour
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.logic.Patterns
import uk.jj.minddiary.logic.Wins
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun winIcon(t: Wins.Type): ImageVector = when (t) {
    Wins.Type.FEAR -> Icons.Outlined.Verified
    Wins.Type.COPED -> Icons.Outlined.EmojiEvents
    Wins.Type.EASED -> Icons.Outlined.Spa
    Wins.Type.ACTION -> Icons.Outlined.DirectionsWalk
    Wins.Type.WROTE -> Icons.Outlined.EditNote
    Wins.Type.OWN -> Icons.Outlined.WbSunny
}

@Composable
fun winColor(t: Wins.Type): Color {
    val p = LocalPalette.current
    return when (t) {
        Wins.Type.FEAR -> familyColor("drained", p.dark)
        Wins.Type.COPED -> familyColor("surprised", p.dark)
        Wins.Type.EASED -> familyColor("fearful", p.dark)
        Wins.Type.ACTION -> familyColor("happy", p.dark)
        Wins.Type.WROTE -> familyColor("angry", p.dark)
        Wins.Type.OWN -> familyColor("disgusted", p.dark)
    }
}

/** Everything the person has got through: the evidence their mind tends to forget. */
@Composable
fun WinsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val own by store.wins.collectAsState()
    val all = Wins.all(entries, own)
    var filter by remember { mutableStateOf<Wins.Type?>(null) }
    var text by rememberDraft("win") { mutableStateOf("") }
    var removing by remember { mutableStateOf<Wins.Item?>(null) }
    val reduce = LocalReduceMotion.current
    val count = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) count.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
    val shown = all.filter { filter == null || it.type == filter }

    removing?.let { w -> DeleteDialog("Remove this win?", "It can't be brought back.", "Remove", { removing = null }) { store.deleteWin(w.winId); removing = null } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Wins and evidence", onBack = leaving(text.isNotBlank()) { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            val (a, b) = skyColours(p.dark)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(a, b))).padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${(all.size * count.value).roundToInt()}", style = Type.bigNumber.copy(fontSize = Type.bigNumber.fontSize * 0.75f), color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433))
                    Text(if (all.size == 1) "thing you've got through" else "things you've got through", style = Type.bodyMedium, color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433))
                    Gap(4.dp)
                    Text("Your mind tends to forget these. Your diary doesn't.", style = Type.small, color = if (p.dark) Color(0xFFD5CDE3) else Color(0xFF4A4350))
                }
                Butterfly(84.dp, flutter = true)
            }
            Gap(14.dp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("All", filter == null) { filter = null }
                Wins.Type.entries.filter { t -> all.any { it.type == t } }.forEach { t -> SelectChip(t.label, filter == t, tint = winColor(t)) { filter = if (filter == t) null else t } }
            }
            SectionLabel("Add one of your own")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(text, { text = it.take(160) }, "Something I got through or did well", Modifier.weight(1f), single = true, tag = "win_text")
                Spacer(Modifier.width(8.dp))
                PrimaryButton("Add", Modifier.testTag("win_add"), enabled = text.isNotBlank()) {
                    store.saveWin(Win(store.nextId(), platform.now(), text.trim())); nav.listen(text); text = ""
                }
            }
            if (shown.isEmpty()) {
                EmptyState("Your wins collect here", "When a fear doesn't happen, when you cope, when a feeling eases or you do something helpful, it's kept here as evidence.")
            }
            shown.groupBy { month.format(Instant.ofEpochMilli(it.time).atZone(Dates.zone())) }.forEach { (m, list) ->
                SectionLabel(m)
                list.forEach { w ->
                    val c = winColor(w.type)
                    CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = if (w.entryId != 0L) ({ nav.go(Route.Detail(w.entryId)) }) else null, padding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(winIcon(w.type), 44.dp, tint = c, bg = c.copy(alpha = 0.15f))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(w.title, style = Type.bodyMedium, color = p.ink)
                                Text(w.detail, style = Type.small, color = p.inkSoft, maxLines = 3)
                                Text(Dates.short(w.time), style = Type.small, color = p.inkFaint)
                            }
                            if (w.winId != 0L) Box(Modifier.size(40.dp).clip(CircleShape).clickable { removing = w }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Close, "Remove", tint = p.inkFaint, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Gap(24.dp)
        }
    }
}

/** Small, doable actions. Each one done is kept as a win. */
@Composable
fun ActionsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val entries by store.entries.collectAsState()
    val own by store.wins.collectAsState()
    val (planned, done) = Patterns.actions(entries)
    val now = seenNow(platform)
    var justDid by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Helpful actions", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("It's easier to add a positive behaviour than to stop a negative one. Pick something small and do it, even if you don't feel like it yet: feelings often follow actions.", style = Type.body, color = p.inkSoft)
            if (planned > 0) {
                Gap(12.dp)
                Pill("$done of $planned planned actions done", p.low)
            }
            SectionLabel("Tap one when you've done it")
            Behaviour.helpful.forEachIndexed { i, a ->
                val today = own.any { it.text == "Did: $a" && Dates.dayLabel(it.time, now) == "Today" }
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("action_$i"), onClick = {
                    if (!today) { store.saveWin(Win(store.nextId(), platform.now(), "Did: $a")); justDid = i }
                }, border = if (today) p.low else null, color = if (today) p.low.copy(alpha = 0.08f) else null, padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a, style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                        if (today) Icon(Icons.Outlined.CheckCircle, "Done today", tint = p.low)
                    }
                    if (justDid == i) Text("Kept in your wins. Well done.", style = Type.small, color = p.low, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Gap(12.dp)
            Text("Before trying to make things better, stop making things worse.", style = Type.small.copy(fontFamily = Serif), color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Gap(24.dp)
        }
    }
}
