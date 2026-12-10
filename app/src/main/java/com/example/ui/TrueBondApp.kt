package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesome
import com.example.R
import com.example.auth.GoogleAuthHelper
import com.example.data.AppSettings
import com.example.data.SettingsStore
import com.example.data.TrueBondRepository
import com.example.data.UiState
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.i18n.WorldLanguageManager
import com.example.network.ConnectivityObserver
import com.example.ui.components.CommentsSheet
import com.example.ui.components.SharePostSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallOverlayHost
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.NoInternetScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShotsScreen
import com.example.ui.screens.TrueAiScreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TrueBondRed
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_SHOTS = "shots"
const val ROUTE_TRUE_AI = "true_ai"
const val ROUTE_FRIENDS = "friends"
const val ROUTE_CHAT = "chat"
const val ROUTE_PROFILE = "profile"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_CHAT_THREAD = "chat_thread/{chatId}"

private data class BottomTab(
    val route: String,
    val labelSelector: (AppStrings) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val BOTTOM_TABS = listOf(
    BottomTab(
        route = ROUTE_HOME,
        labelSelector = { it.navHome },
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    BottomTab(
        route = ROUTE_SHOTS,
        labelSelector = { it.navShots },
        selectedIcon = Icons.Filled.PlayCircle,
        unselectedIcon = Icons.Outlined.PlayCircleOutline,
        testTag = "nav_shots"
    ),
    BottomTab(
        route = ROUTE_TRUE_AI,
        labelSelector = { it.navTrueAi },
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_true_ai"
    ),
    BottomTab(
        route = ROUTE_FRIENDS,
        labelSelector = { it.navFriends },
        selectedIcon = Icons.Filled.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_friends"
    ),
    BottomTab(
        route = ROUTE_CHAT,
        labelSelector = { it.navChat },
        selectedIcon = Icons.Filled.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_chat"
    ),
    BottomTab(
        route = ROUTE_PROFILE,
        labelSelector = { it.navProfile },
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile"
    )
)

@Composable
fun TrueBondApp() {
    val context = LocalContext.current
    val connectivityObserver = remember(context) { ConnectivityObserver(context) }
    val networkStatus by connectivityObserver.statusFlow.collectAsStateWithLifecycle(
        initialValue = connectivityObserver.currentStatus()
    )
    var retryTick by remember { mutableIntStateOf(0) }
    val checkedStatus = remember(networkStatus, retryTick) {
        if (networkStatus.isOnline) networkStatus else connectivityObserver.currentStatus()
    }

    val settingsStore = remember(context) { SettingsStore(context.applicationContext) }
    val storedSettings by settingsStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = AppSettings()
    )
    val baseStrings = remember(storedSettings.languageCode) {
        WorldLanguageManager.presetStringsFor(storedSettings.languageCode) ?: AppStrings()
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides baseStrings,
        LocalLayoutDirection provides WorldLanguageManager.layoutDirectionFor(storedSettings.languageCode)
    ) {
        if (!checkedStatus.isOnline) {
            NoInternetScreen(
                onRetryClick = { retryTick += 1 }
            )
        } else {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            } else {
                key(user.uid) {
                    TrueBondAuthenticatedShell(currentUserId = user.uid)
                }
            }
        }
    }
}

@Composable
private fun TrueBondAuthenticatedShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TrueBondViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TrueBondViewModel(
                    repository = TrueBondRepository(db),
                    currentUserId = currentUserId,
                    settingsStore = SettingsStore(app.applicationContext),
                    appContext = app.applicationContext
                )
            }
        }
    )

    val appStrings by viewModel.appStrings.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val discoverableUsers by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomNav = currentRoute in setOf(
        ROUTE_HOME,
        ROUTE_SHOTS,
        ROUTE_TRUE_AI,
        ROUTE_FRIENDS,
        ROUTE_CHAT,
        ROUTE_PROFILE
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val friendshipsState by viewModel.friendshipsState.collectAsStateWithLifecycle()
    val selectedPostForComments by viewModel.selectedPostForComments.collectAsStateWithLifecycle()
    val commentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val isSubmittingComment by viewModel.isSubmittingComment.collectAsStateWithLifecycle()
    val commentError by viewModel.commentError.collectAsStateWithLifecycle()
    val selectedPostForShare by viewModel.selectedPostForShare.collectAsStateWithLifecycle()
    val chatRoomsState by viewModel.chatRoomsState.collectAsStateWithLifecycle()

    val pendingRequestsCount = (friendshipsState as? UiState.Success)?.data.orEmpty().count {
        it.status == "pending" && it.receiverId == currentUserId
    }

    LaunchedEffect(actionError, actionMessage) {
        val msg = actionError ?: actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalLayoutDirection provides WorldLanguageManager.layoutDirectionFor(appSettings.languageCode)
    ) {
        val strings = LocalAppStrings.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showBottomNav && !useNavigationRail) {
                        androidx.compose.foundation.layout.Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                BOTTOM_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    val label = tab.labelSelector(strings)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            TabIconWithBadge(
                                                icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label,
                                                badgeCount = if (tab.route == ROUTE_FRIENDS) pendingRequestsCount else 0
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showBottomNav && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            BOTTOM_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val label = tab.labelSelector(strings)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        TabIconWithBadge(
                                            icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label,
                                            badgeCount = if (tab.route == ROUTE_FRIENDS) pendingRequestsCount else 0
                                        )
                                    },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME
                        ) {
                            composable(ROUTE_HOME) {
                                HomeFeedScreen(
                                    viewModel = viewModel,
                                    onOpenProfileTab = { navigateToTab(ROUTE_PROFILE) },
                                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                                    onOpenShotsTab = { navigateToTab(ROUTE_SHOTS) },
                                    onOpenFriendsTab = { navigateToTab(ROUTE_FRIENDS) },
                                    onOpenChatRoom = { chatId ->
                                        navController.navigate("chat_thread/$chatId")
                                    },
                                    onOpenTrueAi = { navigateToTab(ROUTE_TRUE_AI) }
                                )
                            }
                            composable(ROUTE_SHOTS) {
                                ShotsScreen(viewModel = viewModel)
                            }
                            composable(ROUTE_TRUE_AI) {
                                TrueAiScreen(
                                    viewModel = viewModel,
                                    onNavigateToFeed = { navigateToTab(ROUTE_HOME) }
                                )
                            }
                            composable(ROUTE_FRIENDS) {
                                FriendsScreen(
                                    viewModel = viewModel,
                                    onOpenChatRoom = { chatId ->
                                        navController.navigate("chat_thread/$chatId")
                                    }
                                )
                            }
                            composable(ROUTE_CHAT) {
                                ChatListScreen(
                                    viewModel = viewModel,
                                    onOpenChatRoom = { chatId ->
                                        navController.navigate("chat_thread/$chatId")
                                    }
                                )
                            }
                            composable(
                                route = ROUTE_CHAT_THREAD,
                                arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
                                ChatThreadScreen(
                                    viewModel = viewModel,
                                    chatId = chatId,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    viewModel = viewModel,
                                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                                    onSignOutClick = {
                                        GoogleAuthHelper.signOut(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onSignOutClick = {
                                        GoogleAuthHelper.signOut(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedPostForComments?.let { post ->
            CommentsSheet(
                post = post,
                commentsState = commentsState,
                isSubmitting = isSubmittingComment,
                errorMessage = commentError,
                onClearError = { viewModel.clearCommentError() },
                onDismiss = { viewModel.closeComments() },
                onSubmitComment = { text, onDone ->
                    viewModel.submitComment(text, onSuccess = onDone)
                }
            )
        }

        selectedPostForShare?.let { post ->
            val rooms = (chatRoomsState as? UiState.Success)?.data.orEmpty()
            SharePostSheet(
                post = post,
                currentUserId = currentUserId,
                chatRooms = rooms,
                defaultAudience = appSettings.defaultPostAudience,
                onDismiss = { viewModel.closeShareSheet() },
                onShareToFeed = { note, visibility ->
                    viewModel.sharePostToFeed(note, visibility)
                },
                onShareToChat = { room -> viewModel.sharePostToChat(room) },
                onExternalShareDone = { postId -> viewModel.recordExternalShare(postId) }
            )
        }

        CallOverlayHost(
            viewModel = viewModel,
            members = discoverableUsers
        )
    }
}

@Composable
private fun TabIconWithBadge(
    icon: ImageVector,
    contentDescription: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = TrueBondRed,
                    contentColor = PureWhite
                ) {
                    Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription
        )
    }
}
