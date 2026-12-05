package id.sinau.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// =====================================================================
// Markdown ringan untuk catatan (dan nanti jawaban AI):
// # judul, **tebal**, *miring* / _miring_, ~~coret~~, `kode`, - poin, 1. nomor, - [ ] checklist,
// > kutipan, ``` blok kode ```, --- garis, ![](path) gambar.
// =====================================================================

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Bullet(val text: String, val indent: Int) : MdBlock
    data class Numbered(val n: String, val text: String, val indent: Int) : MdBlock
    data class Check(val done: Boolean, val text: String, val line: Int) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val text: String) : MdBlock
    data class Img(val path: String) : MdBlock
    data object Rule : MdBlock
    data object Gap : MdBlock
}

private val checkRx = Regex("""^(\s*)[-*•]\s+\[( |x|X)]\s+(.*)$""")
private val bulletRx = Regex("""^(\s*)[-*•]\s+(.*)$""")
private val numRx = Regex("""^(\s*)(\d{1,3})[.)]\s+(.*)$""")
private val headRx = Regex("""^(#{1,3})\s+(.*)$""")
private val imgRx = Regex("""^!\[[^\]]*]\(([^)]+)\)\s*$""")

fun parseMd(text: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val lines = text.lines()
    var i = 0
    val para = StringBuilder()
    fun flush() {
        if (para.isNotEmpty()) {
            out += MdBlock.Para(para.toString())
            para.clear()
        }
    }
    while (i < lines.size) {
        val raw = lines[i]
        val t = raw.trim()
        when {
            t.startsWith("```") -> {
                flush()
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(lines[i])
                    i++
                }
                out += MdBlock.Code(sb.toString())
            }
            t.isEmpty() -> {
                flush()
                if (out.lastOrNull() !is MdBlock.Gap) out += MdBlock.Gap
            }
            t == "---" || t == "***" -> {
                flush()
                out += MdBlock.Rule
            }
            imgRx.matches(t) -> {
                flush()
                out += MdBlock.Img(imgRx.find(t)!!.groupValues[1])
            }
            headRx.matches(t) -> {
                flush()
                val m = headRx.find(t)!!
                out += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2])
            }
            checkRx.matches(raw) -> {
                flush()
                val m = checkRx.find(raw)!!
                out += MdBlock.Check(m.groupValues[2].isNotBlank(), m.groupValues[3], i)
            }
            bulletRx.matches(raw) && !t.startsWith("**") -> {
                flush()
                val m = bulletRx.find(raw)!!
                out += MdBlock.Bullet(m.groupValues[2], m.groupValues[1].length / 2)
            }
            numRx.matches(raw) -> {
                flush()
                val m = numRx.find(raw)!!
                out += MdBlock.Numbered(m.groupValues[2], m.groupValues[3], m.groupValues[1].length / 2)
            }
            t.startsWith(">") -> {
                flush()
                out += MdBlock.Quote(t.removePrefix(">").trim())
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(raw.trimEnd())
            }
        }
        i++
    }
    flush()
    while (out.lastOrNull() is MdBlock.Gap) out.removeAt(out.lastIndex)
    while (out.firstOrNull() is MdBlock.Gap) out.removeAt(0)
    return out
}

private val inlineRx = Regex(
    """\[([^\]]+)]\(((?:sinau:|https?:/{2})[^)\s]+)\)|\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|`([^`]+)`|\*(?!\s)([^*]+?)\*|(?<![A-Za-z0-9])_(?!\s)([^_]+?)_(?![A-Za-z0-9])"""
)

/**
 * **tebal**, *miring*, _miring_, ~~coret~~, `kode`, [teks](tautan) → teks bergaya.
 * Tautan "sinau:jenis/ref" (rujukan tugas, materi, halaman) memanggil [onLink]; tautan web dibuka di browser.
 */
fun mdInline(
    s: String,
    code: SpanStyle = SpanStyle(fontFamily = FontFamily.Monospace),
    onLink: ((String) -> Unit)? = null,
    linkStyle: SpanStyle = SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
): AnnotatedString = buildAnnotatedString {
    var last = 0
    inlineRx.findAll(s).forEach { m ->
        append(s.substring(last, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() -> {
                val url = g[2]
                when {
                    url.startsWith("http") -> withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) { append(g[1]) }
                    onLink != null -> withLink(
                        LinkAnnotation.Clickable(url, TextLinkStyles(linkStyle), linkInteractionListener = { onLink(url) })
                    ) { append(g[1]) }
                    else -> withStyle(linkStyle) { append(g[1]) }
                }
            }
            g[3].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mdInline(g[3], code, onLink, linkStyle)) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mdInline(g[4], code, onLink, linkStyle)) }
            g[5].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[5]) }
            g[6].isNotEmpty() -> withStyle(code) { append(g[6]) }
            g[7].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[7]) }
            g[8].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[8]) }
        }
        last = m.range.last + 1
    }
    append(s.substring(last))
}

/** Teks polos untuk cuplikan (daftar catatan, notifikasi). */
fun mdPlain(s: String): String = s.lines().joinToString("\n") { line ->
    val t = line.trim()
    when {
        imgRx.matches(t) -> "🖼"
        checkRx.matches(line) -> checkRx.find(line)!!.let { (if (it.groupValues[2].isNotBlank()) "☑ " else "☐ ") + it.groupValues[3] }
        headRx.matches(t) -> headRx.find(t)!!.groupValues[2]
        t.startsWith("```") || t == "---" -> ""
        else -> line
    }
}.replace(Regex("""\*\*|__|~~|`"""), "").replace(Regex("\n{2,}"), "\n").trim()

/** Ganti status checklist pada baris ke-[line]. */
fun toggleCheck(text: String, line: Int): String {
    val lines = text.lines().toMutableList()
    if (line !in lines.indices) return text
    val m = checkRx.find(lines[line]) ?: return text
    val done = m.groupValues[2].isNotBlank()
    lines[line] = "${m.groupValues[1]}- [${if (done) " " else "x"}] ${m.groupValues[3]}"
    return lines.joinToString("\n")
}

@Composable
fun MdView(
    text: String,
    modifier: Modifier = Modifier,
    onToggle: ((Int) -> Unit)? = null,
    onImage: ((File) -> Unit)? = null,
    onLink: ((String) -> Unit)? = null,
) {
    val blocks = remember(text) { parseMd(text) }
    val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace, background = Tok.Card)
    val linkStyle = SpanStyle(color = Tok.BlueInk, fontWeight = FontWeight.SemiBold)
    fun inl(t: String) = mdInline(t, codeStyle, onLink, linkStyle)
    val body = MaterialTheme.typography.bodyLarge
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> Text(
                    inl(b.text),
                    style = when (b.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
                is MdBlock.Para -> Text(inl(b.text), style = body)
                is MdBlock.Bullet -> Row(Modifier.padding(start = (b.indent * 16).dp)) {
                    Text(if (b.indent == 0) "•" else "◦", style = body, modifier = Modifier.width(18.dp))
                    Text(inl(b.text), style = body, modifier = Modifier.weight(1f))
                }
                is MdBlock.Numbered -> Row(Modifier.padding(start = (b.indent * 16).dp)) {
                    Text("${b.n}.", style = body, modifier = Modifier.widthIn(min = 22.dp).padding(end = 4.dp))
                    Text(inl(b.text), style = body, modifier = Modifier.weight(1f))
                }
                is MdBlock.Check -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .then(if (onToggle != null) Modifier.clickable { onToggle(b.line) } else Modifier)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (b.done) Tok.Ink else Tok.Paper)
                            .border(2.dp, Tok.Ink, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (b.done) Icon(Icons.Rounded.Check, null, tint = Tok.OnInk, modifier = Modifier.size(16.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inl(b.text), style = body,
                        color = if (b.done) Tok.Ink3 else Tok.Ink,
                        textDecoration = if (b.done) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(Tok.Blue))
                    Spacer(Modifier.width(10.dp))
                    Text(inl(b.text), style = body, color = Tok.Ink2)
                }
                is MdBlock.Code -> Text(
                    b.text, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tok.Card)
                        .horizontalScroll(rememberScrollState()).padding(12.dp),
                    softWrap = false,
                )
                is MdBlock.Img -> MdImage(b.path, onImage)
                MdBlock.Rule -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Tok.Line))
                MdBlock.Gap -> Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun MdImage(path: String, onImage: ((File) -> Unit)?) {
    val file = remember(path) { File(path) }
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= 1080) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val img = bmp
    if (img == null) {
        Text(
            if (file.exists()) "Memuat gambar…" else "🖼 Gambar tidak ada di HP ini",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            modifier = Modifier.fillMaxWidth().clip(shape).background(Tok.Card).padding(14.dp),
        )
    } else {
        Image(
            img, contentDescription = "Gambar catatan", contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape)
                .then(if (onImage != null) Modifier.clickable { onImage(file) } else Modifier),
        )
    }
}

// ---------- Bantuan editor ----------

/** Bungkus pilihan dengan penanda (mis. ** untuk tebal); tanpa pilihan, kursor diletakkan di tengah. */
fun mdWrap(v: TextFieldValue, mark: String): TextFieldValue {
    val s = v.selection.min
    val e = v.selection.max
    val t = v.text
    return if (s == e) {
        TextFieldValue(t.substring(0, s) + mark + mark + t.substring(e), TextRange(s + mark.length))
    } else {
        TextFieldValue(t.substring(0, s) + mark + t.substring(s, e) + mark + t.substring(e), TextRange(s + mark.length, e + mark.length))
    }
}

private val anyPrefix = Regex("""^(\s*)(#{1,3}\s+|[-*•]\s+\[[ xX]]\s+|[-*•]\s+|\d{1,3}[.)]\s+|>\s*)""")

/** Pasang/lepas awalan baris (judul, poin, checklist, nomor, kutipan) di baris kursor. */
fun mdLine(v: TextFieldValue, prefix: String): TextFieldValue {
    val t = v.text
    val cur = v.selection.min.coerceIn(0, t.length)
    val start = t.lastIndexOf('\n', (cur - 1).coerceAtLeast(-1)).let { if (cur == 0) 0 else it + 1 }
    val end = t.indexOf('\n', cur).let { if (it < 0) t.length else it }
    val line = t.substring(start, end)
    val m = anyPrefix.find(line)
    val indent = m?.groupValues?.get(1).orEmpty()
    val existing = m?.groupValues?.get(2).orEmpty()
    val content = if (m != null) line.substring(m.range.last + 1) else line
    val same = existing.trim().replace(Regex("\\[[xX]]"), "[ ]") == prefix.trim()
    val newLine = if (same) indent + content else indent + prefix + content
    val delta = newLine.length - line.length
    val nt = t.substring(0, start) + newLine + t.substring(end)
    val pos = (cur + delta).coerceIn(start, start + newLine.length)
    return TextFieldValue(nt, TextRange(pos))
}

/** Sisipkan blok (gambar, garis, kode) di baris sendiri pada posisi kursor. */
fun mdBlock(v: TextFieldValue, block: String): TextFieldValue {
    val t = v.text
    val cur = v.selection.max.coerceIn(0, t.length)
    val before = t.substring(0, cur)
    val after = t.substring(cur)
    val pre = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
    val post = if (after.startsWith("\n")) "" else "\n"
    val nt = before + pre + block + post + after
    return TextFieldValue(nt, TextRange((before + pre + block + post).length))
}

/** Enter di baris daftar: lanjutkan poin/checklist/nomor; Enter di poin kosong: akhiri daftar. */
fun mdContinueList(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    if (new.text.length != old.text.length + 1) return new
    val pos = new.selection.min
    if (pos <= 0 || new.text[pos - 1] != '\n') return new
    val t = new.text
    val lineStart = t.lastIndexOf('\n', pos - 2).let { it + 1 }
    val prev = t.substring(lineStart, pos - 1)
    val m = anyPrefix.find(prev) ?: return new
    val pfx = m.groupValues[2]
    if (pfx.startsWith("#") || pfx.startsWith(">")) return new
    val content = prev.substring(m.range.last + 1)
    if (content.isBlank()) {
        // Poin kosong → hapus awalannya, keluar dari daftar.
        val nt = t.substring(0, lineStart) + t.substring(pos)
        return TextFieldValue(nt, TextRange(lineStart))
    }
    val next = when {
        Regex("""^[-*•]\s+\[[ xX]]""").containsMatchIn(pfx) -> "- [ ] "
        Regex("""^\d""").containsMatchIn(pfx) -> "${(pfx.takeWhile { it.isDigit() }.toIntOrNull() ?: 0) + 1}. "
        else -> pfx
    }
    val ins = m.groupValues[1] + next
    val nt = t.substring(0, pos) + ins + t.substring(pos)
    return TextFieldValue(nt, TextRange(pos + ins.length))
}
