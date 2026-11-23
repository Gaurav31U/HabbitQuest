package com.abyss.habitquest.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.ui.theme.SecondaryColor

/**
 * Renders the small subset of Markdown the AI coach produces: #/##/### headings, "-"/"*" bullets,
 * "1." numbered items, **bold** and *italic*.
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = Color.LightGray,
    fontSize: TextUnit = 13.sp
) {
    val lines = remember(markdown) { markdown.trim().lines() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (raw in lines) {
            val line = raw.trimEnd()
            val trimmed = line.trimStart()
            when {
                trimmed.isEmpty() -> Text("", fontSize = 4.sp)
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length
                    Text(
                        text = inlineMarkdown(trimmed.drop(level).trim()),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (level <= 2) fontSize * 1.35f else fontSize * 1.2f,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    ListRow(marker = "•", body = trimmed.drop(2), color = color, fontSize = fontSize)
                }
                NUMBERED.matches(trimmed) -> {
                    val match = NUMBERED.find(trimmed)!!
                    ListRow(marker = "${match.groupValues[1]}.", body = match.groupValues[2], color = color, fontSize = fontSize)
                }
                else -> Text(
                    text = inlineMarkdown(trimmed),
                    color = color,
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.4f
                )
            }
        }
    }
}

private val NUMBERED = Regex("""^(\d+)[.)]\s+(.*)$""")

@Composable
private fun ListRow(marker: String, body: String, color: Color, fontSize: TextUnit) {
    Row {
        Text(
            text = marker,
            color = SecondaryColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(20.dp)
        )
        Text(
            text = inlineMarkdown(body),
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.4f
        )
    }
}

/** Converts **bold** and *italic* / _italic_ spans into an AnnotatedString. */
fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**"); i += 2
                }
            }
            (text[i] == '*' || text[i] == '_') && i + 1 < text.length && text[i + 1] != ' ' -> {
                val marker = text[i]
                val end = text.indexOf(marker, i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(marker); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    withStyle(SpanStyle(color = SecondaryColor)) { append(text.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append('`'); i++
                }
            }
            else -> {
                append(text[i]); i++
            }
        }
    }
}
