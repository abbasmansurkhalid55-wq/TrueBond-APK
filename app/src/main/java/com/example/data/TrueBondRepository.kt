package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TrueBondRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw (firestoreError ?: error)
    }

    suspend fun ensureUserProfileSynced(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            if (!existing.exists()) {
                val rawName = user.displayName?.trim().orEmpty().ifBlank { "TrueBond Member" }.take(60)
                val emailPrefix = user.email?.substringBefore("@")?.lowercase()
                    ?.replace(Regex("[^a-z0-9_]"), "")
                    .orEmpty()
                val baseHandle = if (emailPrefix.length >= 2) emailPrefix else "member"
                val handle = "@${baseHandle.take(24)}"
                val photo = user.photoUrl?.toString()?.trim().orEmpty().take(500)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", rawName)
                    put("handle", handle)
                    put("bio", "Alaka Ta Gaskiya · Building real connections on TrueBond")
                    if (photo.isNotBlank()) put("photoUrl", photo)
                    put("discoverable", true)
                    put("postsCount", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureCommunityLoungeExists(): Result<Unit> {
        val path = "chats/$COMMUNITY_LOUNGE_ID"
        return try {
            requireUserId()
            val ref = db.collection("chats").document(COMMUNITY_LOUNGE_ID)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "title" to "TrueBond Lounge",
                    "chatType" to "community",
                    "publicChannel" to true,
                    "participantUids" to emptyList<String>(),
                    "lastMessageText" to "Alaka Ta Gaskiya — Say hello to the TrueBond community!",
                    "lastMessageSenderName" to "TrueBond",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeFeedPosts(currentUserId: String): Flow<List<Post>> = flow {
        val path = "posts"
        val publicFlow = db.collection("posts")
            .whereEqualTo("visibility", "public")
            .snapshots()
            .map { it.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val audienceFlow = db.collection("posts")
            .whereArrayContains("audienceUids", currentUserId)
            .snapshots()
            .map { it.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val ownFlow = db.collection("posts")
            .whereEqualTo("authorId", currentUserId)
            .snapshots()
            .map { it.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(publicFlow, audienceFlow, ownFlow) { publicPosts, audiencePosts, ownPosts ->
                (publicPosts + audiencePosts + ownPosts)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }.catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeUserPosts(userId: String): Flow<List<Post>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("authorId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/liked_posts"
        emitAll(
            db.collection("users").document(userId).collection("liked_posts")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeDiscoverableUsers(currentUserId: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observePostComments(post: Post, currentUserId: String): Flow<List<Comment>> = flow {
        val path = "posts/${post.id}/comments"
        val baseCollection = db.collection("posts").document(post.id).collection("comments")
        val query = when {
            post.visibility == "public" -> baseCollection.whereEqualTo("visibility", "public")
            currentUserId in post.audienceUids -> baseCollection.whereArrayContains("audienceUids", currentUserId)
            else -> baseCollection.whereEqualTo("authorId", currentUserId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeCommunityChats(currentUserId: String): Flow<List<ChatRoom>> = flow {
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereEqualTo("publicChannel", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeDirectChats(userId: String): Flow<List<ChatRoom>> = flow {
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeMessages(chatId: String, publicChannel: Boolean, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        val query = if (publicChannel) {
            db.collection("chats").document(chatId).collection("messages")
                .whereEqualTo("publicChannel", true)
        } else {
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", currentUserId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeUserCalls(currentUserId: String): Flow<List<CallSession>> = flow {
        val path = "calls"
        val memberCallsFlow = db.collection("calls")
            .whereArrayContains("participantUids", currentUserId)
            .snapshots()
            .map { it.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val publicCallsFlow = db.collection("calls")
            .whereEqualTo("publicChannel", true)
            .snapshots()
            .map { it.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(memberCallsFlow, publicCallsFlow) { memberCalls, publicCalls ->
                (memberCalls + publicCalls)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }.catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
        val path = "friendships"
        emitAll(
            db.collection("friendships")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeStories(currentUserId: String): Flow<List<Story>> = flow {
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeLikedStoryIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/liked_stories"
        emitAll(
            db.collection("users").document(userId).collection("liked_stories")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeShots(currentUserId: String): Flow<List<Shot>> = flow {
        val path = "shots"
        emitAll(
            db.collection("shots")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Shot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeLikedShotIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/liked_shots"
        emitAll(
            db.collection("users").document(userId).collection("liked_shots")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeShotComments(shotId: String, currentUserId: String): Flow<List<ShotComment>> = flow {
        val path = "shots/$shotId/comments"
        emitAll(
            db.collection("shots").document(shotId).collection("comments")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ShotComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    suspend fun syncFriendUids(friendUids: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val path = "users/$uid"
        return try {
            val cleanFriends = friendUids.filter { it.isNotBlank() && it != uid }.distinct().take(500)
            db.collection("users").document(uid).update(
                mapOf(
                    "friendUids" to cleanFriends,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveAudienceUids(
        visibility: String,
        authorUid: String,
        directFriendUids: List<String>,
        knownProfiles: List<UserProfile>
    ): List<String> {
        if (visibility == "public" || visibility == "private") return emptyList()
        val cleanFriends = directFriendUids.filter { it.isNotBlank() }.distinct()
        if (visibility == "friends") {
            return (listOf(authorUid) + cleanFriends).distinct().take(1000)
        }
        // friends_of_friends: combine direct friends + each friend's friendUids
        val profileMap = knownProfiles.associateBy { it.userId }
        val fof = mutableSetOf(authorUid)
        fof.addAll(cleanFriends)
        for (friendUid in cleanFriends) {
            val cached = profileMap[friendUid]
            if (cached != null) {
                fof.addAll(cached.friendUids)
            } else {
                try {
                    val snap = db.collection("users").document(friendUid).get().await()
                    val remote = snap.toObject(UserProfile::class.java)
                    if (remote != null) {
                        fof.addAll(remote.friendUids)
                    }
                } catch (_: Exception) {
                    // Skip non-discoverable profile lookup failure gracefully
                }
            }
        }
        return fof.filter { it.isNotBlank() }.distinct().take(1000)
    }

    suspend fun createPost(
        content: String,
        tag: String?,
        imageBase64: String?,
        visibility: String,
        audienceUids: List<String>,
        authorProfile: UserProfile?
    ): Result<Unit> {
        var path = "posts"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val trimmedContent = content.trim()
            require(trimmedContent.isNotEmpty() && trimmedContent.length <= 1000) {
                "Post content must be between 1 and 1000 characters"
            }

            if (authorProfile == null) {
                ensureUserProfileSynced(user).getOrThrow()
            }

            val normalizedVisibility = when (visibility) {
                "friends", "friends_of_friends", "private" -> visibility
                else -> "public"
            }
            val finalAudienceUids = when (normalizedVisibility) {
                "friends", "friends_of_friends" -> (audienceUids + uid).distinct().take(1000)
                else -> emptyList()
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorHandle = (authorProfile?.handle?.takeIf { it.length >= 2 }
                ?: "@member").take(32)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)
            val cleanTag = tag?.trim()?.take(30).orEmpty()
            val cleanImage = imageBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 }.orEmpty()

            val postRef = db.collection("posts").document()
            path = postRef.path
            val userRef = db.collection("users").document(uid)

            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName)
                put("authorHandle", authorHandle)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                put("content", trimmedContent)
                if (cleanTag.isNotBlank()) put("tag", cleanTag)
                if (cleanImage.isNotBlank()) put("imageBase64", cleanImage)
                put("visibility", normalizedVisibility)
                if (finalAudienceUids.isNotEmpty()) put("audienceUids", finalAudienceUids)
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(postRef, payload)
            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID required" }
            val postRef = db.collection("posts").document(postId)
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val currentPostsCount = userSnap.getLong("postsCount") ?: 0L

            val batch = db.batch()
            batch.delete(postRef)
            if (currentPostsCount > 0L) {
                batch.update(
                    userRef,
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID required" }
            val postRef = db.collection("posts").document(postId)
            val likedRef = db.collection("users").document(uid).collection("liked_posts").document(postId)

            val alreadyLiked = likedRef.get().await().exists()
            val batch = db.batch()
            if (alreadyLiked) {
                batch.delete(likedRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likedRef,
                    mapOf(
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        post: Post,
        text: String,
        authorProfile: UserProfile?
    ): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val trimmed = text.trim()
            require(post.id.isNotBlank()) { "Post ID required" }
            require(trimmed.isNotEmpty() && trimmed.length <= 500) {
                "Comment must be between 1 and 500 characters"
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val normalizedVis = when (post.visibility) {
                "friends", "friends_of_friends", "private" -> post.visibility
                else -> "public"
            }
            val commentAudience = when (normalizedVis) {
                "friends", "friends_of_friends" -> (post.audienceUids + post.authorId + uid).distinct().take(1000)
                else -> emptyList()
            }

            val payload = buildMap<String, Any> {
                put("postId", post.id)
                put("authorId", uid)
                put("authorName", authorName)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                put("text", trimmed)
                put("visibility", normalizedVis)
                if (commentAudience.isNotEmpty()) put("audienceUids", commentAudience)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val rawHandle = handle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_.]"), "")
            val cleanHandle = "@${rawHandle.ifBlank { "member" }.take(28)}"
            val cleanBio = bio.trim().take(200)

            db.collection("users").document(signedUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateDirectChat(currentUser: UserProfile, peer: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val sortedUids = listOf(uid, peer.userId).sorted()
        val chatId = "${sortedUids[0]}_${sortedUids[1]}"
        val path = "chats/$chatId"
        return try {
            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("title", peer.displayName.ifBlank { "Direct Message" }.take(80))
                    put("chatType", "dm")
                    put("publicChannel", false)
                    put("participantUids", sortedUids)
                    put("initiatorUid", uid)
                    put("initiatorName", currentUser.displayName.ifBlank { "Member" }.take(60))
                    if (currentUser.photoUrl.isNotBlank()) put("initiatorPhotoUrl", currentUser.photoUrl.take(500))
                    put("peerUid", peer.userId)
                    put("peerName", peer.displayName.ifBlank { "Member" }.take(60))
                    if (peer.photoUrl.isNotBlank()) put("peerPhotoUrl", peer.photoUrl.take(500))
                    put("lastMessageText", "Start your conversation on TrueBond")
                    put("lastMessageSenderName", currentUser.displayName.ifBlank { "Member" }.take(60))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                chatRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        description: String,
        creator: UserProfile,
        members: List<UserProfile>
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val uid = user.uid
        val cleanTitle = title.trim().take(80)
        val cleanDescription = description.trim().take(200)
        val participantUids = (listOf(uid) + members.map { it.userId })
            .filter { it.isNotBlank() }
            .distinct()
            .take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a group name"))
        }
        if (participantUids.size < 2) {
            return Result.failure(IllegalArgumentException("Select at least one member for the group"))
        }
        val creatorName = creator.displayName.ifBlank { user.displayName ?: "TrueBond Member" }.take(60)
        val chatRef = db.collection("chats").document()
        val path = chatRef.path
        return try {
            val payload = buildMap<String, Any> {
                put("title", cleanTitle)
                if (cleanDescription.isNotBlank()) put("description", cleanDescription)
                put("chatType", "group")
                put("publicChannel", false)
                put("createdBy", uid)
                put("adminUids", listOf(uid))
                put("memberCount", participantUids.size.toLong())
                put("participantUids", participantUids)
                put("lastMessageText", "Group created by ${creatorName.substringBefore(" ")}".take(500))
                put("lastMessageSenderName", creatorName)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            chatRef.set(payload).await()
            Result.success(chatRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(
        chatRoom: ChatRoom,
        newMemberUids: List<String>,
        actorName: String
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUserId()
            require(chatRoom.chatType == "group") { "Members can only be added to group chats" }
            require(uid in chatRoom.adminUids) { "Only group admins can add members" }
            val updatedParticipants = (chatRoom.participantUids + newMemberUids)
                .filter { it.isNotBlank() }
                .distinct()
                .take(100)
            require(updatedParticipants.size > chatRoom.participantUids.size) {
                "Select at least one new member to add"
            }
            val addedCount = updatedParticipants.size - chatRoom.participantUids.size
            val cleanActor = actorName.ifBlank { "Admin" }.take(60)
            db.collection("chats").document(chatRoom.id).update(
                mapOf(
                    "participantUids" to updatedParticipants,
                    "memberCount" to updatedParticipants.size.toLong(),
                    "lastMessageText" to "${cleanActor.substringBefore(" ")} added $addedCount member${if (addedCount == 1) "" else "s"}".take(500),
                    "lastMessageSenderName" to cleanActor,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroupChat(
        chatRoom: ChatRoom,
        leaverName: String
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUserId()
            require(chatRoom.chatType == "group") { "Not a group chat" }
            require(uid in chatRoom.participantUids) { "You are not a member of this group" }
            val updatedParticipants = chatRoom.participantUids.filter { it != uid }
            require(updatedParticipants.isNotEmpty()) {
                "You are the last member in this group."
            }
            val updatedAdmins = chatRoom.adminUids
                .filter { it != uid }
                .ifEmpty { listOf(updatedParticipants.first()) }
            val cleanActor = leaverName.ifBlank { "Member" }.take(60)
            db.collection("chats").document(chatRoom.id).update(
                mapOf(
                    "participantUids" to updatedParticipants,
                    "adminUids" to updatedAdmins,
                    "memberCount" to updatedParticipants.size.toLong(),
                    "lastMessageText" to "${cleanActor.substringBefore(" ")} left the group".take(500),
                    "lastMessageSenderName" to cleanActor,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatRoom: ChatRoom,
        text: String,
        senderProfile: UserProfile?
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val trimmed = text.trim()
            require(chatRoom.id.isNotBlank()) { "Chat room ID required" }
            require(trimmed.isNotEmpty() && trimmed.length <= 1000) {
                "Message must be between 1 and 1000 characters"
            }

            val senderName = (senderProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val senderPhoto = (senderProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val chatRef = db.collection("chats").document(chatRoom.id)
            val latestChatSnap = chatRef.get().await()
            val latestPublic = latestChatSnap.getBoolean("publicChannel") ?: chatRoom.publicChannel
            val latestParticipants = (latestChatSnap.get("participantUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: chatRoom.participantUids

            val msgRef = chatRef.collection("messages").document()

            val msgPayload = buildMap<String, Any> {
                put("chatId", chatRoom.id)
                put("senderId", uid)
                put("senderName", senderName)
                if (senderPhoto.isNotBlank()) put("senderPhotoUrl", senderPhoto)
                put("messageType", "text")
                put("text", trimmed)
                put("publicChannel", latestPublic)
                put("participantUids", latestParticipants)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to trimmed.take(500),
                    "lastMessageSenderName" to senderName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendVoiceMessage(
        chatRoom: ChatRoom,
        audioBase64: String,
        durationMs: Long,
        senderProfile: UserProfile?
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            require(chatRoom.id.isNotBlank()) { "Chat room ID required" }
            require(audioBase64.isNotBlank() && audioBase64.length <= 450_000) {
                "Voice message exceeds maximum length"
            }

            val senderName = (senderProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val senderPhoto = (senderProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val chatRef = db.collection("chats").document(chatRoom.id)
            val latestChatSnap = chatRef.get().await()
            val latestPublic = latestChatSnap.getBoolean("publicChannel") ?: chatRoom.publicChannel
            val latestParticipants = (latestChatSnap.get("participantUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: chatRoom.participantUids

            val msgRef = chatRef.collection("messages").document()
            val cleanDuration = durationMs.coerceIn(0L, 180_000L)
            val labelText = "Voice message (${formatDurationSeconds(cleanDuration)})"

            val msgPayload = buildMap<String, Any> {
                put("chatId", chatRoom.id)
                put("senderId", uid)
                put("senderName", senderName)
                if (senderPhoto.isNotBlank()) put("senderPhotoUrl", senderPhoto)
                put("messageType", "voice")
                put("text", labelText)
                put("audioBase64", audioBase64)
                put("audioDurationMs", cleanDuration)
                put("publicChannel", latestPublic)
                put("participantUids", latestParticipants)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to labelText,
                    "lastMessageSenderName" to senderName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendCallLogMessage(
        chatRoom: ChatRoom,
        summaryText: String,
        senderProfile: UserProfile?
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val trimmed = summaryText.trim().take(1000)
            require(chatRoom.id.isNotBlank() && trimmed.isNotEmpty()) { "Invalid call log" }

            val senderName = (senderProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val senderPhoto = (senderProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val chatRef = db.collection("chats").document(chatRoom.id)
            val latestChatSnap = chatRef.get().await()
            val latestPublic = latestChatSnap.getBoolean("publicChannel") ?: chatRoom.publicChannel
            val latestParticipants = (latestChatSnap.get("participantUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: chatRoom.participantUids

            val msgRef = chatRef.collection("messages").document()
            val msgPayload = buildMap<String, Any> {
                put("chatId", chatRoom.id)
                put("senderId", uid)
                put("senderName", senderName)
                if (senderPhoto.isNotBlank()) put("senderPhotoUrl", senderPhoto)
                put("messageType", "call_log")
                put("text", trimmed)
                put("publicChannel", latestPublic)
                put("participantUids", latestParticipants)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to trimmed.take(500),
                    "lastMessageSenderName" to senderName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sharePostToFeed(
        originalPost: Post,
        note: String,
        visibility: String,
        audienceUids: List<String>,
        authorProfile: UserProfile?
    ): Result<Unit> {
        var path = "posts"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            if (authorProfile == null) {
                ensureUserProfileSynced(user).getOrThrow()
            }

            val normalizedVisibility = when (visibility) {
                "friends", "friends_of_friends", "private" -> visibility
                else -> "public"
            }
            val finalAudienceUids = when (normalizedVisibility) {
                "friends", "friends_of_friends" -> (audienceUids + uid).distinct().take(1000)
                else -> emptyList()
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorHandle = (authorProfile?.handle?.takeIf { it.length >= 2 }
                ?: "@member").take(32)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val contentText = note.trim().ifBlank { "Shared a post on TrueBond" }.take(1000)
            val rootAuthorName = originalPost.sharedAuthorName.ifBlank { originalPost.authorName }.take(60)
            val rootAuthorHandle = originalPost.sharedAuthorHandle.ifBlank { originalPost.authorHandle }.take(32)
            val rootContent = originalPost.sharedContent.ifBlank { originalPost.content }.take(1000)
            val rootPostId = originalPost.sharedFromPostId.ifBlank { originalPost.id }.take(128)

            val newPostRef = db.collection("posts").document()
            path = newPostRef.path
            val originalPostRef = db.collection("posts").document(originalPost.id)
            val userRef = db.collection("users").document(uid)

            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName)
                put("authorHandle", authorHandle)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                put("content", contentText)
                put("tag", "Shared")
                put("sharedFromPostId", rootPostId)
                put("sharedAuthorName", rootAuthorName)
                put("sharedAuthorHandle", rootAuthorHandle)
                put("sharedContent", rootContent)
                put("visibility", normalizedVisibility)
                if (finalAudienceUids.isNotEmpty()) put("audienceUids", finalAudienceUids)
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(newPostRef, payload)
            batch.update(
                originalPostRef,
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sharePostToChat(
        originalPost: Post,
        chatRoom: ChatRoom,
        senderProfile: UserProfile?
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            require(chatRoom.id.isNotBlank()) { "Chat room required" }

            val senderName = (senderProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val senderPhoto = (senderProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val sharedText = buildString {
                append("Shared post by ${originalPost.authorName} (${originalPost.authorHandle}):\n")
                append("\"${originalPost.content.take(700)}\"")
            }.take(1000)

            val chatRef = db.collection("chats").document(chatRoom.id)
            val msgRef = chatRef.collection("messages").document()
            val originalPostRef = db.collection("posts").document(originalPost.id)

            val msgPayload = buildMap<String, Any> {
                put("chatId", chatRoom.id)
                put("senderId", uid)
                put("senderName", senderName)
                if (senderPhoto.isNotBlank()) put("senderPhotoUrl", senderPhoto)
                put("messageType", "text")
                put("text", sharedText)
                put("publicChannel", chatRoom.publicChannel)
                put("participantUids", chatRoom.participantUids)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to sharedText.take(500),
                    "lastMessageSenderName" to senderName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                originalPostRef,
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementPostShareCount(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID required" }
            db.collection("posts").document(postId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(
        currentUser: UserProfile,
        targetUser: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        require(targetUser.userId.isNotBlank() && targetUser.userId != uid) { "Invalid friend target" }
        val sortedUids = listOf(uid, targetUser.userId).sorted()
        val friendshipId = "${sortedUids[0]}_${sortedUids[1]}"
        val path = "friendships/$friendshipId"
        return try {
            val docRef = db.collection("friendships").document(friendshipId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val reqPhoto = currentUser.photoUrl.trim().take(500)
                val recPhoto = targetUser.photoUrl.trim().take(500)
                val payload = buildMap<String, Any> {
                    put("participantUids", sortedUids)
                    put("requesterId", uid)
                    put("requesterName", currentUser.displayName.ifBlank { "TrueBond Member" }.take(60))
                    put("requesterHandle", currentUser.handle.ifBlank { "@member" }.take(32))
                    if (reqPhoto.isNotBlank()) put("requesterPhotoUrl", reqPhoto)
                    put("receiverId", targetUser.userId)
                    put("receiverName", targetUser.displayName.ifBlank { "TrueBond Member" }.take(60))
                    put("receiverHandle", targetUser.handle.ifBlank { "@member" }.take(32))
                    if (recPhoto.isNotBlank()) put("receiverPhotoUrl", recPhoto)
                    put("status", "pending")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmFriendRequest(friendshipId: String): Result<Unit> {
        val path = "friendships/$friendshipId"
        return try {
            requireUserId()
            require(friendshipId.isNotBlank()) { "Friendship ID required" }
            db.collection("friendships").document(friendshipId).update(
                mapOf(
                    "status" to "accepted",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(friendshipId: String): Result<Unit> {
        val path = "friendships/$friendshipId"
        return try {
            requireUserId()
            require(friendshipId.isNotBlank()) { "Friendship ID required" }
            db.collection("friendships").document(friendshipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDiscoverable(discoverable: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            db.collection("users").document(signedUid).update(
                mapOf(
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        caption: String,
        imageBase64: String?,
        backgroundColorHex: String,
        authorProfile: UserProfile?
    ): Result<Unit> {
        var path = "stories"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val cleanCaption = caption.trim().take(280)
            val cleanImage = imageBase64?.takeIf { it.isNotBlank() && it.length <= 300_000 }.orEmpty()
            require(cleanCaption.isNotEmpty() || cleanImage.isNotEmpty()) {
                "Add a photo or caption to your story"
            }

            if (authorProfile == null) {
                ensureUserProfileSynced(user).getOrThrow()
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorHandle = (authorProfile?.handle?.takeIf { it.length >= 2 }
                ?: "@member").take(32)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val storyRef = db.collection("stories").document()
            path = storyRef.path
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName)
                put("authorHandle", authorHandle)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                if (cleanCaption.isNotBlank()) put("caption", cleanCaption)
                if (cleanImage.isNotBlank()) put("imageBase64", cleanImage)
                put("backgroundColorHex", backgroundColorHex.take(16).ifBlank { "#D32F2F" })
                put("visibility", "public")
                put("likesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
            }
            storyRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStoryLike(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID required" }
            val storyRef = db.collection("stories").document(storyId)
            val likedRef = db.collection("users").document(uid).collection("liked_stories").document(storyId)

            val alreadyLiked = likedRef.get().await().exists()
            val batch = db.batch()
            if (alreadyLiked) {
                batch.delete(likedRef)
                batch.update(storyRef, mapOf("likesCount" to FieldValue.increment(-1L)))
            } else {
                batch.set(
                    likedRef,
                    mapOf("storyId" to storyId, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(storyRef, mapOf("likesCount" to FieldValue.increment(1L)))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            require(storyId.isNotBlank()) { "Story ID required" }
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createShot(
        caption: String,
        videoUrl: String,
        thumbnailBase64: String,
        soundLabel: String,
        authorProfile: UserProfile?
    ): Result<Unit> {
        var path = "shots"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val cleanCaption = caption.trim().take(500)
            val cleanUrl = videoUrl.trim().take(1000)
            require(cleanCaption.isNotEmpty()) { "Add a caption for your Shot" }
            require(cleanUrl.isNotEmpty()) { "Select a video or provide a video URL" }

            if (authorProfile == null) {
                ensureUserProfileSynced(user).getOrThrow()
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorHandle = (authorProfile?.handle?.takeIf { it.length >= 2 }
                ?: "@member").take(32)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)
            val cleanThumb = thumbnailBase64.takeIf { it.isNotBlank() && it.length <= 300_000 }.orEmpty()
            val cleanSound = soundLabel.trim().ifBlank { "Original Sound · $authorHandle" }.take(80)

            val shotRef = db.collection("shots").document()
            path = shotRef.path
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName)
                put("authorHandle", authorHandle)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                put("caption", cleanCaption)
                put("videoUrl", cleanUrl)
                if (cleanThumb.isNotBlank()) put("thumbnailBase64", cleanThumb)
                put("soundLabel", cleanSound)
                put("visibility", "public")
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            shotRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleShotLike(shotId: String): Result<Unit> {
        val path = "shots/$shotId"
        return try {
            val uid = requireUserId()
            require(shotId.isNotBlank()) { "Shot ID required" }
            val shotRef = db.collection("shots").document(shotId)
            val likedRef = db.collection("users").document(uid).collection("liked_shots").document(shotId)

            val alreadyLiked = likedRef.get().await().exists()
            val batch = db.batch()
            if (alreadyLiked) {
                batch.delete(likedRef)
                batch.update(
                    shotRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likedRef,
                    mapOf("shotId" to shotId, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    shotRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addShotComment(
        shotId: String,
        shotVisibility: String,
        text: String,
        authorProfile: UserProfile?
    ): Result<Unit> {
        val path = "shots/$shotId/comments"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            val trimmed = text.trim()
            require(shotId.isNotBlank()) { "Shot ID required" }
            require(trimmed.isNotEmpty() && trimmed.length <= 500) {
                "Comment must be between 1 and 500 characters"
            }

            val authorName = (authorProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val authorPhoto = (authorProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val shotRef = db.collection("shots").document(shotId)
            val commentRef = shotRef.collection("comments").document()
            val payload = buildMap<String, Any> {
                put("shotId", shotId)
                put("authorId", uid)
                put("authorName", authorName)
                if (authorPhoto.isNotBlank()) put("authorPhotoUrl", authorPhoto)
                put("text", trimmed)
                put("visibility", if (shotVisibility == "private") "private" else "public")
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                shotRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementShotShareCount(shotId: String): Result<Unit> {
        val path = "shots/$shotId"
        return try {
            requireUserId()
            require(shotId.isNotBlank()) { "Shot ID required" }
            db.collection("shots").document(shotId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShot(shotId: String): Result<Unit> {
        val path = "shots/$shotId"
        return try {
            requireUserId()
            require(shotId.isNotBlank()) { "Shot ID required" }
            db.collection("shots").document(shotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun startCall(
        chatRoom: ChatRoom,
        callType: String,
        displayTitle: String,
        callerProfile: UserProfile?
    ): Result<CallSession> {
        var path = "calls"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required")
            val uid = user.uid
            require(chatRoom.id.isNotBlank()) { "Chat room ID required" }
            val normalizedType = if (callType == "video") "video" else "voice"
            val callerName = (callerProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "TrueBond Member").take(60)
            val callerPhoto = (callerProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString().orEmpty()).take(500)

            val chatRef = db.collection("chats").document(chatRoom.id)
            val latestChatSnap = chatRef.get().await()
            val isPublic = latestChatSnap.getBoolean("publicChannel") ?: chatRoom.publicChannel
            val latestParticipants = (latestChatSnap.get("participantUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: chatRoom.participantUids
            val finalParticipants = if (isPublic) {
                listOf(uid)
            } else {
                (latestParticipants + uid).filter { it.isNotBlank() }.distinct().take(100)
            }
            val initialStatus = if (isPublic) "active" else "ringing"
            val cameraOn = if (normalizedType == "video") listOf(uid) else emptyList()
            val cleanTitle = displayTitle.trim().ifBlank { chatRoom.title.ifBlank { "TrueBond Call" } }.take(80)

            val callRef = db.collection("calls").document()
            path = callRef.path

            val payload = buildMap<String, Any> {
                put("chatId", chatRoom.id)
                put("chatTitle", cleanTitle)
                put("callType", normalizedType)
                put("status", initialStatus)
                put("publicChannel", isPublic)
                put("callerId", uid)
                put("callerName", callerName)
                if (callerPhoto.isNotBlank()) put("callerPhotoUrl", callerPhoto)
                put("participantUids", finalParticipants)
                put("activeParticipantUids", listOf(uid))
                put("mutedUids", emptyList<String>())
                put("cameraOnUids", cameraOn)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            callRef.set(payload).await()

            Result.success(
                CallSession(
                    id = callRef.id,
                    chatId = chatRoom.id,
                    chatTitle = cleanTitle,
                    callType = normalizedType,
                    status = initialStatus,
                    publicChannel = isPublic,
                    callerId = uid,
                    callerName = callerName,
                    callerPhotoUrl = callerPhoto,
                    participantUids = finalParticipants,
                    activeParticipantUids = listOf(uid),
                    mutedUids = emptyList(),
                    cameraOnUids = cameraOn
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerOrJoinCall(
        callId: String,
        cameraEnabled: Boolean
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank()) { "Call ID required" }
            val callRef = db.collection("calls").document(callId)
            val snap = callRef.get().await()
            val remote = snap.toObject(CallSession::class.java)
                ?: throw IllegalStateException("Call session no longer exists.")
            if (remote.status == "ended") {
                throw IllegalStateException("This call has already ended.")
            }

            val updatedActive = (remote.activeParticipantUids + uid).distinct().take(100)
            val updatedCamera = if (cameraEnabled) {
                (remote.cameraOnUids + uid).distinct().take(100)
            } else {
                remote.cameraOnUids.filter { it != uid }
            }

            callRef.update(
                mapOf(
                    "status" to "active",
                    "activeParticipantUids" to updatedActive,
                    "cameraOnUids" to updatedCamera,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallMedia(
        callId: String,
        isMuted: Boolean,
        cameraOn: Boolean
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank()) { "Call ID required" }
            val callRef = db.collection("calls").document(callId)
            val snap = callRef.get().await()
            val remote = snap.toObject(CallSession::class.java)
                ?: return Result.success(Unit)
            if (remote.status == "ended") return Result.success(Unit)

            val updatedMuted = if (isMuted) {
                (remote.mutedUids + uid).distinct().take(100)
            } else {
                remote.mutedUids.filter { it != uid }
            }
            val updatedCamera = if (cameraOn) {
                (remote.cameraOnUids + uid).distinct().take(100)
            } else {
                remote.cameraOnUids.filter { it != uid }
            }

            callRef.update(
                mapOf(
                    "mutedUids" to updatedMuted,
                    "cameraOnUids" to updatedCamera,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endOrLeaveCall(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank()) { "Call ID required" }
            val callRef = db.collection("calls").document(callId)
            val snap = callRef.get().await()
            val remote = snap.toObject(CallSession::class.java)
                ?: return Result.success(Unit)
            if (remote.status == "ended") return Result.success(Unit)

            val remainingActive = remote.activeParticipantUids.filter { it != uid }
            val remainingMuted = remote.mutedUids.filter { it != uid }
            val remainingCam = remote.cameraOnUids.filter { it != uid }

            val shouldEndCall = remainingActive.isEmpty() ||
                (!remote.publicChannel && remote.participantUids.size <= 2) ||
                (remote.status == "ringing" && remote.callerId == uid)

            if (shouldEndCall) {
                callRef.update(
                    mapOf(
                        "status" to "ended",
                        "activeParticipantUids" to emptyList<String>(),
                        "mutedUids" to emptyList<String>(),
                        "cameraOnUids" to emptyList<String>(),
                        "endedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                callRef.update(
                    mapOf(
                        "activeParticipantUids" to remainingActive,
                        "mutedUids" to remainingMuted,
                        "cameraOnUids" to remainingCam,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COMMUNITY_LOUNGE_ID = "community_lounge"
    }
}
