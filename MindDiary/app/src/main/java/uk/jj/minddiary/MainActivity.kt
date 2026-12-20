// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import uk.jj.minddiary.ui.LockGate
import uk.jj.minddiary.ui.MindDiaryRoot
import uk.jj.minddiary.ui.Nav
import uk.jj.minddiary.ui.Platform

class MainActivity : FragmentActivity() {

    private val gate = LockGate()
    private val nav = Nav()
    private var stoppedAt = 0L
    private var permissionCallback: ((Boolean) -> Unit)? = null
    private val permissionLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        permissionCallback?.invoke(ok); permissionCallback = null
    }

    private var saveJob: Pair<() -> ByteArray, (Boolean) -> Unit>? = null
    private val createDoc = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val job = saveJob; saveJob = null
        if (uri == null || job == null) { job?.second?.invoke(false); return@registerForActivityResult }
        Thread {
            val ok = runCatching { contentResolver.openOutputStream(uri, "wt")?.use { it.write(job.first()) } != null }.getOrDefault(false)
            runOnUiThread { job.second(ok) }
        }.start()
    }
    private var openJob: ((ByteArray?) -> Unit)? = null
    private val openDoc = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        val job = openJob; openJob = null
        if (uri == null) { job?.invoke(null); return@registerForActivityResult }
        Thread {
            val bytes = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            runOnUiThread { job?.invoke(bytes) }
        }.start()
    }

    private val platform = object : Platform {
        override fun saveDocument(name: String, mime: String, make: () -> ByteArray, onDone: (Boolean) -> Unit) {
            saveJob = make to onDone
            runCatching { createDoc.launch(name) }.onFailure { saveJob = null; onDone(false) }
        }
        override fun openDocument(onBytes: (ByteArray?) -> Unit) {
            openJob = onBytes
            runCatching { openDoc.launch(arrayOf("*/*")) }.onFailure { openJob = null; onBytes(null) }
        }
        override fun dial(number: String) = launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        override fun text(number: String, body: String) =
            launch(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", body))
        override fun openUrl(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        override fun applyLauncher(icon: String, name: String) = LauncherSwitcher.apply(this@MainActivity, icon, name)
        override fun canUseBiometric(): Boolean =
            BiometricManager.from(this@MainActivity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        override fun askBiometric(onSuccess: () -> Unit) {
            val prompt = BiometricPrompt(this@MainActivity, ContextCompat.getMainExecutor(this@MainActivity), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            })
            runCatching {
                prompt.authenticate(
                    BiometricPrompt.PromptInfo.Builder().setTitle("Unlock").setNegativeButtonText("Use PIN")
                        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
                )
            }
        }
        override fun toast(text: String) = android.widget.Toast.makeText(this@MainActivity, text, android.widget.Toast.LENGTH_LONG).show()
        override fun share(name: String, mime: String, bytes: ByteArray, subject: String) {
            runCatching {
                val dir = java.io.File(cacheDir, "shared").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val f = java.io.File(dir, name).apply { writeBytes(bytes) }
                val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f)
                val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, subject)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(send, subject))
            }
        }
        override fun requestNotifications(onResult: (Boolean) -> Unit) {
            if (android.os.Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                onResult(true); return
            }
            permissionCallback = onResult
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        override fun scheduleReminders() = Reminders.scheduleAll(this@MainActivity)
        override val versionName: String = BuildConfig.VERSION_NAME
    }

    private fun launch(i: Intent) {
        try { startActivity(i) } catch (_: ActivityNotFoundException) { }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = (application as MindDiaryApp).store
        gate.locked = store.settings.value.lockEnabled
        // Screen privacy: hides the app in the recent-apps view and blocks screenshots, unless the person turns it off.
        lifecycleScope.launch {
            store.settings.collect { s ->
                if (s.screenPrivacy) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        Reminders.scheduleAll(this)
        // A report shared earlier was copied here for the app it went to. Clear it out on a fresh start.
        if (savedInstanceState == null) runCatching { java.io.File(cacheDir, "shared").listFiles()?.forEach { it.delete() } }
        val opened = intent?.getStringExtra(Reminders.EXTRA_OPEN) != null
        handleOpen(intent)
        setContent { MindDiaryRoot(store, platform, gate, nav, showSplash = savedInstanceState == null && !opened) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpen(intent)
    }

    /** Opens the right place from a reminder. */
    private fun handleOpen(i: Intent?) {
        val what = i?.getStringExtra(Reminders.EXTRA_OPEN) ?: return
        val store = (application as MindDiaryApp).store
        i.removeExtra(Reminders.EXTRA_OPEN)
        if (!store.settings.value.onboarded) return
        nav.home()
        when (what) {
            Reminders.OPEN_CHECK -> uk.jj.minddiary.logic.Insights.due(store.entries.value, System.currentTimeMillis()).firstOrNull()?.let { nav.go(uk.jj.minddiary.ui.Route.Check(it.id)) }
            Reminders.OPEN_MEASURE -> nav.go(uk.jj.minddiary.ui.Route.Measures)
            Reminders.OPEN_QUICK -> nav.go(uk.jj.minddiary.ui.Route.Write(uk.jj.minddiary.data.Kind.QUICK))
            Reminders.OPEN_RECORD -> nav.go(uk.jj.minddiary.ui.Route.Write(uk.jj.minddiary.data.Kind.RECORD))
            else -> {}
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
        (application as MindDiaryApp).store.flush()
    }

    override fun onStart() {
        super.onStart()
        val store = (application as MindDiaryApp).store
        if (store.settings.value.lockEnabled && stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 30_000) gate.locked = true
    }
}
