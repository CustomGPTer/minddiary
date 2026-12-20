// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import uk.jj.minddiary.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The butterfly from the app icon. Its wings are two halves so they can open and gently beat.
 * open: 0 = wings folded edge-on, 1 = fully open. With flutter on, the wings breathe slowly.
 */
@Composable
fun Butterfly(width: Dp, modifier: Modifier = Modifier, open: Float = 1f, flutter: Boolean = false) {
    val reduce = LocalReduceMotion.current
    val beat = if (flutter && !reduce) {
        val t = rememberInfiniteTransition(label = "beat")
        t.animateFloat(1f, 0.78f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "wing").value
    } else 1f
    val lift = if (flutter && !reduce) {
        val t = rememberInfiniteTransition(label = "hover")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "lift").value
    } else 0.5f
    val scaleX = (open * beat).coerceIn(0.02f, 1.05f)
    val h = width * (497f / 720f)
    Row(modifier.width(width).height(h).offset(y = ((lift - 0.5f) * 6f).dp), horizontalArrangement = Arrangement.Center) {
        Image(
            painterResource(R.drawable.wing_left), null, contentScale = ContentScale.FillBounds,
            modifier = Modifier.width(width / 2).fillMaxHeight().graphicsLayer { this.scaleX = scaleX; transformOrigin = TransformOrigin(1f, 0.5f) },
        )
        Image(
            painterResource(R.drawable.wing_right), null, contentScale = ContentScale.FillBounds,
            modifier = Modifier.width(width / 2).fillMaxHeight().graphicsLayer { this.scaleX = scaleX; transformOrigin = TransformOrigin(0f, 0.5f) },
        )
    }
}

/** A soft pastel sky used behind the opening screen and hero cards. */
fun skyColours(dark: Boolean): Pair<Color, Color> =
    if (dark) Color(0xFF2A2438) to Color(0xFF3D3450) else Color(0xFFCFE9E3) to Color(0xFFF9E7DA)

private data class Puff(val angle: Float, val dist: Float, val r: Float, val drift: Float)

/**
 * The opening screen. A grey cloud of worry thins and drifts apart, the sky clears to dawn,
 * and the butterfly opens its wings. A thought is not a fact.
 * It lasts two seconds, and a tap skips it.
 */
@Composable
fun OpeningScreen(title: String, onDone: () -> Unit) {
    val p = LocalPalette.current
    val reduce = LocalReduceMotion.current
    val a = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) delay(700) else a.animateTo(1f, tween(2000, easing = LinearEasing))
        delay(120)
        onDone()
    }
    val t = a.value
    val (endTop, endBottom) = skyColours(p.dark)
    val clear = ease(((t - 0.05f) / 0.55f).coerceIn(0f, 1f))
    val top = lerp(Color(0xFF2E3140), endTop, clear)
    val bottom = lerp(Color(0xFF4E5364), endBottom, clear)
    val puffs = remember {
        val rnd = java.util.Random(7)
        List(22) { Puff(rnd.nextFloat() * 2f * PI.toFloat(), 0.15f + rnd.nextFloat() * 0.55f, 0.16f + rnd.nextFloat() * 0.16f, 0.6f + rnd.nextFloat() * 0.8f) }
    }
    val motes = remember { val rnd = java.util.Random(3); List(18) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.4f + rnd.nextFloat() * 0.6f) } }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
    ) {
        val dark = p.dark
        val glowCol = if (dark) Color(0xFFB9A9DC) else Color.White
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.42f)
            val unit = size.width * 0.5f
            // The cloud of worry: thick at first, then thinning and drifting apart.
            val dissolve = ease(((t - 0.08f) / 0.62f).coerceIn(0f, 1f))
            puffs.forEach { pf ->
                val d = (pf.dist + dissolve * pf.drift * 1.3f) * unit * 0.55f
                val pos = Offset(c.x + cos(pf.angle) * d * 1.35f, c.y + sin(pf.angle) * d * 0.6f)
                val rad = pf.r * unit * (1f + dissolve * 0.9f)
                val alpha = (0.55f * (1f - dissolve)).coerceIn(0f, 1f)
                if (alpha > 0.01f) drawCircle(
                    Brush.radialGradient(listOf(Color(0xFF8D93A3).copy(alpha = alpha), Color(0xFF8D93A3).copy(alpha = 0f)), pos, rad),
                    rad, pos,
                )
            }
            // Light rising once the sky clears.
            val glow = ease(((t - 0.35f) / 0.5f).coerceIn(0f, 1f))
            if (glow > 0f) drawCircle(
                Brush.radialGradient(listOf(glowCol.copy(alpha = (if (dark) 0.32f else 0.55f) * glow), glowCol.copy(alpha = 0f)), c, unit * 1.1f),
                unit * 1.1f, c,
            )
            motes.forEach { (x, y, s) ->
                val ma = glow * s * 0.8f
                if (ma > 0.02f) {
                    val py = size.height * (0.15f + y * 0.7f) - t * 60f * s
                    drawCircle(Color.White.copy(alpha = ma), 2.2f * s * density, Offset(size.width * x, py))
                }
            }
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val wings = ((t - 0.32f) / 0.42f).coerceIn(0f, 1f)
            val open = if (reduce) 1f else overshoot(wings)
            Box(Modifier.alpha(((t - 0.3f) / 0.18f).coerceIn(0f, 1f)).offset(y = ((1f - ease(wings)) * 24f).dp)) {
                Butterfly(190.dp, open = open)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(30.dp))
            val ti = ease(((t - 0.55f) / 0.3f).coerceIn(0f, 1f))
            Text(
                title, style = Type.display.copy(fontSize = Type.display.fontSize * 1.3f), textAlign = TextAlign.Center,
                color = if (p.dark) Color(0xFFF4EFF6) else Color(0xFF2A2433),
                modifier = Modifier.alpha(ti).offset(y = ((1f - ti) * 14f).dp),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
            val tl = ease(((t - 0.72f) / 0.25f).coerceIn(0f, 1f))
            Text(
                "A thought is not a fact.", style = Type.body.copy(fontFamily = Serif, fontSize = Type.body.fontSize * 1.08f),
                color = if (p.dark) Color(0xFFD5CDE3) else Color(0xFF5A5263), modifier = Modifier.alpha(tl),
            )
        }
    }
}

fun ease(x: Float): Float = x * x * (3 - 2 * x)

/** Opens past fully open, then settles: the feel of wings catching the air. */
fun overshoot(x: Float): Float {
    if (x <= 0f) return 0.02f
    if (x >= 1f) return 1f
    val s = 1.70158f * 1.2f
    val y = x - 1f
    return (y * y * ((s + 1) * y + s) + 1f).coerceAtLeast(0.02f)
}

/** A slim bar that fills in, used for steps and before-and-after comparisons. */
@Composable
fun ProgressLine(fraction: Float, color: Color, modifier: Modifier = Modifier, track: Color? = null, height: Dp = 6.dp) {
    val p = LocalPalette.current
    Box(modifier.height(height).background(track ?: p.inset, androidx.compose.foundation.shape.CircleShape)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color, androidx.compose.foundation.shape.CircleShape))
    }
}

/** Colour for a level of difficult feeling, 0 calm to 10 overwhelming. */
fun levelWord(level: Int): String = when (level) {
    0 -> "None"
    in 1..3 -> "Mild"
    in 4..6 -> "Noticeable"
    in 7..8 -> "Strong"
    else -> "Overwhelming"
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Butterfly(110.dp, flutter = true)
        Gap(16.dp)
        Text(title, style = Type.heading, color = p.ink, textAlign = TextAlign.Center)
        Gap(6.dp)
        Text(body, style = Type.small, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
    }
}

/** Little dots used to tell the feeling families apart. */
@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).background(color, androidx.compose.foundation.shape.CircleShape))
}

@Composable
fun BoxWithLabel(label: String, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column { Text(label.uppercase(), style = Type.label, color = p.inkSoft); Gap(8.dp); content() }
}
