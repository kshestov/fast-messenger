package dev.meloda.fast.music

import android.os.Looper
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.meloda.fast.model.api.domain.VkAudioDomain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicQueueTest {

    private val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
        .apply { shuffleFromCurrent() }

    @After
    fun tearDown() = player.release()

    private fun track(id: Long) = VkAudioDomain(
        id = id, ownerId = -5, title = "Track $id", artist = "Artist", duration = 280,
        url = "https://vk.com/$id/index.m3u8?siren=1", accessKey = null,
        coverUrl = "https://vk.com/$id.jpg"
    )

    private fun queue(count: Long, start: Int) {
        player.setMediaItems((1..count).map { track(it).toMediaItem().withLink() }, start, 0)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun state() = player.toMusicState(player.playingOrder(), source = null)

    @Test
    fun `the queue keeps the order and what is known of the tracks`() {
        queue(count = 3, start = 1)
        val state = state()

        assertEquals(listOf("-5_1", "-5_2", "-5_3"), state.queue.map(MusicTrack::key))
        assertEquals(
            MusicTrack("-5_2", "Track 2", "Artist", "https://vk.com/2.jpg", 280_000), state.current
        )
        assertEquals(280_000, player.toMusicProgress().durationMs)
    }

    @Test
    fun `a shuffled queue starts from the track that plays and has all of them`() {
        queue(count = 50, start = 30)
        player.shuffleModeEnabled = true
        shadowOf(Looper.getMainLooper()).idle()
        val state = state()

        assertEquals(0, state.currentIndex)
        assertEquals("-5_31", state.current?.key)
        assertEquals((1..50).toSet(), state.queue.map { it.key.removePrefix("-5_").toInt() }.toSet())
        assertEquals(50, state.queue.size)

        player.shuffleModeEnabled = false
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(30, state().currentIndex)
        assertEquals("-5_31", state().current?.key)
    }

    @Test
    fun `the last track ends the queue unless it repeats`() {
        queue(count = 2, start = 1)
        assertTrue(!player.hasNextMediaItem())
        player.repeatMode = Player.REPEAT_MODE_ALL
        assertTrue(player.hasNextMediaItem())
    }

    @Test
    fun `an empty queue has no current track`() {
        assertEquals(emptyList<Int>(), player.playingOrder())
        assertNull(state().current)
    }

    @Test
    fun `the link goes with the request and its kind is known`() {
        val link = track(1).toMediaItem().withLink().localConfiguration
        assertEquals(track(1).url, link?.uri.toString())
        assertEquals(MimeTypes.APPLICATION_M3U8, link?.mimeType)
    }
}
