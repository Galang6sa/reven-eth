package id.sinau.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.time.Duration
import java.time.ZonedDateTime

/** Batas kehadiran aman; di bawah ini warnanya pink. */
const val MIN_ATTENDANCE = 75

private val CardShape = RoundedCornerShape(28.dp)

/** Kartu netral default: abu-krem muda di atas latar putih (tanpa bayangan, tanpa garis). */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Surface,
    border: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Kartu yang bisa diketuk sedikit mengecil saat ditekan (umpan balik fisik).
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.97f else 1f, spring(stiffness = 600f), label = "kartu")
    var m = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }.clip(CardShape).background(color)
    if (border) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
    CompositionLocalProvider(
        LocalCardColor provides color,
        LocalContentColor provides if (color == Tok.Anchor) Tok.OnAnchor else Tok.Ink,
    ) {
        Column(m.padding(padding), content = content)
    }
}

@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    FlatCard(modifier, padding = PaddingValues(vertical = 4.dp), content = content)

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    container: Color? = null,
    content: Color? = null,
    large: Boolean = false,
) {
    val bg = container ?: if (primary) Tok.Ink else Tok.Surface
    val fg = content ?: if (primary) Tok.OnInk else Tok.Ink
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 700f), label = "tombol")
    Row(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .heightIn(min = if (large) 56.dp else 44.dp)
            .padding(horizontal = 20.dp, vertical = if (large) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) = Tag(text, tone.strong, Tok.Ink, modifier)

@Composable
fun CountBadge(text: String) {
    Box(
        Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp).clip(CircleShape).background(Tok.Ink)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tok.OnInk) }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.Ink, onClick: () -> Unit) {
    val fg = if (selected && color == Tok.Ink) Tok.OnInk else Tok.Ink
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Tok.Surface)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
fun Avatar(name: String, size: Dp = 40.dp, bg: Color = Tok.Card) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(initials(name), style = MaterialTheme.typography.labelLarge, color = Tok.Ink)
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) CountBadge(trailing)
        if (action != null && onAction != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displayLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Tok.Ink,
    bg: Color = Tok.Surface,
    badge: Int = 0,
) {
    Box {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
        if (badge > 0) {
            Text(
                if (badge > 99) "99+" else "$badge",
                style = MaterialTheme.typography.labelMedium, color = Tok.OnInk,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                    .clip(CircleShape).background(Tok.Ink).border(2.dp, Tok.Paper, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .clip(CircleShape).background(Tok.Surface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink2,
                maxLines = 1, textAlign = TextAlign.Center,
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .clip(CircleShape).background(if (sel) Tok.Ink else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = if (fill) 6.dp else 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Surface).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    FlatCard(color = Tok.Surface) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Momen "puncak" (Peak-End): dibuat jelas dan menyenangkan, ditemani Blek yang senang. */
@Composable
fun CelebrateCard(text: String) {
    FlatCard(color = Tok.Green) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Senang, 76.dp)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(22.dp))
        }
    }
}

/** Waktu sekarang yang diperbarui tiap [stepMs] selama composable terlihat. */
@Composable
fun rememberTicker(stepMs: Long): Long {
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(stepMs) {
        while (true) {
            t = System.currentTimeMillis()
            delay(stepMs)
        }
    }
    return t
}

/** Hitung mundur yang berdetak tiap detik, mis. "03:12:09". */
@Composable
fun LiveCountdown(targetMs: Long, style: TextStyle, color: Color = Tok.Ink, modifier: Modifier = Modifier) {
    val now = rememberTicker(1_000L)
    Text(countdownClock(targetMs - now), style = style, color = color, modifier = modifier)
}

fun shortLeft(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 60 -> "${m.coerceAtLeast(0)} mnt"
        m < 1440 -> "${m / 60} jam"
        else -> "${m / 1440} hari"
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Beranda("Beranda", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Tugas("Tugas", Icons.Outlined.TaskAlt),
    Materi("Materi", Icons.Outlined.Book),
}

/** Pill hitam mengambang (ref "Today"); tombol AI pink di tengah supaya paling mudah dijangkau & dikenali. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onAi: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.Anchor).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Tok.Pink).clickable(onClick = onAi),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.AutoAwesome, "Asisten AI", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            // Pindah tab: latar putih & warna ikon bergeser halus, bukan lompat.
            val chip by animateColorAsState(if (sel) Tok.OnAnchor else Tok.Anchor, label = "tab")
            val tint by animateColorAsState(if (sel) Tok.Anchor else Tok.OnAnchorMuted, label = "ikon")
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(chip)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = tint) }
        }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openLocalFile(ctx: Context, file: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
        .onFailure { Toast.makeText(ctx, "Tidak ada aplikasi untuk membuka file ini", Toast.LENGTH_SHORT).show() }
}
