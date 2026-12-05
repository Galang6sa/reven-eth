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

/**
 * Latar putih + hitam sebagai jangkar, 3 blok pastel yang masing-masing punya satu arti.
 * Tanpa bayangan: kartu netral dibedakan lewat isi abu-krem muda (Surface), bukan elevasi.
 */
object Tok {
    val Paper = Color(0xFFFFFFFF)      // latar halaman
    val Surface = Color(0xFFF5F3EF)    // kartu netral, kolom cari, chip, tombol bulat
    val Card = Color(0xFFFFFFFF)       // elemen di atas kartu atau blok berwarna
    val CardMuted = Color(0xFFEBE7E0)  // track grafik, sel kosong, tag netral
    val Line = Color(0xFFE6E2DB)
    val Ink = Color(0xFF121212)
    val Ink2 = Color(0xFF4A4640)
    val Ink3 = Color(0xFF6B665E)
    val OnInkMuted = Color(0xFF8F8A83)

    val Green = Color(0xFF8EE3AC)      // aman · selesai · hadir
    val GreenSoft = Color(0xFFDDF5E5)
    val GreenInk = Color(0xFF0E5A2E)

    val Blue = Color(0xFF9CCFFF)       // info · kuliah · sedang
    val BlueSoft = Color(0xFFDFEEFF)
    val BlueInk = Color(0xFF0B4A85)

    val Pink = Color(0xFFFF9ECB)       // mendesak · padat · ujian
    val PinkSoft = Color(0xFFFFE2EF)
    val PinkInk = Color(0xFF8A1550)
}

enum class Tone(val soft: Color, val strong: Color, val ink: Color) {
    Neutral(Tok.CardMuted, Tok.CardMuted, Tok.Ink2),
    Green(Tok.GreenSoft, Tok.Green, Tok.GreenInk),
    Blue(Tok.BlueSoft, Tok.Blue, Tok.BlueInk),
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
    displayLarge = style(40, 44, true, -1.4),
    headlineSmall = style(22, 30, true, -0.3),
    titleLarge = style(22, 28, true, -0.4),
    titleMedium = style(16, 22, true, -0.1),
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
            surfaceVariant = Tok.Surface, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.PinkInk,
            surfaceContainerLowest = Tok.Paper, surfaceContainerLow = Tok.Surface, surfaceContainer = Tok.Surface,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
