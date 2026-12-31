// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Body
import uk.jj.minddiary.logic.Insights
import uk.jj.minddiary.logic.Patterns
import uk.jj.minddiary.logic.Traps
import uk.jj.minddiary.logic.Wheel
import uk.jj.minddiary.logic.Wins
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val allEntries by store.entries.collectAsState()
    val allMoods by store.moods.collectAsState()
    val own by store.wins.collectAsState()
    val now = seenNow(platform)
    var range by remember { mutableStateOf(Patterns.Range.MONTH) }
    val entries = Patterns.inRange(allEntries, range, now)
    val moods = Patterns.moodsInRange(allMoods, range, now)
    val s = Insights.summary(entries, now)
    val reduce = LocalReduceMotion.current
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(range) { if (!reduce) { grow.snapTo(0f); grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) } }
    val t = grow.value

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp)) {
        Gap(14.dp)
        Text("Insights", style = Type.display, color = p.ink)
        Text("Every number here comes from your own diary.", style = Type.small, color = p.inkSoft)
        if (allEntries.isEmpty() && allMoods.isEmpty()) {
            EmptyState("Your insights grow as you write", "After a few entries you'll see what your diary shows: how your feelings shift, and how often fears come true.")
            return@Column
        }
        Gap(14.dp)
        Segmented(Patterns.Range.entries.map { it.label }, range.ordinal) { range = Patterns.Range.entries[it] }

        val wins = Wins.all(allEntries, own)
        if (wins.isNotEmpty()) {
            Gap(14.dp)
            CalmCard(Modifier.fillMaxWidth().testTag("wins_card"), onClick = { nav.go(Route.Wins) }, padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Outlined.EmojiEvents, 44.dp, tint = familyColor("surprised", p.dark), bg = familyColor("surprised", p.dark).copy(alpha = 0.15f))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${wins.size} ${if (wins.size == 1) "win" else "wins"} and counting", style = Type.bodyMedium, color = p.ink)
                        Text("Everything you've got through, in one place", style = Type.small, color = p.inkSoft)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = p.inkSoft)
                }
            }
        }

        Gap(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("${entries.size}", if (range.days != null) "entries in ${range.label.lowercase()}" else "entries in total", p.accent, Modifier.weight(1f))
            Tile(s.avgShift?.let { Insights.fmt1(it) } ?: "—", if (s.avgShift != null) "points eased after a deep dive, on average" else "points eased (after a deep dive)", p.low, Modifier.weight(1f))
        }

        Patterns.reality(entries)?.let { r -> RealityCard(r, t) }

        val mood = Patterns.moodByDay(moods)
        if (mood.size >= 2) {
            SectionLabel("How you've felt")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("Your \"Right now\" ratings, one point a day. Lower is easier.", style = Type.small, color = p.inkSoft)
                Gap(12.dp)
                MoodChart(mood.map { it.second }, t)
                Gap(8.dp)
                val first = mood.take((mood.size / 2).coerceAtLeast(1)).map { it.second }.average()
                val last = mood.takeLast((mood.size / 2).coerceAtLeast(1)).map { it.second }.average()
                val d = first - last
                Text(
                    when {
                        d >= 0.5 -> "Easier lately: your recent ratings average ${Insights.fmt1(last.toFloat())}, down from ${Insights.fmt1(first.toFloat())}."
                        d <= -0.5 -> "It's been harder lately (${Insights.fmt1(last.toFloat())}, from ${Insights.fmt1(first.toFloat())}). That's when writing helps most."
                        else -> "Steady: averaging ${Insights.fmt1(mood.map { it.second }.average().toFloat())} out of 10."
                    },
                    style = Type.smallMedium, color = p.ink,
                )
            }
        }

        val deep = entries.filter { it.kind == Kind.DEEP && it.shift != null }.take(10).reversed()
        if (deep.isNotEmpty()) {
            SectionLabel("Before and after")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("Each pair is one deep dive: how strong your feelings were before (pale) and after (solid).", style = Type.small, color = p.inkSoft)
                Gap(14.dp)
                val before = deep.map { e -> e.feelings.map { it.before }.average().toFloat() }
                val after = deep.map { e -> e.feelings.mapNotNull { it.after }.average().toFloat() }
                Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                    val n = deep.size
                    val slot = size.width / n
                    val bw = (slot * 0.28f).coerceAtMost(18.dp.toPx())
                    for (k in 0..4) { val y = size.height - size.height * k / 4f; drawLine(p.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f) }
                    for (i in 0 until n) {
                        val x = slot * i + slot / 2f
                        val hb = size.height * before[i] / 10f * t
                        val ha = size.height * after[i] / 10f * t
                        drawRoundRect(p.high.copy(alpha = 0.28f), Offset(x - bw - 2f, size.height - hb), Size(bw, hb), CornerRadius(bw / 2f))
                        drawRoundRect(p.level(after[i]), Offset(x + 2f, size.height - ha), Size(bw, ha), CornerRadius(bw / 2f))
                    }
                }
                Gap(8.dp)
                Text("Average: ${Insights.fmt1(before.average().toFloat())} before → ${Insights.fmt1(after.average().toFloat())} after", style = Type.smallMedium, color = p.ink)
            }
        }

        val best = Patterns.bestBalanced(entries)
        if (best.isNotEmpty()) {
            SectionLabel("Thoughts that helped most")
            best.forEach { e ->
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = { nav.go(Route.Detail(e.id)) }, padding = PaddingValues(16.dp)) {
                    Text(e.balanced, style = Type.body.copy(fontFamily = Serif), color = p.ink, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Gap(8.dp)
                    Pill("Eased ${Insights.fmt1(e.shift ?: 0f)} points", p.low)
                }
            }
        }

        if (entries.size >= 3) {
            SectionLabel("Patterns")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("WHEN YOU WRITE", style = Type.label, color = p.inkSoft)
                Gap(10.dp)
                val parts = Patterns.byPartOfDay(entries)
                val maxN = parts.maxOf { it.second }.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                    parts.forEach { (pt, n, avg) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(if (n > 0) "$n" else "", style = Type.smallMedium, color = p.ink)
                            Box(Modifier.width(26.dp).height((70f * n / maxN * t).dp.coerceAtLeast(3.dp))
                                .padding(0.dp).then(Modifier), contentAlignment = Alignment.BottomCenter) {
                                Canvas(Modifier.fillMaxSize()) { drawRoundRect(if (avg != null) p.level(avg) else p.line, cornerRadius = CornerRadius(8.dp.toPx())) }
                            }
                            Gap(4.dp)
                            Text(pt.label, style = Type.small, color = p.inkSoft)
                        }
                    }
                }
                val hardest = parts.filter { it.second >= 2 && it.third != null }.maxByOrNull { it.third!! }
                if (hardest != null) { Gap(8.dp); Text("Feelings run strongest in the ${hardest.first.label.lowercase()} (${Insights.fmt1(hardest.third!!)}/10 on average).", style = Type.smallMedium, color = p.ink) }
                val ctx = Patterns.byContext(entries).take(4)
                if (ctx.isNotEmpty()) {
                    Gap(18.dp)
                    Text("WHERE OR WHO", style = Type.label, color = p.inkSoft)
                    Gap(8.dp)
                    ChipFlow { ctx.forEach { (tag, n, avg) -> Pill("$tag · $n" + (avg?.let { " · ${Insights.fmt1(it)}/10" } ?: ""), avg?.let { p.level(it) }) } }
                }
                val body = Patterns.topBody(entries)
                if (body.isNotEmpty()) {
                    Gap(18.dp)
                    Text("WHERE YOU FEEL IT", style = Type.label, color = p.inkSoft)
                    Gap(8.dp)
                    ChipFlow { body.forEach { (id, n) -> Pill("${Body.name(id)} · $n", familyColor("happy", p.dark)) } }
                }
                if (entries.size < 8) { Gap(14.dp); Text("Based on ${entries.size} entries, so treat these as early hints.", style = Type.small, color = p.inkFaint) }
            }
        }

        val feelings = Insights.topFeelings(entries)
        if (feelings.isNotEmpty()) {
            SectionLabel("Feelings you name most")
            CalmCard(Modifier.fillMaxWidth()) {
                val max = feelings.first().second.toFloat()
                feelings.forEach { (w, n) ->
                    val fam = entries.flatMap { it.feelings }.firstOrNull { it.word == w }?.family ?: Wheel.familyOf(w) ?: "other"
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(w, style = Type.small, color = p.ink, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ProgressLine(n / max * t, familyColor(fam, p.dark), Modifier.weight(1f), height = 10.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("$n", style = Type.smallMedium, color = p.inkSoft)
                    }
                }
            }
        }

        val traps = Insights.topTraps(entries)
        if (traps.isNotEmpty()) {
            SectionLabel("Thinking traps you spot most")
            CalmCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route.Traps) }) {
                ChipFlow { traps.forEach { (id, n) -> Pill("${Traps.name(id)} · $n", p.accent) } }
                Gap(10.dp)
                Text("Spotting a trap is half the work. Tap to read about each one.", style = Type.small, color = p.inkSoft)
            }
        }
        if (entries.isEmpty()) {
            Gap(20.dp)
            Text(if (range.days != null) "No entries in ${range.label.lowercase()}. Try a longer range." else "No entries yet.", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Gap(28.dp)
    }
}

/** Fears compared with what really happened: the evidence that most of what the mind predicts doesn't arrive. */
@Composable
private fun RealityCard(r: Patterns.Reality, t: Float) {
    val p = LocalPalette.current
    SectionLabel("Fears and what really happened")
    CalmCard(Modifier.fillMaxWidth().testTag("reality")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                val hard = r.happened - r.coped
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 14.dp.toPx()
                    val inset = sw / 2
                    val arc = Size(size.width - sw, size.height - sw)
                    drawArc(p.inset, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw))
                    var start = -90f
                    listOf(r.didntHappen to p.low, r.coped to p.mid, hard to p.high).forEach { (n, c) ->
                        val sweep = 360f * n / r.checked * t
                        if (sweep > 0f) drawArc(c, start, (sweep - 3f).coerceAtLeast(0.5f), false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
                        start += 360f * n / r.checked * t
                    }
                }
                Column(Modifier.padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${r.didntHappen}/${r.checked}", style = Type.title, color = p.low)
                    // Each line shrinks if it has to, so large text never runs over the ring.
                    for (line in listOf("didn't come", "true as feared")) FitText(line, Type.small.copy(fontSize = Type.small.fontSize * 0.85f, lineHeight = Type.small.fontSize * 1.15f), p.inkSoft)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Legend(p.low, "Didn't happen or better than feared", r.didntHappen)
                Legend(p.mid, "Happened, and I coped", r.coped)
                Legend(p.high, "Happened, and it was hard", r.happened - r.coped)
            }
        }
        Gap(18.dp)
        Compare("How likely they felt", r.avgLikelihood / 100f, "${r.avgLikelihood}%", "How often they came true", r.actualRate / 100f, "${r.actualRate}%", t)
        Gap(14.dp)
        Compare("How bad I expected", r.avgFearedBadness / 10f, "${Insights.fmt1(r.avgFearedBadness)}/10", "How bad it really was", r.avgActualBadness / 10f, "${Insights.fmt1(r.avgActualBadness)}/10", t)
        val pts = r.points.takeLast(8)
        if (pts.size >= 2) {
            Gap(18.dp)
            Text("EACH FEAR: EXPECTED → REAL", style = Type.label, color = p.inkSoft)
            Gap(8.dp)
            Canvas(Modifier.fillMaxWidth().height((pts.size * 22).dp)) {
                val row = size.height / pts.size
                pts.forEachIndexed { i, (feared, real) ->
                    val y = row * i + row / 2
                    val xf = size.width * feared / 10f
                    val xr = size.width * (feared + (real - feared) * t) / 10f
                    drawLine(p.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    drawLine(p.inkFaint.copy(alpha = 0.5f), Offset(xf, y), Offset(xr, y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(p.high.copy(alpha = 0.45f), 6.dp.toPx(), Offset(xf, y))
                    drawCircle(if (real <= 3) p.low else p.mid, 6.dp.toPx(), Offset(xr, y))
                }
            }
            Gap(4.dp)
            Row { Text("0 · not bad", style = Type.small, color = p.inkFaint, modifier = Modifier.weight(1f)); Text("10 · as bad as it gets", style = Type.small, color = p.inkFaint) }
        }
        Gap(14.dp)
        Text(
            when {
                r.didntHappen * 2 > r.checked -> "Most of what you feared didn't happen as feared. Your mind's predictions are guesses, and often gloomy ones."
                r.coped == r.happened && r.happened > 0 -> "When fears did come true, you coped every time."
                else -> "Every fear you check teaches your mind something. Keep testing them."
            },
            style = Type.bodyMedium, color = p.ink,
        )
    }
}

@Composable
private fun Legend(c: Color, label: String, n: Int) {
    val p = LocalPalette.current
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Dot(c, 10.dp); Spacer(Modifier.width(8.dp))
        Text(label, style = Type.small, color = p.inkSoft, modifier = Modifier.weight(1f))
        Text("$n", style = Type.smallMedium, color = p.ink)
    }
}

@Composable
private fun Compare(aLabel: String, a: Float, aText: String, bLabel: String, b: Float, bText: String, t: Float) {
    val p = LocalPalette.current
    Column {
        Row { Text(aLabel, style = Type.small, color = p.inkSoft, modifier = Modifier.weight(1f)); Text(aText, style = Type.smallMedium, color = p.high) }
        ProgressLine(a * t, p.high.copy(alpha = 0.55f), Modifier.fillMaxWidth().padding(vertical = 4.dp), height = 10.dp)
        Row { Text(bLabel, style = Type.small, color = p.inkSoft, modifier = Modifier.weight(1f)); Text(bText, style = Type.smallMedium, color = p.low) }
        ProgressLine(b * t, p.low, Modifier.fillMaxWidth().padding(vertical = 4.dp), height = 10.dp)
    }
}

@Composable
private fun MoodChart(values: List<Float>, t: Float) {
    val p = LocalPalette.current
    val avg = values.average().toFloat()
    Canvas(Modifier.fillMaxWidth().height(140.dp).testTag("mood_chart")) {
        val n = values.size
        val stepX = if (n > 1) size.width / (n - 1) else size.width
        fun y(v: Float) = size.height - size.height * v / 10f
        for (k in 0..2) { val yy = size.height * k / 2f; drawLine(p.line, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1f) }
        val upto = ((n - 1) * t).coerceAtLeast(0f)
        val line = Path(); val area = Path()
        values.forEachIndexed { i, v ->
            if (i > upto + 0.001f) return@forEachIndexed
            val x = stepX * i; val yy = y(v)
            if (i == 0) { line.moveTo(x, yy); area.moveTo(x, size.height); area.lineTo(x, yy) } else { line.lineTo(x, yy); area.lineTo(x, yy) }
        }
        val lastX = stepX * upto.roundToInt()
        area.lineTo(lastX, size.height); area.close()
        drawPath(area, Brush.verticalGradient(listOf(p.accent.copy(alpha = 0.25f), p.accent.copy(alpha = 0f))))
        drawPath(line, p.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        values.forEachIndexed { i, v -> if (i <= upto + 0.001f) drawCircle(p.level(v), 4.5.dp.toPx(), Offset(stepX * i, y(v))) }
        drawLine(p.inkFaint, Offset(0f, y(avg)), Offset(size.width, y(avg)), strokeWidth = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    }
}

@Composable
private fun Tile(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    CalmCard(modifier, padding = PaddingValues(16.dp)) {
        Text(value, style = Type.title, color = color, maxLines = 1)
        Gap(2.dp)
        Text(label, style = Type.small, color = p.inkSoft, minLines = 2)
    }
}
