package app.quranmajeed.ui.screens

import app.quranmajeed.ui.components.TrackReadingTime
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
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.MushafGlyph
import app.quranmajeed.data.MushafPageLayout
import app.quranmajeed.data.IpPageLayout
import app.quranmajeed.ui.components.IndoPakPageView
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import app.quranmajeed.data.PageFonts
import app.quranmajeed.data.QuranScript
import app.quranmajeed.data.ReaderTheme
import app.quranmajeed.data.pageFontKind
import app.quranmajeed.ui.components.PageFontStatus
import app.quranmajeed.ui.components.QcfPage
import app.quranmajeed.ui.components.ayahText
import app.quranmajeed.ui.components.bismillah
import app.quranmajeed.ui.components.forScript
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.launch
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

/**
 * Page-by-page mushaf, swiped right-to-left like a printed Quran. The Mushaf and Mushaf Tajweed
 * scripts draw the exact 15-line Madani page with its own font; Uthmani and Indo-Pak flow the
 * text of the page in the bundled fonts.
 */
@Composable
fun MushafScreen(startPage: Int, onBack: () -> Unit, onOpenTranslation: (surah: Int, ayah: Int) -> Unit) {
    val app = LocalApp.current
    val settings by app.user.settings.collectAsState()
    val playback by app.player.state.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val colors = readerColors(settings.theme)
    val haze = rememberHazeState()
    var selected by remember { mutableStateOf<Ayah?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var firstOnPage by remember { mutableStateOf<Ayah?>(null) }
    var autoTurn by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val pageKind = settings.script.pageFontKind
    // Indo-Pak pages have their own numbering; keep the reader on the same ayah when the layout changes.
    val ipLines = if (settings.script == QuranScript.IndoPak) settings.indopakLines else 0
    var anchorId by rememberSaveable { mutableIntStateOf(0) }
    val pagerOrNull by produceState<PagerState?>(null, ipLines) {
        value = null
        val anchor = anchorId.takeIf { it > 0 } ?: app.quran.firstAyahOnPage(0, startPage)?.id ?: 1
        val count = app.quran.pageCount(ipLines)
        val start = app.quran.pageOfAyah(ipLines, anchor)
        value = PagerState(currentPage = (start - 1).coerceIn(0, count - 1)) { count }
    }
    val pager = pagerOrNull
    val scrollMode = settings.pageScroll
    // Scroll mode shows the same pages top to bottom; the list follows the pager's page when the mode changes.
    val list = remember(pager) { LazyListState(pager?.currentPage ?: 0) }
    LaunchedEffect(scrollMode, pager) {
        if (pager == null) return@LaunchedEffect
        if (scrollMode) list.scrollToItem(pager.currentPage) else pager.scrollToPage(list.firstVisibleItemIndex)
    }
    val currentPage = when {
        pager == null -> 0
        scrollMode -> list.firstVisibleItemIndex
        else -> pager.currentPage
    }
    LaunchedEffect(pager, pageKind, scrollMode) {
        if (pager == null) return@LaunchedEffect
        snapshotFlow { if (scrollMode) list.firstVisibleItemIndex else pager.currentPage }.distinctUntilChanged().collect { p ->
            selected = null
            if (pageKind != null && ipLines == 0) scope.launch { app.pageFonts.prefetch(pageKind, p + 1) }
            app.quran.firstAyahOnPage(ipLines, p + 1)?.let {
                firstOnPage = it
                anchorId = it.id
                app.user.setLastRead(LastRead(it.surah, it.ayah, it.page))
            }
        }
    }
    TrackReadingTime()
    // A page counts as read after 20 seconds on it.
    LaunchedEffect(currentPage, ipLines, pager != null) {
        if (pager == null) return@LaunchedEffect
        delay(20_000)
        app.reading.markRead(app.quran.ayahsOnPage(ipLines, currentPage + 1))
    }
    // Auto-scroll: in Scroll mode a steady glide (about a page a minute at speed 3);
    // in Book mode a page turn every 20 s (fastest) to about 2 min (slowest).
    val density = LocalDensity.current
    LaunchedEffect(autoTurn, settings.scrollSpeed, pager, scrollMode) {
        if (!autoTurn || pager == null) return@LaunchedEffect
        if (scrollMode) {
            val pxPerSecond = with(density) { (2 + settings.scrollSpeed * 3).dp.toPx() }
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) list.dispatchRawDelta(pxPerSecond * (now - last) / 1_000_000_000f)
                    last = now
                }
                if (!list.canScrollForward) { autoTurn = false; break }
            }
            return@LaunchedEffect
        }
        while (true) {
            delay((150 - settings.scrollSpeed * 13) * 1000L)
            if (pager.currentPage >= pager.pageCount - 1) { autoTurn = false; break }
            pager.animateScrollToPage(pager.currentPage + 1)
        }
    }
    val title = firstOnPage?.let { a -> surahs.getOrNull(a.surah - 1)?.nameEn } ?: ""

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().hazeSource(haze).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onBack, tint = colors.ink)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    firstOnPage?.let {
                        val lines = if (ipLines > 0) " · $ipLines lines" else ""
                        Text("Juz ${it.juz} · Page ${currentPage + 1}$lines", fontSize = 12.sp, color = colors.muted)
                    }
                }
                IconAction(AppIcons.Lines, "Translation view", {
                    val a = selected ?: firstOnPage
                    if (a != null) onOpenTranslation(a.surah, a.ayah)
                }, tint = colors.ink)
                IconAction(AppIcons.AutoScroll, if (autoTurn) "Stop auto-scroll" else if (scrollMode) "Auto-scroll" else "Turn pages automatically", { autoTurn = !autoTurn },
                    tint = if (autoTurn) Palette.Emerald else colors.ink)
                IconAction(AppIcons.Settings, "Reading settings", { showSettings = true }, tint = colors.ink)
            }
            val page: @Composable (Int) -> Unit = { index ->
                val reciting = playback.takeIf { it.active }?.let { it.surah to it.ayah }
                if (ipLines > 0) {
                    IndoPakPage(
                        lines = ipLines, page = index + 1, colors = colors, surahs = surahs,
                        selectedId = selected?.id, reciting = reciting,
                        onSelect = { id ->
                            if (selected?.id == id) selected = null
                            else scope.launch { selected = app.quran.ayahById(id) }
                        },
                    )
                } else if (pageKind != null) {
                    ExactPage(
                        page = index + 1, kind = pageKind, colors = colors, surahs = surahs,
                        selectedId = selected?.id, reciting = reciting,
                        nightTajweed = pageKind == PageFonts.Kind.Tajweed && settings.theme.isDark,
                        onSelect = { g ->
                            if (selected?.id == g.ayahId) selected = null
                            else scope.launch { selected = app.quran.ayah(g.surah, g.ayah) }
                        },
                    )
                } else {
                    MushafPage(
                        page = index + 1, colors = colors, size = settings.arabicSize, surahs = surahs,
                        script = settings.script,
                        selectedId = selected?.id,
                        reciting = reciting,
                        onSelect = { selected = if (selected?.id == it.id) null else it },
                    )
                }
            }
            if (pager == null) Box(Modifier.weight(1f))
            else if (scrollMode) BoxWithConstraints(Modifier.weight(1f)) {
                val pageHeight = maxHeight * 0.94f
                CompositionLocalProvider(LocalPageBottomPadding provides 6.dp) {
                    LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                        items(pager.pageCount, key = { ipLines * 1000 + it }) { index ->
                            Box(Modifier.fillMaxWidth().height(pageHeight)) { Rtl { page(index) } }
                        }
                    }
                }
            } else Rtl {
                HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { ipLines * 1000 + it }) { index ->
                    Rtl { page(index) }
                }
            }
        }

        val sel = selected
        when {
            autoTurn && sel == null -> AutoScrollBar(
                haze, colors, settings.scrollSpeed, if (scrollMode) "Auto-scroll" else "Turning pages",
                onSpeed = { v -> app.user.updateSettings { it.copy(scrollSpeed = v) } },
                onStop = { autoTurn = false },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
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

/** Room under a page: the floating bars in Book mode, a small gap between pages in Scroll mode. */
private val LocalPageBottomPadding = compositionLocalOf { 92.dp }

/** A 13, 15 or 16 line Indo-Pak page, framed like the printed mushaf. */
@Composable
private fun IndoPakPage(
    lines: Int,
    page: Int,
    colors: ReaderColors,
    surahs: List<Surah>,
    selectedId: Int?,
    reciting: Pair<Int, Int>?,
    onSelect: (Int) -> Unit,
) {
    val app = LocalApp.current
    val layout by produceState<IpPageLayout?>(null, lines, page) { value = app.quran.indoPakPage(lines, page) }
    val recitingId by produceState<Int?>(null, reciting) { value = reciting?.let { (s, a) -> app.quran.ayah(s, a)?.id } }
    PageFrame(colors, page) {
        layout?.let {
            IndoPakPageView(
                it, LocalAppFonts.current, colors,
                surahNameAr = { s -> surahs.getOrNull(s - 1)?.nameAr ?: "" },
                selectedAyahId = selectedId, recitingAyahId = recitingId, onTap = onSelect,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** A page drawn with the King Fahd Complex font of that page, in the frame of the printed mushaf. */
@Composable
private fun ExactPage(
    page: Int,
    kind: PageFonts.Kind,
    colors: ReaderColors,
    surahs: List<Surah>,
    selectedId: Int?,
    reciting: Pair<Int, Int>?,
    nightTajweed: Boolean,
    onSelect: (MushafGlyph) -> Unit,
) {
    val app = LocalApp.current
    var attempt by remember { mutableIntStateOf(0) }
    val layout by produceState<MushafPageLayout?>(null, page) { value = app.quran.mushafPage(page) }
    val font by produceState<Result<FontFamily>?>(null, page, kind, attempt) {
        value = null
        value = app.pageFonts.family(kind, page)?.let { Result.success(it) } ?: Result.failure(IllegalStateException())
    }
    val recitingId = remember(layout, reciting) {
        reciting?.let { (s, a) -> layout?.lines?.firstNotNullOfOrNull { l -> l.glyphs.firstOrNull { it.surah == s && it.ayah == a }?.ayahId } }
    }
    PageFrame(colors, page) {
        val l = layout
        val f = font?.getOrNull()
        if (l != null && f != null) {
            QcfPage(
                l, f, LocalAppFonts.current, colors,
                surahNameAr = { surahs.getOrNull(it - 1)?.nameAr ?: "" },
                selectedAyahId = selectedId, recitingAyahId = recitingId, nightTajweed = nightTajweed,
                onTap = onSelect, modifier = Modifier.fillMaxSize(),
            )
        } else {
            PageFontStatus(failed = font?.isFailure == true, colors = colors, onRetry = { attempt++ })
        }
    }
}

/** The double gold rule around a page, with the page number below. */
@Composable
private fun PageFrame(colors: ReaderColors, page: Int, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = LocalPageBottomPadding.current),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().border(1.5.dp, colors.gold, RoundedCornerShape(6.dp)).padding(4.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(0.75.dp, colors.gold, RoundedCornerShape(3.dp))
                    .background(colors.page)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) { content() }
        }
        Text(page.toString(), Modifier.padding(top = 4.dp), fontSize = 12.sp, color = colors.muted)
    }
}

/** One mushaf page in flowing text. Highlights the tapped ayah, or the one being recited. */
@Composable
private fun MushafPage(
    page: Int,
    colors: ReaderColors,
    size: Float,
    surahs: List<Surah>,
    script: QuranScript,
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
                            Text(bismillah(script), fontFamily = fonts.forScript(script), fontSize = size.sp, color = colors.ink, textAlign = TextAlign.Center)
                        }
                    }
                    val text = buildAnnotatedString {
                        block.forEach { a ->
                            val on = selectedId == a.id || (selectedId == null && reciting == (a.surah to a.ayah))
                            withLink(LinkAnnotation.Clickable("ayah-${a.id}", TextLinkStyles(SpanStyle(color = colors.ink, textDecoration = TextDecoration.None))) { onSelect(a) }) {
                                withStyle(SpanStyle(background = if (on) colors.highlight else androidx.compose.ui.graphics.Color.Transparent)) {
                                    append(ayahText(a, script))
                                }
                            }
                            append(" ")
                        }
                    }
                    Text(
                        text, Modifier.fillMaxWidth(), fontFamily = fonts.forScript(script), fontSize = size.sp,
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
