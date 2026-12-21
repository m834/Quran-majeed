package app.quranmajeed

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import app.quranmajeed.data.ArabicText
import app.quranmajeed.data.LastRead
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
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { QuranTheme { CompositionLocalProvider(LocalApp provides app) { content() } } }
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
    }
}
