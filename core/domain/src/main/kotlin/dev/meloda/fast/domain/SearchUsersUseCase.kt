package dev.meloda.fast.domain

import dev.meloda.fast.common.VkConstants
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.users.UsersRepository
import dev.meloda.fast.data.mapToState
import dev.meloda.fast.model.api.domain.VkUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Searches among all people of VK. */
class SearchUsersUseCase(private val repository: UsersRepository) {

    operator fun invoke(query: String, count: Int): Flow<State<List<VkUser>>> = flow {
        emit(State.Loading)

        val newState = repository.search(
            query = query,
            count = count,
            fields = VkConstants.USER_FIELDS
        ).mapToState()

        emit(newState)
    }
}
