package com.example.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSuccess
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import kotlinx.coroutines.delay

enum class TableAlignment {
    LEFT,
    CENTER,
    RIGHT
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Blockquote(val lines: List<String>) : MarkdownBlock
    data class BulletList(val items: List<ListItem>) : MarkdownBlock
    data class OrderedList(val items: List<OrderedListItem>) : MarkdownBlock
    data class TaskList(val items: List<TaskListItem>) : MarkdownBlock
    data class Table(
        val headers: List<String>,
        val alignments: List<TableAlignment>,
        val rows: List<List<String>>
    ) : MarkdownBlock
    data object Divider : MarkdownBlock
}

data class ListItem(val indentLevel: Int, val text: String)
data class OrderedListItem(val indentLevel: Int, val number: Int, val text: String)
data class TaskListItem(val indentLevel: Int, val checked: Boolean, val text: String)

/**
 * Flicker-free streaming Markdown presenter.
 * Avoids offscreen GPU layer churn so chat scrolling and rendering remain smooth during streaming.
 */
@Composable
fun StreamingMarkdownText(
    markdown: String,
    isStreaming: Boolean,
    color: Color = VoxWhite,
    modifier: Modifier = Modifier
) {
    var visibleCount by remember { mutableIntStateOf(if (isStreaming) 0 else markdown.length) }

    LaunchedEffect(markdown, isStreaming) {
        if (!isStreaming) {
            visibleCount = markdown.length
            return@LaunchedEffect
        }
        if (markdown.length < visibleCount) {
            visibleCount = markdown.length
        }
        while (visibleCount < markdown.length) {
            val remaining = markdown.length - visibleCount
            val step = when {
                remaining > 180 -> 14
                remaining > 90 -> 8
                remaining > 36 -> 4
                else -> 2
            }
            visibleCount = (visibleCount + step).coerceAtMost(markdown.length)
            delay(28L)
        }
    }

    val displayedText = remember(markdown, visibleCount, isStreaming) {
        if (!isStreaming || visibleCount >= markdown.length) markdown
        else markdown.substring(0, visibleCount.coerceIn(0, markdown.length))
    }

    MarkdownText(
        markdown = displayedText,
        color = color,
        selectable = !isStreaming,
        modifier = modifier
    )
}

@Composable
fun MarkdownText(
    markdown: String,
    color: Color = VoxWhite,
    selectable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    val content: @Composable () -> Unit = {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            blocks.forEach { block ->
                MarkdownBlockView(block = block, color = color)
            }
        }
    }

    if (selectable) {
        SelectionContainer {
            content()
        }
    } else {
        content()
    }
}

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    color: Color
) {
    val clipboard = LocalClipboardManager.current
    val baseBodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = VoxSansFamily,
        fontSize = 15.5.sp,
        lineHeight = 23.sp
    )

    when (block) {
        is MarkdownBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = VoxSansFamily,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                2 -> MaterialTheme.typography.titleLarge.copy(
                    fontFamily = VoxSansFamily,
                    fontSize = 19.5.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                3 -> MaterialTheme.typography.titleMedium.copy(
                    fontFamily = VoxSansFamily,
                    fontSize = 17.5.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
                else -> MaterialTheme.typography.titleSmall.copy(
                    fontFamily = VoxSansFamily,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = parseInlineMarkdown(block.text),
                style = style,
                color = color,
                modifier = Modifier.padding(top = if (block.level <= 2) 4.dp else 2.dp)
            )
        }

        is MarkdownBlock.Paragraph -> {
            Text(
                text = parseInlineMarkdown(block.text),
                style = baseBodyStyle,
                color = color
            )
        }

        is MarkdownBlock.Divider -> {
            HorizontalDivider(
                thickness = 1.dp,
                color = VoxWhite.copy(alpha = 0.16f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        is MarkdownBlock.Blockquote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x4419284A))
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(VoxBlueAccentBright)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    block.lines.forEach { quoteLine ->
                        if (quoteLine.isNotBlank()) {
                            Text(
                                text = parseInlineMarkdown(quoteLine),
                                style = baseBodyStyle.copy(
                                    fontStyle = FontStyle.Italic,
                                    color = color.copy(alpha = 0.92f)
                                ),
                                color = color.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }

        is MarkdownBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                block.items.forEach { item ->
                    val indentDp = (item.indentLevel.coerceAtMost(4) * 16).dp
                    val bulletGlyph = when (item.indentLevel % 3) {
                        0 -> "•"
                        1 -> "◦"
                        else -> "▪"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp + indentDp),
                        verticalAlignment = Alignment.Top
                    ) {
                        DisableSelection {
                            Text(
                                text = "$bulletGlyph  ",
                                color = VoxBlueAccentBright,
                                fontWeight = FontWeight.Bold,
                                fontFamily = VoxSansFamily,
                                fontSize = 15.5.sp,
                                lineHeight = 23.sp
                            )
                        }
                        Text(
                            text = parseInlineMarkdown(item.text),
                            style = baseBodyStyle,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        is MarkdownBlock.OrderedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                block.items.forEach { item ->
                    val indentDp = (item.indentLevel.coerceAtMost(4) * 16).dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp + indentDp),
                        verticalAlignment = Alignment.Top
                    ) {
                        DisableSelection {
                            Text(
                                text = "${item.number}. ",
                                color = VoxBlueAccentBright,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = VoxSansFamily,
                                fontSize = 15.5.sp,
                                lineHeight = 23.sp,
                                modifier = Modifier.widthIn(min = 24.dp)
                            )
                        }
                        Text(
                            text = parseInlineMarkdown(item.text),
                            style = baseBodyStyle,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        is MarkdownBlock.TaskList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { item ->
                    val indentDp = (item.indentLevel.coerceAtMost(4) * 16).dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp + indentDp),
                        verticalAlignment = Alignment.Top
                    ) {
                        DisableSelection {
                            Box(
                                modifier = Modifier
                                    .padding(top = 3.dp, end = 8.dp)
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (item.checked) VoxBlueAccent else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (item.checked) VoxBlueAccentBright else VoxTextSecondary,
                                        shape = RoundedCornerShape(5.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.checked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = parseInlineMarkdown(item.text),
                            style = baseBodyStyle.copy(
                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.checked) color.copy(alpha = 0.65f) else color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        is MarkdownBlock.CodeBlock -> {
            var copied by remember(block.code) { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    delay(1500L)
                    copied = false
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0x990A0F1F),
                border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("markdown_code_block")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DisableSelection {
                            Text(
                                text = block.language.ifBlank { "code" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = VoxBlueAccentBright
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(block.code))
                                    copied = true
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy code",
                                    tint = if (copied) VoxSuccess else VoxTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = block.code,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = VoxSansFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = VoxWhite,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }
            }
        }

        is MarkdownBlock.Table -> {
            val colCount = maxOf(
                block.headers.size,
                block.rows.maxOfOrNull { it.size } ?: 0
            ).coerceAtLeast(1)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0x770C1428),
                border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("markdown_table")
            ) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .background(Color(0x5518294F))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        for (c in 0 until colCount) {
                            val cellText = block.headers.getOrElse(c) { "" }
                            val align = tableTextAlign(block.alignments.getOrElse(c) { TableAlignment.LEFT })
                            Text(
                                text = parseInlineMarkdown(cellText),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = align
                                ),
                                color = VoxBlueAccentBright,
                                modifier = Modifier.widthIn(min = 96.dp, max = 220.dp)
                            )
                        }
                    }

                    block.rows.forEachIndexed { idx, row ->
                        HorizontalDivider(thickness = 0.8.dp, color = VoxDivider.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .background(if (idx % 2 == 1) Color(0x2214203C) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            for (c in 0 until colCount) {
                                val cellText = row.getOrElse(c) { "" }
                                val align = tableTextAlign(block.alignments.getOrElse(c) { TableAlignment.LEFT })
                                Text(
                                    text = parseInlineMarkdown(cellText),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = VoxSansFamily,
                                        textAlign = align
                                    ),
                                    color = color,
                                    modifier = Modifier.widthIn(min = 96.dp, max = 220.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tableTextAlign(align: TableAlignment): TextAlign = when (align) {
    TableAlignment.LEFT -> TextAlign.Start
    TableAlignment.CENTER -> TextAlign.Center
    TableAlignment.RIGHT -> TextAlign.End
}

private val headingRegex = Regex("^ {0,3}(#{1,6})\\s+(.+?)\\s*#*\\s*$")
private val dividerRegex = Regex("^ {0,3}([-*_])(\\s*\\1){2,}\\s*$")
private val taskItemRegex = Regex("^(\\s*)[-*+]\\s+\\[([ xX])]\\s+(.*)$")
private val bulletItemRegex = Regex("^(\\s*)[-*+]\\s+(.*)$")
private val orderedItemRegex = Regex("^(\\s*)(\\d{1,4})[.)]\\s+(.*)$")
private val tableSeparatorCellRegex = Regex("^:?-{1,}:?$")

fun parseMarkdownBlocks(input: String): List<MarkdownBlock> {
    if (input.isEmpty()) return emptyList()
    val lines = input.replace("\r\n", "\n").lines()
    val result = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trimStart()

        // Skip blank lines
        if (line.isBlank()) {
            i++
            continue
        }

        // 1. Fenced code block (``` or ~~~)
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val fence = if (trimmed.startsWith("```")) "```" else "~~~"
            val lang = trimmed.removePrefix(fence).trim()
            val codeBuf = StringBuilder()
            i++
            while (i < lines.size) {
                if (lines[i].trimStart().startsWith(fence)) {
                    i++
                    break
                }
                if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                codeBuf.append(lines[i])
                i++
            }
            result.add(MarkdownBlock.CodeBlock(lang, codeBuf.toString()))
            continue
        }

        // 2. Horizontal rule
        if (dividerRegex.matches(line)) {
            result.add(MarkdownBlock.Divider)
            i++
            continue
        }

        // 3. Heading
        val headingMatch = headingRegex.matchEntire(line)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length
            val text = headingMatch.groupValues[2].trim()
            result.add(MarkdownBlock.Heading(level, text))
            i++
            continue
        }

        // 4. GFM Table (header + separator row)
        if (i + 1 < lines.size && line.contains('|') && isTableSeparatorLine(lines[i + 1])) {
            val headers = splitTableRow(line)
            val alignments = parseTableAlignments(lines[i + 1])
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].isNotBlank() && lines[i].contains('|')) {
                rows.add(splitTableRow(lines[i]))
                i++
            }
            result.add(MarkdownBlock.Table(headers, alignments, rows))
            continue
        }

        // 5. Blockquote
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                var stripped = lines[i].trimStart().removePrefix(">")
                if (stripped.startsWith(" ")) stripped = stripped.drop(1)
                quoteLines.add(stripped)
                i++
            }
            result.add(MarkdownBlock.Blockquote(quoteLines))
            continue
        }

        // 6. Task list
        if (taskItemRegex.matches(line)) {
            val items = mutableListOf<TaskListItem>()
            while (i < lines.size) {
                val m = taskItemRegex.matchEntire(lines[i]) ?: break
                val indent = m.groupValues[1].length / 2
                val checked = m.groupValues[2].equals("x", ignoreCase = true)
                items.add(TaskListItem(indent, checked, m.groupValues[3]))
                i++
            }
            result.add(MarkdownBlock.TaskList(items))
            continue
        }

        // 7. Unordered list
        if (bulletItemRegex.matches(line)) {
            val items = mutableListOf<ListItem>()
            while (i < lines.size && !taskItemRegex.matches(lines[i])) {
                val m = bulletItemRegex.matchEntire(lines[i]) ?: break
                val indent = m.groupValues[1].length / 2
                items.add(ListItem(indent, m.groupValues[2]))
                i++
            }
            result.add(MarkdownBlock.BulletList(items))
            continue
        }

        // 8. Ordered list
        if (orderedItemRegex.matches(line)) {
            val items = mutableListOf<OrderedListItem>()
            while (i < lines.size) {
                val m = orderedItemRegex.matchEntire(lines[i]) ?: break
                val indent = m.groupValues[1].length / 2
                val num = m.groupValues[2].toIntOrNull() ?: (items.size + 1)
                items.add(OrderedListItem(indent, num, m.groupValues[3]))
                i++
            }
            result.add(MarkdownBlock.OrderedList(items))
            continue
        }

        // 9. Paragraph: collect until blank line or start of another block construct
        val paraBuf = StringBuilder()
        while (i < lines.size) {
            val cur = lines[i]
            if (cur.isBlank()) break
            val curTrim = cur.trimStart()
            if (paraBuf.isNotEmpty() && (
                    curTrim.startsWith("```") ||
                        curTrim.startsWith("~~~") ||
                        curTrim.startsWith(">") ||
                        headingRegex.matches(cur) ||
                        dividerRegex.matches(cur) ||
                        taskItemRegex.matches(cur) ||
                        bulletItemRegex.matches(cur) ||
                        orderedItemRegex.matches(cur) ||
                        (i + 1 < lines.size && cur.contains('|') && isTableSeparatorLine(lines[i + 1]))
                    )
            ) {
                break
            }
            if (paraBuf.isNotEmpty()) {
                paraBuf.append('\n')
            }
            paraBuf.append(cur)
            i++
        }
        result.add(MarkdownBlock.Paragraph(paraBuf.toString()))
    }

    return result
}

private fun splitTableRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.drop(1)
    if (s.endsWith("|")) s = s.dropLast(1)
    return s.split('|').map { it.trim() }
}

private fun isTableSeparatorLine(line: String): Boolean {
    if (!line.contains('|')) return false
    val cells = splitTableRow(line)
    return cells.isNotEmpty() && cells.all { tableSeparatorCellRegex.matches(it) }
}

private fun parseTableAlignments(line: String): List<TableAlignment> {
    return splitTableRow(line).map { cell ->
        val left = cell.startsWith(":")
        val right = cell.endsWith(":")
        when {
            left && right -> TableAlignment.CENTER
            right -> TableAlignment.RIGHT
            else -> TableAlignment.LEFT
        }
    }
}

fun parseInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        appendInlineMarkdown(text, 0, text.length)
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    start: Int,
    end: Int
) {
    var i = start
    while (i < end) {
        val c = text[i]

        // 1. Backslash escape
        if (c == '\\' && i + 1 < end && text[i + 1] in "\\`*_{}[]()#+-.!~|") {
            append(text[i + 1])
            i += 2
            continue
        }

        // 2. Inline code (` or ``)
        if (c == '`') {
            val tickCount = if (i + 1 < end && text[i + 1] == '`') 2 else 1
            val delim = if (tickCount == 2) "``" else "`"
            val closeIdx = text.indexOf(delim, i + tickCount)
            if (closeIdx in (i + tickCount)..end - tickCount) {
                val codeSlice = text.substring(i + tickCount, closeIdx).trim()
                withStyle(
                    SpanStyle(
                        fontFamily = VoxSansFamily,
                        fontWeight = FontWeight.Medium,
                        background = Color(0x701B2A4D),
                        color = Color(0xFF9AC5FF)
                    )
                ) {
                    append(" $codeSlice ")
                }
                i = closeIdx + tickCount
                continue
            }
        }

        // 3. Markdown image syntax ![alt](url) -> render readable badge
        if (c == '!' && i + 1 < end && text[i + 1] == '[') {
            val labelEnd = text.indexOf(']', i + 2)
            if (labelEnd in (i + 2) until end && labelEnd + 1 < end && text[labelEnd + 1] == '(') {
                val urlEnd = findClosingParen(text, labelEnd + 2, end)
                if (urlEnd != -1) {
                    val alt = text.substring(i + 2, labelEnd).ifBlank { "Image" }
                    val url = text.substring(labelEnd + 2, urlEnd).trim()
                    appendLinkOrText(alt, url)
                    i = urlEnd + 1
                    continue
                }
            }
        }

        // 4. Markdown link [label](url)
        if (c == '[') {
            val labelEnd = text.indexOf(']', i + 1)
            if (labelEnd in (i + 1) until end && labelEnd + 1 < end && text[labelEnd + 1] == '(') {
                val urlEnd = findClosingParen(text, labelEnd + 2, end)
                if (urlEnd != -1) {
                    val label = text.substring(i + 1, labelEnd)
                    val url = text.substring(labelEnd + 2, urlEnd).trim()
                    appendLinkOrText(label, url)
                    i = urlEnd + 1
                    continue
                }
            }
        }

        // 5. Bold + Italic (*** or ___)
        if ((text.startsWith("***", i) && i + 3 <= end) || (text.startsWith("___", i) && i + 3 <= end)) {
            val delim = text.substring(i, i + 3)
            val closeIdx = text.indexOf(delim, i + 3)
            if (closeIdx in (i + 4)..end - 3) {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontFamily = VoxSansFamily
                    )
                ) {
                    appendInlineMarkdown(text, i + 3, closeIdx)
                }
                i = closeIdx + 3
                continue
            }
        }

        // 6. Bold (** or __)
        if (text.startsWith("**", i) && i + 2 <= end) {
            val closeIdx = text.indexOf("**", i + 2)
            if (closeIdx in (i + 3)..end - 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFamily = VoxSansFamily)) {
                    appendInlineMarkdown(text, i + 2, closeIdx)
                }
                i = closeIdx + 2
                continue
            }
        }
        if (text.startsWith("__", i) && i + 2 <= end && isDelimiterLeftBoundary(text, i, start)) {
            val closeIdx = findRightBoundedDelimiter(text, "__", i + 2, end)
            if (closeIdx != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFamily = VoxSansFamily)) {
                    appendInlineMarkdown(text, i + 2, closeIdx)
                }
                i = closeIdx + 2
                continue
            }
        }

        // 7. Strikethrough (~~)
        if (text.startsWith("~~", i) && i + 2 <= end) {
            val closeIdx = text.indexOf("~~", i + 2)
            if (closeIdx in (i + 3)..end - 2) {
                withStyle(
                    SpanStyle(
                        textDecoration = TextDecoration.LineThrough,
                        color = VoxTextSecondary,
                        fontFamily = VoxSansFamily
                    )
                ) {
                    appendInlineMarkdown(text, i + 2, closeIdx)
                }
                i = closeIdx + 2
                continue
            }
        }

        // 8. Italic (* or _)
        if (c == '*' && !(i + 1 < end && text[i + 1] == '*')) {
            val closeIdx = text.indexOf('*', i + 1)
            if (closeIdx in (i + 2) until end && text.substring(i + 1, closeIdx).isNotBlank()) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontFamily = VoxSansFamily)) {
                    appendInlineMarkdown(text, i + 1, closeIdx)
                }
                i = closeIdx + 1
                continue
            }
        }
        if (c == '_' && !(i + 1 < end && text[i + 1] == '_') && isDelimiterLeftBoundary(text, i, start)) {
            val closeIdx = findRightBoundedDelimiter(text, "_", i + 1, end)
            if (closeIdx != -1 && text.substring(i + 1, closeIdx).isNotBlank()) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontFamily = VoxSansFamily)) {
                    appendInlineMarkdown(text, i + 1, closeIdx)
                }
                i = closeIdx + 1
                continue
            }
        }

        append(c)
        i++
    }
}

private fun AnnotatedString.Builder.appendLinkOrText(label: String, rawUrl: String) {
    val isSafeUrl = rawUrl.startsWith("https://", ignoreCase = true) ||
        rawUrl.startsWith("http://", ignoreCase = true) ||
        rawUrl.startsWith("mailto:", ignoreCase = true)
    if (isSafeUrl) {
        val linkAnnotation = LinkAnnotation.Url(
            url = rawUrl,
            styles = TextLinkStyles(
                style = SpanStyle(
                    color = VoxBlueAccentBright,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline,
                    fontFamily = VoxSansFamily
                )
            )
        )
        pushLink(linkAnnotation)
        appendInlineMarkdown(label, 0, label.length)
        pop()
    } else {
        withStyle(
            SpanStyle(
                color = VoxBlueAccentBright,
                textDecoration = TextDecoration.Underline,
                fontFamily = VoxSansFamily
            )
        ) {
            appendInlineMarkdown(label, 0, label.length)
        }
    }
}

private fun findClosingParen(text: String, start: Int, end: Int): Int {
    var depth = 0
    for (idx in start until end) {
        when (text[idx]) {
            '(' -> depth++
            ')' -> {
                if (depth == 0) return idx
                depth--
            }
        }
    }
    return -1
}

private fun isDelimiterLeftBoundary(text: String, idx: Int, minStart: Int): Boolean {
    if (idx <= minStart) return true
    val prev = text[idx - 1]
    return !prev.isLetterOrDigit()
}

private fun findRightBoundedDelimiter(text: String, delim: String, searchFrom: Int, end: Int): Int {
    var idx = searchFrom
    while (idx <= end - delim.length) {
        val found = text.indexOf(delim, idx)
        if (found == -1 || found > end - delim.length) return -1
        val afterIdx = found + delim.length
        val afterOk = afterIdx >= end || !text[afterIdx].isLetterOrDigit()
        if (found > searchFrom && afterOk) {
            return found
        }
        idx = found + 1
    }
    return -1
}
