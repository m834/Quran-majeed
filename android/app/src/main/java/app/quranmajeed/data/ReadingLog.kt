package app.quranmajeed.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** What a daily goal counts. */
enum class GoalUnit(val label: String, val short: String, val presets: List<Int>) {
    Minutes("Minutes", "min", listOf(5, 10, 15, 20, 30, 45, 60)),
    Pages("Pages", "pages", listOf(1, 2, 4, 5, 10, 20)),
    Ayahs("Ayahs", "ayahs", listOf(5, 10, 20, 50, 100)),
}

data class DailyGoal(val unit: GoalUnit = GoalUnit.Minutes, val amount: Int = 10)

/** One day's reading. Pages are Madani mushaf pages, so every layout counts the same. */
data class DayStats(val seconds: Int = 0, val ayahs: Int = 0, val pages: Int = 0) {
    val minutes get() = seconds / 60
    val read get() = seconds >= 60 || ayahs > 0
    fun amount(unit: GoalUnit) = when (unit) {
        GoalUnit.Minutes -> minutes
        GoalUnit.Pages -> pages
        GoalUnit.Ayahs -> ayahs
    }
}

/** Finish the Quran in [days] days from [start]; progress is distinct Madani pages read since then. */
data class KhatmPlan(val start: LocalDate, val days: Int)

data class KhatmProgress(
    val plan: KhatmPlan,
    val pagesRead: Int,
    /** First unread page in order, where today's portion starts. */
    val nextPage: Int,
    val dayNumber: Int,
    val todayTarget: Int,
    val readToday: Int,
) {
    val done get() = pagesRead >= QuranRepository.PAGE_COUNT
    val fraction get() = pagesRead / QuranRepository.PAGE_COUNT.toFloat()
}

data class ReadingSummary(
    val today: DayStats = DayStats(),
    val goal: DailyGoal = DailyGoal(),
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val days: Map<LocalDate, DayStats> = emptyMap(),
    val khatm: KhatmProgress? = null,
) {
    val goalProgress get() = (today.amount(goal.unit) / goal.amount.toFloat()).coerceIn(0f, 1f)
    val goalMet get() = today.amount(goal.unit) >= goal.amount
}

/**
 * Reading history kept on the device: time spent, ayahs and pages seen each day, the daily goal,
 * the streak and an optional khatm plan. Nothing leaves the phone.
 */
class ReadingLog(context: Context, private val today: () -> LocalDate = { LocalDate.now() }) {

    private val prefs = context.getSharedPreferences("reading", Context.MODE_PRIVATE)
    private val helper = object : SQLiteOpenHelper(context, "reading.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE day_time(day TEXT PRIMARY KEY, seconds INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE ayah_read(day TEXT NOT NULL, ayah_id INTEGER NOT NULL, page INTEGER NOT NULL, PRIMARY KEY(day, ayah_id))")
            db.execSQL("CREATE INDEX ayah_read_page ON ayah_read(page)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private val _summary = MutableStateFlow(ReadingSummary())
    val summary: StateFlow<ReadingSummary> = _summary.asStateFlow()

    init { refresh() }

    val goal get() = DailyGoal(
        GoalUnit.entries.getOrElse(prefs.getInt("goal_unit", 0)) { GoalUnit.Minutes },
        prefs.getInt("goal_amount", 10),
    )

    fun setGoal(goal: DailyGoal) {
        prefs.edit().putInt("goal_unit", goal.unit.ordinal).putInt("goal_amount", goal.amount).apply()
        refresh()
    }

    val khatmPlan: KhatmPlan? get() {
        val start = prefs.getString("khatm_start", null) ?: return null
        return KhatmPlan(LocalDate.parse(start), prefs.getInt("khatm_days", 30))
    }

    fun startKhatm(days: Int) {
        prefs.edit().putString("khatm_start", today().toString()).putInt("khatm_days", days).apply()
        refresh()
    }

    fun stopKhatm() {
        prefs.edit().remove("khatm_start").remove("khatm_days").apply()
        refresh()
    }

    /** Time on a reading screen, added in small chunks while it is open. */
    fun addSeconds(seconds: Int) {
        if (seconds <= 0) return
        // Two statements: UPSERT needs SQLite 3.24, newer than Android 8's.
        val db = helper.writableDatabase
        val day = today().toString()
        db.execSQL("INSERT OR IGNORE INTO day_time(day, seconds) VALUES(?, 0)", arrayOf(day))
        db.execSQL("UPDATE day_time SET seconds = seconds + ? WHERE day = ?", arrayOf<Any>(seconds, day))
        refresh()
    }

    /** Ayahs the reader stayed on long enough to count as read, with each one's Madani page. */
    fun markRead(ayahs: Collection<Ayah>) {
        if (ayahs.isEmpty()) return
        val db = helper.writableDatabase
        val day = today().toString()
        db.beginTransaction()
        try {
            ayahs.forEach { a ->
                db.insertWithOnConflict(
                    "ayah_read", null,
                    ContentValues().apply { put("day", day); put("ayah_id", a.id); put("page", a.page) },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refresh()
    }

    fun refresh() {
        val db = helper.readableDatabase
        val now = today()
        val from = now.minusDays(370)
        val days = mutableMapOf<LocalDate, DayStats>()
        db.rawQuery("SELECT day, seconds FROM day_time WHERE day >= ?", arrayOf(from.toString())).use { c ->
            while (c.moveToNext()) days[LocalDate.parse(c.getString(0))] = DayStats(seconds = c.getInt(1))
        }
        db.rawQuery(
            "SELECT day, COUNT(*), COUNT(DISTINCT page) FROM ayah_read WHERE day >= ? GROUP BY day", arrayOf(from.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val d = LocalDate.parse(c.getString(0))
                days[d] = (days[d] ?: DayStats()).copy(ayahs = c.getInt(1), pages = c.getInt(2))
            }
        }
        val (streak, best) = streaks(days, now)
        _summary.value = ReadingSummary(
            today = days[now] ?: DayStats(),
            goal = goal,
            streak = streak,
            bestStreak = best,
            days = days,
            khatm = khatmPlan?.let { khatmProgress(db, it, now) },
        )
    }

    private fun khatmProgress(db: SQLiteDatabase, plan: KhatmPlan, now: LocalDate): KhatmProgress {
        val read = mutableSetOf<Int>()
        db.rawQuery("SELECT DISTINCT page FROM ayah_read WHERE day >= ?", arrayOf(plan.start.toString())).use { c ->
            while (c.moveToNext()) read += c.getInt(0)
        }
        val readToday = db.rawQuery("SELECT COUNT(DISTINCT page) FROM ayah_read WHERE day = ?", arrayOf(now.toString())).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        val dayNumber = (now.toEpochDay() - plan.start.toEpochDay()).toInt().coerceAtLeast(0) + 1
        val daysLeft = (plan.days - dayNumber + 1).coerceAtLeast(1)
        // Today's share: what was left this morning, spread over the days that remain.
        val leftThisMorning = QuranRepository.PAGE_COUNT - (read.size - readToday)
        val target = (leftThisMorning.coerceAtLeast(0) + daysLeft - 1) / daysLeft
        val next = (1..QuranRepository.PAGE_COUNT).firstOrNull { it !in read } ?: QuranRepository.PAGE_COUNT
        return KhatmProgress(plan, read.size, next, dayNumber.coerceAtMost(plan.days), target, readToday)
    }

    companion object {
        /** Current streak (counting today if read, else up to yesterday) and the best ever. */
        fun streaks(days: Map<LocalDate, DayStats>, now: LocalDate): Pair<Int, Int> {
            fun read(d: LocalDate) = days[d]?.read == true
            var current = 0
            var d = if (read(now)) now else now.minusDays(1)
            while (read(d)) { current++; d = d.minusDays(1) }
            var best = 0
            var run = 0
            days.keys.sorted().let { sorted ->
                var prev: LocalDate? = null
                for (day in sorted) {
                    if (!read(day)) { run = 0; prev = day; continue }
                    run = if (prev != null && day == prev.plusDays(1) && read(prev)) run + 1 else 1
                    best = maxOf(best, run)
                    prev = day
                }
            }
            return current to maxOf(best, current)
        }
    }
}
