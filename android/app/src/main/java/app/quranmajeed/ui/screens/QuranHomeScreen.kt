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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.ArabicLabel
import app.quranmajeed.ui.components.CardOrnament
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.components.SurahRow
import app.quranmajeed.ui.theme.Palette

/** Surahs people open most often outside their reading order. */
private val quickSurahs = listOf(36, 67, 56, 55)

@Composable
fun QuranHomeScreen(nav: QuranNav, onSeeAll: () -> Unit) {
    val app = LocalApp.current
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val last by app.user.lastRead.collectAsState()

    Box(Modifier.fillMaxSize()) {
        StarPattern(Modifier.fillMaxWidth().height(380.dp))
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp, top = 16.dp, bottom = TabBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = nav::backToHub)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Back, null, tint = Palette.Emerald, modifier = Modifier.size(16.dp))
                    Text("All sections", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Palette.Emerald)
                }
                Text("Quran Majeed", fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
            }
            if (surahs.isNotEmpty()) {
                item {
                    val l = last
                    val surah = surahs[(l?.surah ?: 1) - 1]
                    ContinueCard(
                        surah = surah,
                        ayah = l?.ayah ?: 1,
                        started = l != null,
                        onClick = { nav.openSurah(surah.id, l?.ayah ?: 1) },
                        modifier = Modifier.padding(top = 22.dp),
                    )
                }
                item { TodayCard(onOpen = nav::openProgress, modifier = Modifier.padding(top = 14.dp)) }
                item { HifzCard(onOpen = nav::openHifz, modifier = Modifier.padding(top = 14.dp)) }
                item {
                    Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        quickSurahs.forEach { id ->
                            val s = surahs[id - 1]
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Palette.Page)
                                    .border(1.dp, Palette.Line, RoundedCornerShape(16.dp))
                                    .clickable(role = Role.Button) { nav.openSurah(id) }
                                    .padding(vertical = 14.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ArabicLabel(s.nameAr, 20)
                                Text(s.nameEn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.padding(top = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Surahs", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            "See all 114",
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onSeeAll).padding(8.dp),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Palette.Emerald,
                        )
                    }
                }
                items(surahs.take(10), key = { it.id }) { s -> SurahRow(s, onClick = { nav.openSurah(s.id) }) }
            }
        }
    }
}

@Composable
private fun ContinueCard(surah: Surah, ayah: Int, started: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, spotColor = Palette.Emerald.copy(alpha = 0.4f))
            .clip(shape)
            .background(Palette.Emerald)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        CardOrnament(Modifier.matchParentSize())
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                if (started) "CONTINUE READING" else "START READING",
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, color = Palette.EmeraldOnDark,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(surah.nameEn, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Ayah $ayah of ${surah.ayahCount}", fontSize = 14.sp, color = Palette.EmeraldOnDark)
                }
                ArabicLabel(surah.nameAr, 30, color = Palette.Cream)
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.22f))) {
                Box(
                    Modifier
                        .fillMaxWidth(ayah.toFloat() / surah.ayahCount)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Palette.Cream),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (started) "Resume" else "Open", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Icon(AppIcons.Arrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}
