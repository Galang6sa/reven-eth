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

object Tok {
    val Paper = Color(0xFFF5F1EA)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEDE8DF)
    val Ink = Color(0xFF121212)
    val Ink2 = Color(0xFF6B6760)
    val Ink3 = Color(0xFF8E8A84)
    val Line = Color(0xFFE2DCD2)
    val Accent = Color(0xFFFFCF33)
    val Alert = Color(0xFFFF3B30)
    val NavIdle = Color(0xFFB9B4AC)
}

/** Satu MK = satu warna di semua layar. vivid: blok besar, soft: kartu, ink: teks di atasnya. */
data class CourseColor(val vivid: Color, val soft: Color, val ink: Color)

val CoursePalette = listOf(
    CourseColor(Color(0xFFF45B4E), Color(0xFFFFDAD5), Color(0xFF5C1A14)), // coral
    CourseColor(Color(0xFFFFCF33), Color(0xFFFFF0BF), Color(0xFF4D3A00)), // kuning
    CourseColor(Color(0xFF3D7BF2), Color(0xFFD7E5FF), Color(0xFF0F2A66)), // biru
    CourseColor(Color(0xFF3FC271), Color(0xFFD3F4DF), Color(0xFF0E4A26)), // hijau
    CourseColor(Color(0xFFB98AF0), Color(0xFFECDFFD), Color(0xFF3A1F66)), // lilac
    CourseColor(Color(0xFFFF9B26), Color(0xFFFFE3C2), Color(0xFF5A2F00)), // jeruk
    CourseColor(Color(0xFFFF6FBF), Color(0xFFFFD8EE), Color(0xFF5E0F3D)), // pink
    CourseColor(Color(0xFF3CC8E6), Color(0xFFD0F3FB), Color(0xFF0B4552)), // aqua
    CourseColor(Color(0xFFA8D83A), Color(0xFFEEF8CF), Color(0xFF3A4A05)), // lime
    CourseColor(Color(0xFFD9B88F), Color(0xFFF3E7D6), Color(0xFF4A3520)), // pasir
)

fun courseColor(index: Int) = CoursePalette[index.mod(CoursePalette.size)]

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
    displayLarge = style(40, 44, true, -1.2),
    headlineSmall = style(22, 30, true, -0.3),
    titleLarge = style(20, 26, true, -0.2),
    titleMedium = style(16, 22, true),
    bodyLarge = style(16, 24, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Tok.Ink, onPrimary = Color.White,
            secondary = Tok.Ink2, onSecondary = Color.White,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.CardMuted, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent, // matikan overlay "elevasi" Material 3
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.Alert,
            surfaceContainerLowest = Tok.Card, surfaceContainerLow = Tok.Card, surfaceContainer = Tok.Card,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
