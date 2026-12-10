package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ImageCodec
import com.example.data.Story
import com.example.data.UserProfile
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceGray
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrueBondRed
import com.example.ui.theme.TrueBondRedBorder
import com.example.ui.theme.TrueBondRedDark
import com.example.ui.theme.TrueBondRedDeep
import com.example.ui.theme.TrueBondRedLight
import com.example.ui.theme.TrueBondRedSoft
import com.example.ui.theme.TrueBondRedTint
import kotlinx.coroutines.delay

private val STORY_BACKGROUNDS = listOf(
    "#D32F2F",
    "#B71C1C",
    "#880E4F",
    "#262022"
)

@Composable
fun StoriesStrip(
    currentUserProfile: UserProfile?,
    stories: List<Story>,
    viewedStoryIds: Set<String>,
    onAddStoryClick: () -> Unit,
    onStoryClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stories_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = com.example.i18n.LocalAppStrings.current.storiesTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (stories.isEmpty()) "Share a 24h moment" else "${stories.size} active",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            item(key = "add_your_story") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddStoryClick() }
                        .padding(vertical = 4.dp)
                        .testTag("add_story_button")
                ) {
                    Box(modifier = Modifier.size(66.dp)) {
                        UserAvatar(
                            displayName = currentUserProfile?.displayName ?: "Me",
                            photoUrl = currentUserProfile?.photoUrl,
                            size = 64.dp,
                            borderColor = TrueBondRedBorder
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(TrueBondRed)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = com.example.i18n.LocalAppStrings.current.storiesAdd,
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = com.example.i18n.LocalAppStrings.current.storiesAdd,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            itemsIndexed(stories, key = { _, item -> item.id }) { index, story ->
                val isViewed = story.id in viewedStoryIds
                val viewedBorder = MaterialTheme.colorScheme.outlineVariant
                val ringBrush = if (isViewed) {
                    Brush.linearGradient(listOf(viewedBorder, viewedBorder))
                } else {
                    Brush.linearGradient(listOf(TrueBondRedDark, TrueBondRed, TrueBondRedLight))
                }
                val firstName = story.authorName.substringBefore(" ").ifBlank { "Member" }
                val storyThumb = remember(story.imageBase64) {
                    ImageCodec.decodeBase64ToImageBitmap(story.imageBase64)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onStoryClick(index) }
                        .padding(vertical = 4.dp)
                        .testTag("story_bubble_${story.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .border(2.5.dp, ringBrush, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(parseStoryColor(story.backgroundColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (storyThumb != null) {
                            Image(
                                bitmap = storyThumb,
                                contentDescription = story.authorName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            UserAvatar(
                                displayName = story.authorName,
                                photoUrl = story.authorPhotoUrl,
                                size = 56.dp,
                                borderColor = Color.Transparent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = firstName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isViewed) FontWeight.Normal else FontWeight.SemiBold
                        ),
                        color = if (isViewed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateStorySheet(
    pendingImageBase64: String?,
    isEncoding: Boolean,
    isSubmitting: Boolean,
    onPickPhoto: (android.net.Uri) -> Unit,
    onClearPhoto: () -> Unit,
    onPublish: (caption: String, bgHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var caption by rememberSaveable { mutableStateOf("") }
    var selectedBgHex by rememberSaveable { mutableStateOf(STORY_BACKGROUNDS.first()) }
    val previewBitmap = remember(pendingImageBase64) {
        pendingImageBase64?.let { ImageCodec.decodeBase64ToImageBitmap(it) }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.stories_create_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Live preview card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                parseStoryColor(selectedBgHex),
                                parseStoryColor(selectedBgHex).copy(alpha = 0.82f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.22f))
                    )
                }

                if (isEncoding) {
                    CircularProgressIndicator(color = PureWhite)
                } else if (caption.isNotBlank()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                } else if (previewBitmap == null) {
                    Text(
                        text = "Your Story preview",
                        style = MaterialTheme.typography.bodyLarge,
                        color = PureWhite.copy(alpha = 0.8f)
                    )
                }

                if (previewBitmap != null) {
                    IconButton(
                        onClick = onClearPhoto,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .background(PureWhite.copy(alpha = 0.9f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove story photo",
                            tint = TrueBondRed
                        )
                    }
                }
            }

            // Backdrop color swatches (shown when no photo or always available)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Backdrop",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                STORY_BACKGROUNDS.forEach { hex ->
                    val isSelected = selectedBgHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(parseStoryColor(hex))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { selectedBgHex = hex }
                    )
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 280) caption = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.stories_caption_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TrueBondRed,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    cursorColor = TrueBondRed
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story_caption_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("story_pick_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_photo))
                }

                Button(
                    onClick = { onPublish(caption, selectedBgHex) },
                    enabled = (caption.isNotBlank() || pendingImageBase64 != null) && !isEncoding && !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrueBondRed,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("publish_story_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = com.example.i18n.LocalAppStrings.current.checkingSafety,
                            style = MaterialTheme.typography.labelMedium
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.stories_publish),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(
    stories: List<Story>,
    initialIndex: Int,
    currentUserId: String,
    likedStoryIds: Set<String>,
    onStoryViewed: (String) -> Unit,
    onLikeStory: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }

    var currentIndex by remember {
        mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex))
    }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val story = stories[safeIndex]
    val isLiked = story.id in likedStoryIds
    val storyBitmap = remember(story.imageBase64) {
        ImageCodec.decodeBase64ToImageBitmap(story.imageBase64)
    }

    LaunchedEffect(story.id) {
        onStoryViewed(story.id)
        delay(5000L)
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(parseStoryColor(story.backgroundColorHex))
                .pointerInput(safeIndex, stories.size) {
                    detectTapGestures { offset ->
                        if (offset.x < size.width * 0.3f) {
                            if (safeIndex > 0) currentIndex = safeIndex - 1
                        } else {
                            if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1 else onDismiss()
                        }
                    }
                }
        ) {
            if (storyBitmap != null) {
                Image(
                    bitmap = storyBitmap,
                    contentDescription = story.caption.ifBlank { story.authorName },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = story.caption,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Top progress segments + author bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val targetProgress = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> 1f
                            else -> 0f
                        }
                        val animatedProgress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = if (idx == safeIndex) {
                                tween(durationMillis = 5000, easing = LinearEasing)
                            } else {
                                tween(durationMillis = 0)
                            },
                            label = "storyProgress_$idx"
                        )
                        LinearProgressIndicator(
                            progress = { if (idx < safeIndex) 1f else if (idx == safeIndex) animatedProgress else 0f },
                            color = PureWhite,
                            trackColor = PureWhite.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = story.authorName,
                        photoUrl = story.authorPhotoUrl,
                        size = 40.dp,
                        borderColor = PureWhite
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.authorName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Text(
                            text = "${story.authorHandle} · ${formatRelativeTime(story.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                    if (story.authorId == currentUserId) {
                        IconButton(
                            onClick = { onDeleteStory(story.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete story",
                                tint = PureWhite
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_story_viewer")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close story",
                            tint = PureWhite
                        )
                    }
                }
            }

            // Bottom caption + like button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (storyBitmap != null && story.caption.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = story.caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Button(
                    onClick = { onLikeStory(story.id) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLiked) TrueBondRedDark else TrueBondRed,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("like_story_button")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (story.likesCount > 0L) "${story.likesCount}" else stringResource(R.string.action_like)
                    )
                }
            }
        }
    }
}

private fun parseStoryColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        TrueBondRed
    }
}
