package dev.meloda.fast.chatmaterials.presentation.materials

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.meloda.fast.chatmaterials.model.UiChatMaterial
import dev.meloda.fast.domain.util.formatDate

/** The day the message with this material was sent. */
@Composable
internal fun UiChatMaterial.date(): String {
    val resources = LocalContext.current.resources
    return remember(sentAtSeconds, resources) {
        formatDate(resources, sentAtSeconds * 1000L)
    }
}

/** A short text over a picture. */
@Composable
internal fun PictureBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier
            .padding(end = 4.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            .padding(vertical = 1.dp, horizontal = 4.dp),
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.background,
        maxLines = 1
    )
}
