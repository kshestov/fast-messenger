package dev.meloda.fast.domain

import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.friends.FriendsRepository
import dev.meloda.fast.data.mapToState
import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow

class FriendsUseCaseImpl(private val repository: FriendsRepository) :
    FriendsUseCase {

    override val friendChanges = MutableSharedFlow<FriendChange>(extraBufferCapacity = 16)

    override fun getAllFriends(order: String, count: Int?, offset: Int?): Flow<State<FriendsInfo>> = flow {
        emit(State.Loading)

        val newState = repository.getAllFriends(order, count, offset).mapToState()
        emit(newState)
    }

    override fun getFriends(
        order: String,
        count: Int?,
        offset: Int?
    ): Flow<State<List<VkUser>>> = flow {
        emit(State.Loading)

        val newState = repository.getFriends(
            order = order,
            count = count,
            offset = offset
        ).mapToState()

        emit(newState)
    }

    override fun getFriendsOf(userId: Long): Flow<State<List<VkUser>>> = flow {
        emit(State.Loading)
        emit(repository.getFriendsOf(userId).mapToState())
    }

    override fun getOnlineFriends(
        count: Int?, offset: Int?
    ): Flow<State<List<Long>>> = flow {
        emit(State.Loading)

        val newState = repository.getOnlineFriends(count, offset).mapToState()
        emit(newState)
    }

    override fun setFriend(userId: Long, isFriend: Boolean): Flow<State<FriendStatus>> = flow {
        emit(State.Loading)

        val newState = if (isFriend) repository.addFriend(userId).mapToState()
        else repository.deleteFriend(userId).mapToState()

        if (newState is State.Success) {
            friendChanges.emit(FriendChange(userId, newState.data == FriendStatus.FRIEND))
        }
        emit(newState)
    }

    override suspend fun storeUsers(users: List<VkUser>) {
        repository.storeUsers(users)
    }
}
