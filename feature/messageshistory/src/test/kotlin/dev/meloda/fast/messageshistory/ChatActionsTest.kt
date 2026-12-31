package dev.meloda.fast.messageshistory

import android.os.Bundle
import androidx.compose.ui.text.input.TextFieldValue
import com.slack.eithernet.ApiResult
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.datastore.ChatDrafts
import dev.meloda.fast.messageshistory.model.ActionMode
import dev.meloda.fast.messageshistory.model.MessageDialog
import dev.meloda.fast.messageshistory.model.MessageOption
import dev.meloda.fast.messageshistory.presentation.attachments.pollKey
import dev.meloda.fast.messageshistory.presentation.attachments.toBars
import dev.meloda.fast.messageshistory.voice.VoiceInput
import dev.meloda.fast.messageshistory.voice.toWaveform
import dev.meloda.fast.model.InteractionType
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.data.VkAudioMessageData
import dev.meloda.fast.model.api.data.VkPollData
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.model.api.domain.asRequestString
import dev.meloda.fast.model.api.responses.FilesGetMessagesUploadServerResponse
import dev.meloda.fast.model.api.responses.FilesSaveFileResponse
import dev.meloda.fast.model.api.responses.FilesUploadFileResponse
import dev.meloda.fast.model.LinkPreview
import dev.meloda.fast.model.api.responses.ParseLinksResponse
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatActionsTest : ChatTest() {

    private val uploads = mutableListOf<Map<*, *>>()
    private var isUploadBroken = false
    private var recordedFile: File? = null

    init {
        voiceInput = object : VoiceInput {
            override val mimeType = "audio/ogg"
            override val fileExtension = "ogg"
            override fun start(file: File): Boolean {
                recordedFile = file.apply { writeText("voice") }
                return true
            }

            override fun maxAmplitude() = 1000
            override fun stop() = true
        }
        filesService = fake { method, args ->
            when (method) {
                "getUploadServer" -> {
                    uploads += args[0] as Map<*, *>
                    if (isUploadBroken) ApiResult.networkFailure(IOException())
                    else ApiResult.success(
                        ApiResponse(null, FilesGetMessagesUploadServerResponse("https://upload"))
                    )
                }

                "upload" -> ApiResult.success(FilesUploadFileResponse("file", null, null))
                else -> ApiResult.success(
                    ApiResponse(
                        null,
                        FilesSaveFileResponse(
                            type = "audio_message", file = null,
                            voiceMessage = VkAudioMessageData(
                                id = 77, ownerId = 1, duration = 3, waveform = null,
                                linkOgg = "https://ogg", linkMp3 = "https://mp3",
                                accessKey = "key", transcriptState = null, transcript = null
                            )
                        )
                    )
                )
            }
        }
    }

    /** Requests go through other threads. */
    private fun waitForAnswers() = repeat(20) {
        Thread.sleep(10)
        settle()
    }

    private fun MessagesHistoryViewModelImpl.type(text: String) =
        onMessageInputChanged(TextFieldValue(text))

    private fun MessagesHistoryViewModelImpl.newest() = messages.value.first()

    private fun MessagesHistoryViewModelImpl.retry(message: VkMessage) = onDialogItemPicked(
        MessageDialog.MessageOptions(message),
        Bundle().apply {
            putLong("cmId", message.cmId)
            putParcelable("option", MessageOption.Retry)
        }
    )

    private fun MessagesHistoryViewModelImpl.record() {
        onVoiceRecordingRequested()
        repeat(3) { settle() }
    }

    @Test
    fun `a voice message is uploaded and sent`() {
        val viewModel = open()
        viewModel.record()
        assertEquals(3, viewModel.voiceRecording.value?.seconds)

        viewModel.onActionButtonClicked()
        assertNull(viewModel.voiceRecording.value)
        val local = viewModel.newest().attachments?.single() as VkAudioMessageDomain
        assertEquals(3, local.duration)
        assertEquals(128, local.waveform.size)

        waitForAnswers()
        val sent = sendRequests.single()[4] as List<*>
        assertEquals("doc1_77_key", (sent.single() as VkAudioMessageDomain).asRequestString())
        assertEquals("audio_message", uploads.single()["type"])
        assertEquals(201L, viewModel.newest().id)
        // VK gave no waveform: the recorded one stays
        val uploaded = viewModel.newest().attachments?.single() as VkAudioMessageDomain
        assertEquals(local.waveform, uploaded.waveform)
        assertFalse(recordedFile!!.exists())
        assertEquals(ActionMode.RECORD_AUDIO, viewModel.screenState.value.actionMode)
    }

    @Test
    fun `a voice message that failed to upload is kept and sent again`() {
        val viewModel = open()
        isUploadBroken = true
        viewModel.record()
        viewModel.onActionButtonClicked()
        waitForAnswers()
        assertTrue(viewModel.newest().isFailed())
        assertTrue(recordedFile!!.exists())

        isUploadBroken = false
        viewModel.retry(viewModel.newest())
        assertFalse(viewModel.newest().isFailed())
        waitForAnswers()
        assertEquals(201L, viewModel.newest().id)
        assertEquals(31, viewModel.messages.value.size)
    }

    @Test
    fun `the background stops a recording and keeps it, a short one is dropped`() {
        val viewModel = open()
        viewModel.record()
        viewModel.onScreenVisibilityChanged(false)
        assertTrue(viewModel.voiceRecording.value!!.isStopped)
        repeat(5) { settle() }
        assertEquals(3, viewModel.voiceRecording.value?.seconds)

        viewModel.onVoiceRecordingDeleted()
        assertNull(viewModel.voiceRecording.value)
        assertFalse(recordedFile!!.exists())

        viewModel.onVoiceRecordingRequested()
        viewModel.onActionButtonClicked()
        waitForAnswers()
        assertFalse(recordedFile!!.exists())
        assertEquals(emptyList<Any>(), sendRequests)
    }

    @Test
    fun `a failed text is sent again with the same randomId`() {
        val viewModel = open()
        isSendingBroken = true
        viewModel.type("hello")
        viewModel.onActionButtonClicked()
        waitForAnswers()
        assertTrue(viewModel.newest().isFailed())

        // Fails once more: the ids of failed messages must not repeat
        viewModel.retry(viewModel.newest())
        waitForAnswers()
        assertTrue(viewModel.newest().isFailed())

        isSendingBroken = false
        viewModel.retry(viewModel.newest())
        waitForAnswers()
        assertEquals(201L, viewModel.newest().id)
        assertEquals("hello", viewModel.newest().text)
        assertEquals(3, sendRequests.size)
        assertEquals(1, sendRequests.map { it[1] }.distinct().size)
    }

    @Test
    fun `goes to an original that is not loaded and back to the newest messages`() {
        val viewModel = open()
        viewModel.onOriginalMessageClicked(50)
        repeat(2) { settle() }

        assertEquals(50L, viewModel.messageToFocus.value)
        assertEquals(ids(36..65), viewModel.ids())
        assertTrue(viewModel.hasNewerMessages.value)

        viewModel.onMessageFocused()
        viewModel.onReturnToNewestClicked()
        settle()
        assertEquals(ids(171..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `an original next to the loaded messages joins them`() {
        val viewModel = open()
        viewModel.onOriginalMessageClicked(165)
        repeat(2) { settle() }

        assertEquals(165L, viewModel.messageToFocus.value)
        assertEquals(ids(151..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)

        // The usual paging goes on without a gap
        viewModel.onMessageFocused()
        viewModel.onPaginationConditionsMet()
        settle()
        assertEquals(ids(121..200), viewModel.ids())
    }

    @Test
    fun `a loaded original is focused at once and a deleted one changes nothing`() {
        val viewModel = open()
        viewModel.onOriginalMessageClicked(180)
        assertEquals(180L, viewModel.messageToFocus.value)
        viewModel.onMessageFocused()

        chat.removeAll { it.id == 50L }
        viewModel.onOriginalMessageClicked(50)
        repeat(2) { settle() }
        assertNull(viewModel.messageToFocus.value)
        assertEquals(ids(171..200), viewModel.ids())
    }

    @Test
    fun `taps on the pinned message go to the earlier ones and around`() {
        fun note(id: Long, cmId: Long) {
            chat[chat.indexOfFirst { it.id == id }] = message(id).copy(
                action = VkMessage.Action.CHAT_PIN_MESSAGE, actionCmId = cmId
            )
        }
        // 190 is pinned now, 20 and 150 were pinned before it, 20 twice
        note(id = 60, cmId = 20)
        note(id = 160, cmId = 150)
        note(id = 170, cmId = 20)
        note(id = 195, cmId = 190)
        pinned = message(190)
        val viewModel = open()

        val visited = List(5) {
            viewModel.onPinnedMessageClicked(190)
            repeat(3) { settle() }
            assertFalse(viewModel.screenState.value.isLoadingOriginal)
            viewModel.messageToFocus.value.also { viewModel.onMessageFocused() }
        }
        assertEquals(listOf(190L, 20L, 150L, 190L, 20L), visited)
    }

    @Test
    fun `an unsent text comes back and a sent one does not`() {
        open().apply {
            type("draft")
            onScreenVisibilityChanged(false)
        }
        val viewModel = open()
        assertEquals("draft", viewModel.screenState.value.message.text)
        assertEquals(ActionMode.SEND, viewModel.screenState.value.actionMode)

        viewModel.onActionButtonClicked()
        assertEquals("", ChatDrafts.get(UserConfig.userId, peerId))
        waitForAnswers()
        assertEquals("", open().screenState.value.message.text)
    }

    @Test
    fun `typing is reported from time to time`() {
        ChatDrafts.save(UserConfig.userId, peerId, "draft")
        val viewModel = open()
        assertEquals(emptyList<String>(), activities)

        viewModel.type("a")
        viewModel.type("ab")
        assertEquals(listOf("typing"), activities)

        repeat(6) { settle() }
        // The cursor moves, the text is the same
        viewModel.type("ab")
        assertEquals(1, activities.size)
        viewModel.type("abc")
        assertEquals(2, activities.size)

        viewModel.type("")
        viewModel.record()
        assertEquals("audiomessage", activities.last())
        assertEquals(3, activities.size)
    }

    @Test
    fun `shows that the other one is typing until a message or a timeout`() {
        val viewModel = open()
        fun interact() {
            events.handleEvents(
                listOf(
                    LongPollParsedEvent.Interaction(InteractionType.Typing, peerId, listOf(peerId), 1, 0)
                )
            )
            repeat(10) {
                Thread.sleep(10)
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
        }

        interact()
        assertNotNull(viewModel.screenState.value.interaction)
        repeat(7) { settle() }
        assertNull(viewModel.screenState.value.interaction)

        interact()
        assertNotNull(viewModel.screenState.value.interaction)
        receive(message(201))
        assertNull(viewModel.screenState.value.interaction)
    }

    @Test
    fun `a vote brings the results`() {
        val votes = mutableListOf<Map<*, *>>()
        // Without it the answer may come before the second tap
        val canAnswer = CountDownLatch(1)
        pollsService = fake { method, args ->
            canAnswer.await(5, TimeUnit.SECONDS)
            when (method) {
                "addVote" -> {
                    votes += args[0] as Map<*, *>
                    ApiResult.success(ApiResponse(null, 1))
                }

                else -> ApiResult.success(ApiResponse(null, poll(votes = 5, votedIds = listOf(2))))
            }
        }
        val viewModel = open()
        val poll = poll(votes = 4, votedIds = emptyList()).toDomain()

        viewModel.onPollVoted(poll, setOf(2))
        // The second tap before the answer
        viewModel.onPollVoted(poll, setOf(1))
        canAnswer.countDown()
        waitForAnswers()

        assertEquals("2", votes.single()["answer_ids"])
        val updated: VkPollDomain = viewModel.updatedPolls.value.getValue(poll.pollKey)
        assertEquals(5, updated.votes)
        assertEquals(setOf(2L), updated.votedIds)
    }

    @Test
    fun `a vote is changed by taking the old one back, and an error is explained`() {
        val calls = mutableListOf<String>()
        var isAllowed = true
        val canAnswer = CountDownLatch(1)
        pollsService = fake { method, args ->
            canAnswer.await(5, TimeUnit.SECONDS)
            val params = args[0] as Map<*, *>
            calls += "$method ${params["answer_id"] ?: params["answer_ids"] ?: ""}".trim()
            when {
                method == "getById" ->
                    ApiResult.success(ApiResponse(null, poll(votes = 5, votedIds = listOf(2))))

                isAllowed -> ApiResult.success(ApiResponse(null, 1))
                else -> ApiResult.apiFailure(RestApiError(250, "Access to poll denied"))
            }
        }
        val viewModel = open()
        val poll = poll(votes = 5, votedIds = listOf(1)).toDomain()

        viewModel.onPollVoted(poll, setOf(2))
        assertEquals(setOf(poll.pollKey), viewModel.votingPolls.value)
        canAnswer.countDown()
        waitForAnswers()
        assertEquals(listOf("deleteVote 1", "addVote 2", "getById"), calls)
        assertEquals(emptySet<String>(), viewModel.votingPolls.value)

        isAllowed = false
        viewModel.onPollVoted(poll.copy(votedIds = emptySet()), setOf(1))
        waitForAnswers()
        assertTrue(ShadowToast.getTextOfLatestToast().endsWith("Access to poll denied"))
        assertEquals(emptySet<String>(), viewModel.votingPolls.value)
    }

    @Test
    fun `previews of the links on the screen are loaded together and once`() {
        val requests = mutableListOf<String?>()
        var isOffline = true
        linksService = fake { _, args ->
            requests += (args[0] as Map<*, *>)["links"] as String?
            if (isOffline) ApiResult.networkFailure(java.io.IOException())
            else ApiResult.success(
                ApiResponse(
                    null,
                    ParseLinksResponse(
                        listOf(null, ParseLinksResponse.Item(ParseLinksResponse.Link("Bridge")))
                    )
                )
            )
        }
        val viewModel = open()
        val urls = listOf("https://a.ru", "https://b.ru/?q=1&w=2")
        urls.forEach(viewModel::onLinkPreviewRequested)
        waitForAnswers()
        assertEquals(emptyMap<String, LinkPreview?>(), viewModel.linkPreviews.value)

        isOffline = false
        repeat(3) {
            urls.forEach(viewModel::onLinkPreviewRequested)
            waitForAnswers()
        }
        assertEquals(2, requests.size)
        val sent = org.json.JSONArray(requests.last())
        assertEquals(urls, List(sent.length(), sent::getString))
        assertEquals(
            mapOf(urls[0] to null, urls[1] to LinkPreview("Bridge", null)),
            viewModel.linkPreviews.value
        )
    }

    @Test
    fun `a poll that came as a link is loaded once`() {
        var requests = 0
        pollsService = fake { _, args ->
            requests++
            assertEquals("7043773", (args[0] as Map<*, *>)["owner_id"])
            ApiResult.success(ApiResponse(null, poll(votes = 5, votedIds = emptyList())))
        }
        val viewModel = open()
        val link = VkPollDomain.fromLink("https://m.vk.ru/poll7043773_1084")!!
        assertEquals(1084L, link.id)

        repeat(2) { viewModel.onPollRequested(link) }
        waitForAnswers()
        viewModel.onPollRequested(link)
        waitForAnswers()
        assertEquals("?", viewModel.updatedPolls.value.getValue(link.pollKey).question)
        assertEquals(1, requests)

        assertEquals(-5L, VkPollDomain.fromLink("https://vk.com/poll-5_6")?.ownerId)
        assertNull(VkPollDomain.fromLink("https://vk.com/pollution"))
        assertNull(VkPollDomain.fromLink("https://example.com/?u=https://vk.com/poll1_2"))
    }

    private fun poll(votes: Int, votedIds: List<Long>) = VkPollData(
        multiple = false, id = 9, votes = votes, anonymous = true, closed = false, endDate = 0,
        isBoard = null, canVote = true, answerIds = votedIds, canEdit = null, canReport = null,
        canShare = null, created = null, ownerId = 1, question = "?", disableUnvote = null,
        friends = null, embedHash = null,
        answers = listOf(
            VkPollData.Answer(1, 40.0, "one", 2), VkPollData.Answer(2, 60.0, "two", 3)
        ),
        authorId = null, background = null
    )

    @Test
    fun `any number of samples makes a waveform`() {
        listOf(1, 7, 127, 128, 1000).forEach { size ->
            val waveform = toWaveform(List(size) { it + 1 })
            assertEquals(128, waveform.size)
            assertEquals(31, waveform.max())
        }
        assertEquals(0, toWaveform(emptyList()).max())

        listOf(0, 1, 40, 128).forEach { size ->
            assertEquals(40, List(size) { 5 }.toBars(40).size)
        }
        assertEquals(1f, listOf(3, 31, 7).toBars(40).max())
    }
}
