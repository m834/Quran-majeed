package app.quranmajeed.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Bookmark(val surah: Int, val ayah: Int, val folder: String, val createdAt: Long)

data class Note(val surah: Int, val ayah: Int, val text: String, val updatedAt: Long)

data class LastRead(val surah: Int, val ayah: Int, val page: Int)

enum class ReaderTheme(val isDark: Boolean = false) { Paper, Sepia, Mint, Night(true), Midnight(true) }

/** The app's colour: actions, cards and highlights. Gold ornaments adapt to each. */
enum class AppAccent(val label: String) { Emerald("Emerald"), Royal("Royal blue"), Maroon("Maroon"), Teal("Teal"), Amethyst("Amethyst"), Charcoal("Charcoal") }

enum class TranslationMode { English, Urdu, Both, None }

/**
 * How the Quran text is drawn.
 * Uthmani and Indo-Pak use fonts bundled with the app; the two mushaf scripts use the King Fahd
 * Complex page fonts (one font per page), downloaded as pages are opened.
 */
enum class QuranScript(val label: String, val usesPageFonts: Boolean) {
    Uthmani("Uthmani", false),
    IndoPak("Indo-Pak", false),
    Mushaf("Mushaf", true),
    Tajweed("Mushaf Tajweed", true),
}

data class Settings(
    val theme: ReaderTheme = ReaderTheme.Paper,
    val arabicSize: Float = 26f,
    val script: QuranScript = QuranScript.Uthmani,
    val accent: AppAccent = AppAccent.Emerald,
    /** Indo-Pak mushaf pages: 13, 15 or 16 lines, or 0 for flowing text. */
    val indopakLines: Int = 15,
    /** Auto-scroll speed, 1 (slow) to 10 (fast). */
    val scrollSpeed: Int = 3,
    /** Mushaf pages: false = Book (swipe sideways page by page), true = Scroll (pages run top to bottom). */
    val pageScroll: Boolean = false,
    val translation: TranslationMode = TranslationMode.Both,
    val reciter: Reciter = Reciter.ALL.first(),
)

/**
 * The reader's own data: bookmarks, notes, last-read position and settings.
 * Stored on the device only for now; account sync comes with the backend.
 */
class UserStore(context: Context) {

    private val prefs = context.getSharedPreferences("user", Context.MODE_PRIVATE)
    private val helper = object : SQLiteOpenHelper(context, "user.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE bookmark(surah INTEGER NOT NULL, ayah INTEGER NOT NULL, folder TEXT NOT NULL, " +
                    "created_at INTEGER NOT NULL, PRIMARY KEY(surah, ayah))",
            )
            db.execSQL(
                "CREATE TABLE note(surah INTEGER NOT NULL, ayah INTEGER NOT NULL, text TEXT NOT NULL, " +
                    "updated_at INTEGER NOT NULL, PRIMARY KEY(surah, ayah))",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    private val _notes = MutableStateFlow(loadNotes())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _lastRead = MutableStateFlow(loadLastRead())
    val lastRead: StateFlow<LastRead?> = _lastRead.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun isBookmarked(surah: Int, ayah: Int) = _bookmarks.value.any { it.surah == surah && it.ayah == ayah }

    fun toggleBookmark(surah: Int, ayah: Int, folder: String = FOLDERS.first()) {
        val db = helper.writableDatabase
        if (isBookmarked(surah, ayah)) {
            db.delete("bookmark", "surah = ? AND ayah = ?", arrayOf(surah.toString(), ayah.toString()))
        } else {
            db.insertWithOnConflict(
                "bookmark", null,
                ContentValues().apply {
                    put("surah", surah); put("ayah", ayah); put("folder", folder)
                    put("created_at", System.currentTimeMillis())
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
        }
        _bookmarks.value = loadBookmarks()
    }

    fun saveNote(surah: Int, ayah: Int, text: String) {
        val db = helper.writableDatabase
        if (text.isBlank()) {
            db.delete("note", "surah = ? AND ayah = ?", arrayOf(surah.toString(), ayah.toString()))
        } else {
            db.insertWithOnConflict(
                "note", null,
                ContentValues().apply {
                    put("surah", surah); put("ayah", ayah); put("text", text.trim())
                    put("updated_at", System.currentTimeMillis())
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
        }
        _notes.value = loadNotes()
    }

    fun note(surah: Int, ayah: Int): Note? = _notes.value.firstOrNull { it.surah == surah && it.ayah == ayah }

    fun setLastRead(value: LastRead) {
        prefs.edit().putInt("last_surah", value.surah).putInt("last_ayah", value.ayah).putInt("last_page", value.page).apply()
        _lastRead.value = value
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(_settings.value)
        prefs.edit()
            .putString("theme", s.theme.name)
            .putFloat("arabic_size", s.arabicSize)
            .putString("script", s.script.name)
            .putString("accent", s.accent.name)
            .putInt("indopak_lines", s.indopakLines)
            .putInt("scroll_speed", s.scrollSpeed)
            .putBoolean("page_scroll", s.pageScroll)
            .putString("translation", s.translation.name)
            .putString("reciter", s.reciter.id)
            .apply()
        _settings.value = s
    }

    private fun loadBookmarks(): List<Bookmark> =
        helper.readableDatabase.rawQuery("SELECT surah, ayah, folder, created_at FROM bookmark ORDER BY created_at DESC", null)
            .use { c -> buildList { while (c.moveToNext()) add(Bookmark(c.getInt(0), c.getInt(1), c.getString(2), c.getLong(3))) } }

    private fun loadNotes(): List<Note> =
        helper.readableDatabase.rawQuery("SELECT surah, ayah, text, updated_at FROM note ORDER BY updated_at DESC", null)
            .use { c -> buildList { while (c.moveToNext()) add(Note(c.getInt(0), c.getInt(1), c.getString(2), c.getLong(3))) } }

    private fun loadLastRead(): LastRead? {
        val s = prefs.getInt("last_surah", 0)
        return if (s == 0) null else LastRead(s, prefs.getInt("last_ayah", 1), prefs.getInt("last_page", 1))
    }

    private fun loadSettings() = Settings(
        theme = prefs.getString("theme", null)?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.Paper,
        arabicSize = prefs.getFloat("arabic_size", 26f),
        indopakLines = prefs.getInt("indopak_lines", 15),
        scrollSpeed = prefs.getInt("scroll_speed", 3),
        pageScroll = prefs.getBoolean("page_scroll", false),
        accent = prefs.getString("accent", null)?.let { runCatching { AppAccent.valueOf(it) }.getOrNull() } ?: AppAccent.Emerald,
        script = prefs.getString("script", null)?.let { runCatching { QuranScript.valueOf(it) }.getOrNull() } ?: QuranScript.Uthmani,
        translation = prefs.getString("translation", null)?.let { runCatching { TranslationMode.valueOf(it) }.getOrNull() }
            ?: TranslationMode.Both,
        reciter = Reciter.byId(prefs.getString("reciter", null)),
    )

    companion object {
        val FOLDERS = listOf("Daily", "Memorise", "Reflect")
    }
}
