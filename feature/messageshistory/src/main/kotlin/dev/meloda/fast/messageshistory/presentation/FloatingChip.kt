package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.meloda.fast.ui.theme.LocalThemeConfig

/** Height of the floating controls above and below the message list. */
internal val FloatingChipHeight = 44.dp

/** Height of the controls in the chat header: back button, title and actions. */
internal val TopBarChipHeight = 48.dp

/** Default shape of a floating control: a pill with fully rounded ends. */
internal val FloatingChipShape = RoundedCornerShape(percent = 50)

/**
 * A floating pill-shaped container that lies on top of the message list.
 *
 * With blur enabled it blurs the list behind it, otherwise it is filled
 * with a semi-transparent surface color.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun FloatingChip(
    modifier: Modifier = Modifier,
    hazeState: HazeState,
    shape: Shape = FloatingChipShape,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalThemeConfig.current

    Row(
        modifier = modifier
            .clip(shape)
            .then(
                if (theme.enableBlur) {
                    Modifier.hazeEffect(state = hazeState, style = HazeMaterials.thin())
                } else {
                    Modifier.background(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                    )
                }
            ),
        verticalAlignment = verticalAlignment,
        content = content
    )
}
