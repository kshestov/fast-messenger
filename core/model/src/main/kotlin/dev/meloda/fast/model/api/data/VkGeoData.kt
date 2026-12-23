package dev.meloda.fast.model.api.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import dev.meloda.fast.model.api.domain.VkGeoDomain

/** A location: "coordinates" is "latitude longitude", "place" names it. */
@JsonClass(generateAdapter = true)
data class VkGeoData(
    @Json(name = "coordinates") val coordinates: String? = null,
    @Json(name = "place") val place: Place? = null
) {

    @JsonClass(generateAdapter = true)
    data class Place(
        @Json(name = "title") val title: String? = null,
        @Json(name = "latitude") val latitude: Double? = null,
        @Json(name = "longitude") val longitude: Double? = null
    )

    fun toDomain(): VkGeoDomain? {
        val parts = coordinates?.trim()?.split(Regex("\\s+"))
        val latitude = parts?.getOrNull(0)?.toDoubleOrNull() ?: place?.latitude ?: return null
        val longitude = parts?.getOrNull(1)?.toDoubleOrNull() ?: place?.longitude ?: return null
        return VkGeoDomain(
            latitude = latitude,
            longitude = longitude,
            title = place?.title?.takeIf(String::isNotBlank)
        )
    }
}
