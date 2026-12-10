package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatDurationSeconds
import com.example.i18n.LocalAppStrings
import com.example.ui.TrueBondViewModel
import com.example.ui.components.TrueBondTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TrueBondRed
import com.example.ui.theme.TrueBondRedBorder

@Composable
fun ChatListScreen(
    viewModel: TrueBondViewModel,
    onOpenChatRoom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val chatRoomsState by viewModel.chatRoomsState.collectAsStateWithLifecycle()
    val members by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val isCreatingGroup by viewModel.isCreatingGroup.collectAsStateWithLifecycle()
    val otherMembers = remember(members, viewModel.currentUserId) {
        members.filter { it.userId != viewModel.currentUserId }
    }
    var showCreateGroupSheet by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TrueBondTopBar(
            title = stringResource(R.string.app_name),
            subtitle = "${stringResource(R.string.app_tagline)} · Messages",
            trailingContent = {
                Surface(
                    onClick = { showCreateGroupSheet = true },
                    shape = RoundedCornerShape(20.dp),
                    color = PureWhite.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("new_group_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = strings.chatNewGroup,
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.chatNewGroup,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                    }
                }
            }
        )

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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (otherMembers.isNotEmpty()) {
                    item(key = "members_strip") {
                        Column {
                            Text(
                                text = "Connect with Members",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(otherMembers, key = { it.userId }) { peer ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(72.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.startDirectChatWith(peer) { chatId ->
                                                    onOpenChatRoom(chatId)
                                                }
                                            }
                                            .padding(vertical = 4.dp)
                                            .testTag("start_chat_${peer.userId}")
                                    ) {
                                        UserAvatar(
                                            displayName = peer.displayName,
                                            photoUrl = peer.photoUrl,
                                            size = 54.dp,
                                            borderColor = TrueBondRed
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = peer.displayName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "conversations_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Conversations",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Voice · Video · Groups",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                when (val state = chatRoomsState) {
                    is UiState.Loading -> {
                        item(key = "chat_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = TrueBondRed)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "chat_error") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val rooms = state.data
                        if (rooms.isEmpty()) {
                            item(key = "chat_empty") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = stringResource(R.string.no_chats_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.no_chats_subtitle),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(rooms, key = { it.id }) { room ->
                                ChatRoomRow(
                                    room = room,
                                    currentUserId = viewModel.currentUserId,
                                    onClick = {
                                        viewModel.selectChatRoom(room.id)
                                        onOpenChatRoom(room.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupSheet) {
        CreateGroupChatSheet(
            members = otherMembers,
            isCreating = isCreatingGroup,
            onDismiss = { showCreateGroupSheet = false },
            onCreateGroup = { title, desc, selected ->
                viewModel.createGroupChat(
                    title = title,
                    description = desc,
                    selectedMembers = selected,
                    onCreated = { chatId ->
                        showCreateGroupSheet = false
                        onOpenChatRoom(chatId)
                    }
                )
            }
        )
    }
}

@Composable
private fun ChatRoomRow(
    room: ChatRoom,
    currentUserId: String,
    onClick: () -> Unit
) {
    val isCommunity = room.publicChannel
    val isGroup = room.chatType == "group" && !isCommunity
    val displayTitle = when {
        isCommunity -> stringResource(R.string.community_lounge_title)
        isGroup -> room.title.ifBlank { "TrueBond Group" }
        room.initiatorUid == currentUserId -> room.peerName.ifBlank { room.title }
        else -> room.initiatorName.ifBlank { room.title }
    }
    val displayPhoto = when {
        isCommunity || isGroup -> null
        room.initiatorUid == currentUserId -> room.peerPhotoUrl
        else -> room.initiatorPhotoUrl
    }
    val groupCount = room.memberCount.coerceAtLeast(room.participantUids.size.toLong())

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCommunity) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            if (isCommunity || isGroup) TrueBondRedBorder else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_room_${room.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isCommunity || isGroup) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isCommunity) TrueBondRed else MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = if (isCommunity) PureWhite else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                UserAvatar(
                    displayName = displayTitle,
                    photoUrl = displayPhoto,
                    size = 50.dp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isCommunity) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRelativeTime(room.updatedAt ?: room.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                val preview = buildString {
                    if (isGroup && room.lastMessageText.isBlank()) {
                        append("$groupCount members")
                        if (room.description.isNotBlank()) {
                            append(" · ")
                            append(room.description)
                        }
                    } else {
                        if (room.lastMessageSenderName.isNotBlank() && room.lastMessageText.isNotBlank()) {
                            append(room.lastMessageSenderName.substringBefore(" "))
                            append(": ")
                        }
                        append(
                            room.lastMessageText.ifBlank {
                                if (isCommunity) stringResource(R.string.community_lounge_subtitle)
                                else "Say hello on TrueBond"
                            }
                        )
                    }
                }

                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ChatThreadScreen(
    viewModel: TrueBondViewModel,
    chatId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    LaunchedEffect(chatId) {
        viewModel.selectChatRoom(chatId)
    }

    DisposableEffect(chatId) {
        onDispose {
            viewModel.stopVoicePlayback()
            viewModel.cancelVoiceRecording()
        }
    }

    val room by viewModel.activeChatRoom.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val members by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val isSendingMessage by viewModel.isSendingMessage.collectAsStateWithLifecycle()
    val messageSendError by viewModel.messageSendError.collectAsStateWithLifecycle()

    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordingElapsedMs by viewModel.voiceRecordingElapsedMs.collectAsStateWithLifecycle()
    val recordingAmplitude by viewModel.voiceRecordingAmplitude.collectAsStateWithLifecycle()
    val playingVoiceMessageId by viewModel.playingVoiceMessageId.collectAsStateWithLifecycle()
    val voicePlaybackProgress by viewModel.voicePlaybackProgress.collectAsStateWithLifecycle()
    val voicePlaybackPositionMs by viewModel.voicePlaybackPositionMs.collectAsStateWithLifecycle()

    var messageDraft by rememberSaveable(chatId) { mutableStateOf("") }
    var showGroupInfoSheet by rememberSaveable(chatId) { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        } else {
            viewModel.clearMessageError()
        }
    }

    val isGroup = room?.chatType == "group" && room?.publicChannel == false
    val roomTitle = when {
        room == null -> "TrueBond Chat"
        room!!.publicChannel -> stringResource(R.string.community_lounge_title)
        isGroup -> room!!.title.ifBlank { "TrueBond Group" }
        room!!.initiatorUid == viewModel.currentUserId -> room!!.peerName.ifBlank { room!!.title }
        else -> room!!.initiatorName.ifBlank { room!!.title }
    }

    val roomSubtitle = when {
        room?.publicChannel == true -> stringResource(R.string.community_lounge_subtitle)
        isGroup -> {
            val count = room!!.memberCount.coerceAtLeast(room!!.participantUids.size.toLong())
            "$count members · Group Chat"
        }
        else -> "${stringResource(R.string.app_tagline)} · Direct Message"
    }

    val messageList = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messageList.size) {
        if (messageList.isNotEmpty()) {
            listState.animateScrollToItem(messageList.lastIndex)
        }
    }

    val triggerSendText: () -> Unit = {
        if (messageDraft.isNotBlank() && room != null && !isSendingMessage) {
            viewModel.sendMessage(messageDraft) {
                messageDraft = ""
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TrueBondTopBar(
            title = roomTitle,
            subtitle = roomSubtitle,
            showBackButton = true,
            onBackClick = onBack,
            trailingContent = {
                room?.let { currentRoom ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                viewModel.startCallInRoom(currentRoom, "voice", roomTitle)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("start_voice_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = strings.callVoice,
                                tint = PureWhite
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.startCallInRoom(currentRoom, "video", roomTitle)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("start_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = strings.callVideo,
                                tint = PureWhite
                            )
                        }
                        if (isGroup) {
                            IconButton(
                                onClick = { showGroupInfoSheet = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("group_info_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = "Group Info",
                                    tint = PureWhite
                                )
                            }
                        }
                    }
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val state = messagesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TrueBondRed)
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    val messages = state.data
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No messages yet. Send a message, voice note, or start a call!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .widthIn(max = 620.dp)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                if (msg.messageType == "call_log") {
                                    CallLogPill(message = msg)
                                } else {
                                    MessageBubble(
                                        message = msg,
                                        isMine = msg.senderId == viewModel.currentUserId,
                                        isPlayingVoice = playingVoiceMessageId == msg.id,
                                        playbackProgress = if (playingVoiceMessageId == msg.id) voicePlaybackProgress else 0f,
                                        playbackPositionMs = if (playingVoiceMessageId == msg.id) voicePlaybackPositionMs else 0L,
                                        onToggleVoicePlay = { viewModel.togglePlayVoiceMessage(msg) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!messageSendError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = messageSendError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.clearMessageError() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (isRecordingVoice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.cancelVoiceRecording() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cancel_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(TrueBondRed)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatDurationSeconds(recordingElapsedMs),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(12.dp))
                LinearProgressIndicator(
                    progress = { recordingAmplitude.coerceIn(0.08f, 1f) },
                    color = TrueBondRed,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = { viewModel.stopAndSendVoiceMessage() },
                    enabled = !isSendingMessage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrueBondRed,
                        contentColor = PureWhite
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_voice_button")
                ) {
                    if (isSendingMessage) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.chatVoiceMessage
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (room != null && !isSendingMessage) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.startVoiceRecording()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = room != null && !isSendingMessage,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("record_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = strings.chatVoiceMessage,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = messageDraft,
                    onValueChange = {
                        if (it.length <= 1000) {
                            messageDraft = it
                            if (!messageSendError.isNullOrBlank()) viewModel.clearMessageError()
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.message_placeholder),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    maxLines = 4,
                    enabled = !isSendingMessage,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { triggerSendText() }),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = triggerSendText,
                    enabled = messageDraft.isNotBlank() && room != null && !isSendingMessage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrueBondRed,
                        contentColor = PureWhite,
                        disabledContainerColor = TrueBondRed.copy(alpha = 0.45f),
                        disabledContentColor = PureWhite
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_message_button")
                ) {
                    if (isSendingMessage) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.action_send)
                        )
                    }
                }
            }
        }
    }

    if (showGroupInfoSheet && room != null && isGroup) {
        GroupInfoSheet(
            room = room!!,
            currentUserId = viewModel.currentUserId,
            allMembers = members,
            onAddMembers = { newUids ->
                viewModel.addGroupMembers(room!!, newUids) {
                    showGroupInfoSheet = false
                }
            },
            onLeaveGroup = {
                viewModel.leaveGroupChat(room!!) {
                    showGroupInfoSheet = false
                    onBack()
                }
            },
            onDismiss = { showGroupInfoSheet = false }
        )
    }
}

@Composable
private fun CallLogPill(message: ChatMessage) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (message.text.contains("video", ignoreCase = true)) {
                        Icons.Filled.Videocam
                    } else {
                        Icons.Filled.Call
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${message.senderName.substringBefore(" ")} · ${message.text}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isPlayingVoice: Boolean,
    playbackProgress: Float,
    playbackPositionMs: Long,
    onToggleVoicePlay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            UserAvatar(
                displayName = message.senderName,
                photoUrl = message.senderPhotoUrl,
                size = 32.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = if (isMine) TrueBondRed else MaterialTheme.colorScheme.surfaceVariant,
            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (message.messageType == "voice") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.widthIn(min = 190.dp)
                    ) {
                        Surface(
                            onClick = onToggleVoicePlay,
                            shape = CircleShape,
                            color = if (isMine) PureWhite.copy(alpha = 0.22f) else TrueBondRed,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            LinearProgressIndicator(
                                progress = { if (isPlayingVoice) playbackProgress else 0f },
                                color = if (isMine) PureWhite else TrueBondRed,
                                trackColor = if (isMine) PureWhite.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isPlayingVoice && playbackPositionMs > 0L) {
                                    "${formatDurationSeconds(playbackPositionMs)} / ${formatDurationSeconds(message.audioDurationMs)}"
                                } else {
                                    "Voice · ${formatDurationSeconds(message.audioDurationMs)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMine) PureWhite.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isMine) PureWhite else MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatRelativeTime(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) PureWhite.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupChatSheet(
    members: List<UserProfile>,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreateGroup: (title: String, description: String, selectedMembers: List<UserProfile>) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val filteredMembers = remember(members, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) members
        else members.filter {
            it.displayName.lowercase().contains(q) || it.handle.lowercase().contains(q)
        }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.chatNewGroup,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it },
                label = { Text(stringResource(R.string.chat_group_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 160) description = it },
                label = { Text(stringResource(R.string.chat_group_desc_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.chat_group_select_members)} (${selectedUids.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter members…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredMembers, key = { it.userId }) { member ->
                    val checked = member.userId in selectedUids
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (checked) selectedUids.remove(member.userId)
                                else selectedUids.add(member.userId)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked && member.userId !in selectedUids) {
                                    selectedUids.add(member.userId)
                                } else if (!isChecked) {
                                    selectedUids.remove(member.userId)
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = TrueBondRed)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        UserAvatar(
                            displayName = member.displayName,
                            photoUrl = member.photoUrl,
                            size = 36.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = member.handle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val chosen = members.filter { it.userId in selectedUids }
                    onCreateGroup(title, description, chosen)
                },
                enabled = title.isNotBlank() && selectedUids.isNotEmpty() && !isCreating,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrueBondRed,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("create_group_confirm_button")
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        color = PureWhite,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.chat_create_group),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupInfoSheet(
    room: ChatRoom,
    currentUserId: String,
    allMembers: List<UserProfile>,
    onAddMembers: (List<String>) -> Unit,
    onLeaveGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAdmin = currentUserId in room.adminUids || room.createdBy == currentUserId
    val existingMembers = remember(room.participantUids, allMembers) {
        val byId = allMembers.associateBy { it.userId }
        room.participantUids.map { uid ->
            byId[uid] ?: UserProfile(
                userId = uid,
                displayName = if (uid == currentUserId) "You" else "Member ${uid.take(6)}"
            )
        }
    }
    val addableMembers = remember(room.participantUids, allMembers) {
        allMembers.filter { it.userId !in room.participantUids && it.userId != currentUserId }
    }
    val newlySelected = remember { mutableStateListOf<String>() }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = room.title.ifBlank { "TrueBond Group" },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (room.description.isNotBlank()) {
                Text(
                    text = room.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Members (${room.participantUids.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(existingMembers, key = { it.userId }) { member ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        UserAvatar(
                            displayName = member.displayName,
                            photoUrl = member.photoUrl,
                            size = 36.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (member.userId == currentUserId) "${member.displayName} (You)" else member.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (member.userId in room.adminUids) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isAdmin && addableMembers.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Add People to Group",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                ) {
                    items(addableMembers, key = { it.userId }) { candidate ->
                        val checked = candidate.userId in newlySelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) newlySelected.remove(candidate.userId)
                                    else newlySelected.add(candidate.userId)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    if (c && candidate.userId !in newlySelected) newlySelected.add(candidate.userId)
                                    else if (!c) newlySelected.remove(candidate.userId)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = TrueBondRed)
                            )
                            Text(
                                text = candidate.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (newlySelected.isNotEmpty()) {
                    Button(
                        onClick = { onAddMembers(newlySelected.toList()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add ${newlySelected.size} Member(s)")
                    }
                }
            }

            OutlinedButton(
                onClick = onLeaveGroup,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("leave_group_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Leave Group")
            }
        }
    }
}
