package id.sinau.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Waktu (uptime) saat layar yang sedang tampil mulai dibuat. Disediakan Root untuk tiap layar. */
val LocalScreenStart = staticCompositionLocalOf { 0L }

/**
 * true hanya untuk elemen yang tampil saat layar baru dibuka. Elemen yang tersusun ulang karena
 * di-scroll keluar-masuk TIDAK dianimasikan lagi (supaya scroll tetap ringan).
 */
@Composable
fun rememberEntrance(): Boolean {
    val reduced = rememberReducedMotion()
    val start = LocalScreenStart.current
    return remember { !reduced && SystemClock.uptimeMillis() - start < 700 }
}

/**
 * Muncul sambil naik sedikit dan memudar, bergantian menurut [index].
 * Hanya untuk elemen yang tampil saat layar baru dibuka; elemen yang muncul karena digulir tidak dianimasikan.
 */
fun Modifier.appear(index: Int): Modifier = composed {
    val reduced = rememberReducedMotion()
    val start = LocalScreenStart.current
    val animate = remember { !reduced && SystemClock.uptimeMillis() - start < 700 }
    val p = remember { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(Unit) {
            delay(index.coerceIn(0, 8) * 45L)
            p.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 22.dp.toPx()
    }
}

/** Pembungkus [appear] untuk isi item LazyColumn. */
@Composable
fun Appear(index: Int, content: @Composable () -> Unit) {
    Box(Modifier.appear(index)) { content() }
}

/** Angka yang menghitung naik ke nilainya (dan bergeser halus kalau nilainya berubah). */
@Composable
fun CountUpText(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    prefix: String = "",
    suffix: String = "",
) {
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else value.toFloat()) }
    LaunchedEffect(value) {
        if (entrance) anim.animateTo(value.toFloat(), tween(750, easing = FastOutSlowInEasing))
        else anim.snapTo(value.toFloat())
    }
    Text("$prefix${anim.value.roundToInt()}$suffix", style = style, color = color, modifier = modifier)
}

/** Kotak abu dengan kilau bergerak, pengganti kartu selama data pertama dimuat. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 96.dp, shape: Shape = RoundedCornerShape(28.dp)) {
    val reduced = rememberReducedMotion()
    val x: State<Float> = if (reduced) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "kilau").animateFloat(
            -0.6f, 1.6f, infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart), label = "x",
        )
    }
    Box(
        modifier.fillMaxWidth().height(height).clip(shape).drawBehind {
            val w = size.width
            val c = x.value
            drawRect(
                Brush.linearGradient(
                    listOf(Tok.Surface, Tok.CardMuted, Tok.Surface),
                    start = Offset(w * (c - 0.4f), 0f),
                    end = Offset(w * (c + 0.4f), size.height),
                ),
            )
        },
    )
}

/**
 * Perayaan hanya untuk perubahan yang dilihat langsung: kartu pernah tampil "terbuka" ([arm]),
 * lalu berubah jadi "selesai" ([consume] = true sekali). Membuka app saat sudah selesai tidak memicu confetti.
 */
object Celebrate {
    private val armed = mutableSetOf<String>()
    fun arm(key: String) { armed.add(key) }
    fun consume(key: String): Boolean = armed.remove(key)
}

private class Bit(val angle: Float, val speed: Float, val spin: Float, val color: Int, val w: Float, val h: Float)

/**
 * Ledakan confetti kecil di atas isi [content] (warna palet Sinau, tanpa garis).
 * Diputar sekali saat pertama tampil, kalau [play] true.
 */
@Composable
fun ConfettiBox(play: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val reduced = rememberReducedMotion()
    val run = play && !reduced
    val t = remember { Animatable(if (run) 0f else 1f) }
    if (run) LaunchedEffect(Unit) { t.animateTo(1f, tween(1_400, easing = LinearEasing)) }
    val bits = remember {
        List(26) {
            Bit(
                angle = (-PI / 2 + (Random.nextFloat() - 0.5f) * PI * 1.4f).toFloat(),
                speed = 0.55f + Random.nextFloat() * 0.6f,
                spin = (Random.nextFloat() - 0.5f) * 720f,
                color = it % 3,
                w = 6f + Random.nextFloat() * 5f,
                h = 10f + Random.nextFloat() * 6f,
            )
        }
    }
    Box(modifier) {
        content()
        if (t.value < 1f) {
            val palette = listOf(Color(0xFFFF9ECB), Color(0xFF9CCFFF), Color(0xFF8EE3AC))
            Canvas(Modifier.fillMaxSize()) {
                val p = t.value
                val origin = Offset(size.width * 0.5f, size.height * 0.55f)
                val reach = size.minDimension * 0.9f
                bits.forEach { b ->
                    val d = reach * b.speed * (1f - (1f - p) * (1f - p))
                    val gravity = reach * 0.55f * p * p
                    val pos = Offset(origin.x + cos(b.angle) * d, origin.y + sin(b.angle) * d + gravity)
                    rotate(b.spin * p, pos) {
                        drawRect(
                            palette[b.color].copy(alpha = ((1f - p) * 1.6f).coerceIn(0f, 1f)),
                            topLeft = Offset(pos.x - b.w / 2, pos.y - b.h / 2),
                            size = Size(b.w * density / 2.5f, b.h * density / 2.5f),
                        )
                    }
                }
            }
        }
    }
}
