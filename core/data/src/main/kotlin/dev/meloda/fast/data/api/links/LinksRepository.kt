package dev.meloda.fast.data.api.links

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.responses.ParseLinksResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.service.links.LinksService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class LinksRepository(
    private val linksService: LinksService
) {

    suspend fun parse(urls: List<String>): ApiResult<ParseLinksResponse, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            linksService.parse(
                mapOf("links" to JSONArray(urls).toString(), "extended" to "1")
            ).mapApiDefault()
        }
}
