package dev.meloda.fast.domain

import com.squareup.moshi.Moshi
import dev.meloda.fast.model.api.data.VkAudioData
import dev.meloda.fast.model.api.domain.VkAudioDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioDataTest {

    private fun parse(fields: String): VkAudioDomain = Moshi.Builder().build()
        .adapter(VkAudioData::class.java)
        .fromJson("""{"id":1,"owner_id":2,"title":"T","artist":"A","duration":280$fields}""")!!
        .toDomain()

    @Test
    fun `a closed track without a link or an album does not break the message`() {
        val audio = parse("")
        assertEquals("", audio.url)
        assertNull(audio.coverUrl)
    }

    @Test
    fun `the cover comes from the album`() {
        val audio = parse(
            ""","url":"u","album":{"id":1,"title":"","owner_id":2,
               "thumb":{"photo_135":"small","photo_600":"big"}}"""
        )
        assertEquals("big", audio.coverUrl)
    }
}
