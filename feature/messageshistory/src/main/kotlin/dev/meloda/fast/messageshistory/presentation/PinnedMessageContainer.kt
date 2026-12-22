package dev.meloda.fast.messageshistory.presentation

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.basic.ContentAlpha
import dev.meloda.fast.ui.basic.LocalContentAlpha
import dev.meloda.fast.ui.components.RippledClickContainer

/** 15 dp medium, like Telegram, independent of the system font scale. */
@Composable
private fun pinnedTitleStyle(): TextStyle = with(LocalDensity.current) {
    MaterialTheme.typography.bodyMedium.merge(
        TextStyle(
            fontSize = 15.dp.toSp(),
            lineHeight = 18.dp.toSp(),
            fontWeight = FontWeight.Medium
        )
    )
}

/** 15 dp, like Telegram, independent of the system font scale. */
@Composable
private fun pinnedTextStyle(): TextStyle = with(LocalDensity.current) {
    MaterialTheme.typography.bodyMedium.merge(
        TextStyle(fontSize = 15.dp.toSp(), lineHeight = 18.dp.toSp())
    )
}

@Composable
fun PinnedMessageContainer(
    modifier: Modifier = Modifier,
    title: String,
    summary: AnnotatedString?,
    canChangePin: Boolean,
    onPinnedMessageClicked: () -> Unit = {},
    onUnpinMessageButtonClicked: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(onClick = onPinnedMessageClicked)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Accent bar instead of a pin icon, like in Telegram.
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.primary)
        )

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = pinnedTitleStyle(),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            summary?.let { summary ->
                LocalContentAlpha(alpha = ContentAlpha.medium) {
                    Text(
                        text = summary,
                        style = pinnedTextStyle(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(canChangePin) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RippledClickContainer(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    onClick = onUnpinMessageButtonClicked
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_round_24),
                        contentDescription = null,
                        modifier = Modifier.alpha(0.5f),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))
            }
        }
    }
}

@Preview
@Composable
private fun PinnedMessageContainerPreview() {
    Surface {
        PinnedMessageContainer(
            title = "Иннокентий Панфилович",
            summary = buildAnnotatedString { append("Здравствуйте, как Ваше ничего?") },
            canChangePin = true,
            onPinnedMessageClicked = {},
            onUnpinMessageButtonClicked = {}
        )
    }
}
