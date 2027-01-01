// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.minddiary.R
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.BackupCrypto
import uk.jj.minddiary.logic.Dates
import uk.jj.minddiary.report.BitmapSink
import uk.jj.minddiary.report.Report
import uk.jj.minddiary.report.ReportData
import uk.jj.minddiary.report.ReportOptions
import java.time.LocalDate

@Composable
private fun reportFonts(): Triple<Typeface, Typeface, Typeface> {
    val ctx = LocalContext.current
    return remember {
        Triple(
            runCatching { ResourcesCompat.getFont(ctx, R.font.newsreader_medium) }.getOrNull() ?: Typeface.SERIF,
            runCatching { ResourcesCompat.getFont(ctx, R.font.dmsans_regular) }.getOrNull() ?: Typeface.SANS_SERIF,
            runCatching { ResourcesCompat.getFont(ctx, R.font.dmsans_semibold) }.getOrNull() ?: Typeface.DEFAULT_BOLD,
        )
    }
}

fun reportData(store: Store) = ReportData(store.entries.value, store.moods.value, store.measures.value, store.settings.value.appTitle)

/** A PDF summary for a therapist, made on the phone, with the person choosing exactly what goes in. */
@Composable
fun ReportScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val entries by store.entries.collectAsState()
    val s by store.settings.collectAsState()
    var period by rememberDraft("period") { mutableIntStateOf(1) }
    var name by rememberDraft("name") { mutableStateOf(s.name) }
    var questions by rememberDraft("questions") { mutableStateOf("") }
    var situations by rememberDraft("situations") { mutableStateOf(true) }
    var quick by rememberDraft("quick") { mutableStateOf(false) }
    var excluded by rememberDraft("excluded") { mutableStateOf(listOf<Long>()) }
    var choose by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pages by remember { mutableIntStateOf(0) }
    var shown by remember { mutableIntStateOf(1) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // What had been written when the report was last saved or shared, so leaving afterwards doesn't ask about it.
    var made by rememberDraft("made") { mutableStateOf("") }
    val (serif, sans, bold) = reportFonts()
    val butterfly = remember { runCatching { BitmapFactory.decodeResource(ctx.resources, R.drawable.butterfly) }.getOrNull() }
    val scope = rememberCoroutineScope()
    val days = listOf(14, 30, 90, null)[period]
    val now = platform.now()
    val opts = ReportOptions(days, name, questions, situations, quick, excluded.toSet())
    val start = days?.let { LocalDate.now().minusDays(it.toLong() - 1).atStartOfDay(Dates.zone()).toInstant().toEpochMilli() } ?: 0L
    val inRange = entries.filter { it.time >= start && (quick || it.kind != Kind.QUICK) }

    // One page is drawn at a time for the preview (any page can be looked at); the rest are only counted.
    LaunchedEffect(opts, shown) {
        delay(300)
        val (b, n) = withContext(Dispatchers.Default) {
            val sink = BitmapSink(0.9f, only = shown)
            val ok = runCatching { Report(serif, sans, bold, butterfly).render(sink, reportData(store), opts, now) }.isSuccess
            (if (ok) sink.pages.firstOrNull() else null) to (if (ok) sink.count else -1)
        }
        failed = n < 0
        pages = n.coerceAtLeast(0)
        if (!failed && shown > pages && pages > 0) shown = pages
        preview = b
    }
    // A name of its own for every report, so one shared earlier never turns into a later one.
    fun fileName() = "Diary-summary-" + LocalDate.now() + "-" + java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HHmmss")) + ".pdf"
    suspend fun makePdf(): ByteArray? = withContext(Dispatchers.Default) { runCatching { Report(serif, sans, bold, butterfly).pdf(reportData(store), opts, now) }.getOrNull() }

    Column(Modifier.fillMaxSize()) {
        TopBar("Report for my therapist", onBack = leaving(questions.isNotBlank() && questions.trim() != made) { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("A clear PDF made on this phone: your key numbers, fears and what really happened, feeling ratings, questionnaires and the entries you choose.", style = Type.body, color = p.inkSoft)
            Gap(16.dp)
            Segmented(listOf("2 weeks", "30 days", "90 days", "All"), period) { period = it }
            Gap(14.dp)
            Field(name, { name = it.take(40) }, "Name on the report (optional)", single = true, tag = "report_name")
            Gap(10.dp)
            Field(questions, { questions = it.take(800) }, "Things I'd like to talk about (optional)", minHeight = 90.dp, tag = "report_questions")
            Gap(12.dp)
            CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                SwitchRow(null, "Include situations", "Where you were and what was happening. Turn off to keep details private.", situations) { situations = it }
                Divider()
                SwitchRow(null, "Include quick thoughts", "Short entries with just a thought", quick) { quick = it }
                Divider()
                Row(Modifier.fillMaxWidth().clickable { choose = !choose }.padding(horizontal = 20.dp, vertical = 16.dp).testTag("choose_entries"), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Choose entries", style = Type.bodyMedium, color = p.ink)
                        Text("${inRange.count { it.id !in excluded }} of ${inRange.size} included", style = Type.small, color = p.inkSoft)
                    }
                    Icon(if (choose) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = p.inkSoft)
                }
                AnimatedVisibility(choose) {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        inRange.forEach { e ->
                            val on = e.id !in excluded
                            Row(Modifier.fillMaxWidth().toggleable(value = on, role = androidx.compose.ui.semantics.Role.Checkbox) { excluded = if (on) excluded + e.id else excluded - e.id }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (on) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null, tint = if (on) p.accent else p.inkFaint)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(e.headline.ifBlank { e.situation.ifBlank { e.kind.label } }, style = Type.small, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${Dates.short(e.time)} · ${e.kind.label}", style = Type.small, color = p.inkFaint)
                                }
                            }
                        }
                    }
                }
            }
            Gap(16.dp)
            Text(if (pages > 0) "PREVIEW · ${if (pages == 1) "1 PAGE" else "$pages PAGES"}" else "PREVIEW", style = Type.label, color = p.inkSoft)
            Gap(8.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(595f / 842f).clip(RoundedCornerShape(14.dp)).border(1.dp, p.line, RoundedCornerShape(14.dp)).testTag("report_preview"), contentAlignment = Alignment.Center) {
                when {
                    failed -> Text("The preview couldn't be made. Change an option to try again.", style = Type.small, color = p.danger, modifier = Modifier.padding(20.dp))
                    preview != null -> Image(preview!!.asImageBitmap(), "Page $shown of the report", Modifier.fillMaxSize())
                    else -> CircularProgressIndicator(color = p.accent)
                }
            }
            if (pages > 1) {
                Gap(8.dp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButtonCalm("Previous page") { if (shown > 1) { preview = null; shown-- } }
                    Text("Page $shown of $pages", style = Type.small, color = p.inkSoft)
                    TextButtonCalm("Next page") { if (shown < pages) { preview = null; shown++ } }
                }
            }
            Gap(10.dp)
            Text("The PDF is made on this phone and only goes where you send it.", style = Type.small, color = p.inkFaint)
            Gap(24.dp)
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Save", Modifier.weight(1f), icon = Icons.Outlined.Download) {
                nav.listen(questions)
                if (!busy) { busy = true; scope.launch {
                    val b = makePdf(); busy = false
                    if (b == null) platform.toast("The report couldn't be made. Please try again.")
                    else platform.saveDocument(fileName(), "application/pdf", { b }) { ok -> if (ok) made = questions.trim(); platform.toast(if (ok) "Report saved" else "The report wasn't saved.") }
                } }
            }
            PrimaryButton("Share", Modifier.weight(1f).testTag("share_report"), icon = Icons.Outlined.Share, enabled = !busy) {
                nav.listen(questions)
                busy = true; scope.launch {
                    val b = makePdf(); busy = false
                    if (b == null) platform.toast("The report couldn't be made. Please try again.") else { made = questions.trim(); platform.share(fileName(), "application/pdf", b, "Diary summary") }
                }
            }
        }
    }
}

@Composable
private fun Secret(value: String, onChange: (String) -> Unit, label: String, tag: String) {
    val p = LocalPalette.current
    OutlinedTextField(
        value, onChange, singleLine = true, label = { Text(label, style = Type.small) },
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        textStyle = Type.body.copy(color = p.ink), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().testTag(tag),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.accent, unfocusedBorderColor = p.line, focusedContainerColor = p.surface, unfocusedContainerColor = p.surface, cursorColor = p.accent),
    )
}

/** Password-locked backup files, saved wherever the person chooses. Nothing is sent anywhere by the app. */
@Composable
fun BackupScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val s by store.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    // Kept with the page rather than its drawing, so a file chosen while the screen is rebuilt still arrives.
    var backupMsg by rememberDraft("backupMsg") { mutableStateOf<String?>(null) }
    var picked by rememberDraft("picked") { mutableStateOf<ByteArray?>(null) }
    var rpw by remember { mutableStateOf("") }
    var opened by rememberDraft("opened") { mutableStateOf<ByteArray?>(null) }
    var restoreMsg by rememberDraft("restoreMsg") { mutableStateOf<String?>(null) }
    var undo by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    fun chosen(b: ByteArray?) = when {
        b == null -> restoreMsg = "That file couldn't be read, or it's far too large to be a backup."
        !BackupCrypto.isBackup(b) -> restoreMsg = "That file isn't a backup from this app."
        else -> { picked = b; restoreMsg = null }
    }
    // One that was picked just as Android closed the app.
    LaunchedEffect(nav.restoring) { nav.restoring?.let { nav.restoring = null; chosen(it) } }

    Column(Modifier.fillMaxSize()) {
        TopBar("Backup and restore", onBack = { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("Your diary only lives on this phone. A backup is a single file, locked with a password you choose, that you can keep somewhere safe and restore on a new phone.", style = Type.body, color = p.inkSoft)
            SectionLabel("Make a backup")
            CalmCard(Modifier.fillMaxWidth()) {
                Secret(pw, { pw = it }, "Backup password (6 or more characters)", "bk_pw")
                Gap(10.dp)
                Secret(pw2, { pw2 = it }, "Type it again", "bk_pw2")
                Gap(8.dp)
                Text("Write it down somewhere safe. Without it the backup can't be opened, by anyone.", style = Type.small, color = p.inkSoft)
                Gap(12.dp)
                val ok = pw.length >= BackupCrypto.MIN_PASSWORD && pw == pw2
                PrimaryButton(if (working) "Locking…" else "Save backup file", Modifier.fillMaxWidth().testTag("bk_save"), enabled = ok && !working) {
                    working = true
                    scope.launch {
                        val bytes = withContext(Dispatchers.Default) {
                            val salt = BackupCrypto.newSalt()
                            BackupCrypto.seal(store.exportJson(), BackupCrypto.deriveKey(pw, salt), salt)
                        }
                        working = false
                        platform.saveDocument(BackupCrypto.fileName(s.appTitle, LocalDate.now()), "application/octet-stream", { bytes }) { done ->
                            backupMsg = if (done) "Backup saved." else "The backup couldn't be written there. Please try again or choose another place."
                            if (done) { pw = ""; pw2 = "" }
                        }
                    }
                }
                if (pw2.isNotEmpty() && pw != pw2) { Gap(6.dp); Text("The passwords don't match yet.", style = Type.small, color = p.danger) }
                backupMsg?.let { Gap(8.dp); Text(it, style = Type.smallMedium, color = if (it == "Backup saved.") p.low else p.danger) }
            }

            SectionLabel("Restore from a backup")
            CalmCard(Modifier.fillMaxWidth()) {
                Text("Restoring replaces everything in the diary on this phone with the backup. Your lock, icon and reminders here stay as they are.", style = Type.small, color = p.inkSoft)
                Gap(12.dp)
                when {
                    opened != null -> {
                        Text("Backup unlocked.", style = Type.bodyMedium, color = p.ink)
                        Gap(10.dp)
                        PrimaryButton(if (working) "Restoring…" else "Replace my diary with this backup", Modifier.fillMaxWidth().testTag("rs_confirm"), color = p.danger, enabled = !working) {
                            val ok = store.importJson(opened!!)
                            opened = null; picked = null; rpw = ""
                            if (!ok) { restoreMsg = "That file couldn't be restored. Your diary hasn't been changed."; undo = false }
                            else {
                                // Only said to be restored once it is safely written to storage.
                                working = true
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) { store.flush() }
                                    working = false
                                    platform.scheduleReminders()
                                    restoreMsg = if (saved) "Restored." else "Restored on screen, but it couldn't be written to storage yet. Keep the app open and try again shortly."
                                    undo = true
                                }
                            }
                        }
                        Gap(6.dp)
                        TextButtonCalm("Cancel", Modifier.align(Alignment.CenterHorizontally)) { opened = null; picked = null; rpw = "" }
                    }
                    picked != null -> {
                        Secret(rpw, { rpw = it }, "Backup password", "rs_pw")
                        Gap(10.dp)
                        TextButtonCalm("Choose another file", Modifier.align(Alignment.CenterHorizontally)) { picked = null; rpw = ""; restoreMsg = null }
                        Gap(6.dp)
                        PrimaryButton(if (working) "Unlocking…" else "Unlock", Modifier.fillMaxWidth().testTag("rs_unlock"), enabled = rpw.isNotEmpty() && !working) {
                            working = true
                            scope.launch {
                                val r = withContext(Dispatchers.Default) { runCatching { BackupCrypto.openWithPassword(picked!!, rpw) } }
                                working = false
                                r.onSuccess { opened = it; restoreMsg = null }.onFailure {
                                    restoreMsg = if (it is BackupCrypto.WrongPassword) "That password didn't open it. Check it and try again."
                                        else "That backup couldn't be opened. It may be damaged or too large."
                                }
                            }
                        }
                    }
                    else -> SecondaryButton("Choose a backup file", Modifier.fillMaxWidth().testTag("rs_pick")) {
                        platform.openDocument { b -> chosen(b) }
                    }
                }
                restoreMsg?.let { Gap(8.dp); Text(it, style = Type.smallMedium, color = if (it == "Restored." || it.startsWith("Put back")) p.low else p.danger) }
                if (undo) {
                    Gap(6.dp)
                    TextButtonCalm("Undo the restore", color = p.ink) { store.undoImport(); platform.scheduleReminders(); undo = false; restoreMsg = "Put back as it was." }
                }
            }
            Gap(24.dp)
        }
    }
}

