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

/** Token warna pastel. Tanpa bayangan: hierarki dari beda warna, bukan elevasi. */
object Tok {
    val Paper = Color(0xFFF3EEE6)      // krem pastel (latar)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEAE3D9)  // track grafik, chip netral
    val Ink = Color(0xFF231F2B)
    val Ink2 = Color(0xFF57516A)
    val Ink3 = Color(0xFF7A7387)
    val Line = Color(0xFFE2DACE)

    val Lilac = Color(0xFFE3DAFF);  val LilacDeep = Color(0xFFC4B3FF)
    val Butter = Color(0xFFFFEDB0); val ButterDeep = Color(0xFFFFD86B)
    val Mint = Color(0xFFCFF2E0);   val MintDeep = Color(0xFF8FDDB6)
    val Blush = Color(0xFFFFD9E6);  val BlushDeep = Color(0xFFFFA9C6)
    val Sky = Color(0xFFD6E9FF);    val SkyDeep = Color(0xFF9FCBFF)
    val Peach = Color(0xFFFFDCC7);  val PeachDeep = Color(0xFFFFB98F)

    val Alert = Color(0xFFFF6B6B)
    val NavBg = Color(0xFFD9CCFF)
    val NavIdle = Color(0xFF6E6488)
}

/** Satu MK = satu keluarga warna di semua layar. soft: kartu, deep: grafik & blok, ink: teks aksen. */
data class CourseColor(val soft: Color, val deep: Color, val ink: Color)

val CoursePalette = listOf(
    CourseColor(Color(0xFFFFD9D3), Color(0xFFFFB1A6), Color(0xFF7A2E25)), // coral
    CourseColor(Color(0xFFFFEDB0), Color(0xFFFFD86B), Color(0xFF6B5200)), // butter
    CourseColor(Color(0xFFD6E9FF), Color(0xFF9FCBFF), Color(0xFF1F4A80)), // sky
    CourseColor(Color(0xFFCFF2E0), Color(0xFF8FDDB6), Color(0xFF1D5C3E)), // mint
    CourseColor(Color(0xFFE3DAFF), Color(0xFFC4B3FF), Color(0xFF45328C)), // lilac
    CourseColor(Color(0xFFFFDCC7), Color(0xFFFFB98F), Color(0xFF7A3E12)), // peach
    CourseColor(Color(0xFFFFD9E6), Color(0xFFFFA9C6), Color(0xFF7D2448)), // blush
    CourseColor(Color(0xFFCDF3F3), Color(0xFF8EE0E2), Color(0xFF155A5C)), // aqua
    CourseColor(Color(0xFFE6F5C4), Color(0xFFC6E98A), Color(0xFF45560F)), // lime
    CourseColor(Color(0xFFF1E4D3), Color(0xFFE0C7A5), Color(0xFF5A4127)), // pasir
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
            surfaceTint = Color.Transparent,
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
