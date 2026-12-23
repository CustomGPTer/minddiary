// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import uk.jj.minddiary.logic.Wheel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/** WCAG contrast ratio between two opaque colours. */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f; val lb = b.luminance() + 0.05f
    return if (la > lb) la / lb else lb / la
}

/** A colour drawn at [alpha] over [base], as it is actually seen. */
fun over(c: Color, alpha: Float, base: Color): Color = Color(
    red = c.red * alpha + base.red * (1 - alpha), green = c.green * alpha + base.green * (1 - alpha), blue = c.blue * alpha + base.blue * (1 - alpha),
)

/** White or near-black text, whichever reads more clearly on [bg]. */
fun readableOn(bg: Color): Color {
    val darkInk = Color(0xFF221C28)
    return if (contrast(Color.White, bg) >= contrast(darkInk, bg)) Color.White else darkInk
}

/** Colour of each feeling family, softened for dark mode. */
fun familyColor(id: String, dark: Boolean): Color = when (id) {
    "happy" -> if (dark) Color(0xFFF0A88F) else Color(0xFFE0876A)
    "surprised" -> if (dark) Color(0xFFEDB866) else Color(0xFFD9973A)
    "drained" -> if (dark) Color(0xFF6CC9B0) else Color(0xFF3FA88E)
    "fearful" -> if (dark) Color(0xFF63C2D2) else Color(0xFF2A9DB0)
    "angry" -> if (dark) Color(0xFF9C9AD8) else Color(0xFF6E6CB0)
    "disgusted" -> if (dark) Color(0xFFC29FD4) else Color(0xFF9C74B0)
    "sad" -> if (dark) Color(0xFFE59AA8) else Color(0xFFC66F80)
    else -> if (dark) Color(0xFFB9B1BD) else Color(0xFF675F6C)
}

/**
 * The feelings wheel. First it shows the seven families; tapping one opens that family's ring of
 * feelings with finer words around the outside. Tap any word to choose it, tap the middle to go back.
 */
@Composable
fun FeelingsWheel(selected: Set<String>, onToggle: (word: String, family: String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val reduce = LocalReduceMotion.current
    var focus by remember { mutableStateOf<String?>(null) }
    val anim = remember { Animatable(1f) }
    LaunchedEffect(focus) { if (!reduce) { anim.snapTo(0f); anim.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) } }
    val measurer = rememberTextMeasurer()
    val sel by rememberUpdatedState(selected)
    val toggle by rememberUpdatedState(onToggle)
    val families = Wheel.families

    Canvas(
        modifier.fillMaxWidth().aspectRatio(1f).testTag("wheel")
            .semantics {
                contentDescription = if (focus == null) "Feelings wheel: choose a family" else "Feelings wheel: ${Wheel.family(focus!!)?.name}"
                // Every family and every word can be reached with TalkBack or a keyboard, not only by touching the drawing.
                val f = focus
                customActions = if (f == null) families.map { fam -> CustomAccessibilityAction("Open ${fam.name}") { focus = fam.id; true } }
                else {
                    val fam = Wheel.family(f)
                    val words = fam?.leaves?.flatMap { listOf(it.word) + it.finer }.orEmpty()
                    listOf(CustomAccessibilityAction("Back to all families") { focus = null; true }) +
                        words.map { w -> CustomAccessibilityAction(if (w in sel) "Remove $w" else "Choose $w") { toggle(w, f); true } }
                }
            }
            .pointerInput(focus) {
                detectTapGestures { pos ->
                    // While the ring is still turning into place the words aren't where they will be: wait for it to settle.
                    if (anim.value < 0.999f) return@detectTapGestures
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.width / 2f
                    val d = hypot(pos.x - c.x, pos.y - c.y) / r
                    var ang = Math.toDegrees(atan2((pos.y - c.y).toDouble(), (pos.x - c.x).toDouble())).toFloat() + 90f
                    if (ang < 0) ang += 360f
                    val f = focus
                    if (f == null) {
                        if (d in INNER..1f) {
                            val i = (ang / (360f / families.size)).toInt().coerceIn(0, families.lastIndex)
                            focus = families[i].id
                        }
                    } else {
                        val fam = Wheel.family(f) ?: return@detectTapGestures
                        when {
                            d < CENTRE -> focus = null
                            d < MIDDLE -> {
                                val i = (ang / (360f / fam.leaves.size)).toInt().coerceIn(0, fam.leaves.lastIndex)
                                toggle(fam.leaves[i].word, fam.id)
                            }
                            d <= 1.02f -> {
                                val words = fam.leaves.flatMap { it.finer }
                                val i = (ang / (360f / words.size)).toInt().coerceIn(0, words.lastIndex)
                                toggle(words[i], fam.id)
                            }
                        }
                    }
                }
            },
    ) {
        val t = anim.value
        val r = size.minDimension / 2f
        val c = center
        withTransform({
            rotate(-24f * (1f - t), c)
            scale(0.9f + 0.1f * t, 0.9f + 0.1f * t, c)
        }) {
            val f = focus
            if (f == null) {
                val sweep = 360f / families.size
                families.forEachIndexed { i, fam ->
                    val col = familyColor(fam.id, p.dark)
                    val chosen = fam.leaves.any { l -> l.word in sel || l.finer.any { it in sel } }
                    wedge(c, r * INNER, r, -90f + i * sweep, sweep, col.copy(alpha = (if (chosen) 0.95f else 0.78f) * t.coerceAtLeast(0.2f)), p.surface)
                    label(measurer, fam.name, c, r * INNER, r, -90f + (i + 0.5f) * sweep, 15f, readableOn(over(col, if (chosen) 0.95f else 0.78f, p.surface)), radial = false, bold = true)
                    if (chosen) drawCircle(Color.White, r * 0.035f, polar(c, r * 0.9f, -90f + (i + 0.5f) * sweep))
                }
                drawCircle(p.surface, r * INNER - 2f, c)
                drawCircle(p.line, r * INNER - 2f, c, style = Stroke(1.5f))
                centred(measurer, "Tap a\nfamily", c, TextStyle(fontFamily = Sans, fontSize = 13.sp, color = p.inkSoft, lineHeight = 16.sp))
            } else {
                val fam = Wheel.family(f) ?: return@withTransform
                val col = familyColor(fam.id, p.dark)
                val n = fam.leaves.size
                val sweep = 360f / n
                fam.leaves.forEachIndexed { i, leaf ->
                    val on = leaf.word in sel
                    wedge(c, r * CENTRE, r * MIDDLE, -90f + i * sweep, sweep, col.copy(alpha = if (on) 1f else 0.72f), p.surface)
                    label(measurer, leaf.word, c, r * CENTRE, r * MIDDLE, -90f + (i + 0.5f) * sweep, 13f, readableOn(over(col, if (on) 1f else 0.72f, p.surface)), radial = true, bold = on)
                }
                val words = fam.leaves.flatMap { it.finer }
                val s2 = 360f / words.size
                words.forEachIndexed { i, w ->
                    val on = w in sel
                    wedge(c, r * MIDDLE, r, -90f + i * s2, s2, col.copy(alpha = if (on) 0.95f else 0.38f), p.surface)
                    val outer = over(col, if (on) 0.95f else 0.38f, p.surface)
                    label(measurer, w, c, r * MIDDLE, r, -90f + (i + 0.5f) * s2, 12.5f, if (on) readableOn(outer) else p.ink, radial = true, bold = on)
                    if (on) drawCircle(readableOn(outer), r * 0.022f, polar(c, r * 0.965f, -90f + (i + 0.5f) * s2))
                }
                drawCircle(col, r * CENTRE - 2f, c)
                centred(measurer, fam.name + "\n‹ all", c, TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = readableOn(col), lineHeight = 16.sp))
            }
        }
    }
}

private const val INNER = 0.30f
private const val CENTRE = 0.22f
private const val MIDDLE = 0.58f

private fun polar(c: Offset, r: Float, deg: Float): Offset {
    val a = deg * PI.toFloat() / 180f
    return Offset(c.x + r * kotlin.math.cos(a), c.y + r * kotlin.math.sin(a))
}

private fun DrawScope.wedge(c: Offset, r0: Float, r1: Float, start: Float, sweep: Float, fill: Color, gap: Color) {
    val path = Path().apply {
        arcTo(androidx.compose.ui.geometry.Rect(c.x - r1, c.y - r1, c.x + r1, c.y + r1), start, sweep, true)
        arcTo(androidx.compose.ui.geometry.Rect(c.x - r0, c.y - r0, c.x + r0, c.y + r0), start + sweep, -sweep, false)
        close()
    }
    drawPath(path, fill)
    drawPath(path, gap, style = Stroke(width = 2.5f))
}

/** Draws a label inside a wedge, shrinking it until it fits. Radial labels read outwards and are never upside down. */
private fun DrawScope.label(m: TextMeasurer, text: String, c: Offset, r0: Float, r1: Float, mid: Float, sp: Float, color: Color, radial: Boolean, bold: Boolean) {
    val room = (r1 - r0) - 14f * density
    var size = sp
    var res = m.measure(text, TextStyle(fontFamily = Sans, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, fontSize = size.sp, color = color))
    if (radial) {
        while (res.size.width > room && size > 8.5f) {
            size -= 0.5f
            res = m.measure(text, TextStyle(fontFamily = Sans, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, fontSize = size.sp, color = color))
        }
    }
    val rm = (r0 + r1) / 2f
    val pos = polar(c, rm, mid)
    val w = res.size.width.toFloat(); val h = res.size.height.toFloat()
    if (!radial) {
        drawText(res, topLeft = Offset(pos.x - w / 2f, pos.y - h / 2f))
        return
    }
    var angle = mid
    val norm = ((mid % 360f) + 360f) % 360f
    if (norm > 90f && norm < 270f) angle += 180f
    rotate(angle, pos) { drawText(res, topLeft = Offset(pos.x - w / 2f, pos.y - h / 2f)) }
}

private fun DrawScope.centred(m: TextMeasurer, text: String, c: Offset, style: TextStyle) {
    val res = m.measure(text, style.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    drawText(res, topLeft = Offset(c.x - res.size.width / 2f, c.y - res.size.height / 2f))
}
