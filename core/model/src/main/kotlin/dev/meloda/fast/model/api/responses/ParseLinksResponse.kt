package dev.meloda.fast.model.api.responses

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import dev.meloda.fast.model.LinkPreview
import java.net.URI

/** Has an item for every link asked for, in the same order. */
@JsonClass(generateAdapter = true)
data class ParseLinksResponse(
    @Json(name = "data") val data: List<Item?>?
) {

    /** An attachment VK would make of the link; everything is optional as it isn't documented. */
    @JsonClass(generateAdapter = true)
    data class Item(
        @Json(name = "link") val link: Link? = null,
        @Json(name = "video") val video: Video? = null
    ) {

        fun toPreview(): LinkPreview? {
            val title = (link?.title ?: video?.title)?.takeIf(String::isNotBlank)
            val sizes = (link?.photo?.sizes ?: video?.image).orEmpty()
                .filter { isVkPicture(it.url) }
                .sortedBy { it.width ?: 0 }
            val photo = sizes.firstOrNull { (it.width ?: 0) >= MIN_WIDTH } ?: sizes.lastOrNull()

            return if (title == null && photo == null) null
            else LinkPreview(title = title, photoUrl = photo?.url)
        }
    }

    @JsonClass(generateAdapter = true)
    data class Link(
        @Json(name = "title") val title: String? = null,
        @Json(name = "photo") val photo: Photo? = null
    )

    @JsonClass(generateAdapter = true)
    data class Photo(
        @Json(name = "sizes") val sizes: List<Size>? = null
    )

    @JsonClass(generateAdapter = true)
    data class Video(
        @Json(name = "title") val title: String? = null,
        @Json(name = "image") val image: List<Size>? = null
    )

    @JsonClass(generateAdapter = true)
    data class Size(
        @Json(name = "url") val url: String? = null,
        @Json(name = "width") val width: Int? = null
    )

    companion object {
        /** Enough for the picture of a link in a message. */
        private const val MIN_WIDTH = 300

        private val VK_HOSTS = listOf(
            "userapi.com", "vk.com", "vk.ru", "vk.me", "vkuser.net", "vkuserphoto.ru",
            "vkuservideo.net", "vk-cdn.net", "mycdn.me", "okcdn.ru"
        )

        /**
         * A picture on any other server isn't loaded: that server would learn the
         * address of the user as soon as the chat is opened.
         */
        internal fun isVkPicture(url: String?): Boolean {
            val uri = url?.let { runCatching { URI(it) }.getOrNull() } ?: return false
            val host = uri.host?.lowercase() ?: return false
            return uri.scheme == "https" && VK_HOSTS.any { host == it || host.endsWith(".$it") }
        }
    }
}
