package dev.meloda.fast.chatmaterials.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.meloda.fast.chatmaterials.model.ContactFriendsState
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.FriendItem
import dev.meloda.fast.ui.components.FullScreenContainedLoader
import dev.meloda.fast.ui.model.vk.UiFriend
import dev.meloda.fast.ui.theme.LocalThemeConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContactFriendsScreen(
    state: ContactFriendsState,
    padding: PaddingValues,
    onQueryChanged: (String) -> Unit,
    /** The keyboard leaves little room for the results. */
    onSearchFocused: () -> Unit,
    onRefresh: () -> Unit,
    setCanScrollBackward: (Boolean) -> Unit,
    onPhotoClicked: (url: String) -> Unit,
    onFriendClicked: (userId: Long) -> Unit,
    onMessageClicked: (userId: Long) -> Unit
) {
    if (state.isLoading && !state.hasFriends) {
        FullScreenContainedLoader()
        return
    }

    val maxLines = if (LocalThemeConfig.current.enableMultiline) 2 else 1
    val listState = rememberLazyListState()

    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollBackward }.collect(setCanScrollBackward)
    }

    // The position belongs to the previous results.
    var shownQuery by rememberSaveable { mutableStateOf(state.query) }
    LaunchedEffect(state.query) {
        if (shownQuery != state.query) {
            shownQuery = state.query
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding())
            .imePadding()
    ) {
        if (state.hasFriends) {
            SearchField(
                initialQuery = state.query,
                onQueryChanged = onQueryChanged,
                onFocused = onSearchFocused
            )
        }

        PullToRefreshBox(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            isRefreshing = state.isLoading,
            onRefresh = onRefresh
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 8.dp)
            ) {
                // Friends that were loaded before stay when an update fails
                val message = when {
                    state.hasFriends && state.friends.isNotEmpty() -> null
                    state.hasFriends -> R.string.friends_search_empty
                    state.error == ContactFriendsState.Error.HIDDEN -> R.string.contact_friends_hidden
                    state.error == ContactFriendsState.Error.FAILED -> R.string.contact_friends_failed
                    else -> R.string.contact_friends_none
                }
                if (message != null) {
                    item(key = "message") {
                        Message(
                            text = stringResource(message),
                            onRetry = onRefresh.takeIf {
                                !state.hasFriends &&
                                        state.error == ContactFriendsState.Error.FAILED
                            }
                        )
                    }
                }

                items(items = state.friends, key = UiFriend::userId) { friend ->
                    FriendItem(
                        friend = friend,
                        maxLines = maxLines,
                        onPhotoClicked = onPhotoClicked,
                        onMessageClicked = onMessageClicked,
                        onClick = { onFriendClicked(friend.userId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, onRetry: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = text, textAlign = TextAlign.Center)
        if (onRetry != null) {
            TextButton(onClick = onRetry) {
                Text(text = stringResource(R.string.try_again))
            }
        }
    }
}

@Composable
private fun SearchField(
    initialQuery: String,
    onQueryChanged: (String) -> Unit,
    onFocused: () -> Unit
) {
    // Kept here, because text coming back through a flow can lag behind the keyboard.
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    val focusManager = LocalFocusManager.current

    val changeText = { newText: String ->
        text = newText
        onQueryChanged(newText)
    }

    TextField(
        value = text,
        onValueChange = changeText,
        placeholder = { Text(text = stringResource(R.string.contact_friends_search_hint)) },
        leadingIcon = {
            Icon(painter = painterResource(R.drawable.ic_search_24), contentDescription = null)
        },
        trailingIcon = if (text.isEmpty()) null else {
            {
                IconButton(onClick = { changeText("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_round_24),
                        contentDescription = stringResource(R.string.action_clear)
                    )
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .onFocusChanged { if (it.isFocused) onFocused() }
    )
}
