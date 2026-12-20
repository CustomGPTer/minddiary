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
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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

open class Nav {
    val stack = mutableStateListOf<Route>(Route.Tabs)
    var tab by mutableIntStateOf(0)
    /** The support card, shown straight away when crisis words are written. */
    var support by mutableStateOf(false)
    val top get() = stack.last()
    open fun go(r: Route) { stack.add(r) }
    open fun replace(r: Route) { stack.removeAt(stack.lastIndex); stack.add(r) }
    open fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else if (tab != 0) { tab = 0; true } else false
    /** Goes back only if this screen is still the one showing. A screen that is fading out after its own data went away must not go back twice. */
    fun backFrom(r: Route) { if (top == r) back() }
    open fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex); tab = 0 }
}

class LockGate { var locked by mutableStateOf(false) }

@Composable
fun MindDiaryRoot(
    store: Store,
    platform: Platform,
    gate: LockGate = remember { LockGate() },
    nav: Nav = remember { Nav() },
    showSplash: Boolean = true,
) {
    val settings by store.settings.collectAsState()
    var splash by rememberSaveable { mutableStateOf(showSplash) }
    MDTheme(settings.theme, settings.accent, settings.reduceMotion) {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.bg)) {
            when {
                splash -> OpeningScreen(settings.appTitle) { splash = false }
                !settings.onboarded -> Onboarding(store, platform)
                gate.locked && settings.lockEnabled -> LockScreen(settings, platform) { gate.locked = false }
                else -> {
                    BackHandler(enabled = !nav.support && (nav.stack.size > 1 || nav.tab != 0)) { nav.back() }
                    AnimatedContent(
                        targetState = nav.top,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 18 }) togetherWith fadeOut(tween(160))
                        },
                        label = "route",
                    ) { route -> RouteContent(route, store, platform, nav) }
                }
            }
            AnimatedVisibility(nav.support, enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 10 }, exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 10 }) {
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
        Modifier.weight(1f).testTag("tab_$label").clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clip(CircleShape).background(if (selected) p.accentSoft else p.surface).padding(horizontal = 18.dp, vertical = 4.dp)) {
            Icon(if (selected) selectedIcon else icon, label, tint = if (selected) p.accent else p.inkSoft, modifier = Modifier.size(24.dp))
        }
        Text(label, style = Type.small.copy(fontSize = Type.small.fontSize * 0.9f), color = if (selected) p.ink else p.inkSoft)
    }
}
