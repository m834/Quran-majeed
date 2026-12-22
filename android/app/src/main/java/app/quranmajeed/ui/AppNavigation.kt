package app.quranmajeed.ui

import app.quranmajeed.ui.screens.QuizScreen
import app.quranmajeed.data.HifzPart
import app.quranmajeed.data.Passage
import app.quranmajeed.ui.screens.HifzScreen
import app.quranmajeed.ui.screens.HifzSessionScreen
import app.quranmajeed.ui.screens.ProgressScreen
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.quranmajeed.QuranApp
import app.quranmajeed.ui.screens.HubScreen
import app.quranmajeed.ui.screens.MushafScreen
import app.quranmajeed.ui.screens.QuranNav
import app.quranmajeed.ui.screens.QuranShell
import app.quranmajeed.ui.screens.SplashScreen
import app.quranmajeed.ui.screens.SurahReaderScreen

val LocalApp = staticCompositionLocalOf<QuranApp> { error("QuranApp not provided") }

private object Routes {
    const val SPLASH = "splash"
    const val HUB = "hub"
    const val QURAN = "quran"
    const val READ = "read/{surah}/{ayah}"
    const val MUSHAF = "mushaf/{page}"
    const val PROGRESS = "progress"
    const val HIFZ = "hifz"
    const val QUIZ = "hifz/test"
    const val HIFZ_SESSION = "hifz/{part}/{surah}/{from}/{to}"
    fun hifzSession(p: Passage) = "hifz/${p.part.name}/${p.surah}/${p.fromAyah}/${p.toAyah}"
    fun read(surah: Int, ayah: Int) = "read/$surah/$ayah"
    fun mushaf(page: Int) = "mushaf/$page"
}

@Composable
fun AppNavigation(app: QuranApp, openRequest: String? = null, onOpenHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val quranNav = remember(nav) { NavQuran(nav) }
    // A tapped reminder: skip the splash and open the reading it points to.
    androidx.compose.runtime.LaunchedEffect(openRequest) {
        val open = openRequest ?: return@LaunchedEffect
        val (surah, ayah) = when (open) {
            "kahf" -> 18 to 1
            else -> app.user.lastRead.value?.let { it.surah to it.ayah } ?: (1 to 1)
        }
        nav.navigate(Routes.HUB) { popUpTo(0) { inclusive = true } }
        nav.navigate(Routes.QURAN)
        nav.navigate(Routes.read(surah, ayah))
        onOpenHandled()
    }
    CompositionLocalProvider(LocalApp provides app) {
        NavHost(
            nav, startDestination = Routes.SPLASH,
            enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
        ) {
            composable(Routes.SPLASH) {
                SplashScreen(onDone = {
                    nav.navigate(Routes.HUB) { popUpTo(Routes.SPLASH) { inclusive = true } }
                })
            }
            composable(Routes.HUB) {
                HubScreen(
                    onOpenQuran = { nav.navigate(Routes.QURAN) },
                    onContinue = { s, a -> nav.navigate(Routes.QURAN); nav.navigate(Routes.read(s, a)) },
                    onOpenProgress = { nav.navigate(Routes.PROGRESS) },
                )
            }
            composable(Routes.HIFZ) {
                HifzScreen(
                    onBack = { nav.popBackStack() }, onPractise = { p -> nav.navigate(Routes.hifzSession(p)) },
                    onTest = { nav.navigate(Routes.QUIZ) },
                )
            }
            composable(Routes.QUIZ) { QuizScreen(onBack = { nav.popBackStack() }) }
            composable(
                Routes.HIFZ_SESSION,
                listOf(
                    navArgument("part") { type = NavType.StringType }, navArgument("surah") { type = NavType.IntType },
                    navArgument("from") { type = NavType.IntType }, navArgument("to") { type = NavType.IntType },
                ),
            ) { entry ->
                val a = entry.arguments!!
                HifzSessionScreen(
                    HifzPart.valueOf(a.getString("part")!!), a.getInt("surah"), a.getInt("from"), a.getInt("to"),
                    onDone = { nav.popBackStack() },
                )
            }
            composable(Routes.PROGRESS) {
                ProgressScreen(onBack = { nav.popBackStack() }, onOpenPage = { p -> nav.navigate(Routes.mushaf(p)) })
            }
            composable(Routes.QURAN) { QuranShell(quranNav) }
            composable(
                Routes.READ,
                listOf(navArgument("surah") { type = NavType.IntType }, navArgument("ayah") { type = NavType.IntType }),
            ) { entry ->
                val args = entry.arguments!!
                SurahReaderScreen(
                    args.getInt("surah"), args.getInt("ayah"),
                    onBack = { nav.popBackStack() },
                    onOpenMushaf = { page -> nav.navigate(Routes.mushaf(page)) { popUpTo(Routes.QURAN) } },
                )
            }
            composable(Routes.MUSHAF, listOf(navArgument("page") { type = NavType.IntType })) { entry ->
                MushafScreen(
                    entry.arguments!!.getInt("page"),
                    onBack = { nav.popBackStack() },
                    onOpenTranslation = { s, a -> nav.navigate(Routes.read(s, a)) { popUpTo(Routes.QURAN) } },
                )
            }
        }
    }
}

private class NavQuran(private val nav: NavHostController) : QuranNav {
    override fun openSurah(surah: Int, ayah: Int) = nav.navigate(Routes.read(surah, ayah))
    override fun openPage(page: Int) = nav.navigate(Routes.mushaf(page))
    override fun backToHub() { nav.popBackStack(Routes.HUB, inclusive = false) }
    override fun openProgress() = nav.navigate(Routes.PROGRESS)
    override fun openHifz() = nav.navigate(Routes.HIFZ)
}
