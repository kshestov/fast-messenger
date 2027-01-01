package dev.meloda.fast.friends

import android.os.Looper
import com.slack.eithernet.ApiResult
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.users.UsersRepository
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.FriendChange
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.domain.LoadUsersByIdsUseCase
import dev.meloda.fast.domain.SearchUsersUseCase
import dev.meloda.fast.friends.model.FriendsSearchResults
import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.ui.model.vk.UiFriend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FriendsSearchTest {

    private val searches = mutableListOf<String>()
    private var isOffline = false

    // The first page has 30 friends, the one to find is further.
    private var friends = List(40) { user(it + 1L, "Друг$it") } + user(100, "Иван")
    private val changes = MutableSharedFlow<FriendChange>(extraBufferCapacity = 1)
    private val people = listOf(user(100, "Иван"), user(200, "Иванна"))

    private val viewModel = FriendsViewModelImpl(
        friendsUseCase = object : FriendsUseCase {
            override val friendChanges = changes

            override fun setFriend(userId: Long, isFriend: Boolean): Flow<State<FriendStatus>> =
                error("Not used")

            override fun getFriends(order: String, count: Int?, offset: Int?): Flow<State<List<VkUser>>> =
                flowOf(State.Loading, State.Success(friends.drop(offset ?: 0).take(count ?: 0)))

            override fun getAllFriends(order: String, count: Int?, offset: Int?): Flow<State<FriendsInfo>> =
                error("Not used")

            override fun getFriendsOf(userId: Long): Flow<State<List<VkUser>>> = error("Not used")

            override fun getOnlineFriends(count: Int?, offset: Int?): Flow<State<List<Long>>> =
                error("Not used")

            override suspend fun storeUsers(users: List<VkUser>) = Unit
        },
        loadUsersByIdsUseCase = LoadUsersByIdsUseCase(Repository()),
        searchUsersUseCase = SearchUsersUseCase(Repository()),
        userSettings = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(UserSettings::class.java)
        ) { _, _, _ -> MutableStateFlow(false) } as UserSettings,
        resources = RuntimeEnvironment.getApplication().resources
    )

    private inner class Repository : UsersRepository {
        override suspend fun search(
            query: String, count: Int, fields: String
        ): ApiResult<List<VkUser>, RestApiErrorDomain> {
            searches += query
            return if (isOffline) ApiResult.networkFailure(IOException()) else ApiResult.success(people)
        }

        override suspend fun get(
            userIds: List<Long>?, fields: String?, nomCase: String?
        ): ApiResult<List<VkUser>, RestApiErrorDomain> = error("Not used")

        override suspend fun getLocalUsers(userIds: List<Long>): List<VkUser> = error("Not used")
        override suspend fun storeUsers(users: List<VkUser>) = Unit
    }

    private fun user(id: Long, name: String): VkUser = VkUserData(
        id = id, firstName = name, lastName = "", canAccessClosed = true, isClosed = false,
        sex = null, photo50 = null, photo100 = null, photo200 = null, photo400Orig = null,
        photoBase = null, onlineInfo = null, lastSeen = null, screenName = "", birthday = null
    ).mapToDomain()

    /** Lets the delay before a search pass and waits for the background work. */
    private fun awaitResults(condition: (FriendsSearchResults) -> Boolean): FriendsSearchResults {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            viewModel.searchResults.value
                .takeIf { it.query == viewModel.searchQuery.value && condition(it) }
                ?.let { return it }
            Thread.sleep(5)
        }
        throw AssertionError("Unexpected results: ${viewModel.searchResults.value}")
    }

    private fun List<UiFriend>.ids() = map(UiFriend::userId)

    @Test
    fun `friends that are not on the screen yet come before other people`() {
        viewModel.onSearchOpened()
        // The results of the empty query are already shown when the text is typed.
        awaitResults { !it.isLoading }
        viewModel.onSearchQueryChanged("иван")

        val results = awaitResults { !it.isLoading }

        assertEquals(listOf(100L), results.friends.ids())
        // The friend is not repeated.
        assertEquals(listOf(200L), results.people.ids())
        assertFalse(results.isFailed)
    }

    @Test
    fun `only the last typed text is sent`() {
        viewModel.onSearchOpened()
        listOf("и", "ив", "ива", "иван ").forEach(viewModel::onSearchQueryChanged)

        awaitResults { !it.isLoading && it.people.isNotEmpty() }

        assertEquals(listOf("иван"), searches)
    }

    @Test
    fun `friends are found offline and a retry finds the rest`() {
        isOffline = true
        viewModel.onSearchOpened()
        viewModel.onSearchQueryChanged("иван")

        val failed = awaitResults { it.isFailed }
        assertEquals(listOf(100L), failed.friends.ids())
        assertTrue(failed.people.isEmpty())

        isOffline = false
        viewModel.onSearchRetry()
        val results = awaitResults { !it.isFailed && !it.isLoading }
        assertEquals(listOf(200L), results.people.ids())
    }

    @Test
    fun `a friend added or deleted on the card changes the list and the search`() {
        viewModel.onSearchOpened()
        viewModel.onSearchQueryChanged("иван")
        awaitResults { !it.isLoading && it.people.isNotEmpty() }

        changes.tryEmit(FriendChange(userId = 100, isFriend = false))
        // Found as a stranger now
        awaitResults { it.friends.isEmpty() && it.people.ids() == listOf(100L, 200L) }

        changes.tryEmit(FriendChange(userId = 1, isFriend = false))
        friends = listOf(user(200, "Иванна")) + friends
        awaitResults { viewModel.screenState.value.friends.none { it.userId == 1L } }

        changes.tryEmit(FriendChange(userId = 200, isFriend = true))
        awaitResults { 200L in it.friends.ids() && 200L !in it.people.ids() }
        assertEquals(200L, viewModel.screenState.value.friends.first().userId)
    }

    @Test
    fun `erased text shows all friends and no other people`() {
        viewModel.onSearchOpened()
        viewModel.onSearchQueryChanged("иван")
        awaitResults { it.people.isNotEmpty() }

        viewModel.onSearchQueryChanged("")

        val results = awaitResults { !it.isLoading && it.people.isEmpty() }
        assertEquals(friends.size, results.friends.size)
    }
}
