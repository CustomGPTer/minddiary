// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.WhenToWrite

@Composable
fun Onboarding(store: Store, platform: Platform) {
    val p = LocalPalette.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    val last = 5
    // Without this the phone's own Back closed the app.
    androidx.activity.compose.BackHandler(enabled = page > 0) { page-- }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp, start = 24.dp, end = 24.dp)) {
            for (i in 0..last) {
                Box(Modifier.weight(1f).padding(horizontal = 3.dp).height(4.dp).clip(CircleShape).background(if (i <= page) p.accent else p.inset))
            }
        }
        AnimatedContent(page, transitionSpec = {
            (slideInHorizontally(tween(380)) { it / 4 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(260)) { -it / 4 } + fadeOut(tween(200)))
        }, modifier = Modifier.weight(1f), label = "onb") { pg ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (pg) {
                    0 -> Welcome()
                    1 -> HowItWorks()
                    2 -> WhenPage()
                    3 -> PrivatePage()
                    4 -> HonestPage(platform)
                    else -> NamePage(name) { name = it }
                }
            }
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            when (page) {
                0 -> PrimaryButton("Begin", Modifier.fillMaxWidth().testTag("begin")) { page++ }
                4 -> PrimaryButton("I understand", Modifier.fillMaxWidth().testTag("understand")) { page++ }
                last -> PrimaryButton("Open my diary", Modifier.fillMaxWidth().testTag("done")) {
                    store.updateSettings { it.copy(onboarded = true, name = name.trim()) }
                }
                else -> PrimaryButton("Continue", Modifier.fillMaxWidth().testTag("continue")) { page++ }
            }
            if (page in 1..last) TextButtonCalm("Back", Modifier.align(Alignment.CenterHorizontally)) { page-- }
        }
    }
}

@Composable
private fun Welcome() {
    val p = LocalPalette.current
    val (a, b) = skyColours(p.dark)
    Gap(28.dp)
    Box(Modifier.size(240.dp).clip(CircleShape).background(Brush.radialGradient(listOf(b, a))), contentAlignment = Alignment.Center) {
        Butterfly(170.dp, flutter = true)
    }
    Gap(28.dp)
    Text("Welcome to Mind Diary", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(12.dp)
    Text(
        "A private place to catch difficult thoughts, test them against the facts, and see what really happens.",
        style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center,
    )
    Gap(18.dp)
    Text("Built on cognitive behavioural therapy (CBT).", style = Type.small, color = p.inkFaint, textAlign = TextAlign.Center)
}

@Composable
private fun HowItWorks() {
    val p = LocalPalette.current
    val reduce = LocalReduceMotion.current
    val examples = listOf(
        Triple("\"They're ignoring me.\"", "Hurt", familyColor("sad", p.dark)),
        Triple("\"How rude of them.\"", "Irritated", familyColor("angry", p.dark)),
        Triple("\"They're probably busy.\"", "Calm", familyColor("happy", p.dark)),
    )
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(reduce) { if (!reduce) while (true) { delay(2600); i = (i + 1) % examples.size } }
    val pulse = if (reduce) 1f else rememberInfiniteTransition(label = "flow").animateFloat(0.35f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a").value
    Gap(24.dp)
    Text("It's not just what happens", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(10.dp)
    Text("How we feel depends a lot on what we tell ourselves about what happened.", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    Gap(24.dp)
    FlowBox("Situation", "A friend reads your message and doesn't reply.", familyColor("drained", p.dark))
    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.accent, modifier = Modifier.size(30.dp).alpha(pulse))
    Crossfade(i, animationSpec = tween(500), label = "thought") { k -> FlowBox("Thought", examples[k].first, familyColor("fearful", p.dark)) }
    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.accent, modifier = Modifier.size(30.dp).alpha(pulse))
    Crossfade(i, animationSpec = tween(500), label = "feeling") { k -> FlowBox("Feeling", examples[k].second, examples[k].third) }
    Gap(18.dp)
    Text("Same moment, different thought, different feeling.", style = Type.smallMedium, color = p.ink, textAlign = TextAlign.Center)
}

@Composable
private fun FlowBox(label: String, text: String, c: Color) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.copy(alpha = 0.14f)).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(c, 12.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label.uppercase(), style = Type.label, color = p.inkSoft)
            Text(text, style = Type.bodyMedium, color = p.ink)
        }
    }
}

@Composable
private fun WhenPage() {
    val p = LocalPalette.current
    Gap(24.dp)
    Text("When to write", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(10.dp)
    Text("Ask yourself \"What is going through my mind?\" when:", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    Gap(20.dp)
    WhenToWrite.triggers.forEachIndexed { i, t ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(p.surface).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(p.accentSoft), contentAlignment = Alignment.Center) { Text("${i + 1}", style = Type.bodyMedium, color = p.accent) }
            Spacer(Modifier.width(14.dp))
            Text(t, style = Type.body, color = p.ink, modifier = Modifier.weight(1f))
        }
    }
    Gap(8.dp)
    Text(WhenToWrite.reminders.joinToString("\n"), style = Type.small.copy(fontFamily = Serif), color = p.inkSoft, textAlign = TextAlign.Center)
}

@Composable
private fun PrivatePage() {
    val p = LocalPalette.current
    Gap(24.dp)
    Text("Private by design", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(10.dp)
    Text("What you write here is yours alone.", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    Gap(24.dp)
    listOf(
        Triple(Icons.Outlined.WifiOff, "No internet", "Mind Diary can't go online at all."),
        Triple(Icons.Outlined.EnhancedEncryption, "Encrypted", "Your diary is locked on this phone."),
        Triple(Icons.Outlined.PersonOff, "No accounts or tracking", "No sign-up, no adverts, nothing watching."),
    ).forEach { (icon, t, b) ->
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, 50.dp, tint = p.accent, bg = p.accentSoft)
            Spacer(Modifier.width(16.dp))
            Column { Text(t, style = Type.bodyMedium, color = p.ink); Text(b, style = Type.small, color = p.inkSoft) }
        }
    }
    Gap(4.dp)
    Text("You can add a PIN or fingerprint lock in Settings.", style = Type.small, color = p.inkFaint, textAlign = TextAlign.Center)
}

@Composable
private fun HonestPage(platform: Platform) {
    val p = LocalPalette.current
    Gap(24.dp)
    Text("An honest note", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(10.dp)
    Text(
        "Mind Diary is a self-help tool based on CBT. It can sit alongside therapy, but it isn't a replacement for treatment. " +
            "If you're struggling, help is always there:",
        style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center,
    )
    Gap(18.dp)
    HelpLines(platform)
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit) {
    val p = LocalPalette.current
    Gap(28.dp)
    Butterfly(120.dp, flutter = true)
    Gap(20.dp)
    Text("What should we call you?", style = Type.display, color = p.ink, textAlign = TextAlign.Center)
    Gap(10.dp)
    Text("Optional. It's only used to say hello, and it stays on this phone.", style = Type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    Gap(20.dp)
    Field(name, { onName(it.take(24)) }, "Your first name", single = true, tag = "name")
}
