package app.quranmajeed.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import kotlin.math.roundToInt

/** What to memorise, in order, and how many new ayahs a day. */
data class HifzPlan(
    val name: String,
    val firstAyahId: Int,
    val lastAyahId: Int,
    val perDay: Int,
    val start: LocalDate,
    /** Learn the last surah of the range first (Juz Amma from An-Nas), each surah still from its first ayah. */
    val lastSurahFirst: Boolean = false,
)

/** The three parts of a day's hifz, as taught in madrasas. */
enum class HifzPart(val title: String, val arabic: String, val about: String) {
    Sabaq("Sabaq", "سبق", "New lesson"),
    Sabqi("Sabqi", "سبقی", "Recent revision, from the last 30 days"),
    Manzil("Manzil", "منزل", "Older revision"),
}

enum class Grade(val label: String) { Good("Good"), Weak("Weak"), Forgot("Forgot") }

/** A run of consecutive ayahs in one surah, shown and graded together. */
data class Passage(val part: HifzPart, val surah: Int, val fromAyah: Int, val toAyah: Int, val ayahIds: List<Int>) {
    val key get() = "${part.name}:$surah:$fromAyah-$toAyah"
}

data class HifzToday(
    val plan: HifzPlan? = null,
    val sabaq: Passage? = null,
    val sabqi: List<Passage> = emptyList(),
    val manzil: List<Passage> = emptyList(),
    val memorised: Int = 0,
    val total: Int = 0,
    /** Passages already learned or graded today, so the screen can tick them off. */
    val doneToday: Set<String> = emptySet(),
    val memorisedSurahs: Map<Int, Int> = emptyMap(),
) {
    val fraction get() = if (total == 0) 0f else memorised / total.toFloat()
    val finished get() = plan != null && sabaq == null && memorised >= total
}

/**
 * Hifz on the device: a plan, which ayahs are memorised, and when each is due for revision.
 * New ayahs come back the next day, then at growing gaps (spaced repetition): Good stretches the
 * gap, Weak shortens it, Forgot starts again. Ayahs learned in the last 30 days are sabqi; older ones are manzil.
 */
class HifzStore(context: Context, private val quran: QuranRepository, private val today: () -> LocalDate = { LocalDate.now() }) {

    private val prefs = context.getSharedPreferences("hifz", Context.MODE_PRIVATE)
    private val helper = object : SQLiteOpenHelper(context, "hifz.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE hifz_ayah(ayah_id INTEGER PRIMARY KEY, surah INTEGER NOT NULL, ayah INTEGER NOT NULL, " +
                    "learned TEXT NOT NULL, interval INTEGER NOT NULL, due TEXT NOT NULL, last_review TEXT)",
            )
            db.execSQL("CREATE TABLE hifz_done(day TEXT NOT NULL, passage TEXT NOT NULL, PRIMARY KEY(day, passage))")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private val _today = MutableStateFlow(HifzToday())
    val state: StateFlow<HifzToday> = _today.asStateFlow()

    val plan: HifzPlan? get() {
        val name = prefs.getString("plan_name", null) ?: return null
        return HifzPlan(
            name, prefs.getInt("plan_first", 1), prefs.getInt("plan_last", 1), prefs.getInt("plan_per_day", 5),
            LocalDate.parse(prefs.getString("plan_start", today().toString())),
            prefs.getBoolean("plan_reverse", false),
        )
    }

    suspend fun startPlan(name: String, firstAyahId: Int, lastAyahId: Int, perDay: Int, lastSurahFirst: Boolean = false) {
        prefs.edit().putString("plan_name", name).putInt("plan_first", firstAyahId).putInt("plan_last", lastAyahId)
            .putInt("plan_per_day", perDay).putString("plan_start", today().toString())
            .putBoolean("plan_reverse", lastSurahFirst).apply()
        refresh()
    }

    suspend fun setPace(perDay: Int) {
        prefs.edit().putInt("plan_per_day", perDay).apply()
        refresh()
    }

    /** Ends the plan; what was memorised stays and keeps coming back for revision. */
    suspend fun endPlan() {
        prefs.edit().remove("plan_name").apply()
        refresh()
    }

    /** The sabaq is memorised: it joins revision from tomorrow. */
    suspend fun learn(p: Passage) {
        val db = helper.writableDatabase
        val day = today()
        db.beginTransaction()
        try {
            p.ayahIds.forEachIndexed { i, id ->
                db.insertWithOnConflict(
                    "hifz_ayah", null,
                    ContentValues().apply {
                        put("ayah_id", id); put("surah", p.surah); put("ayah", p.fromAyah + i)
                        put("learned", day.toString()); put("interval", 1); put("due", day.plusDays(1).toString())
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            markDone(db, p)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refresh()
    }

    /** Marks ayahs as already memorised (learned before using the app), straight into manzil. */
    suspend fun addMemorised(ayahs: List<Ayah>) {
        val db = helper.writableDatabase
        val day = today()
        db.beginTransaction()
        try {
            ayahs.forEachIndexed { i, a ->
                // Spread first revisions over the coming two weeks instead of all tomorrow.
                db.insertWithOnConflict(
                    "hifz_ayah", null,
                    ContentValues().apply {
                        put("ayah_id", a.id); put("surah", a.surah); put("ayah", a.ayah)
                        put("learned", day.minusDays(60).toString()); put("interval", 14)
                        put("due", day.plusDays(1L + (a.page % 14)).toString())
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refresh()
    }

    suspend fun grade(p: Passage, grade: Grade) {
        val db = helper.writableDatabase
        val day = today()
        db.beginTransaction()
        try {
            p.ayahIds.forEach { id ->
                val interval = db.rawQuery("SELECT interval FROM hifz_ayah WHERE ayah_id = ?", arrayOf(id.toString())).use {
                    if (it.moveToFirst()) it.getInt(0) else 1
                }
                val next = nextInterval(interval, grade)
                db.execSQL(
                    "UPDATE hifz_ayah SET interval = ?, due = ?, last_review = ? WHERE ayah_id = ?",
                    arrayOf<Any>(next, day.plusDays(next.toLong()).toString(), day.toString(), id),
                )
            }
            markDone(db, p)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refresh()
    }

    private fun markDone(db: SQLiteDatabase, p: Passage) {
        db.insertWithOnConflict(
            "hifz_done", null, ContentValues().apply { put("day", today().toString()); put("passage", p.key) },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
    }

    suspend fun refresh() {
        val db = helper.readableDatabase
        val now = today()
        val plan = plan
        data class Row(val id: Int, val surah: Int, val ayah: Int, val learned: LocalDate, val due: LocalDate, val reviewedToday: Boolean)
        val rows = mutableListOf<Row>()
        db.rawQuery("SELECT ayah_id, surah, ayah, learned, due, last_review FROM hifz_ayah ORDER BY ayah_id", null).use { c ->
            while (c.moveToNext()) rows += Row(
                c.getInt(0), c.getInt(1), c.getInt(2), LocalDate.parse(c.getString(3)), LocalDate.parse(c.getString(4)),
                c.getString(5) == now.toString(),
            )
        }
        val done = mutableSetOf<String>()
        db.rawQuery("SELECT passage FROM hifz_done WHERE day = ?", arrayOf(now.toString())).use { c -> while (c.moveToNext()) done += c.getString(0) }
        val learnedToday = rows.filter { it.learned == now }
        // Due today, or graded today (kept on the list so it shows as done).
        val reviewToday = rows.filter { (!it.due.isAfter(now) || it.reviewedToday) && it.learned != now }
        fun passages(part: HifzPart, list: List<Row>): List<Passage> = list
            .groupBy { it.surah }
            .flatMap { (surah, rs) ->
                // Split into runs of consecutive ayahs, at most 10 ayahs each.
                val runs = mutableListOf<MutableList<Row>>()
                rs.sortedBy { it.ayah }.forEach { r ->
                    val last = runs.lastOrNull()
                    if (last != null && last.last().ayah == r.ayah - 1 && last.size < 10) last += r else runs += mutableListOf(r)
                }
                runs.map { run -> Passage(part, surah, run.first().ayah, run.last().ayah, run.map { it.id }) }
            }
            .sortedBy { it.ayahIds.first() }
        val recent = reviewToday.filter { !it.learned.isBefore(now.minusDays(30)) }
        val old = reviewToday.filter { it.learned.isBefore(now.minusDays(30)) }
        val sabqi = passages(HifzPart.Sabqi, recent)
        val manzil = passages(HifzPart.Manzil, old)

        var sabaq: Passage? = null
        var total = 0
        if (plan != null) {
            total = plan.lastAyahId - plan.firstAyahId + 1
            val known = rows.map { it.id }.toSet()
            sabaq = if (learnedToday.isNotEmpty()) {
                // Today's lesson is learned: show it as done.
                passages(HifzPart.Sabaq, learnedToday).firstOrNull()
            } else {
                // The plan's ayahs in learning order; the lesson is the next unlearned run within one surah.
                val inOrder = quran.ayahsBetween(plan.firstAyahId, plan.lastAyahId)
                    .groupBy { it.surah }.values.let { if (plan.lastSurahFirst) it.reversed() else it.toList() }.flatten()
                val start = inOrder.indexOfFirst { it.id !in known }
                if (start < 0) null else {
                    val first = inOrder[start]
                    val run = inOrder.drop(start).takeWhile { it.surah == first.surah && it.id !in known }.take(plan.perDay)
                    Passage(HifzPart.Sabaq, first.surah, first.ayah, run.last().ayah, run.map { it.id })
                }
            }
        }
        val inPlan = plan?.let { p -> rows.count { it.id in p.firstAyahId..p.lastAyahId } } ?: rows.size
        _today.value = HifzToday(
            plan = plan, sabaq = sabaq, sabqi = sabqi, manzil = manzil,
            memorised = inPlan, total = if (plan != null) total else rows.size,
            doneToday = done,
            memorisedSurahs = rows.groupingBy { it.surah }.eachCount(),
        )
    }

    fun memorisedIds(): List<Int> =
        helper.readableDatabase.rawQuery("SELECT ayah_id FROM hifz_ayah ORDER BY ayah_id", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getInt(0)) }
        }

    companion object {
        /** Next gap in days after a review. */
        fun nextInterval(current: Int, grade: Grade): Int = when (grade) {
            Grade.Good -> (current * 2.2).roundToInt().coerceIn(2, 60)
            Grade.Weak -> (current / 2).coerceAtLeast(1)
            Grade.Forgot -> 1
        }
    }
}
