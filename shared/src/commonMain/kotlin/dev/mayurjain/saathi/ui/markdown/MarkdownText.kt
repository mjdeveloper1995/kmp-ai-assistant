package dev.mayurjain.saathi.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    trailingCursor: Boolean = false,
    onCopyCode: (String) -> Unit = {},
) {
    val blocks = remember(markdown) { Markdown.parse(markdown) }
    val body = MaterialTheme.typography.bodyLarge.copy(color = color, lineHeight = 24.sp)
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val link = MaterialTheme.colorScheme.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEachIndexed { index, block ->
            val cursor = trailingCursor && index == blocks.lastIndex
            when (block) {
                is MdBlock.Paragraph -> Text(inline(block.text, codeBg, link, cursor), style = body)
                is MdBlock.Heading -> Text(
                    inline(block.text, codeBg, link, cursor),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }.copy(color = color, fontWeight = FontWeight.Bold),
                )
                is MdBlock.Bullets -> ListBlock(block.items.map { "•" to it }, body, codeBg, link, cursor)
                is MdBlock.Numbered -> ListBlock(
                    block.items.mapIndexed { i, item -> "${block.start + i}." to item },
                    body, codeBg, link, cursor,
                )
                is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                    Text(
                        inline(block.text, codeBg, link, cursor),
                        style = body.copy(fontStyle = FontStyle.Italic, color = color.copy(alpha = 0.85f)),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                is MdBlock.Code -> CodeBlock(block, cursor, onCopyCode)
                MdBlock.Rule -> HorizontalDivider()
            }
        }
        if (blocks.isEmpty() && trailingCursor) Text(CURSOR, style = body)
    }
}

@Composable
private fun ListBlock(
    items: List<Pair<String, String>>,
    style: TextStyle,
    codeBg: Color,
    link: Color,
    cursor: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, (marker, text) ->
            Row {
                Text(marker, style = style.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.width(26.dp))
                Text(inline(text, codeBg, link, cursor && i == items.lastIndex), style = style)
            }
        }
    }
}

@Composable
private fun CodeBlock(block: MdBlock.Code, cursor: Boolean, onCopy: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1E1B2E),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF2A2640)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    block.language ?: "code",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFC4B5FD),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onCopy(block.code) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.ContentCopy, "Copy code", tint = Color(0xFFD4D0E8), modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = highlight(block.code + if (cursor && !block.closed) CURSOR else ""),
                style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.5.sp, lineHeight = 20.sp, color = Color(0xFFE9E7F5)),
                softWrap = false,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
            )
        }
    }
}

private val keywords = Regex(
    "\\b(val|var|fun|class|object|interface|return|if|else|when|for|while|import|package|suspend|override|private|public|data|sealed|const|let|def|function|async|await|true|false|null)\\b",
)
private val strings = Regex("\"[^\"\\n]*\"")
private val comments = Regex("//[^\\n]*|#[^\\n]*")

/** Light syntax colouring: keywords, strings and comments. Enough to make code readable in a chat. */
private fun highlight(code: String): AnnotatedString = buildAnnotatedString {
    append(code)
    keywords.findAll(code).forEach { addStyle(SpanStyle(color = Color(0xFFF0A3FF), fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1) }
    strings.findAll(code).forEach { addStyle(SpanStyle(color = Color(0xFF9EF0C4)), it.range.first, it.range.last + 1) }
    comments.findAll(code).forEach {
        // Only treat # as a comment at the start of a line (Python, shell), not inside text.
        if (it.value.startsWith("#") && it.range.first > 0 && code[it.range.first - 1] != '\n') return@forEach
        addStyle(SpanStyle(color = Color(0xFF8D88A8), fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
    }
}

private fun inline(text: String, codeBg: Color, link: Color, cursor: Boolean): AnnotatedString = buildAnnotatedString {
    appendSpans(Inline.parse(text), codeBg, link)
    if (cursor) append(CURSOR)
}

/** Bold and italic text can hold code or links (`**`suspend` functions**`), so they are parsed again inside. */
private fun AnnotatedString.Builder.appendSpans(spans: List<MdSpan>, codeBg: Color, link: Color) {
    for (span in spans) {
        when (span) {
            is MdSpan.Text -> append(span.text)
            is MdSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendSpans(Inline.parse(span.text), codeBg, link) }
            is MdSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendSpans(Inline.parse(span.text), codeBg, link) }
            is MdSpan.Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, fontSize = 14.sp)) {
                append("\u2009${span.text}\u2009")
            }
            is MdSpan.Link -> withLink(
                LinkAnnotation.Url(span.url, TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline))),
            ) { append(span.text) }
        }
    }
}

private const val CURSOR = " ▍"
