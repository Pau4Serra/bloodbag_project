package cat.tecnocampus.bloodbag.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Red = Color(0xFFBD0034)
val Burgundy = Color(0xFF580E26)
val Gold = Color(0xFFD39700)
val Ink = Color(0xFF242322)
val Muted = Color(0xFF76736F)
val Paper = Color(0xFFFAF9F6)
val Line = Color(0xFFEAE7E1)
val Blush = Color(0xFFFAEAF0)
val Green = Color(0xFF297664)
val Mint = Color(0xFFEDF5EF)

@Composable fun BloodbagTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Red, onPrimary = Color.White, secondary = Gold,
        background = Paper, surface = Color.White, onSurface = Ink, onBackground = Ink,
        surfaceVariant = Color(0xFFF1EEE8), surfaceContainer = Paper,
        surfaceContainerHigh = Paper, surfaceContainerHighest = Color(0xFFF1EEE8),
        outline = Line), typography = Typography(bodyLarge = TextStyle(fontSize = 14.sp)), content = content)
}

enum class Symbol { Home, Trophy, Drop, User, Arrow, Calendar, Pin, Check, Heart, Share, Code, Info, Chevron, Medal, Close, Bell }

@Composable fun Mark(symbol: Symbol, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            val p = Path()
            when (symbol) {
                Symbol.Home -> { p.moveTo(3f, 10f); p.lineTo(12f, 3f); p.lineTo(21f, 10f); p.moveTo(5f, 9f); p.lineTo(5f, 21f); p.lineTo(10f, 21f); p.lineTo(10f, 14f); p.lineTo(14f, 14f); p.lineTo(14f, 21f); p.lineTo(19f, 21f); p.lineTo(19f, 9f) }
                Symbol.Trophy -> { p.moveTo(7f, 3f); p.lineTo(17f, 3f); p.lineTo(17f, 10f); p.cubicTo(17f, 17f, 7f, 17f, 7f, 10f); p.close(); p.moveTo(7f, 5f); p.lineTo(3f, 5f); p.lineTo(3f, 8f); p.quadraticTo(3f, 12f, 7f, 12f); p.moveTo(17f, 5f); p.lineTo(21f, 5f); p.lineTo(21f, 8f); p.quadraticTo(21f, 12f, 17f, 12f); p.moveTo(12f, 16f); p.lineTo(12f, 21f); p.moveTo(8f, 21f); p.lineTo(16f, 21f) }
                Symbol.Drop -> { p.moveTo(12f, 2f); p.cubicTo(9f, 7f, 4.5f, 11f, 4.5f, 15f); p.cubicTo(4.5f, 24f, 19.5f, 24f, 19.5f, 15f); p.cubicTo(19.5f, 11f, 15f, 7f, 12f, 2f); p.close() }
                Symbol.User -> { drawCircle(color, 4f, Offset(12f, 7f), style = Stroke(1.6f)); p.moveTo(4f, 22f); p.lineTo(4f, 20f); p.cubicTo(4f, 12f, 20f, 12f, 20f, 20f); p.lineTo(20f, 22f) }
                Symbol.Arrow -> { p.moveTo(3f, 12f); p.lineTo(21f, 12f); p.moveTo(15f, 6f); p.lineTo(21f, 12f); p.lineTo(15f, 18f) }
                Symbol.Chevron -> { p.moveTo(9f, 5f); p.lineTo(16f, 12f); p.lineTo(9f, 19f) }
                Symbol.Calendar -> { drawRoundRect(color, Offset(3f, 5f), Size(18f, 17f), CornerRadius(3f), style = Stroke(1.6f)); p.moveTo(3f, 10f); p.lineTo(21f, 10f); p.moveTo(8f, 2f); p.lineTo(8f, 7f); p.moveTo(16f, 2f); p.lineTo(16f, 7f); p.moveTo(7f, 15f); p.lineTo(10f, 15f); p.moveTo(14f, 15f); p.lineTo(17f, 15f) }
                Symbol.Pin -> { p.moveTo(12f, 22f); p.cubicTo(6f, 15f, 3f, 12f, 5f, 7f); p.cubicTo(7f, 0f, 18f, 0f, 20f, 7f); p.cubicTo(22f, 12f, 17f, 17f, 12f, 22f); p.close(); drawCircle(color, 2.5f, Offset(12f, 9f), style = Stroke(1.6f)) }
                Symbol.Check -> { p.moveTo(4f, 12f); p.lineTo(9f, 17f); p.lineTo(20f, 6f) }
                Symbol.Heart -> { p.moveTo(12f, 21f); p.cubicTo(-8f, 9f, 6f, -4f, 12f, 6f); p.cubicTo(18f, -4f, 32f, 9f, 12f, 21f); p.close() }
                Symbol.Share -> { listOf(Offset(5f, 12f), Offset(19f, 4f), Offset(19f, 20f)).forEach { drawCircle(color, 3f, it, style = Stroke(1.6f)) }; p.moveTo(8f, 10.5f); p.lineTo(16f, 5.5f); p.moveTo(8f, 13.5f); p.lineTo(16f, 18.5f) }
                Symbol.Code -> { p.moveTo(8f, 4f); p.lineTo(3f, 4f); p.lineTo(3f, 9f); p.moveTo(16f, 4f); p.lineTo(21f, 4f); p.lineTo(21f, 9f); p.moveTo(3f, 16f); p.lineTo(3f, 21f); p.lineTo(8f, 21f); p.moveTo(16f, 21f); p.lineTo(21f, 21f); p.lineTo(21f, 16f); p.moveTo(7f, 12f); p.lineTo(17f, 12f); p.moveTo(9f, 9f); p.lineTo(9f, 15f); p.moveTo(15f, 9f); p.lineTo(15f, 15f) }
                Symbol.Info -> { drawCircle(color, 9f, Offset(12f, 12f), style = Stroke(1.6f)); p.moveTo(12f, 11f); p.lineTo(12f, 17f); drawCircle(color, 1f, Offset(12f, 7f)) }
                Symbol.Medal -> { drawCircle(color, 6f, Offset(12f, 9f), style = Stroke(1.6f)); p.moveTo(8f, 14f); p.lineTo(6f, 23f); p.lineTo(12f, 20f); p.lineTo(18f, 23f); p.lineTo(16f, 14f) }
                Symbol.Close -> { p.moveTo(5f, 5f); p.lineTo(19f, 19f); p.moveTo(19f, 5f); p.lineTo(5f, 19f) }
                Symbol.Bell -> { p.moveTo(4f, 18f); p.lineTo(6f, 15f); p.lineTo(6f, 9f); p.cubicTo(6f, 1f, 18f, 1f, 18f, 9f); p.lineTo(18f, 15f); p.lineTo(20f, 18f); p.close(); p.moveTo(10f, 22f); p.lineTo(14f, 22f) }
            }
            drawPath(p, color, style = Stroke(1.7f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

@Composable fun Brand(compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(if (compact) 38.dp else 46.dp).clip(RoundedCornerShape(13.dp)).background(Red), contentAlignment = Alignment.Center) {
            Mark(Symbol.Drop, Color.White, Modifier.size(25.dp))
        }
        Column {
            Text("bloodbag", fontSize = if (compact) 22.sp else 27.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, color = Ink)
            Text("PROJECT  /  TECNOCAMPUS", fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = Muted)
        }
    }
}

@Composable fun Pill(text: String, background: Color = Blush, foreground: Color = Red) {
    Text(text, Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 10.dp, vertical = 5.dp), color = foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
}

@Composable fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(color).border(1.dp, if (color == Color.White) Line else color, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable fun ActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Red, icon: Symbol = Symbol.Arrow) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled,
        shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = color)) {
        Text(text, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Mark(icon, Color.White, Modifier.size(18.dp))
    }
}

@Composable fun SectionTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        if (action != null) TextButton(onAction, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(action, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(4.dp)); Mark(Symbol.Chevron, Red, Modifier.size(12.dp))
        }
    }
}

@Composable fun InfoLine(symbol: Symbol, text: String, color: Color = Muted) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Mark(symbol, color, Modifier.size(16.dp)); Text(text, fontSize = 12.sp, color = color, lineHeight = 18.sp)
    }
}

@Composable fun HeroArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.width / 180f
        scale(s, s, pivot = Offset.Zero) {
            drawCircle(Color.White.copy(alpha = .06f), 79f, Offset(100f, 92f))
            drawCircle(Color.White.copy(alpha = .08f), 64f, Offset(100f, 92f), style = Stroke(1f))
            val drop = Path().apply { moveTo(100f, 23f); cubicTo(85f, 47f, 55f, 78f, 55f, 105f); cubicTo(55f, 165f, 145f, 165f, 145f, 105f); cubicTo(145f, 78f, 115f, 47f, 100f, 23f); close() }
            drawPath(drop, Color(0xFFE6AC25))
            val shine = Path().apply { moveTo(78f, 88f); quadraticTo(68f, 105f, 75f, 118f) }
            drawPath(shine, Color.White.copy(alpha = .5f), style = Stroke(5f, cap = StrokeCap.Round))
            val pulse = Path().apply { moveTo(35f, 107f); lineTo(77f, 107f); lineTo(87f, 92f); lineTo(99f, 122f); lineTo(112f, 100f); lineTo(120f, 107f); lineTo(163f, 107f) }
            drawPath(pulse, Burgundy, style = Stroke(4f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            drawCircle(Color(0xFFE6AC25), 4f, Offset(39f, 49f)); drawCircle(Color.White.copy(alpha = .6f), 3f, Offset(153f, 45f))
            drawLine(Color.White.copy(alpha = .5f), Offset(153f, 146f), Offset(163f, 146f), 2f)
            drawLine(Color.White.copy(alpha = .5f), Offset(158f, 141f), Offset(158f, 151f), 2f)
        }
    }
}
