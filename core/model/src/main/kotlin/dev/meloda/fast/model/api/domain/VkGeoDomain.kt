package dev.meloda.fast.model.api.domain

import dev.meloda.fast.model.api.data.AttachmentType

data class VkGeoDomain(
    val latitude: Double,
    val longitude: Double,
    /** Place name, such as a city; null for bare coordinates. */
    val title: String?
) : VkAttachment {

    override val type: AttachmentType = AttachmentType.GEO

    /** A geo: URI that opens the point in a maps app. */
    val uri: String
        get() = "geo:$latitude,$longitude?q=$latitude,$longitude" +
                title?.let { "(" + android.net.Uri.encode(it) + ")" }.orEmpty()

    /** The same point on Yandex Maps, for phones without a maps app. */
    val webUrl: String
        get() = "https://yandex.ru/maps/?pt=$longitude,$latitude&z=14&l=map"
}
