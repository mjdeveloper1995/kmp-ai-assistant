package dev.mayurjain.saathi

import dev.mayurjain.saathi.ui.components.RelativeTime
import dev.mayurjain.saathi.ui.markdown.Inline
import dev.mayurjain.saathi.ui.markdown.Markdown
import dev.mayurjain.saathi.ui.markdown.MdBlock
import dev.mayurjain.saathi.ui.markdown.MdSpan
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownTest {

    @Test
    fun `parses the blocks models usually write`() {
        val md = """
            ### The 3 things
            Intro line
            continues here.

            - one
            - two
            1. first
            2. second
            > quoted
            ---
            ```kotlin
            val x = 1
            ```
        """.trimIndent()
        assertEquals(
            listOf(
                MdBlock.Heading(3, "The 3 things"),
                MdBlock.Paragraph("Intro line\ncontinues here."),
                MdBlock.Bullets(listOf("one", "two")),
                MdBlock.Numbered(1, listOf("first", "second")),
                MdBlock.Quote("quoted"),
                MdBlock.Rule,
                MdBlock.Code("kotlin", "val x = 1", closed = true),
            ),
            Markdown.parse(md),
        )
    }

    @Test
    fun `an unclosed fence while streaming is already code`() {
        val blocks = Markdown.parse("Here:\n```python\nprint('hi')")
        assertEquals(MdBlock.Code("python", "print('hi')", closed = false), blocks.last())
    }

    @Test
    fun `inline styles code and links`() {
        assertEquals(
            listOf(
                MdSpan.Bold("Bold"), MdSpan.Text(", "), MdSpan.Italic("italic"), MdSpan.Text(", "),
                MdSpan.Code("a**b"), MdSpan.Text(" and "), MdSpan.Link("docs", "https://kotlinlang.org"),
            ),
            Inline.parse("**Bold**, *italic*, `a**b` and [docs](https://kotlinlang.org)"),
        )
    }

    @Test
    fun `bold can wrap inline code`() {
        assertEquals(listOf(MdSpan.Bold("`suspend` functions"), MdSpan.Text(" pause")), Inline.parse("**`suspend` functions** pause"))
        assertEquals("suspend functions pause", Inline.strip("**`suspend` functions** pause"))
    }

    @Test
    fun `stars inside words and math are left alone`() {
        assertEquals(listOf(MdSpan.Text("2 * 3 * 4 and snake_case_name")), Inline.parse("2 * 3 * 4 and snake_case_name"))
    }

    @Test
    fun `plain text strips all markdown`() {
        assertEquals("Title one two code", Markdown.toPlainText("# Title\n- **one**\n- *two*\n```\ncode\n```"))
    }

    @Test
    fun `relative times`() {
        val utc = TimeZone.UTC
        val now = 1_765_200_000_000L // Mon 8 Dec 2025, 13:20 UTC
        assertEquals("Just now", RelativeTime.format(now - 20_000, now, utc))
        assertEquals("5m", RelativeTime.format(now - 5 * 60_000, now, utc))
        assertEquals("3h", RelativeTime.format(now - 3 * 3_600_000, now, utc))
        assertEquals("Yesterday", RelativeTime.format(now - 24 * 3_600_000, now, utc))
        assertEquals("Thu", RelativeTime.format(now - 4 * 86_400_000L, now, utc))
        assertEquals("8 Nov", RelativeTime.format(now - 30 * 86_400_000L, now, utc))
        assertEquals("8 Dec 2024", RelativeTime.format(now - 365 * 86_400_000L, now, utc))
    }
}
