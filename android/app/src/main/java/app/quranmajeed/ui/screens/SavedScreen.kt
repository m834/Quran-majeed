package app.quranmajeed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Surah
import app.quranmajeed.data.UserStore
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.RefBadge
import app.quranmajeed.ui.components.ScreenTitle
import app.quranmajeed.ui.components.Segmented
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.theme.Palette

private val folderColors = mapOf(
    UserStore.FOLDERS[0] to Palette.Emerald,
    UserStore.FOLDERS[1] to Color(0xFFB8862B),
    UserStore.FOLDERS[2] to Color(0xFF3E6FA8),
)

@Composable
fun SavedScreen(nav: QuranNav) {
    val app = LocalApp.current
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val bookmarks by app.user.bookmarks.collectAsState()
    val notes by app.user.notes.collectAsState()
    val surahs by produceState(emptyList<Surah>()) { value = app.quran.surahs() }

    Box(Modifier.fillMaxSize()) {
        StarPattern(Modifier.fillMaxWidth().height(220.dp), alpha = 0.14f)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScreenTitle("Saved")
                Segmented(listOf("Bookmarks", "Notes"), mode, { mode = it })
            }
            if (surahs.isEmpty()) return@Column
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = TabBarClearance),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (mode == 0) {
                    if (bookmarks.isEmpty()) item { Empty("No bookmarks yet. Tap the bookmark on any ayah to keep it here.") }
                    items(bookmarks, key = { "${it.surah}:${it.ayah}" }) { b ->
                        val s = surahs[b.surah - 1]
                        Card(onClick = { nav.openSurah(b.surah, b.ayah) }) {
                            Box(
                                Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp))
                                    .background(folderColors[b.folder] ?: Palette.Emerald),
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(s.nameEn, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("${s.meaningEn} · ${b.folder}", fontSize = 13.sp, color = Palette.Muted)
                            }
                            RefBadge("${b.surah}:${b.ayah}")
                        }
                    }
                } else {
                    if (notes.isEmpty()) item { Empty("No notes yet. Open any ayah's actions and choose Note.") }
                    items(notes, key = { "${it.surah}:${it.ayah}" }) { n ->
                        val s = surahs[n.surah - 1]
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Palette.Page)
                                .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
                                .clickable(role = Role.Button) { nav.openSurah(n.surah, n.ayah) }
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("${s.nameEn} · ${n.surah}:${n.ayah}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Emerald)
                            Text(n.text, fontSize = 15.sp, lineHeight = 22.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Page)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun Empty(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = Palette.Muted, modifier = Modifier.padding(top = 12.dp))
}
