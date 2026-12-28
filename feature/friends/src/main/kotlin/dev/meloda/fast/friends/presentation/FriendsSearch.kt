package dev.meloda.fast.friends.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.meloda.fast.friends.model.FriendsSearchResults
import dev.meloda.fast.friends.navigation.Friends
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.UiFriend
import dev.meloda.fast.ui.theme.LocalBottomPadding
import dev.meloda.fast.ui.theme.LocalHazeState
import dev.meloda.fast.ui.theme.LocalReselectedTab
import dev.meloda.fast.ui.theme.LocalThemeConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsSearchBar(
    initialQuery: String,
    onQueryChanged: (String) -> Unit,
    onClose: () -> Unit
) {
    // Kept here, because text coming back through a flow can lag behind the keyboard.
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val changeText = { newText: String ->
        text = newText
        onQueryChanged(newText)
    }

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) {
        // Coming back to found people must not open the keyboard over them.
        if (text.isEmpty()) focusRequester.requestFocus()
    }

    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back_round_24),
                    contentDescription = stringResource(R.string.cancel)
                )
            }
        },
        title = {
            TextField(
                value = text,
                onValueChange = changeText,
                placeholder = { Text(text = stringResource(R.string.friends_search_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        },
        actions = {
            if (text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        changeText("")
                        focusRequester.requestFocus()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_round_24),
                        contentDescription = stringResource(R.string.action_clear)
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

/** Friends come first, then the other people of VK. */
@Composable
fun FriendsSearchList(
    results: FriendsSearchResults,
    padding: PaddingValues,
    onPhotoClicked: (url: String) -> Unit,
    onMessageClicked: (userId: Long) -> Unit,
    onRetry: () -> Unit,
    setCanScrollBackward: (Boolean) -> Unit,
    onScrolledToTop: () -> Unit
) {
    val theme = LocalThemeConfig.current
    val hazeState = LocalHazeState.current
    val maxLines = if (theme.enableMultiline) 2 else 1
    val listState = rememberLazyListState()

    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollBackward }.collect(setCanScrollBackward)
    }

    // The position belongs to the previous results.
    var shownQuery by rememberSaveable { mutableStateOf(results.query) }
    LaunchedEffect(results.query) {
        if (shownQuery != results.query) {
            shownQuery = results.query
            listState.scrollToItem(0)
        }
    }

    val isTabReselected = LocalReselectedTab.current[Friends] == true
    LaunchedEffect(isTabReselected) {
        if (isTabReselected) {
            listState.animateScrollToItem(0)
            onScrolledToTop()
        }
    }

    LazyColumn(
        modifier = Modifier
            .then(if (theme.enableBlur) Modifier.hazeSource(state = hazeState) else Modifier)
            .fillMaxSize()
            .imePadding(),
        state = listState
    ) {
        item(key = "top") {
            Spacer(modifier = Modifier.height(padding.calculateTopPadding() + 16.dp))
        }

        fun people(users: List<UiFriend>) = items(items = users, key = UiFriend::userId) { user ->
            FriendItem(
                friend = user,
                maxLines = maxLines,
                onPhotoClicked = onPhotoClicked,
                onMessageClicked = onMessageClicked
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        people(results.friends)

        if (results.people.isNotEmpty()) {
            item(key = "global") {
                Text(
                    text = stringResource(R.string.friends_search_global),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                )
            }
            people(results.people)
        }

        item(key = "state") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    results.isLoading -> CircularProgressIndicator()

                    results.isFailed -> {
                        Text(
                            text = stringResource(R.string.friends_search_failed),
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = onRetry) {
                            Text(text = stringResource(R.string.try_again))
                        }
                    }

                    results.friends.isEmpty() && results.people.isEmpty() -> Text(
                        text = stringResource(R.string.friends_search_empty),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item(key = "bottom") {
            Box(modifier = Modifier.height(LocalBottomPadding.current + 8.dp))
        }
    }
}
