// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import uk.jj.minddiary.data.Store

class MindDiaryApp : Application() {
    val store: Store by lazy { Store.open(this) }
}

/** Switches the home-screen name and icon by turning one launcher alias on and the rest off. */
object LauncherSwitcher {
    val icons = listOf("teal", "lavender", "peach", "sage", "cream", "night")
    val iconNames = mapOf("teal" to "Sea", "lavender" to "Lavender", "peach" to "Peach", "sage" to "Sage", "cream" to "Cream", "night" to "Night")
    val names = listOf("minddiary" to "Mind Diary", "diary" to "Diary", "journal" to "Journal", "notes" to "Notes", "thoughts" to "Thoughts", "daily" to "Daily")

    fun label(name: String) = names.firstOrNull { it.first == name }?.second ?: "Mind Diary"

    fun apply(context: Context, icon: String, name: String) {
        val pm = context.packageManager
        val pkg = context.packageName
        pm.setComponentEnabledSetting(ComponentName(pkg, "$pkg.L_${icon}_$name"), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (i in icons) for ((n, _) in names) {
            if (i == icon && n == name) continue
            pm.setComponentEnabledSetting(ComponentName(pkg, "$pkg.L_${i}_$n"), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
