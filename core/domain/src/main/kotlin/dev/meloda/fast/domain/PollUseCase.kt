package dev.meloda.fast.domain

import com.slack.eithernet.ApiResult
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.polls.PollsRepository
import dev.meloda.fast.data.mapToState
import dev.meloda.fast.model.api.data.VkPollData
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.network.RestApiErrorDomain

class PollUseCase(
    private val pollsRepository: PollsRepository
) {

    /**
     * Votes for [answerIds], or takes the vote back when there are none. VK has no way to
     * change a vote, so the earlier one is taken back first.
     * Returns the poll with the new results.
     */
    suspend fun vote(
        poll: VkPollDomain,
        answerIds: Set<Long>
    ): State<VkPollDomain> {
        if (poll.votedIds.isNotEmpty()) {
            val results = poll.votedIds.map { pollsRepository.deleteVote(poll, it) }
            // The vote may be taken back as a whole with the first answer
            if (results.none { it is ApiResult.Success }) return results.first().asError()
        }

        if (answerIds.isNotEmpty()) {
            val result = pollsRepository.addVote(poll, answerIds)
            if (result !is ApiResult.Success) return result.asError()
        }

        return load(poll)
    }

    private fun ApiResult<Int, RestApiErrorDomain>.asError(): State.Error =
        mapToState() as? State.Error ?: State.UNKNOWN_ERROR

    /** Loads the poll; [poll] needs only the ids. */
    suspend fun load(poll: VkPollDomain): State<VkPollDomain> =
        pollsRepository.get(poll).mapToState(successMapper = VkPollData::toDomain)
}
