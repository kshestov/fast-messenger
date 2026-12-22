package dev.meloda.fast.presentation

import dev.meloda.fast.ui.components.WithoutFontScale
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import coil.compose.SubcomposeAsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.meloda.fast.convos.model.ConvoNavigationIntent
import dev.meloda.fast.convos.navigation.convosGraph
import dev.meloda.fast.friends.navigation.Friends
import dev.meloda.fast.friends.navigation.friendsScreen
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.BottomNavigationItem
import dev.meloda.fast.navigation.MainGraph
import dev.meloda.fast.profile.navigation.profileScreen
import dev.meloda.fast.model.api.domain.photo
import dev.meloda.fast.ui.theme.LocalBottomPadding
import dev.meloda.fast.ui.theme.LocalHazeState
import dev.meloda.fast.ui.theme.LocalNavController
import dev.meloda.fast.ui.theme.LocalReselectedTab
import dev.meloda.fast.ui.theme.LocalThemeConfig
import dev.meloda.fast.ui.theme.LocalUser
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.common.share.ShareInbox
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.meloda.fast.ui.R

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun MainScreen(
    navigationItems: ImmutableList<BottomNavigationItem>,
    onError: (BaseError) -> Unit = {},
    onSettingsButtonClicked: () -> Unit = {},
    onNavigateToMessagesHistory: (convoId: Long) -> Unit = {},
    onPhotoClicked: (url: String) -> Unit = {},
    onMessageClicked: (userid: Long) -> Unit = {},
    onNavigateToCreateChat: () -> Unit = {}
) {
    val activity = LocalActivity.current as? AppCompatActivity ?: return
    val theme = LocalThemeConfig.current
    val hazeState = remember { HazeState(true) }
    val navController = rememberNavController()

    var selectedItemIndex by rememberSaveable {
        mutableIntStateOf(1)
    }

    BackHandler(enabled = selectedItemIndex != 1) {
        val currentRoute = navigationItems[selectedItemIndex].route

        selectedItemIndex = 1
        navController.navigate(navigationItems[selectedItemIndex].route) {
            popUpTo(route = currentRoute) {
                inclusive = true
            }
        }
    }

    val profileImageUrl = LocalUser.current?.photo(100)

    // 12 dp labels, like Telegram, independent of the system font scale.
    val density = LocalDensity.current
    val navLabelStyle = with(density) {
        MaterialTheme.typography.labelMedium.merge(
            TextStyle(fontSize = 12.dp.toSp(), lineHeight = 14.dp.toSp())
        )
    }

    val sharedContent by ShareInbox.content.collectAsStateWithLifecycle()

    var tabReselected by remember {
        mutableStateOf(navigationItems.associate { it.route to false })
    }

    // Main tabs ignore the system font scale, like Telegram: sizes stay in dp.
    WithoutFontScale {
        Scaffold(
            bottomBar = {
                // Floating pill navigation, like Telegram's.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    sharedContent?.let { content ->
                        SharePickChatBanner(
                            filesCount = content.files.size,
                            onCancel = ShareInbox::clear
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(56.dp)
                            .clip(CircleShape)
                            .then(
                                if (theme.enableBlur) {
                                    Modifier.hazeEffect(
                                        state = hazeState,
                                        style = HazeMaterials.regular(NavigationBarDefaults.containerColor)
                                    )
                                } else {
                                    Modifier.background(
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
                                    )
                                }
                            )
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        navigationItems.forEachIndexed { index, item ->
                            val isSelected = selectedItemIndex == index
                            val itemBackground by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else Color.Transparent,
                                label = "navItemBackground"
                            )
                            val itemContentColor =
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant

                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(min = 76.dp)
                                    .clip(CircleShape)
                                    .background(itemBackground)
                                    .clickable {
                                        if (selectedItemIndex != index) {
                                            val currentRoute = navigationItems[selectedItemIndex].route

                                            selectedItemIndex = index
                                            navController.navigate(item.route) {
                                                popUpTo(route = currentRoute) {
                                                    inclusive = true
                                                }
                                            }
                                        } else {
                                            tabReselected = tabReselected.toMutableMap().also {
                                                it[navigationItems[index].route] = true
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CompositionLocalProvider(LocalContentColor provides itemContentColor) {
                                    if (index == navigationItems.size - 1) {
                                        var isLoading by remember {
                                            mutableStateOf(true)
                                        }
                                        Box(modifier = Modifier.size(24.dp)) {
                                            if (isLoading) {
                                                Icon(
                                                    painter = painterResource(
                                                        id = if (isSelected) item.selectedIconResId
                                                        else item.unselectedIconResId
                                                    ),
                                                    contentDescription = null
                                                )
                                            }
                                            SubcomposeAsyncImage(
                                                model = profileImageUrl,
                                                contentDescription = "Profile Image",
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .alpha(if (isLoading) 0f else 1f),
                                                onSuccess = { isLoading = false }
                                            )
                                        }
                                    } else {
                                        Icon(
                                            painter = painterResource(
                                                id = if (isSelected) item.selectedIconResId
                                                else item.unselectedIconResId
                                            ),
                                            contentDescription = null
                                        )
                                    }

                                    Text(
                                        text = stringResource(item.titleResId),
                                        maxLines = 1,
                                        style = navLabelStyle,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                CompositionLocalProvider(
                    LocalHazeState provides hazeState,
                    LocalBottomPadding provides padding.calculateBottomPadding(),
                    LocalReselectedTab provides tabReselected,
                    LocalNavController provides navController
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = MainGraph,
                        enterTransition = { fadeIn(animationSpec = tween(200)) },
                        exitTransition = { fadeOut(animationSpec = tween(200)) }
                    ) {
                        navigation<MainGraph>(
                            startDestination = navigationItems[selectedItemIndex].route,
                            enterTransition = { fadeIn(animationSpec = tween(200)) },
                            exitTransition = { fadeOut(animationSpec = tween(200)) }
                        ) {
                            friendsScreen(
                                activity = activity,
                                onError = onError,
                                onPhotoClicked = onPhotoClicked,
                                onMessageClicked = onMessageClicked,
                                onScrolledToTop = {
                                    tabReselected = tabReselected.toMutableMap().also {
                                        it[Friends] = false
                                    }
                                },
                            )
                            convosGraph(
                                handleNavigationIntent = { intent ->
                                    when (intent) {
                                        ConvoNavigationIntent.Back -> {}
                                        ConvoNavigationIntent.Archive -> {}
                                        ConvoNavigationIntent.CreateChat -> onNavigateToCreateChat()
                                        is ConvoNavigationIntent.MessagesHistory -> {
                                            onNavigateToMessagesHistory(intent.convoId)
                                        }
                                    }
                                },
                                activity = activity,
                            )
                            profileScreen(
                                activity = activity,
                                onSettingsButtonClicked = onSettingsButtonClicked,
                                onPhotoClicked = onPhotoClicked
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Shown above the navigation while shared files wait for the user to pick a chat. */
@Composable
private fun SharePickChatBanner(
    filesCount: Int,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.share_pick_chat_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (filesCount > 0) {
                Text(
                    text = stringResource(R.string.share_pick_chat_files, filesCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
        IconButton(onClick = onCancel) {
            Icon(
                painter = painterResource(R.drawable.ic_close_round_24),
                contentDescription = "Cancel sharing",
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
