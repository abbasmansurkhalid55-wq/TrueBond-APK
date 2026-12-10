package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Friendship
import com.example.data.ImageCodec
import com.example.data.Shot
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.TrueBondViewModel
import com.example.ui.components.AudienceSelectorRow
import com.example.ui.components.CreateStorySheet
import com.example.ui.components.PostCard
import com.example.ui.components.StoriesStrip
import com.example.ui.components.StoryViewerDialog
import com.example.ui.components.TrueBondTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TrueBondRed
import com.example.ui.theme.TrueBondRedBorder

private val POST_TAGS = listOf("Moment", "Community", "Story", "Inspiration")

@Composable
fun HomeFeedScreen(
    viewModel: TrueBondViewModel,
    onOpenProfileTab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShotsTab: () -> Unit,
    onOpenFriendsTab: () -> Unit,
    onOpenChatRoom: (String) -> Unit = {},
    onOpenTrueAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val feedState by viewModel.feedPostsState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val translatedPosts by viewModel.translatedPosts.collectAsStateWithLifecycle()
    val translatingPostIds by viewModel.translatingPostIds.collectAsStateWithLifecycle()
    val pendingImage by viewModel.pendingImageBase64.collectAsStateWithLifecycle()
    val isEncodingImage by viewModel.isEncodingImage.collectAsStateWithLifecycle()
    val isSubmittingPost by viewModel.isSubmittingPost.collectAsStateWithLifecycle()
    val searchQuery by viewModel.homeSearchQuery.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val viewedStoryIds by viewModel.viewedStoryIds.collectAsStateWithLifecycle()
    val likedStoryIds by viewModel.likedStoryIds.collectAsStateWithLifecycle()
    val pendingStoryImage by viewModel.pendingStoryImageBase64.collectAsStateWithLifecycle()
    val isEncodingStoryImage by viewModel.isEncodingStoryImage.collectAsStateWithLifecycle()
    val isSubmittingStory by viewModel.isSubmittingStory.collectAsStateWithLifecycle()
    val discoverableUsers by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val friendshipsState by viewModel.friendshipsState.collectAsStateWithLifecycle()
    val shotsState by viewModel.shotsState.collectAsStateWithLifecycle()

    var postText by rememberSaveable { mutableStateOf("") }
    var selectedTag by rememberSaveable { mutableStateOf("Moment") }
    var selectedAudience by rememberSaveable { mutableStateOf(appSettings.defaultPostAudience) }
    var showCreateStorySheet by rememberSaveable { mutableStateOf(false) }
    var activeStoryIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(appSettings.defaultPostAudience) {
        selectedAudience = appSettings.defaultPostAudience
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromPicker(context, uri)
        }
    }

    val stories = (storiesState as? UiState.Success)?.data.orEmpty()
    val allShots = (shotsState as? UiState.Success)?.data.orEmpty()
    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val friendshipsByPeerId = remember(friendships, viewModel.currentUserId) {
        friendships.associateBy { friendship ->
            if (friendship.requesterId == viewModel.currentUserId) friendship.receiverId else friendship.requesterId
        }
    }
    val normalizedQuery = searchQuery.trim().lowercase()
    val isSearching = normalizedQuery.isNotEmpty()

    val matchingMembers = remember(discoverableUsers, normalizedQuery) {
        if (!isSearching) emptyList()
        else discoverableUsers.filter {
            it.userId != viewModel.currentUserId && (
                it.displayName.lowercase().contains(normalizedQuery) ||
                    it.handle.lowercase().contains(normalizedQuery) ||
                    it.bio.lowercase().contains(normalizedQuery)
                )
        }
    }
    val matchingShots = remember(allShots, normalizedQuery) {
        if (!isSearching) emptyList()
        else allShots.filter {
            it.caption.lowercase().contains(normalizedQuery) ||
                it.authorName.lowercase().contains(normalizedQuery) ||
                it.authorHandle.lowercase().contains(normalizedQuery) ||
                it.soundLabel.lowercase().contains(normalizedQuery)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TrueBondTopBar(
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenTrueAi,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_true_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = strings.navTrueAi,
                            tint = PureWhite
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = strings.navSettings,
                            tint = PureWhite
                        )
                    }
                    UserAvatar(
                        displayName = profile?.displayName ?: "Me",
                        photoUrl = profile?.photoUrl,
                        size = 38.dp,
                        borderColor = PureWhite,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onOpenProfileTab() }
                            .testTag("header_avatar_button")
                    )
                }
            }
        )

        // Global Searching Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateHomeSearchQuery(it) },
                placeholder = {
                    Text(
                        text = strings.searchPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (isSearching) {
                        IconButton(
                            onClick = { viewModel.updateHomeSearchQuery("") },
                            modifier = Modifier.testTag("clear_home_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .testTag("home_search_bar")
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!isSearching) {
                    if (appSettings.showStoriesStrip) {
                        item(key = "stories_section") {
                            StoriesStrip(
                                currentUserProfile = profile,
                                stories = stories,
                                viewedStoryIds = viewedStoryIds,
                                onAddStoryClick = { showCreateStorySheet = true },
                                onStoryClick = { index -> activeStoryIndex = index }
                            )
                        }
                    }

                    item(key = "create_post_box") {
                        CreatePostCard(
                            profile = profile,
                            postText = postText,
                            onPostTextChange = { postText = it },
                            selectedTag = selectedTag,
                            onTagSelect = { selectedTag = it },
                            selectedAudience = selectedAudience,
                            onAudienceSelect = { selectedAudience = it },
                            pendingImageBase64 = pendingImage,
                            isEncodingImage = isEncodingImage,
                            isSubmitting = isSubmittingPost,
                            onPickPhotoClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearPhotoClick = { viewModel.clearPendingImage() },
                            onSubmitPost = {
                                viewModel.createPost(
                                    content = postText,
                                    tag = selectedTag,
                                    visibility = selectedAudience,
                                    onSuccess = { postText = "" }
                                )
                            }
                        )
                    }
                } else {
                    if (matchingMembers.isNotEmpty()) {
                        item(key = "search_people_header") {
                            Text(
                                text = "People (${matchingMembers.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        item(key = "search_people_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(matchingMembers, key = { it.userId }) { member ->
                                    val existing = friendshipsByPeerId[member.userId]
                                    SearchMemberCard(
                                        member = member,
                                        friendship = existing,
                                        currentUserId = viewModel.currentUserId,
                                        onAddFriendClick = { viewModel.sendFriendRequest(member) },
                                        onConfirmClick = {
                                            existing?.let {
                                                viewModel.confirmFriendRequest(it.id, member.displayName)
                                            }
                                        },
                                        onCancelRequestClick = {
                                            existing?.let {
                                                viewModel.removeFriendship(it.id, "Friend request cancelled")
                                            }
                                        },
                                        onMessageClick = {
                                            viewModel.startDirectChatWith(member) { chatId ->
                                                onOpenChatRoom(chatId)
                                            }
                                        },
                                        onOpenFriendsClick = onOpenFriendsTab
                                    )
                                }
                            }
                        }
                    }

                    if (matchingShots.isNotEmpty()) {
                        item(key = "search_shots_header") {
                            Text(
                                text = "Shots (${matchingShots.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        item(key = "search_shots_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(matchingShots, key = { it.id }) { shot ->
                                    SearchShotCard(
                                        shot = shot,
                                        onClick = onOpenShotsTab
                                    )
                                }
                            }
                        }
                    }
                }

                when (val state = feedState) {
                    is UiState.Loading -> {
                        item(key = "feed_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = TrueBondRed)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "feed_error") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val allPosts = state.data
                        val posts = if (!isSearching) {
                            allPosts
                        } else {
                            allPosts.filter {
                                it.content.lowercase().contains(normalizedQuery) ||
                                    it.authorName.lowercase().contains(normalizedQuery) ||
                                    it.authorHandle.lowercase().contains(normalizedQuery) ||
                                    it.tag.lowercase().contains(normalizedQuery) ||
                                    it.sharedContent.lowercase().contains(normalizedQuery)
                            }
                        }

                        if (isSearching && posts.isEmpty() && matchingMembers.isEmpty() && matchingShots.isEmpty()) {
                            item(key = "search_empty") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.search_no_results),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp)
                                    )
                                }
                            }
                        } else if (!isSearching && posts.isEmpty()) {
                            item(key = "feed_empty") {
                                EmptyFeedShowcaseCard()
                            }
                        } else {
                            if (isSearching && posts.isNotEmpty()) {
                                item(key = "search_posts_header") {
                                    Text(
                                        text = "Posts (${posts.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            items(posts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    isLiked = post.id in likedIds,
                                    isOwnPost = post.authorId == viewModel.currentUserId,
                                    onLikeClick = { viewModel.toggleLike(post.id) },
                                    onCommentClick = { viewModel.openComments(post) },
                                    onShareClick = { viewModel.openShareSheet(post) },
                                    onDeleteClick = { viewModel.deletePost(post.id) },
                                    compact = appSettings.compactPostCards,
                                    showTranslateButton = appSettings.showTranslateOnPosts,
                                    translatedContent = translatedPosts[post.id],
                                    isTranslating = post.id in translatingPostIds,
                                    onTranslateClick = { viewModel.togglePostTranslation(post) }
                                )
                            }
                        }
                    }
                }

                item(key = "feed_bottom_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (showCreateStorySheet) {
        CreateStorySheet(
            pendingImageBase64 = pendingStoryImage,
            isEncoding = isEncodingStoryImage,
            isSubmitting = isSubmittingStory,
            onPickPhoto = { uri -> viewModel.attachStoryImageFromPicker(context, uri) },
            onClearPhoto = { viewModel.clearPendingStoryImage() },
            onPublish = { caption, bgHex ->
                viewModel.createStory(caption, bgHex) {
                    showCreateStorySheet = false
                }
            },
            onDismiss = {
                viewModel.clearPendingStoryImage()
                showCreateStorySheet = false
            }
        )
    }

    activeStoryIndex?.let { index ->
        if (stories.isNotEmpty()) {
            StoryViewerDialog(
                stories = stories,
                initialIndex = index,
                currentUserId = viewModel.currentUserId,
                likedStoryIds = likedStoryIds,
                onStoryViewed = { storyId -> viewModel.markStoryViewed(storyId) },
                onLikeStory = { storyId -> viewModel.toggleStoryLike(storyId) },
                onDeleteStory = { storyId ->
                    viewModel.deleteStory(storyId) {
                        activeStoryIndex = null
                    }
                },
                onDismiss = { activeStoryIndex = null }
            )
        }
    }
}

@Composable
private fun SearchMemberCard(
    member: UserProfile,
    friendship: Friendship?,
    currentUserId: String,
    onAddFriendClick: () -> Unit,
    onConfirmClick: () -> Unit,
    onCancelRequestClick: () -> Unit,
    onMessageClick: () -> Unit,
    onOpenFriendsClick: () -> Unit
) {
    val isAccepted = friendship?.status == "accepted"
    val isIncomingPending = friendship?.status == "pending" && friendship.receiverId == currentUserId
    val isOutgoingPending = friendship?.status == "pending" && friendship.requesterId == currentUserId

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(180.dp)
            .clickable { onOpenFriendsClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(
                displayName = member.displayName,
                photoUrl = member.photoUrl,
                size = 48.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = member.handle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(8.dp))
            when {
                isAccepted -> {
                    Button(
                        onClick = onMessageClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_message),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                isIncomingPending -> {
                    Button(
                        onClick = onConfirmClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_confirm),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                isOutgoingPending -> {
                    OutlinedButton(
                        onClick = onCancelRequestClick,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_cancel_request),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                else -> {
                    Button(
                        onClick = onAddFriendClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_add_friend),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchShotCard(
    shot: Shot,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(210.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shot.caption,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = shot.authorHandle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CreatePostCard(
    profile: UserProfile?,
    postText: String,
    onPostTextChange: (String) -> Unit,
    selectedTag: String,
    onTagSelect: (String) -> Unit,
    selectedAudience: String,
    onAudienceSelect: (String) -> Unit,
    pendingImageBase64: String?,
    isEncodingImage: Boolean,
    isSubmitting: Boolean,
    onPickPhotoClick: () -> Unit,
    onClearPhotoClick: () -> Unit,
    onSubmitPost: () -> Unit
) {
    val strings = LocalAppStrings.current
    val previewBitmap = remember(pendingImageBase64) {
        pendingImageBase64?.let { ImageCodec.decodeBase64ToImageBitmap(it) }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("create_post_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                UserAvatar(
                    displayName = profile?.displayName ?: "Me",
                    photoUrl = profile?.photoUrl,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                OutlinedTextField(
                    value = postText,
                    onValueChange = { if (it.length <= 1000) onPostTextChange(it) },
                    placeholder = {
                        Text(
                            text = strings.createPostPlaceholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_post_input")
                )
            }

            if (isEncodingImage) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = TrueBondRed,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Preparing photo…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (previewBitmap != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = stringResource(R.string.cd_post_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    IconButton(
                        onClick = onClearPhotoClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove photo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Audience Picker: Public / Friends / Friends of Friends
            Text(
                text = stringResource(R.string.audience_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            AudienceSelectorRow(
                selectedVisibility = selectedAudience,
                onSelectVisibility = onAudienceSelect
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(POST_TAGS) { tag ->
                    val isSelected = selectedTag == tag
                    FilterChip(
                        selected = isSelected,
                        onClick = { onTagSelect(tag) },
                        label = {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = TrueBondRedBorder
                        )
                    )
                }
            }

            if (isSubmitting) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.checkingSafety,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPickPhotoClick() }
                        .testTag("add_photo_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_add_photo),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = onSubmitPost,
                    enabled = postText.isNotBlank() && !isSubmitting && !isEncodingImage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrueBondRed,
                        contentColor = PureWhite,
                        disabledContainerColor = TrueBondRed.copy(alpha = 0.45f),
                        disabledContentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("post_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = PureWhite,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = strings.actionPost,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFeedShowcaseCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_moment_cafe),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Image(
                    painter = painterResource(id = R.drawable.img_moment_skyline),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.no_posts_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.no_posts_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
