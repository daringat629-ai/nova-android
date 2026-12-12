package dev.nova.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

sealed class MdBlock {
    data class Code(val lang: String, val code: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Item(val marker: String, val text: String) : MdBlock()
    data class Para(val text: String) : MdBlock()
}

private val headingRe = Regex("^(#{1,4})\\s+(.*)$")
private val bulletRe = Regex("^[-*+]\\s+(.*)$")
private val orderedRe = Regex("^(\\d+)[.)]\\s+(.*)$")
private val ruleRe = Regex("^(-{3,}|\\*{3,}|_{3,})$")

fun parseMd(src: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val lines = src.split("\n")
    val para = StringBuilder()
    fun flush() {
        if (para.isNotBlank()) out.add(MdBlock.Para(para.toString().trim()))
        para.clear()
    }
    var i = 0
    while (i < lines.size) {
        val t = lines[i].trimStart()
        if (t.startsWith("```")) {
            flush()
            val lang = t.removePrefix("```").trim()
            val code = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                code.append(lines[i]).append('\n')
                i++
            }
            out.add(MdBlock.Code(lang, code.toString().trimEnd('\n')))
        } else if (t.isBlank()) {
            flush()
        } else if (ruleRe.matches(t.trim())) {
            flush()
        } else {
            val h = headingRe.find(t)
            val b = bulletRe.find(t)
            val o = orderedRe.find(t)
            when {
                h != null -> {
                    flush()
                    out.add(MdBlock.Heading(h.groupValues[1].length, h.groupValues[2]))
                }
                b != null -> {
                    flush()
                    out.add(MdBlock.Item("•", b.groupValues[1]))
                }
                o != null -> {
                    flush()
                    out.add(MdBlock.Item(o.groupValues[1] + ".", o.groupValues[2]))
                }
                else -> para.append(lines[i]).append('\n')
            }
        }
        i++
    }
    flush()
    return out
}

private fun inlineMd(s: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < s.length) {
        val ch = s[i]
        if (ch == '`') {
            val e = s.indexOf('`', i + 1)
            if (e > i) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x33FFFFFF), color = C.cyan, fontSize = 14.sp)) {
                    append(s.substring(i + 1, e))
                }
                i = e + 1
                continue
            }
        } else if (s.startsWith("**", i)) {
            val e = s.indexOf("**", i + 2)
            if (e > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(s.substring(i + 2, e)) }
                i = e + 2
                continue
            }
        } else if (ch == '*' && i + 1 < s.length && s[i + 1] != ' ' && s[i + 1] != '*') {
            val e = s.indexOf('*', i + 1)
            if (e > i + 1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(s.substring(i + 1, e)) }
                i = e + 1
                continue
            }
        }
        append(ch)
        i++
    }
}

@Composable
fun Markdown(text: String) {
    val blocks = remember(text) { parseMd(text) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Code -> CodeBlock(b.lang, b.code)
                is MdBlock.Heading -> Text(
                    inlineMd(b.text),
                    color = C.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = when (b.level) { 1 -> 22.sp; 2 -> 19.sp; 3 -> 17.sp; else -> 16.sp },
                    modifier = Modifier.padding(top = 4.dp),
                )
                is MdBlock.Item -> Row {
                    Text(b.marker, color = C.violet, fontSize = 15.5.sp, modifier = Modifier.width(24.dp))
                    Text(inlineMd(b.text), color = C.text, fontSize = 15.5.sp, lineHeight = 23.sp)
                }
                is MdBlock.Para -> Text(inlineMd(b.text), color = C.text, fontSize = 15.5.sp, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
private fun CodeBlock(lang: String, code: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF0B0B13))
            .border(1.dp, C.line, shape),
    ) {
        Row(
            Modifier.fillMaxWidth().background(Color(0x14FFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(lang.ifBlank { "code" }, color = C.dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(
                if (copied) "Copied ✓" else "Copy",
                color = if (copied) C.ok else C.cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Text(
            remember(code) { highlight(code) },
            color = C.text,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
        )
    }
}

private val keywords = setOf(
    "fun", "val", "var", "class", "object", "interface", "if", "else", "for", "while", "return", "import", "package",
    "def", "from", "in", "is", "not", "and", "or", "true", "false", "null", "None", "True", "False", "function",
    "const", "let", "new", "async", "await", "try", "catch", "except", "finally", "throw", "when", "this", "self",
    "public", "private", "static", "void", "int", "string", "struct", "enum", "impl", "fn", "mut", "use", "pub",
    "match", "type", "export", "default", "switch", "case", "break", "continue", "echo", "do", "then", "fi", "done",
)
private val tokenRe = Regex(
    "(//.*|#.*)|(\"(?:[^\"\\\\\\n]|\\\\.)*\"|'(?:[^'\\\\\\n]|\\\\.)*')|(\\b\\d+(?:\\.\\d+)?\\b)|(\\b[A-Za-z_][A-Za-z0-9_]*\\b)",
)

/** Tiny language-agnostic syntax highlighter. */
private fun highlight(code: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in tokenRe.findAll(code)) {
        if (m.range.first > last) append(code.substring(last, m.range.first))
        val g = m.groupValues
        val style = when {
            g[1].isNotEmpty() -> SpanStyle(color = Color(0xFF6B7194), fontStyle = FontStyle.Italic)
            g[2].isNotEmpty() -> SpanStyle(color = C.ok)
            g[3].isNotEmpty() -> SpanStyle(color = C.amber)
            g[4] in keywords -> SpanStyle(color = C.pink)
            code.getOrNull(m.range.last + 1) == '(' -> SpanStyle(color = C.cyan)
            else -> null
        }
        if (style != null) withStyle(style) { append(m.value) } else append(m.value)
        last = m.range.last + 1
    }
    if (last < code.length) append(code.substring(last))
}
