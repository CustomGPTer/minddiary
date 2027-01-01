// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import uk.jj.minddiary.data.*
import uk.jj.minddiary.logic.BackupCrypto
import uk.jj.minddiary.ui.*
import java.io.File
import java.nio.file.Files

/** How long a second tap counts as part of the first. The other tests turn it off, as they tap faster than a person. */
internal fun quickTaps(ms: Long) { runCatching { Class.forName("uk.jj.minddiary.ui.ComponentsKt").declaredMethods.first { it.name.startsWith("setTapGap") }.apply { isAccessible = true }.invoke(null, ms) } }

private class AsIs : Sealer { override fun seal(plain: ByteArray) = plain; override fun open(sealed: ByteArray) = sealed }
/** A phone that can't open what it locked, for now. */
private class Stuck : Sealer { var ok = false; override fun seal(plain: ByteArray) = plain; override fun open(sealed: ByteArray) = if (ok) sealed else error("not now") }

/** Faults found when every page was read again after 1.0.4, with what was still there in 1.0.6, each kept here so it can't come back. This half is about the screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-mdpi", sdk = [35])
class AuditScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val now = java.time.LocalDate.now().atTime(8, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pl = FakePlatform(now); private val nav = Nav(); private val gate = LockGate()
    private fun store() = Store(File(Files.createTempDirectory("au").toFile(), "minddiary.dat"), AsIs())
    private val s = store().also { it.updateSettings { x -> x.copy(onboarded = true, reduceMotion = true, theme = ThemeMode.LIGHT) } }
    private fun show(n: Nav = nav) { compose.mainClock.autoAdvance = false; compose.setContent { MindDiaryRoot(s, pl, gate, n, showSplash = false) }; settle() }
    private fun settle(ms: Long = 900) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(ms); compose.waitForIdle(); compose.mainClock.advanceTimeBy(300); compose.waitForIdle() }
    private fun go(vararg r: Route) { r.forEach { x -> compose.runOnIdle { nav.go(x) }; settle() } }
    private fun tags(t: String) = compose.onAllNodesWithTag(t).fetchSemanticsNodes(false).size
    private fun tag(t: String) { assertTrue("\"$t\" is on the page", tags(t) > 0); compose.onAllNodesWithTag(t).onLast().performClick(); settle() }
    private fun type(t: String, words: String) { compose.onAllNodes(hasSetTextAction() and hasTestTag(t)).onFirst().performTextInput(words); settle() }
    private fun twice(n: SemanticsNodeInteraction) { quickTaps(350); Thread.sleep(400); n.performTouchInput { click(); advanceEventTime(90); click() }; settle(); quickTaps(0) }
    @Before fun quick() = quickTaps(0)
    private val deep = Entry(1, now - 9000, Kind.DEEP, situation = "Meeting", thoughts = "I'll freeze", feelings = listOf(Feeling("Anxious", "fearful", 8, 4)), balanced = "It may be fine", prediction = Prediction("I'll freeze", 75, 8, now - 10))

    private val questions = Route.Questions()
    private fun answered(f: String) = nav.draft(questions)!!.get(f) { mutableStateListOf<Int>() }.toList()
    /** Two taps on an answer must not answer the question after it too: the last one asks about being better off dead. */
    @Test fun aDoubleTapOnAnAnswerAnswersOneQuestion() { show(); go(questions); twice(compose.onNodeWithTag("answer_1")); assertEquals(listOf(1), answered("phq")) }
    @Test fun aDoubleTapOpensAPageOnce() { s.saveEntry(deep); show(); twice(compose.onNodeWithTag("tab_Diary")); compose.onAllNodes(hasText("I'll freeze", substring = true) and hasClickAction()).onFirst().let { twice(it) }; assertEquals(nav.stack.toList().toString(), 2, nav.stack.size) }
    @Test fun aDoubleTapOnSaveKeepsOne() { show(); go(Route.Write(Kind.QUICK)); compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Late again"); settle(); twice(compose.onNodeWithTag("save")); repeat(5) { Thread.sleep(60); settle() }; assertEquals(1, s.entries.value.size); assertTrue("${nav.top}", nav.top is Route.Saved) }
    @Test fun aDoubleTapOnDoneClosesOnePage() { s.saveEntry(deep); show(); go(Route.Detail(1), Route.Check(1)); tag("outcome_NO"); tag("save"); twice(compose.onNodeWithTag("done")); assertEquals(Route.Detail(1), nav.top) }
    @Test fun aDoubleTapOnAWinKeepsOne() { show(); go(Route.Actions); twice(compose.onNodeWithTag("action_0")); assertEquals(1, s.wins.value.size) }

    @Test fun crisisWordsOnACardAreNoticed() { show(); go(Route.Cards); tag("add_card"); type("card_text", "I want to die"); tag("card_save"); assertTrue(nav.support) }
    @Test fun crisisWordsInAWinAreNoticed() { show(); go(Route.Wins); type("win_text", "I didn't kill myself today"); tag("win_add"); assertTrue(nav.support) }
    @Test fun crisisWordsInWhatHappenedAreNoticed() { s.saveEntry(deep); show(); go(Route.Check(1)); tag("outcome_YES"); compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("I can't go on"); settle(); tag("save"); assertTrue(nav.support) }
    @Test fun crisisWordsInAnEntryThatIsThrownAwayAreNoticed() { show(); go(Route.Write(Kind.QUICK)); compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("I want to end it all"); settle(); compose.onNodeWithContentDescription("Back").performClick(); settle(); compose.onNodeWithText("Leave").performClick(); settle(); assertEquals(Route.Tabs, nav.top); assertTrue(nav.support) }
    @Test fun crisisWordsInAReportAreNoticed() { s.saveEntry(deep); show(); go(Route.Report); type("report_questions", "I've been suicidal"); tag("share_report"); assertTrue(nav.support) }
    @Test fun everydayWordsOnACardAreNot() { show(); go(Route.Cards); tag("add_card"); type("card_text", "This headache is killing me but it will pass"); tag("card_save"); assertFalse(nav.support) }

    @Test fun aScreenReaderHearsWhatIsChosen() {
        show(); val f = mutableListOf<String>(); fun check(what: String, t: () -> Unit) { runCatching { t() }.onFailure { f += what } }
        check("tabs") { compose.onNodeWithTag("tab_Today").assertIsSelected() }; check("other tabs") { compose.onNodeWithTag("tab_Tools").assertIsNotSelected() }
        go(Route.Report); check("period") { compose.onAllNodes(hasText("30 days") and hasClickAction()).onFirst().assertIsSelected() }
        go(questions); tag("answer_2"); compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }; settle(); check("answers") { compose.onNodeWithTag("answer_2").assertIsSelected() }; check("other answers") { compose.onNodeWithTag("answer_1").assertIsNotSelected() }
        s.saveEntry(deep); go(Route.Check(1)); tag("outcome_NO"); check("outcomes") { compose.onNodeWithTag("outcome_NO").assertIsSelected() }
        assertEquals("said nothing about", emptyList<String>(), f)
    }

    // A test can only pretend there are buttons on a newer Android. Older ones are checked on the test phones.
    @Test @Config(qualifiers = "w411dp-h520dp-mdpi", sdk = [android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM]) fun nothingSitsUnderThePhonesOwnButtons() {
        s.saveEntry(deep); show(); val low = mutableListOf<String>(); val bar = 48; val v = compose.activity.window.decorView
        for (r in listOf(Route.Detail(1), Route.Check(1), Route.Settings, Route.AppIcon, Route.LockSetup, Route.Help, Route.Traps, Route.Lesson, Route.WhenToWrite, Route.Privacy, Route.Cards, Route.Wins, Route.Actions, Route.Learn, Route.Measures, Route.Questions(), Route.Reminders, Route.Report, Route.Backup, Route.Saved(1), Route.Write(Kind.RECORD), Route.LessonRead(uk.jj.minddiary.logic.Lessons.all.first().id))) {
            compose.runOnIdle { nav.home(); nav.go(r) }; settle()
            compose.runOnIdle { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(v, androidx.core.view.WindowInsetsCompat.Builder().setInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars(), androidx.core.graphics.Insets.of(0, 0, 0, bar)).build()) }; settle()
            val h = compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom
            // Where the page stops scrolling, its last words have to be clear of the bar too.
            compose.onAllNodes(SemanticsMatcher("scrolls") { it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange) }).fetchSemanticsNodes(false).forEach { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { null }?.action?.let { a -> compose.runOnUiThread { a(0f, 99999f) } } }; settle()
            val end = compose.onAllNodes(hasClickAction() or SemanticsMatcher("words") { it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Text) }).fetchSemanticsNodes(false).maxOfOrNull { it.boundsInRoot.bottom } ?: 0f
            if (end > h - bar + 1) low += "$r"
        }
        assertEquals("pages that run under the bar", emptyList<String>(), low)
    }

    @Test fun aRestoreLeavesTheNameAlone() {
        val a = store(); a.updateSettings { it.copy(onboarded = true) }; val b = store(); b.updateSettings { it.copy(onboarded = true, appTitle = "Notes", launcherName = "notes") }; assertTrue(b.importJson(a.exportJson())); assertEquals("Notes", b.settings.value.appTitle)
    }

    private fun aside(f: File) = f.parentFile!!.listFiles()!!.filter { "unreadable" in it.name }
    /** Each try used to leave another whole copy of the diary on the phone. */
    @Test fun tryingAgainKeepsOneCopy() {
        val f = File(Files.createTempDirectory("au").toFile(), "minddiary.dat"); Store(f, AsIs()).also { it.saveEntry(deep); it.flush() }; val k = Stuck(); val b = Store(f, k); repeat(4) { b.retryOpen() }; assertEquals(1, aside(f).size); repeat(2) { Store(f, k) }; assertEquals(1, aside(f).size)
        k.ok = true; assertTrue(b.retryOpen()); assertEquals(1, b.entries.value.size); assertEquals("and none once it has opened", 0, aside(f).size)
    }
    @Test fun deleteEverythingLeavesNoCopy() {
        val f = File(Files.createTempDirectory("au").toFile(), "minddiary.dat"); Store(f, AsIs()).also { it.saveEntry(deep); it.flush() }; val k = Stuck(); val b = Store(f, k); File(f.path + ".unreadable-1").writeText("I'll freeze"); k.ok = true; assertTrue(b.retryOpen()); b.clearAll(); b.flush(); assertEquals(emptyList<File>(), aside(f))
        assertFalse("nothing of the diary is left in the folder", f.parentFile!!.listFiles()!!.any { "I'll freeze" in it.readText() })
    }
}

/** The other half: the parts of the app that talk to the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AuditPhoneTest {
    private val c get() = ApplicationProvider.getApplicationContext<MindDiaryApp>()
    private fun platform(a: MainActivity) = MainActivity::class.java.getDeclaredField("platform").also { it.isAccessible = true }.get(a) as Platform
    private fun nav(a: MainActivity) = MainActivity::class.java.getDeclaredMethod("getNav").also { it.isAccessible = true }.invoke(a) as Nav
    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60))
    private fun wait(n: Int = 40) = repeat(n) { Thread.sleep(50); idle() }
    /** The phone's own key store isn't there in a test. */
    @Before fun ready() { quickTaps(0); org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(15)); Store::class.java.getDeclaredField("sealer").apply { isAccessible = true }.set(c.store, AsIs()); c.store.updateSettings { it.copy(onboarded = true, reduceMotion = true) }; ShadowToast.reset() }

    @Test fun aNumberNothingCanDialSaysSo() { val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); shadowOf(c).checkActivities(true); platform(a).dial("999"); assertNotNull(ShadowToast.getLatestToast()) }

    @Test fun theClockCanBeReadInTheDarkTheme() {
        fun darkClock(a: Activity) = androidx.core.view.WindowCompat.getInsetsController(a.window, a.window.decorView).isAppearanceLightStatusBars
        c.store.updateSettings { it.copy(theme = ThemeMode.LIGHT) }; val a = Robolectric.buildActivity(MainActivity::class.java, Intent().putExtra("open", "none")).setup().get(); wait(4); assertTrue("dark on a light page", darkClock(a)); c.store.updateSettings { it.copy(theme = ThemeMode.DARK) }; wait(8); assertFalse("light on a dark page", darkClock(a))
    }

    private fun folder(cls: Class<out PlainFolder> = PlainFolder::class.java) { val i = android.content.pm.ProviderInfo().apply { authority = "place"; name = cls.name; packageName = c.packageName; exported = true; grantUriPermissions = true; readPermission = "android.permission.MANAGE_DOCUMENTS"; writePermission = readPermission }; Robolectric.buildContentProvider(cls).create(i); PlainFolder.dir.listFiles()?.forEach { it.delete() } }
    private fun doc(n: String) = android.provider.DocumentsContract.buildDocumentUri("place", n)
    /** Opens a picker, lets the phone close the app behind it, and hands the answer to the app that opens in its place. */
    private fun pickAcross(answer: Uri, ask: (Platform) -> Unit): MainActivity {
        val one = Robolectric.buildActivity(MainActivity::class.java).setup(); ask(platform(one.get())); idle(); val code = shadowOf(one.get()).nextStartedActivityForResult.requestCode; val kept = Bundle(); one.pause().stop().saveInstanceState(kept).destroy()
        // The app really is gone, so nothing it held in memory is left.
        for (f in listOf("saveJob", "openJob")) runCatching { MainActivity::class.java.getDeclaredField(f).apply { isAccessible = true }.set(null, null) }
        val two = Robolectric.buildActivity(MainActivity::class.java).create(kept).start().restoreInstanceState(kept); two.get().activityResultRegistry.dispatchResult(code, Activity.RESULT_OK, Intent().setData(answer)); two.resume(); wait(); return two.get()
    }
    private fun answer(a: MainActivity, u: Uri) { a.activityResultRegistry.dispatchResult(shadowOf(a).nextStartedActivityForResult.requestCode, Activity.RESULT_OK, Intent().setData(u)); wait() }
    private val salt = ByteArray(16) { 3 }; private val key = ByteArray(32) { 5 }
    private fun locked() { c.store.saveEntry(Entry(1, 1000, Kind.QUICK, thoughts = "Late again")) }
    private fun backupOf() = BackupCrypto.seal(c.store.exportJson(), key, salt)

    /** The password isn't kept anywhere, so the backup can't be made again. It's said, and no empty file is left that looks like one. */
    @Test fun noEmptyBackupIsLeftWhenTheAppWasClosed() { folder(); locked(); val f = File(PlainFolder.dir, "b.mdbackup").apply { createNewFile() }; pickAcross(doc("b.mdbackup")) { it.saveDocument("b.mdbackup", "application/octet-stream", { backupOf() }) { } }; assertFalse(f.exists()); assertNotNull(ShadowToast.getLatestToast()) }
    @Test fun noEmptyFileIsLeftWhenTheAppWasClosed() { folder(); locked(); val f = File(PlainFolder.dir, "p.pdf").apply { createNewFile() }; pickAcross(doc("p.pdf")) { it.saveDocument("p.pdf", "application/pdf", { ByteArray(5) }) { } }; assertTrue(!f.exists() || f.length() > 0); assertNotNull(ShadowToast.getLatestToast()) }
    @Test fun aFileThatWasAlreadyThereIsLeftAlone() { folder(); locked(); val f = File(PlainFolder.dir, "p.pdf").apply { writeBytes(ByteArray(500) { 7 }) }; pickAcross(doc("p.pdf")) { it.saveDocument("p.pdf", "application/pdf", { ByteArray(5) }) { } }; assertEquals(500L, f.length()) }
    @Test fun aBackupToRestoreIsStillOpened() { folder(); locked(); File(PlainFolder.dir, "b.mdbackup").writeBytes(backupOf()); val a = pickAcross(doc("b.mdbackup")) { it.openDocument { } }; assertEquals(Route.Backup, nav(a).top) }
    @Test fun aSaveThatFailsSaysSo() {
        var said: Boolean? = null; folder(FullFolder::class.java); locked(); val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); nav(a).go(Route.Backup); wait(6); platform(a).saveDocument("b.mdbackup", "application/octet-stream", { backupOf() }) { said = it }; idle(); val f = File(PlainFolder.dir, "b.mdbackup").apply { createNewFile() }; answer(a, doc("b.mdbackup"))
        assertEquals("the page is told", false, said); assertFalse("no half-made file is left", f.exists())
    }
    @Test fun openingTheJournalNeverMakesAKey() {
        FakeKeys.made = 0; java.security.Security.insertProviderAt(FakeKeys, 1)
        try { assertTrue(runCatching { KeystoreSealer().open(byteArrayOf(12) + ByteArray(40)) }.isFailure); assertEquals("a new key here would replace the one that opens the journal", 0, FakeKeys.made) } finally { java.security.Security.removeProvider(FakeKeys.name) }
    }
}

/** A chosen place that keeps to how it's opened: "w" writes over the start and leaves the rest, as real phones do. */
open class PlainFolder : android.provider.DocumentsProvider() {
    companion object { val dir: File = Files.createTempDirectory("place").toFile() }
    override fun onCreate() = true
    override fun queryRoots(p: Array<out String>?) = android.database.MatrixCursor(arrayOf("root_id"))
    override fun queryDocument(id: String?, p: Array<out String>?) = android.database.MatrixCursor(arrayOf("document_id"))
    override fun queryChildDocuments(id: String?, p: Array<out String>?, s: String?) = android.database.MatrixCursor(arrayOf("document_id"))
    override fun deleteDocument(id: String) { File(dir, id).delete() }
    override fun openDocument(id: String, mode: String, s: android.os.CancellationSignal?): android.os.ParcelFileDescriptor {
        val m = if ('w' in mode) android.os.ParcelFileDescriptor.MODE_READ_WRITE or android.os.ParcelFileDescriptor.MODE_CREATE or (if ('t' in mode) android.os.ParcelFileDescriptor.MODE_TRUNCATE else 0) else android.os.ParcelFileDescriptor.MODE_READ_ONLY
        return android.os.ParcelFileDescriptor.open(File(dir, id), m)
    }
}
/** A place with no room left. */
class FullFolder : PlainFolder() { override fun openDocument(id: String, mode: String, s: android.os.CancellationSignal?): android.os.ParcelFileDescriptor { if ('w' in mode) throw java.io.FileNotFoundException("full"); return super.openDocument(id, mode, s) } }

/** A key store that has lost its key for a moment. */
object FakeKeys : java.security.Provider("AndroidKeyStore", 1.0, "") {
    private fun readResolve(): Any = FakeKeys
    var made = 0
    init { put("KeyStore.AndroidKeyStore", Empty::class.java.name); put("KeyGenerator.AES", Maker::class.java.name) }
    class Empty : java.security.KeyStoreSpi() {
        override fun engineGetKey(a: String?, p: CharArray?) = null; override fun engineGetCertificateChain(a: String?) = null; override fun engineGetCertificate(a: String?) = null; override fun engineGetCreationDate(a: String?) = null
        override fun engineSetKeyEntry(a: String?, k: java.security.Key?, p: CharArray?, c: Array<out java.security.cert.Certificate>?) {}; override fun engineSetKeyEntry(a: String?, k: ByteArray?, c: Array<out java.security.cert.Certificate>?) {}; override fun engineSetCertificateEntry(a: String?, c: java.security.cert.Certificate?) {}
        override fun engineDeleteEntry(a: String?) {}; override fun engineAliases(): java.util.Enumeration<String> = java.util.Collections.emptyEnumeration(); override fun engineContainsAlias(a: String?) = false; override fun engineSize() = 0; override fun engineIsKeyEntry(a: String?) = false; override fun engineIsCertificateEntry(a: String?) = false
        override fun engineGetCertificateAlias(c: java.security.cert.Certificate?) = null; override fun engineStore(s: java.io.OutputStream?, p: CharArray?) {}; override fun engineLoad(s: java.io.InputStream?, p: CharArray?) {}
    }
    class Maker : javax.crypto.KeyGeneratorSpi() {
        override fun engineInit(r: java.security.SecureRandom?) {}; override fun engineInit(s: java.security.spec.AlgorithmParameterSpec?, r: java.security.SecureRandom?) {}; override fun engineInit(n: Int, r: java.security.SecureRandom?) {}
        override fun engineGenerateKey(): javax.crypto.SecretKey { made++; return javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES") }
    }
}
