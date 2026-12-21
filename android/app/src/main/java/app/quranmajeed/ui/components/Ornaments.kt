package app.quranmajeed.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.ArabicText
import app.quranmajeed.ui.theme.Palette

/** One Rub el Hizb star: two squares at 45 degrees, a small circle at the centre. */
fun DrawScope.rubElHizb(center: Offset, side: Float, color: Color, strokePx: Float, ring: Boolean = true) {
    val stroke = Stroke(strokePx)
    val topLeft = Offset(center.x - side / 2, center.y - side / 2)
    drawRect(color, topLeft, Size(side, side), style = stroke)
    rotate(45f, center) { drawRect(color, topLeft, Size(side, side), style = stroke) }
    if (ring) drawCircle(color, radius = side * 0.19f, center = center, style = stroke)
}

/**
 * The faint star lattice drawn behind screen headers. It fades out downwards so the
 * content below stays calm.
 */
@Composable
fun StarPattern(modifier: Modifier = Modifier, color: Color = Palette.Gold, alpha: Float = 0.16f, cell: Dp = 56.dp) {
    Canvas(
        modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val c = cell.toPx()
        val tint = color.copy(alpha = alpha)
        val stroke = 1.dp.toPx()
        var y = 0f
        while (y < size.height + c) {
            var x = 0f
            while (x < size.width + c) {
                val center = Offset(x + c / 2, y + c / 2)
                rubElHizb(center, c * 0.43f, tint, stroke)
                drawLine(tint, Offset(x, center.y), Offset(x + c * 0.17f, center.y), stroke)
                drawLine(tint, Offset(x + c * 0.83f, center.y), Offset(x + c, center.y), stroke)
                drawLine(tint, Offset(center.x, y), Offset(center.x, y + c * 0.17f), stroke)
                drawLine(tint, Offset(center.x, y + c * 0.83f), Offset(center.x, y + c), stroke)
                x += c
            }
            y += c
        }
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
            blendMode = BlendMode.DstIn,
        )
    }
}

/** The large star and arch motifs on the emerald cards. */
@Composable
fun CardOrnament(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val gold = Palette.GoldLight
        val center = Offset(size.width - 40.dp.toPx(), 40.dp.toPx())
        rubElHizb(center, 120.dp.toPx(), gold.copy(alpha = 0.5f), 1.2.dp.toPx(), ring = false)
        rubElHizb(center, 72.dp.toPx(), gold.copy(alpha = 0.35f), 1.2.dp.toPx(), ring = false)
        drawCircle(gold.copy(alpha = 0.5f), 22.dp.toPx(), center, style = Stroke(1.2.dp.toPx()))
        drawCircle(gold.copy(alpha = 0.25f), 100.dp.toPx(), center, style = Stroke(1.2.dp.toPx()))
        // Row of arches along the bottom edge.
        val w = 28.dp.toPx()
        val r = 12.dp.toPx()
        val base = size.height
        val top = base - 36.dp.toPx()
        var x = 0f
        val archColor = gold.copy(alpha = 0.18f)
        while (x < size.width) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x + 2.dp.toPx(), base)
                lineTo(x + 2.dp.toPx(), top)
                arcTo(
                    androidx.compose.ui.geometry.Rect(Offset(x + 2.dp.toPx(), top - r), Size(r * 2, r * 2)),
                    180f, 180f, false,
                )
                lineTo(x + 2.dp.toPx() + r * 2, base)
            }
            drawPath(path, archColor, style = Stroke(1.dp.toPx()))
            x += w
        }
    }
}

/** Surah number inside a gold diamond, as in the index lists. */
@Composable
fun SurahNumber(n: Int, modifier: Modifier = Modifier, color: Color = Palette.Gold, textColor: Color = Palette.Ink) {
    Box(modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(26.dp)
                .rotate(45f)
                .border(1.5.dp, color, RoundedCornerShape(4.dp)),
        )
        Text(n.toString(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor)
    }
}

/** End-of-ayah marker with the ayah number in Arabic digits. */
@Composable
fun AyahMarker(n: Int, color: Color, textColor: Color, size: Dp = 28.dp) {
    Box(
        Modifier
            .size(size)
            .border(1.25.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(ArabicText.arabicNumber(n), fontSize = (size.value * 0.48f).sp, color = textColor)
    }
}
