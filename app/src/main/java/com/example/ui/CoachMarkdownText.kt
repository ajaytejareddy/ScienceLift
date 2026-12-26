package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal sealed interface CoachMarkdownBlock {
    data class Heading(val text: String) : CoachMarkdownBlock
    data class Bullet(val text: String) : CoachMarkdownBlock
    data class Numbered(val number: String, val text: String) : CoachMarkdownBlock
    data class Paragraph(val text: String) : CoachMarkdownBlock
}

private val HEADING_REGEX = Regex("^#{1,6}\\s+(.+)$")
private val BULLET_REGEX = Regex("^\\s*(?:[*-]|•)\\s+(.+)$")
private val NUMBERED_REGEX = Regex("^\\s*(\\d+\\.)\\s+(.+)$")

internal fun parseCoachMarkdownBlocks(raw: String): List<CoachMarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<CoachMarkdownBlock>()
    val paragraphBuffer = StringBuilder()

    fun flushParagraph() {
        val text = paragraphBuffer.toString().trim()
        if (text.isNotEmpty()) {
            blocks.add(CoachMarkdownBlock.Paragraph(text))
        }
        paragraphBuffer.clear()
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            flushParagraph()
            continue
        }
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks.add(CoachMarkdownBlock.Heading(headingMatch.groupValues[1].trim()))
            continue
        }
        val bulletMatch = BULLET_REGEX.matchEntire(rawLine)
        if (bulletMatch != null) {
            flushParagraph()
            blocks.add(CoachMarkdownBlock.Bullet(bulletMatch.groupValues[1].trim()))
            continue
        }
        val numberedMatch = NUMBERED_REGEX.matchEntire(rawLine)
        if (numberedMatch != null) {
            flushParagraph()
            blocks.add(
                CoachMarkdownBlock.Numbered(
                    number = numberedMatch.groupValues[1],
                    text = numberedMatch.groupValues[2].trim()
                )
            )
            continue
        }
        // Standalone bold section line like "**This week's Back Squat strategy:**" gets its own block
        if (trimmed.startsWith("**") && trimmed.endsWith("**") && trimmed.length > 4 &&
            trimmed.indexOf("**", startIndex = 2) == trimmed.length - 2
        ) {
            flushParagraph()
            blocks.add(CoachMarkdownBlock.Heading(trimmed.substring(2, trimmed.length - 2).trim()))
            continue
        }
        if (paragraphBuffer.isNotEmpty()) {
            paragraphBuffer.append(' ')
        }
        paragraphBuffer.append(trimmed)
    }
    flushParagraph()
    return blocks
}

internal fun parseCoachInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBgColor: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = text.length
    while (i < len) {
        when {
            // Bold: **text** or __text__
            (text.startsWith("**", i) || text.startsWith("__", i)) -> {
                val delim = text.substring(i, i + 2)
                val close = text.indexOf(delim, startIndex = i + 2)
                if (close > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor))
                    append(text.substring(i + 2, close))
                    pop()
                    i = close + 2
                } else if (close == -1 && i + 2 < len) {
                    // Graceful streaming support: render in-progress bold span without raw asterisks
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor))
                    append(text.substring(i + 2))
                    pop()
                    i = len
                } else {
                    i += 2
                }
            }
            // Inline code: `code`
            text[i] == '`' -> {
                val close = text.indexOf('`', startIndex = i + 1)
                if (close > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBgColor,
                            color = boldColor
                        )
                    )
                    append(" ${text.substring(i + 1, close)} ")
                    pop()
                    i = close + 1
                } else {
                    append('`')
                    i++
                }
            }
            // Italic: *text* (only when not a bare space-padded asterisk)
            text[i] == '*' && i + 1 < len && !text[i + 1].isWhitespace() -> {
                val close = text.indexOf('*', startIndex = i + 1)
                if (close > i + 1 && !text[close - 1].isWhitespace()) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, close))
                    pop()
                    i = close + 1
                } else {
                    append('*')
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

@Composable
fun CoachMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    boldColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    codeBgColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val blocks = remember(markdown) { parseCoachMarkdownBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is CoachMarkdownBlock.Heading -> {
                    if (index > 0) {
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = remember(block.text, boldColor, codeBgColor) {
                            parseCoachInlineMarkdown(block.text, boldColor, codeBgColor)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = boldColor
                    )
                }
                is CoachMarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = bodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = remember(block.text, boldColor, codeBgColor) {
                                parseCoachInlineMarkdown(block.text, boldColor, codeBgColor)
                            },
                            style = bodyStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is CoachMarkdownBlock.Numbered -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.number,
                            style = bodyStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = remember(block.text, boldColor, codeBgColor) {
                                parseCoachInlineMarkdown(block.text, boldColor, codeBgColor)
                            },
                            style = bodyStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is CoachMarkdownBlock.Paragraph -> {
                    Text(
                        text = remember(block.text, boldColor, codeBgColor) {
                            parseCoachInlineMarkdown(block.text, boldColor, codeBgColor)
                        },
                        style = bodyStyle,
                        color = textColor
                    )
                }
            }
        }
    }
}
