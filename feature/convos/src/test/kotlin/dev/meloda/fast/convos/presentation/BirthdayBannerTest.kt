package dev.meloda.fast.convos.presentation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.text.LinkAnnotation
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import dev.meloda.fast.convos.model.BirthdayUser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BirthdayBannerTest {

    @get:Rule
    val rule = createComposeRule()

    private val opened = mutableListOf<Long>()

    private fun show(vararg names: String) = rule.setContent {
        BirthdayBanner(
            users = names.mapIndexed { index, name -> BirthdayUser(index + 1L, name) }
                .toImmutableList(),
            onUserClick = { opened += it },
            onCloseClick = {}
        )
    }

    private fun clickLink(id: Long) = rule.onNodeWithText("Birthdays today", substring = true)
        .performFirstLinkClick { (it.item as LinkAnnotation.Clickable).tag == "$id" }

    @Test
    fun `every name opens its own chat, also when the names are the same`() {
        show("Anna Li", "Anna", "Anna")
        clickLink(2)
        clickLink(3)
        clickLink(1)
        assertEquals(listOf(2L, 3L, 1L), opened)
    }

    @Test
    fun `the banner of one person opens the chat once`() {
        show("Anna Li")
        rule.onNodeWithText("Anna Li has a birthday today").performFirstLinkClick()
        assertEquals(listOf(1L), opened)
        rule.onNodeWithText("Anna Li has a birthday today").performClick()
        assertEquals(listOf(1L, 1L), opened)
    }
}
