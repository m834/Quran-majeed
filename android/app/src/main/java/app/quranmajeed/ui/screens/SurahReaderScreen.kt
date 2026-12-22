package app.quranmajeed.ui.screens

import kotlinx.coroutines.delay
import app.quranmajeed.ui.components.TrackReadingTime
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.quranmajeed.data.PageFonts
import app.quranmajeed.data.QuranScript
import app.quranmajeed.data.ReaderTheme
import app.quranmajeed.data.pageFontKind
import app.quranmajeed.ui.components.NightTajweedFilter
import app.quranmajeed.ui.components.ayahText
import app.quranmajeed.ui.components.bismillah
import app.quranmajeed.ui.components.colorMatrix
import app.quranmajeed.ui.components.forScript

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.LastRead
import app.quranmajeed.data.Surah
import app.quranmajeed.data.TranslationMode
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.RefBadge
import app.quranmajeed.ui.components.Rtl
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import app.quranmajeed.ui.theme.readerColors
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.distinctUntilChanged

/** Ayah-by-ayah reading with translation, recitation and per-ayah actions. */
@Composable
fun SurahReaderScreen(surahId: Int, startAyah: Int, onBack: () -> Unit, onOpenMushaf: (page: Int) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val settings by app.user.settings.collectAsState()
    val playback by app.player.state.collectAsState()
    val bookmarks by app.user.bookmarks.collectAsState()
    val notes by app.user.notes.collectAsState()
    val surah by produceState<Surah?>(null, surahId) { value = app.quran.surah(surahId) }
    val ayahs by produceState(emptyList<Ayah>(), surahId) { value = app.quran.ayahsOfSurah(surahId) }
    val pageKind = settings.script.pageFontKind
    val glyphs by produceState(emptyMap<Int, List<Pair<Int, String>>>(), surahId, pageKind != null) {
        if (pageKind != null) value = app.quran.mushafGlyphsOfSurah(surahId)
    }
    val colors = readerColors(settings.theme)
    val haze = rememberHazeState()
    val list = rememberLazyListState()
    var showSettings by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<Ayah?>(null) }
    var autoScroll by remember { mutableStateOf(false) }
    TrackReadingTime()
    // An ayah counts as read once it has stayed fully on screen for 8 seconds.
    LaunchedEffect(list, ayahs) {
        var before = emptySet<Any>()
        while (true) {
            delay(8_000)
            val info = list.layoutInfo
            val now = info.visibleItemsInfo
                .filter { it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset }
                .map { it.key }.toSet()
            val stayed = now intersect before
            app.reading.markRead(ayahs.filter { it.id in stayed })
            before = now
        }
    }
    // Auto-scroll: a steady glide, 14 to 68 dp a second; stops at the end of the surah.
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(autoScroll, settings.scrollSpeed) {
        if (!autoScroll) return@LaunchedEffect
        val pxPerSecond = with(density) { (8 + settings.scrollSpeed * 6).dp.toPx() }
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) list.dispatchRawDelta(pxPerSecond * (now - last) / 1_000_000_000f)
                last = now
            }
            if (!list.canScrollForward) { autoScroll = false; break }
        }
    }
    val header = if (surahId == 1 || surahId == 9) 0 else 1 // bismillah row

    // Open at the requested ayah.
    LaunchedEffect(ayahs) {
        if (ayahs.isNotEmpty() && startAyah > 1) list.scrollToItem(startAyah - 1 + header)
    }
    // Remember where the reader is.
    LaunchedEffect(ayahs) {
        if (ayahs.isEmpty()) return@LaunchedEffect
        snapshotFlow { list.firstVisibleItemIndex }.distinctUntilChanged().collect { i ->
            val a = ayahs[(i - header).coerceIn(0, ayahs.lastIndex)]
            app.user.setLastRead(LastRead(a.surah, a.ayah, a.page))
        }
    }
    // Follow the recitation.
    LaunchedEffect(playback.ayah, playback.surah) {
        if (playback.surah == surahId && playback.ayah > 0) list.animateScrollToItem(playback.ayah - 1 + header)
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            StarPattern(Modifier.fillMaxWidth().height(200.dp), color = colors.gold, alpha = 0.14f)
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(AppIcons.Back, "Back", onBack, tint = colors.ink)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(surah?.nameEn ?: "", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                        surah?.let { Text("${it.meaningEn} · ${it.ayahCount} ayahs", fontSize = 12.sp, color = colors.muted) }
                    }
                    IconAction(AppIcons.Book, "Mushaf view", { onOpenMushaf(ayahs.getOrNull(list.firstVisibleItemIndex - header)?.page ?: surah?.firstPage ?: 1) }, tint = colors.ink)
                    IconAction(AppIcons.AutoScroll, if (autoScroll) "Stop auto-scroll" else "Auto-scroll", { autoScroll = !autoScroll },
                        tint = if (autoScroll) Palette.Emerald else colors.ink)
                    IconAction(AppIcons.Settings, "Reading settings", { showSettings = true }, tint = colors.ink)
                }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TranslationMode.English to "English", TranslationMode.Urdu to "Urdu", TranslationMode.Both to "Both", TranslationMode.None to "Arabic only")
                        .forEach { (m, label) -> Pill(label, settings.translation == m, { app.user.updateSettings { it.copy(translation = m) } }) }
                }
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (header == 1) item(key = "bismillah") {
                        Text(
                            bismillah(settings.script), Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            fontFamily = LocalAppFonts.current.forScript(settings.script),
                            fontSize = (settings.arabicSize + 2).sp, textAlign = TextAlign.Center, color = colors.ink,
                        )
                    }
                    items(ayahs, key = { it.id }) { a ->
                        val playing = playback.surah == a.surah && playback.ayah == a.ayah
                        AyahCard(
                            a, colors, settings.arabicSize, settings.translation, playing,
                            script = settings.script, pageKind = pageKind, glyphs = glyphs[a.id],
                            night = settings.theme.isDark,
                            bookmarked = bookmarks.any { it.surah == a.surah && it.ayah == a.ayah },
                            hasNote = notes.any { it.surah == a.surah && it.ayah == a.ayah },
                            onPlay = { surah?.let { app.player.play(it.id, a.ayah, it.ayahCount, settings.reciter) } },
                            onBookmark = { app.user.toggleBookmark(a.surah, a.ayah) },
                            onNote = { noteFor = a },
                            onShare = { shareAyah(context, surah?.nameEn ?: "", a.surah, a.ayah, a.text, a.en) },
                        )
                    }
                }
            }
        }
        if (autoScroll) {
            AutoScrollBar(
                haze, colors, settings.scrollSpeed, "Auto-scroll",
                onSpeed = { v -> app.user.updateSettings { it.copy(scrollSpeed = v) } },
                onStop = { autoScroll = false },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (playback.active) {
            PlayerBar(haze, playback, colors, surah?.nameEn ?: "", Modifier.align(Alignment.BottomCenter))
        }
    }

    if (showSettings) ReaderSettingsSheet(settings, playback.repeatEach) { showSettings = false }
    noteFor?.let { a ->
        NoteDialog(
            "Note · ${a.surah}:${a.ayah}", app.user.note(a.surah, a.ayah)?.text ?: "",
            onSave = { app.user.saveNote(a.surah, a.ayah, it); noteFor = null },
            onDismiss = { noteFor = null },
        )
    }
}

@Composable
private fun AyahCard(
    a: Ayah,
    colors: app.quranmajeed.ui.theme.ReaderColors,
    arabicSize: Float,
    mode: TranslationMode,
    playing: Boolean,
    script: QuranScript,
    pageKind: PageFonts.Kind?,
    glyphs: List<Pair<Int, String>>?,
    night: Boolean,
    bookmarked: Boolean,
    hasNote: Boolean,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onNote: () -> Unit,
    onShare: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (playing) colors.page.copy(alpha = 1f) else colors.page)
            .border(if (playing) 1.5.dp else 1.dp, if (playing) Palette.Emerald else colors.line, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RefBadge("${a.surah}:${a.ayah}")
            Box(Modifier.weight(1f))
            IconAction(AppIcons.PlayOutline, "Play from this ayah", onPlay, tint = colors.ink, size = 40)
            IconAction(
                if (bookmarked) AppIcons.BookmarkFilled else AppIcons.Bookmark,
                if (bookmarked) "Remove bookmark" else "Bookmark", onBookmark,
                tint = if (bookmarked) Palette.Emerald else colors.ink, size = 40,
            )
            IconAction(AppIcons.Note, if (hasNote) "Edit note" else "Add note", onNote, tint = if (hasNote) Palette.Emerald else colors.ink, size = 40)
            IconAction(AppIcons.Share, "Share", onShare, tint = colors.ink, size = 40)
        }
        Rtl {
            val app = LocalApp.current
            // Mushaf scripts: each word in the font of the page it is printed on.
            val pageText by produceState<AnnotatedString?>(null, a.id, pageKind, glyphs) {
                value = null
                if (pageKind == null || glyphs.isNullOrEmpty()) return@produceState
                val families = glyphs.map { it.first }.distinct().associateWith { app.pageFonts.family(pageKind, it) }
                if (families.values.any { it == null }) return@produceState
                value = buildAnnotatedString {
                    glyphs.forEachIndexed { i, (page, g) ->
                        if (i > 0) append(" ")
                        withStyle(SpanStyle(fontFamily = families[page])) { append(g) }
                    }
                }
            }
            val pt = pageText
            if (pt != null) {
                val tajweedNight = night && pageKind == PageFonts.Kind.Tajweed
                Text(
                    pt, Modifier.fillMaxWidth().colorMatrix(if (tajweedNight) NightTajweedFilter else null),
                    fontSize = (arabicSize * 1.05f).sp, lineHeight = (arabicSize * 2.1f).sp,
                    color = if (tajweedNight) Color.Black else colors.ink, textAlign = TextAlign.Start,
                )
            } else {
                Text(
                    ayahText(a, script), Modifier.fillMaxWidth(), fontFamily = LocalAppFonts.current.forScript(script),
                    fontSize = arabicSize.sp, lineHeight = (arabicSize * 1.9f).sp, color = colors.ink, textAlign = TextAlign.Start,
                )
            }
        }
        if (mode == TranslationMode.English || mode == TranslationMode.Both) {
            Text(a.en, fontSize = 15.sp, lineHeight = 23.sp, color = colors.ink.copy(alpha = 0.86f))
        }
        if (mode == TranslationMode.Urdu || mode == TranslationMode.Both) {
            Rtl {
                Text(
                    a.ur, Modifier.fillMaxWidth(), fontFamily = LocalAppFonts.current.urdu,
                    fontSize = 16.sp, lineHeight = 36.sp, color = colors.ink.copy(alpha = 0.86f), textAlign = TextAlign.Start,
                )
            }
        }
    }
}
