package app.quranmajeed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.ArabicText
import app.quranmajeed.data.SearchHit
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.RefBadge
import app.quranmajeed.ui.components.Rtl
import app.quranmajeed.ui.components.ScreenTitle
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import kotlinx.coroutines.delay

/** Search Arabic (vowel marks ignored), English and Urdu, or jump with "2:255". */
@Composable
fun SearchScreen(nav: QuranNav) {
    val app = LocalApp.current
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var hits by remember { mutableStateOf(emptyList<SearchHit>()) }
    var searched by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        delay(250)
        hits = app.quran.search(query)
        searched = query.isNotBlank()
    }
    val shown = when (filter) {
        "English" -> hits.filter { it.ayah.en.contains(query.trim(), ignoreCase = true) }
        "Urdu" -> hits.filter { ArabicText.normalize(it.ayah.ur).contains(ArabicText.normalize(query)) }
        "Arabic" -> hits.filter { ArabicText.normalize(it.ayah.text).contains(ArabicText.normalize(query)) }
        else -> hits
    }

    Box(Modifier.fillMaxSize()) {
        StarPattern(Modifier.fillMaxWidth().height(220.dp), alpha = 0.14f)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScreenTitle("Search")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Palette.Page.copy(alpha = 0.85f))
                        .border(1.dp, Palette.Border, RoundedCornerShape(25.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(AppIcons.Search, null, tint = Palette.Muted, modifier = Modifier.size(20.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Ayah, word, surah or 2:255", color = Palette.Muted, fontSize = 16.sp)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 16.sp, color = Palette.Ink),
                            cursorBrush = SolidColor(Palette.Emerald),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search the Quran" },
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            AppIcons.Close, "Clear", tint = Palette.Muted,
                            modifier = Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { query = "" },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Arabic", "English", "Urdu").forEach { f -> Pill(f, filter == f, { filter = f }) }
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = TabBarClearance),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (searched) {
                    item {
                        Text(
                            if (shown.isEmpty()) "No ayahs found for “${query.trim()}”" else "${shown.size}${if (hits.size >= 100) "+" else ""} ayahs",
                            fontSize = 13.sp, color = Palette.Muted,
                        )
                    }
                } else {
                    item {
                        Text(
                            "Try “mercy”, “رحمة”, “صبر”, or a reference like 2:255.",
                            fontSize = 14.sp, color = Palette.Muted,
                        )
                    }
                }
                items(shown, key = { it.ayah.id }) { hit -> ResultCard(hit, query) { nav.openSurah(hit.ayah.surah, hit.ayah.ayah) } }
            }
        }
    }
}

@Composable
private fun ResultCard(hit: SearchHit, query: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Page)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(hit.surahName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            RefBadge("${hit.ayah.surah}:${hit.ayah.ayah}")
        }
        Rtl {
            Text(
                hit.ayah.text, fontFamily = LocalAppFonts.current.quran, fontSize = 22.sp, lineHeight = 40.sp,
                textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth(), maxLines = 3,
            )
        }
        Text(highlight(hit.ayah.en, query), fontSize = 14.sp, lineHeight = 21.sp, color = Palette.InkSoft, maxLines = 4)
    }
}

private fun highlight(text: String, query: String): AnnotatedString {
    val q = query.trim()
    if (q.length < 2) return AnnotatedString(text)
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val at = text.indexOf(q, i, ignoreCase = true)
            if (at < 0) { append(text.substring(i)); break }
            append(text.substring(i, at))
            withStyle(SpanStyle(background = Palette.Cream, fontWeight = FontWeight.SemiBold)) { append(text.substring(at, at + q.length)) }
            i = at + q.length
        }
    }
}
