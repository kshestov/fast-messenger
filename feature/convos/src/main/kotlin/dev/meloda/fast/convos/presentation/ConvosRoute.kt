package dev.meloda.fast.convos.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.meloda.fast.convos.model.ConvoIntent
import dev.meloda.fast.convos.model.ConvosScreenState

/** Neutral grey of the chat list in the dark theme, the same as Telegram's. */
private val ChatListDarkBackground = Color(0xFF181818)

@Composable
fun ConvosRoute(
    handleIntent: (ConvoIntent) -> Unit,
    screenState: ConvosScreenState,
    isArchive: Boolean,
    onSearchClick: () -> Unit,
    /** Shown instead of the list while the search is open. */
    searchContent: (@Composable () -> Unit)?,
) {
    LifecycleResumeEffect(Unit) {
        handleIntent(ConvoIntent.ScreenResumed)
        onPauseOrDispose {}
    }

    val colorScheme = MaterialTheme.colorScheme

    // In the dark theme the chat list sits on a neutral grey, like in Telegram.
    // The AMOLED theme keeps its pure black, the light theme is unchanged.
    val isRegularDarkTheme = colorScheme.background.luminance() < 0.5f &&
            colorScheme.background != Color.Black
    val listColorScheme = if (isRegularDarkTheme) {
        colorScheme.copy(
            background = ChatListDarkBackground,
            surface = ChatListDarkBackground
        )
    } else colorScheme

    MaterialTheme(
        colorScheme = listColorScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes
    ) {
        if (searchContent != null) {
            searchContent()
        } else {
            ConvosScreen(
                handleIntent = handleIntent,
                screenState = screenState,
                isArchive = isArchive,
                onSearchClick = onSearchClick,
            )
        }
    }

    HandleDialogs(
        handleIntent = handleIntent,
        screenState = screenState,
    )
}
