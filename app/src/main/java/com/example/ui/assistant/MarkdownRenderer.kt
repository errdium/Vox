package com.example.ui.assistant

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import kotlinx.coroutines.delay

private sealed interface MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
}

/**
 * Smoothly reveals streaming AI text out of darkness with character-by-character pacing
 * and a soft luminous fade along the emerging bottom edge.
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
                remaining > 90 -> 6
                remaining > 40 -> 4
                remaining > 15 -> 2
                else -> 1
            }
            visibleCount = (visibleCount + step).coerceAtMost(markdown.length)
            delay(16L)
        }
    }

    val displayedText = remember(markdown, visibleCount, isStreaming) {
        if (!isStreaming || visibleCount >= markdown.length) markdown
        else markdown.substring(0, visibleCount.coerceIn(0, markdown.length))
    }

    val edgeFadeStrength by animateFloatAsState(
        targetValue = if (isStreaming) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "stream_dark_reveal"
    )

    MarkdownText(
        markdown = displayedText,
        color = color,
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (edgeFadeStrength > 0.01f && size.height > 20f) {
                    val fadeStart = (size.height - 64f).coerceAtLeast(size.height * 0.45f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White,
                            (fadeStart / size.height).coerceIn(0f, 0.94f) to Color.White,
                            1.0f to Color.White.copy(alpha = 1f - (0.82f * edgeFadeStrength))
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    )
}

@Composable
fun MarkdownText(
    markdown: String,
    color: Color = VoxWhite,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x880B1020),
                        border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxBlueAccentBright
                                )
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(block.code)) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = VoxTextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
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

                is MarkdownBlock.TextBlock -> {
                    val lines = block.text.lines()
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        lines.forEach { line ->
                            when {
                                line.startsWith("### ") -> {
                                    Text(
                                        text = parseInlineMarkdown(line.removePrefix("### ")),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = VoxSansFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = color
                                    )
                                }
                                line.startsWith("## ") -> {
                                    Text(
                                        text = parseInlineMarkdown(line.removePrefix("## ")),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = VoxSansFamily,
                                            fontSize = 18.sp
                                        ),
                                        color = color
                                    )
                                }
                                line.startsWith("# ") -> {
                                    Text(
                                        text = parseInlineMarkdown(line.removePrefix("# ")),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = VoxSansFamily,
                                            fontSize = 20.sp
                                        ),
                                        color = color
                                    )
                                }
                                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                                    val bulletText = line.trimStart().drop(2)
                                    Row(modifier = Modifier.padding(start = 6.dp)) {
                                        Text(
                                            "•  ",
                                            color = VoxBlueAccentBright,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = VoxSansFamily
                                        )
                                        Text(
                                            text = parseInlineMarkdown(bulletText),
                                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                            color = color
                                        )
                                    }
                                }
                                line.isNotBlank() -> {
                                    Text(
                                        text = parseInlineMarkdown(line),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                        color = color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(input: String): List<MarkdownBlock> {
    val result = mutableListOf<MarkdownBlock>()
    val lines = input.lines()
    val textBuf = StringBuilder()
    val codeBuf = StringBuilder()
    var inCode = false
    var codeLang = ""

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                if (textBuf.isNotBlank()) {
                    result.add(MarkdownBlock.TextBlock(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuf.clear()
            } else {
                result.add(MarkdownBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
                codeBuf.clear()
                inCode = false
                codeLang = ""
            }
        } else if (inCode) {
            codeBuf.appendLine(line)
        } else {
            textBuf.appendLine(line)
        }
    }

    if (inCode && codeBuf.isNotEmpty()) {
        result.add(MarkdownBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
    }
    if (textBuf.isNotBlank()) {
        result.add(MarkdownBlock.TextBlock(textBuf.toString().trimEnd()))
    }
    if (result.isEmpty()) {
        result.add(MarkdownBlock.TextBlock(input))
    }
    return result
}

private fun parseInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFamily = VoxSansFamily)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = VoxSansFamily,
                                fontWeight = FontWeight.Medium,
                                background = Color(0x661C2744),
                                color = Color(0xFF9AC5FF)
                            )
                        ) {
                            append(" ${text.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontFamily = VoxSansFamily)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(text[i])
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
}
