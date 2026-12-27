package dev.meloda.fast.photoviewer.presentation

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Decoded larger than the screen, so that a zoomed picture stays sharp. */
private const val DECODE_SIDE_PX = 3000

/**
 * A picture that zooms by a pinch and a double tap. While it is not zoomed, one finger drags
 * are left to the parents: the pager and the swipe that closes the viewer.
 */
@Composable
internal fun ZoomableImage(
    model: Any,
    /** A picture that has been swiped away goes back to its normal size. */
    isCurrentPage: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(context, model) {
        ImageRequest.Builder(context)
            .data(model)
            .size(DECODE_SIDE_PX)
            .precision(Precision.INEXACT)
            .build()
    }

    var zoom by remember { mutableStateOf(Zoom()) }
    var imageSize by remember { mutableStateOf(Size.Unspecified) }
    val scope = rememberCoroutineScope()
    val animation = remember { arrayOfNulls<Job>(1) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            animation[0]?.cancel()
            zoom = Zoom()
        }
    }

    fun fitted(container: Size): Size =
        if (imageSize == Size.Unspecified) container else Zoom.fittedSize(imageSize, container)

    fun animateTo(target: Zoom) {
        val start = zoom
        animation[0]?.cancel()
        animation[0] = scope.launch {
            animate(0f, 1f) { fraction, _ ->
                zoom = Zoom(
                    scale = lerp(start.scale, target.scale, fraction),
                    offset = lerp(start.offset, target.offset, fraction)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { position ->
                        val container = size.toSize()
                        animateTo(
                            if (zoom.isZoomed) Zoom() else zoom.transformed(
                                centroid = position -
                                        Offset(container.width / 2, container.height / 2),
                                factor = Zoom.MAX_SCALE,
                                pan = Offset.Zero,
                                container = container,
                                content = fitted(container)
                            )
                        )
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)

                    var dragged = Offset.Zero
                    var isHandled = false
                    var isLeftToPager = false
                    var lastCentroid = Offset.Zero

                    do {
                        val event = awaitPointerEvent()
                        val isPinch = event.changes.count { it.pressed } > 1
                        val pan = event.calculatePan()

                        if (isPinch) {
                            isHandled = true
                        } else if (!isHandled && !isLeftToPager && zoom.isZoomed) {
                            dragged += pan
                            if (dragged.getDistance() > viewConfiguration.touchSlop) {
                                val container = size.toSize()
                                isLeftToPager = abs(dragged.x) > abs(dragged.y) &&
                                        !zoom.canPanHorizontally(
                                            dragged.x, container, fitted(container)
                                        )
                                isHandled = !isLeftToPager
                            }
                        }

                        if (isHandled) {
                            val centroid = event.calculateCentroid()
                            if (centroid != Offset.Unspecified) {
                                animation[0]?.cancel()
                                val container = size.toSize()
                                lastCentroid = centroid -
                                        Offset(container.width / 2, container.height / 2)
                                zoom = zoom.transformed(
                                    centroid = lastCentroid,
                                    factor = Zoom.pinchFactor(event.calculateZoom()),
                                    pan = pan,
                                    container = container,
                                    content = fitted(container)
                                )
                            }
                            // All of them, still ones too: the pager takes a gesture over as
                            // soon as it sees touches nobody has consumed, and turns the page
                            // by the whole way the finger has gone.
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isHandled && zoom.scale > Zoom.MAX_SCALE) {
                        val container = size.toSize()
                        animateTo(zoom.released(lastCentroid, container, fitted(container)))
                    }
                }
            }
    ) {
        AsyncImage(
            model = request,
            contentDescription = "Image",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
            placeholder = ColorPainter(Color.DarkGray),
            error = ColorPainter(Color.Red),
            onSuccess = { imageSize = it.painter.intrinsicSize }
        )
    }
}
