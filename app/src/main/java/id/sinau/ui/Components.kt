package id.sinau.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val CardShape = RoundedCornerShape(24.dp)

@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Card,
    outlined: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier.fillMaxWidth().clip(CardShape).background(color)
    if (outlined) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dark: Boolean = true,
) {
    val fg = if (dark) Color.White else Tok.Ink
    Row(
        modifier.clip(CircleShape).background(if (dark) Tok.Ink else Tok.Card)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.LilacDeep, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = Tok.Ink, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Tok.Card)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) Tag(trailing, Tok.LilacDeep, Tok.Ink)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.displayLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    bg: Color = Tok.Card,
    tint: Color = Tok.Ink,
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Tok.CardMuted).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                modifier = Modifier.clip(CircleShape)
                    .background(if (value == selected) Tok.ButterDeep else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Card).padding(horizontal = 16.dp, vertical = 12.dp),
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
    FlatCard(color = Tok.CardMuted) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Hari ini", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Matkul("Matkul", Icons.Outlined.School),
    Brain("Brain", Icons.Outlined.Lightbulb),
}

/** Nav pill lilac mengambang; terlihat "melayang" karena kontras warna, bukan bayangan. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onCapture: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.NavBg).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.ButterDeep).clickable(onClick = onCapture),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, "Tangkap cepat", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (sel) Tok.Card else Color.Transparent)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = if (sel) Tok.Ink else Tok.NavIdle) }
        }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
