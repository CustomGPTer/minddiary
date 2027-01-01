// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Store

/** Things that need the phone itself; swapped out in tests. */
interface Platform {
    fun dial(number: String)
    fun text(number: String, body: String)
    fun openUrl(url: String)
    fun applyLauncher(icon: String, name: String)
    fun canUseBiometric(): Boolean
    fun askBiometric(onSuccess: () -> Unit)
    fun toast(text: String)
    fun now(): Long = System.currentTimeMillis()
    fun share(name: String, mime: String, bytes: ByteArray, subject: String) {}
    fun requestNotifications(onResult: (Boolean) -> Unit) { onResult(true) }
    /** Asks where to save a file, then writes it. */
    fun saveDocument(name: String, mime: String, make: () -> ByteArray, onDone: (Boolean) -> Unit) { onDone(false) }
    /** Lets the person pick a file and returns its bytes. */
    fun openDocument(onBytes: (ByteArray?) -> Unit) { onBytes(null) }
    fun scheduleReminders() {}
    /** False when Android is holding this reminder back, whatever the switch in the app says. */
    fun reminderAllowed(kind: uk.jj.minddiary.logic.ReminderRules.Kind): Boolean = true
    /** The country the phone is in, for the emergency number. Empty when it can't be told. */
    val country: String get() = "GB"
    /** Removes reports kept for apps they were shared with. */
    fun clearShared() {}
    val versionName: String
}

sealed interface Route {
    data object Tabs : Route
    /** Writing an entry. With editId the entry is reopened; deepen carries on into the Deep Dive. */
    data class Write(val kind: Kind, val editId: Long? = null, val deepen: Boolean = false, val preset: Int? = null) : Route
    data class Saved(val id: Long) : Route
    data class Detail(val id: Long) : Route
    data class Check(val id: Long) : Route
    data object Settings : Route
    data object AppIcon : Route
    data object LockSetup : Route
    data object Help : Route
    data object Traps : Route
    data object Lesson : Route
    data object WhenToWrite : Route
    data object Licences : Route
    data object Privacy : Route
    data object Cards : Route
    data object Wins : Route
    data object Actions : Route
    data object Learn : Route
    data class LessonRead(val id: String) : Route
    data object Measures : Route
    data class Questions(val start: Int = 0) : Route
    data object Reminders : Route
    data object Report : Route
    data object Backup : Route
}

/** Pages that can be opened again after Android closed the app, as words. */
private fun Route.words(): org.json.JSONArray? {
    fun a(vararg v: Any?) = org.json.JSONArray().apply { v.forEach { put(it ?: org.json.JSONObject.NULL) } }
    return when (this) {
        Route.Tabs -> a("tabs"); is Route.Write -> a("write", kind.name, editId, deepen, preset); is Route.Detail -> a("detail", id); is Route.Check -> a("check", id)
        Route.Settings -> a("settings"); Route.AppIcon -> a("icon"); Route.Cards -> a("cards"); Route.Wins -> a("wins"); Route.Measures -> a("measures"); Route.Report -> a("report"); is Route.Questions -> a("questions", start)
        else -> null
    }
}

private fun routeOf(w: org.json.JSONArray): Route? = runCatching {
    fun long(i: Int) = if (w.isNull(i)) null else w.getLong(i)
    fun int(i: Int) = if (w.isNull(i)) null else w.getInt(i)
    when (w.getString(0)) {
        "tabs" -> Route.Tabs; "write" -> Route.Write(Kind.valueOf(w.getString(1)), long(2), w.getBoolean(3), int(4)); "detail" -> Route.Detail(long(1)!!); "check" -> Route.Check(long(1)!!)
        "settings" -> Route.Settings; "icon" -> Route.AppIcon; "cards" -> Route.Cards; "wins" -> Route.Wins; "measures" -> Route.Measures; "report" -> Route.Report; "questions" -> Route.Questions(int(1)!!)
        else -> null
    }
}.getOrNull()

val LocalDraft = androidx.compose.runtime.staticCompositionLocalOf<Kept?> { null }

/** Like remember, for something typed or chosen: it's still there after another page, the app lock or a change of text size. */
@Composable
internal fun <T : Any> rememberDraft(field: String, initial: () -> T): T {
    val draft = LocalDraft.current
    return remember(draft, field) { draft?.get(field, initial) ?: initial() }
}

open class Nav {
    private val drafts = mutableMapOf<Route, Kept>()
    fun draft(route: Route): Kept? = if (route in stack) drafts.getOrPut(route) { Kept() } else null
    private fun discard(route: Route) { drafts.remove(route)?.clear() }

    /** True while any open page holds something that hasn't been saved. */
    val unsaved: Boolean get() = stack.any { drafts[it]?.unsaved == true }

    /** The open pages and what's half-finished on them, or null when there's nothing to lose. */
    fun pack(): String? {
        if (!unsaved) return null
        val a = org.json.JSONArray()
        stack.forEach { r -> r.words()?.let { w -> a.put(org.json.JSONObject().put("at", w).put("kept", drafts[r]?.pack()).put("unsaved", drafts[r]?.unsaved == true)) } }
        return org.json.JSONObject().put("version", uk.jj.minddiary.BuildConfig.VERSION_CODE).put("tab", tab).put("screens", a).toString()
    }

    /** Opens again what [pack] put away. What an older version wrote is let go. */
    fun unpack(text: String) {
        val o = runCatching { org.json.JSONObject(text) }.getOrNull() ?: return
        if (o.optInt("version") != uk.jj.minddiary.BuildConfig.VERSION_CODE) return
        val a = o.optJSONArray("screens") ?: return
        val back = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { x -> x.optJSONArray("at")?.let(::routeOf)?.let { it to Kept(x.optJSONObject("kept"), x.optBoolean("unsaved")) } } }
        if (back.none { it.second.unsaved }) return
        drafts.clear(); stack.clear(); stack.add(Route.Tabs); tab = o.optInt("tab").coerceIn(0, 3)
        back.forEach { (r, k) -> if (r != Route.Tabs && r !in stack) { stack.add(r); drafts[r] = k } }
    }

    val stack = mutableStateListOf<Route>(Route.Tabs)
    var tab by mutableIntStateOf(0)
    /** The Diary tab's search, filter and place in the list, kept while an entry is open and on return. */
    var diaryFilter by mutableIntStateOf(0)
    var diarySearching by mutableStateOf(false)
    var diaryQuery by mutableStateOf("")
    val diaryList = androidx.compose.foundation.lazy.LazyListState()
    /** The support card, shown straight away when crisis words are written. */
    var support by mutableStateOf(false)
    val top get() = stack.last()
    /** Brings up the support card if what's been written sounds like a crisis, whichever page it was on. */
    fun listen(vararg words: String) { if (uk.jj.minddiary.logic.CrisisPhrases.matches(words.joinToString("\n"))) support = true }
    /** A backup picked just as Android closed the app, waiting for the page that restores it. */
    var restoring by mutableStateOf<ByteArray?>(null)
    open fun go(r: Route) { Taps.moved(); stack.add(r) }
    open fun replace(r: Route) { Taps.moved(); discard(top); stack.removeAt(stack.lastIndex); stack.add(r) }
    open fun back(): Boolean = if (stack.size > 1) { Taps.moved(); discard(top); stack.removeAt(stack.lastIndex); true } else if (tab != 0) { tab = 0; true } else false
    /** Goes back only if this screen is still the one showing. A screen that is fading out after its own data went away must not go back twice. */
    fun backFrom(r: Route) { if (top == r) back() }
    open fun home() { if (stack.size > 1) Taps.moved(); drafts.clear(); while (stack.size > 1) stack.removeAt(stack.lastIndex); tab = 0 }
}

class LockGate { var locked by mutableStateOf(false) }

/** True while the app lock covers the diary. Dialogs check it so nothing pops up over the lock screen. */
val LocalLocked = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun MindDiaryRoot(
    store: Store,
    platform: Platform,
    gate: LockGate = remember { LockGate() },
    nav: Nav = remember { Nav() },
    showSplash: Boolean = true,
) {
    val settings by store.settings.collectAsState()
    val openFailed by store.openFailed.collectAsState()
    var splash by rememberSaveable { mutableStateOf(showSplash) }
    MDTheme(settings.theme, settings.accent, settings.reduceMotion) {
        val p = LocalPalette.current
        val locked = gate.locked && settings.lockEnabled
        // The diary is only built once it has been unlocked. After that the lock covers it rather than
        // replacing it, so a half-written entry, questionnaire or report choice is still there afterwards.
        var opened by remember { mutableStateOf(false) }
        if (!locked && !splash && settings.onboarded) opened = true
        // The clock and battery at the top, and the phone's own buttons, suit the app's theme rather than the phone's.
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            (view.context as? android.app.Activity)?.window?.let { w -> androidx.core.view.WindowCompat.getInsetsController(w, view).apply { isAppearanceLightStatusBars = !p.dark; isAppearanceLightNavigationBars = !p.dark } }
        }
        Box(Modifier.fillMaxSize().then(Taps.guard).background(p.bg)) {
            when {
                openFailed -> OpenFailedScreen(store)
                splash -> OpeningScreen(settings.appTitle) { splash = false }
                !settings.onboarded -> Onboarding(store, platform)
                else -> {
                    if (opened) {
                        Box(Modifier.fillMaxSize().then(if (locked) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier)) {
                            androidx.compose.runtime.CompositionLocalProvider(LocalLocked provides locked) {
                                BackHandler(enabled = !locked && !nav.support && (nav.stack.size > 1 || nav.tab != 0)) { nav.back() }
                                AnimatedContent(
                                    targetState = nav.top,
                                    transitionSpec = {
                                        if (settings.reduceMotion) fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                                        else (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 18 }) togetherWith fadeOut(tween(160))
                                    },
                                    label = "route",
                                ) { route ->
                                    val draft = remember(nav, route) { nav.draft(route) }
                                    androidx.compose.runtime.CompositionLocalProvider(LocalDraft provides draft) { RouteContent(route, store, platform, nav) }
                                }
                            }
                        }
                    }
                    if (locked) LockScreen(settings, platform) { gate.locked = false }
                }
            }
            // What the person wrote stays behind the lock: the support card never shows over it.
            AnimatedVisibility(nav.support && !locked, enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 10 }, exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 10 }) {
                BackHandler { nav.support = false }
                SupportSheet(platform) { nav.support = false }
            }
        }
    }
}

@Composable
private fun RouteContent(route: Route, store: Store, platform: Platform, nav: Nav) {
    when (route) {
        Route.Tabs -> TabsHost(store, platform, nav)
        is Route.Write -> WriteFlow(store, platform, nav, route.kind, route.editId, route.deepen, route.preset)
        is Route.Saved -> SavedScreen(store, platform, nav, route.id)
        is Route.Detail -> DetailScreen(store, platform, nav, route.id)
        is Route.Check -> CheckScreen(store, platform, nav, route.id)
        Route.Settings -> SettingsScreen(store, platform, nav)
        Route.AppIcon -> AppIconScreen(store, platform, nav)
        Route.LockSetup -> LockSetupScreen(store, platform, nav)
        Route.Help -> HelpScreen(platform, nav)
        Route.Traps -> TrapsScreen(nav)
        Route.Lesson -> LessonScreen(nav)
        Route.WhenToWrite -> WhenToWriteScreen(nav)
        Route.Licences -> LicencesScreen(nav)
        Route.Privacy -> PrivacyScreen(nav)
        Route.Cards -> CardsScreen(store, platform, nav)
        Route.Wins -> WinsScreen(store, platform, nav)
        Route.Actions -> ActionsScreen(store, platform, nav)
        Route.Learn -> LearnScreen(store, nav)
        is Route.LessonRead -> LessonReader(store, nav, route.id)
        Route.Measures -> MeasuresScreen(store, platform, nav)
        is Route.Questions -> QuestionsFlow(store, platform, nav)
        Route.Reminders -> RemindersScreen(store, platform, nav)
        Route.Report -> ReportScreen(store, platform, nav)
        Route.Backup -> BackupScreen(store, platform, nav)
    }
}

@Composable
private fun TabsHost(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            AnimatedContent(nav.tab, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "tab") { t ->
                when (t) {
                    0 -> TodayScreen(store, platform, nav)
                    1 -> DiaryScreen(store, platform, nav)
                    2 -> InsightsScreen(store, platform, nav)
                    else -> ToolsScreen(store, platform, nav)
                }
            }
        }
        // Docked to the bottom edge, full width.
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Row(
            Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding().height(72.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem("Today", Icons.Outlined.WbSunny, Icons.Filled.WbSunny, nav.tab == 0) { nav.tab = 0 }
            NavItem("Diary", Icons.Outlined.AutoStories, Icons.Filled.AutoStories, nav.tab == 1) { nav.tab = 1 }
            NavItem("Insights", Icons.Outlined.Insights, Icons.Filled.Insights, nav.tab == 2) { nav.tab = 2 }
            NavItem("Tools", Icons.Outlined.SelfImprovement, Icons.Filled.SelfImprovement, nav.tab == 3) { nav.tab = 3 }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(label: String, icon: ImageVector, selectedIcon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.weight(1f).testTag("tab_$label")
            .selectable(selected, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clip(CircleShape).background(if (selected) p.accentSoft else p.surface).padding(horizontal = 18.dp, vertical = 4.dp)) {
            Icon(if (selected) selectedIcon else icon, null, tint = if (selected) p.accent else p.inkSoft, modifier = Modifier.size(24.dp))
        }
        val size = Type.small.fontSize * 0.9f
        Text(label, style = Type.small.copy(fontSize = size), color = if (selected) p.ink else p.inkSoft, maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = size * 0.5f, maxFontSize = size, stepSize = size * 0.02f))
    }
}


/**
 * Shown when the diary is on the phone but could not be read just now. It is never treated as a new diary:
 * nothing is written until it opens, or until the person chooses to start again (the old file is kept).
 */
@Composable
private fun OpenFailedScreen(store: Store) {
    val p = LocalPalette.current
    var tried by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text("Your diary couldn't be opened just now", style = Type.title, color = p.ink)
        Gap(12.dp)
        Text(
            "Your entries are still on this phone and nothing has been changed. This can happen for a moment after the phone " +
                "restarts or an update. Try again in a little while." + (if (tried > 0) "\n\nIt still couldn't be opened. If this keeps happening, restore a backup from Settings once it opens, or start again below." else ""),
            style = Type.body, color = p.inkSoft,
        )
        Gap(24.dp)
        PrimaryButton("Try again", Modifier.fillMaxWidth()) { if (!store.retryOpen()) tried++ }
        Gap(12.dp)
        SecondaryButton("Start a new diary", Modifier.fillMaxWidth()) { confirm = true }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Start a new diary?") },
        text = { Text("The diary that couldn't be opened stays on the phone as a separate file; it isn't deleted. The new diary starts empty.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { confirm = false; store.startAfresh() }) { Text("Start new") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}
