package dev.mayurjain.saathi.ui.markdown

/**
 * A small Markdown parser for chat answers. It covers what models actually write:
 * headings, paragraphs, bullet and numbered lists, block quotes, rules and fenced code,
 * and it copes with half-written Markdown while an answer is still streaming
 * (an unclosed ``` fence is shown as code straight away).
 */
sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullets(val items: List<String>) : MdBlock
    data class Numbered(val start: Int, val items: List<String>) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String?, val code: String, val closed: Boolean) : MdBlock
    data object Rule : MdBlock
}

object Markdown {
    private val heading = Regex("^(#{1,6})\\s+(.*)$")
    private val bullet = Regex("^\\s*[-*+]\\s+(.*)$")
    private val numbered = Regex("^\\s*(\\d{1,3})[.)]\\s+(.*)$")
    private val rule = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")

    fun parse(source: String): List<MdBlock> {
        val lines = source.replace("\r\n", "\n").split('\n')
        val blocks = mutableListOf<MdBlock>()
        val paragraph = mutableListOf<String>()
        var i = 0

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks += MdBlock.Paragraph(paragraph.joinToString("\n").trim())
                paragraph.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") || trimmed.startsWith("~~~") -> {
                    flushParagraph()
                    val fence = trimmed.take(3)
                    val language = trimmed.drop(3).trim().takeIf { it.isNotEmpty() }
                    val code = mutableListOf<String>()
                    i++
                    var closed = false
                    while (i < lines.size) {
                        if (lines[i].trim().startsWith(fence)) {
                            closed = true
                            break
                        }
                        code += lines[i]
                        i++
                    }
                    blocks += MdBlock.Code(language, code.joinToString("\n").trimEnd(), closed)
                }
                trimmed.isEmpty() -> flushParagraph()
                rule.matches(line) && paragraph.isEmpty() -> blocks += MdBlock.Rule
                heading.matches(trimmed) -> {
                    flushParagraph()
                    val match = heading.find(trimmed)!!
                    blocks += MdBlock.Heading(match.groupValues[1].length, match.groupValues[2].trim().trimEnd('#').trim())
                }
                bullet.matches(line) -> {
                    flushParagraph()
                    val items = mutableListOf<String>()
                    while (i < lines.size && bullet.matches(lines[i])) {
                        items += bullet.find(lines[i])!!.groupValues[1].trim()
                        i++
                    }
                    blocks += MdBlock.Bullets(items)
                    continue
                }
                numbered.matches(line) -> {
                    flushParagraph()
                    val start = numbered.find(line)!!.groupValues[1].toInt()
                    val items = mutableListOf<String>()
                    while (i < lines.size && numbered.matches(lines[i])) {
                        items += numbered.find(lines[i])!!.groupValues[2].trim()
                        i++
                    }
                    blocks += MdBlock.Numbered(start, items)
                    continue
                }
                trimmed.startsWith(">") -> {
                    flushParagraph()
                    val quote = mutableListOf<String>()
                    while (i < lines.size && lines[i].trim().startsWith(">")) {
                        quote += lines[i].trim().removePrefix(">").trim()
                        i++
                    }
                    blocks += MdBlock.Quote(quote.joinToString("\n"))
                    continue
                }
                else -> paragraph += line
            }
            i++
        }
        flushParagraph()
        return blocks
    }

    /** Plain text for previews and titles: no `**`, backticks or link syntax. */
    fun toPlainText(source: String): String =
        parse(source).joinToString(" ") { block ->
            when (block) {
                is MdBlock.Paragraph -> block.text
                is MdBlock.Heading -> block.text
                is MdBlock.Bullets -> block.items.joinToString(" ")
                is MdBlock.Numbered -> block.items.joinToString(" ")
                is MdBlock.Quote -> block.text
                is MdBlock.Code -> block.code
                MdBlock.Rule -> ""
            }
        }.let(Inline::strip).replace(Regex("\\s+"), " ").trim()
}

/** Inline spans inside a block. */
sealed interface MdSpan {
    data class Text(val text: String) : MdSpan
    data class Bold(val text: String) : MdSpan
    data class Italic(val text: String) : MdSpan
    data class Code(val text: String) : MdSpan
    data class Link(val text: String, val url: String) : MdSpan
}

object Inline {
    // Order matters: code first so `**` inside code stays literal.
    private val token = Regex(
        "`([^`]+)`" +
            "|\\*\\*(.+?)\\*\\*" +
            "|__(.+?)__" +
            "|\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)" +
            "|(?<![\\w*])\\*(?!\\s)(.+?)(?<!\\s)\\*(?!\\w)" +
            "|(?<![\\w_])_(?!\\s)(.+?)(?<!\\s)_(?!\\w)",
    )

    fun parse(text: String): List<MdSpan> {
        val spans = mutableListOf<MdSpan>()
        var last = 0
        for (m in token.findAll(text)) {
            if (m.range.first > last) spans += MdSpan.Text(text.substring(last, m.range.first))
            val g = m.groupValues
            spans += when {
                g[1].isNotEmpty() -> MdSpan.Code(g[1])
                g[2].isNotEmpty() -> MdSpan.Bold(g[2])
                g[3].isNotEmpty() -> MdSpan.Bold(g[3])
                g[4].isNotEmpty() -> MdSpan.Link(g[4], g[5])
                g[6].isNotEmpty() -> MdSpan.Italic(g[6])
                else -> MdSpan.Italic(g[7])
            }
            last = m.range.last + 1
        }
        if (last < text.length) spans += MdSpan.Text(text.substring(last))
        return spans.mergeText()
    }

    fun strip(text: String): String = parse(text).joinToString("") {
        when (it) {
            is MdSpan.Text -> it.text
            is MdSpan.Bold -> strip(it.text)
            is MdSpan.Italic -> strip(it.text)
            is MdSpan.Code -> it.text
            is MdSpan.Link -> it.text
        }
    }

    private fun List<MdSpan>.mergeText(): List<MdSpan> {
        val out = mutableListOf<MdSpan>()
        for (span in this) {
            val prev = out.lastOrNull()
            if (span is MdSpan.Text && prev is MdSpan.Text) out[out.lastIndex] = MdSpan.Text(prev.text + span.text)
            else out += span
        }
        return out
    }
}
