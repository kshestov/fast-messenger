package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.model.api.domain.VkReactionAsset
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.UiReaction

/** Reactions under a message; the current user's own one is highlighted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageReactions(
    reactions: List<UiReaction>,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    onClick: (reactionId: Int) -> Unit = {}
) {
    if (reactions.isEmpty()) return

    FlowRow(
        modifier = modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, horizontalAlignment),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        reactions.forEach { reaction ->
            val containerColor =
                if (reaction.isMine) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.secondaryContainer
            val contentColor =
                if (reaction.isMine) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSecondaryContainer

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(containerColor)
                    .clickable { onClick(reaction.id) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AsyncImage(
                    model = reaction.imageUrl,
                    contentDescription = stringResource(R.string.reaction),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = reaction.count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }
        }
    }
}

/** A row of reactions to put on a message; picking the current one takes it back. */
@Composable
fun ReactionPicker(
    assets: List<VkReactionAsset>,
    myReactionId: Int?,
    modifier: Modifier = Modifier,
    onPicked: (reactionId: Int) -> Unit
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(items = assets, key = VkReactionAsset::id) { asset ->
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (asset.id == myReactionId) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .clickable { onPicked(asset.id) },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = asset.imageUrl,
                    contentDescription = stringResource(R.string.reaction),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
