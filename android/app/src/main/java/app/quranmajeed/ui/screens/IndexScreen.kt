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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.JuzStart
import app.quranmajeed.data.QuranRepository
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.ScreenTitle
import app.quranmajeed.ui.components.Segmented
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.components.SurahRow
import app.quranmajeed.ui.theme.Palette

/** Browse by surah, juz or page. */
@Composable
fun IndexScreen(nav: QuranNav) {
    val app = LocalApp.current
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val juz by produceState(emptyList<JuzStart>()) { value = app.quran.juzStarts() }

    Box(Modifier.fillMaxSize()) {
        StarPattern(Modifier.fillMaxWidth().height(220.dp), alpha = 0.14f)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScreenTitle("Quran")
                Segmented(listOf("Surah", "Juz", "Page"), mode, { mode = it })
            }
            when (mode) {
                0 -> LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = TabBarClearance)) {
                    items(surahs, key = { it.id }) { s -> SurahRow(s, onClick = { nav.openSurah(s.id) }) }
                }
                1 -> LazyVerticalGrid(
                    GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = TabBarClearance),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(juz, key = { it.juz }) { j ->
                        Column(
                            Modifier
                                .height(74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Palette.Page)
                                .border(1.dp, Palette.Line, RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button) { nav.openPage(j.page) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("JUZ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted, letterSpacing = 0.6.sp)
                            Text(j.juz.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            if (surahs.isNotEmpty()) {
                                Text("${surahs[j.surah - 1].nameEn} ${j.ayah}", fontSize = 11.sp, color = Palette.Muted, maxLines = 1)
                            }
                        }
                    }
                }
                else -> GoToPage(onOpen = nav::openPage)
            }
        }
    }
}

@Composable
private fun GoToPage(onOpen: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val page = text.toIntOrNull()?.takeIf { it in 1..QuranRepository.PAGE_COUNT }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Go to page (1 to 604)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter(Char::isDigit).take(3) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("e.g. 293") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { page?.let(onOpen) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Palette.Page, unfocusedContainerColor = Palette.Page,
                    unfocusedBorderColor = Palette.Border, focusedBorderColor = Palette.Emerald,
                ),
            )
            Box(
                Modifier
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (page != null) Palette.Emerald else Palette.Border)
                    .clickable(enabled = page != null, role = Role.Button) { page?.let(onOpen) }
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Open", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold) }
        }
        Text(
            "Page numbers follow the 604-page Madani mushaf.",
            fontSize = 13.sp, color = Palette.Muted, modifier = Modifier.fillMaxWidth(),
        )
    }
}
