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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Ayah
import app.quranmajeed.data.Question
import app.quranmajeed.data.QuizMaker
import app.quranmajeed.data.QuranScript
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.ayahText
import app.quranmajeed.ui.components.forScript
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import kotlin.random.Random

private val Right = Color(0xFF2E7D4F)
private val Wrong = Color(0xFFB3412F)

/** The questions for a test: from memorised ayahs, or the last 22 surahs when nothing is memorised yet. */
private data class Quiz(val questions: List<Question>, val surahs: List<Surah>, val fromMemorised: Boolean)

/**
 * Self-test, like a teacher's spot check: continue the ayah, pick what comes next, put ayahs in
 * order, name the surah. Ten questions, then a score.
 */
@Composable
fun QuizScreen(onBack: () -> Unit, seed: Long = System.nanoTime(), startAt: Int = 0) {
    val app = LocalApp.current
    var round by remember { mutableIntStateOf(0) }
    val quiz by produceState<Quiz?>(null, round) {
        val surahs = app.quran.surahs()
        val ids = app.hifz.memorisedIds().toSet()
        val fromMemorised = ids.size >= 4
        val surahIds = if (fromMemorised) ids.mapNotNull { app.quran.ayahById(it)?.surah }.distinct() else (93..114).toList()
        val bySurah = surahIds.associateWith { app.quran.ayahsOfSurah(it) }
        val pool = bySurah.values.flatten().filter { !fromMemorised || it.id in ids }
        value = Quiz(QuizMaker.make(pool, bySurah, 10, Random(seed + round)), surahs, fromMemorised)
    }
    var index by remember(round) { mutableIntStateOf(if (round == 0) startAt else 0) }
    var score by remember(round) { mutableIntStateOf(0) }
    var answered by remember(round, index) { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onBack)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Test yourself", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    quiz?.let { q ->
                        Text(
                            if (q.fromMemorised) "From what you've memorised" else "From the last 22 surahs",
                            fontSize = 12.sp, color = Palette.Muted,
                        )
                    }
                }
                Box(Modifier.size(44.dp))
            }
            val q = quiz ?: return@Column
            val total = q.questions.size
            if (index >= total) {
                Results(score, total, onAgain = { round++ }, onDone = onBack)
                return@Column
            }
            Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Line)) {
                Box(Modifier.fillMaxWidth((index + 1f) / total).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Emerald))
            }
            Text("${index + 1} of $total", Modifier.padding(start = 20.dp, top = 6.dp), fontSize = 12.sp, color = Palette.Muted)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val onResult: (Boolean) -> Unit = { ok -> if (!answered) { answered = true; if (ok) score++ } }
                when (val question = q.questions[index]) {
                    is Question.Continue -> ContinueQuestion(question, q.surahs, answered, onResult)
                    is Question.WhatNext -> NextQuestion(question, q.surahs, answered, onResult)
                    is Question.Order -> OrderQuestion(question, q.surahs, answered, onResult)
                    is Question.WhichSurah -> SurahQuestion(question, q.surahs, answered, onResult)
                }
            }
            if (answered) {
                Box(
                    Modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                        .background(Palette.Emerald).clickable(role = Role.Button) { index++ },
                    contentAlignment = Alignment.Center,
                ) { Text(if (index == total - 1) "See your score" else "Next question", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
            }
        }
    }
}

@Composable
private fun Prompt(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Arabic(text: String, modifier: Modifier = Modifier, size: Float = 0f, color: Color = Palette.Ink) {
    val app = LocalApp.current
    val settings by app.user.settings.collectAsState()
    val script = if (settings.script == QuranScript.IndoPak) QuranScript.IndoPak else QuranScript.Uthmani
    val s = if (size > 0f) size else settings.arabicSize
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(text, modifier.fillMaxWidth(), fontFamily = LocalAppFonts.current.forScript(script), fontSize = s.sp, lineHeight = (s * 1.9f).sp, color = color)
    }
}

@Composable
private fun scriptText(a: Ayah): String {
    val settings by LocalApp.current.user.settings.collectAsState()
    return if (settings.script == QuranScript.IndoPak) a.indopak else a.text
}

@Composable
private fun AyahBox(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Palette.EmeraldTint).padding(16.dp)) { content() }
}

private fun ref(a: Ayah, surahs: List<Surah>) = "${surahs.getOrNull(a.surah - 1)?.nameEn ?: ""} ${a.ayah}"

/** The first [n] words, with an ellipsis only when words were cut. */
private fun firstWords(text: String, n: Int): String {
    val words = text.split(' ')
    return if (words.size <= n) text else words.take(n).joinToString(" ") + " …"
}

@Composable
private fun ContinueQuestion(q: Question.Continue, surahs: List<Surah>, answered: Boolean, onResult: (Boolean) -> Unit) {
    var revealed by remember(q) { mutableStateOf(false) }
    Prompt("Continue the ayah")
    Text("Recite the rest from memory, then check. ${ref(q.ayah, surahs)}", fontSize = 13.sp, color = Palette.Muted)
    val text = scriptText(q.ayah)
    AyahBox {
        if (revealed) Arabic(ayahText(q.ayah, if (text == q.ayah.indopak) QuranScript.IndoPak else QuranScript.Uthmani))
        else Arabic(firstWords(text, q.hintWords))
    }
    if (!revealed) {
        Pill("Show the rest", true, { revealed = true })
    } else if (!answered) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("I knew it", true, { onResult(true) })
            Pill("I missed some", false, { onResult(false) })
        }
    }
}

@Composable
private fun Option(text: String, state: Boolean?, onClick: () -> Unit, arabic: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    val edge = when (state) { true -> Right; false -> Wrong; null -> Palette.Line }
    Column(
        Modifier.fillMaxWidth().clip(shape).background(if (state == null) Palette.Page else edge.copy(alpha = 0.08f))
            .border(if (state == null) 1.dp else 2.dp, edge, shape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (arabic) Arabic(text, size = 22f) else Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NextQuestion(q: Question.WhatNext, surahs: List<Surah>, answered: Boolean, onResult: (Boolean) -> Unit) {
    var picked by remember(q) { mutableStateOf<Ayah?>(null) }
    Prompt("Which ayah comes next?")
    Text(ref(q.ayah, surahs), fontSize = 13.sp, color = Palette.Muted)
    AyahBox { Arabic(scriptText(q.ayah)) }
    Text("Choose the next ayah", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
    q.options.forEach { o ->
        val state = when {
            picked == null -> null
            o == q.answer -> true
            o == picked -> false
            else -> null
        }
        Option(firstWords(scriptText(o), 5), state, { if (!answered) { picked = o; onResult(o == q.answer) } })
    }
}

@Composable
private fun OrderQuestion(q: Question.Order, surahs: List<Surah>, answered: Boolean, onResult: (Boolean) -> Unit) {
    val chosen = remember(q) { mutableStateListOf<Ayah>() }
    Prompt("Put these ayahs in order")
    Text("Tap them from first to last. ${surahs.getOrNull(q.correct.first().surah - 1)?.nameEn ?: ""}", fontSize = 13.sp, color = Palette.Muted)
    q.shuffled.forEach { a ->
        val pos = chosen.indexOf(a)
        val state = if (!answered || pos < 0) null else q.correct.indexOf(a) == pos
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(if (pos >= 0) Palette.Emerald else Palette.Sand),
                contentAlignment = Alignment.Center,
            ) { Text(if (pos >= 0) "${pos + 1}" else "", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            Box(Modifier.weight(1f)) {
                Option(firstWords(scriptText(a), 6), state, {
                    if (answered) return@Option
                    if (pos >= 0) chosen.remove(a) else chosen += a
                    if (chosen.size == q.correct.size) onResult(chosen.toList() == q.correct)
                })
            }
        }
    }
    if (answered && chosen.toList() != q.correct) {
        Text("The right order: " + q.correct.joinToString(", ") { "ayah ${it.ayah}" }, fontSize = 13.sp, color = Palette.Muted)
    }
}

@Composable
private fun SurahQuestion(q: Question.WhichSurah, surahs: List<Surah>, answered: Boolean, onResult: (Boolean) -> Unit) {
    var picked by remember(q) { mutableStateOf<Int?>(null) }
    Prompt("Which surah is this from?")
    AyahBox { Arabic(scriptText(q.ayah)) }
    Text("Choose the surah", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
    q.options.forEach { s ->
        val state = when {
            picked == null -> null
            s == q.answer -> true
            s == picked -> false
            else -> null
        }
        Option(surahs.getOrNull(s - 1)?.let { "${it.nameEn} · ${it.nameAr}" } ?: "Surah $s", state, {
            if (!answered) { picked = s; onResult(s == q.answer) }
        }, arabic = false)
    }
}

@Composable
private fun Results(score: Int, total: Int, onAgain: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        GoalRing(score / total.toFloat().coerceAtLeast(1f), 150.dp, 12.dp) {
            Text("$score / $total", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            when {
                score == total -> "Excellent. Masha'Allah."
                score >= total * 0.7 -> "Well done. Revise the ones you missed."
                else -> "Keep going. Practise these passages again."
            },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("New test", true, onAgain)
            Pill("Done", false, onDone)
        }
    }
}
