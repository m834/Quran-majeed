package app.quranmajeed

import app.quranmajeed.data.DayStats
import app.quranmajeed.reminders.ReminderKind
import app.quranmajeed.reminders.ReminderReceiver
import app.quranmajeed.reminders.Reminders
import app.quranmajeed.reminders.ReminderSettings
import app.quranmajeed.data.DailyGoal
import app.quranmajeed.data.GoalUnit
import app.quranmajeed.data.ReadingLog
import app.quranmajeed.ui.screens.ProgressScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import app.quranmajeed.ui.screens.ReaderSettingsContent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import app.quranmajeed.data.ArabicText
import app.quranmajeed.data.LastRead
import app.quranmajeed.data.AppAccent
import app.quranmajeed.ui.theme.Palette
import app.quranmajeed.ui.screens.AppearanceSections
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import app.quranmajeed.data.MushafLineKind
import app.quranmajeed.data.PageFonts
import app.quranmajeed.data.QuranScript
import app.quranmajeed.data.ReaderTheme
import app.quranmajeed.ui.screens.ReaderSettingsContent
import org.junit.Assume.assumeTrue
import java.io.File
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.screens.HubScreen
import app.quranmajeed.ui.screens.MushafScreen
import app.quranmajeed.ui.screens.QuranNav
import app.quranmajeed.ui.screens.QuranShell
import app.quranmajeed.ui.screens.SplashScreen
import app.quranmajeed.ui.screens.SurahReaderScreen
import app.quranmajeed.ui.theme.QuranTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders each main screen with the real bundled database and saves a PNG under
 * app/build/outputs/roborazzi. Also checks the data layer end to end.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensScreenshotTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<QuranApp>()

    private val nav = object : QuranNav {
        override fun openSurah(surah: Int, ayah: Int) = Unit
        override fun openPage(page: Int) = Unit
        override fun backToHub() = Unit
        override fun openProgress() = Unit
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { QuranTheme(app.user.settings.value.accent) { CompositionLocalProvider(LocalApp provides app) { content() } } }
        // Screens load from the database off the main thread; give them time to settle.
        repeat(15) {
            Thread.sleep(150)
            compose.mainClock.advanceTimeBy(150)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun splash() = shot("01-splash") { SplashScreen(onDone = {}) }

    @Test fun hub() {
        app.user.setLastRead(LastRead(18, 10, 294))
        shot("02-hub") { HubScreen(onOpenQuran = {}, onContinue = { _, _ -> }) }
    }

    @Test fun quranHome() {
        app.user.setLastRead(LastRead(18, 10, 294))
        shot("03-quran-home") { QuranShell(nav) }
    }

    @Test fun translationReader() {
        app.user.toggleBookmark(1, 2)
        shot("04-reader-fatiha") { SurahReaderScreen(1, 1, onBack = {}, onOpenMushaf = {}) }
    }

    @Test fun translationReaderBaqarah() = shot("05-reader-baqarah") { SurahReaderScreen(2, 255, onBack = {}, onOpenMushaf = {}) }

    @Test fun mushafPage1() = shot("06-mushaf-p1") { MushafScreen(1, onBack = {}, onOpenTranslation = { _, _ -> }) }

    @Test fun mushafPage293() = shot("07-mushaf-p293") { MushafScreen(293, onBack = {}, onOpenTranslation = { _, _ -> }) }

    private fun script(script: QuranScript, theme: ReaderTheme = ReaderTheme.Paper) {
        app.user.updateSettings { it.copy(script = script, theme = theme) }
    }

    /** Copies page fonts from QCF_DIR into app storage, as if downloaded. Returns false when absent. */
    private fun seedPageFonts(vararg pages: Int): Boolean {
        val dir = System.getProperty("qcf.dir").orEmpty().takeIf { it.isNotBlank() }?.let(::File) ?: return false
        var all = true
        for (kind in PageFonts.Kind.entries) for (p in pages) {
            val src = File(dir, "${kind.folder}_p$p.ttf")
            if (src.exists()) src.copyTo(app.pageFonts.file(kind, p).also { it.parentFile?.mkdirs() }, overwrite = true) else all = false
        }
        return all
    }

    @Test fun readerIndoPak() {
        script(QuranScript.IndoPak)
        shot("08-reader-indopak") { SurahReaderScreen(1, 1, onBack = {}, onOpenMushaf = {}) }
    }

    @Test fun readerIndoPakKursi() {
        script(QuranScript.IndoPak)
        shot("09-reader-indopak-kursi") { SurahReaderScreen(2, 255, onBack = {}, onOpenMushaf = {}) }
    }

    @Test fun exactPage3() {
        assumeTrue(seedPageFonts(3, 4))
        script(QuranScript.Mushaf)
        shot("10-mushaf-exact-p3") { MushafScreen(3, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun exactPage1() {
        assumeTrue(seedPageFonts(1, 2))
        script(QuranScript.Mushaf)
        shot("11-mushaf-exact-p1") { MushafScreen(1, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun exactPage187() {
        assumeTrue(seedPageFonts(187, 188))
        script(QuranScript.Mushaf)
        shot("12-mushaf-exact-p187") { MushafScreen(187, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun tajweedPage3() {
        assumeTrue(seedPageFonts(3, 4))
        script(QuranScript.Tajweed)
        shot("13-mushaf-tajweed-p3") { MushafScreen(3, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun tajweedPage50Night() {
        assumeTrue(seedPageFonts(50, 51))
        script(QuranScript.Tajweed, ReaderTheme.Night)
        shot("14-mushaf-tajweed-p50-night") { MushafScreen(50, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun readerTajweed() {
        assumeTrue(seedPageFonts(1))
        script(QuranScript.Tajweed)
        shot("15-reader-tajweed") { SurahReaderScreen(1, 1, onBack = {}, onOpenMushaf = {}) }
    }

    @Test fun exactPage586() {
        assumeTrue(seedPageFonts(586, 587))
        script(QuranScript.Mushaf)
        shot("16-mushaf-exact-p586") { MushafScreen(586, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    private fun accent(a: AppAccent, theme: ReaderTheme = ReaderTheme.Paper) {
        app.user.updateSettings { it.copy(accent = a, theme = theme) }
        app.user.setLastRead(LastRead(18, 10, 294))
    }

    @Test fun hubRoyal() { accent(AppAccent.Royal); shot("17-hub-royal") { HubScreen(onOpenQuran = {}, onContinue = { _, _ -> }) } }

    @Test fun hubMaroon() { accent(AppAccent.Maroon); shot("18-hub-maroon") { HubScreen(onOpenQuran = {}, onContinue = { _, _ -> }) } }

    @Test fun homeAmethyst() { accent(AppAccent.Amethyst); shot("19-home-amethyst") { QuranShell(nav) } }

    @Test fun readerTealMint() { accent(AppAccent.Teal, ReaderTheme.Mint); shot("20-reader-teal-mint") { SurahReaderScreen(1, 1, onBack = {}, onOpenMushaf = {}) } }

    @Test fun readerMidnight() { accent(AppAccent.Charcoal, ReaderTheme.Midnight); shot("21-reader-midnight") { SurahReaderScreen(36, 1, onBack = {}, onOpenMushaf = {}) } }

    @Test fun appearancePicker() {
        accent(AppAccent.Teal)
        shot("22-appearance") {
            val settings by app.user.settings.collectAsState()
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.background(Palette.Page).padding(20.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp),
            ) { AppearanceSections(settings) }
        }
    }

    private fun indoPak(lines: Int) = app.user.updateSettings { it.copy(script = QuranScript.IndoPak, indopakLines = lines) }

    @Test fun indoPak13() { indoPak(13); shot("23-indopak-13-lines") { MushafScreen(50, onBack = {}, onOpenTranslation = { _, _ -> }) } }

    @Test fun indoPak15() { indoPak(15); shot("24-indopak-15-lines") { MushafScreen(3, onBack = {}, onOpenTranslation = { _, _ -> }) } }

    @Test fun indoPak16() { indoPak(16); shot("25-indopak-16-lines") { MushafScreen(293, onBack = {}, onOpenTranslation = { _, _ -> }) } }

    @Test fun indoPak16Opening() { indoPak(16); shot("26-indopak-16-p1") { MushafScreen(1, onBack = {}, onOpenTranslation = { _, _ -> }) } }

    @Test fun indoPakScroll() {
        app.user.updateSettings { it.copy(script = QuranScript.IndoPak, indopakLines = 15, pageScroll = true) }
        shot("27-indopak-scroll-mode") { MushafScreen(3, onBack = {}, onOpenTranslation = { _, _ -> }) }
    }

    @Test fun readingSettings() {
        app.user.updateSettings { it.copy(script = QuranScript.IndoPak, indopakLines = 13, pageScroll = true) }
        shot("28-reading-settings") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Palette.Page).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                ReaderSettingsContent(app.user.settings.value, 1)
            }
        }
    }

    /** Fills the reading log with a believable few months: most days read, a 12-day streak, a khatm under way. */
    private fun seedReading() {
        app.reading.startKhatm(30)
        val db = android.database.sqlite.SQLiteDatabase.openDatabase(app.getDatabasePath("reading.db").path, null, 0)
        val today = java.time.LocalDate.now()
        db.execSQL("DELETE FROM day_time"); db.execSQL("DELETE FROM ayah_read")
        var page = 1
        for (back in 110 downTo 0) {
            val day = today.minusDays(back.toLong())
            if (back > 12 && (back % 5 == 0 || back % 7 == 3)) continue
            val minutes = if (back == 0) 6 else 4 + (back * 7) % 19
            db.execSQL("INSERT INTO day_time VALUES(?, ?)", arrayOf<Any>(day.toString(), minutes * 60))
            if (back <= 3) repeat(if (back == 0) 4 else 20) {
                db.execSQL("INSERT OR IGNORE INTO ayah_read VALUES(?, ?, ?)", arrayOf<Any>(day.toString(), page * 10, page))
                page++
            }
        }
        db.close()
        app.reading.refresh()
    }

    @Test fun hubToday() {
        seedReading()
        shot("29-hub-today") { HubScreen(onOpenQuran = {}, onContinue = { _, _ -> }) }
    }

    @Test fun progress() {
        seedReading()
        shot("30-progress") { ProgressScreen(onBack = {}, onOpenPage = {}) }
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xxhdpi")
    fun progressFull() {
        seedReading()
        app.reminders.update { it.copy(daily = true, streak = true, kahf = false) }
        shot("31-progress-full") { ProgressScreen(onBack = {}, onOpenPage = {}) }
    }

    @Test fun reminderTimes() {
        val s = ReminderSettings(daily = true, dailyMinutes = 20 * 60)
        val wedNight = java.time.LocalDateTime.of(2026, 12, 23, 21, 0)
        assertEquals(java.time.LocalDateTime.of(2026, 12, 24, 20, 0), Reminders.nextTime(ReminderKind.Daily, s, wedNight))
        assertEquals(java.time.LocalDateTime.of(2026, 12, 23, 21, 30), Reminders.nextTime(ReminderKind.Streak, s, wedNight))
        assertEquals(java.time.LocalDateTime.of(2026, 12, 25, 10, 0), Reminders.nextTime(ReminderKind.Kahf, s, wedNight))
    }

    @Test fun dailyReminderSkipsWhenGoalMet() {
        val nm = org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val fire = android.content.Intent(Reminders.ACTION).putExtra(Reminders.EXTRA_KIND, ReminderKind.Daily.name)
        app.reading.setGoal(DailyGoal(GoalUnit.Minutes, 5))
        ReminderReceiver().onReceive(app, fire)
        assertEquals(1, nm.allNotifications.size)
        app.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        app.reading.addSeconds(6 * 60)
        ReminderReceiver().onReceive(app, fire)
        assertEquals(0, nm.allNotifications.size)
    }

    @Test fun streaks() {
        val t = java.time.LocalDate.of(2026, 12, 22)
        val read = DayStats(seconds = 300)
        val days = listOf(0L, 1L, 2L, 5L, 6L, 7L, 8L).associate { t.minusDays(it) to read }
        assertEquals(3 to 4, ReadingLog.streaks(days, t))
        // Not read yet today: the streak up to yesterday still stands.
        assertEquals(2 to 4, ReadingLog.streaks(days - t, t))
    }

    @Test fun data() = runBlocking {
        val q = app.quran
        assertEquals(114, q.surahs().size)
        assertEquals(30, q.juzStarts().size)
        assertEquals(286, q.ayahsOfSurah(2).size)
        assertEquals("Ayat al-Kursi is 2:255", 255, q.search("2:255").single().ayah.ayah)
        assertTrue("Arabic search ignores vowel marks", q.search("الرحمن الرحيم").any { it.ayah.surah == 1 })
        assertTrue("English search", q.search("mercy").isNotEmpty())
        assertEquals("بسم الله الرحمن الرحيم", ArabicText.normalize(q.ayah(1, 1)!!.text))
        assertEquals(604, q.ayahsOfPage(604).last().page)
        // Page layouts: 15 lines, except the two opening pages.
        assertEquals(8, q.mushafPage(1).lines.size)
        assertTrue((3..604).all { q.mushafPage(it).lines.size == 15 })
        val p586 = q.mushafPage(586)
        assertEquals(MushafLineKind.SurahHeader, p586.lines.first().kind)
        assertEquals(82, p586.lines.last().surah)
        assertEquals("Every ayah of Al-Baqarah has page glyphs", 286, q.mushafGlyphsOfSurah(2).size)
        assertTrue(q.ayah(2, 255)!!.indopak.startsWith("اَللّٰهُ"))
        assertEquals(847, q.pageCount(13))
        assertEquals(610, q.pageCount(15))
        assertEquals(548, q.pageCount(16))
        val kursi = q.ayah(2, 255)!!.id
        for (lines in listOf(13, 15, 16)) {
            val page = q.indoPakPage(lines, q.pageOfAyah(lines, kursi))
            assertTrue("$lines-line page holds 2:255", page.rows.any { r -> r.words.any { it.ayahId == kursi } })
            assertEquals(lines, page.rows.size)
        }
    }
}
