package id.sinau.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import id.sinau.R

/** Satu set warna. Terang = latar putih + hitam sebagai jangkar; gelap = kebalikannya, pastel jadi blok tua. */
@Immutable
class Pal(
    val paper: Color, val surface: Color, val card: Color, val cardMuted: Color, val line: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val onInk: Color, val onInkMuted: Color,
    val anchor: Color, val onAnchor: Color, val onAnchorMuted: Color,
    val green: Color, val greenSoft: Color, val greenInk: Color,
    val blue: Color, val blueSoft: Color, val blueInk: Color,
    val pink: Color, val pinkSoft: Color, val pinkInk: Color,
)

private val Light = Pal(
    paper = Color(0xFFFFFFFF), surface = Color(0xFFF5F3EF), card = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFEBE7E0), line = Color(0xFFE6E2DB),
    ink = Color(0xFF121212), ink2 = Color(0xFF4A4640), ink3 = Color(0xFF6B665E),
    onInk = Color(0xFFFFFFFF), onInkMuted = Color(0xFF8F8A83),
    anchor = Color(0xFF121212), onAnchor = Color(0xFFFFFFFF), onAnchorMuted = Color(0xFF8F8A83),
    green = Color(0xFF8EE3AC), greenSoft = Color(0xFFDDF5E5), greenInk = Color(0xFF0E5A2E),
    blue = Color(0xFF9CCFFF), blueSoft = Color(0xFFDFEEFF), blueInk = Color(0xFF0B4A85),
    pink = Color(0xFFFF9ECB), pinkSoft = Color(0xFFFFE2EF), pinkInk = Color(0xFF8A1550),
)

private val Dark = Pal(
    paper = Color(0xFF141312), surface = Color(0xFF1F1E1C), card = Color(0xFF2B2927),
    cardMuted = Color(0xFF34312E), line = Color(0xFF34312E),
    ink = Color(0xFFF3F1EC), ink2 = Color(0xFFC9C4BC), ink3 = Color(0xFF9E978E),
    onInk = Color(0xFF141312), onInkMuted = Color(0xFF7A746C),
    anchor = Color(0xFF2B2927), onAnchor = Color(0xFFF3F1EC), onAnchorMuted = Color(0xFF9E978E),
    green = Color(0xFF1F4A32), greenSoft = Color(0xFF172820), greenInk = Color(0xFF8EE3AC),
    blue = Color(0xFF1E3A5A), blueSoft = Color(0xFF16212E), blueInk = Color(0xFF9CCFFF),
    pink = Color(0xFF58233F), pinkSoft = Color(0xFF2C1923), pinkInk = Color(0xFFFF9ECB),
)

enum class ThemeMode(val label: String) { Sistem("Ikuti HP"), Terang("Terang"), Gelap("Gelap") }

/**
 * Token warna. Semua dibaca lewat getter dari [dark] (state Compose), jadi mengganti tema
 * langsung mewarnai ulang semua layar tanpa membuka ulang app.
 * Kartu netral dibedakan lewat isi (Surface), bukan bayangan.
 */
object Tok {
    var mode by mutableStateOf(ThemeMode.Sistem)
        private set
    private var systemDark by mutableStateOf(false)
    val dark: Boolean get() = when (mode) {
        ThemeMode.Sistem -> systemDark
        ThemeMode.Terang -> false
        ThemeMode.Gelap -> true
    }
    private val p: Pal get() = if (dark) Dark else Light

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    /** Dipanggil di onCreate tiap Activity (Activity dibuat ulang saat mode gelap HP berubah). */
    fun load(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val saved = prefs(ctx).getString("tema", null)
        mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.Sistem
    }

    fun save(ctx: Context, m: ThemeMode) {
        mode = m
        prefs(ctx).edit().putString("tema", m.name).apply()
    }

    val Paper: Color get() = p.paper          // latar halaman
    val Surface: Color get() = p.surface      // kartu netral, kolom cari, chip, tombol bulat
    val Card: Color get() = p.card            // elemen di atas kartu atau blok berwarna
    val CardMuted: Color get() = p.cardMuted  // track grafik, sel kosong, tag netral
    val Line: Color get() = p.line
    val Ink: Color get() = p.ink
    val Ink2: Color get() = p.ink2
    val Ink3: Color get() = p.ink3
    val OnInk: Color get() = p.onInk          // teks/ikon di atas latar Ink (tombol utama, tag hitam)
    val OnInkMuted: Color get() = p.onInkMuted
    /** Kartu besar "jangkar" (ringkasan AI, alarm, bilah navigasi): hitam di mode terang, abu tua di mode gelap. */
    val Anchor: Color get() = p.anchor
    val OnAnchor: Color get() = p.onAnchor
    val OnAnchorMuted: Color get() = p.onAnchorMuted

    val Green: Color get() = p.green          // aman · selesai · hadir
    val GreenSoft: Color get() = p.greenSoft
    val GreenInk: Color get() = p.greenInk

    val Blue: Color get() = p.blue            // info · kuliah · sedang
    val BlueSoft: Color get() = p.blueSoft
    val BlueInk: Color get() = p.blueInk

    val Pink: Color get() = p.pink            // mendesak · padat · ujian
    val PinkSoft: Color get() = p.pinkSoft
    val PinkInk: Color get() = p.pinkInk
}

enum class Tone {
    Neutral, Green, Blue, Pink;

    val soft: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.GreenSoft
        Blue -> Tok.BlueSoft
        Pink -> Tok.PinkSoft
    }
    val strong: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.Green
        Blue -> Tok.Blue
        Pink -> Tok.Pink
    }
    val ink: Color get() = when (this) {
        Neutral -> Tok.Ink2
        Green -> Tok.GreenInk
        Blue -> Tok.BlueInk
        Pink -> Tok.PinkInk
    }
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
    val dark = Tok.dark
    // Ikon status bar & navigasi ikut tema (gelap di latar terang, terang di latar gelap).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = Tok.Ink, onPrimary = Tok.OnInk,
            secondary = Tok.Ink2, onSecondary = Tok.OnInk,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.Surface, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.PinkInk,
            surfaceContainerLowest = Tok.Paper, surfaceContainerLow = Tok.Surface, surfaceContainer = Tok.Surface,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
            inverseSurface = Tok.Ink, inverseOnSurface = Tok.OnInk,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
    ) {
        // App tidak memakai Surface/Scaffold, jadi warna teks & ikon bawaan harus diset sendiri
        // (bawaannya hitam → tak terlihat di mode gelap).
        CompositionLocalProvider(LocalContentColor provides Tok.Ink, content = content)
    }
}
