// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import androidx.activity.result.ActivityResultLauncher
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowToast

/** What Android 15 does on a tablet with no mobile radio: it refuses. */
@Implements(TelephonyManager::class)
class NoRadio {
    @Implementation fun getNetworkCountryIso(): String = throw UnsupportedOperationException("No radio")
    @Implementation fun getSimCountryIso(): String = throw UnsupportedOperationException("No SIM")
}

/** A Wi-Fi tablet, and a file picker that outlasts the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class TabletTest {
    private val app get() = ApplicationProvider.getApplicationContext<MindDiaryApp>()
    private fun open() = Robolectric.buildActivity(MainActivity::class.java).create().start().get()

    @Test @Config(shadows = [NoRadio::class], qualifiers = "en-rAU") fun aTabletWithNoRadioStillOpensAndKnowsItsRegion() {
        assertEquals("AU", country(app))
        app.store.updateSettings { it.copy(onboarded = true, reduceMotion = true) }; assertFalse(open().isFinishing)
    }

    @Test fun aButtonWithNothingToOpenItSaysSo() {
        val a = open(); shadowOf(app).checkActivities(true)
        MainActivity::class.java.getDeclaredMethod("launch", Intent::class.java).apply { isAccessible = true }.invoke(a, Intent(Intent.ACTION_DIAL, Uri.parse("tel:999")))
        assertEquals("There's no app on this device that can do that.", ShadowToast.getTextOfLatestToast())
    }

    @Suppress("UNCHECKED_CAST")
    private fun picked(what: String, start: Any): String? {
        val a = open(); (MainActivity::class.java.getDeclaredField(what).apply { isAccessible = true }.get(a) as ActivityResultLauncher<Any?>).launch(start)
        // Nothing is waiting for it, as when Android closed the app meanwhile.
        shadowOf(a).receiveResult(shadowOf(a).nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.parse("content://files/1")))
        repeat(40) { if (ShadowToast.getLatestToast() == null) { Thread.sleep(25); shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20)) } }; return ShadowToast.getTextOfLatestToast()
    }

    @Test fun aFileThatCouldntBeSavedIsntPassedOffAsSaved() { assertEquals("That wasn't saved. Please try again.", picked("createDoc", "backup.dat")) }
    @Test fun aFilePickedForNobodyThatCantBeReadIsAskedForAgain() { assertEquals("That file couldn't be read. Please choose it again.", picked("openDoc", arrayOf("*/*"))) }

    private object Plain : uk.jj.minddiary.data.Sealer {
        override fun seal(plain: ByteArray) = plain
        override fun open(sealed: ByteArray) = sealed
    }

    @Test fun theNewestCopyIsAlwaysTheOneKept() {
        repeat(25) { round ->
            val f = java.io.File(java.nio.file.Files.createTempDirectory("order").toFile(), "a.dat"); val s = uk.jj.minddiary.data.Store(f, Plain)
            val t = List(6) { w -> Thread { repeat(12) { i -> s.updateSettings { it.copy(appTitle = "$w-$i") } } } }; t.forEach { it.start() }; t.forEach { it.join() }; s.flush()
            assertEquals("round $round", s.settings.value.appTitle, uk.jj.minddiary.data.Store(f, Plain).settings.value.appTitle)
        }
    }
}
