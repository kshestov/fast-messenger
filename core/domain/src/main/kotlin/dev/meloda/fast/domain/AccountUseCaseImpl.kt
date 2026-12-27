package dev.meloda.fast.domain

import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.account.AccountRepository
import dev.meloda.fast.data.mapToState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class AccountUseCaseImpl(
    private val repository: AccountRepository
) : AccountUseCase {

    override suspend fun setOnline(
        voip: Boolean,
        accessToken: String
    ): Flow<State<Int>> = flow {
        emit(State.Loading)

        val newState = repository.setOnline(voip = voip).mapToState()
        emit(newState)
    }

    override fun setBlacklisted(userId: Long, isBlacklisted: Boolean): Flow<State<Int>> = flow {
        emit(State.Loading)
        emit(
            repository.setBlacklisted(userId = userId, isBlacklisted = isBlacklisted).mapToState()
        )
    }

    override fun setMuted(peerId: Long, isMuted: Boolean): Flow<State<Int>> = flow {
        emit(State.Loading)
        emit(repository.setMuted(peerId = peerId, isMuted = isMuted).mapToState())
    }

    override suspend fun setOffline(
        accessToken: String
    ): Flow<State<Int>> = flow {
        emit(State.Loading)

        val newState = repository.setOffline().mapToState()
        emit(newState)
    }
}
