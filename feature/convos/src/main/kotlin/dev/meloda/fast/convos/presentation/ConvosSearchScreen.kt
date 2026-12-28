package dev.meloda.fast.convos.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.meloda.fast.convos.ConvosSearchViewModel
import dev.meloda.fast.convos.model.ConvosSearchState
import dev.meloda.fast.convos.model.UiSearchResult
import dev.meloda.fast.domain.util.searchSnippet
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.SearchTopBar
import dev.meloda.fast.ui.theme.LocalBottomPadding
import dev.meloda.fast.ui.theme.LocalHazeState
import dev.meloda.fast.ui.theme.LocalThemeConfig

/** Chats come first, then the messages of all chats. */
@Composable
fun ConvosSearchScreen(
    viewModel: ConvosSearchViewModel,
    state: ConvosSearchState,
    onResultClick: (UiSearchResult) -> Unit
) {
    val theme = LocalThemeConfig.current
    val hazeState = LocalHazeState.current
    val listState = rememberLazyListState()

    // The position belongs to the previous results
    var shownQuery by rememberSaveable { mutableStateOf(state.resultsQuery) }
    LaunchedEffect(state.resultsQuery) {
        if (shownQuery != state.resultsQuery) {
            shownQuery = state.resultsQuery
            listState.scrollToItem(0)
        }
    }

    val isPaginationConditionMet by remember(state.canPaginate, listState) {
        derivedStateOf {
            val lastIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            state.canPaginate && lastIndex >= listState.layoutInfo.totalItemsCount - 6
        }
    }
    LaunchedEffect(isPaginationConditionMet) {
        if (isPaginationConditionMet) viewModel.onPaginationConditionsMet()
    }

    val toolbarColor by animateColorAsState(
        targetValue = if (listState.canScrollBackward) {
            MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
        } else MaterialTheme.colorScheme.surface,
        label = "searchToolbarColor"
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            SearchTopBar(
                initialQuery = state.query.orEmpty(),
                hint = stringResource(R.string.convos_search_hint),
                onQueryChanged = viewModel::onQueryChanged,
                onClose = viewModel::onClosed,
                modifier = Modifier.background(toolbarColor)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .then(if (theme.enableBlur) Modifier.hazeSource(state = hazeState) else Modifier)
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .imePadding(),
            state = listState
        ) {
            if (state.chats.isNotEmpty()) {
                item(key = "chats") { SectionTitle(stringResource(R.string.title_convos)) }
                items(
                    items = state.chats,
                    key = { "chat${it.convoId}" }
                ) { result ->
                    SearchResultItem(result, state.resultsQuery, onClick = { onResultClick(result) })
                }
            }

            if (state.messages.isNotEmpty()) {
                item(key = "messages") {
                    SectionTitle(stringResource(R.string.convos_search_messages))
                }
                items(
                    items = state.messages,
                    key = { "message${it.messageId}" }
                ) { result ->
                    SearchResultItem(result, state.resultsQuery, onClick = { onResultClick(result) })
                }
            }

            item(key = "state") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when {
                        state.isLoading -> CircularProgressIndicator()

                        state.isFailed -> {
                            Text(
                                text = stringResource(R.string.friends_search_failed),
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = viewModel::onRetry) {
                                Text(text = stringResource(R.string.try_again))
                            }
                        }

                        state.resultsQuery.isNotEmpty() &&
                                state.chats.isEmpty() && state.messages.isEmpty() -> Text(
                            text = stringResource(R.string.convos_search_empty),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(LocalBottomPadding.current + 8.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SearchResultItem(
    result: UiSearchResult,
    query: String,
    onClick: () -> Unit
) {
    val matchColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Box(modifier = Modifier.size(54.dp)) {
            ConvoAvatar(avatar = result.avatar, isUserAccount = result.isAccount)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 54.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = result.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.weight(1f)
                )
                result.date?.let { date ->
                    Text(
                        text = date,
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            result.text?.let { text ->
                val snippet = remember(text, query, matchColor) {
                    if (result.messageId == null) text
                    else text.searchSnippet(
                        query = query,
                        matchStyle = SpanStyle(color = matchColor, fontWeight = FontWeight.Medium)
                    )
                }
                Text(
                    text = snippet,
                    maxLines = if (result.messageId == null) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}
