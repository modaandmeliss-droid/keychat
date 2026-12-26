package dev.keychat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private sealed interface Block {
    data class Code(val text: String, val language: String, val file: String? = null) : Block
    data class Heading(val text: String, val level: Int) : Block
    data class Bullet(val text: String) : Block
    data class Paragraph(val text: String) : Block
}

private fun parseBlocks(source: String): List<Block> {
    val blocks = mutableListOf<Block>()
    val code = StringBuilder()
    val paragraph = StringBuilder()
    var inCode = false
    var language = ""
    var file: String? = null

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += Block.Paragraph(paragraph.toString().trimEnd())
            paragraph.clear()
        }
    }

    for (line in source.lines()) {
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("```") -> {
                if (inCode) {
                    blocks += Block.Code(code.toString().trimEnd(), language, file)
                    code.clear()
                } else {
                    flushParagraph()
                    val info = trimmed.removePrefix("```").trim()
                    language = info.substringBefore(' ')
                    file = info.substringAfter(' ', "").removePrefix("path=")
                        .split('/', '\\').filter { it.isNotBlank() && it != "." && it != ".." }
                        .joinToString("/").ifEmpty { null }
                }
                inCode = !inCode
            }
            inCode -> code.appendLine(line)
            line.isBlank() -> flushParagraph()
            line.startsWith("#") && line.dropWhile { it == '#' }.startsWith(" ") -> {
                flushParagraph()
                val level = line.takeWhile { it == '#' }.length
                blocks += Block.Heading(line.drop(level).trim(), level.coerceAtMost(3))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                blocks += Block.Bullet(trimmed.drop(2))
            }
            else -> paragraph.appendLine(line)
        }
    }
    if (inCode) blocks += Block.Code(code.toString().trimEnd(), language, file) else flushParagraph()
    return blocks
}

// Підтримує лише **жирний** та `код`; незакритий маркер лишається звичайним текстом
private fun inline(text: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        val bold = text.startsWith("**", i)
        if (bold || text[i] == '`') {
            val marker = if (bold) "**" else "`"
            val end = text.indexOf(marker, i + marker.length)
            if (end > i + marker.length) {
                val body = text.substring(i + marker.length, end)
                val style = if (bold) {
                    SpanStyle(fontWeight = FontWeight.Bold)
                } else {
                    SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)
                }
                withStyle(style) { append(body) }
                i = end + marker.length
                continue
            }
        }
        append(text[i])
        i++
    }
}

@Composable
fun Markdown(source: String, modifier: Modifier = Modifier) {
    val blocks = remember(source) { parseBlocks(source) }
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val files = blocks.filterIsInstance<Block.Code>()
            .mapNotNull { code -> code.file?.let { it to code.text } }.toMap()
        for (block in blocks) {
            when (block) {
                is Block.Code -> {
                    block.file?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                    CodeBlock(block.text, block.language)
                }
                is Block.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(inline(block.text, codeBackground), style = style, fontWeight = FontWeight.Bold)
                }
                is Block.Bullet -> Row {
                    Text("•  ", style = MaterialTheme.typography.bodyLarge)
                    Text(inline(block.text, codeBackground), style = MaterialTheme.typography.bodyLarge)
                }
                is Block.Paragraph ->
                    Text(inline(block.text, codeBackground), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (files.isNotEmpty()) ZipButton(files)
    }
}
