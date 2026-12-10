package com.example.data

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val discoverable: Boolean = true,
    val postsCount: Long = 0L,
    val friendUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String = "",
    val content: String = "",
    val tag: String = "",
    val imageBase64: String = "",
    val sharedFromPostId: String = "",
    val sharedAuthorName: String = "",
    val sharedAuthorHandle: String = "",
    val sharedContent: String = "",
    val visibility: String = "public",
    val audienceUids: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val visibility: String = "public",
    val audienceUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val requesterId: String = "",
    val requesterName: String = "",
    val requesterHandle: String = "",
    val requesterPhotoUrl: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val receiverHandle: String = "",
    val receiverPhotoUrl: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val chatType: String = "dm",
    val publicChannel: Boolean = false,
    val createdBy: String = "",
    val adminUids: List<String> = emptyList(),
    val memberCount: Long = 0L,
    val participantUids: List<String> = emptyList(),
    val peerUid: String = "",
    val peerName: String = "",
    val peerPhotoUrl: String = "",
    val initiatorUid: String = "",
    val initiatorName: String = "",
    val initiatorPhotoUrl: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val messageType: String = "text",
    val text: String = "",
    val audioBase64: String = "",
    val audioDurationMs: Long = 0L,
    val publicChannel: Boolean = false,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val callType: String = "voice",
    val status: String = "ringing",
    val publicChannel: Boolean = false,
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String = "",
    val participantUids: List<String> = emptyList(),
    val activeParticipantUids: List<String> = emptyList(),
    val mutedUids: List<String> = emptyList(),
    val cameraOnUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val endedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String = "",
    val caption: String = "",
    val imageBase64: String = "",
    val backgroundColorHex: String = "#D32F2F",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Shot(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String = "",
    val caption: String = "",
    val videoUrl: String = "",
    val thumbnailBase64: String = "",
    val soundLabel: String = "",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShotComment(
    @DocumentId val id: String = "",
    val shotId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class TrueAiMode {
    ASK,
    GENERATE_IMAGE,
    EDIT_IMAGE
}

data class TrueAiChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val text: String,
    val modeLabel: String = "",
    val attachedBitmap: Bitmap? = null,
    val generatedBitmap: Bitmap? = null,
    val streaming: Boolean = false,
    val errorMessage: String? = null
)

data class AppSettings(
    val darkTheme: Boolean = false,
    val autoPlayShots: Boolean = true,
    val muteShotsByDefault: Boolean = false,
    val notifyLikesComments: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyChatMessages: Boolean = true,
    val defaultPostAudience: String = "public",
    val showStoriesStrip: Boolean = true,
    val compactPostCards: Boolean = false,
    val showTranslateOnPosts: Boolean = true,
    val languageCode: String = "en",
    val languageName: String = "English"
)
