package com.tonebeat.feature.training.ui

import com.google.common.truth.Truth.assertThat
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Test

class MarkdownNotesTest {
    @Test
    fun `parses headings bullets lists code and skips rules`() {
        val blocks = parseMarkdownBlocks(
            """
            ### 更新内容
            **重点** 修复
            - 第一项
            * 第二项
            1. 步骤一
            ---
            > 提示
            ```
            raw code
            ```
            """.trimIndent(),
        )
        assertThat(blocks.map { it.style }).containsExactly(
            NoteBlockStyle.H3,
            NoteBlockStyle.PARAGRAPH,
            NoteBlockStyle.BULLET,
            NoteBlockStyle.BULLET,
            NoteBlockStyle.ORDERED,
            NoteBlockStyle.PARAGRAPH,
            NoteBlockStyle.CODE,
        ).inOrder()
        assertThat(blocks[0].text).isEqualTo("更新内容")
        assertThat(blocks[2].text).isEqualTo("第一项")
        assertThat(blocks[4].text).isEqualTo("1. 步骤一")
        assertThat(blocks[5].text).isEqualTo("提示")
        assertThat(blocks[6].text).isEqualTo("raw code")
        assertThat(blocks.joinToString("\n") { it.text }).doesNotContain("###")
        assertThat(renderInlineMarkdown(blocks[1].text).text).isEqualTo("重点 修复")
    }

    @Test
    fun `inline markdown strips markers and applies styles`() {
        val result = renderInlineMarkdown("**加粗**和 `code` 与 [链接](https://example.com) 及 *斜体*")
        assertThat(result.text).isEqualTo("加粗和 code 与 链接 及 斜体")
        assertThat(result.spanStyles.any { it.item.fontWeight == FontWeight.SemiBold }).isTrue()
        assertThat(result.spanStyles.any { it.item.fontStyle == FontStyle.Italic }).isTrue()
        assertThat(result.text).doesNotContain("**")
        assertThat(result.text).doesNotContain("](")
    }
}
