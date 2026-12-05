package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.sinau.data.Course
import id.sinau.data.CourseInfo
import id.sinau.data.CourseNote

/** Nomor WA → tautan wa.me (0812… → 62812…). */
fun waLink(number: String): String? {
    val digits = number.filter { it.isDigit() }
    if (digits.length < 8) return null
    val intl = if (digits.startsWith("0")) "62" + digits.drop(1) else digits
    return "https://wa.me/$intl"
}

/** Kartu info dosen & barang bawaan di Ringkasan matkul. */
@Composable
fun DosenCard(c: Course, emailFromEthol: String?) {
    val ctx = LocalContext.current
    val info = CourseInfo.get(c.id)
    var editing by remember { mutableStateOf(false) }
    if (editing) CourseInfoDialog(c) { editing = false }
    val email = info.email.ifBlank { emailFromEthol.orEmpty() }
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.dosen, 44.dp, bg = Tok.Card)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.dosen, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(info.ruang.ifBlank { null }?.let { "Ruang $it" }, info.konsultasi.ifBlank { null }?.let { "Konsultasi $it" })
                        .joinToString(" · ").ifBlank { "Ketuk ✎ untuk isi ruang & jam konsultasi" },
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            CircleIconButton(Icons.Outlined.Edit, "Ubah info dosen", { editing = true }, bg = Tok.Card)
        }
        if (info.catatan.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(info.catatan, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        }
        if (info.bawa.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Bawa tiap kuliah", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                info.bawa.forEach { Tag(it, Tok.Card, Tok.Ink) }
            }
        }
        val wa = waLink(info.wa)
        if (wa != null || email.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                wa?.let { PillButton("WhatsApp", onClick = { openUrl(ctx, it) }, icon = Icons.Rounded.Chat, container = Tok.Green, content = Tok.Ink) }
                if (email.isNotBlank()) PillButton("Email", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email, container = Tok.Card, content = Tok.Ink)
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, hint: String, onChange: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(4.dp))
    BasicTextField(
        value = value, onValueChange = onChange, maxLines = 3,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(12.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
fun CourseInfoDialog(c: Course, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val cur = CourseInfo.get(c.id)
    var wa by remember { mutableStateOf(cur.wa) }
    var email by remember { mutableStateOf(cur.email) }
    var ruang by remember { mutableStateOf(cur.ruang) }
    var konsultasi by remember { mutableStateOf(cur.konsultasi) }
    var catatan by remember { mutableStateOf(cur.catatan) }
    var bawa by remember { mutableStateOf(cur.bawa.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Info ${c.nama}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("WhatsApp dosen", wa, "0812…") { wa = it }
                Field("Email", email, "dosen@pens.ac.id") { email = it }
                Field("Ruang dosen", ruang, "mis. D-405") { ruang = it }
                Field("Jam konsultasi", konsultasi, "mis. Selasa 13–15") { konsultasi = it }
                Field("Barang bawaan tiap kuliah", bawa, "laptop, kabel LAN (pisahkan dengan koma)") { bawa = it }
                Field("Catatan", catatan, "mis. tidak terima tugas telat") { catatan = it }
                Text("Barang bawaan dipakai untuk checklist sebelum berangkat.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                CourseInfo.save(
                    ctx, c.id,
                    CourseNote(
                        wa.trim(), email.trim(), ruang.trim(), konsultasi.trim(), catatan.trim(),
                        bawa.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12),
                    ),
                )
                onDismiss()
            }) { Text("Simpan", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Kartu "Bawa hari ini" di Beranda (dari barang bawaan matkul yang kuliah hari ini). */
@Composable
fun BringCard(items: List<Pair<String, String>>) {
    if (items.isEmpty()) return
    FlatCard(color = Tok.GreenSoft) {
        Text("Bawa hari ini", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        items.forEach { (thing, course) ->
            Text("• $thing", style = MaterialTheme.typography.bodyLarge)
            Text("   $course", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
    }
}
