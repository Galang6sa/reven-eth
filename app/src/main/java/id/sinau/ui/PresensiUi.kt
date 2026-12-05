package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.etholFileUrl

/**
 * Tombol presensi 1-tap: mengirim presensi ke ETHOL persis seperti tombol di web.
 * Tidak pernah otomatis; selalu menunggu ketukanmu.
 */
@Composable
fun PresensiButton(vm: AppViewModel, course: Course, key: String?, modifier: Modifier = Modifier) {
    val busy by vm.presensiBusy.collectAsStateWithLifecycle()
    val mine = busy == course.id
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Tok.Ink)
            .clickable(enabled = busy == null) { vm.submitPresensi(course.id, key) }
            .heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (mine) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Icon(Icons.Rounded.HowToReg, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(if (mine) "Mengirim presensi…" else "Presensi sekarang", style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Kartu presensi kuliah pengganti (dibuka di luar jadwal; terdeteksi dari notif ETHOL). */
@Composable
fun PenggantiCard(vm: AppViewModel, course: Course, key: String?) {
    val ctx = LocalContext.current
    FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("PRESENSI DIBUKA · DI LUAR JADWAL", Tok.Ink, Color.White)
                Spacer(Modifier.height(12.dp))
                Text(course.nama, style = MaterialTheme.typography.headlineSmall)
                Text("Kemungkinan kuliah pengganti", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            Blek(Pose.Panik, 64.dp)
        }
        Spacer(Modifier.height(16.dp))
        PresensiButton(vm, course, key)
        Spacer(Modifier.height(8.dp))
        PillButton(
            "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
            modifier = Modifier.fillMaxWidth(),
            onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${course.id}") },
        )
    }
}

/** Kontrak kuliah/RPS yang wajib disetujui sebelum ETHOL menerima presensi. */
@Composable
fun KontrakDialog(p: KontrakPrompt, onAgree: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val text = remember(p.kontrak.isi) {
        HtmlCompat.fromHtml(p.kontrak.isi.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("Kontrak kuliah", style = MaterialTheme.typography.titleLarge)
                Text(p.course.nama, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "ETHOL meminta kontrak kuliah ini disetujui dulu sebelum presensi bisa dikirim.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                if (text.isNotBlank() && text != "-") {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink)
                    Spacer(Modifier.height(12.dp))
                }
                p.kontrak.urlRps?.let { url ->
                    PillButton(
                        "Lihat RPS", icon = Icons.Outlined.Description, primary = false,
                        onClick = { openUrl(ctx, etholFileUrl(url)) },
                    )
                }
            }
        },
        confirmButton = { PillButton("Setuju & presensi", onClick = onAgree) },
        dismissButton = { PillButton("Nanti", onClick = onDismiss, primary = false) },
    )
}
