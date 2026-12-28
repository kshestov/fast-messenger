package dev.meloda.fast.data.api.polls

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.data.VkPollData
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.service.polls.PollsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PollsRepository(
    private val pollsService: PollsService
) {

    suspend fun get(poll: VkPollDomain): ApiResult<VkPollData, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            pollsService.getById(poll.params()).mapApiDefault()
        }

    suspend fun addVote(
        poll: VkPollDomain,
        answerIds: Collection<Long>
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        pollsService.addVote(
            poll.params() + ("answer_ids" to answerIds.joinToString(separator = ","))
        ).mapApiDefault()
    }

    suspend fun deleteVote(
        poll: VkPollDomain,
        answerId: Long
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        pollsService.deleteVote(
            poll.params() + ("answer_id" to answerId.toString())
        ).mapApiDefault()
    }

    private fun VkPollDomain.params(): Map<String, String> = mapOf(
        "owner_id" to ownerId.toString(),
        "poll_id" to id.toString(),
        "is_board" to if (isBoard) "1" else "0"
    )
}
