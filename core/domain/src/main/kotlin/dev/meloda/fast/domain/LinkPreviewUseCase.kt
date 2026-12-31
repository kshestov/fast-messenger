package dev.meloda.fast.domain

import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.links.LinksRepository
import dev.meloda.fast.data.mapToState
import dev.meloda.fast.model.LinkPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Previews of the links in messages. VK opens the pages, never the app: a site must not
 * learn the address of the user from a message that was only read.
 */
class LinkPreviewUseCase(
    private val linksRepository: LinksRepository
) {

    private val loaded = MutableStateFlow<Map<String, LinkPreview?>>(emptyMap())

    /** Kept until the app is closed, by link; null when VK has nothing to show. */
    val previews: StateFlow<Map<String, LinkPreview?>> = loaded.asStateFlow()

    /** Returns false when it makes sense to ask for [urls] again. */
    suspend fun load(urls: List<String>): Boolean {
        val result = linksRepository.parse(urls).mapToState()
        if (result is State.Success) {
            val items = result.data.data.orEmpty()
            loaded.update { old ->
                old + urls.mapIndexed { index, url -> url to items.getOrNull(index)?.toPreview() }
            }
        }
        return result != State.Error.ConnectionError
    }
}
