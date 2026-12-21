package app.quranmajeed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.ui.theme.Palette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Frosted glass: content behind blurs through (Android 12+), with a solid frosted
 * fallback on older devices.
 */
fun Modifier.glass(
    state: HazeState,
    shape: Shape,
    tint: Color = Color(0x94FFFDF8),
    edge: Color = Color(0xBFFFFFFF),
): Modifier = this
    .shadow(18.dp, shape, ambientColor = Color(0x33281E0E), spotColor = Color(0x33281E0E))
    .clip(shape)
    .hazeEffect(
        state,
        HazeStyle(
            backgroundColor = Palette.Paper,
            tint = HazeTint(tint),
            blurRadius = 22.dp,
            noiseFactor = 0.04f,
            fallbackTint = HazeTint(tint.copy(alpha = 0.96f)),
        ),
    )
    .border(1.dp, edge, shape)

data class TabItem(val label: String, val icon: ImageVector)

/** Floating glass tab bar, 16dp from the sides and 24dp above the bottom edge. */
@Composable
fun GlassTabBar(
    state: HazeState,
    tabs: List<TabItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(34.dp)
    Box(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(68.dp)
            .glass(state, shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEachIndexed { i, tab ->
                val on = i == selected
                val color = if (on) Palette.Emerald else Color(0xFF57534A)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (on) Palette.Emerald.copy(alpha = 0.13f) else Color.Transparent)
                        .semantics { this.selected = on }
                        .clickable(role = Role.Tab) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    Text(tab.label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
