// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.json.JSONArray
import org.json.JSONObject
import uk.jj.minddiary.data.Outcome

/**
 * What's been started on one screen and not saved. It outlasts the screen being drawn, so a reminder, the app lock or another
 * page opened over it loses nothing, and it can be put into words in case Android closes the app.
 */
class Kept(private val before: JSONObject? = null, var unsaved: Boolean = false) {
    private val held = LinkedHashMap<String, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(field: String, initial: () -> T): T = held.getOrPut(field) {
        initial().also { fresh -> before?.optJSONObject(field)?.let { runCatching { Words.back(fresh, it) } } }
    } as? T ?: initial()

    fun clear() { held.clear(); unsaved = false }

    fun pack(): JSONObject = JSONObject().apply {
        before?.keys()?.forEach { put(it, before.get(it)) }
        held.forEach { (k, v) -> val w = Words.of(v); if (w != null) put(k, w) else remove(k) }
    }
}

/** Puts what a screen holds into words, and reads it back. Things that can't be (an opened backup, say) are left out. */
internal object Words {
    private class CannotSay : Exception()

    private fun word(kind: String, v: Any? = null) = JSONObject().put("k", kind).apply { if (v != null) put("v", v) }

    private fun say(v: Any?): JSONObject = when (v) {
        null -> word("none")
        is String -> word("text", v)
        is Boolean -> word("yes", v)
        is Int -> word("int", v)
        is Long -> word("long", v)
        is Float -> word("float", v.toDouble())
        is Outcome -> word("outcome", v.name)
        is Pair<*, *> -> word("pair", JSONArray().put(say(v.first)).put(say(v.second)))
        is List<*> -> word("list", JSONArray().apply { v.forEach { put(say(it)) } })
        else -> throw CannotSay()
    }

    private fun hear(o: JSONObject): Any? = when (o.getString("k")) {
        "none" -> null
        "text" -> o.getString("v")
        "yes" -> o.getBoolean("v")
        "int" -> o.getInt("v")
        "long" -> o.getLong("v")
        "float" -> o.getDouble("v").toFloat()
        "outcome" -> Outcome.valueOf(o.getString("v"))
        "pair" -> o.getJSONArray("v").let { hear(it.getJSONObject(0)) to hear(it.getJSONObject(1)) }
        "list" -> o.getJSONArray("v").let { a -> (0 until a.length()).map { hear(a.getJSONObject(it)) } }
        else -> throw CannotSay()
    }

    fun of(held: Any): JSONObject? = runCatching {
        when (held) {
            is MutableFloatState -> say(held.floatValue)
            is MutableIntState -> say(held.intValue)
            is MutableLongState -> say(held.longValue)
            is SnapshotStateList<*> -> say(held.toList())
            is MutableState<*> -> say(held.value)
            is Draft -> JSONObject().put("k", "entry").put("v", held.words())
            else -> null
        }
    }.getOrNull()

    @Suppress("UNCHECKED_CAST")
    fun back(held: Any, o: JSONObject) {
        if (held is Draft) { held.read(o.getJSONObject("v")); return }
        val v = hear(o)
        when (held) {
            is MutableFloatState -> held.floatValue = v as Float
            is MutableIntState -> held.intValue = v as Int
            is MutableLongState -> held.longValue = v as Long
            is SnapshotStateList<*> -> (held as SnapshotStateList<Any?>).let { it.clear(); it.addAll(v as List<Any?>) }
            is MutableState<*> -> (held as MutableState<Any?>).value = v
        }
    }
}

/** True once any of these is different from how it was when the screen was opened. */
@Composable
internal fun changed(vararg now: Any?): Boolean {
    val text = now.joinToString("\u0001") { if (it is List<*>) it.joinToString("\u0002") else it.toString() }
    val start = rememberDraft("start") { mutableStateOf(text) }
    return text != start.value
}

/**
 * Looks after leaving a screen that may hold something unsaved: closing it asks first, and the phone's own Back goes back
 * one step ([stepBack]) before it closes anything. Returns what the close button should do.
 */
@Composable
internal fun leaving(unsaved: Boolean, stepBack: (() -> Unit)? = null, leave: () -> Unit): () -> Unit {
    val kept = LocalDraft.current
    SideEffect { kept?.unsaved = unsaved }
    var ask by remember { mutableStateOf(false) }
    val close: () -> Unit = { if (unsaved) ask = true else leave() }
    BackHandler { if (stepBack != null) stepBack() else close() }
    if (ask && !LocalLocked.current) {
        val p = LocalPalette.current
        AlertDialog(
            onDismissRequest = { ask = false }, containerColor = p.surface,
            title = { Text("Leave without saving?", style = Type.heading, color = p.ink) },
            text = { Text("What you've added here won't be kept.", style = Type.body, color = p.inkSoft) },
            confirmButton = { TextButtonCalm("Leave", color = p.danger) { ask = false; kept?.unsaved = false; leave() } },
            dismissButton = { TextButtonCalm("Stay", color = p.ink) { ask = false } },
        )
    }
    return close
}

/** Nothing here is waiting to be saved, for the page that shows once it has been. */
@Composable
internal fun Settled() { val kept = LocalDraft.current; SideEffect { kept?.unsaved = false } }

/** Asked before something the person wrote is deleted for good. */
@Composable
internal fun DeleteDialog(title: String, body: String = "It can't be brought back.", yes: String = "Delete", onNo: () -> Unit, onYes: () -> Unit) {
    val p = LocalPalette.current
    if (LocalLocked.current) return
    AlertDialog(
        onDismissRequest = onNo, containerColor = p.surface,
        title = { Text(title, style = Type.heading, color = p.ink) },
        text = { Text(body, style = Type.body, color = p.inkSoft) },
        confirmButton = { TextButtonCalm(yes, color = p.danger) { onYes() } },
        dismissButton = { TextButtonCalm("Keep it", color = p.ink) { onNo() } },
    )
}

/** The time now, looked at again whenever the app comes back, so a page left open overnight never shows yesterday as today. */
@Composable
internal fun seenNow(platform: Platform): Long {
    var seen by remember { mutableStateOf(platform.now()) }
    androidx.lifecycle.compose.LifecycleResumeEffect(platform) { seen = platform.now(); onPauseOrDispose {} }
    return maxOf(seen, platform.now())
}
