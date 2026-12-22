package app.quranmajeed.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.GlassTabBar
import app.quranmajeed.ui.components.TabItem
import app.quranmajeed.ui.theme.Palette
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Space to leave under scrolling content so the floating bar never covers the last item. */
val TabBarClearance = 112.dp

/** Where a screen in the Quran section can send the reader. */
interface QuranNav {
    fun openSurah(surah: Int, ayah: Int = 1)
    fun openPage(page: Int)
    fun backToHub()
    fun openProgress()
    fun openHifz()
}

private val tabs = listOf(
    TabItem("Home", AppIcons.Home),
    TabItem("Quran", AppIcons.Quran),
    TabItem("Search", AppIcons.Search),
    TabItem("Saved", AppIcons.Bookmark),
)

/** The Quran section: four tabs under one floating glass bar. */
@Composable
fun QuranShell(nav: QuranNav) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val haze = rememberHazeState()

    BackHandler(enabled = tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            when (tab) {
                0 -> QuranHomeScreen(nav, onSeeAll = { tab = 1 })
                1 -> IndexScreen(nav)
                2 -> SearchScreen(nav)
                else -> SavedScreen(nav)
            }
        }
        GlassTabBar(haze, tabs, tab, { tab = it }, Modifier.align(Alignment.BottomCenter))
    }
}
