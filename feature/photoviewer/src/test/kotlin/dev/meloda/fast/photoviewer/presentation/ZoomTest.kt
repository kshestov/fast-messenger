package dev.meloda.fast.photoviewer.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomTest {

    private val container = Size(1000f, 2000f)
    private val content = Size(1000f, 1000f)

    private fun Zoom.apply(
        centroid: Offset = Offset.Zero,
        factor: Float = 1f,
        pan: Offset = Offset.Zero
    ) = transformed(centroid, factor, pan, container, content)

    @Test
    fun `the point under the fingers stays in place`() {
        val zoom = Zoom().apply(centroid = Offset(200f, 0f), factor = 2f)

        assertEquals(2f, zoom.scale, 0.01f)
        // The point was at 200 from the center and must be there again
        assertEquals(200f, 200f * zoom.scale + zoom.offset.x, 0.01f)
    }

    @Test
    fun `the scale stays within its limits`() {
        assertEquals(Zoom.HELD_MAX_SCALE, Zoom().apply(factor = 100f).scale, 0.01f)

        val back = Zoom().apply(centroid = Offset(300f, 0f), factor = 3f).apply(factor = 0.01f)
        assertEquals(1f, back.scale, 0.01f)
        assertEquals(0f, back.offset.x, 0.01f)
        assertEquals(0f, back.offset.y, 0.01f)
    }

    @Test
    fun `a pinch gives the same zoom however many events it takes`() {
        val atOnce = Zoom().apply(factor = Zoom.pinchFactor(2f))
        assertEquals(4f, atOnce.scale, 0.01f)

        var inSteps = Zoom()
        repeat(100) { inSteps = inSteps.apply(factor = Zoom.pinchFactor(1.0069555f)) }
        assertEquals(4f, inSteps.scale, 0.01f)

        // Fingers that stay put zoom nothing
        assertEquals(1f, Zoom.pinchFactor(1f), 0f)
    }

    @Test
    fun `lifted fingers leave no more than the largest scale`() {
        val held = Zoom().apply(centroid = Offset(200f, 0f), factor = 4f)
        assertEquals(4f, held.scale, 0.01f)

        val released = held.released(Offset(200f, 0f), container, content)
        assertEquals(Zoom.MAX_SCALE, released.scale, 0.01f)
        // Still around the same point
        assertEquals(200f, 200f * released.scale + released.offset.x, 0.01f)

        val small = Zoom().apply(factor = 1.5f)
        assertEquals(small, small.released(Offset.Zero, container, content))
    }

    @Test
    fun `the picture is not dragged past its edges`() {
        val zoom = Zoom().apply(factor = 2f).apply(pan = Offset(9000f, 9000f))

        assertEquals(500f, zoom.offset.x, 0.01f)
        // Twice as large it is as high as the screen: nowhere to move
        assertEquals(0f, zoom.offset.y, 0.01f)
        assertFalse(zoom.canPanHorizontally(10f, container, content))
        assertTrue(zoom.canPanHorizontally(-10f, container, content))
    }

    @Test
    fun `a picture is fitted by its longer side`() {
        assertEquals(Size(1000f, 500f), Zoom.fittedSize(Size(4000f, 2000f), container))
        assertEquals(Size(500f, 2000f), Zoom.fittedSize(Size(100f, 400f), container))
        assertEquals(container, Zoom.fittedSize(Size(0f, 0f), container))
    }
}
