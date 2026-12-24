package dev.meloda.fast.convos.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.meloda.fast.convos.model.ConvosScreenState
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.ConvoOption
import dev.meloda.fast.ui.model.vk.UiConvo
import dev.meloda.fast.ui.theme.LocalBottomPadding
import dev.meloda.fast.ui.theme.LocalThemeConfig
import dev.meloda.fast.common.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ConvosList(
    modifier: Modifier = Modifier,
    convos: ImmutableList<UiConvo>,
    onConvosClick: (Long) -> Unit,
    onConvosLongClick: (Long) -> Unit,
    screenState: ConvosScreenState,
    state: LazyListState,
    maxLines: Int,
    onBirthdayBannerClose: () -> Unit,
    onOptionClicked: (ConvoOption) -> Unit,
    padding: PaddingValues
) {
    val theme = LocalThemeConfig.current
    val coroutineScope = rememberCoroutineScope()

    KeepTopOnReorder(convos = convos, state = state)

    LazyColumn(
        modifier = modifier,
        state = state
    ) {
        item {
            Spacer(modifier = Modifier.height(padding.calculateTopPadding()))
            Spacer(modifier = Modifier.height(8.dp))
            // Shares the item with the spacers: a separate one would be inserted
            // above the viewport of a list that is already scrolled to the top.
            if (!screenState.birthdayUsers.isEmpty()) {
                BirthdayBanner(
                    users = screenState.birthdayUsers,
                    onUserClick = onConvosClick,
                    onCloseClick = onBirthdayBannerClose,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                )
            }
        }
        items(
            items = convos.values,
            key = UiConvo::id,
        ) { convo ->
            val isUserAccount by remember(convo) {
                derivedStateOf {
                    convo.id == UserConfig.userId
                }
            }

            ConvoItem(
                onItemClick = onConvosClick,
                onItemLongClick = onConvosLongClick,
                onOptionClicked = onOptionClicked,
                maxLines = maxLines,
                isUserAccount = isUserAccount,
                convo = convo,
                modifier =
                    if (theme.enableAnimations) Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null
                    )
                    else Modifier
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (theme.enableAnimations)
                            Modifier.animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = null
                            )
                        else Modifier
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (screenState.isPaginating) {
                    CircularProgressIndicator()
                }

                if (screenState.isPaginationExhausted) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch(Dispatchers.Main) {
                                state.scrollToItem(14)
                                state.animateScrollToItem(0)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard_arrow_up_round_24),
                            contentDescription = null
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Spacer(modifier = Modifier.height(LocalBottomPadding.current))
            }
        }
    }
}

/**
 * LazyColumn follows the first visible item by its key. When the first chat is only partly
 * scrolled under the toolbar, chats that come above it would stay hidden and the list would
 * look scrolled down, so near the top the position is kept instead of the item.
 */
@Composable
private fun KeepTopOnReorder(
    convos: ImmutableList<UiConvo>,
    state: LazyListState
) {
    val previousFirstId = remember { mutableListOf<Long>() }

    SideEffect {
        val firstId = convos.firstOrNull()?.id
        val isFirstChanged = previousFirstId.isNotEmpty() && previousFirstId.first() != firstId
        previousFirstId.clear()
        firstId?.let(previousFirstId::add)

        if (!isFirstChanged) return@SideEffect

        Snapshot.withoutReadObservation {
            if (state.firstVisibleItemIndex == FIRST_CONVO_INDEX && !state.isScrollInProgress) {
                state.requestScrollToItem(
                    index = FIRST_CONVO_INDEX,
                    scrollOffset = state.firstVisibleItemScrollOffset
                )
            }
        }
    }
}

/** Item 0 holds the space under the toolbar. */
private const val FIRST_CONVO_INDEX = 1
