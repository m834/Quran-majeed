package app.quranmajeed.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import app.quranmajeed.data.ReaderTheme

/** "Paper and ink": warm paper, deep emerald for actions, gold only for ornaments. */
object Palette {
    val Paper = Color(0xFFF6F1E7)
    val Page = Color(0xFFFFFDF8)
    val Ink = Color(0xFF1C1B18)
    val InkSoft = Color(0xFF3A3833)
    val Muted = Color(0xFF6B665C)
    val Emerald = Color(0xFF1E5B45)
    val EmeraldDark = Color(0xFF17493A)
    val EmeraldTint = Color(0xFFE3EDE6)
    val EmeraldOnDark = Color(0xFFD9E8DF)
    val Gold = Color(0xFFA8822E)
    val GoldLight = Color(0xFFD6B870)
    val Cream = Color(0xFFF1DFAE)
    val Line = Color(0xFFE4DCCC)
    val Sand = Color(0xFFECE4D4)
    val Border = Color(0xFFD6CCB8)
}

/** Colours of the reading surface, which the reader can switch. */
@Immutable
data class ReaderColors(
    val background: Color,
    val page: Color,
    val ink: Color,
    val muted: Color,
    val gold: Color,
    val highlight: Color,
    val glass: Color,
    val glassEdge: Color,
    val line: Color,
)

fun readerColors(theme: ReaderTheme) = when (theme) {
    ReaderTheme.Paper -> ReaderColors(
        Palette.Paper, Palette.Page, Palette.Ink, Palette.Muted, Color(0xFFB8963F),
        Color(0x1F1E5B45), Color(0x99FFFDF8), Color(0xCCFFFFFF), Palette.Line,
    )
    ReaderTheme.Sepia -> ReaderColors(
        Color(0xFFEADFC8), Color(0xFFF4EAD5), Color(0xFF2B2116), Color(0xFF65573F), Color(0xFF9C7A30),
        Color(0x241E5B45), Color(0x9EF4EAD5), Color(0xCCFFFAEE), Color(0xFFD8C8A6),
    )
    ReaderTheme.Night -> ReaderColors(
        Color(0xFF101412), Color(0xFF161B18), Color(0xFFE9E4D8), Color(0xFFA7A194), Color(0xFFB89A55),
        Color(0x2978C8A0), Color(0x9E1C2320), Color(0x1FFFFFFF), Color(0xFF2A332E),
    )
}

/** [quran] is the KFGQPC Uthmanic Hafs font, also used for Arabic titles; [indopak] is DigitalKhatt Indo-Pak. */
@Immutable
data class AppFonts(val quran: FontFamily, val indopak: FontFamily, val urdu: FontFamily)

val LocalAppFonts = staticCompositionLocalOf { AppFonts(FontFamily.Serif, FontFamily.Serif, FontFamily.Serif) }

@Composable
fun QuranTheme(content: @Composable () -> Unit) {
    val assets = LocalContext.current.assets
    val fonts = remember(assets) {
        AppFonts(
            quran = FontFamily(Font("fonts/kfgqpc_hafs.ttf", assets)),
            indopak = FontFamily(Font("fonts/digitalkhatt_indopak.otf", assets)),
            urdu = FontFamily(Font("fonts/noto_nastaliq_urdu.ttf", assets)),
        )
    }
    val scheme = lightColorScheme(
        primary = Palette.Emerald,
        onPrimary = Color.White,
        secondary = Palette.Gold,
        background = Palette.Paper,
        onBackground = Palette.Ink,
        surface = Palette.Page,
        onSurface = Palette.Ink,
        surfaceVariant = Palette.Sand,
        onSurfaceVariant = Palette.Muted,
        outline = Palette.Border,
        outlineVariant = Palette.Line,
    )
    CompositionLocalProvider(LocalAppFonts provides fonts) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
