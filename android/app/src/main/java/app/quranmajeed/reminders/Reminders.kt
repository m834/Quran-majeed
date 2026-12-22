package app.quranmajeed.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.quranmajeed.MainActivity
import app.quranmajeed.QuranApp
import app.quranmajeed.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** The reminders the reader has turned on. All are local: nothing is sent from a server. */
data class ReminderSettings(
    /** Daily nudge to read, skipped once today's goal is met. */
    val daily: Boolean = false,
    val dailyMinutes: Int = 20 * 60,
    /** Evening nudge when the streak would break tonight. */
    val streak: Boolean = false,
    /** Friday morning reminder to read Surah Al-Kahf. */
    val kahf: Boolean = false,
) {
    val any get() = daily || streak || kahf
}

enum class ReminderKind(val requestCode: Int) { Daily(1), Streak(2), Kahf(3) }

/** Schedules the next alarm for each reminder; each alarm posts its notification, then schedules the next one. */
class Reminders(private val context: Context) {

    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    private fun load() = ReminderSettings(
        daily = prefs.getBoolean("daily", false),
        dailyMinutes = prefs.getInt("daily_minutes", 20 * 60),
        streak = prefs.getBoolean("streak", false),
        kahf = prefs.getBoolean("kahf", false),
    )

    fun update(transform: (ReminderSettings) -> ReminderSettings) {
        val s = transform(_settings.value)
        prefs.edit().putBoolean("daily", s.daily).putInt("daily_minutes", s.dailyMinutes)
            .putBoolean("streak", s.streak).putBoolean("kahf", s.kahf).apply()
        _settings.value = s
        scheduleAll()
    }

    fun canNotify() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun scheduleAll(now: LocalDateTime = LocalDateTime.now()) {
        val s = _settings.value
        schedule(ReminderKind.Daily, if (s.daily) nextTime(ReminderKind.Daily, s, now) else null)
        schedule(ReminderKind.Streak, if (s.streak) nextTime(ReminderKind.Streak, s, now) else null)
        schedule(ReminderKind.Kahf, if (s.kahf) nextTime(ReminderKind.Kahf, s, now) else null)
    }

    private fun schedule(kind: ReminderKind, at: LocalDateTime?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, kind.requestCode,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION).putExtra(EXTRA_KIND, kind.name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(pi)
        if (at == null) return
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Inexact is fine for a reminder and needs no special permission.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    companion object {
        const val ACTION = "app.quranmajeed.REMINDER"
        const val EXTRA_KIND = "kind"
        const val EXTRA_OPEN = "open"
        const val CHANNEL = "reading"
        val STREAK_TIME: LocalTime = LocalTime.of(21, 30)
        val KAHF_TIME: LocalTime = LocalTime.of(10, 0)

        fun nextTime(kind: ReminderKind, s: ReminderSettings, now: LocalDateTime): LocalDateTime {
            fun nextDaily(t: LocalTime) = now.toLocalDate().atTime(t).let { if (it.isAfter(now)) it else it.plusDays(1) }
            return when (kind) {
                ReminderKind.Daily -> nextDaily(LocalTime.of(s.dailyMinutes / 60, s.dailyMinutes % 60))
                ReminderKind.Streak -> nextDaily(STREAK_TIME)
                ReminderKind.Kahf -> {
                    val friday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)).atTime(KAHF_TIME)
                    if (friday.isAfter(now)) friday else friday.plusWeeks(1)
                }
            }
        }
    }
}

/** Fires a reminder if it still applies, then books the next one. Also re-books everything after a reboot. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as QuranApp
        if (intent.action == Reminders.ACTION) {
            val kind = intent.getStringExtra(Reminders.EXTRA_KIND)?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
            if (kind != null) notify(context, app, kind)
        }
        app.reminders.scheduleAll()
    }

    private fun notify(context: Context, app: QuranApp, kind: ReminderKind) {
        app.reading.refresh()
        val s = app.reading.summary.value
        val (title, text, open) = when (kind) {
            ReminderKind.Daily -> {
                if (s.goalMet) return
                val k = s.khatm?.takeIf { !it.done }
                val portion = k?.let { " Today's khatm portion starts at page ${it.nextPage}." } ?: ""
                Triple("Time for your Quran", "Your goal today is ${s.goal.amount} ${s.goal.unit.label.lowercase()}.$portion", "continue")
            }
            ReminderKind.Streak -> {
                if (s.today.read || s.streak == 0) return
                Triple("Keep your ${s.streak}-day streak", "A few minutes of reading tonight keeps it going.", "continue")
            }
            ReminderKind.Kahf -> {
                if (LocalDate.now().dayOfWeek != DayOfWeek.FRIDAY) return
                Triple("It's Friday", "Read Surah Al-Kahf today.", "kahf")
            }
        }
        if (!app.reminders.canNotify()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(Reminders.CHANNEL, "Reading reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val tap = PendingIntent.getActivity(
            context, kind.requestCode,
            Intent(context, MainActivity::class.java).putExtra(Reminders.EXTRA_OPEN, open).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            kind.requestCode,
            NotificationCompat.Builder(context, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build(),
        )
    }
}
