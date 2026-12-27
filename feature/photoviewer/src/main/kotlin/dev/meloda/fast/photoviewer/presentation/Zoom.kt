package dev.meloda.fast.photoviewer.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.pow

/** How a picture is enlarged: [offset] is how far its center is from the center of the screen. */
internal data class Zoom(
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero
) {

    val isZoomed: Boolean get() = scale > 1.01f

    /**
     * Zooms by [factor] keeping the point under the fingers, [centroid], in place, and moves
     * by [pan]. [centroid] is counted from the center of [container], and [content] is the
     * size of the picture there before zooming.
     */
    fun transformed(
        centroid: Offset,
        factor: Float,
        pan: Offset,
        container: Size,
        content: Size
    ): Zoom {
        val newScale = (scale * factor).coerceIn(1f, HELD_MAX_SCALE)
        val newOffset = centroid + (offset - centroid) * (newScale / scale) + pan
        val max = maxOffset(newScale, container, content)

        return Zoom(
            scale = newScale,
            offset = Offset(
                x = newOffset.x.coerceIn(-max.x, max.x),
                y = newOffset.y.coerceIn(-max.y, max.y)
            )
        )
    }

    /** What is left of the zoom when the fingers are lifted from [centroid]. */
    fun released(centroid: Offset, container: Size, content: Size): Zoom =
        if (scale <= MAX_SCALE) this
        else transformed(centroid, MAX_SCALE / scale, Offset.Zero, container, content)

    /** Whether a drag to the side by [dx] still has a hidden part of the picture to show. */
    fun canPanHorizontally(dx: Float, container: Size, content: Size): Boolean {
        val max = maxOffset(scale, container, content).x
        return if (dx > 0) offset.x < max - 1f else offset.x > -max + 1f
    }

    companion object {
        /** The largest scale a picture stays at. */
        const val MAX_SCALE = 2f

        /** A pinch can go further, but only while the fingers are on the screen. */
        const val HELD_MAX_SCALE = 10f

        /** Fingers spread twice as wide enlarge the picture four times, not two. */
        private const val PINCH_SENSITIVITY = 2f

        /** How much to zoom when the distance between the fingers has changed by [spread]. */
        fun pinchFactor(spread: Float): Float = spread.pow(PINCH_SENSITIVITY)

        /** The picture never leaves an empty gap at an edge it is large enough to reach. */
        private fun maxOffset(scale: Float, container: Size, content: Size) = Offset(
            x = ((content.width * scale - container.width) / 2f).coerceAtLeast(0f),
            y = ((content.height * scale - container.height) / 2f).coerceAtLeast(0f)
        )

        /** The size of an [image] that fits into [container] whole. */
        fun fittedSize(image: Size, container: Size): Size {
            val isKnown = image.width > 0 && image.height > 0 &&
                    image.width.isFinite() && image.height.isFinite()
            if (!isKnown) return container

            val ratio = minOf(container.width / image.width, container.height / image.height)
            return Size(image.width * ratio, image.height * ratio)
        }
    }
}
