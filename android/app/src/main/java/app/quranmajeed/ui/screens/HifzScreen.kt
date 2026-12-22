package app.quranmajeed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.Grade
import app.quranmajeed.data.HifzPart
import app.quranmajeed.data.HifzToday
import app.quranmajeed.data.Passage
import app.quranmajeed.data.QuranScript
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.Segmented
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.components.ayahText
import app.quranmajeed.ui.components.forScript
import app.quranmajeed.ui.components.glass
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private fun Passage.ref(surahs: List<Surah>): String {
    val name = surahs.getOrNull(surah - 1)?.nameEn ?: "Surah $surah"
    return if (fromAyah == toAyah) "$name $fromAyah" else "$name $fromAyah–$toAyah"
}

/** Quran home card: today's hifz lesson at a glance. */
@Composable
fun HifzCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val h by app.hifz.state.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    LaunchedEffect(Unit) { app.hifz.refresh() }
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape)
            .clickable(role = Role.Button, onClickLabel = "Open hifz", onClick = onOpen).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Palette.EmeraldTint), contentAlignment = Alignment.Center) {
            Text("حفظ", fontFamily = LocalAppFonts.current.quran, fontSize = 20.sp, color = Palette.Emerald)
        }
        Column(Modifier.weight(1f)) {
            Text("Hifz", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val left = h.sabqi.count { it.key !in h.doneToday } + h.manzil.count { it.key !in h.doneToday }
            val text = when {
                h.plan == null && h.memorised == 0 -> "Memorise with a daily plan: new lesson and revision"
                h.sabaq != null && h.sabaq!!.key !in h.doneToday -> "Today: ${h.sabaq!!.ref(surahs)}" + if (left > 0) " · $left to revise" else ""
                left > 0 -> "$left passages to revise today"
                else -> "Today's hifz is done"
            }
            Text(text, fontSize = 13.sp, color = Palette.Muted)
        }
        Icon(AppIcons.Arrow, null, tint = Palette.Emerald, modifier = Modifier.size(18.dp))
    }
}

/** A choice of what to memorise when starting a plan. */
private data class Target(val label: String, val firstSurah: Int, val lastSurah: Int, val lastSurahFirst: Boolean = false)

private val targets = listOf(
    Target("Juz 30, short surahs first", 78, 114, lastSurahFirst = true),
    Target("Juz 30 in order", 78, 114),
    Target("Juz 29", 67, 77),
    Target("Al-Mulk", 67, 67),
    Target("Al-Kahf", 18, 18),
    Target("Yasin", 36, 36),
    Target("Al-Baqarah", 2, 2),
    Target("Whole Quran", 1, 114),
)

/** Hifz home: today's sabaq, sabqi and manzil, overall progress, and the plan. */
@Composable
fun HifzScreen(onBack: () -> Unit, onPractise: (Passage) -> Unit, onTest: () -> Unit = {}) {
    val app = LocalApp.current
    val h by app.hifz.state.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { app.hifz.refresh() }
    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        StarPattern(Modifier.fillMaxWidth().height(260.dp))
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onBack, Modifier.padding(end = 4.dp))
                Column {
                    Text("Hifz", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    h.plan?.let { Text("${it.name} · ${it.perDay} new ayahs a day", fontSize = 13.sp, color = Palette.Muted) }
                }
            }
            TestCard(onTest)
            if (h.plan == null) PlanSetup(surahs, hasMemorised = h.memorised > 0) { t, perDay ->
                scope.launch {
                    val first = app.quran.ayah(t.firstSurah, 1)!!.id
                    val last = app.quran.ayah(t.lastSurah, surahs[t.lastSurah - 1].ayahCount)!!.id
                    app.hifz.startPlan(t.label, first, last, perDay, t.lastSurahFirst)
                }
            } else {
                ProgressCard(h)
            }
            if (h.plan != null || h.sabqi.isNotEmpty() || h.manzil.isNotEmpty()) {
                h.sabaq?.let { p ->
                    PartCard(HifzPart.Sabaq) {
                        PassageRow(p, surahs, done = p.key in h.doneToday, onPractise = { onPractise(p) }) {
                            Pill("I've memorised it", true, { scope.launch { app.hifz.learn(p) } })
                        }
                    }
                }
                if (h.plan != null && h.sabaq == null) {
                    PartCard(HifzPart.Sabaq) { Text("Your plan is complete. Alhamdulillah.", fontSize = 14.sp) }
                }
                PartCard(HifzPart.Sabqi) {
                    if (h.sabqi.isEmpty()) Text("Nothing due. Ayahs come back here the day after you learn them.", fontSize = 13.sp, color = Palette.Muted)
                    h.sabqi.forEach { p -> GradedRow(p, surahs, h, onPractise) }
                }
                PartCard(HifzPart.Manzil) {
                    if (h.manzil.isEmpty()) Text("Nothing due. Ayahs move here 30 days after you learn them.", fontSize = 13.sp, color = Palette.Muted)
                    h.manzil.forEach { p -> GradedRow(p, surahs, h, onPractise) }
                }
            }
            h.plan?.let { plan ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New ayahs a day", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5, 7, 10, 15).forEach { n -> Pill("$n", plan.perDay == n, { scope.launch { app.hifz.setPace(n) } }) }
                        Pill("End plan", false, { scope.launch { app.hifz.endPlan() } })
                    }
                }
            }
        }
    }
}

@Composable
private fun TestCard(onTest: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape)
            .clickable(role = Role.Button, onClick = onTest).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF3E7C9)), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Check, null, tint = Color(0xFF7A5A14), modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Test yourself", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("10 questions: continue the ayah, what comes next, order, which surah", fontSize = 12.sp, color = Palette.Muted)
        }
        Icon(AppIcons.Arrow, null, tint = Palette.Emerald, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PlanSetup(surahs: List<Surah>, hasMemorised: Boolean, onStart: (Target, Int) -> Unit) {
    var target by remember { mutableIntStateOf(0) }
    var perDay by remember { mutableIntStateOf(5) }
    var chooseSurah by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf<Target?>(null) }
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (hasMemorised) "Start a new plan" else "Start memorising", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "Each day brings a new lesson (sabaq), revision of what you learned this month (sabqi) and of older parts (manzil).",
            fontSize = 13.sp, color = Palette.Muted,
        )
        Text("What will you memorise?", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
        val all = targets + listOfNotNull(custom)
        all.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t -> Pill(t.label, all.indexOf(t) == target, { target = all.indexOf(t) }) }
            }
        }
        Pill("Choose a surah…", false, { chooseSurah = true })
        Text("New ayahs a day", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 3, 5, 7, 10, 15).forEach { n -> Pill("$n", perDay == n, { perDay = n }) }
        }
        val t = all[target.coerceAtMost(all.size - 1)]
        if (surahs.isNotEmpty()) {
            val ayahs = (t.firstSurah..t.lastSurah).sumOf { surahs[it - 1].ayahCount }
            Text("$ayahs ayahs · about ${(ayahs + perDay - 1) / perDay} days", fontSize = 12.sp, color = Palette.Muted)
        }
        Pill("Start plan", true, { onStart(t, perDay) })
    }
    if (chooseSurah) {
        AlertDialog(
            onDismissRequest = { chooseSurah = false },
            confirmButton = { TextButton({ chooseSurah = false }) { Text("Close") } },
            title = { Text("Choose a surah") },
            containerColor = Palette.Page,
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(surahs, key = { it.id }) { s ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                custom = Target(s.nameEn, s.id, s.id)
                                target = targets.size
                                chooseSurah = false
                            }.padding(vertical = 10.dp),
                        ) {
                            Text("${s.id}. ${s.nameEn}", Modifier.weight(1f), fontSize = 14.sp)
                            Text("${s.ayahCount} ayahs", fontSize = 12.sp, color = Palette.Muted)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ProgressCard(h: HifzToday) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Emerald).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Memorised", fontSize = 13.sp, color = Palette.EmeraldOnDark)
            Text("${h.memorised} of ${h.total} ayahs", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(h.fraction).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Cream))
            }
            h.plan?.let { p ->
                val left = h.total - h.memorised
                Text(
                    if (left == 0) "Plan complete" else "About ${(left + p.perDay - 1) / p.perDay} days to go at ${p.perDay} a day",
                    fontSize = 12.sp, color = Palette.EmeraldOnDark,
                )
            }
        }
    }
}

@Composable
private fun PartCard(part: HifzPart, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(part.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(part.about, fontSize = 12.sp, color = Palette.Muted)
            }
            Text(part.arabic, fontFamily = LocalAppFonts.current.urdu, fontSize = 18.sp, color = Palette.Gold)
        }
        content()
    }
}

@Composable
private fun PassageRow(p: Passage, surahs: List<Surah>, done: Boolean, onPractise: () -> Unit, actions: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (done) {
                Box(Modifier.padding(end = 10.dp).size(22.dp).clip(CircleShape).background(Palette.Emerald), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(p.ref(surahs), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (done) Palette.Muted else Palette.Ink)
                Text("${p.ayahIds.size} ayahs", fontSize = 12.sp, color = Palette.Muted)
            }
            Pill("Practise", false, onPractise)
        }
        if (!done) actions()
    }
}

@Composable
private fun GradedRow(p: Passage, surahs: List<Surah>, h: HifzToday, onPractise: (Passage) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    PassageRow(p, surahs, done = p.key in h.doneToday, onPractise = { onPractise(p) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Grade.entries.forEach { g -> Pill(g.label, false, { scope.launch { app.hifz.grade(p, g) } }) }
        }
    }
}

/** How much of the text shows while practising. */
private enum class HideMode(val label: String) { Show("Show"), FirstLetters("First letters"), Hidden("Hidden") }

/** First letter of each word, with its vowel marks, so the reader recalls the rest. */
fun firstLetters(text: String): String = text.split(' ').joinToString("  ") { word ->
    val i = word.indexOfFirst { Character.getType(it) == Character.OTHER_LETTER.toInt() }
    if (i < 0) word else buildString {
        append(word[i])
        var j = i + 1
        while (j < word.length && Character.getType(word[j]) == Character.NON_SPACING_MARK.toInt()) { append(word[j]); j++ }
    }
}

/**
 * Practise one passage: listen on a loop with each ayah repeated, hide the text or show only first
 * letters to test recall (tap an ayah to peek), then mark it learned or grade the revision.
 */
@Composable
fun HifzSessionScreen(part: HifzPart, surah: Int, fromAyah: Int, toAyah: Int, onDone: () -> Unit, startHidden: Int = 0) {
    val app = LocalApp.current
    val settings by app.user.settings.collectAsState()
    val playback by app.player.state.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val ayahs by produceState(emptyList<Ayah>(), surah, fromAyah, toAyah) {
        value = app.quran.ayahsOfSurah(surah).filter { it.ayah in fromAyah..toAyah }
    }
    val script = if (settings.script == QuranScript.IndoPak) QuranScript.IndoPak else QuranScript.Uthmani
    var mode by remember { mutableIntStateOf(startHidden) }
    val peek = remember { mutableStateMapOf<Int, Boolean>() }
    var repeat by remember { mutableIntStateOf(3) }
    val scope = rememberCoroutineScope()
    val haze = rememberHazeState()
    val playingHere = playback.active && playback.loop && playback.surah == surah && playback.firstAyah == fromAyah
    DisposableEffect(Unit) { onDispose { if (app.player.state.value.loop) app.player.stop() } }
    val passage = Passage(part, surah, fromAyah, toAyah, ayahs.map { it.id })
    val title = surahs.getOrNull(surah - 1)?.let { if (fromAyah == toAyah) "${it.nameEn} $fromAyah" else "${it.nameEn} $fromAyah–$toAyah" } ?: ""

    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        Column(Modifier.fillMaxSize().hazeSource(haze).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onDone)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("${part.title} · ${part.about}", fontSize = 12.sp, color = Palette.Muted)
                }
                Box(Modifier.size(44.dp))
            }
            Segmented(HideMode.entries.map { it.label }, mode, { mode = it; peek.clear() }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 200.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ayahs, key = { it.id }) { a ->
                    val shown = HideMode.entries[mode] == HideMode.Show || peek[a.id] == true
                    val reciting = playingHere && playback.ayah == a.ayah
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(shape)
                            .background(if (reciting) Palette.EmeraldTint else Palette.Page)
                            .border(1.dp, if (reciting) Palette.Emerald.copy(alpha = 0.4f) else Palette.Line, shape)
                            .clickable(enabled = HideMode.entries[mode] != HideMode.Show, onClickLabel = "Peek") { peek[a.id] = !(peek[a.id] ?: false) }
                            .padding(16.dp),
                    ) {
                        Text("${a.ayah}", fontSize = 12.sp, color = Palette.Muted, fontWeight = FontWeight.SemiBold)
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Rtl) {
                            when {
                                shown -> Text(
                                    ayahText(a, script), Modifier.fillMaxWidth(), fontFamily = LocalAppFonts.current.forScript(script),
                                    fontSize = settings.arabicSize.sp, lineHeight = (settings.arabicSize * 1.9f).sp,
                                )
                                HideMode.entries[mode] == HideMode.FirstLetters -> Text(
                                    firstLetters(if (script == QuranScript.IndoPak) a.indopak else a.text), Modifier.fillMaxWidth(),
                                    fontFamily = LocalAppFonts.current.forScript(script), fontSize = settings.arabicSize.sp,
                                    lineHeight = (settings.arabicSize * 1.9f).sp, color = Palette.InkSoft,
                                )
                                else -> Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val lines = (a.text.length / 45).coerceIn(1, 6)
                                    repeat(lines) { i ->
                                        Box(Modifier.fillMaxWidth(if (i == lines - 1) 0.55f else 1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(Palette.Sand))
                                    }
                                    Text("Tap to peek", fontSize = 12.sp, color = Palette.Muted, textAlign = TextAlign.Start)
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth()
                .glass(haze, RoundedCornerShape(28.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Palette.Emerald).clickable(role = Role.Button, onClickLabel = if (playingHere && playback.playing) "Pause" else "Play on a loop") {
                        if (playingHere) app.player.toggle()
                        else app.player.playRange(surah, fromAyah, toAyah, settings.reciter, repeat, loop = true)
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (playingHere && playback.playing) AppIcons.Pause else AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                Column(Modifier.weight(1f)) {
                    Text("Listen", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Each ayah $repeat×", fontSize = 12.sp, color = Palette.Muted)
                }
                listOf(1, 3, 5, 10).forEach { n ->
                    Pill("$n×", repeat == n, {
                        repeat = n
                        if (playingHere) app.player.setRepeat(n)
                    })
                }
            }
            if (part == HifzPart.Sabaq) {
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Palette.Emerald)
                        .clickable(role = Role.Button) { scope.launch { app.hifz.learn(passage); onDone() } },
                    contentAlignment = Alignment.Center,
                ) { Text("I've memorised it", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How did it go?", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterVertically).weight(1f))
                    Grade.entries.forEach { g -> Pill(g.label, g == Grade.Good, { scope.launch { app.hifz.grade(passage, g); onDone() } }) }
                }
            }
        }
    }
}
