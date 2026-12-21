package app.quranmajeed.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Surah(
    val id: Int,
    val nameAr: String,
    val nameEn: String,
    val meaningEn: String,
    val meaningUr: String,
    val revelation: String,
    val ayahCount: Int,
    val firstPage: Int,
) {
    val revelationLabel: String get() = if (revelation == "meccan") "Meccan" else "Medinan"
}

data class Ayah(
    val id: Int,
    val surah: Int,
    val ayah: Int,
    val juz: Int,
    val page: Int,
    val text: String,
    val en: String,
    val ur: String,
)

data class JuzStart(val juz: Int, val surah: Int, val ayah: Int, val page: Int)

data class SearchHit(val ayah: Ayah, val surahName: String)

/**
 * Read-only access to the bundled Quran database (data/bundle/quran.db).
 * The file ships in the APK assets and is copied to app storage once per app version.
 */
class QuranRepository(private val context: Context) {

    private val db: SQLiteDatabase by lazy { open() }

    private fun open(): SQLiteDatabase {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCodeCompat()
        val file = File(context.noBackupFilesDir, "quran-$version.db")
        if (!file.exists()) {
            context.noBackupFilesDir.listFiles { f -> f.name.startsWith("quran-") }?.forEach { it.delete() }
            val tmp = File(file.path + ".tmp")
            context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(file)
        }
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private var surahCache: List<Surah>? = null

    suspend fun surahs(): List<Surah> = withContext(Dispatchers.IO) {
        surahCache ?: db.rawQuery(
            "SELECT id, name_ar, name_en, meaning_en, meaning_ur, revelation, ayah_count, first_page FROM surah ORDER BY id",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Surah(
                        c.getInt(0), c.getString(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getString(5), c.getInt(6), c.getInt(7),
                    ),
                )
            }
        }.also { surahCache = it }
    }

    suspend fun surah(id: Int): Surah = surahs()[id - 1]

    suspend fun juzStarts(): List<JuzStart> = withContext(Dispatchers.IO) {
        db.rawQuery(
            "SELECT juz, surah, ayah, page FROM ayah WHERE id IN (SELECT MIN(id) FROM ayah GROUP BY juz) ORDER BY juz",
            null,
        ).use { c -> buildList { while (c.moveToNext()) add(JuzStart(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3))) } }
    }

    suspend fun ayahsOfSurah(surah: Int): List<Ayah> = queryAyahs("a.surah = ?", arrayOf(surah.toString()))

    suspend fun ayahsOfPage(page: Int): List<Ayah> = queryAyahs("a.page = ?", arrayOf(page.toString()))

    suspend fun ayah(surah: Int, ayah: Int): Ayah? =
        queryAyahs("a.surah = ? AND a.ayah = ?", arrayOf(surah.toString(), ayah.toString())).firstOrNull()

    private suspend fun queryAyahs(where: String, args: Array<String>): List<Ayah> = withContext(Dispatchers.IO) {
        db.rawQuery(
            """
            SELECT a.id, a.surah, a.ayah, a.juz, a.page, a.text, en.text, ur.text
            FROM ayah a
            JOIN translation en ON en.lang = 'en' AND en.surah = a.surah AND en.ayah = a.ayah
            JOIN translation ur ON ur.lang = 'ur' AND ur.surah = a.surah AND ur.ayah = a.ayah
            WHERE $where ORDER BY a.id
            """.trimIndent(),
            args,
        ).use { c -> buildList { while (c.moveToNext()) add(c.toAyah()) } }
    }

    /** Full-text search over Arabic (marks ignored), English and Urdu, plus "2:255" style references. */
    suspend fun search(raw: String, limit: Int = 100): List<SearchHit> = withContext(Dispatchers.IO) {
        val query = raw.trim()
        if (query.isEmpty()) return@withContext emptyList()
        val names = surahs()
        Regex("""^(\d{1,3})\s*[:.]\s*(\d{1,3})$""").matchEntire(query)?.let { m ->
            val s = m.groupValues[1].toInt()
            val a = m.groupValues[2].toInt()
            return@withContext listOfNotNull(ayah(s, a)?.let { SearchHit(it, names[s - 1].nameEn) })
        }
        val terms = ArabicText.normalize(query).split(' ').filter { it.isNotBlank() }
        if (terms.isEmpty()) return@withContext emptyList()
        val match = terms.joinToString(" ") { "\"" + it.replace("\"", "") + "*\"" }
        db.rawQuery(
            """
            SELECT a.id, a.surah, a.ayah, a.juz, a.page, a.text, en.text, ur.text
            FROM ayah_fts f
            JOIN ayah a ON a.id = f.rowid
            JOIN translation en ON en.lang = 'en' AND en.surah = a.surah AND en.ayah = a.ayah
            JOIN translation ur ON ur.lang = 'ur' AND ur.surah = a.surah AND ur.ayah = a.ayah
            WHERE ayah_fts MATCH ? ORDER BY a.id LIMIT $limit
            """.trimIndent(),
            arrayOf(match),
        ).use { c -> buildList { while (c.moveToNext()) { val ay = c.toAyah(); add(SearchHit(ay, names[ay.surah - 1].nameEn)) } } }
    }

    private fun android.database.Cursor.toAyah() = Ayah(
        getInt(0), getInt(1), getInt(2), getInt(3), getInt(4), getString(5), getString(6), getString(7),
    )

    companion object {
        const val ASSET = "quran.db"
        const val PAGE_COUNT = 604
    }
}

@Suppress("DEPRECATION")
private fun android.content.pm.PackageInfo.longVersionCodeCompat(): Long =
    if (android.os.Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
