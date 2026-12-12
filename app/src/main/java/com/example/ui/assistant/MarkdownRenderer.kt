package com.example.ui.assistant

import android.net.Uri
import android.text.Html
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import coil.compose.AsyncImage
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import org.commonmark.Extension
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.CustomNode
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListBlock
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text as MarkdownNodeText
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

private const val LINK_ANNOTATION = "markdown-link"

private val markdownExtensions: List<Extension> = listOf(
    AutolinkExtension.create(),
    StrikethroughExtension.create(),
    TaskListItemsExtension.create(),
    TablesExtension.create()
)

/**
 * Keeps streamed Markdown visible while softly fading its newest lines into view.
 */
@Composable
fun StreamingMarkdownText(
    markdown: String,
    isStreaming: Boolean,
    color: Color = VoxWhite,
    modifier: Modifier = Modifier
) {
    val edgeFadeStrength by animateFloatAsState(
        targetValue = if (isStreaming) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "stream_dark_reveal"
    )

    MarkdownText(
        markdown = markdown,
        color = color,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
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
    val document = remember(markdown) {
        Parser.builder().extensions(markdownExtensions).build().parse(markdown)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        document.children().forEach { node ->
            MarkdownBlockContent(node, color)
        }
    }
}

@Composable
private fun MarkdownBlockContent(node: Node, color: Color) {
    when (node) {
        is Paragraph -> MarkdownParagraph(node, color)
        is Heading -> MarkdownHeading(node, color)
        is FencedCodeBlock -> CodeBlockContent(node.literal, node.info.orEmpty().substringBefore(' '))
        is IndentedCodeBlock -> CodeBlockContent(node.literal, "")
        is BlockQuote -> BlockQuoteContent(node, color)
        is BulletList -> MarkdownList(node, color)
        is OrderedList -> MarkdownList(node, color)
        is TableBlock -> MarkdownTable(node, color)
        is ThematicBreak -> HorizontalDivider(color = VoxDivider)
        is HtmlBlock -> MarkdownAnnotatedText(
            text = htmlToAnnotatedString(node.literal),
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
            color = color
        )
        else -> if (node is CustomNode) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                node.children().forEach { MarkdownBlockContent(it, color) }
            }
        }
    }
}

@Composable
private fun MarkdownHeading(node: Heading, color: Color) {
    val style = when (node.level) {
        1 -> MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold)
        2 -> MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold)
        3 -> MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        4 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    }.copy(fontFamily = VoxSansFamily)
    MarkdownInlineContent(node, style, color)
}

@Composable
private fun MarkdownParagraph(node: Paragraph, color: Color) {
    MarkdownInlineContent(
        node,
        MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
        color
    )
}

@Composable
private fun MarkdownInlineContent(node: Node, style: TextStyle, color: Color) {
    val uriHandler = LocalUriHandler.current
    val pieces = remember(node) {
        buildList {
            var current = AnnotatedString.Builder()
            fun flush() {
                if (current.length > 0) {
                    add(InlinePiece.Text(current.toAnnotatedString()))
                    current = AnnotatedString.Builder()
                }
            }
            val children = node.children()
            var index = 0
            while (index < children.size) {
                when (val child = children[index]) {
                    is Image -> {
                        flush()
                        add(InlinePiece.Image(child.destination, child.title.orEmpty(), child.inlineText()))
                        index++
                    }
                    is HtmlInline -> {
                        val html = StringBuilder()
                        while (index < children.size) {
                            when (val htmlNode = children[index]) {
                                is HtmlInline -> html.append(htmlNode.literal)
                                is MarkdownNodeText -> html.append(Html.escapeHtml(htmlNode.literal))
                                else -> break
                            }
                            index++
                        }
                        current.append(htmlToAnnotatedString(html.toString()))
                    }
                    else -> {
                        current.appendMarkdownNode(child)
                        index++
                    }
                }
            }
            flush()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        pieces.forEach { piece ->
            when (piece) {
                is InlinePiece.Text -> MarkdownAnnotatedText(piece.value, style, color, uriHandler)
                is InlinePiece.Image -> {
                    val imageUrl = safeRemoteImageUrl(piece.destination)
                    if (imageUrl != null) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = piece.title.ifBlank { piece.altText },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                        )
                    } else if (piece.altText.isNotBlank()) {
                        Text(text = piece.altText, style = style, color = color)
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalTextApi::class)
private fun MarkdownAnnotatedText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    uriHandler: androidx.compose.ui.platform.UriHandler = LocalUriHandler.current
) {
    val linkedText = remember(text, color, uriHandler) {
        buildAnnotatedString {
            var cursor = 0
            text.getStringAnnotations(LINK_ANNOTATION, 0, text.length)
                .sortedBy { it.start }
                .forEach { annotation ->
                    if (annotation.start > cursor) {
                        append(text.subSequence(cursor, annotation.start))
                    }
                    val destination = annotation.item
                    val scheme = Uri.parse(destination).scheme?.lowercase()
                    val link = if (scheme in setOf("http", "https", "mailto", "tel")) {
                        LinkAnnotation.Url(
                            url = destination,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = VoxBlueAccentBright,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = { uriHandler.openUri(destination) }
                        )
                    } else {
                        null
                    }
                    if (link != null) {
                        withLink(link) {
                            append(text.subSequence(annotation.start, annotation.end))
                        }
                    } else {
                        append(text.subSequence(annotation.start, annotation.end))
                    }
                    cursor = annotation.end
                }
            if (cursor < text.length) {
                append(text.subSequence(cursor, text.length))
            }
        }
    }

    Text(
        text = linkedText,
        style = style.copy(color = color)
    )
}

private sealed interface InlinePiece {
    data class Text(val value: AnnotatedString) : InlinePiece
    data class Image(val destination: String, val title: String, val altText: String) : InlinePiece
}

@Composable
private fun CodeBlockContent(code: String, language: String) {
    val clipboard = LocalClipboardManager.current
    Surface(
        shape = RoundedCornerShape(18.dp),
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
                if (language.isNotBlank()) {
                    Text(
                        text = language,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxBlueAccentBright
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(code.trimEnd())) },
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
            Text(
                text = code.trimEnd(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                ),
                color = VoxWhite,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
private fun BlockQuoteContent(node: BlockQuote, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.width(3.dp).heightIn(min = 24.dp),
            color = VoxBlueAccentBright,
            shape = RoundedCornerShape(2.dp)
        ) {}
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            node.children().forEach { MarkdownBlockContent(it, color.copy(alpha = 0.88f)) }
        }
    }
}

@Composable
private fun MarkdownList(node: ListBlock, color: Color) {
    val ordered = node is OrderedList
    val start = (node as? OrderedList)?.startNumber ?: 1
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        var index = start
        node.children().filterIsInstance<ListItem>().forEach { item ->
            val taskMarker = item.findTaskMarker()
            val marker = when {
                taskMarker != null -> if (taskMarker.isChecked) "☑" else "☐"
                ordered -> "${index}."
                else -> "•"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = marker,
                    modifier = if (taskMarker != null) {
                        Modifier.testTag(
                            if (taskMarker.isChecked) "markdown_task_checked"
                            else "markdown_task_unchecked"
                        )
                    } else {
                        Modifier
                    },
                    color = if (taskMarker != null) VoxBlueAccentBright else color,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = VoxSansFamily
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item.children().forEach { MarkdownBlockContent(it, color) }
                }
            }
            index++
        }
    }
}

@Composable
private fun MarkdownTable(node: TableBlock, color: Color) {
    val rows = buildList {
        node.children().forEach { section ->
            section.children().filterIsInstance<TableRow>().forEach(::add)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        rows.forEach { row ->
            Row {
                row.children().filterIsInstance<TableCell>().forEach { cell ->
                    Surface(
                        color = if (cell.isHeader) Color(0x553474FF) else Color(0x33141920),
                        border = BorderStroke(0.5.dp, VoxDivider),
                        modifier = Modifier.width(160.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            MarkdownInlineContent(
                                node = cell,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = VoxSansFamily,
                                    fontWeight = if (cell.isHeader) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = when (cell.alignment) {
                                        TableCell.Alignment.CENTER -> TextAlign.Center
                                        TableCell.Alignment.RIGHT -> TextAlign.End
                                        else -> TextAlign.Start
                                    }
                                ),
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Node.children(): List<Node> = buildList {
    var child = firstChild
    while (child != null) {
        add(child)
        child = child.next
    }
}

private fun ListItem.findTaskMarker(): TaskListItemMarker? {
    fun findMarker(node: Node): TaskListItemMarker? {
        if (node is TaskListItemMarker) return node
        node.children().forEach { child ->
            findMarker(child)?.let { return it }
        }
        return null
    }
    return findMarker(this)
}

private fun safeRemoteImageUrl(destination: String): String? {
    val uri = Uri.parse(destination)
    if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.userInfo != null) {
        return null
    }
    return destination
}

private fun htmlToAnnotatedString(html: String): AnnotatedString {
    val spanned = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
    return buildAnnotatedString {
        append(spanned)
        spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
            val start = spanned.getSpanStart(span).coerceAtLeast(0)
            val end = spanned.getSpanEnd(span).coerceAtMost(spanned.length)
            if (start >= end) return@forEach
            val style = when (span) {
                is StyleSpan -> when (span.style) {
                    android.graphics.Typeface.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                    android.graphics.Typeface.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                    android.graphics.Typeface.BOLD_ITALIC -> SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic
                    )
                    else -> null
                }
                is TypefaceSpan -> if (span.family.equals("monospace", ignoreCase = true)) {
                    SpanStyle(fontFamily = FontFamily.Monospace)
                } else null
                is UnderlineSpan -> SpanStyle(textDecoration = TextDecoration.Underline)
                is StrikethroughSpan -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                else -> null
            }
            if (style != null) addStyle(style, start, end)
            if (span is URLSpan) {
                addStyle(
                    SpanStyle(
                        color = VoxBlueAccentBright,
                        textDecoration = TextDecoration.Underline
                    ),
                    start,
                    end
                )
                addStringAnnotation(LINK_ANNOTATION, span.url, start, end)
            }
        }
    }
}

private fun Node.inlineText(): String = buildString {
    fun appendNode(node: Node) {
        when (node) {
            is MarkdownNodeText -> append(node.literal)
            is Code -> append(node.literal)
            is SoftLineBreak, is HardLineBreak -> append(' ')
            is HtmlInline -> append(node.literal)
            is Image -> append(node.inlineText())
            is TaskListItemMarker -> Unit
            else -> node.children().forEach(::appendNode)
        }
    }
    children().forEach(::appendNode)
}

private fun AnnotatedString.Builder.appendMarkdownNode(node: Node) {
    when (node) {
        is MarkdownNodeText -> append(node.literal)
        is Code -> withStyle(
            SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = Color(0x661C2744),
                color = Color(0xFF9AC5FF)
            )
        ) {
            append(" ")
            append(node.literal)
            append(" ")
        }
        is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            node.children().forEach(::appendMarkdownNode)
        }
        is org.commonmark.node.Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            node.children().forEach(::appendMarkdownNode)
        }
        is Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
            node.children().forEach(::appendMarkdownNode)
        }
        is Link -> {
            pushStringAnnotation(LINK_ANNOTATION, node.destination)
            withStyle(
                SpanStyle(
                    color = VoxBlueAccentBright,
                    textDecoration = TextDecoration.Underline
                )
            ) {
                node.children().forEach(::appendMarkdownNode)
            }
            pop()
        }
        is Image -> {
            pushStringAnnotation(LINK_ANNOTATION, node.destination)
            withStyle(
                SpanStyle(
                    color = VoxBlueAccentBright,
                    textDecoration = TextDecoration.Underline
                )
            ) {
                append(node.inlineText())
            }
            pop()
        }
        is SoftLineBreak -> append(' ')
        is HardLineBreak -> append('\n')
        is HtmlInline -> append(node.literal)
        is TaskListItemMarker -> Unit
        else -> node.children().forEach(::appendMarkdownNode)
    }
}
