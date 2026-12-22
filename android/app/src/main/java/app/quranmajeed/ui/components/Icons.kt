package app.quranmajeed.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The app's line icons, drawn from 24x24 SVG paths. Kept in code instead of the
 * Material icon pack, which would add megabytes for a dozen glyphs.
 */
object AppIcons {
    private fun icon(name: String, path: String, filled: Boolean = false, stroke: Float = 1.8f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = if (filled) null else SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    val Home = icon("home", "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    val Quran = icon("quran", "M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM4 21V5M8 7h7M8 11h5")
    val Search = icon("search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM21 21l-5-5")
    val Bookmark = icon("bookmark", "M6 3h12v18l-6-4-6 4z")
    val BookmarkFilled = icon("bookmark_filled", "M6 3h12v18l-6-4-6 4z", filled = true)
    val Back = icon("back", "M15 5l-7 7 7 7", stroke = 2f)
    val Arrow = icon("arrow", "M5 12h14M13 6l6 6-6 6", stroke = 2f)
    val Play = icon("play", "M8 5l11 7-11 7z", filled = true)
    val PlayOutline = icon("play_outline", "M8 5l11 7-11 7z")
    val Pause = icon("pause", "M7 5h3.5v14H7zM13.5 5H17v14h-3.5z", filled = true)
    val Previous = icon("previous", "M18 6l-8 6 8 6zM6 6v12", stroke = 2f)
    val Next = icon("next", "M6 6l8 6-8 6zM18 6v12", stroke = 2f)
    val Close = icon("close", "M6 6l12 12M18 6 6 18", stroke = 2f)
    val Note = icon("note", "M4 4h16v13H8l-4 4zM8 9h8M8 13h5")
    val Share = icon("share", "M12 15V3M7 8l5-5 5 5M5 13v7h14v-7")
    val Lines = icon("lines", "M4 6h16M4 12h10M4 18h13")
    val Book = icon("book", "M12 6c-2-1.5-5-2-8-1.5V19c3-.5 6 0 8 1.5 2-1.5 5-2 8-1.5V4.5C17 4 14 4.5 12 6zM12 6v14.5")
    val Settings = icon("settings", "M4 7h10M18 7h2M4 17h4M12 17h8M16 5v4M10 15v4")
    val AutoScroll = icon("autoscroll", "M7 5l5 5 5-5M7 12l5 5 5-5M5 21h14")
    val Flame = icon("flame", "M12 22c4 0 7-2.8 7-6.8 0-3.4-2.3-5.6-3.6-7.6-.3 1.7-1.1 3-2.4 3.6.4-3.4-1.3-6.6-4.5-9.2.2 3.2-1.5 5.5-3 7.3C4.3 11 3 12.7 3 15.2 3 19.2 6 22 10 22h2z", filled = true)
    val Check = icon("check", "M5 12.5l4.5 4.5L19 7.5", stroke = 2.4f)
    val Minus = icon("minus", "M6 12h12")
    val Plus = icon("plus", "M12 6v12M6 12h12")
    val Palette = icon("palette", "M12 3a9 9 0 1 0 0 18c1.1 0 1.6-.8 1.6-1.6 0-.5-.2-.8-.5-1.2-.3-.3-.5-.7-.5-1.2 0-.9.7-1.6 1.6-1.6H16a5 5 0 0 0 5-5c0-4-4-7.4-9-7.4zM7.5 12.5h.01M9.5 7.5h.01M14.5 7.5h.01M17 11.5h.01", stroke = 2f)
    val Person = icon("person", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0")
    val Repeat = icon("repeat", "M17 2l3 3-3 3M4 11V9a4 4 0 0 1 4-4h12M7 22l-3-3 3-3M20 13v2a4 4 0 0 1-4 4H4")
    val Clock = icon("clock", "M12 7v5l3 2M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z")
    val Compass = icon("compass", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM15 9l-2 5-4 1 2-5z")
    val Beads = icon(
        "beads",
        "M12 3a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM6 8a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM18 8a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM8 15a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM16 15a2 2 0 1 0 0 4 2 2 0 0 0 0-4z",
    )
    val Wallet = icon("wallet", "M4 7h16v12H4zM4 11h16M8 15h3M16 4H8")
    val Heart = icon("heart", "M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.5-7 10-7 10z")
    val Star = icon("star", "M12 3l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.4 6.8 19.1l1-5.8L3.5 9.2l5.9-.9z")
}
