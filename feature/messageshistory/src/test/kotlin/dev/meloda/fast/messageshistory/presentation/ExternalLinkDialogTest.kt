package dev.meloda.fast.messageshistory.presentation

import android.app.Application
import android.content.ClipboardManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.meloda.fast.ui.components.ExternalLinkDialogHost
import dev.meloda.fast.ui.components.ExternalLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExternalLinkDialogTest {

    @get:Rule
    val rule = createComposeRule()

    private val app: Application = RuntimeEnvironment.getApplication()

    private fun copy(url: String, fallbackUrl: String? = null): String {
        ExternalLinks.open(url, fallbackUrl)
        rule.onNodeWithText("Copy link").performClick()
        rule.onNodeWithText(url).assertDoesNotExist()
        // Nothing is opened
        assertNull(shadowOf(app).nextStartedActivity)
        return app.getSystemService(ClipboardManager::class.java)
            .primaryClip!!.getItemAt(0).text.toString()
    }

    @Test
    fun `a link is copied instead of being opened`() {
        rule.setContent { MaterialTheme { ExternalLinkDialogHost() } }

        assertEquals("https://ya.ru/maps?a=1", copy("https://ya.ru/maps?a=1"))
        assertEquals("https://maps.ru/1,2", copy("geo:1,2", fallbackUrl = "https://maps.ru/1,2"))
    }
}
