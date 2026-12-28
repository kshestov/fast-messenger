package dev.meloda.fast.friends.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.meloda.fast.friends.FriendsViewModel
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.ActionInvokeDismiss
import dev.meloda.fast.ui.components.MaterialDialog
import dev.meloda.fast.ui.components.SegmentedButtonItem
import dev.meloda.fast.ui.components.SegmentedButtonsRow
import dev.meloda.fast.ui.components.SearchTopBar
import dev.meloda.fast.ui.components.SelectionType
import dev.meloda.fast.ui.theme.LocalHazeState
import dev.meloda.fast.ui.theme.LocalThemeConfig
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.common.buildImmutableList

@OptIn(ExperimentalMaterial3Api::class, ExperimentalHazeMaterialsApi::class)
@Composable
fun FriendsRoute(
    friendsViewModel: FriendsViewModel,
    onError: (BaseError) -> Unit,
    onPhotoClicked: (url: String) -> Unit,
    onMessageClicked: (userid: Long) -> Unit,
    onScrolledToTop: () -> Unit,
) {
    val searchQuery by friendsViewModel.searchQuery.collectAsStateWithLifecycle()
    val currentTheme = LocalThemeConfig.current
    val hazeState = LocalHazeState.current

    var canScrollBackward by rememberSaveable {
        mutableStateOf(false)
    }

    val topBarContainerColorAlpha by animateFloatAsState(
        targetValue = if (!currentTheme.enableBlur || !canScrollBackward) 1f else 0f,
        label = "toolbarColorAlpha",
        animationSpec = tween(
            durationMillis = 200,
            easing = FastOutLinearInEasing
        )
    )

    val topBarContainerColor by animateColorAsState(
        targetValue = if (currentTheme.enableBlur || !canScrollBackward)
            MaterialTheme.colorScheme.surface
        else
            MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        label = "toolbarColorAlpha",
        animationSpec = tween(
            durationMillis = 200,
            easing = FastOutLinearInEasing
        )
    )

    var orderType: String by rememberSaveable { mutableStateOf("hints") }
    var showOrderDialog by rememberSaveable { mutableStateOf(false) }

    val orderPriority = stringResource(R.string.friends_order_priority)
    val orderName = stringResource(R.string.friends_order_name)
    val orderRandom = stringResource(R.string.friends_order_random)

    val orderTitleItems = remember {
        ImmutableList.of(
            orderPriority,
            orderName,
            orderRandom,
        )
    }

    val orderItems = remember {
        listOf("hints", "name", "random")
    }

    if (showOrderDialog) {
        var selectedIndex by remember {
            mutableIntStateOf(orderItems.indexOf(orderType))
        }

        MaterialDialog(
            onDismissRequest = { showOrderDialog = false },
            confirmText = stringResource(R.string.ok),
            confirmAction = {
                orderType = orderItems[selectedIndex]
            },
            cancelText = stringResource(R.string.cancel),
            selectionType = SelectionType.Single,
            items = orderTitleItems,
            preSelectedItems = ImmutableList.of(selectedIndex),
            onItemClick = {
                selectedIndex = it
            },
            title = stringResource(R.string.friends_order_by_title),
            actionInvokeDismiss = ActionInvokeDismiss.Always
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            Column(
                modifier = Modifier
                    .then(
                        if (currentTheme.enableBlur) {
                            Modifier.hazeEffect(
                                state = hazeState,
                                style = HazeMaterials.thick()
                            )
                        } else {
                            Modifier
                        }
                    )
                    .background(topBarContainerColor.copy(alpha = topBarContainerColorAlpha))
                    .fillMaxWidth()
            ) {
                if (searchQuery != null) {
                    SearchTopBar(
                        hint = stringResource(R.string.friends_search_hint),
                        initialQuery = searchQuery.orEmpty(),
                        onQueryChanged = friendsViewModel::onSearchQueryChanged,
                        onClose = friendsViewModel::onSearchClosed
                    )
                } else {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(id = R.string.title_friends),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // 22 bold, the same as the chat list title.
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 22.sp,
                                    lineHeight = 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        actions = {
                            val items = buildImmutableList {
                                add(
                                    SegmentedButtonItem(
                                        "search",
                                        R.drawable.ic_search_24
                                    )
                                )
                                add(
                                    SegmentedButtonItem(
                                        "filter",
                                        R.drawable.ic_filter_list_round_24
                                    )
                                )
                            }

                            SegmentedButtonsRow(
                                modifier = Modifier.padding(end = 8.dp),
                                items = items,
                                onClick = { index ->
                                    when (items[index].key) {
                                        "search" -> friendsViewModel.onSearchOpened()
                                        "filter" -> showOrderDialog = true
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    ) { padding ->
        if (searchQuery != null) {
            val results by friendsViewModel.searchResults.collectAsStateWithLifecycle()

            FriendsSearchList(
                results = results,
                padding = padding,
                onPhotoClicked = onPhotoClicked,
                onMessageClicked = onMessageClicked,
                onRetry = friendsViewModel::onSearchRetry,
                setCanScrollBackward = { canScrollBackward = it },
                onScrolledToTop = onScrolledToTop
            )
        } else {
            FriendsScreen(
                viewModel = friendsViewModel,
                orderType = orderType,
                padding = padding,
                onPhotoClicked = onPhotoClicked,
                onMessageClicked = onMessageClicked,
                setCanScrollBackward = { canScrollBackward = it },
                onScrolledToTop = onScrolledToTop
            )
        }
    }
}
