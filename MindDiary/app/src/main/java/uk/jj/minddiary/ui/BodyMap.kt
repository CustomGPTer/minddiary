// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import uk.jj.minddiary.logic.Body
import kotlin.math.hypot

/** A gentle front-view figure. Tap where you feel it; chosen places glow softly. */
@Composable
fun BodyMap(selected: Set<String>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val reduce = LocalReduceMotion.current
    val pulse = if (reduce) 0.5f else rememberInfiniteTransition(label = "pulse")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p").value
    val sel by rememberUpdatedState(selected)
    val tap by rememberUpdatedState(onToggle)
    val glow = familyColor("happy", p.dark)
    Canvas(
        modifier.fillMaxWidth(0.62f).aspectRatio(0.5f).testTag("bodymap")
            .semantics { contentDescription = "Body map. Chosen: " + sel.joinToString { Body.name(it) }.ifEmpty { "nothing yet" } }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val sx = size.width / 100f; val sy = size.height / 200f
                    var best: String? = null; var bestD = Float.MAX_VALUE
                    Body.areas.forEach { a -> a.points.forEach { (x, y) ->
                        val d = hypot(pos.x - x * sx, pos.y - y * sy)
                        if (d < bestD) { bestD = d; best = a.id }
                    } }
                    if (best != null && bestD < size.width * 0.16f) tap(best!!)
                }
            },
    ) {
        val sx = size.width / 100f; val sy = size.height / 200f
        figure(sx, sy, if (p.dark) p.line else androidx.compose.ui.graphics.lerp(p.inset, p.line, 0.6f), p.inkFaint.copy(alpha = 0.45f))
        Body.areas.forEach { a ->
            val on = a.id in sel
            a.points.forEach { (x, y) ->
                val c = Offset(x * sx, y * sy)
                if (on) {
                    val rr = size.width * (0.13f + 0.03f * pulse)
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.85f), glow.copy(alpha = 0f)), c, rr), rr, c)
                    drawCircle(glow, size.width * 0.035f, c)
                    drawCircle(Color.White, size.width * 0.035f, c, style = Stroke(2f * density))
                } else {
                    drawCircle(p.inkFaint.copy(alpha = 0.55f), size.width * 0.022f, c)
                }
            }
        }
    }
}

/** A simple, friendly human outline drawn from rounded shapes. */
private fun DrawScope.figure(sx: Float, sy: Float, fill: Color, line: Color) {
    val body = Path().apply {
        // Head
        addOval(androidx.compose.ui.geometry.Rect(Offset(50f * sx, 18f * sy), 11f * sx))
    }
    drawPath(body, fill)
    drawPath(body, line, style = Stroke(1.5f * density))
    // Neck
    drawRoundRect(fill, Offset(45f * sx, 30f * sy), Size(10f * sx, 12f * sy), CornerRadius(4f * sx))
    // Torso
    val torso = Path().apply {
        moveTo(30f * sx, 46f * sy)
        quadraticTo(50f * sx, 40f * sy, 70f * sx, 46f * sy)
        quadraticTo(74f * sx, 70f * sy, 66f * sx, 100f * sy)
        lineTo(34f * sx, 100f * sy)
        quadraticTo(26f * sx, 70f * sy, 30f * sx, 46f * sy)
        close()
    }
    drawPath(torso, fill)
    drawPath(torso, line, style = Stroke(1.5f * density))
    // Arms and legs as soft capsules
    fun limb(x0: Float, y0: Float, x1: Float, y1: Float, w: Float) {
        drawLine(line, Offset(x0 * sx, y0 * sy), Offset(x1 * sx, y1 * sy), strokeWidth = w * sx + 3f * density, cap = StrokeCap.Round)
        drawLine(fill, Offset(x0 * sx, y0 * sy), Offset(x1 * sx, y1 * sy), strokeWidth = w * sx, cap = StrokeCap.Round)
    }
    limb(29f, 50f, 20f, 82f, 9f); limb(20f, 82f, 15f, 104f, 8f)
    limb(71f, 50f, 80f, 82f, 9f); limb(80f, 82f, 85f, 104f, 8f)
    limb(41f, 102f, 40f, 150f, 12f); limb(40f, 150f, 39f, 188f, 10f)
    limb(59f, 102f, 60f, 150f, 12f); limb(60f, 150f, 61f, 188f, 10f)
    drawRoundRect(fill, Offset(33f * sx, 96f * sy), Size(34f * sx, 12f * sy), CornerRadius(6f * sx))
}
