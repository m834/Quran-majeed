package app.quranmajeed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import app.quranmajeed.data.ArabicText
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.MushafGlyph
import app.quranmajeed.data.MushafLineKind
import app.quranmajeed.data.MushafPageLayout
import app.quranmajeed.data.IpPageLayout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.QuranScript
import app.quranmajeed.ui.theme.AppFonts
import app.quranmajeed.ui.theme.ReaderColors

const val BISMILLAH_UTHMANI = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"
const val BISMILLAH_INDOPAK = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ"

/** Ayah text in a bundled script, ending with that font's ayah-number marker. */
fun ayahText(a: Ayah, script: QuranScript): String = when (script) {
    // DigitalKhatt draws U+06DD followed by Arabic-Indic digits as one numbered ayah sign.
    QuranScript.IndoPak -> a.indopak + " \u06DD" + ArabicText.arabicNumber(a.ayah)
    // The KFGQPC Hafs font turns a run of Arabic-Indic digits into the ayah sign by itself.
    else -> a.text + " " + ArabicText.arabicNumber(a.ayah)
}

fun bismillah(script: QuranScript) = if (script == QuranScript.IndoPak) BISMILLAH_INDOPAK else BISMILLAH_UTHMANI

fun AppFonts.forScript(script: QuranScript): FontFamily = if (script == QuranScript.IndoPak) indopak else quran

/**
 * The tajweed page fonts colour words with fixed colours on black ink. On a dark page this
 * filter turns the ink light and keeps the tajweed hues: invert, then rotate the hue by 180°.
 */
val NightTajweedFilter: ColorMatrix = ColorMatrix(
    floatArrayOf(
        0.574f, -1.430f, -0.144f, 0f, 255f,
        -0.426f, -0.430f, -0.144f, 0f, 255f,
        -0.426f, -1.430f, 0.856f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

/** Draws the content through [matrix] (one offscreen layer). */
fun Modifier.colorMatrix(matrix: ColorMatrix?): Modifier = if (matrix == null) this else drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(matrix) }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        canvas.restore()
    }
}

/** A colour as it comes out of [NightTajweedFilter], so a highlight drawn inside the layer keeps its look. */
fun Color.throughNightFilter(): Color {
    val m = NightTajweedFilter.values
    val r = red * 255; val g = green * 255; val b = blue * 255
    fun ch(i: Int) = ((m[i] * r + m[i + 1] * g + m[i + 2] * b + m[i + 4]) / 255f).coerceIn(0f, 1f)
    return Color(ch(0), ch(5), ch(10), alpha)
}

/** QPC V2 and V4 lines measure 15.4 to 16.9 em; a 17.4 em line box fits every line with air between words. */
private const val LINE_EMS = 17.4f

/**
 * One page of the Madani mushaf, drawn line by line with that page's own font: every line
 * fills the width like the printed page, with the glyphs spread to justify it.
 */
@Composable
fun QcfPage(
    layout: MushafPageLayout,
    pageFont: FontFamily,
    fonts: AppFonts,
    colors: ReaderColors,
    surahNameAr: (Int) -> String,
    selectedAyahId: Int?,
    recitingAyahId: Int?,
    nightTajweed: Boolean,
    onTap: (MushafGlyph) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = if (nightTajweed) NightTajweedFilter else null
    val ink = if (nightTajweed) Color.Black else colors.ink
    val highlight = if (nightTajweed) colors.highlight.throughNightFilter() else colors.highlight
    val opening = layout.page <= 2 // Al-Fatiha and the start of Al-Baqarah sit centred in a frame.
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val lineH = maxHeight / 15
        val em = minOf(maxWidth / LINE_EMS, lineH / 1.75f) * (if (opening) 1.1f else 1f)
        val lineW = minOf(maxWidth, em * LINE_EMS)
        val fontSize = with(LocalDensity.current) { em.toSp() }
        Column(
            Modifier.width(minOf(maxWidth, em * LINE_EMS)).let { if (opening) it else it.fillMaxHeight() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (opening) Arrangement.Center else Arrangement.Top,
        ) {
            layout.lines.forEach { line ->
                Box(Modifier.fillMaxWidth().height(lineH), contentAlignment = Alignment.Center) {
                    when (line.kind) {
                        MushafLineKind.SurahHeader -> SurahFrame(surahNameAr(line.surah), fonts.quran, em, colors)
                        MushafLineKind.Basmala -> Text(
                            BISMILLAH_UTHMANI, Modifier.wrapContentHeight(unbounded = true),
                            fontFamily = fonts.quran, fontSize = fontSize * 0.92f, color = colors.ink, softWrap = false,
                        )
                        MushafLineKind.Text -> Row(
                            Modifier.width(lineW).fillMaxHeight().colorMatrix(filter),
                            horizontalArrangement = if (opening) Arrangement.spacedBy(em * 0.28f, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            line.glyphs.forEach { g ->
                                val on = g.ayahId == selectedAyahId || (selectedAyahId == null && g.ayahId == recitingAyahId)
                                Text(
                                    g.glyph,
                                    Modifier
                                        .fillMaxHeight()
                                        .background(if (on) highlight else Color.Transparent, RoundedCornerShape(4.dp))
                                        .clickable(remember { MutableInteractionSource() }, indication = null) { onTap(g) }
                                        .wrapContentHeight(unbounded = true),
                                    fontFamily = pageFont, fontSize = fontSize, color = ink, softWrap = false, maxLines = 1,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The ornamental band that opens a surah on a mushaf page. */
@Composable
fun SurahFrame(nameAr: String, quranFont: FontFamily, em: Dp, colors: ReaderColors) {
    val fontSize = with(LocalDensity.current) { (em * 0.95f).toSp() }
    Box(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.86f)
            .border(1.dp, colors.gold, RoundedCornerShape(50))
            .padding(2.5.dp)
            .border(0.6.dp, colors.gold.copy(alpha = 0.6f), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(8.dp).rotate(45f).border(1.dp, colors.gold))
            Box(Modifier.size(8.dp).rotate(45f).border(1.dp, colors.gold))
        }
        Text(
            "سُورَةُ $nameAr", Modifier.wrapContentHeight(unbounded = true),
            fontFamily = quranFont, fontSize = fontSize, color = colors.ink, softWrap = false,
        )
    }
}

/** Placeholder while a page font downloads, or a retry when it cannot. */
@Composable
fun PageFontStatus(failed: Boolean, colors: ReaderColors, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (failed) {
            Text("This page needs a one-time download.", color = colors.ink)
            Text("Check your connection.", color = colors.muted, modifier = Modifier.padding(top = 4.dp))
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .background(app.quranmajeed.ui.theme.Palette.Emerald, RoundedCornerShape(20.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) { Text("Try again", color = Color.White) }
        } else {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(28.dp), color = colors.gold, strokeWidth = 2.dp)
        }
    }
}

/**
 * A page of the Indo-Pak mushaf with 13, 15 or 16 lines, drawn in the DigitalKhatt Indo-Pak font.
 * Line breaks follow the printed page; each line is justified by spreading its words.
 */
@Composable
fun IndoPakPageView(
    layout: IpPageLayout,
    fonts: AppFonts,
    colors: ReaderColors,
    surahNameAr: (Int) -> String,
    selectedAyahId: Int?,
    recitingAyahId: Int?,
    onTap: (ayahId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(64)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val lineH = maxHeight / layout.lines
        // Widest line at a reference size decides the page's font size, so every line fits.
        val refSp = 20.sp
        val widest = remember(layout, fonts) {
            layout.rows.filter { it.kind == MushafLineKind.Text && it.words.isNotEmpty() }.maxOfOrNull { row ->
                measurer.measure(
                    row.words.joinToString(" ") { it.text },
                    TextStyle(fontFamily = fonts.indopak, fontSize = refSp), softWrap = false, maxLines = 1,
                ).size.width.toFloat()
            } ?: 1f
        }
        val (fontSize, em, lineW) = with(density) {
            val refPx = refSp.toPx()
            val byWidth = refPx * maxWidth.toPx() / widest * 0.97f
            val byHeight = lineH.toPx() / 1.85f
            val emPx = minOf(byWidth, byHeight)
            Triple(emPx.toSp(), emPx.toDp(), minOf(maxWidth, (widest / refPx * emPx / 0.97f).toDp()))
        }
        Column(Modifier.width(lineW).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            layout.rows.forEach { row ->
                Box(Modifier.fillMaxWidth().height(lineH), contentAlignment = Alignment.Center) {
                    when (row.kind) {
                        MushafLineKind.SurahHeader -> SurahFrame(surahNameAr(row.surah), fonts.quran, em * 0.95f, colors)
                        MushafLineKind.Basmala -> Text(
                            BISMILLAH_INDOPAK, Modifier.wrapContentHeight(unbounded = true),
                            fontFamily = fonts.indopak, fontSize = fontSize, color = colors.ink, softWrap = false,
                        )
                        MushafLineKind.Text -> Row(
                            Modifier.fillMaxWidth().fillMaxHeight(),
                            horizontalArrangement = if (row.centered) Arrangement.spacedBy(em * 0.3f, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.words.forEach { w ->
                                val on = w.ayahId == selectedAyahId || (selectedAyahId == null && w.ayahId == recitingAyahId)
                                Text(
                                    w.text,
                                    Modifier
                                        .fillMaxHeight()
                                        .background(if (on) colors.highlight else Color.Transparent, RoundedCornerShape(4.dp))
                                        .clickable(remember { MutableInteractionSource() }, indication = null) { onTap(w.ayahId) }
                                        .wrapContentHeight(unbounded = true),
                                    fontFamily = fonts.indopak, fontSize = fontSize, color = colors.ink, softWrap = false, maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
