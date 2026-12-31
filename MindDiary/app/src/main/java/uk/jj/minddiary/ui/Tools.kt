// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Traps
import uk.jj.minddiary.logic.WhenToWrite

@Composable
fun ToolsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp)) {
        Gap(14.dp)
        Text("Tools", style = Type.display, color = p.ink)
        Text("The ideas behind your diary, and help when you need it.", style = Type.small, color = p.inkSoft)
        SectionLabel("Keep going")
        ToolCard(Icons.Outlined.Style, "Coping cards", "Your fairer thoughts, ready for hard moments", familyColor("disgusted", p.dark), "tool_cards") { nav.go(Route.Cards) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.EmojiEvents, "Wins and evidence", "Everything you've got through", familyColor("surprised", p.dark), "tool_wins") { nav.go(Route.Wins) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.DirectionsWalk, "Helpful actions", "Small things that lift your mood", familyColor("happy", p.dark), "tool_actions") { nav.go(Route.Actions) }
        SectionLabel("Learn")
        val st by store.settings.collectAsState()
        val readN = st.lessonsRead.count { id -> uk.jj.minddiary.logic.Lessons.all.any { it.id == id } }
        ToolCard(Icons.Outlined.MenuBook, "Lessons", "Ten short lessons on the ideas behind CBT · $readN of ${uk.jj.minddiary.logic.Lessons.all.size} read", familyColor("fearful", p.dark), "tool_lesson") { nav.go(Route.Learn) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.Extension, "Thinking traps", "Twelve shortcuts our minds take when we're upset", familyColor("angry", p.dark), "tool_traps") { nav.go(Route.Traps) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.NotificationsActive, "When to write", "The moments a diary entry helps most", familyColor("surprised", p.dark), "tool_when") { nav.go(Route.WhenToWrite) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.Assignment, "Weekly questions", if (st.measuresOn) "PHQ-9 and GAD-7 · on" else "Optional PHQ-9 and GAD-7 · off", familyColor("drained", p.dark), "tool_measures") { nav.go(Route.Measures) }
        SectionLabel("Therapy")
        ToolCard(Icons.Outlined.PictureAsPdf, "Report for my therapist", "A PDF of your diary, with only what you choose", familyColor("fearful", p.dark), "tool_report") { nav.go(Route.Report) }
        SectionLabel("Support")
        ToolCard(Icons.Outlined.Call, "Help lines", "Samaritans, NHS 111, Shout and ${uk.jj.minddiary.logic.Emergency.numberFor(platform.country)}", familyColor("sad", p.dark), "tool_help") { nav.go(Route.Help) }
        Gap(10.dp)
        ToolCard(Icons.Outlined.Lock, "Your privacy", "What stays on this phone, and how it's protected", familyColor("drained", p.dark), "tool_privacy") { nav.go(Route.Privacy) }
        Gap(28.dp)
    }
}

@Composable
private fun ToolCard(icon: ImageVector, title: String, sub: String, tint: androidx.compose.ui.graphics.Color, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    CalmCard(Modifier.fillMaxWidth().testTag(tag), onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, 50.dp, tint = tint, bg = tint.copy(alpha = 0.15f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.bodyMedium, color = p.ink)
                Text(sub, style = Type.small, color = p.inkSoft)
            }
        }
    }
}

@Composable
fun HelpScreen(platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Help lines", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("If things feel too much, you don't have to wait until they get worse. These services are free and confidential.", style = Type.body, color = p.inkSoft)
            Gap(16.dp)
            HelpLines(platform)
            Gap(8.dp)
            Text("Mind Diary is a self-help tool. It isn't a replacement for treatment. If you're worried about your mental health, your GP or NHS Talking Therapies can help.", style = Type.small, color = p.inkFaint)
            Gap(24.dp)
        }
    }
}

@Composable
fun TrapsScreen(nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Thinking traps", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("Everyone's mind takes these shortcuts, especially when we're low, anxious or tired. Noticing one doesn't mean you're doing anything wrong: it means you can step back from it.", style = Type.body, color = p.inkSoft)
            Gap(16.dp)
            Traps.all.forEach { t ->
                var open by remember { mutableStateOf(false) }
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).animateContentSize(), onClick = { open = !open }, padding = PaddingValues(18.dp)) {
                    Text(t.name, style = Type.heading, color = p.ink)
                    Gap(4.dp)
                    Text(t.what, style = Type.body, color = p.inkSoft)
                    if (open) {
                        Gap(10.dp)
                        Text("FOR EXAMPLE", style = Type.label, color = p.inkSoft)
                        Text(t.example, style = Type.body.copy(fontFamily = Serif), color = p.ink)
                        Gap(10.dp)
                        Text("ASK YOURSELF", style = Type.label, color = p.inkSoft)
                        Text(t.ask, style = Type.bodyMedium, color = p.accent)
                    }
                }
            }
            Gap(24.dp)
        }
    }
}

/** A short lesson, written fresh for Mind Diary, with a tap-to-reveal example. */
@Composable
fun LessonScreen(nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        TopBar("How thoughts shape feelings", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Butterfly(120.dp, flutter = true) }
            Gap(16.dp)
            LessonPara("It isn't only what happens",
                "It's natural to say that things make us feel a certain way: \"The traffic made me furious\", \"That email made me panic\". " +
                    "But there's a quick step in between that's easy to miss: what we tell ourselves about what happened.")
            LessonPara("One moment, three feelings",
                "You send a friend a message. It shows as read, but hours later there's no reply. Tap each thought to see the feeling it brings.")
            listOf(
                Triple("\"They're ignoring me. I must have upset them.\"", "Hurt and anxious", familyColor("sad", p.dark)),
                Triple("\"That's so rude. They always do this.\"", "Irritated", familyColor("angry", p.dark)),
                Triple("\"They're probably busy at work.\"", "Calm, and a bit curious", familyColor("happy", p.dark)),
            ).forEach { (thought, feeling, c) ->
                var shown by remember { mutableStateOf(false) }
                CalmCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = { shown = true }, padding = PaddingValues(16.dp)) {
                    Text(thought, style = Type.body.copy(fontFamily = Serif), color = p.ink)
                    AnimatedVisibility(shown, enter = fadeIn() + expandVertically()) {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Dot(c, 10.dp); Spacer(Modifier.width(8.dp))
                            Text(feeling, style = Type.bodyMedium, color = c)
                        }
                    }
                    if (!shown) Text("Tap to see the feeling", style = Type.small, color = p.inkFaint, modifier = Modifier.padding(top = 6.dp))
                }
            }
            LessonPara("Same message, different thoughts",
                "Nothing about the message changed. The feelings changed because the thoughts did. That's the thinking-feeling connection, and it's the idea cognitive behavioural therapy (CBT) is built on.")
            LessonPara("Automatic thoughts",
                "Most thoughts arrive on their own, quickly and out of habit, a bit like driving a familiar route without noticing the turns. " +
                    "Some are neutral (\"I need milk\"), some are kind (\"I handled that well\"), and some are harsh (\"I always mess things up\"). The harsh ones are the ones that hurt, and the ones worth catching.")
            LessonPara("Thoughts aren't feelings",
                "We often say \"I feel that nobody wants me there\". That's a thought. The feeling underneath might be hurt, lonely or anxious. " +
                    "Feelings are usually one word. Keeping the two apart is the first step to working with them.")
            LessonPara("What Mind Diary helps you do",
                "Catch the thought (Quick thought). See the whole picture: situation, thought, feeling (Thought record). " +
                    "Then test the thought against the facts, and check whether what you feared really happens (Deep dive).")
            BannerLine()
            Gap(24.dp)
        }
    }
}

@Composable
private fun LessonPara(title: String, body: String) {
    val p = LocalPalette.current
    Text(title, style = Type.heading, color = p.ink)
    Gap(6.dp)
    Text(body, style = Type.body, color = p.inkSoft)
    Gap(18.dp)
}

@Composable
fun WhenToWriteScreen(nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        TopBar("When to write", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding()) {
            Text("Ask yourself \"What is going through my mind?\" when:", style = Type.heading, color = p.ink)
            Gap(14.dp)
            WhenToWrite.triggers.forEachIndexed { i, t ->
                Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(p.accentSoft), contentAlignment = Alignment.Center) { Text("${i + 1}", style = Type.bodyMedium, color = p.accent) }
                    Spacer(Modifier.width(14.dp))
                    Text(t, style = Type.body, color = p.ink, modifier = Modifier.weight(1f))
                }
            }
            Gap(4.dp)
            WhenToWrite.reminders.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(p.inset).padding(16.dp)) {
                    Text(r, style = Type.body.copy(fontFamily = Serif), color = p.ink)
                }
            }
            SectionLabel("What to record")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("1.  Thoughts only", style = Type.bodyMedium, color = p.ink)
                Text("A Quick thought: catch it in a few words.", style = Type.small, color = p.inkSoft)
                Gap(10.dp)
                Text("2.  Situation, thought, feeling", style = Type.bodyMedium, color = p.ink)
                Text("A Thought record: what happened, what went through your mind, and how you felt.", style = Type.small, color = p.inkSoft)
            }
            Gap(16.dp)
            BannerLine()
            Gap(24.dp)
        }
    }
}

@Composable
fun PrivacyScreen(nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Your privacy", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding()) {
            Text("Mind Diary is private by design. Your thoughts are yours.", style = Type.heading, color = p.ink)
            Gap(16.dp)
            PrivacyRow(Icons.Outlined.WifiOff, "No internet at all", "The app has no permission to go online, so nothing you write can be sent anywhere by it.")
            PrivacyRow(Icons.Outlined.EnhancedEncryption, "Encrypted on this phone", "Your diary is stored in one encrypted file, locked with a key that never leaves your phone's secure keystore.")
            PrivacyRow(Icons.Outlined.PersonOff, "No accounts, adverts or tracking", "There's nothing to sign up to and nothing watching how you use the app.")
            PrivacyRow(Icons.Outlined.VisibilityOff, "Screen privacy", "On by default: the app is hidden in your recent apps and screenshots are blocked. You can change this in Settings.")
            PrivacyRow(Icons.Outlined.Lock, "Optional app lock", "Add a PIN, with fingerprint or face if your phone supports it, in Settings.")
            Gap(8.dp)
            Text("Nothing leaves your phone unless you choose to: a report you share, or a backup file you save. Backups are locked with your own password.", style = Type.small, color = p.inkSoft)
            Gap(24.dp)
        }
    }
}

@Composable
private fun PrivacyRow(icon: ImageVector, title: String, body: String) {
    val p = LocalPalette.current
    Row(Modifier.padding(bottom = 18.dp), verticalAlignment = Alignment.Top) {
        IconBubble(icon, 44.dp, tint = p.accent, bg = p.accentSoft)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyMedium, color = p.ink)
            Text(body, style = Type.small, color = p.inkSoft)
        }
    }
}

@Composable
fun LicencesScreen(nav: Nav) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val text = remember {
        listOf("newsreader-OFL.txt" to "Newsreader typeface", "dmsans-OFL.txt" to "DM Sans typeface").joinToString("\n\n") { (f, t) ->
            "$t\n\n" + runCatching { ctx.assets.open("licences/$f").bufferedReader().readText() }.getOrDefault("")
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Licences", onBack = { nav.back() })
        Text(
            "Mind Diary uses Android Jetpack libraries and Kotlin under the Apache License 2.0, and these typefaces under the SIL Open Font Licence.\n\n$text",
            style = Type.small, color = p.inkSoft,
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(),
        )
    }
}

