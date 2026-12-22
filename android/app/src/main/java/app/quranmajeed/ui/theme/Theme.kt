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
import app.quranmajeed.data.AppAccent
import app.quranmajeed.data.ReaderTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The colours an [AppAccent] sets. "Emerald" names the accent role, whatever its hue. */
@Immutable
data class AccentColors(
    val primary: Color, val dark: Color, val tint: Color, val onDark: Color,
    val gold: Color, val goldLight: Color, val cream: Color,
)

fun accentColors(accent: AppAccent) = when (accent) {
    AppAccent.Emerald -> AccentColors(Color(0xFF1E5B45), Color(0xFF17493A), Color(0xFFE3EDE6), Color(0xFFD9E8DF), Color(0xFFA8822E), Color(0xFFD6B870), Color(0xFFF1DFAE))
    AppAccent.Royal -> AccentColors(Color(0xFF1F4E8C), Color(0xFF173C6B), Color(0xFFE2EAF4), Color(0xFFD8E4F3), Color(0xFFB08A3E), Color(0xFFD9BE78), Color(0xFFF2E2B6))
    AppAccent.Maroon -> AccentColors(Color(0xFF7A2335), Color(0xFF5E1A29), Color(0xFFF3E3E6), Color(0xFFF1DADF), Color(0xFFB08A3E), Color(0xFFD9BE78), Color(0xFFF2E2B6))
    AppAccent.Teal -> AccentColors(Color(0xFF136F72), Color(0xFF0E5658), Color(0xFFDDEFEF), Color(0xFFD3ECEC), Color(0xFFA8822E), Color(0xFFD6B870), Color(0xFFF1DFAE))
    AppAccent.Amethyst -> AccentColors(Color(0xFF5B3A8C), Color(0xFF462C6D), Color(0xFFECE5F4), Color(0xFFE6DDF3), Color(0xFFB08A3E), Color(0xFFD9BE78), Color(0xFFF2E2B6))
    AppAccent.Charcoal -> AccentColors(Color(0xFF2F3437), Color(0xFF202427), Color(0xFFE8E8E6), Color(0xFFE2E3E0), Color(0xFFB8963F), Color(0xFFD6B870), Color(0xFFF1DFAE))
}

/**
 * "Paper and ink": warm paper, an accent colour for actions, gold only for ornaments.
 * The accent members read [accent], snapshot state, so every screen recomposes when it changes.
 */
object Palette {
    var accent by mutableStateOf(accentColors(AppAccent.Emerald))
    val Paper = Color(0xFFF6F1E7)
    val Page = Color(0xFFFFFDF8)
    val Ink = Color(0xFF1C1B18)
    val InkSoft = Color(0xFF3A3833)
    val Muted = Color(0xFF6B665C)
    val Emerald get() = accent.primary
    val EmeraldDark get() = accent.dark
    val EmeraldTint get() = accent.tint
    val EmeraldOnDark get() = accent.onDark
    val Gold get() = accent.gold
    val GoldLight get() = accent.goldLight
    val Cream get() = accent.cream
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
        Palette.Emerald.copy(alpha = 0.12f), Color(0x99FFFDF8), Color(0xCCFFFFFF), Palette.Line,
    )
    ReaderTheme.Sepia -> ReaderColors(
        Color(0xFFEADFC8), Color(0xFFF4EAD5), Color(0xFF2B2116), Color(0xFF65573F), Color(0xFF9C7A30),
        Palette.Emerald.copy(alpha = 0.14f), Color(0x9EF4EAD5), Color(0xCCFFFAEE), Color(0xFFD8C8A6),
    )
    ReaderTheme.Mint -> ReaderColors(
        Color(0xFFE6EFE8), Color(0xFFF3F8F3), Color(0xFF17241D), Color(0xFF56665C), Color(0xFF9C8A45),
        Palette.Emerald.copy(alpha = 0.14f), Color(0x9EF3F8F3), Color(0xCCFFFFFF), Color(0xFFCFDDD2),
    )
    ReaderTheme.Night -> ReaderColors(
        Color(0xFF101412), Color(0xFF161B18), Color(0xFFE9E4D8), Color(0xFFA7A194), Color(0xFFB89A55),
        Color(0x2978C8A0), Color(0x9E1C2320), Color(0x1FFFFFFF), Color(0xFF2A332E),
    )
    ReaderTheme.Midnight -> ReaderColors(
        Color(0xFF0D1220), Color(0xFF131A2B), Color(0xFFE6E9F2), Color(0xFF9AA3B8), Color(0xFFC2A35E),
        Color(0x2E7FA6E8), Color(0x9E182033), Color(0x1FFFFFFF), Color(0xFF253049),
    )
}

/** [quran] is the KFGQPC Uthmanic Hafs font, also used for Arabic titles; [indopak] is DigitalKhatt Indo-Pak. */
@Immutable
data class AppFonts(val quran: FontFamily, val indopak: FontFamily, val urdu: FontFamily)

val LocalAppFonts = staticCompositionLocalOf { AppFonts(FontFamily.Serif, FontFamily.Serif, FontFamily.Serif) }

@Composable
fun QuranTheme(accent: AppAccent = AppAccent.Emerald, content: @Composable () -> Unit) {
    val assets = LocalContext.current.assets
    accentColors(accent).let { if (Palette.accent != it) Palette.accent = it }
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
