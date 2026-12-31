package dev.meloda.fast.chatmaterials.presentation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * A header over a list: it goes away first when the list is scrolled up and comes back
 * once the list is at its top, before pull to refresh gets the gesture.
 */
@Stable
internal class CollapsingHeaderState(
    private val isListScrolled: () -> Boolean
) {

    var height by mutableIntStateOf(0)
        private set

    /** From 0 for the whole header to minus [height] for a hidden one. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The avatar and the name have left the screen. */
    val isTitleHidden: Boolean
        get() = height > 0 && -offset > height * 0.6f

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0 && isListScrolled()) Offset.Zero
            else Offset(x = 0f, y = scrollBy(available.y))
    }

    /** Returns how much of [delta] was used. */
    fun scrollBy(delta: Float): Float {
        val old = offset
        offset = (old + delta).coerceIn(-height.toFloat(), 0f)
        return offset - old
    }

    fun collapse() {
        offset = -height.toFloat()
    }

    fun onMeasured(newHeight: Int) {
        if (height == newHeight) return
        height = newHeight
        offset = offset.coerceIn(-newHeight.toFloat(), 0f)
    }
}

internal fun Modifier.collapsing(state: CollapsingHeaderState): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        state.onMeasured(placeable.height)

        val offset = state.offset.roundToInt()
        layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) {
            placeable.place(0, offset)
        }
    }
