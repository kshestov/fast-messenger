package dev.meloda.fast.model.api.domain

import dev.meloda.fast.model.api.data.AttachmentType

data class VkPollDomain(
    val id: Long,
    val ownerId: Long = 0,
    val question: String = "",
    val answers: List<Answer> = emptyList(),
    val votes: Int = 0,
    /** Answers the user has voted for. */
    val votedIds: Set<Long> = emptySet(),
    val isMultiple: Boolean = false,
    val isAnonymous: Boolean = false,
    val isClosed: Boolean = false,
    val isBoard: Boolean = false,
    val canVote: Boolean = true,
    val canUnvote: Boolean = true
) : VkAttachment {

    override val type: AttachmentType = AttachmentType.POLL

    data class Answer(
        val id: Long,
        val text: String,
        val votes: Int,
        /** Share of the votes, 0..100. */
        val percent: Double
    )

    companion object {
        private val linkRegex =
            Regex("""^https?://(?:www\.|m\.)?vk\.(?:com|ru)/poll(-?\d+)_(\d+)""")

        /** VK may send a poll as a link to it. The result has only the ids. */
        fun fromLink(url: String): VkPollDomain? {
            val (ownerId, id) = linkRegex.find(url)?.destructured ?: return null
            return VkPollDomain(
                id = id.toLongOrNull() ?: return null,
                ownerId = ownerId.toLongOrNull() ?: return null
            )
        }
    }
}
