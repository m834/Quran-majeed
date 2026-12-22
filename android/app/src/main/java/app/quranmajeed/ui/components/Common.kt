package app.quranmajeed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.Surah
import app.quranmajeed.ui.theme.LocalAppFonts
import app.quranmajeed.ui.theme.Palette

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, fontSize = 28.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp, color = Palette.Ink,
    )
}

@Composable
fun SurahRow(surah: Surah, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.clickable(onClick = onClick)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SurahNumber(surah.id)
            Column(Modifier.weight(1f)) {
                Text(surah.nameEn, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                Text(
                    subtitle ?: "${surah.meaningEn} · ${surah.revelationLabel} · ${surah.ayahCount}",
                    fontSize = 13.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            ArabicLabel(surah.nameAr, size = 22)
        }
        HorizontalDivider(color = Palette.Line)
    }
}

@Composable
fun ArabicLabel(text: String, size: Int, color: Color = Palette.Emerald, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, fontFamily = LocalAppFonts.current.quran, fontSize = size.sp,
        color = color, maxLines = 1, softWrap = false,
    )
}

/** Segmented control (Surah / Juz / Page …). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Sand)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Palette.Page else Color.Transparent)
                    .semantics { this.selected = on }
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Palette.Ink else Palette.Muted)
            }
        }
    }
}

/** Pill-shaped filter chip, filled with the app colour when selected; [leading] adds a colour dot. */
@Composable
fun Pill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: Color? = null,
    leadingEdge: Color = Palette.Border,
) {
    Row(
        modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Palette.Emerald else Palette.Page)
            .border(1.dp, if (selected) Palette.Emerald else Palette.Border, RoundedCornerShape(18.dp))
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = if (leading != null) 8.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(
                Modifier.padding(end = 8.dp).size(20.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(leading).border(1.dp, leadingEdge.copy(alpha = 0.35f), androidx.compose.foundation.shape.CircleShape),
            )
        }
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else Palette.Ink)
    }
}

@Composable
fun IconAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Ink,
    size: Int = 44,
) {
    Box(
        modifier
            .size(size.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun RefBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.EmeraldTint)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Palette.Emerald,
    )
}

/** Wraps right-to-left text so it lays out correctly regardless of the UI language. */
@Composable
fun Rtl(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Rtl,
        content = content,
    )
}
