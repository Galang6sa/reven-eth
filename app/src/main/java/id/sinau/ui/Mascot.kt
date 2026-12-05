package id.sinau.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import id.sinau.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val BlekInk = Color(0xFF121212)
private val BlekPaper = Color(0xFFFFFFFF)

/**
 * Warna badan Blek (warna tetap dari gambarnya, tidak ikut tema).
 * Badan hitam bermuka putih; badan berwarna/terang bermuka hitam.
 * [Terang] tidak bisa dipilih: dipakai otomatis menggantikan Hitam di mode gelap.
 */
enum class BlekColor(val label: String, val color: Color) {
    Hitam("Hitam", BlekInk),
    Pink("Pink", Color(0xFFFF9ECB)),
    Biru("Biru", Color(0xFF9CCFFF)),
    Hijau("Hijau", Color(0xFF8EE3AC)),
    Terang("Terang", Color(0xFFE8E3DA));

    companion object {
        val choices = listOf(Hitam, Pink, Biru, Hijau)
    }
}

/** Pilihan warna Blek, disimpan di HP dan dibaca semua layar. */
object BlekStyle {
    var color by mutableStateOf(BlekColor.Hitam)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val saved = prefs(ctx).getString("blek", null)
        color = BlekColor.choices.firstOrNull { it.name == saved } ?: BlekColor.Hitam
    }

    fun save(ctx: Context, c: BlekColor) {
        color = c
        prefs(ctx).edit().putString("blek", c.name).apply()
    }
}

/** Warna kartu tempat Blek berada; kalau sama dengan warna badannya, Blek otomatis pakai badan hitam. */
val LocalCardColor = staticCompositionLocalOf<Color?> { null }

/**
 * Pose Blek. `eyes` = posisi mata (kanvas 300) untuk animasi kedip; null = pose tanpa kedip.
 */
enum class Pose(
    val black: Int, val pink: Int, val blue: Int, val green: Int, val light: Int,
    val eyes: List<Offset>? = null,
) {
    Normal(R.drawable.blek_normal, R.drawable.blek_normal_pink, R.drawable.blek_normal_biru, R.drawable.blek_normal_hijau,
        R.drawable.blek_normal_putih, listOf(Offset(116f, 110f), Offset(131f, 110f))),
    Senang(R.drawable.blek_senang, R.drawable.blek_senang_pink, R.drawable.blek_senang_biru, R.drawable.blek_senang_hijau,
        R.drawable.blek_senang_putih),
    Panik(R.drawable.blek_panik, R.drawable.blek_panik_pink, R.drawable.blek_panik_biru, R.drawable.blek_panik_hijau,
        R.drawable.blek_panik_putih),
    Tidur(R.drawable.blek_tidur, R.drawable.blek_tidur_pink, R.drawable.blek_tidur_biru, R.drawable.blek_tidur_hijau,
        R.drawable.blek_tidur_putih),
    Mikir(R.drawable.blek_mikir, R.drawable.blek_mikir_pink, R.drawable.blek_mikir_biru, R.drawable.blek_mikir_hijau,
        R.drawable.blek_mikir_putih, listOf(Offset(126f, 106f), Offset(141f, 106f))),
    Hadir(R.drawable.blek_hadir, R.drawable.blek_hadir_pink, R.drawable.blek_hadir_biru, R.drawable.blek_hadir_hijau,
        R.drawable.blek_hadir_putih),
    Alarm(R.drawable.blek_alarm, R.drawable.blek_alarm_pink, R.drawable.blek_alarm_biru, R.drawable.blek_alarm_hijau,
        R.drawable.blek_alarm_putih),
    Baca(R.drawable.blek_baca, R.drawable.blek_baca_pink, R.drawable.blek_baca_biru, R.drawable.blek_baca_hijau,
        R.drawable.blek_baca_putih, listOf(Offset(122f, 115f), Offset(137f, 115f)));

    fun res(c: BlekColor): Int = when (c) {
        BlekColor.Hitam -> black
        BlekColor.Pink -> pink
        BlekColor.Biru -> blue
        BlekColor.Hijau -> green
        BlekColor.Terang -> light
    }
}

/** Hormati setelan "Hapus animasi" / skala animasi 0 di Opsi pengembang & aksesibilitas. */
@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Berapa kali gerakan pose diputar sebelum Blek diam. */
private fun cyclesOf(p: Pose): Float = when (p) {
    Pose.Senang, Pose.Hadir -> 2f
    Pose.Panik, Pose.Alarm -> 2f
    else -> 1f
}

private fun periodOf(p: Pose) = when (p) {
    Pose.Senang, Pose.Hadir -> 1_100
    Pose.Panik -> 1_400
    Pose.Tidur -> 3_400
    Pose.Mikir -> 3_000
    Pose.Alarm -> 1_600
    else -> 2_600
}

/**
 * Blek beranimasi sesuai pose:
 * Normal/Baca mengangguk pelan & berkedip, Senang/Hadir melompat, Panik gemetar,
 * Tidur bernapas, Mikir memiringkan badan & berkedip, Alarm bergetar seperti jam berdering.
 */
@Composable
fun Blek(
    pose: Pose,
    size: Dp,
    modifier: Modifier = Modifier,
    on: Color? = null,
    tint: BlekColor? = null,
    animate: Boolean = true,
    tappable: Boolean = true,
) {
    val chosen = tint ?: BlekStyle.color
    val bg = on ?: LocalCardColor.current
    // Mode gelap: badan hitam tak terlihat, jadi diganti badan terang. Badan yang sama warnanya dengan kartu → hitam/terang.
    // Latar gelap (mode gelap, kartu hitam/jangkar): Blek polos pakai badan terang supaya tetap terlihat.
    val darkBg = bg != null && bg.luminance() < 0.25f
    val plain = if (Tok.dark || darkBg) BlekColor.Terang else BlekColor.Hitam
    val body = when {
        chosen == BlekColor.Hitam -> plain
        bg == chosen.color -> plain
        else -> chosen
    }
    // Hanya bergerak saat layar baru dibuka (bukan setiap kali muncul lagi karena di-scroll).
    val moving = animate && rememberEntrance()
    val cycles = cyclesOf(pose)
    // Ketuk Blek (yang cukup besar): gerakannya diputar sekali lagi + gelembung kalimat singkat.
    val canTap = tappable && size >= 56.dp
    var taps by remember { mutableIntStateOf(0) }
    var talk by remember { mutableStateOf<String?>(null) }
    val poke = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    LaunchedEffect(taps) {
        if (taps > 0) {
            delay(2800)
            talk = null
        }
    }

    // Gerak pose diputar beberapa kali saat Blek muncul/berganti pose, lalu diam (tidak berulang terus,
    // supaya HP tidak terus menggambar ulang). Kedip sekali di tengah gerakan.
    val run = remember(pose) { Animatable(if (moving) 0f else cycles) }
    val tapFrom = (cycles - 1f).coerceAtLeast(0f)
    LaunchedEffect(pose, moving, taps) {
        when {
            taps > 0 -> {
                run.snapTo(tapFrom)
                run.animateTo(cycles, tween(((cycles - tapFrom) * periodOf(pose)).toInt(), easing = LinearEasing))
            }
            moving -> run.animateTo(cycles, tween((periodOf(pose) * cycles).toInt(), easing = LinearEasing))
            else -> run.snapTo(cycles)
        }
    }
    val enter = remember(pose) { Animatable(if (moving) 0.86f else 1f) }
    LaunchedEffect(pose, moving) { if (moving) enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f)) }
    // derivedStateOf: Blek hanya digambar ulang saat kedip mulai/selesai, bukan tiap frame.
    val blink by remember(pose, moving, taps) {
        derivedStateOf {
            val r = if (taps > 0) run.value - tapFrom else run.value
            (moving || taps > 0) && pose.eyes != null && r in 0.45f..0.52f
        }
    }
    val tapMod = if (!canTap) Modifier else Modifier.clickable(
        interactionSource = source, indication = null, onClickLabel = "Ketuk Blek",
    ) {
        taps++
        talk = BlekTalk.line(pose, taps)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            poke.snapTo(0.9f)
            poke.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 420f))
        }
    }

    Box(
        modifier.size(size).then(tapMod).graphicsLayer {
            val r = run.value
            val active = r < cycles
            val p = if (active) r - r.toInt() else 0f
            val w = this.size.width
            val s = enter.value * poke.value
            var dx = 0f
            var dy = 0f
            var rot = 0f
            var sx = 1f
            var sy = 1f
            if (active) when (pose) {
                Pose.Normal, Pose.Baca -> dy = -0.018f * sin(2 * PI * p).toFloat()
                Pose.Senang, Pose.Hadir -> {
                    val h = abs(sin(PI * p)).toFloat()
                    val land = (1 - h) * (1 - h) * (1 - h)
                    dy = -0.07f * h
                    sx = 1 + 0.05f * land
                    sy = 1 - 0.05f * land
                }
                Pose.Panik -> {
                    dx = 0.012f * sin(2 * PI * 7 * p).toFloat()
                    dy = -0.01f * sin(2 * PI * p).toFloat()
                }
                Pose.Tidur -> {
                    val b = sin(2 * PI * p).toFloat()
                    sy = 1 + 0.035f * b
                    sx = 1 - 0.015f * b
                }
                Pose.Mikir -> rot = 4f * sin(2 * PI * p).toFloat()
                Pose.Alarm -> rot = if (p < 0.4f) 7f * sin(2 * PI * 10 * p).toFloat() else 0f
            }
            translationX = dx * w
            translationY = dy * w
            rotationZ = rot
            scaleX = sx * s
            scaleY = sy * s
            alpha = ((enter.value - 0.86f) / 0.14f).coerceIn(0f, 1f) * 0.6f + 0.4f
            transformOrigin = TransformOrigin(0.5f, 0.88f)
        },
    ) {
        Image(painterResource(pose.res(body)), contentDescription = null, modifier = Modifier.fillMaxSize())
        talk?.let { t ->
            Popup(popupPositionProvider = AboveAnchor, onDismissRequest = { talk = null }) {
                Text(
                    t, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink,
                    modifier = Modifier.widthIn(max = 240.dp)
                        .background(Tok.Card, RoundedCornerShape(16.dp))
                        .border(1.dp, Tok.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        val eyes = pose.eyes
        if (blink && eyes != null) {
            val face = if (body == BlekColor.Hitam) BlekPaper else BlekInk
            Canvas(Modifier.fillMaxSize()) {
                val k = this.size.width / 300f
                eyes.forEach { e ->
                    drawCircle(body.color, radius = 6.2f * k, center = Offset(e.x * k, e.y * k))
                    drawLine(face, Offset((e.x - 5f) * k, e.y * k), Offset((e.x + 5f) * k, e.y * k), 3.6f * k, StrokeCap.Round)
                }
            }
        }
    }
}

/** Gelembung kalimat di atas Blek (atau di bawahnya bila tak cukup ruang), tetap di dalam layar. */
private object AboveAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ): IntOffset {
        val gap = 16
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2).coerceIn(0, maxX)
        val above = anchorBounds.top - popupContentSize.height - gap
        return IntOffset(x, if (above >= 0) above else anchorBounds.bottom + gap)
    }
}

/** Kartu kosong yang ramah: Blek + pesan. */
@Composable
fun MascotNote(text: String, pose: Pose = Pose.Tidur, color: Color = Tok.Surface) {
    FlatCard(color = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(pose, 84.dp)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, modifier = Modifier.weight(1f))
        }
    }
}
