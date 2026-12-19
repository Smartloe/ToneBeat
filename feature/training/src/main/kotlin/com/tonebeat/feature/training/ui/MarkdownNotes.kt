package com.tonebeat.feature.training.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

enum class NoteBlockStyle {
    H1,
    H2,
    H3,
    BULLET,
    ORDERED,
    PARAGRAPH,
    CODE,
}

data class NoteBlock(
    val style: NoteBlockStyle,
    val text: String,
)

private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.*?)\s*#*\s*$""")
private val BULLET_REGEX = Regex("""^[-*+]\s+(.*)$""")
private val ORDERED_REGEX = Regex("""^(\d+)[.)]\s+(.*)$""")
private val HORIZONTAL_RULE_REGEX = Regex("""^([-*_])\1{2,}$""")
private val HTML_TAG_REGEX = Regex("""</?[A-Za-z][^>]*>""")

/**
 * Small Markdown-to-blocks parser for release notes. It intentionally covers
 * the subset used in GitHub release descriptions: headings, bullets, ordered
 * lists, fenced code, blockquotes and plain paragraphs. Inline formatting is
 * handled by [renderInlineMarkdown].
 */
fun parseMarkdownBlocks(markdown: String): List<NoteBlock> {
    val blocks = mutableListOf<NoteBlock>()
    var inCode = false
    markdown.replace("\r\n", "\n").lines().forEach { rawLine ->
        val trimmedStart = rawLine.trimStart()
        if (trimmedStart.startsWith("```")) {
            inCode = !inCode
            return@forEach
        }
        if (inCode) {
            blocks += NoteBlock(NoteBlockStyle.CODE, rawLine.trimEnd())
            return@forEach
        }
        val line = rawLine.trimEnd()
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@forEach
        if (HORIZONTAL_RULE_REGEX.matches(trimmed)) return@forEach

        val heading = HEADING_REGEX.matchEntire(trimmed)
        if (heading != null) {
            val level = heading.groupValues[1].length
            val style = when {
                level <= 1 -> NoteBlockStyle.H1
                level == 2 -> NoteBlockStyle.H2
                else -> NoteBlockStyle.H3
            }
            blocks += NoteBlock(style, cleanBlockText(heading.groupValues[2]))
            return@forEach
        }
        val bullet = BULLET_REGEX.matchEntire(trimmed)
        if (bullet != null) {
            blocks += NoteBlock(NoteBlockStyle.BULLET, cleanBlockText(bullet.groupValues[1]))
            return@forEach
        }
        val ordered = ORDERED_REGEX.matchEntire(trimmed)
        if (ordered != null) {
            blocks += NoteBlock(
                NoteBlockStyle.ORDERED,
                "${ordered.groupValues[1]}. ${cleanBlockText(ordered.groupValues[2])}",
            )
            return@forEach
        }
        if (trimmed.startsWith(">")) {
            blocks += NoteBlock(NoteBlockStyle.PARAGRAPH, cleanBlockText(trimmed.trimStart('>', ' ')))
            return@forEach
        }
        blocks += NoteBlock(NoteBlockStyle.PARAGRAPH, cleanBlockText(trimmed))
    }
    return blocks
}

private fun cleanBlockText(text: String): String =
    HTML_TAG_REGEX.replace(text, "").trim()

/**
 * Converts inline Markdown (bold, italic, inline code and links) into an
 * AnnotatedString so release notes never show raw `**` or `[]()` markers.
 */
fun renderInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val cleaned = HTML_TAG_REGEX.replace(text, "")
    var index = 0
    while (index < cleaned.length) {
        when {
            cleaned.startsWith("**", index) -> {
                val end = cleaned.indexOf("**", index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(cleaned.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append(cleaned[index])
                    index++
                }
            }

            cleaned[index] == '`' -> {
                val end = cleaned.indexOf('`', index + 1)
                if (end > index + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                        append(cleaned.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(cleaned[index])
                    index++
                }
            }

            cleaned[index] == '[' -> {
                val closeLabel = cleaned.indexOf(']', index + 1)
                val openUrl = if (closeLabel > 0 && closeLabel + 1 < cleaned.length) {
                    cleaned.indexOf('(', closeLabel + 1)
                } else {
                    -1
                }
                val closeUrl = if (openUrl == closeLabel + 1) cleaned.indexOf(')', openUrl + 1) else -1
                if (closeLabel > index + 1 && openUrl == closeLabel + 1 && closeUrl > openUrl + 1) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                        append(cleaned.substring(index + 1, closeLabel))
                    }
                    index = closeUrl + 1
                } else {
                    append(cleaned[index])
                    index++
                }
            }

            cleaned[index] == '*' || cleaned[index] == '_' -> {
                val marker = cleaned[index]
                val end = cleaned.indexOf(marker, index + 1)
                if (end > index + 1 && !cleaned.startsWith("**", end)) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(cleaned.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(cleaned[index])
                    index++
                }
            }

            else -> {
                append(cleaned[index])
                index++
            }
        }
    }
}

@Composable
fun MarkdownNotes(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEach { block ->
            when (block.style) {
                NoteBlockStyle.H1 -> Text(
                    text = renderInlineMarkdown(block.text),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                NoteBlockStyle.H2 -> Text(
                    text = renderInlineMarkdown(block.text),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                NoteBlockStyle.H3 -> Text(
                    text = renderInlineMarkdown(block.text),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                NoteBlockStyle.BULLET -> Row {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text(
                        text = renderInlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }

                NoteBlockStyle.ORDERED, NoteBlockStyle.PARAGRAPH -> Text(
                    text = renderInlineMarkdown(block.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                NoteBlockStyle.CODE -> Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
