package id.sinau.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sinau.data.Course

/** Warna folder matkul: hanya warna palet Sinau. */
enum class FolderColor(val label: String) {
    Hijau("Hijau"), Biru("Biru"), Pink("Pink"), Abu("Abu");

    val color: Color get() = when (this) {
        Hijau -> Tok.Green
        Biru -> Tok.Blue
        Pink -> Tok.Pink
        Abu -> Tok.CardMuted
    }
}

enum class FolderIcon(val label: String, val icon: ImageVector) {
    Buku("Umum", Icons.Rounded.Book),
    Kode("Pemrograman", Icons.Rounded.Code),
    Rumus("Matematika", Icons.Rounded.Functions),
    Hitung("Hitungan", Icons.Rounded.Calculate),
    Data("Basis data", Icons.Rounded.Storage),
    Jaringan("Jaringan", Icons.Rounded.Lan),
    Chip("Sistem komputer", Icons.Rounded.Memory),
    Listrik("Elektro", Icons.Rounded.Bolt),
    Sains("Sains", Icons.Rounded.Science),
    Ai("AI", Icons.Rounded.Psychology),
    Desain("Desain", Icons.Rounded.Brush),
    Bahasa("Bahasa", Icons.Rounded.Translate),
}

/** Tebakan ikon dari nama matkul (bisa diganti pengguna). Urutan penting: yang lebih spesifik di atas. */
private val iconGuess = listOf(
    listOf("basis data", "database", "big data", "data warehouse") to FolderIcon.Data,
    listOf("kecerdasan", "machine learning", "pembelajaran mesin", "deep learning", "data mining", "visi komputer") to FolderIcon.Ai,
    listOf("jaringan", "network", "komunikasi data", "keamanan", "cloud", "internet") to FolderIcon.Jaringan,
    listOf("pemrograman", "algoritma", "struktur data", "program", "web", "mobile", "perangkat lunak", "software", "basis kode") to FolderIcon.Kode,
    listOf("matematika", "kalkulus", "aljabar", "diskrit", "statistik", "probabilitas", "numerik", "logika") to FolderIcon.Rumus,
    listOf("elektronika", "listrik", "rangkaian", "sinyal", "kontrol", "digital") to FolderIcon.Listrik,
    listOf("sistem operasi", "arsitektur", "organisasi komputer", "mikro", "embedded", "iot") to FolderIcon.Chip,
    listOf("fisika", "kimia", "biologi") to FolderIcon.Sains,
    listOf("desain", "grafis", "multimedia", "interaksi", "animasi", "ui", "ux") to FolderIcon.Desain,
    listOf("bahasa", "inggris", "english", "indonesia", "jepang") to FolderIcon.Bahasa,
    listOf("akuntansi", "ekonomi", "bisnis", "kewirausahaan", "manajemen") to FolderIcon.Hitung,
)

private fun guessIcon(name: String): FolderIcon {
    val n = name.lowercase()
    return iconGuess.firstOrNull { (words, _) -> words.any { w -> n.contains(w) } }?.second ?: FolderIcon.Buku
}

/** Tampilan folder per matkul (warna, ikon, disematkan), disimpan di HP. */
object CourseStyle {
    private val colors = mutableStateMapOf<Int, FolderColor>()
    private val icons = mutableStateMapOf<Int, FolderIcon>()
    private val pins = mutableStateMapOf<Int, Boolean>()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_matkul", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        colors.clear(); icons.clear(); pins.clear()
        for ((k, v) in prefs(ctx).all) {
            val id = k.substringAfter('_').toIntOrNull() ?: continue
            if (k.startsWith("warna_")) {
                val fc = FolderColor.entries.firstOrNull { it.name == v }
                if (fc != null) colors[id] = fc
            } else if (k.startsWith("ikon_")) {
                val fi = FolderIcon.entries.firstOrNull { it.name == v }
                if (fi != null) icons[id] = fi
            } else if (k.startsWith("pin_") && v == true) {
                pins[id] = true
            }
        }
    }

    fun color(c: Course): FolderColor = colors[c.id] ?: FolderColor.entries[Math.floorMod(c.colorIndex, 3)]
    fun icon(c: Course): FolderIcon = icons[c.id] ?: guessIcon(c.nama)
    fun pinned(c: Course): Boolean = pins[c.id] == true

    fun setColor(ctx: Context, c: Course, v: FolderColor) {
        colors[c.id] = v
        prefs(ctx).edit().putString("warna_${c.id}", v.name).apply()
    }

    fun setIcon(ctx: Context, c: Course, v: FolderIcon) {
        icons[c.id] = v
        prefs(ctx).edit().putString("ikon_${c.id}", v.name).apply()
    }

    fun setPinned(ctx: Context, c: Course, v: Boolean) {
        if (v) pins[c.id] = true else pins.remove(c.id)
        prefs(ctx).edit().putBoolean("pin_${c.id}", v).apply()
    }

    /** Disematkan di atas, sisanya urutan asli dari ETHOL. */
    fun sorted(list: List<Course>): List<Course> = list.sortedByDescending { pinned(it) }
}

/** Ringkasan kecil di folder. */
class FolderStats(val files: Int, val pending: Int, val pct: Int?)

/** Folder matkul: tab di atas + badan berwarna; ikon, nama, dan ringkasan isi. */
@Composable
fun FolderCard(c: Course, stats: FolderStats, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = CourseStyle.color(c).color
    Column(modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(Modifier.width(72.dp).height(16.dp).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(color))
        Column(
            Modifier.fillMaxWidth().height(148.dp)
                .clip(RoundedCornerShape(topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(color).padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    Icon(CourseStyle.icon(c).icon, null, tint = Tok.Ink, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                if (CourseStyle.pinned(c)) Icon(Icons.Rounded.PushPin, "Disematkan", tint = Tok.Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(c.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    "${stats.files} file",
                    stats.pending.takeIf { it > 0 }?.let { "$it tugas" },
                    stats.pct?.let { "$it% hadir" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Atur warna, ikon, dan sematan folder; pratinjau ikut berubah langsung. */
@Composable
fun CourseStyleDialog(c: Course, stats: FolderStats, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tampilan folder", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                FolderCard(c, stats, Modifier.fillMaxWidth(0.62f)) {}
                Spacer(Modifier.height(16.dp))
                Text("Warna", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FolderColor.entries.forEach { fc ->
                        val sel = CourseStyle.color(c) == fc
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(fc.color)
                                .then(if (sel) Modifier.border(2.dp, Tok.Ink, CircleShape) else Modifier)
                                .clickable { CourseStyle.setColor(ctx, c, fc) },
                            contentAlignment = Alignment.Center,
                        ) { if (sel) Icon(Icons.Rounded.Check, fc.label, tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Ikon", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FolderIcon.entries.chunked(6).forEach { row ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { fi ->
                            val sel = CourseStyle.icon(c) == fi
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) Tok.Ink else Tok.Surface)
                                    .clickable { CourseStyle.setIcon(ctx, c, fi) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(fi.icon, fi.label, tint = if (sel) Tok.OnInk else Tok.Ink, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sematkan di atas", style = MaterialTheme.typography.titleMedium)
                        Text("Folder ini tampil paling depan.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Switch(
                        checked = CourseStyle.pinned(c),
                        onCheckedChange = { CourseStyle.setPinned(ctx, c, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai", color = Tok.Ink) } },
    )
}
