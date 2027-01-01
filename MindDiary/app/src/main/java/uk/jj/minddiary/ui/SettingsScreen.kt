// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AppShortcut
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MotionPhotosOff
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.LauncherSwitcher
import uk.jj.minddiary.R
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.data.ThemeMode
import uk.jj.minddiary.logic.Pin

@Composable
fun SettingsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    var confirmClear by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(s.name) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack = { store.updateSettings { it.copy(name = name.trim()) }; nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp)) {
            SectionLabel("You")
            CalmCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Badge, null, tint = p.ink); Spacer(Modifier.width(14.dp))
                    Text("What should we call you?", style = Type.bodyMedium, color = p.ink)
                }
                Gap(10.dp)
                Field(name, { name = it.take(24); store.updateSettings { st -> st.copy(name = name.trim()) } }, "Optional", single = true, tag = "name")
            }

            SectionLabel("Appearance")
            CalmCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.DarkMode, null, tint = p.ink); Spacer(Modifier.width(14.dp))
                    Text("Theme", style = Type.bodyMedium, color = p.ink)
                }
                Gap(12.dp)
                Segmented(listOf("System", "Light", "Dark"), s.theme.ordinal) { i -> store.updateSettings { it.copy(theme = ThemeMode.entries[i]) } }
                Gap(20.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Palette, null, tint = p.ink); Spacer(Modifier.width(14.dp))
                    Text("Accent colour", style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                    Text(Accents[s.accent.coerceIn(0, Accents.lastIndex)].name, style = Type.small, color = p.inkSoft)
                }
                Gap(12.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Accents.forEachIndexed { i, a ->
                        val c = if (p.dark) a.dark else a.light
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(c).border(3.dp, if (i == s.accent) p.ink else Color.Transparent, CircleShape)
                                .selectable(i == s.accent, role = Role.RadioButton) { store.updateSettings { it.copy(accent = i) } }
                                .semantics { contentDescription = a.name },
                            contentAlignment = Alignment.Center,
                        ) { if (i == s.accent) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
            Gap(12.dp)
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                SwitchRow(Icons.Outlined.MotionPhotosOff, "Reduce motion", "Keeps animations to a minimum", s.reduceMotion) { v -> store.updateSettings { it.copy(reduceMotion = v) } }
                Divider()
                ListRow(Icons.Outlined.AppShortcut, "App name and icon", "${LauncherSwitcher.iconNames[s.launcherIcon] ?: "Sea"} icon, named ${LauncherSwitcher.label(s.launcherName)} on your home screen") { nav.go(Route.AppIcon) }
            }

            SectionLabel("Reminders and questions")
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                val r = s.reminders
                val on = listOfNotNull("Daily".takeIf { r.daily }, "Check-ins".takeIf { r.checks }, "Weekly questions".takeIf { r.measures && s.measuresOn })
                ListRow(Icons.Outlined.NotificationsNone, "Reminders", if (on.isEmpty()) "Off" else on.joinToString(" · ")) { nav.go(Route.Reminders) }
                Divider()
                ListRow(Icons.Outlined.Assignment, "Weekly questions", if (s.measuresOn) "On · PHQ-9 and GAD-7" else "Off") { nav.go(Route.Measures) }
            }

            SectionLabel("Privacy")
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                SwitchRow(Icons.Outlined.Lock, "App lock", if (s.lockEnabled) (if (s.lockBiometric) "On · PIN or fingerprint" else "On · PIN") else "Off", s.lockEnabled) { v -> if (v) nav.go(Route.LockSetup) else store.updateSettings { it.copy(lockEnabled = false, lockBiometric = false, pinHash = "", pinSalt = "") } }
                Divider()
                SwitchRow(Icons.Outlined.VisibilityOff, "Screen privacy", "Hides the app in recent apps and blocks screenshots", s.screenPrivacy) { v -> store.updateSettings { it.copy(screenPrivacy = v) } }
                Divider()
                ListRow(Icons.Outlined.Shield, "How your diary is protected", "No internet, encrypted, no accounts") { nav.go(Route.Privacy) }
            }

            SectionLabel("Support")
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                ListRow(Icons.Outlined.Call, "Help lines", "Samaritans, NHS 111, Shout and ${uk.jj.minddiary.logic.Emergency.numberFor(platform.country)}") { nav.go(Route.Help) }
            }

            SectionLabel("Your data")
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                ListRow(Icons.Outlined.PictureAsPdf, "Report for my therapist", "A PDF made on this phone") { nav.go(Route.Report) }
                Divider()
                ListRow(Icons.Outlined.Backup, "Backup and restore", "A password-locked file you keep") { nav.go(Route.Backup) }
                Divider()
                Row(Modifier.fillMaxWidth().clickable { confirmClear = 1 }.testTag("clear").padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.DeleteOutline, null, tint = p.danger); Spacer(Modifier.width(18.dp))
                    Column {
                        Text("Delete everything", style = Type.bodyMedium, color = p.danger)
                        Text("Removes your entries, ratings, cards, wins and questionnaires from this phone. This can't be undone.", style = Type.small, color = p.inkSoft)
                    }
                }
            }

            SectionLabel("About")
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LauncherIconPreview(s.launcherIcon, 48.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(s.appTitle, style = Type.heading, color = p.ink)
                            Text("Version ${platform.versionName}", style = Type.small, color = p.inkFaint)
                        }
                    }
                    Gap(10.dp)
                    Text(
                        "A private thought diary built on cognitive behavioural therapy (CBT), the approach the NHS recommends for depression and anxiety. " +
                            "It isn't a medical device, a diagnosis or a replacement for professional care.",
                        style = Type.small, color = p.inkSoft,
                    )
                    Gap(8.dp)
                    Text("Developed by Jonathan Jackson", style = Type.small, color = p.inkSoft)
                    Text("Mind Diary by Jonathan Jackson – torusapps.com. Free software under GPL-3.0.", style = Type.small, color = p.inkSoft)
                }
                Divider()
                ListRow(Icons.Outlined.Info, "Website", "torusapps.com/minddiary") { platform.openUrl("https://torusapps.com/minddiary/") }
                Divider()
                ListRow(Icons.Outlined.Info, "Check for updates", "Opens Mind Diary's page, which shows the newest version") { platform.openUrl("https://torusapps.com/minddiary/") }
                Divider()
                ListRow(Icons.Outlined.Info, "More apps", "torusapps.com") { platform.openUrl("https://torusapps.com/") }
                Divider()
                ListRow(Icons.Outlined.Lock, "Privacy policy", "torusapps.com/privacy") { platform.openUrl("https://torusapps.com/privacy/") }
                Divider()
                ListRow(Icons.Outlined.Info, "Email", "hello@torusapps.com") { platform.openUrl("mailto:hello@torusapps.com") }
                Divider()
                ListRow(Icons.Outlined.Code, "Open source (GPL-3.0)", "View source and licence") { platform.openUrl("https://github.com/CustomGPTer/minddiary") }
                Divider()
                ListRow(Icons.Outlined.Description, "Licences", null) { nav.go(Route.Licences) }
            }
            Gap(28.dp)
        }
    }

    if (confirmClear > 0 && !LocalLocked.current) AlertDialog(
        onDismissRequest = { confirmClear = 0 },
        containerColor = p.surface,
        title = { Text(if (confirmClear == 1) "Delete everything?" else "Are you sure?", style = Type.heading, color = p.ink) },
        text = { Text(if (confirmClear == 1) "Every entry, rating, coping card, win and questionnaire will be deleted from this phone. Your settings stay." else "This really can't be undone.", style = Type.body, color = p.inkSoft) },
        confirmButton = { TextButtonCalm(if (confirmClear == 1) "Continue" else "Delete everything", color = p.danger) {
            if (confirmClear == 1) confirmClear = 2 else { store.clearAll(); platform.clearShared(); confirmClear = 0; nav.home() }
        } },
        dismissButton = { TextButtonCalm("Keep my diary") { confirmClear = 0 } },
    )
}

private val iconColours = mapOf(
    "teal" to listOf(Color(0xFF68AFA5), Color(0xFF92C4B0)),
    "lavender" to listOf(Color(0xFFB9A9DC), Color(0xFFDCD2F0)),
    "peach" to listOf(Color(0xFFF2B7A0), Color(0xFFF8DCC8)),
    "sage" to listOf(Color(0xFF9DBB9F), Color(0xFFC9DCC5)),
    "cream" to listOf(Color(0xFFEFE6DA), Color(0xFFFBF6EF)),
    "night" to listOf(Color(0xFF2A2438), Color(0xFF4A3F5E)),
)

@Composable
fun LauncherIconPreview(icon: String, size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(Brush.linearGradient(iconColours[icon] ?: iconColours.getValue("teal"))),
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.butterfly), null, Modifier.size(size * 0.8f)) }
}

@Composable
fun AppIconScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    var icon by rememberDraft("icon") { mutableStateOf(s.launcherIcon) }
    var name by rememberDraft("name") { mutableStateOf(s.launcherName) }
    var title by rememberDraft("title") { mutableStateOf(s.appTitle) }
    var confirm by remember { mutableStateOf(false) }
    val changed = icon != s.launcherIcon || name != s.launcherName
    Column(Modifier.fillMaxSize()) {
        TopBar("Name and icon", onBack = leaving(changed || title.trim().ifBlank { "Mind Diary" } != s.appTitle) { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Gap(8.dp)
                LauncherIconPreview(icon, 96.dp)
                Gap(8.dp)
                Text(LauncherSwitcher.label(name), style = Type.bodyMedium, color = p.ink)
                Text("How it will look on your home screen", style = Type.small, color = p.inkFaint)
            }
            SectionLabel("Icon")
            for (row in LauncherSwitcher.icons.chunked(3)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { i ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(18.dp)).selectable(icon == i, role = Role.RadioButton) { icon = i }.padding(6.dp)) {
                            Box(Modifier.border(3.dp, if (i == icon) p.ink else Color.Transparent, RoundedCornerShape(24.dp)).padding(4.dp)) { LauncherIconPreview(i, 64.dp) }
                            Text(LauncherSwitcher.iconNames[i] ?: i, style = Type.small, color = if (i == icon) p.ink else p.inkSoft)
                        }
                    }
                }
                Gap(6.dp)
            }
            SectionLabel("Home-screen name")
            Text("A neutral name such as Journal or Notes keeps things private if someone glances at your phone.", style = Type.small, color = p.inkSoft)
            Gap(12.dp)
            ChipFlow { LauncherSwitcher.names.forEach { (k, v) -> SelectChip(v, k == name) { name = k } } }
            SectionLabel("Name inside the app")
            Field(title, { title = it.take(20) }, "Mind Diary", single = true)
            Text("Shown on the opening screen and the lock screen.", style = Type.small, color = p.inkFaint, modifier = Modifier.padding(top = 6.dp))
            Gap(24.dp)
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            PrimaryButton("Save", Modifier.fillMaxWidth()) {
                store.updateSettings { it.copy(appTitle = title.trim().ifBlank { "Mind Diary" }) }
                if (changed) confirm = true else nav.back()
            }
        }
    }
    if (confirm && !LocalLocked.current) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = p.surface,
        title = { Text("Change your home-screen icon?", style = Type.heading, color = p.ink) },
        text = { Text("Your phone will swap the icon now. It may disappear from your home screen for a moment; you'll find it in your app list, and you may need to drag it back.", style = Type.body, color = p.inkSoft) },
        confirmButton = { TextButtonCalm("Change it", color = p.ink) {
            store.updateSettings { it.copy(launcherIcon = icon, launcherName = name) }
            store.flush()
            platform.applyLauncher(icon, name)
            confirm = false
            nav.back()
        } },
        dismissButton = { TextButtonCalm("Cancel") { confirm = false } },
    )
}

@Composable
fun LockSetupScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var bio by remember { mutableStateOf(false) }
    val canBio = remember { platform.canUseBiometric() }
    Column(Modifier.fillMaxSize()) {
        TopBar("App lock", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Gap(10.dp)
            Text(if (first == null) "Choose a 4 to 6 digit PIN" else "Enter it again to confirm", style = Type.heading, color = p.ink, textAlign = TextAlign.Center)
            Gap(6.dp)
            Text(error ?: "You'll need it to open the app. If you forget it, the only way back in is to clear the app's data.", style = Type.small, color = if (error != null) p.danger else p.inkSoft, textAlign = TextAlign.Center)
            Gap(22.dp)
            PinDots(entry.length, maxOf(4, entry.length))
            Gap(22.dp)
            PinPad(onDigit = { if (entry.length < 6) { entry += it; error = null } }, onBack = { entry = entry.dropLast(1) })
            if (canBio && first != null) {
                Gap(8.dp)
                Row(Modifier.clip(CircleShape).toggleable(bio, role = Role.Switch) { bio = it }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Fingerprint, null, tint = p.ink); Spacer(Modifier.width(10.dp))
                    Text("Also unlock with fingerprint or face", style = Type.smallMedium, color = p.ink, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(10.dp))
                    CalmSwitch(bio, null)
                }
            }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
            PrimaryButton(if (first == null) "Next" else "Turn on lock", Modifier.fillMaxWidth(), enabled = entry.length >= 4) {
                if (first == null) { first = entry; entry = "" }
                else if (first == entry) {
                    val salt = Pin.newSalt()
                    store.updateSettings { it.copy(lockEnabled = true, lockBiometric = bio, pinSalt = salt, pinHash = Pin.hash(entry, salt), pinLength = entry.length) }
                    nav.back()
                } else { error = "Those didn't match. Let's start again."; first = null; entry = "" }
            }
        }
    }
}
