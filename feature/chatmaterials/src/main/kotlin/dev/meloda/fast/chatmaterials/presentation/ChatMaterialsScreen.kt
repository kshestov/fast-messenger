package dev.meloda.fast.chatmaterials.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.meloda.fast.chatmaterials.ChatMaterialsViewModel
import dev.meloda.fast.chatmaterials.ChatMaterialsViewModelImpl
import dev.meloda.fast.chatmaterials.ContactFriendsViewModel
import dev.meloda.fast.chatmaterials.ContactViewModel
import dev.meloda.fast.chatmaterials.model.ContactScreenState
import dev.meloda.fast.chatmaterials.model.MaterialType
import dev.meloda.fast.chatmaterials.presentation.materials.AudioMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.FileMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.LinkMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.PhotoMaterialsScreen
import dev.meloda.fast.chatmaterials.presentation.materials.VideoMaterialsScreen
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.theme.LocalHazeState
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.qualifier.named

@Composable
fun ChatMaterialsRoute(
    onBack: () -> Unit,
    onPhotoClicked: (urls: List<String>, index: Int) -> Unit,
    onNavigateToChat: (peerId: Long) -> Unit,
    onNavigateToContact: (peerId: Long) -> Unit,
    viewModel: ContactViewModel = koinViewModel()
) {
    val contactState by viewModel.screenState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // A second tap during the transition must not open the same screen twice
    val ifResumed: (action: () -> Unit) -> Unit = { action ->
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
    }

    ChatMaterialsScreen(
        contactState = contactState,
        onBack = onBack,
        onPhotoClicked = onPhotoClicked,
        onFileClicked = viewModel::onFileClicked,
        onMuteClicked = viewModel::onMuteClicked,
        onContactFriendClicked = viewModel::onFriendClicked,
        onBlacklistClicked = viewModel::onBlacklistClicked,
        onChatClicked = { ifResumed { onNavigateToChat(viewModel.peerId) } },
        onFriendClicked = { userId -> ifResumed { onNavigateToContact(userId) } },
        onFriendMessageClicked = { userId -> ifResumed { onNavigateToChat(userId) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMaterialsScreen(
    contactState: ContactScreenState,
    onBack: () -> Unit = {},
    onPhotoClicked: (urls: List<String>, index: Int) -> Unit = { _, _ -> },
    onFileClicked: (VkFileDomain) -> Unit = {},
    onMuteClicked: () -> Unit = {},
    onContactFriendClicked: () -> Unit = {},
    onBlacklistClicked: () -> Unit = {},
    onChatClicked: () -> Unit = {},
    onFriendClicked: (userId: Long) -> Unit = {},
    onFriendMessageClicked: (userId: Long) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState(true) }

    val titles = remember(contactState.areFriendsShown) {
        listOfNotNull(
            R.string.contact_friends.takeIf { contactState.areFriendsShown },
            R.string.chat_attachment_photos,
            R.string.chat_attachment_videos,
            R.string.chat_attachment_music,
            R.string.chat_attachment_files,
            R.string.chat_attachment_links,
        )
    }

    val pagerState = rememberPagerState(pageCount = titles::size)

    val selectedTabIndex by remember {
        derivedStateOf { pagerState.currentPage }
    }

    /** Whether the list of each tab is scrolled away from its top. */
    val scrolledPages = remember { mutableStateMapOf<Int, Boolean>() }

    val headerState = remember {
        CollapsingHeaderState(
            isListScrolled = { scrolledPages[pagerState.currentPage] == true }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AnimatedVisibility(
                        visible = headerState.isTitleHidden,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = contactState.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back_round_24),
                            contentDescription = null
                        )
                    }
                }
            )
        }
    ) { scaffoldPadding ->
        val padding = PaddingValues(
            top = 2.dp,
            bottom = scaffoldPadding.calculateBottomPadding()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = scaffoldPadding.calculateTopPadding())
        ) {
            ContactHeader(
                modifier = Modifier
                    .collapsing(headerState)
                    .scrollable(
                        state = rememberScrollableState(headerState::scrollBy),
                        orientation = Orientation.Vertical
                    ),
                state = contactState,
                onChatClicked = onChatClicked,
                onMuteClicked = onMuteClicked,
                onFriendClicked = onContactFriendClicked,
                onBlacklistClicked = onBlacklistClicked,
                onAvatarClicked = { url -> onPhotoClicked(listOf(url), 0) }
            )

            PrimaryScrollableTabRow(
                modifier = Modifier.fillMaxWidth(),
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                edgePadding = 0.dp
            ) {
                titles.forEachIndexed { index, resId ->
                    Tab(
                        selected = index == selectedTabIndex,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        text = { Text(text = stringResource(id = resId)) }
                    )
                }
            }

            CompositionLocalProvider(LocalHazeState provides hazeState) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(headerState.nestedScrollConnection),
                ) { index ->
                    when (titles[index]) {
                        R.string.chat_attachment_photos -> {
                            val viewModel: ChatMaterialsViewModel =
                                koinViewModel<ChatMaterialsViewModelImpl>(named(MaterialType.PHOTO))
                            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                            val baseError by viewModel.baseError.collectAsStateWithLifecycle()
                            val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()

                            PhotoMaterialsScreen(
                                modifier = Modifier,
                                screenState = screenState,
                                baseError = baseError,
                                padding = padding,
                                onRefresh = viewModel::onRefresh,
                                onSessionExpiredLogOutButtonClicked = { },
                                setCanScrollBackward = { scrolledPages[index] = it },
                                canPaginate = canPaginate,
                                onPaginationConditionsMet = viewModel::onPaginationConditionsMet,
                                onPhotoClicked = onPhotoClicked
                            )
                        }

                        R.string.chat_attachment_videos -> {
                            val viewModel: ChatMaterialsViewModel =
                                koinViewModel<ChatMaterialsViewModelImpl>(named(MaterialType.VIDEO))
                            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                            val baseError by viewModel.baseError.collectAsStateWithLifecycle()
                            val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()

                            VideoMaterialsScreen(
                                modifier = Modifier,
                                screenState = screenState,
                                baseError = baseError,
                                padding = padding,
                                onRefresh = viewModel::onRefresh,
                                onSessionExpiredLogOutButtonClicked = { },
                                setCanScrollBackward = { scrolledPages[index] = it },
                                canPaginate = canPaginate,
                                onPaginationConditionsMet = viewModel::onPaginationConditionsMet
                            )
                        }

                        R.string.chat_attachment_music -> {
                            val viewModel: ChatMaterialsViewModel =
                                koinViewModel<ChatMaterialsViewModelImpl>(named(MaterialType.AUDIO))
                            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                            val baseError by viewModel.baseError.collectAsStateWithLifecycle()
                            val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()

                            AudioMaterialsScreen(
                                modifier = Modifier,
                                screenState = screenState,
                                baseError = baseError,
                                padding = padding,
                                onRefresh = viewModel::onRefresh,
                                onSessionExpiredLogOutButtonClicked = { },
                                setCanScrollBackward = { scrolledPages[index] = it },
                                canPaginate = canPaginate,
                                onPaginationConditionsMet = viewModel::onPaginationConditionsMet
                            )
                        }

                        R.string.chat_attachment_files -> {
                            val viewModel: ChatMaterialsViewModel =
                                koinViewModel<ChatMaterialsViewModelImpl>(named(MaterialType.FILE))
                            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                            val baseError by viewModel.baseError.collectAsStateWithLifecycle()
                            val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()

                            FileMaterialsScreen(
                                modifier = Modifier,
                                screenState = screenState,
                                baseError = baseError,
                                padding = padding,
                                onRefresh = viewModel::onRefresh,
                                onSessionExpiredLogOutButtonClicked = { },
                                setCanScrollBackward = { scrolledPages[index] = it },
                                canPaginate = canPaginate,
                                onPaginationConditionsMet = viewModel::onPaginationConditionsMet,
                                onFileClicked = onFileClicked
                            )
                        }

                        R.string.chat_attachment_links -> {
                            val viewModel: ChatMaterialsViewModel =
                                koinViewModel<ChatMaterialsViewModelImpl>(named(MaterialType.LINK))
                            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                            val baseError by viewModel.baseError.collectAsStateWithLifecycle()
                            val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()

                            LinkMaterialsScreen(
                                modifier = Modifier,
                                screenState = screenState,
                                baseError = baseError,
                                padding = padding,
                                onRefresh = viewModel::onRefresh,
                                onSessionExpiredLogOutButtonClicked = { },
                                setCanScrollBackward = { scrolledPages[index] = it },
                                canPaginate = canPaginate,
                                onPaginationConditionsMet = viewModel::onPaginationConditionsMet
                            )
                        }

                        R.string.contact_friends -> {
                            val viewModel: ContactFriendsViewModel = koinViewModel()
                            val friendsState by viewModel.screenState.collectAsStateWithLifecycle()

                            ContactFriendsScreen(
                                state = friendsState,
                                padding = padding,
                                onQueryChanged = viewModel::onQueryChanged,
                                onSearchFocused = headerState::collapse,
                                onRefresh = viewModel::onRefresh,
                                setCanScrollBackward = { scrolledPages[index] = it },
                                onPhotoClicked = { url -> onPhotoClicked(listOf(url), 0) },
                                onFriendClicked = onFriendClicked,
                                onMessageClicked = onFriendMessageClicked
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}
