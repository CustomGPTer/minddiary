// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import uk.jj.minddiary.logic.Insights
import uk.jj.minddiary.logic.Measures
import uk.jj.minddiary.logic.ReminderRules
import uk.jj.minddiary.logic.ReminderRules.Kind
import uk.jj.minddiary.logic.epochDay
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Gentle reminders. The wording never mentions thoughts or feelings, so a lock screen gives nothing away. */
object Reminders {
    const val EXTRA_OPEN = "open"
    const val OPEN_TODAY = "today"
    const val OPEN_CHECK = "check"
    const val OPEN_MEASURE = "measure"
    const val OPEN_QUICK = "quick"
    const val OPEN_RECORD = "record"
    private const val EXTRA_KIND = "kind"

    private data class Spec(val request: Int, val notifyId: Int, val channel: String, val channelName: String, val text: String, val open: String)

    private val specs = mapOf(
        Kind.DAILY to Spec(51, 53, "daily", "Daily moment", "A moment for you, whenever you're ready.", OPEN_TODAY),
        Kind.CHECK to Spec(61, 63, "checks", "Check-ins", "Something you wrote is ready to look back on.", OPEN_CHECK),
        Kind.MEASURE to Spec(71, 73, "weekly", "Weekly questions", "Your weekly questions are ready, if you'd like them.", OPEN_MEASURE),
    )

    fun nextAt(minuteOfDay: Int, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val t = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val today = LocalDateTime.of(now.toLocalDate(), t)
        // Any time still ahead today counts, even seconds away, so opening the app just before a reminder never moves it to tomorrow.
        return if (today.isAfter(now)) today else LocalDateTime.of(now.toLocalDate().plusDays(1), t)
    }

    /** The second alarm for each kind of reminder has this added to its number. */
    private const val SECOND = 40
    /** One that's this late is no longer worth showing. */
    private const val LATE_MS = 60 * 60_000L

    private fun pending(context: Context, kind: Kind, second: Boolean, flag: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? = PendingIntent.getBroadcast(
        context, specs.getValue(kind).request + (if (second) SECOND else 0), Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, kind.name),
        flag or PendingIntent.FLAG_IMMUTABLE,
    )

    /** When each reminder is next due. Only times are kept here, never what they're for. */
    private fun booked(context: Context) = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)

    /** False for the second of a pair of alarms, once the first has been dealt with and the next one booked. */
    fun stillDue(context: Context, kind: Kind, now: Long = System.currentTimeMillis()) = booked(context).getLong(kind.name, 0L) <= now + 5 * 60_000L

    /** Forgets a time once it has been dealt with, so it isn't shown again. */
    fun shown(context: Context, kind: Kind) { booked(context).edit().remove(kind.name).commit() }

    private fun schedule(context: Context, kind: Kind, enabled: Boolean, minuteOfDay: Int, justFired: Boolean = false) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val times = booked(context)
        val now = System.currentTimeMillis()
        val due = times.getLong(kind.name, 0L)
        val dueMinute = java.time.Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }
        if (enabled && due > now - LATE_MS && due <= now && dueMinute == minuteOfDay) {
            // It's due and on its way: opening the app in those few minutes mustn't lose it. The receiver books the next.
            if (pending(context, kind, false, PendingIntent.FLAG_NO_CREATE) != null) return
            // The phone has been restarted since, which forgets alarms, so it's shown now.
            shown(context, kind); fire(context, kind)
        }
        for (second in listOf(false, true)) pending(context, kind, second)?.let { am.cancel(it); it.cancel() }
        if (!enabled) { shown(context, kind); return }
        // The reminder that has just gone off moves on to its next time; a nudge that arrives a little early can't repeat today.
        val from = if (justFired) LocalDateTime.now().plusMinutes(5) else LocalDateTime.now()
        val at = nextAt(minuteOfDay, from).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Neither kind of alarm is punctual by itself without asking for a special permission: the first can be an hour late, and
        // the second waits while the phone is fast asleep. Whichever comes first is used.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, kind, false)!!)
        am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, pending(context, kind, true)!!)
        times.edit().putLong(kind.name, at).commit()
    }

    fun scheduleAll(context: Context, fired: Kind? = null) {
        val s = (context.applicationContext as MindDiaryApp).store.settings.value
        schedule(context, Kind.DAILY, s.reminders.daily, s.reminders.dailyMinute, fired == Kind.DAILY)
        schedule(context, Kind.CHECK, s.reminders.checks, s.reminders.checksMinute, fired == Kind.CHECK)
        schedule(context, Kind.MEASURE, s.reminders.measures && s.measuresOn, s.reminders.dailyMinute, fired == Kind.MEASURE)
    }

    fun fire(context: Context, kind: Kind) {
        val store = (context.applicationContext as MindDiaryApp).store
        val s = store.settings.value
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = epochDay(now, zone)
        val t = java.time.Instant.ofEpochMilli(now).atZone(zone)
        val ok = ReminderRules.allowed(
            kind, s, ReminderRules.minuteFor(t.hour * 60 + t.minute, if (kind == Kind.CHECK) s.reminders.checksMinute else s.reminders.dailyMinute), today,
            wroteToday = store.entries.value.any { epochDay(it.time, zone) == today },
            checksDue = Insights.due(store.entries.value, now).isNotEmpty(),
            measureDue = Measures.due(store.measures.value, now),
        )
        if (!ok) return
        if (notify(context, kind, s.appTitle)) store.updateSettings { ReminderRules.afterShown(it, today) }
    }

    /** False when notifications are off for the app, or just for this kind of reminder. */
    fun available(context: Context, kind: Kind): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.areNotificationsEnabled() && nm.getNotificationChannel(specs.getValue(kind).channel)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun notify(context: Context, kind: Kind, title: String): Boolean {
        val spec = specs.getValue(kind)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false
        nm.createNotificationChannel(NotificationChannel(spec.channel, spec.channelName, NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, spec.notifyId,
            Intent().setClassName(context, "${context.packageName}.MainActivity").putExtra(EXTRA_OPEN, spec.open)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = android.app.Notification.Builder(context, spec.channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(spec.text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(android.app.Notification.VISIBILITY_PRIVATE)
            .build()
        return runCatching { nm.notify(spec.notifyId, n) }.isSuccess
    }

    fun kindOf(intent: Intent) = runCatching { Kind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: "") }.getOrNull()
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = Reminders.kindOf(intent)
        val due = kind != null && Reminders.stillDue(context, kind)
        if (due) { Reminders.fire(context, kind!!); Reminders.shown(context, kind) }
        Reminders.scheduleAll(context, kind.takeIf { due })
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED))
            Reminders.scheduleAll(context)
    }
}
