package dev.meloda.fast.domain

import com.squareup.moshi.Moshi
import dev.meloda.fast.model.LinkPreview
import dev.meloda.fast.model.api.responses.ParseLinksResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class ParseLinksTest {

    private fun parse(json: String): List<LinkPreview?> =
        Moshi.Builder().build().adapter(ParseLinksResponse::class.java)
            .fromJson(json)!!.data.orEmpty().map { it?.toPreview() }

    @Test
    fun `a page and a video have a title and a picture`() {
        assertEquals(
            listOf(
                LinkPreview("Bridge", "https://sun1.userapi.com/m.jpg"),
                LinkPreview("Clip", "https://i.mycdn.me/v.jpg"),
                null,
                null
            ),
            parse(
                """{"data":[
                {"type":"link","link":{"url":"https://a.ru","title":"Bridge","photo":{"id":1,"sizes":[
                    {"type":"l","width":800,"height":600,"url":"https://sun1.userapi.com/l.jpg"},
                    {"type":"s","width":75,"height":50,"url":"https://sun1.userapi.com/s.jpg"},
                    {"type":"m","width":320,"height":240,"url":"https://sun1.userapi.com/m.jpg"}]}}},
                {"type":"video","video":{"title":"Clip","image":[
                    {"width":130,"height":96,"url":"https://i.mycdn.me/v.jpg"}]}},
                null,
                {"type":"link","link":{"url":"https://a.ru","title":""}}
                ],"profiles":[],"groups":[]}"""
            )
        )
    }

    @Test
    fun `a picture on a server that isn't VK's is never loaded`() {
        listOf(
            "https://avatars.mds.yandex.net/1.jpg", "https://vk.com.evil.org/1.jpg",
            "https://evilvk.com/1.jpg", "http://sun1.userapi.com/1.jpg",
            "https://userapi.com@evil.org/1.jpg", "not a url"
        ).forEach { url ->
            assertEquals(
                url,
                listOf(LinkPreview("A", null)),
                parse("""{"data":[{"link":{"title":"A","photo":{"sizes":[{"url":"$url","width":400}]}}}]}""")
            )
        }
    }
}
