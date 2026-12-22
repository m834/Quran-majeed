package app.quranmajeed.ui.screens

import androidx.compose.runtime.setValue

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.CardOrnament
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.components.rubElHizb
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette
import kotlinx.coroutines.delay

/** Brand moment after the system splash: emblem, Arabic title, then on to the hub. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1200)
        onDone()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.EmeraldDark)
            .clickable(onClickLabel = "Continue", onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        StarPattern(Modifier.matchParentSize(), color = Palette.GoldLight, alpha = 0.12f, cell = 64.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Canvas(Modifier.size(168.dp).semantics { contentDescription = "Quran Majeed emblem" }) {
                val c = Offset(size.width / 2, size.height / 2)
                rubElHizb(c, size.width * 0.6f, Color(0xFFE2C77E), 1.6.dp.toPx(), ring = false)
                drawCircle(Color(0xFFE2C77E).copy(alpha = 0.35f), size.width * 0.48f, c, style = Stroke(1.6.dp.toPx()))
                drawCircle(Color(0xFFE2C77E).copy(alpha = 0.6f), size.width * 0.21f, c, style = Stroke(1.6.dp.toPx()))
                // Open book in the centre (same drawing as the launcher icon).
                val u = size.width / 168f
                val book = androidx.compose.ui.graphics.Path().apply {
                    moveTo(60 * u, 98 * u)
                    cubicTo(68 * u, 92 * u, 76 * u, 91 * u, 84 * u, 95 * u)
                    cubicTo(92 * u, 91 * u, 100 * u, 92 * u, 108 * u, 98 * u)
                    lineTo(108 * u, 70 * u)
                    cubicTo(100 * u, 64 * u, 92 * u, 63 * u, 84 * u, 67 * u)
                    cubicTo(76 * u, 63 * u, 68 * u, 64 * u, 60 * u, 70 * u)
                    close()
                    moveTo(84 * u, 67 * u)
                    lineTo(84 * u, 98 * u)
                }
                drawPath(book, Color.White, style = Stroke(2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("القرآن المجيد", fontFamily = LocalAppFonts.current.quran, fontSize = 40.sp, color = Palette.Cream)
                Text("QURAN MAJEED", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, color = Color.White)
            }
        }
    }
}

private data class HubTile(val label: String, val icon: ImageVector, val gold: Boolean)

private val tiles = listOf(
    HubTile("Prayer times", AppIcons.Clock, false),
    HubTile("Qibla", AppIcons.Compass, true),
    HubTile("Tasbih", AppIcons.Beads, true),
    HubTile("Zakat", AppIcons.Wallet, false),
    HubTile("Duas", AppIcons.Heart, false),
    HubTile("99 Names", AppIcons.Star, true),
)

/** The app's front door: Quran Majeed first, other sections as they arrive. */
@Composable
fun HubScreen(onOpenQuran: () -> Unit, onContinue: (surah: Int, ayah: Int) -> Unit, onOpenProgress: () -> Unit = {}) {
    val app = LocalApp.current
    val last by app.user.lastRead.collectAsState()
    val surahs by androidx.compose.runtime.produceState(emptyList<Surah>()) { value = app.quran.surahs() }
    val settings by app.user.settings.collectAsState()
    var showAppearance by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (showAppearance) AppearanceSheet(settings) { showAppearance = false }

    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        StarPattern(Modifier.fillMaxWidth().height(380.dp))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Assalamu alaikum", fontSize = 13.sp, color = Palette.Muted, fontWeight = FontWeight.Medium)
                    Text("Quran Majeed", fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                }
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Palette.Page).border(1.dp, Palette.Line, CircleShape)
                        .clickable(onClickLabel = "Appearance") { showAppearance = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Palette, contentDescription = "Appearance", tint = Palette.Emerald, modifier = Modifier.size(20.dp)) }
                Box(Modifier.width(10.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Palette.Page).border(1.dp, Palette.Line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Person, contentDescription = "Profile", tint = Palette.Ink, modifier = Modifier.size(20.dp)) }
            }

            // Quran Majeed card
            val shape = RoundedCornerShape(26.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp)
                    .shadow(16.dp, shape, spotColor = Palette.Emerald.copy(alpha = 0.4f))
                    .clip(shape)
                    .background(Palette.Emerald)
                    .clickable(role = Role.Button, onClickLabel = "Open Quran Majeed", onClick = onOpenQuran),
            ) {
                CardOrnament(Modifier.matchParentSize())
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column {
                        Text("القرآن المجيد", fontFamily = LocalAppFonts.current.quran, fontSize = 30.sp, color = Palette.Cream)
                        Text("Quran Majeed", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Read, listen and understand", fontSize = 14.sp, color = Palette.EmeraldOnDark)
                    }
                    val l = last
                    if (l != null && surahs.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { onContinue(l.surah, l.ayah) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Continue", fontSize = 12.sp, color = Palette.EmeraldOnDark)
                                Text(
                                    "${surahs[l.surah - 1].nameEn} · Ayah ${l.ayah}",
                                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                                )
                            }
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.Cream), contentAlignment = Alignment.Center) {
                                Icon(AppIcons.Arrow, contentDescription = null, tint = Palette.EmeraldDark, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Start reading", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Icon(AppIcons.Arrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            TodayCard(onOpen = onOpenProgress)

            Row(verticalAlignment = Alignment.Bottom) {
                Text("More for your day", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Coming in later updates", fontSize = 12.sp, color = Palette.Muted)
            }
            tiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Palette.Page)
                                .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
                                .padding(top = 16.dp, bottom = 14.dp, start = 6.dp, end = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (t.gold) Color(0xFFF3E7C9) else Palette.EmeraldTint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(t.icon, null, tint = if (t.gold) Color(0xFF7A5A14) else Palette.Emerald, modifier = Modifier.size(24.dp))
                            }
                            Text(t.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                            Text(
                                "Soon",
                                Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.Sand).padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF57534A),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(1.dp))
        }
    }
}
