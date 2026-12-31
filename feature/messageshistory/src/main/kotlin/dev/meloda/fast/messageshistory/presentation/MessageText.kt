package dev.meloda.fast.messageshistory.presentation

import dev.meloda.fast.ui.components.ExternalLinks
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.LinkAnnotation
import android.util.Patterns
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp

@Composable
fun MessageTextContainer(
    modifier: Modifier = Modifier,
    text: AnnotatedString?,
    isOut: Boolean,
    isSelected: Boolean,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    if (text == null) return

    if (isSelected) {
        SelectionContainer {
            MessageText(
                modifier = modifier,
                text = text,
                isOut = isOut,
                onTextLayout = onTextLayout,
            )
        }
    } else {
        MessageText(
            modifier = modifier,
            text = text,
            isOut = isOut,
            onTextLayout = onTextLayout,
        )
    }
}

@Composable
fun MessageText(
    modifier: Modifier = Modifier,
    text: AnnotatedString,
    isOut: Boolean,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val replacedColor = if (isOut) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }

    val newText = remember(text) {
        val builder = AnnotatedString.Builder(text)

        text.spanStyles.map { spanStyleRange ->
            val updatedSpanStyle =
                if (spanStyleRange.item.color == Color.Red) {
                    spanStyleRange.item.copy(color = replacedColor)
                } else {
                    spanStyleRange.item
                }

            builder.addStyle(
                style = updatedSpanStyle,
                start = spanStyleRange.start,
                end = spanStyleRange.end
            )
        }

        text.paragraphStyles.forEach { style ->
            builder.addStyle(
                style = style.item,
                start = style.start,
                end = style.end
            )
        }

        addLinks(builder, text)

        builder.toAnnotatedString()
    }

    // 17 sp text with ~1.2 line spacing.
    val textStyle = remember {
        TextStyle(
            fontSize = 17.sp,
            lineHeight = 20.sp,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        )
    }

    Text(
        text = newText,
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge.merge(textStyle),
        onTextLayout = onTextLayout,
    )
}

@Preview
@Composable
private fun MessageTextPreview() {
    MessageTextContainer(
        modifier = Modifier,
        text = AnnotatedString("Some cool text"),
        isOut = true,
        isSelected = false
    )
}

/** Links VK marked up in format_data come as string annotations with the URL as the item. */
private fun String.looksLikeUrl(): Boolean = Patterns.WEB_URL.matcher(this).matches()

private fun String.withScheme(): String = if (contains("://")) this else "https://$this"

/** The first link in [text], of those [MessageText] makes tappable. */
internal fun findFirstLink(text: AnnotatedString): String? {
    val marked = text.getStringAnnotations(0, text.length)
        .filter { it.item.looksLikeUrl() }
        .map { it.start to it.item }
    val typed = findTextLinks(text.text).map { it.first to text.text.substring(it) }
    // The address VK marked up goes before the text it is hidden under
    return (marked + typed).minByOrNull { it.first }?.second?.withScheme()
}

/**
 * Makes links in [text] tappable: the ones VK marked up and plain addresses
 * typed in the text. A tap asks whether to open the link, see [ExternalLinks].
 */
private fun addLinks(builder: AnnotatedString.Builder, text: AnnotatedString) {
    val taken = mutableListOf<IntRange>()

    fun link(url: String, start: Int, end: Int, underline: Boolean) {
        val target = url.withScheme()
        builder.addLink(
            LinkAnnotation.Clickable(
                tag = target,
                styles = if (underline) {
                    TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
                } else null,
                linkInteractionListener = { ExternalLinks.open(target) }
            ),
            start = start,
            end = end
        )
        taken += start until end
    }

    text.getStringAnnotations(0, text.length)
        .filter { it.item.looksLikeUrl() }
        .forEach { link(it.item, it.start, it.end, underline = false) }

    findTextLinks(text.text).forEach { range ->
        if (taken.none { range.first in it || range.last in it }) {
            link(text.text.substring(range), range.first, range.last + 1, underline = true)
        }
    }
}
