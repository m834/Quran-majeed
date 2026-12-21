package app.quranmajeed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.ArabicText
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.LastRead
import app.quranmajeed.data.QuranRepository
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Rtl
import app.quranmajeed.ui.components.glass
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import app.quranmajeed.ui.theme.ReaderColors
import app.quranmajeed.ui.theme.readerColors
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.distinctUntilChanged

private const val BISMILLAH = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"

/**
 * Page-by-page mushaf, swiped right-to-left like a printed Quran. Text flows from the
 * bundled database; exact 15-line page layouts from QUL come in a later step.
 */
@Composable
fun MushafScreen(startPage: Int, onBack: () -> Unit, onOpenTranslation: (surah: Int, ayah: Int) -> Unit) {
    val app = LocalApp.current
    val settings by app.user.settings.collectAsState()
    val playback by app.player.state.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val colors = readerColors(settings.theme)
    val haze = rememberHazeState()
    val pager = rememberPagerState(initialPage = startPage - 1) { QuranRepository.PAGE_COUNT }
    var selected by remember { mutableStateOf<Ayah?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var firstOnPage by remember { mutableStateOf<Ayah?>(null) }

    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { p ->
            selected = null
            app.quran.ayahsOfPage(p + 1).firstOrNull()?.let {
                firstOnPage = it
                app.user.setLastRead(LastRead(it.surah, it.ayah, it.page))
            }
        }
    }
    val title = firstOnPage?.let { a -> surahs.getOrNull(a.surah - 1)?.nameEn } ?: ""

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().hazeSource(haze).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onBack, tint = colors.ink)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    firstOnPage?.let { Text("Juz ${it.juz} · Page ${pager.currentPage + 1}", fontSize = 12.sp, color = colors.muted) }
                }
                IconAction(AppIcons.Lines, "Translation view", {
                    val a = selected ?: firstOnPage
                    if (a != null) onOpenTranslation(a.surah, a.ayah)
                }, tint = colors.ink)
                IconAction(AppIcons.Settings, "Reading settings", { showSettings = true }, tint = colors.ink)
            }
            Rtl {
                HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { it }) { index ->
                    Rtl {
                        MushafPage(
                            page = index + 1, colors = colors, size = settings.arabicSize, surahs = surahs,
                            selectedId = selected?.id,
                            reciting = playback.takeIf { it.active }?.let { it.surah to it.ayah },
                            onSelect = { selected = if (selected?.id == it.id) null else it },
                        )
                    }
                }
            }
        }

        val sel = selected
        when {
            sel != null -> AyahActionBar(
                haze, colors, sel,
                bookmarked = app.user.isBookmarked(sel.surah, sel.ayah),
                onPlay = {
                    val s = surahs[sel.surah - 1]
                    app.player.play(s.id, sel.ayah, s.ayahCount, settings.reciter)
                    selected = null
                },
                onBookmark = { app.user.toggleBookmark(sel.surah, sel.ayah); selected = null },
                onTranslation = { onOpenTranslation(sel.surah, sel.ayah) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            playback.active -> PlayerBar(haze, playback, colors, surahs.getOrNull(playback.surah - 1)?.nameEn ?: "", Modifier.align(Alignment.BottomCenter))
        }
    }
    if (showSettings) ReaderSettingsSheet(settings, playback.repeatEach) { showSettings = false }
}

/** One mushaf page. Highlights the tapped ayah, or the one being recited. */
@Composable
private fun MushafPage(
    page: Int,
    colors: ReaderColors,
    size: Float,
    surahs: List<Surah>,
    selectedId: Int?,
    reciting: Pair<Int, Int>?,
    onSelect: (Ayah) -> Unit,
) {
    val app = LocalApp.current
    val ayahs by produceState(emptyList<Ayah>(), page) { value = app.quran.ayahsOfPage(page) }
    val fonts = LocalAppFonts.current
    // Split the page wherever a new surah starts.
    val blocks = remember(ayahs) {
        buildList<List<Ayah>> {
            var cur = mutableListOf<Ayah>()
            for (a in ayahs) {
                if (a.ayah == 1 && cur.isNotEmpty()) { add(cur); cur = mutableListOf() }
                cur.add(a)
            }
            if (cur.isNotEmpty()) add(cur)
        }
    }

    Box(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp)) {
        Box(Modifier.fillMaxSize().border(1.5.dp, colors.gold, RoundedCornerShape(6.dp)).padding(5.dp)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .border(0.75.dp, colors.gold, RoundedCornerShape(3.dp))
                    .background(colors.page)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                blocks.forEach { block ->
                    val first = block.first()
                    if (first.ayah == 1 && surahs.isNotEmpty()) {
                        SurahHeader(surahs[first.surah - 1], colors)
                        if (first.surah != 1 && first.surah != 9) {
                            Text(BISMILLAH, fontFamily = fonts.quran, fontSize = size.sp, color = colors.ink, textAlign = TextAlign.Center)
                        }
                    }
                    val text = buildAnnotatedString {
                        block.forEach { a ->
                            val on = selectedId == a.id || (selectedId == null && reciting == (a.surah to a.ayah))
                            withLink(LinkAnnotation.Clickable("ayah-${a.id}", TextLinkStyles(SpanStyle(color = colors.ink, textDecoration = TextDecoration.None))) { onSelect(a) }) {
                                withStyle(SpanStyle(background = if (on) colors.highlight else androidx.compose.ui.graphics.Color.Transparent)) {
                                    append(a.text)
                                    append(" \u06DD")
                                    append(ArabicText.arabicNumber(a.ayah))
                                }
                            }
                            append(" ")
                        }
                    }
                    Text(
                        text, Modifier.fillMaxWidth(), fontFamily = fonts.quran, fontSize = size.sp,
                        lineHeight = (size * 2.05f).sp, color = colors.ink, textAlign = TextAlign.Justify,
                    )
                }
                Text(page.toString(), fontSize = 13.sp, color = colors.muted)
            }
        }
    }
}

@Composable
private fun SurahHeader(surah: Surah, colors: ReaderColors) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .border(1.dp, colors.gold, RoundedCornerShape(23.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(10.dp).rotate(45f).border(1.dp, colors.gold))
            Box(Modifier.size(10.dp).rotate(45f).border(1.dp, colors.gold))
        }
        Text("سُورَةُ ${surah.nameAr}", fontFamily = LocalAppFonts.current.quran, fontSize = 22.sp, color = colors.ink)
    }
}

@Composable
private fun AyahActionBar(
    haze: dev.chrisbanes.haze.HazeState,
    colors: ReaderColors,
    ayah: Ayah,
    bookmarked: Boolean,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onTranslation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(64.dp)
            .glass(haze, RoundedCornerShape(32.dp), tint = colors.glass, edge = colors.glassEdge)
            .padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Ayah ${ayah.surah}:${ayah.ayah}", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
        IconAction(AppIcons.PlayOutline, "Play from here", onPlay, tint = colors.ink)
        IconAction(
            if (bookmarked) AppIcons.BookmarkFilled else AppIcons.Bookmark, if (bookmarked) "Remove bookmark" else "Bookmark",
            onBookmark, tint = if (bookmarked) Palette.Emerald else colors.ink,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Palette.Emerald)
                .clickable(onClick = onTranslation)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) { Text("Translation", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}
