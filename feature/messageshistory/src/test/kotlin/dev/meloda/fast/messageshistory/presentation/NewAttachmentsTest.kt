package dev.meloda.fast.messageshistory.presentation

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.messageshistory.presentation.attachments.Attachments
import dev.meloda.fast.messageshistory.presentation.attachments.LocalPolls
import dev.meloda.fast.messageshistory.presentation.attachments.PollsState
import dev.meloda.fast.messageshistory.presentation.attachments.pollKey
import dev.meloda.fast.messageshistory.voice.VoiceRecordingState
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.domain.util.ACTION_PEER_TAG
import dev.meloda.fast.domain.util.extractActionText
import dev.meloda.fast.domain.util.withActionPeers
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.OnlineStatus
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.model.api.domain.VkStoryDomain
import dev.meloda.fast.model.api.domain.VkUnknownAttachment
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewAttachmentsTest {

    @get:Rule
    val rule = createComposeRule()

    private val answers = listOf(
        VkPollDomain.Answer(1, "One", 1, 25.0), VkPollDomain.Answer(2, "Two", 3, 75.0)
    )
    private var polls by mutableStateOf(PollsState())
    private val votes = mutableListOf<Set<Long>>()

    @Before
    fun setUp() = AppSettings.init(
        RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    )

    private fun show(attachment: VkAttachment) {
        polls = PollsState(isVotingEnabled = true, onVote = { _, ids -> votes += ids })
        rule.setContent {
            CompositionLocalProvider(LocalPolls provides polls) {
                Attachments(attachments = ImmutableList.of(attachment), withText = false, withReply = false)
            }
        }
    }

    @Test
    fun `a tap votes and the results come after it`() {
        val poll = VkPollDomain(id = 1, question = "Question?", answers = answers, votes = 4)
        show(poll)
        rule.onNodeWithText("Question?").assertIsDisplayed()
        rule.onNodeWithText("75%").assertDoesNotExist()

        rule.onNodeWithText("Two").performClick()
        assertEquals(listOf(setOf(2L)), votes)

        polls = polls.copy(updated = mapOf(poll.pollKey to poll.copy(votedIds = setOf(2))))
        rule.onNodeWithText("75%").assertIsDisplayed()
        rule.onNodeWithText("Retract vote").performClick()
        assertEquals(emptySet<Long>(), votes.last())
    }

    @Test
    fun `a tap never does nothing silently`() {
        val poll = VkPollDomain(id = 1, question = "?", answers = answers)
        // VK says that the user can't vote: it is tried anyway, for the reason
        show(poll.copy(canVote = false))
        rule.onNodeWithText("One").performClick()
        assertEquals(listOf(setOf(1L)), votes)

        fun become(newPoll: VkPollDomain, isSending: Boolean = false) {
            polls = polls.copy(
                updated = mapOf(poll.pollKey to newPoll),
                voting = if (isSending) setOf(poll.pollKey) else emptySet()
            )
            rule.waitForIdle()
        }

        // Another answer changes the vote
        become(poll.copy(votedIds = setOf(1)))
        rule.onNodeWithText("Two").performClick()
        assertEquals(setOf(2L), votes.last())
        assertEquals(2, votes.size)

        become(poll.copy(votedIds = setOf(1), canUnvote = false))
        rule.onNodeWithText("Two").performClick()
        assertEquals("This vote can’t be changed", ShadowToast.getTextOfLatestToast())

        become(poll.copy(isClosed = true))
        rule.onNodeWithText("Two").performClick()
        assertEquals("The poll is closed", ShadowToast.getTextOfLatestToast())

        become(poll, isSending = true)
        rule.onNodeWithText("Two").performClick()
        assertEquals(2, votes.size)
    }

    @Test
    fun `a link to a poll turns into the poll`() {
        val link = VkLinkDomain("https://m.vk.ru/poll3_1", "Title", null, null, null, false)
        show(link)
        rule.onNodeWithText("Title").assertIsDisplayed()

        val poll = VkPollDomain(id = 1, ownerId = 3, question = "Question?", answers = answers)
        polls = polls.copy(updated = mapOf(poll.pollKey to poll))
        rule.onNodeWithText("Question?").assertIsDisplayed()
        rule.onNodeWithText("Title").assertDoesNotExist()
    }

    private fun user(id: Long) = VkUser(
        id = id, firstName = "Anna", lastName = "Lee", onlineStatus = OnlineStatus.Offline,
        photo50 = null, photo100 = null, photo200 = null, photo400Orig = null, lastSeen = null,
        lastSeenStatus = null, birthday = null
    )

    @Test
    fun `names in a service message are links`() {
        val message = VkMessage(
            id = 1, cmId = 1, text = null, isOut = false, peerId = 2_000_000_001, fromId = 10,
            date = 0, randomId = 0, action = VkMessage.Action.CHAT_KICK_USER, actionMemberId = 20,
            actionText = null, actionCmId = null, actionMessage = null, updateTime = null,
            pinnedAt = null, isPinned = false, isImportant = false, isSpam = false,
            forwards = null, attachments = null, replyMessage = null, formatData = null,
            geoType = null, user = user(10),
            group = null,
            actionUser = user(20),
            actionGroup = null, isDeleted = false
        )
        listOf(VkMessage.Action.CHAT_KICK_USER, VkMessage.Action.CHAT_INVITE_USER).forEach { action ->
            val named = message.copy(action = action)
            val text = named.extractActionText(
                resources = RuntimeEnvironment.getApplication().resources,
                youPrefix = "You",
                showTime = false
            )!!.withActionPeers(named)

            val peers = text.getStringAnnotations(ACTION_PEER_TAG, 0, text.length)
            assertEquals(listOf("10", "20"), peers.map { it.item })
            assertEquals(0, peers.first().start)
            assertEquals(listOf("Anna Lee", "Anna Lee"), peers.map { text.substring(it.start, it.end) })
        }
    }

    @Test
    fun `several answers are sent with the button`() {
        show(VkPollDomain(id = 1, question = "?", answers = answers, isMultiple = true))
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("Two").performClick()
        assertEquals(0, votes.size)

        rule.onNodeWithText("Vote").performClick()
        assertEquals(listOf(setOf(1L, 2L)), votes)
    }

    @Test
    fun `nobody votes while messages are selected`() {
        show(VkPollDomain(id = 1, question = "?", answers = answers))
        polls = polls.copy(isVotingEnabled = false)
        rule.onNodeWithText("One").performClick()
        assertEquals(0, votes.size)
    }

    @Test
    fun `a voice message without a waveform is drawn`() {
        show(VkAudioMessageDomain(1, 1, 65, emptyList(), "", "", "", null, null))
        rule.onNodeWithText("1:05").assertIsDisplayed()
    }

    @Test
    fun `a story that is gone says so`() {
        show(VkStoryDomain(id = 1, ownerId = 2, date = 0, photo = null, isUnavailable = true))
        rule.onNodeWithText("Story").assertIsDisplayed()
        rule.onNodeWithText("The story is no longer available").assertIsDisplayed()
    }

    @Test
    fun `an unknown attachment has a readable name`() {
        show(VkUnknownAttachment)
        rule.onNodeWithText("Unsupported attachment").assertIsDisplayed()
    }

    @Test
    fun `the recording takes the place of the text field and gives it back`() {
        var recording by mutableStateOf<VoiceRecordingState?>(null)
        var showKeyboard by mutableStateOf(false)
        rule.setContent {
            MessagesHistoryScreen(
                screenState = MessagesHistoryScreenState.EMPTY.copy(isLoading = false),
                voiceRecording = recording,
                onVoiceRecordingDeleted = { recording = null },
                showKeyboard = showKeyboard,
                onKeyboardShown = {}
            )
        }
        recording = VoiceRecordingState(seconds = 7)
        rule.onNodeWithText("0:07").assertIsDisplayed()

        // A reply asks for the keyboard when there is no text field
        showKeyboard = true
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Delete the recording").performClick()
        rule.onNodeWithText("0:07").assertDoesNotExist()
    }
}
