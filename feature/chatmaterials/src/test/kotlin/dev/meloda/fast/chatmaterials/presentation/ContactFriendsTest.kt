package dev.meloda.fast.chatmaterials.presentation

import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import dev.meloda.fast.chatmaterials.ContactFriendsViewModel
import dev.meloda.fast.chatmaterials.model.ContactFriendsState
import dev.meloda.fast.common.provider.ResourceProviderImpl
import dev.meloda.fast.data.State
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.FriendChange
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.VkErrorCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContactFriendsTest {

    @get:Rule
    val rule = createComposeRule()

    private val requested = mutableListOf<Long>()
    private val opened = mutableListOf<Long>()
    private var focuses = 0
    private var answer: State<List<VkUser>> =
        State.Success(listOf(user(1, "Anna"), user(2, "Boris"), user(3, "Annette")))

    private val useCase = object : FriendsUseCase {
        override val friendChanges = MutableSharedFlow<FriendChange>(extraBufferCapacity = 1)

        override fun setFriend(userId: Long, isFriend: Boolean): Flow<State<FriendStatus>> =
            error("Not used")

        override fun getFriendsOf(userId: Long): Flow<State<List<VkUser>>> {
            requested += userId
            return flowOf(State.Loading, answer)
        }

        override fun getAllFriends(order: String, count: Int?, offset: Int?): Flow<State<FriendsInfo>> =
            error("Not used")

        override fun getFriends(order: String, count: Int?, offset: Int?): Flow<State<List<VkUser>>> =
            error("Not used")

        override fun getOnlineFriends(count: Int?, offset: Int?): Flow<State<List<Long>>> =
            error("Not used")

        override suspend fun storeUsers(users: List<VkUser>) = Unit
    }

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    private fun user(id: Long, name: String): VkUser = VkUserData(
        id = id, firstName = name, lastName = "", sex = null, photo50 = null, photo100 = null,
        photo200 = null, photo400Orig = null, photoBase = null, onlineInfo = null,
        lastSeen = null, birthday = null
    ).mapToDomain()

    private fun viewModel() = ContactFriendsViewModel(
        friendsUseCase = useCase,
        resourceProvider = ResourceProviderImpl(RuntimeEnvironment.getApplication().resources),
        savedStateHandle = SavedStateHandle(
            mapOf("peerId" to 42L, "cmId" to 0L, "isFromChat" to false)
        )
    )

    private fun ContactFriendsViewModel.await(condition: (ContactFriendsState) -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition(screenState.value)) return
            Thread.sleep(5)
        }
        throw AssertionError("Unexpected state: ${screenState.value}")
    }

    private fun show(viewModel: ContactFriendsViewModel) {
        viewModel.await { !it.isLoading }
        rule.setContent {
            val state by viewModel.screenState.collectAsState()
            MaterialTheme {
                ContactFriendsScreen(
                    state = state,
                    padding = PaddingValues(),
                    onQueryChanged = viewModel::onQueryChanged,
                    onSearchFocused = { focuses++ },
                    onRefresh = viewModel::onRefresh,
                    setCanScrollBackward = {},
                    onPhotoClicked = {},
                    onFriendClicked = { opened += it },
                    onMessageClicked = {}
                )
            }
        }
    }

    @Test
    fun `friends of the person are found by name and open their cards`() {
        val viewModel = viewModel()
        show(viewModel)
        assertEquals(listOf(42L), requested)

        rule.onNodeWithText("Boris").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("ann")
        viewModel.await { it.query == "ann" }

        rule.onNodeWithText("Boris").assertDoesNotExist()
        rule.onNodeWithText("Annette").performClick()
        rule.runOnIdle {
            assertEquals(listOf(3L), opened)
            assertEquals(1, focuses)
            // The search does not ask the server
            assertEquals(1, requested.size)
        }

        rule.onNode(hasSetTextAction()).performTextInput("zzz")
        viewModel.await { it.friends.isEmpty() }
        rule.onNodeWithText("No one found").assertIsDisplayed()
    }

    @Test
    fun `a hidden list says so and has nothing to retry`() {
        answer = State.Error.ApiError(VkErrorCode.PROFILE_IS_PRIVATE, "This profile is private")
        show(viewModel())

        rule.onNodeWithText("The list of friends is hidden").assertIsDisplayed()
        rule.onNodeWithText("Try again").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun `a failed list is loaded again`() {
        answer = State.Error.ConnectionError
        val viewModel = viewModel()
        show(viewModel)
        rule.onNodeWithText("Could not load the friends").assertIsDisplayed()

        answer = State.Success(listOf(user(1, "Anna")))
        rule.onNodeWithText("Try again").performClick()
        viewModel.await { it.hasFriends }
        rule.onNodeWithText("Anna").assertIsDisplayed()
    }

    @Test
    fun `friends stay on the screen when an update fails`() {
        val viewModel = viewModel()
        show(viewModel)
        answer = State.Error.ConnectionError
        viewModel.onRefresh()
        viewModel.await { it.error != null }
        rule.onNodeWithText("Anna").assertIsDisplayed()
    }
}
