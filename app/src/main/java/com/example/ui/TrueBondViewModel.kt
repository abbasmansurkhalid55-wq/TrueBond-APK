package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ContentModerationService
import com.example.ai.ModerationDecision
import com.example.ai.TrueAiService
import com.example.data.AppSettings
import com.example.data.CallSession
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.Comment
import com.example.data.Friendship
import com.example.data.ImageCodec
import com.example.data.Post
import com.example.data.SettingsStore
import com.example.data.Shot
import com.example.data.ShotComment
import com.example.data.Story
import com.example.data.TrueAiChatMessage
import com.example.data.TrueAiMode
import com.example.data.TrueBondRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VoiceAudioManager
import com.example.data.formatDurationSeconds
import com.example.i18n.AppStrings
import com.example.i18n.WorldLanguageManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class TrueBondViewModel(
    private val repository: TrueBondRepository,
    val currentUserId: String,
    private val settingsStore: SettingsStore? = null,
    private val moderationService: ContentModerationService = ContentModerationService(),
    appContext: Context? = null,
    private val trueAiService: TrueAiService = TrueAiService(moderationService)
) : ViewModel() {

    private val voiceAudioManager: VoiceAudioManager? = appContext?.let {
        VoiceAudioManager(it.applicationContext, viewModelScope)
    }

    private val _selectedPostForComments = MutableStateFlow<Post?>(null)
    val selectedPostForComments: StateFlow<Post?> = _selectedPostForComments.asStateFlow()

    private val _selectedPostForShare = MutableStateFlow<Post?>(null)
    val selectedPostForShare: StateFlow<Post?> = _selectedPostForShare.asStateFlow()

    private val _selectedShotForComments = MutableStateFlow<Shot?>(null)
    val selectedShotForComments: StateFlow<Shot?> = _selectedShotForComments.asStateFlow()

    private val _selectedChatRoomId = MutableStateFlow<String?>(null)
    val selectedChatRoomId: StateFlow<String?> = _selectedChatRoomId.asStateFlow()

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    private val _viewedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val viewedStoryIds: StateFlow<Set<String>> = _viewedStoryIds.asStateFlow()

    private val _pendingStoryImageBase64 = MutableStateFlow<String?>(null)
    val pendingStoryImageBase64: StateFlow<String?> = _pendingStoryImageBase64.asStateFlow()

    private val _isEncodingStoryImage = MutableStateFlow(false)
    val isEncodingStoryImage: StateFlow<Boolean> = _isEncodingStoryImage.asStateFlow()

    private val _isSubmittingStory = MutableStateFlow(false)
    val isSubmittingStory: StateFlow<Boolean> = _isSubmittingStory.asStateFlow()

    private val _pendingShotVideo = MutableStateFlow<ImageCodec.PreparedShotVideo?>(null)
    val pendingShotVideo: StateFlow<ImageCodec.PreparedShotVideo?> = _pendingShotVideo.asStateFlow()

    private val _isPreparingShotVideo = MutableStateFlow(false)
    val isPreparingShotVideo: StateFlow<Boolean> = _isPreparingShotVideo.asStateFlow()

    private val _isSubmittingShot = MutableStateFlow(false)
    val isSubmittingShot: StateFlow<Boolean> = _isSubmittingShot.asStateFlow()

    private val _pendingImageBase64 = MutableStateFlow<String?>(null)
    val pendingImageBase64: StateFlow<String?> = _pendingImageBase64.asStateFlow()

    private val _isEncodingImage = MutableStateFlow(false)
    val isEncodingImage: StateFlow<Boolean> = _isEncodingImage.asStateFlow()

    private val _isSubmittingPost = MutableStateFlow(false)
    val isSubmittingPost: StateFlow<Boolean> = _isSubmittingPost.asStateFlow()

    private val _isSubmittingComment = MutableStateFlow(false)
    val isSubmittingComment: StateFlow<Boolean> = _isSubmittingComment.asStateFlow()

    private val _commentError = MutableStateFlow<String?>(null)
    val commentError: StateFlow<String?> = _commentError.asStateFlow()

    private val _isSubmittingShotComment = MutableStateFlow(false)
    val isSubmittingShotComment: StateFlow<Boolean> = _isSubmittingShotComment.asStateFlow()

    private val _shotCommentError = MutableStateFlow<String?>(null)
    val shotCommentError: StateFlow<String?> = _shotCommentError.asStateFlow()

    private val _translatedPosts = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedPosts: StateFlow<Map<String, String>> = _translatedPosts.asStateFlow()

    private val _translatingPostIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingPostIds: StateFlow<Set<String>> = _translatingPostIds.asStateFlow()

    private val _appStrings = MutableStateFlow(AppStrings())
    val appStrings: StateFlow<AppStrings> = _appStrings.asStateFlow()

    private val _isTranslatingLanguage = MutableStateFlow(false)
    val isTranslatingLanguage: StateFlow<Boolean> = _isTranslatingLanguage.asStateFlow()

    private val translatedUiCache = mutableMapOf<String, AppStrings>()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    // Messaging & Voice Notes
    private val _isSendingMessage = MutableStateFlow(false)
    val isSendingMessage: StateFlow<Boolean> = _isSendingMessage.asStateFlow()

    private val _messageSendError = MutableStateFlow<String?>(null)
    val messageSendError: StateFlow<String?> = _messageSendError.asStateFlow()

    private val _isCreatingGroup = MutableStateFlow(false)
    val isCreatingGroup: StateFlow<Boolean> = _isCreatingGroup.asStateFlow()

    val isRecordingVoice: StateFlow<Boolean> =
        voiceAudioManager?.isRecording ?: MutableStateFlow(false).asStateFlow()
    val voiceRecordingElapsedMs: StateFlow<Long> =
        voiceAudioManager?.recordingElapsedMs ?: MutableStateFlow(0L).asStateFlow()
    val voiceRecordingAmplitude: StateFlow<Float> =
        voiceAudioManager?.recordingAmplitude ?: MutableStateFlow(0f).asStateFlow()
    val playingVoiceMessageId: StateFlow<String?> =
        voiceAudioManager?.playingMessageId ?: MutableStateFlow<String?>(null).asStateFlow()
    val voicePlaybackProgress: StateFlow<Float> =
        voiceAudioManager?.playbackProgress ?: MutableStateFlow(0f).asStateFlow()
    val voicePlaybackPositionMs: StateFlow<Long> =
        voiceAudioManager?.playbackPositionMs ?: MutableStateFlow(0L).asStateFlow()

    // Calls
    private val _activeCallId = MutableStateFlow<String?>(null)
    private val _optimisticCall = MutableStateFlow<CallSession?>(null)
    private val _dismissedCallIds = MutableStateFlow<Set<String>>(emptySet())

    // True AI Studio
    private val _trueAiMode = MutableStateFlow(TrueAiMode.ASK)
    val trueAiMode: StateFlow<TrueAiMode> = _trueAiMode.asStateFlow()

    private val _trueAiMessages = MutableStateFlow<List<TrueAiChatMessage>>(emptyList())
    val trueAiMessages: StateFlow<List<TrueAiChatMessage>> = _trueAiMessages.asStateFlow()

    private val _trueAiPendingBitmap = MutableStateFlow<Bitmap?>(null)
    val trueAiPendingBitmap: StateFlow<Bitmap?> = _trueAiPendingBitmap.asStateFlow()

    private val _isTrueAiBusy = MutableStateFlow(false)
    val isTrueAiBusy: StateFlow<Boolean> = _isTrueAiBusy.asStateFlow()

    private val _trueAiError = MutableStateFlow<String?>(null)
    val trueAiError: StateFlow<String?> = _trueAiError.asStateFlow()

    private var trueAiJob: Job? = null

    val currentUserProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val feedPostsState: StateFlow<UiState<List<Post>>> = repository.observeFeedPosts(currentUserId)
        .toUiState("Failed to load TrueBond feed")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myPostsState: StateFlow<UiState<List<Post>>> = repository.observeUserPosts(currentUserId)
        .toUiState("Failed to load your posts")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val likedPostIds: StateFlow<Set<String>> = repository.observeLikedPostIds(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing likes", firestoreError ?: error)
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val discoverableUsers: StateFlow<List<UserProfile>> = repository.observeDiscoverableUsers(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing members", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val friendshipsState: StateFlow<UiState<List<Friendship>>> = repository.observeFriendships(currentUserId)
        .toUiState("Failed to load friends")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val storiesState: StateFlow<UiState<List<Story>>> = repository.observeStories(currentUserId)
        .toUiState("Failed to load stories")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val likedStoryIds: StateFlow<Set<String>> = repository.observeLikedStoryIds(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing story likes", firestoreError ?: error)
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val shotsState: StateFlow<UiState<List<Shot>>> = repository.observeShots(currentUserId)
        .toUiState("Failed to load Shots")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val likedShotIds: StateFlow<Set<String>> = repository.observeLikedShotIds(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing shot likes", firestoreError ?: error)
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val appSettings: StateFlow<AppSettings> = (settingsStore?.settingsFlow ?: flowOf(AppSettings()))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppSettings()
        )

    val chatRoomsState: StateFlow<UiState<List<ChatRoom>>> = combine(
        repository.observeCommunityChats(currentUserId),
        repository.observeDirectChats(currentUserId)
    ) { community, dms ->
        val merged = (community + dms).distinctBy { it.id }
        merged.sortedWith(
            compareByDescending<ChatRoom> { it.publicChannel }
                .thenByDescending { it.updatedAt?.seconds ?: 0L }
        )
    }
        .toUiState("Failed to load chats")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = _selectedPostForComments
        .flatMapLatest { post ->
            if (post == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observePostComments(post, currentUserId)
                    .toUiState("Failed to load comments")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeShotCommentsState: StateFlow<UiState<List<ShotComment>>> = _selectedShotForComments
        .flatMapLatest { shot ->
            if (shot == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeShotComments(shot.id, currentUserId)
                    .toUiState("Failed to load Shot comments")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeChatRoom: StateFlow<ChatRoom?> = combine(
        _selectedChatRoomId,
        chatRoomsState
    ) { selectedId, roomsState ->
        if (selectedId == null) null
        else (roomsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = activeChatRoom
        .flatMapLatest { room ->
            if (room == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(room.id, room.publicChannel, currentUserId)
                    .toUiState("Failed to load messages")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val callsState: StateFlow<UiState<List<CallSession>>> = repository.observeUserCalls(currentUserId)
        .toUiState("Failed to sync calls")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeCall: StateFlow<CallSession?> = combine(
        callsState,
        _activeCallId,
        _optimisticCall
    ) { state, selectedId, optimistic ->
        val calls = (state as? UiState.Success)?.data.orEmpty()
        val matchedById = selectedId?.let { id -> calls.firstOrNull { it.id == id } }
        when {
            matchedById != null && matchedById.status != "ended" -> matchedById
            matchedById != null && matchedById.status == "ended" -> null
            selectedId != null && optimistic?.id == selectedId && optimistic.status != "ended" -> optimistic
            else -> calls.firstOrNull {
                it.status != "ended" && (currentUserId in it.activeParticipantUids || it.callerId == currentUserId)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val incomingCall: StateFlow<CallSession?> = combine(
        callsState,
        activeCall,
        _dismissedCallIds
    ) { state, currentActive, dismissed ->
        if (currentActive != null) return@combine null
        val calls = (state as? UiState.Success)?.data.orEmpty()
        calls.firstOrNull { call ->
            call.status == "ringing" &&
                call.callerId != currentUserId &&
                call.id !in dismissed
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfileSynced(user)
            }
            repository.ensureCommunityLoungeExists()
        }

        // Keep UserProfile.friendUids synced with accepted friendships for Friends & Friends-of-Friends posts
        viewModelScope.launch {
            combine(
                friendshipsState,
                currentUserProfile
            ) { friendsUiState, profile ->
                val accepted = (friendsUiState as? UiState.Success)?.data.orEmpty()
                    .filter { it.status == "accepted" }
                    .mapNotNull { friendship ->
                        when {
                            friendship.requesterId == currentUserId -> friendship.receiverId
                            friendship.receiverId == currentUserId -> friendship.requesterId
                            else -> friendship.participantUids.firstOrNull { it != currentUserId }
                        }
                    }
                    .filter { it.isNotBlank() && it != currentUserId }
                    .distinct()
                    .sorted()
                accepted to profile
            }.collect { (acceptedUids, profile) ->
                if (profile != null && profile.friendUids.sorted() != acceptedUids) {
                    repository.syncFriendUids(acceptedUids)
                }
            }
        }

        // Sync UI labels with any selected world language
        viewModelScope.launch {
            appSettings
                .map { it.languageCode to it.languageName }
                .distinctUntilChanged()
                .collect { (code, name) ->
                    _translatedPosts.value = emptyMap()
                    applyAppLanguage(code, name)
                }
        }
    }

    private suspend fun applyAppLanguage(code: String, name: String) {
        val cacheKey = "${code.lowercase()}|${name.lowercase()}"
        translatedUiCache[cacheKey]?.let {
            _appStrings.value = it
            return
        }
        WorldLanguageManager.presetStringsFor(code)?.let { preset ->
            translatedUiCache[cacheKey] = preset
            _appStrings.value = preset
            return
        }
        _isTranslatingLanguage.value = true
        val baseMap = AppStrings().toTranslatableMap()
        val result = moderationService.translateUiLabels(baseMap, name)
        _isTranslatingLanguage.value = false
        result.onSuccess { translatedMap ->
            val translatedStrings = AppStrings.fromTranslatedMap(translatedMap)
            translatedUiCache[cacheKey] = translatedStrings
            _appStrings.value = translatedStrings
        }.onFailure { error ->
            Log.w(TAG, "Language translation fallback to English for $name", error)
            _appStrings.value = AppStrings()
        }
    }

    private fun currentDirectFriendUids(): List<String> {
        val fromFriendships = (friendshipsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.status == "accepted" }
            .mapNotNull { friendship ->
                when {
                    friendship.requesterId == currentUserId -> friendship.receiverId
                    friendship.receiverId == currentUserId -> friendship.requesterId
                    else -> friendship.participantUids.firstOrNull { it != currentUserId }
                }
            }
        val fromProfile = currentUserProfile.value?.friendUids.orEmpty()
        return (fromFriendships + fromProfile)
            .filter { it.isNotBlank() && it != currentUserId }
            .distinct()
    }

    fun attachImageFromPicker(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isEncodingImage.value = true
            val encoded = ImageCodec.encodeUriToBase64(context.applicationContext, uri)
            _isEncodingImage.value = false
            if (encoded == null) {
                _actionError.value = "Could not process image. Please choose a smaller photo."
            } else {
                _pendingImageBase64.value = encoded
            }
        }
    }

    fun clearPendingImage() {
        _pendingImageBase64.value = null
    }

    fun createPost(
        content: String,
        tag: String?,
        visibility: String = appSettings.value.defaultPostAudience,
        onSuccess: () -> Unit = {}
    ) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            _actionError.value = "Write something before posting."
            return
        }
        val pendingBase64 = _pendingImageBase64.value
        viewModelScope.launch {
            _isSubmittingPost.value = true
            val bitmap = pendingBase64?.let { ImageCodec.decodeBase64ToBitmap(it) }
            val modResult = moderationService.moderatePost(trimmed, bitmap)
            bitmap?.recycle()

            val decision = modResult.getOrElse { error ->
                _isSubmittingPost.value = false
                _actionError.value = error.localizedMessage ?: "Content safety check failed. Upload cancelled."
                return@launch
            }
            if (decision is ModerationDecision.Rejected) {
                _isSubmittingPost.value = false
                _actionError.value = "Blocked by TrueBond Safety: ${decision.reason}"
                return@launch
            }

            val audienceUids = repository.resolveAudienceUids(
                visibility = visibility,
                authorUid = currentUserId,
                directFriendUids = currentDirectFriendUids(),
                knownProfiles = discoverableUsers.value
            )

            val result = repository.createPost(
                content = trimmed,
                tag = tag,
                imageBase64 = pendingBase64,
                visibility = visibility,
                audienceUids = audienceUids,
                authorProfile = currentUserProfile.value
            )
            _isSubmittingPost.value = false
            result.fold(
                onSuccess = {
                    _pendingImageBase64.value = null
                    _actionMessage.value = "Posted to TrueBond"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to publish post"
                }
            )
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not delete post"
            }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            repository.toggleLike(postId).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not update like"
            }
        }
    }

    fun openComments(post: Post) {
        _commentError.value = null
        _selectedPostForComments.value = post
    }

    fun closeComments() {
        _commentError.value = null
        _isSubmittingComment.value = false
        _selectedPostForComments.value = null
    }

    fun clearCommentError() {
        _commentError.value = null
    }

    fun submitComment(text: String, onSuccess: () -> Unit = {}) {
        val post = _selectedPostForComments.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isSubmittingComment.value) return
        viewModelScope.launch {
            _commentError.value = null
            _isSubmittingComment.value = true
            try {
                val modResult = moderationService.moderateText("Comment", trimmed)
                val decision = modResult.getOrElse { error ->
                    val msg = error.localizedMessage ?: "Safety verification failed. Comment cancelled."
                    _commentError.value = msg
                    _actionError.value = msg
                    return@launch
                }
                if (decision is ModerationDecision.Rejected) {
                    val msg = "Blocked by TrueBond Safety: ${decision.reason}"
                    _commentError.value = msg
                    _actionError.value = msg
                    return@launch
                }

                repository.addComment(
                    post = post,
                    text = trimmed,
                    authorProfile = currentUserProfile.value
                ).fold(
                    onSuccess = {
                        _commentError.value = null
                        onSuccess()
                    },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "Failed to post comment"
                        _commentError.value = msg
                        _actionError.value = msg
                    }
                )
            } finally {
                _isSubmittingComment.value = false
            }
        }
    }

    fun togglePostTranslation(post: Post) {
        if (post.id in _translatedPosts.value) {
            _translatedPosts.value = _translatedPosts.value - post.id
            return
        }
        if (post.id in _translatingPostIds.value) return
        val targetLang = appSettings.value.languageName.ifBlank { "English" }
        viewModelScope.launch {
            _translatingPostIds.value = _translatingPostIds.value + post.id
            moderationService.translateText(post.content, targetLang).fold(
                onSuccess = { translated ->
                    _translatedPosts.value = _translatedPosts.value + (post.id to translated)
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not translate post"
                }
            )
            _translatingPostIds.value = _translatingPostIds.value - post.id
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String, onSuccess: () -> Unit = {}) {
        if (displayName.trim().isEmpty()) {
            _actionError.value = "Display name cannot be empty"
            return
        }
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, bio).fold(
                onSuccess = {
                    _actionMessage.value = "Profile updated"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to update profile"
                }
            )
        }
    }

    fun selectChatRoom(chatId: String?) {
        _messageSendError.value = null
        if (chatId == null) {
            voiceAudioManager?.stopPlayback()
            voiceAudioManager?.cancelRecording()
        }
        _selectedChatRoomId.value = chatId
    }

    fun startDirectChatWith(peer: UserProfile, onOpened: (String) -> Unit) {
        val me = currentUserProfile.value ?: UserProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName ?: "TrueBond Member",
            photoUrl = Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
        )
        viewModelScope.launch {
            repository.getOrCreateDirectChat(me, peer).fold(
                onSuccess = { chatId ->
                    _selectedChatRoomId.value = chatId
                    onOpened(chatId)
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not open chat"
                }
            )
        }
    }

    fun createGroupChat(
        title: String,
        description: String,
        selectedMembers: List<UserProfile>,
        onCreated: (String) -> Unit
    ) {
        if (_isCreatingGroup.value) return
        val me = currentUserProfile.value ?: UserProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName ?: "TrueBond Member",
            photoUrl = Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
        )
        viewModelScope.launch {
            _isCreatingGroup.value = true
            try {
                val modDecision = moderationService.moderateText(
                    "Group Title & Topic",
                    "$title $description".trim()
                ).getOrElse { error ->
                    _actionError.value = error.localizedMessage ?: "Safety check failed."
                    return@launch
                }
                if (modDecision is ModerationDecision.Rejected) {
                    _actionError.value = "Blocked by TrueBond Safety: ${modDecision.reason}"
                    return@launch
                }

                repository.createGroupChat(
                    title = title,
                    description = description,
                    creator = me,
                    members = selectedMembers
                ).fold(
                    onSuccess = { chatId ->
                        _selectedChatRoomId.value = chatId
                        _actionMessage.value = "Group \"${title.trim()}\" created"
                        onCreated(chatId)
                    },
                    onFailure = { error ->
                        _actionError.value = error.localizedMessage ?: "Could not create group"
                    }
                )
            } finally {
                _isCreatingGroup.value = false
            }
        }
    }

    fun addGroupMembers(chatRoom: ChatRoom, memberUids: List<String>, onDone: () -> Unit = {}) {
        val actorName = currentUserProfile.value?.displayName
            ?: Firebase.auth.currentUser?.displayName
            ?: "Admin"
        viewModelScope.launch {
            repository.addGroupMembers(chatRoom, memberUids, actorName).fold(
                onSuccess = {
                    _actionMessage.value = "Members added to ${chatRoom.title}"
                    onDone()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not add members"
                }
            )
        }
    }

    fun leaveGroupChat(chatRoom: ChatRoom, onLeft: () -> Unit = {}) {
        val actorName = currentUserProfile.value?.displayName
            ?: Firebase.auth.currentUser?.displayName
            ?: "Member"
        viewModelScope.launch {
            repository.leaveGroupChat(chatRoom, actorName).fold(
                onSuccess = {
                    _actionMessage.value = "Left ${chatRoom.title}"
                    _selectedChatRoomId.value = null
                    onLeft()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not leave group"
                }
            )
        }
    }

    fun clearMessageError() {
        _messageSendError.value = null
    }

    fun sendMessage(text: String, onSuccess: () -> Unit = {}) {
        val room = activeChatRoom.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isSendingMessage.value) return
        viewModelScope.launch {
            _messageSendError.value = null
            _isSendingMessage.value = true
            try {
                repository.sendMessage(room, trimmed, currentUserProfile.value).fold(
                    onSuccess = { onSuccess() },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "Failed to send message"
                        _messageSendError.value = msg
                        _actionError.value = msg
                    }
                )
            } finally {
                _isSendingMessage.value = false
            }
        }
    }

    fun startVoiceRecording() {
        val manager = voiceAudioManager ?: run {
            _actionError.value = "Voice recorder unavailable."
            return
        }
        _messageSendError.value = null
        manager.startRecording().onFailure { error ->
            val msg = error.localizedMessage ?: "Could not start voice recording"
            _messageSendError.value = msg
            _actionError.value = msg
        }
    }

    fun cancelVoiceRecording() {
        voiceAudioManager?.cancelRecording()
    }

    fun stopAndSendVoiceMessage() {
        val room = activeChatRoom.value ?: run {
            voiceAudioManager?.cancelRecording()
            return
        }
        val manager = voiceAudioManager ?: return
        if (_isSendingMessage.value) return
        viewModelScope.launch {
            _messageSendError.value = null
            _isSendingMessage.value = true
            try {
                val clip = manager.stopRecordingAndEncode().getOrElse { error ->
                    val msg = error.localizedMessage ?: "Could not save voice message"
                    _messageSendError.value = msg
                    _actionError.value = msg
                    return@launch
                }
                repository.sendVoiceMessage(
                    chatRoom = room,
                    audioBase64 = clip.audioBase64,
                    durationMs = clip.durationMs,
                    senderProfile = currentUserProfile.value
                ).onFailure { error ->
                    val msg = error.localizedMessage ?: "Failed to send voice message"
                    _messageSendError.value = msg
                    _actionError.value = msg
                }
            } finally {
                _isSendingMessage.value = false
            }
        }
    }

    fun togglePlayVoiceMessage(message: ChatMessage) {
        val manager = voiceAudioManager ?: return
        manager.togglePlayVoiceMessage(message.id, message.audioBase64) { errorMsg ->
            _actionError.value = errorMsg
        }
    }

    fun stopVoicePlayback() {
        voiceAudioManager?.stopPlayback()
    }

    // Voice & Video Calls
    fun startCallInRoom(room: ChatRoom, callType: String, displayTitle: String) {
        viewModelScope.launch {
            voiceAudioManager?.stopPlayback()
            voiceAudioManager?.cancelRecording()
            repository.startCall(
                chatRoom = room,
                callType = callType,
                displayTitle = displayTitle,
                callerProfile = currentUserProfile.value
            ).fold(
                onSuccess = { session ->
                    _optimisticCall.value = session
                    _activeCallId.value = session.id
                    val label = if (session.callType == "video") "Started a video call" else "Started a voice call"
                    repository.sendCallLogMessage(room, label, currentUserProfile.value)
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not start call"
                }
            )
        }
    }

    fun acceptIncomingCall(call: CallSession) {
        viewModelScope.launch {
            voiceAudioManager?.stopPlayback()
            voiceAudioManager?.cancelRecording()
            repository.answerOrJoinCall(
                callId = call.id,
                cameraEnabled = call.callType == "video"
            ).fold(
                onSuccess = {
                    _optimisticCall.value = call.copy(
                        status = "active",
                        activeParticipantUids = (call.activeParticipantUids + currentUserId).distinct()
                    )
                    _activeCallId.value = call.id
                },
                onFailure = { error ->
                    _dismissedCallIds.value = _dismissedCallIds.value + call.id
                    _actionError.value = error.localizedMessage ?: "Could not join call"
                }
            )
        }
    }

    fun declineIncomingCall(call: CallSession) {
        _dismissedCallIds.value = _dismissedCallIds.value + call.id
        viewModelScope.launch {
            if (call.participantUids.size <= 2 && !call.publicChannel) {
                repository.endOrLeaveCall(call.id)
            }
        }
    }

    fun toggleCallMute(call: CallSession) {
        val currentlyMuted = currentUserId in call.mutedUids
        val currentlyCameraOn = currentUserId in call.cameraOnUids
        viewModelScope.launch {
            repository.updateCallMedia(
                callId = call.id,
                isMuted = !currentlyMuted,
                cameraOn = currentlyCameraOn
            )
        }
    }

    fun toggleCallCamera(call: CallSession) {
        val currentlyMuted = currentUserId in call.mutedUids
        val currentlyCameraOn = currentUserId in call.cameraOnUids
        viewModelScope.launch {
            repository.updateCallMedia(
                callId = call.id,
                isMuted = currentlyMuted,
                cameraOn = !currentlyCameraOn
            )
        }
    }

    fun endActiveCall(call: CallSession, durationMs: Long = 0L) {
        _activeCallId.value = null
        _optimisticCall.value = null
        _dismissedCallIds.value = _dismissedCallIds.value + call.id
        viewModelScope.launch {
            repository.endOrLeaveCall(call.id)
            val rooms = (chatRoomsState.value as? UiState.Success)?.data.orEmpty()
            val room = rooms.firstOrNull { it.id == call.chatId }
            if (room != null) {
                val typeLabel = if (call.callType == "video") "Video call" else "Voice call"
                val durText = if (durationMs >= 1000L) " · ${formatDurationSeconds(durationMs)}" else ""
                repository.sendCallLogMessage(room, "$typeLabel ended$durText", currentUserProfile.value)
            }
        }
    }

    // True AI Studio actions
    fun selectTrueAiMode(mode: TrueAiMode) {
        _trueAiError.value = null
        _trueAiMode.value = mode
    }

    fun setTrueAiBitmapFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = ImageCodec.decodeUriToBitmap(context.applicationContext, uri, maxDim = 1024)
            if (bitmap == null) {
                _trueAiError.value = "Could not load selected image."
            } else {
                _trueAiPendingBitmap.value = bitmap
                _trueAiError.value = null
            }
        }
    }

    fun setTrueAiBitmap(bitmap: Bitmap) {
        _trueAiPendingBitmap.value = bitmap
        _trueAiError.value = null
    }

    fun clearTrueAiBitmap() {
        _trueAiPendingBitmap.value = null
    }

    fun clearTrueAiError() {
        _trueAiError.value = null
    }

    fun clearTrueAiConversation() {
        trueAiJob?.cancel()
        _isTrueAiBusy.value = false
        _trueAiMessages.value = emptyList()
        _trueAiError.value = null
    }

    fun sendTrueAiPrompt(prompt: String) {
        if (_isTrueAiBusy.value) return
        val mode = _trueAiMode.value
        val trimmed = prompt.trim()
        val pendingImage = _trueAiPendingBitmap.value

        when (mode) {
            TrueAiMode.ASK -> {
                if (trimmed.isEmpty() && pendingImage == null) {
                    _trueAiError.value = "Ask a question or attach a photo for True AI."
                    return
                }
            }
            TrueAiMode.GENERATE_IMAGE -> {
                if (trimmed.isEmpty()) {
                    _trueAiError.value = "Describe the image you want True AI to create."
                    return
                }
            }
            TrueAiMode.EDIT_IMAGE -> {
                if (pendingImage == null) {
                    _trueAiError.value = "Pick or select an image to edit first."
                    return
                }
                if (trimmed.isEmpty()) {
                    _trueAiError.value = "Describe how you want to edit the image."
                    return
                }
            }
        }

        val modeLabel = when (mode) {
            TrueAiMode.ASK -> "Q&A"
            TrueAiMode.GENERATE_IMAGE -> "Create Image"
            TrueAiMode.EDIT_IMAGE -> "Edit Image"
        }
        val historySnapshot = _trueAiMessages.value
        val userMsg = TrueAiChatMessage(
            id = UUID.randomUUID().toString(),
            role = "user",
            text = trimmed.ifBlank { "Analyze this photo" },
            modeLabel = modeLabel,
            attachedBitmap = pendingImage
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = TrueAiChatMessage(
            id = assistantMsgId,
            role = "assistant",
            text = when (mode) {
                TrueAiMode.ASK -> ""
                TrueAiMode.GENERATE_IMAGE -> "Creating image…"
                TrueAiMode.EDIT_IMAGE -> "Editing image…"
            },
            modeLabel = modeLabel,
            streaming = true
        )

        _trueAiError.value = null
        _trueAiMessages.value = historySnapshot + userMsg + placeholderAssistant
        if (mode == TrueAiMode.ASK || mode == TrueAiMode.EDIT_IMAGE) {
            _trueAiPendingBitmap.value = null
        }

        trueAiJob = viewModelScope.launch {
            _isTrueAiBusy.value = true
            try {
                when (mode) {
                    TrueAiMode.ASK -> {
                        val buffer = StringBuilder()
                        trueAiService.askQuestionStream(
                            question = trimmed,
                            attachedBitmap = pendingImage,
                            historyMessages = historySnapshot
                        ).collect { delta ->
                            buffer.append(delta)
                            updateTrueAiMessage(assistantMsgId) {
                                it.copy(text = buffer.toString(), streaming = true)
                            }
                        }
                        val finalAnswer = buffer.toString().ifBlank {
                            "I could not generate an answer right now. Please try rephrasing."
                        }
                        updateTrueAiMessage(assistantMsgId) {
                            it.copy(text = finalAnswer, streaming = false)
                        }
                    }

                    TrueAiMode.GENERATE_IMAGE -> {
                        val result = trueAiService.generateImage(trimmed)
                        result.fold(
                            onSuccess = { bitmap ->
                                updateTrueAiMessage(assistantMsgId) {
                                    it.copy(
                                        text = "Here is the image True AI created for: \"$trimmed\"",
                                        generatedBitmap = bitmap,
                                        streaming = false
                                    )
                                }
                            },
                            onFailure = { error ->
                                val msg = error.localizedMessage ?: "Failed to generate image"
                                _trueAiError.value = msg
                                updateTrueAiMessage(assistantMsgId) {
                                    it.copy(text = msg, streaming = false, errorMessage = msg)
                                }
                            }
                        )
                    }

                    TrueAiMode.EDIT_IMAGE -> {
                        val source = pendingImage!!
                        val result = trueAiService.editImage(source, trimmed)
                        result.fold(
                            onSuccess = { editedBitmap ->
                                updateTrueAiMessage(assistantMsgId) {
                                    it.copy(
                                        text = "Edited image based on: \"$trimmed\"",
                                        generatedBitmap = editedBitmap,
                                        streaming = false
                                    )
                                }
                            },
                            onFailure = { error ->
                                val msg = error.localizedMessage ?: "Failed to edit image"
                                _trueAiError.value = msg
                                updateTrueAiMessage(assistantMsgId) {
                                    it.copy(text = msg, streaming = false, errorMessage = msg)
                                }
                            }
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "True AI encountered an error"
                _trueAiError.value = msg
                updateTrueAiMessage(assistantMsgId) {
                    it.copy(text = msg, streaming = false, errorMessage = msg)
                }
            } finally {
                _isTrueAiBusy.value = false
            }
        }
    }

    private fun updateTrueAiMessage(id: String, transform: (TrueAiChatMessage) -> TrueAiChatMessage) {
        _trueAiMessages.value = _trueAiMessages.value.map { msg ->
            if (msg.id == id) transform(msg) else msg
        }
    }

    fun saveTrueAiBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            trueAiService.saveBitmapToGallery(context.applicationContext, bitmap).fold(
                onSuccess = { status -> _actionMessage.value = status },
                onFailure = { error -> _actionError.value = error.localizedMessage ?: "Could not save image" }
            )
        }
    }

    fun shareTrueAiBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            trueAiService.shareBitmap(context, bitmap).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not share image"
            }
        }
    }

    fun useTrueAiBitmapForPost(bitmap: Bitmap, onReady: () -> Unit) {
        viewModelScope.launch {
            _isEncodingImage.value = true
            val encoded = ImageCodec.encodeBitmapToBase64(bitmap)
            _isEncodingImage.value = false
            if (encoded != null) {
                _pendingImageBase64.value = encoded
                _actionMessage.value = "Image attached to Create Post!"
                onReady()
            } else {
                _actionError.value = "Could not attach image to post."
            }
        }
    }

    override fun onCleared() {
        trueAiJob?.cancel()
        voiceAudioManager?.releaseAll()
        super.onCleared()
    }

    fun openShareSheet(post: Post) {
        _selectedPostForShare.value = post
    }

    fun closeShareSheet() {
        _selectedPostForShare.value = null
    }

    fun sharePostToFeed(
        note: String,
        visibility: String = appSettings.value.defaultPostAudience,
        onSuccess: () -> Unit = {}
    ) {
        val post = _selectedPostForShare.value ?: return
        viewModelScope.launch {
            val trimmedNote = note.trim()
            if (trimmedNote.isNotEmpty()) {
                val modResult = moderationService.moderateText("Repost Note", trimmedNote)
                val decision = modResult.getOrElse { error ->
                    _actionError.value = error.localizedMessage ?: "Safety check failed. Share cancelled."
                    return@launch
                }
                if (decision is ModerationDecision.Rejected) {
                    _actionError.value = "Blocked by TrueBond Safety: ${decision.reason}"
                    return@launch
                }
            }

            val audienceUids = repository.resolveAudienceUids(
                visibility = visibility,
                authorUid = currentUserId,
                directFriendUids = currentDirectFriendUids(),
                knownProfiles = discoverableUsers.value
            )

            repository.sharePostToFeed(
                originalPost = post,
                note = trimmedNote,
                visibility = visibility,
                audienceUids = audienceUids,
                authorProfile = currentUserProfile.value
            ).fold(
                onSuccess = {
                    _selectedPostForShare.value = null
                    _actionMessage.value = "Post shared to TrueBond feed"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not share post"
                }
            )
        }
    }

    fun sharePostToChat(chatRoom: ChatRoom, onSuccess: () -> Unit = {}) {
        val post = _selectedPostForShare.value ?: return
        viewModelScope.launch {
            repository.sharePostToChat(post, chatRoom, currentUserProfile.value).fold(
                onSuccess = {
                    val friendlyRoom = when {
                        chatRoom.publicChannel -> chatRoom.title.ifBlank { "TrueBond Lounge" }
                        chatRoom.chatType == "group" -> chatRoom.title.ifBlank { "Group Chat" }
                        chatRoom.initiatorUid == currentUserId -> chatRoom.peerName.ifBlank { chatRoom.title }
                        else -> chatRoom.initiatorName.ifBlank { chatRoom.title }
                    }
                    _selectedPostForShare.value = null
                    _actionMessage.value = "Post sent to $friendlyRoom"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not send post to chat"
                }
            )
        }
    }

    fun recordExternalShare(postId: String) {
        viewModelScope.launch {
            repository.incrementPostShareCount(postId)
            _selectedPostForShare.value = null
        }
    }

    fun sendFriendRequest(target: UserProfile) {
        val me = currentUserProfile.value ?: UserProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName ?: "TrueBond Member",
            handle = "@member",
            photoUrl = Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
        )
        viewModelScope.launch {
            repository.sendFriendRequest(me, target).fold(
                onSuccess = { _actionMessage.value = "Friend request sent to ${target.displayName}" },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not send friend request"
                }
            )
        }
    }

    fun confirmFriendRequest(friendshipId: String, senderName: String) {
        viewModelScope.launch {
            repository.confirmFriendRequest(friendshipId).fold(
                onSuccess = { _actionMessage.value = "You and $senderName are now TrueBond friends!" },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not confirm request"
                }
            )
        }
    }

    fun removeFriendship(friendshipId: String, feedback: String = "Updated") {
        viewModelScope.launch {
            repository.removeFriendship(friendshipId).fold(
                onSuccess = { _actionMessage.value = feedback },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not update friendship"
                }
            )
        }
    }

    fun updateHomeSearchQuery(query: String) {
        _homeSearchQuery.value = query
    }

    // Stories actions
    fun attachStoryImageFromPicker(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isEncodingStoryImage.value = true
            val encoded = ImageCodec.encodeUriToBase64(context.applicationContext, uri)
            _isEncodingStoryImage.value = false
            if (encoded == null) {
                _actionError.value = "Could not process story photo."
            } else {
                _pendingStoryImageBase64.value = encoded
            }
        }
    }

    fun clearPendingStoryImage() {
        _pendingStoryImageBase64.value = null
    }

    fun createStory(caption: String, backgroundColorHex: String, onSuccess: () -> Unit = {}) {
        val pendingBase64 = _pendingStoryImageBase64.value
        viewModelScope.launch {
            _isSubmittingStory.value = true
            val bitmap = pendingBase64?.let { ImageCodec.decodeBase64ToBitmap(it) }
            val modResult = moderationService.moderateStory(caption.trim(), bitmap)
            bitmap?.recycle()

            val decision = modResult.getOrElse { error ->
                _isSubmittingStory.value = false
                _actionError.value = error.localizedMessage ?: "Story safety check failed. Upload cancelled."
                return@launch
            }
            if (decision is ModerationDecision.Rejected) {
                _isSubmittingStory.value = false
                _actionError.value = "Blocked by TrueBond Safety: ${decision.reason}"
                return@launch
            }

            val result = repository.createStory(
                caption = caption,
                imageBase64 = pendingBase64,
                backgroundColorHex = backgroundColorHex,
                authorProfile = currentUserProfile.value
            )
            _isSubmittingStory.value = false
            result.fold(
                onSuccess = {
                    _pendingStoryImageBase64.value = null
                    _actionMessage.value = "Story shared to TrueBond"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to share story"
                }
            )
        }
    }

    fun markStoryViewed(storyId: String) {
        _viewedStoryIds.value = _viewedStoryIds.value + storyId
    }

    fun toggleStoryLike(storyId: String) {
        viewModelScope.launch {
            repository.toggleStoryLike(storyId).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not like story"
            }
        }
    }

    fun deleteStory(storyId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId).fold(
                onSuccess = {
                    _actionMessage.value = "Story deleted"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not delete story"
                }
            )
        }
    }

    // Shots video actions
    fun prepareShotVideoFromPicker(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isPreparingShotVideo.value = true
            val prepared = ImageCodec.prepareLocalShotVideo(context.applicationContext, uri)
            _isPreparingShotVideo.value = false
            if (prepared == null) {
                _actionError.value = "Could not load selected video."
            } else {
                _pendingShotVideo.value = prepared
            }
        }
    }

    fun clearPendingShotVideo() {
        _pendingShotVideo.value = null
    }

    fun createShot(
        caption: String,
        manualVideoUrl: String,
        soundLabel: String,
        onSuccess: () -> Unit = {}
    ) {
        val videoUrl = _pendingShotVideo.value?.playableUri ?: manualVideoUrl.trim()
        if (videoUrl.isBlank()) {
            _actionError.value = "Select a video or enter an MP4 link."
            return
        }
        val thumb = _pendingShotVideo.value?.thumbnailBase64.orEmpty()
        viewModelScope.launch {
            _isSubmittingShot.value = true
            val extractedFrames = ImageCodec.extractVideoFramesForModeration(videoUrl)
            val fallbackThumbBitmap = if (extractedFrames.isEmpty() && thumb.isNotBlank()) {
                ImageCodec.decodeBase64ToBitmap(thumb)
            } else {
                null
            }
            val framesToInspect = if (extractedFrames.isNotEmpty()) {
                extractedFrames
            } else {
                listOfNotNull(fallbackThumbBitmap)
            }

            val modResult = moderationService.moderateShot(
                caption = caption.trim(),
                soundLabel = soundLabel.trim(),
                videoUrl = videoUrl,
                frames = framesToInspect
            )
            framesToInspect.forEach { it.recycle() }

            val decision = modResult.getOrElse { error ->
                _isSubmittingShot.value = false
                _actionError.value = error.localizedMessage ?: "Video safety check failed. Upload cancelled."
                return@launch
            }
            if (decision is ModerationDecision.Rejected) {
                _isSubmittingShot.value = false
                _actionError.value = "Blocked by TrueBond Safety: ${decision.reason}"
                return@launch
            }

            val result = repository.createShot(
                caption = caption,
                videoUrl = videoUrl,
                thumbnailBase64 = thumb,
                soundLabel = soundLabel,
                authorProfile = currentUserProfile.value
            )
            _isSubmittingShot.value = false
            result.fold(
                onSuccess = {
                    _pendingShotVideo.value = null
                    _actionMessage.value = "Shot published!"
                    onSuccess()
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to publish Shot"
                }
            )
        }
    }

    fun toggleShotLike(shotId: String) {
        viewModelScope.launch {
            repository.toggleShotLike(shotId).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not update Shot like"
            }
        }
    }

    fun openShotComments(shot: Shot) {
        _shotCommentError.value = null
        _selectedShotForComments.value = shot
    }

    fun closeShotComments() {
        _shotCommentError.value = null
        _isSubmittingShotComment.value = false
        _selectedShotForComments.value = null
    }

    fun clearShotCommentError() {
        _shotCommentError.value = null
    }

    fun submitShotComment(text: String, onSuccess: () -> Unit = {}) {
        val shot = _selectedShotForComments.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isSubmittingShotComment.value) return
        viewModelScope.launch {
            _shotCommentError.value = null
            _isSubmittingShotComment.value = true
            try {
                val modResult = moderationService.moderateText("Shot Comment", trimmed)
                val decision = modResult.getOrElse { error ->
                    val msg = error.localizedMessage ?: "Safety check failed. Comment cancelled."
                    _shotCommentError.value = msg
                    _actionError.value = msg
                    return@launch
                }
                if (decision is ModerationDecision.Rejected) {
                    val msg = "Blocked by TrueBond Safety: ${decision.reason}"
                    _shotCommentError.value = msg
                    _actionError.value = msg
                    return@launch
                }

                repository.addShotComment(
                    shotId = shot.id,
                    shotVisibility = shot.visibility,
                    text = trimmed,
                    authorProfile = currentUserProfile.value
                ).fold(
                    onSuccess = {
                        _shotCommentError.value = null
                        onSuccess()
                    },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "Failed to comment on Shot"
                        _shotCommentError.value = msg
                        _actionError.value = msg
                    }
                )
            } finally {
                _isSubmittingShotComment.value = false
            }
        }
    }

    fun recordShotShare(shotId: String) {
        viewModelScope.launch {
            repository.incrementShotShareCount(shotId)
        }
    }

    fun deleteShot(shotId: String) {
        viewModelScope.launch {
            repository.deleteShot(shotId).fold(
                onSuccess = { _actionMessage.value = "Shot removed" },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not delete Shot"
                }
            )
        }
    }

    // Settings actions
    fun updateDiscoverable(discoverable: Boolean) {
        viewModelScope.launch {
            repository.updateDiscoverable(discoverable).fold(
                onSuccess = {
                    _actionMessage.value = if (discoverable) {
                        "Your profile is visible to TrueBond members"
                    } else {
                        "Your profile is hidden from discovery"
                    }
                },
                onFailure = { error ->
                    _actionError.value = error.localizedMessage ?: "Could not update privacy setting"
                }
            )
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setDarkTheme(enabled) }
    }

    fun setAutoPlayShots(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setAutoPlayShots(enabled) }
    }

    fun setMuteShotsByDefault(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setMuteShotsByDefault(enabled) }
    }

    fun setNotifyLikesComments(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setNotifyLikesComments(enabled) }
    }

    fun setNotifyFriendRequests(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setNotifyFriendRequests(enabled) }
    }

    fun setNotifyChatMessages(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setNotifyChatMessages(enabled) }
    }

    fun setDefaultPostAudience(audience: String) {
        viewModelScope.launch {
            settingsStore?.setDefaultPostAudience(audience)
            _actionMessage.value = when (audience) {
                "friends" -> "Default post audience set to Friends"
                "friends_of_friends" -> "Default post audience set to Friends of Friends"
                else -> "Default post audience set to Public"
            }
        }
    }

    fun setShowStoriesStrip(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setShowStoriesStrip(enabled) }
    }

    fun setCompactPostCards(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setCompactPostCards(enabled) }
    }

    fun setShowTranslateOnPosts(enabled: Boolean) {
        viewModelScope.launch { settingsStore?.setShowTranslateOnPosts(enabled) }
    }

    fun setLanguage(code: String, name: String) {
        viewModelScope.launch {
            settingsStore?.setLanguage(code, name)
            _actionMessage.value = "Language updated to $name"
        }
    }

    fun clearFeedback() {
        _actionError.value = null
        _actionMessage.value = null
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "TrueBondVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
