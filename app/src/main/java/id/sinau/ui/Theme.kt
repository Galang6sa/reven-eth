package id.sinau.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sinau.R

/** Netral + 3 warna status. Warna hanya untuk arti, bukan dekorasi. */
object Tok {
    val Paper = Color(0xFFF5F6F8)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEEF0F3)
    val Line = Color(0xFFE3E6EB)
    val Ink = Color(0xFF111827)
    val Ink2 = Color(0xFF4B5563)
    val Ink3 = Color(0xFF6B7280)

    val Blue = Color(0xFF2563EB)      // aksi & info
    val BlueSoft = Color(0xFFE8F0FE)
    val BlueMid = Color(0xFFBCD0FA)
    val BlueInk = Color(0xFF1E3A8A)

    val Green = Color(0xFF15803D)     // beres: hadir, terkumpul, presensi terbuka
    val GreenSoft = Color(0xFFE7F5EC)
    val GreenInk = Color(0xFF14532D)

    val Pink = Color(0xFFDB2777)      // perlu perhatian: deadline, tidak tercatat, belum dibaca
    val PinkSoft = Color(0xFFFCE7F1)
    val PinkInk = Color(0xFF831843)
}

enum class Tone(val soft: Color, val strong: Color, val ink: Color) {
    Neutral(Tok.CardMuted, Tok.Ink2, Tok.Ink2),
    Blue(Tok.BlueSoft, Tok.Blue, Tok.BlueInk),
    Green(Tok.GreenSoft, Tok.Green, Tok.GreenInk),
    Pink(Tok.PinkSoft, Tok.Pink, Tok.PinkInk),
}

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, bold: Boolean, track: Double = 0.0) = TextStyle(
    fontFamily = Jakarta,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp,
)

val SinauType = Typography(
    displayLarge = style(30, 36, true, -0.8),
    headlineSmall = style(22, 28, true, -0.3),
    titleLarge = style(18, 24, true, -0.2),
    titleMedium = style(16, 22, true),
    bodyLarge = style(16, 22, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Tok.Blue, onPrimary = Color.White,
            secondary = Tok.Ink2, onSecondary = Color.White,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.CardMuted, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.Pink,
            surfaceContainerLowest = Tok.Card, surfaceContainerLow = Tok.Card, surfaceContainer = Tok.Card,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
        ),
        content = content,
    )
}
