// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** A home-screen shortcut to start writing. It shows nothing personal. */
class WriteWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val v = RemoteViews(context.packageName, R.layout.widget_write)
            v.setOnClickPendingIntent(R.id.widget_quick, open(context, Reminders.OPEN_QUICK, 81))
            v.setOnClickPendingIntent(R.id.widget_record, open(context, Reminders.OPEN_RECORD, 82))
            v.setOnClickPendingIntent(R.id.widget_icon, open(context, Reminders.OPEN_TODAY, 83))
            manager.updateAppWidget(id, v)
        }
    }

    private fun open(context: Context, what: String, request: Int): PendingIntent = PendingIntent.getActivity(
        context, request,
        Intent().setClassName(context, "${context.packageName}.MainActivity").putExtra(Reminders.EXTRA_OPEN, what)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
