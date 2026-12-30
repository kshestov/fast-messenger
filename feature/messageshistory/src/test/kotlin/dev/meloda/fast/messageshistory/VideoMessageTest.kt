package dev.meloda.fast.messageshistory

import android.os.Bundle
import androidx.compose.ui.text.input.TextFieldValue
import com.slack.eithernet.ApiResult
import dev.meloda.fast.messageshistory.model.MessageDialog
import dev.meloda.fast.messageshistory.model.MessageOption
import dev.meloda.fast.messageshistory.video.VideoRecording
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.model.api.domain.asRequestString
import dev.meloda.fast.model.api.domain.canBeEditedWithoutLoss
import dev.meloda.fast.model.api.responses.VideoMessageShapesResponse
import dev.meloda.fast.model.api.responses.VideoMessageUploadInfoResponse
import dev.meloda.fast.model.api.responses.VideosUploadResponse
import dev.meloda.fast.network.ApiResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoMessageTest : ChatTest() {

    private val requests = mutableListOf<Pair<String, Any?>>()
    private var isUploadBroken = false
    private var uploadError: String? = null

    init {
        videosService = fake { method, args ->
            requests += method to args.first()
            when (method) {
                "getVideoMessageShapes" -> ApiResult.success(
                    ApiResponse(
                        null,
                        VideoMessageShapesResponse(
                            shapes = listOf(3L, 7L).map(VideoMessageShapesResponse::Shape),
                            order = listOf(7L, 3L)
                        )
                    )
                )

                "getVideoMessageUploadInfo" -> ApiResult.success(
                    ApiResponse(
                        null, VideoMessageUploadInfoResponse("https://upload", 77, 1, "key")
                    )
                )

                else -> if (isUploadBroken) ApiResult.networkFailure(IOException())
                else ApiResult.success(VideosUploadResponse(null, null, null, null, uploadError))
            }
        }
    }

    private fun recording() = VideoRecording(
        file = File(context.cacheDir, "video.mp4").apply { writeText("video") },
        preview = File(context.cacheDir, "video.jpg").apply { writeText("image") },
        seconds = 5
    )

    private fun waitForAnswers() = repeat(20) {
        Thread.sleep(10)
        settle()
    }

    private fun MessagesHistoryViewModelImpl.newest() = messages.value.first()

    private fun MessagesHistoryViewModelImpl.newestVideo() =
        newest().attachments?.single() as VkVideoMessageDomain

    @Test
    fun `a video message is uploaded and sent, the text stays`() {
        val viewModel = open()
        viewModel.onMessageInputChanged(TextFieldValue("draft"))
        val recording = recording()
        viewModel.onVideoMessageRecorded(recording)

        assertEquals(5, viewModel.newestVideo().durationSeconds)
        assertTrue(viewModel.newestVideo().videoUrl!!.startsWith("file:"))

        waitForAnswers()
        assertEquals(
            listOf(
                "getVideoMessageShapes" to mapOf("client_version" to "0"),
                "getVideoMessageUploadInfo" to mapOf("shape_id" to "7"),
                "upload" to "https://upload"
            ),
            requests
        )
        val sent = (sendRequests.single()[4] as List<*>).single() as VkVideoMessageDomain
        assertEquals("video_message1_77_key", sent.asRequestString())
        assertEquals(null, sendRequests.single()[2])
        assertEquals(201L, viewModel.newest().id)
        assertEquals("draft", viewModel.screenState.value.message.text)
        assertFalse(viewModel.newest().canBeEditedWithoutLoss())
        // It is played from the file until VK has processed it
        assertTrue(recording.file.exists())
    }

    @Test
    fun `a video VK has not processed yet is shown from the file`() {
        val viewModel = open()
        viewModel.onVideoMessageRecorded(recording())
        waitForAnswers()

        fun shown() = viewModel.uiMessages.value
            .filterIsInstance<dev.meloda.fast.ui.model.vk.MessageUiItem.Message>()
            .first().attachments!!.first() as VkVideoMessageDomain

        val fromVk = VkVideoMessageDomain(id = 77, image = null, ownerId = 1)
        chat[chat.lastIndex] = chat.last().copy(attachments = listOf(fromVk))
        viewModel.onRefresh()
        waitForAnswers()
        assertEquals(null, viewModel.newestVideo().videoUrl)
        assertTrue(shown().videoUrl!!.startsWith("file:"))

        chat[chat.lastIndex] =
            chat.last().copy(attachments = listOf(fromVk.copy(videoUrl = "https://mp4")))
        viewModel.onRefresh()
        waitForAnswers()
        assertEquals("https://mp4", shown().videoUrl)
    }

    @Test
    fun `a video message that failed to upload is kept and sent again`() {
        val viewModel = open()
        isUploadBroken = true
        val recording = recording()
        viewModel.onVideoMessageRecorded(recording)
        waitForAnswers()
        assertTrue(viewModel.newest().isFailed())
        assertTrue(recording.file.exists())

        // The upload server answers with an error
        isUploadBroken = false
        uploadError = "bad file"
        retry(viewModel)
        waitForAnswers()
        assertTrue(viewModel.newest().isFailed())
        assertEquals("bad file", ShadowToast.getTextOfLatestToast())
        assertEquals(emptyList<Any>(), sendRequests)

        uploadError = null
        retry(viewModel)
        waitForAnswers()
        assertEquals(201L, viewModel.newest().id)
    }

    private fun retry(viewModel: MessagesHistoryViewModelImpl) = viewModel.onDialogItemPicked(
        MessageDialog.MessageOptions(viewModel.newest()),
        Bundle().apply {
            putLong("cmId", viewModel.newest().cmId)
            putParcelable("option", MessageOption.Retry)
        }
    )

    @Test
    fun `the others see that a video message is recorded`() {
        val viewModel = open()
        repeat(3) { viewModel.onVideoMessageRecording() }
        assertEquals(listOf("videomessage"), activities)
    }
}
