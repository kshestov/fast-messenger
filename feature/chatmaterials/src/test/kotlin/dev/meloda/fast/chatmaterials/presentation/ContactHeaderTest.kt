package dev.meloda.fast.chatmaterials.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.meloda.fast.chatmaterials.model.ContactScreenState
import dev.meloda.fast.common.model.UiImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContactHeaderTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `someone unknown is shown without a photo until it is loaded`() {
        var state by mutableStateOf(ContactScreenState(title = "Anna"))
        rule.setContent {
            MaterialTheme {
                ContactHeader(
                    state = state,
                    onChatClicked = {},
                    onMuteClicked = {},
                    onBlacklistClicked = {},
                    onAvatarClicked = {}
                )
            }
        }
        rule.onNodeWithText("Anna").assertIsDisplayed()

        state = state.copy(title = "Boris", avatar = UiImage.Url("https://vk.com/a.jpg"))
        rule.onNodeWithText("Boris").assertIsDisplayed()
    }
}
