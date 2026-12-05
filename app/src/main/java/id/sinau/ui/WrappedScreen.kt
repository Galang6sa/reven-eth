package id.sinau.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Study
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class WrapCard(val bg: Color, val pose: Pose, val kicker: String, val big: String, val line1: String, val line2: String)

private fun buildWrap(d: AppData, notes: Int, threads: Int, answered: Int, correct: Int, name: String): List<WrapCard> {
    val att = attendanceOf(d.sessions)
    var best = 0
    var run = 0
    d.sessions.sortedBy { it.time }.forEach { s -> run = if (s.attended) run + 1 else 0; best = maxOf(best, run) }
    val submitted = d.tasks.filter { it.submittedAt != null }
    val onTime = submitted.count { t -> val dl = t.deadline; dl == null || (t.submittedAt ?: 0L) <= dl }
    val grades = d.tasks.mapNotNull { it.grade }
    val perCourse = d.courses.mapNotNull { c ->
        val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
        if (a.total < 3) null else c to (a.pct ?: 0)
    }
    val diligent = perCourse.maxByOrNull { it.second }
    val busiest = d.courses.maxByOrNull { c -> d.tasks.count { it.courseId == c.id } }
    val busyCount = busiest?.let { c -> d.tasks.count { it.courseId == c.id } } ?: 0
    val todosDone = d.todos.count { it.done }
    return listOf(
        WrapCard(Tok.Pink, Pose.Senang, "Rekap semester", "Halo, ${name.ifBlank { "kamu" }}!",
            "Ini semester kamu bersama Sinau.", "Ketuk kanan untuk lanjut →"),
        WrapCard(if ((att.pct ?: 0) >= MIN_ATTENDANCE) Tok.Green else Tok.Pink, Pose.Hadir, "Kehadiran",
            att.pct?.let { "$it%" } ?: "–",
            "Hadir ${att.attended} dari ${att.total} sesi.",
            if (best >= 3) "Rekor hadir berturut-turut: $best sesi." else "Semester depan, kejar rekor hadir beruntun!"),
        WrapCard(Tok.Blue, Pose.Baca, "Tugas", "${submitted.size}",
            "tugas dikumpulkan" + if (submitted.isNotEmpty()) ", ${onTime * 100 / submitted.size}% tepat waktu." else ".",
            if (grades.isNotEmpty()) "Rata-rata nilai ${grades.average().toInt()}." else "Nilai belum keluar semua."),
        WrapCard(Tok.Green, Pose.Normal, "Matkul paling rajin", diligent?.first?.nama ?: "–",
            diligent?.let { "Kehadiran ${it.second}%." } ?: "Belum cukup data presensi.",
            busiest?.takeIf { busyCount > 0 }?.let { "Paling banyak tugas: ${it.nama} ($busyCount)." } ?: ""),
        WrapCard(Tok.Blue, Pose.Mikir, "Belajar", "$notes catatan",
            if (answered > 0) "$answered kartu dijawab, ${correct * 100 / answered}% benar." else "Belum latihan kartu. Coba Belajar & kuis!",
            listOfNotNull(
                if (todosDone > 0) "$todosDone to-do beres" else null,
                if (threads > 0) "$threads obrolan dengan Blek" else null,
            ).joinToString(" · ")),
        WrapCard(Tok.Anchor, Pose.Senang, "Sampai jumpa", "Semester depan,",
            "makin ringan lagi.", "Bagikan kartu favoritmu ↓"),
    )
}

/** Rekap semester ala story: ketuk kanan/kiri untuk pindah, bagikan kartu sebagai gambar. */
@Composable
fun WrappedScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d by vm.data.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val st by Study.state.collectAsStateWithLifecycle()
    val cards = remember(d, notes.size, threads.size, st.answered) {
        buildWrap(d, notes.size, threads.size, st.answered, st.correct, vm.userName)
    }
    var page by remember { mutableStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    val layer = rememberGraphicsLayer()

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cards.indices.forEach { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= page) Tok.Ink else Tok.CardMuted))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.weight(1f).fillMaxWidth()
                // Kartu digambar ke layer supaya bisa disimpan sebagai gambar untuk dibagikan.
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(280)) { w -> dir * w / 5 } + fadeIn(tween(220))) togetherWith fadeOut(tween(140))
                },
                label = "rekap",
            ) { p ->
                val c = cards[p]
                val onDark = c.bg == Tok.Anchor
                val ink = if (onDark) Tok.OnAnchor else Tok.Ink
                Column(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp)).background(c.bg).padding(28.dp),
                ) {
                    Text(c.kicker.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (onDark) Tok.OnAnchorMuted else Tok.Ink2)
                    Spacer(Modifier.height(12.dp))
                    Text(c.big, style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp, lineHeight = 52.sp), color = ink)
                    Spacer(Modifier.height(12.dp))
                    Text(c.line1, style = MaterialTheme.typography.headlineSmall, color = ink)
                    if (c.line2.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(c.line2, style = MaterialTheme.typography.bodyLarge, color = if (onDark) Tok.OnAnchorMuted else Tok.Ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Sinau", style = MaterialTheme.typography.titleLarge, color = ink, modifier = Modifier.weight(1f))
                        Blek(c.pose, 150.dp, on = c.bg)
                    }
                }
            }
            // Area ketuk kiri/kanan (tanpa efek ripple).
            Row(Modifier.matchParentSize()) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) {
                        if (page > 0) { forward = false; page-- }
                    },
                )
                Box(
                    Modifier.weight(2f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) {
                        if (page < cards.lastIndex) { forward = true; page++ }
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Tutup", onClick = nav.pop, icon = Icons.Rounded.Close, container = Tok.Surface, content = Tok.Ink, modifier = Modifier.weight(1f))
            PillButton("Bagikan", icon = Icons.Rounded.Share, primary = true, modifier = Modifier.weight(1f), onClick = {
                scope.launch {
                    runCatching {
                        val bmp = layer.toImageBitmap().asAndroidBitmap()
                        val file = withContext(Dispatchers.IO) {
                            val dir = File(ctx.getExternalFilesDir(null), "share").apply { mkdirs() }
                            File(dir, "sinau_rekap.png").also { f -> f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
                        }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
                        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, "Bagikan rekap"))
                    }.onFailure { android.widget.Toast.makeText(ctx, "Gagal membuat gambar.", android.widget.Toast.LENGTH_SHORT).show() }
                }
            })
        }
    }
}
