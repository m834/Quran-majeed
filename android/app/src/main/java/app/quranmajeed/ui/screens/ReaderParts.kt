package app.quranmajeed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import app.quranmajeed.audio.PlaybackState
import app.quranmajeed.data.AppAccent
import app.quranmajeed.data.QuranScript
import app.quranmajeed.ui.theme.accentColors
import app.quranmajeed.ui.theme.readerColors
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.quranmajeed.data.ReaderTheme
import app.quranmajeed.data.Reciter
import app.quranmajeed.data.Settings
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.glass
import app.quranmajeed.ui.theme.Palette
import app.quranmajeed.ui.theme.ReaderColors
import dev.chrisbanes.haze.HazeState

/** Floating glass player, shown while a recitation is active. */
@Composable
fun PlayerBar(
    haze: HazeState,
    state: PlaybackState,
    colors: ReaderColors,
    surahName: String,
    modifier: Modifier = Modifier,
) {
    val player = LocalApp.current.player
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
        Column(Modifier.weight(1f)) {
            Text(state.reciter.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                state.error ?: buildString {
                    append("$surahName · Ayah ${state.ayah}")
                    if (state.repeatEach > 1) append(" · Repeat ${state.repeatEach}x")
                },
                fontSize = 12.sp, color = if (state.error != null) Color(0xFFB3261E) else colors.muted, maxLines = 1,
            )
        }
        IconAction(AppIcons.Previous, "Previous ayah", player::previous, tint = colors.ink)
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Palette.Emerald)
                .clickable(role = Role.Button, onClickLabel = if (state.playing) "Pause" else "Play", onClick = player::toggle),
            contentAlignment = Alignment.Center,
        ) {
            if (state.buffering && state.playing.not() && state.error == null) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(if (state.playing) AppIcons.Pause else AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        IconAction(AppIcons.Next, "Next ayah", player::next, tint = colors.ink)
        IconAction(AppIcons.Close, "Stop", player::stop, tint = colors.muted, size = 40)
    }
}

/** Floating control while the page scrolls or turns by itself: slower, speed, faster, stop. */
@Composable
fun AutoScrollBar(
    haze: HazeState,
    colors: ReaderColors,
    speed: Int,
    label: String,
    onSpeed: (Int) -> Unit,
    onStop: () -> Unit,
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
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Text("Speed $speed of 10", fontSize = 12.sp, color = colors.muted)
        }
        IconAction(AppIcons.Minus, "Slower", { onSpeed((speed - 1).coerceAtLeast(1)) }, tint = colors.ink)
        IconAction(AppIcons.Plus, "Faster", { onSpeed((speed + 1).coerceAtMost(10)) }, tint = colors.ink)
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Palette.Emerald)
                .clickable(role = Role.Button, onClickLabel = "Stop", onClick = onStop),
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Pause, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
    }
}

/** Reading settings: theme, Arabic size, reciter and repeat. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(settings: Settings, repeat: Int, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.Page) { ReaderSettingsContent(settings, repeat) }
}

@Composable
fun ReaderSettingsContent(settings: Settings, repeat: Int) {
    val app = LocalApp.current
    run {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Reading settings", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Section("Mushaf reading") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Book", !settings.pageScroll, { app.user.updateSettings { it.copy(pageScroll = false) } })
                    Pill("Scroll", settings.pageScroll, { app.user.updateSettings { it.copy(pageScroll = true) } })
                }
                Text(
                    if (settings.pageScroll) "Pages run top to bottom, one after another." else "Swipe sideways, a page at a time, like a printed Quran.",
                    fontSize = 12.sp, color = Palette.Muted,
                )
            }
            Section("Indo-Pak pages") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(13, 15, 16, 0).forEach { n ->
                        Pill(if (n == 0) "Flowing" else "$n lines", settings.script == QuranScript.IndoPak && settings.indopakLines == n, {
                            app.user.updateSettings { it.copy(script = QuranScript.IndoPak, indopakLines = n) }
                        })
                    }
                }
                Text("Choosing one switches to the Indo-Pak script.", fontSize = 12.sp, color = Palette.Muted)
            }
            Section("Quran script") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuranScript.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { sc -> Pill(sc.label, settings.script == sc, { app.user.updateSettings { it.copy(script = sc) } }) }
                        }
                    }
                    if (settings.script.usesPageFonts) {
                        Text(
                            "The exact Madani pages. Each page downloads once, the first time you open it.",
                            fontSize = 12.sp, color = Palette.Muted,
                        )
                    }
                }
            }
            AppearanceSections(settings)
            Section("Arabic text size · ${settings.arabicSize.toInt()}") {
                Slider(
                    value = settings.arabicSize,
                    onValueChange = { v -> app.user.updateSettings { it.copy(arabicSize = v) } },
                    valueRange = 20f..40f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = Palette.Emerald, activeTrackColor = Palette.Emerald, inactiveTrackColor = Palette.Line,
                        activeTickColor = Color.White.copy(alpha = 0.6f), inactiveTickColor = Palette.Muted.copy(alpha = 0.4f),
                    ),
                )
            }
            Section("Reciter") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Reciter.ALL.forEach { r -> Pill(r.name, settings.reciter == r, { app.user.updateSettings { it.copy(reciter = r) } }) }
                }
            }
            Section("Repeat each ayah") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5, 7).forEach { n -> Pill(if (n == 1) "Off" else "${n}x", repeat == n, { app.player.setRepeat(n) }) }
                }
            }
        }
    }
}

/** App colour and reading background, shared by the reader settings and the hub's appearance sheet. */
@Composable
fun AppearanceSections(settings: Settings) {
    val app = LocalApp.current
    Section("App colour · ${settings.accent.label}") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppAccent.entries.forEach { a ->
                val c = accentColors(a)
                val on = settings.accent == a
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(if (on) 2.dp else 1.dp, if (on) Palette.Ink else Palette.Line, CircleShape)
                        .padding(if (on) 4.dp else 0.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.primary, c.dark)))
                        .semantics { contentDescription = a.label; selected = on }
                        .clickable(role = Role.RadioButton) { app.user.updateSettings { it.copy(accent = a) } },
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Box(Modifier.padding(5.dp).size(9.dp).clip(CircleShape).background(c.goldLight))
                }
            }
        }
    }
    Section("Reading background") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReaderTheme.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t ->
                        val rc = readerColors(t)
                        Pill(t.name, settings.theme == t, { app.user.updateSettings { it.copy(theme = t) } }, leading = rc.page, leadingEdge = rc.ink)
                    }
                }
            }
        }
    }
}

/** The appearance sheet opened from the hub. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(settings: Settings, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.Page) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            AppearanceSections(settings)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
        content()
    }
}

@Composable
fun NoteDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Page,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().height(160.dp),
                placeholder = { Text("Your reflection on this ayah") },
            )
        },
        confirmButton = { TextButton({ onSave(text) }) { Text("Save", color = Palette.Emerald, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Palette.Muted) } },
    )
}

/** Opens the system share sheet with an ayah and its translation. */
fun shareAyah(context: android.content.Context, surahName: String, surah: Int, ayah: Int, arabic: String, translation: String) {
    val text = "$arabic\n\n$translation\n\n— $surahName $surah:$ayah"
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    context.startActivity(android.content.Intent.createChooser(send, null))
}
