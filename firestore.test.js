const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("users").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("publicChannel", "==", true).get());
  await assertFails(
    unauthDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "@alice",
      content: "Unauthorized post",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profiles: owner can create/update; cross-user mutation & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Amina",
      handle: "@alice",
      bio: "Alaka Ta Gaskiya",
      discoverable: true,
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field rejected (Shadow Update Test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot update Alice's profile
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Discoverable query succeeds, unfiltered users list query fails
  await assertSucceeds(aliceDb.collection("users").where("discoverable", "==", true).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Posts & atomic likes & comments: Kotlin-aligned payloads, queries, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);

  // Alice creates a public post (NO @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      content: "Hello TrueBond community!",
      tag: "Moment",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId 'id' field inside document body
  await assertFails(
    aliceDb.collection("posts").doc("post_2").set({
      id: "post_2",
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      content: "Should fail",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered public feed query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());

  // Bob cannot edit Alice's post content
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      content: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Standalone likesCount bump without atomic liked_posts write fails (existsAfter guard)
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic batch like by Bob succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("liked_posts").doc("post_1"),
    { postId: "post_1", createdAt: new Date(Date.now() - 1000) }
  );
  likeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Atomic batch unlike by Bob succeeds
  const unlikeBatch = bobDb.batch();
  unlikeBatch.delete(
    bobDb.collection("users").doc(BOB_UID).collection("liked_posts").doc("post_1")
  );
  unlikeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 0,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(unlikeBatch.commit());

  // Comment creation & filtered query
  await assertSucceeds(
    bobDb
      .collection("posts")
      .doc("post_1")
      .collection("comments")
      .doc("c_1")
      .set({
        postId: "post_1",
        authorId: BOB_UID,
        authorName: "Bob Bello",
        text: "Welcome to TrueBond!",
        visibility: "public",
        createdAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("posts")
      .doc("post_1")
      .collection("comments")
      .where("visibility", "==", "public")
      .get()
  );
});

test("Chats & messages: DM isolation and community lounge access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 10000);

  // Checking existence of non-existent community_lounge must succeed before create
  const loungeRef = aliceDb.collection("chats").doc("community_lounge");
  const loungeSnap = await assertSucceeds(loungeRef.get());
  if (!loungeSnap.exists) {
    await assertSucceeds(
      loungeRef.set({
        title: "TrueBond Lounge",
        chatType: "community",
        publicChannel: true,
        participantUids: [],
        lastMessageText: "Alaka Ta Gaskiya — Say hello to the TrueBond community!",
        lastMessageSenderName: "TrueBond",
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  const dmChatId = "alice_123_bob_456";
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmChatId).set({
      title: "Direct Message",
      chatType: "dm",
      publicChannel: false,
      participantUids: [ALICE_UID, BOB_UID],
      initiatorUid: ALICE_UID,
      initiatorName: "Alice",
      peerUid: BOB_UID,
      peerName: "Bob",
      lastMessageText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice and Bob can query their DMs; Charlie cannot read Alice-Bob DM or messages
  await assertSucceeds(
    bobDb.collection("chats").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("chats").doc(dmChatId).get());

  // Send DM message from Alice
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(dmChatId)
      .collection("messages")
      .doc("m_1")
      .set({
        chatId: dmChatId,
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Sannu Bob!",
        publicChannel: false,
        participantUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Charlie cannot read Alice-Bob DM messages (direct get, unfiltered list, or Alice-filtered query)
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(dmChatId)
      .collection("messages")
      .doc("m_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(dmChatId)
      .collection("messages")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(dmChatId)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(dmChatId)
      .collection("messages")
      .doc("m_2")
      .set({
        chatId: dmChatId,
        senderId: CHARLIE_UID,
        senderName: "Charlie",
        text: "Intruding!",
        publicChannel: false,
        participantUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 500),
      })
  );

  // Community lounge works for all signed-in members
  await assertSucceeds(charlieDb.collection("chats").where("publicChannel", "==", true).get());
  await assertSucceeds(
    charlieDb
      .collection("chats")
      .doc("community_lounge")
      .collection("messages")
      .doc("m_pub_1")
      .set({
        chatId: "community_lounge",
        senderId: CHARLIE_UID,
        senderName: "Charlie",
        text: "Hello everyone!",
        publicChannel: true,
        participantUids: [],
        createdAt: new Date(Date.now() - 500),
      })
  );
});

test("Friendships: Add Friend, Confirm Friend only by receiver, and privacy isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 10000);
  const friendshipId = "alice_123_bob_456";

  // Checking non-existent friendship before sending request succeeds
  const reqSnap = await assertSucceeds(aliceDb.collection("friendships").doc(friendshipId).get());
  if (!reqSnap.exists) {
    await assertSucceeds(
      aliceDb.collection("friendships").doc(friendshipId).set({
        participantUids: [ALICE_UID, BOB_UID],
        requesterId: ALICE_UID,
        requesterName: "Alice Amina",
        requesterHandle: "@alice",
        receiverId: BOB_UID,
        receiverName: "Bob Bello",
        receiverHandle: "@bob",
        status: "pending",
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  // Requester (Alice) CANNOT confirm her own outgoing request
  await assertFails(
    aliceDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Third party (Charlie) CANNOT read or confirm Alice-Bob request
  await assertFails(charlieDb.collection("friendships").doc(friendshipId).get());
  await assertFails(
    charlieDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Receiver (Bob) CAN list and confirm the friend request
  await assertSucceeds(
    bobDb.collection("friendships").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal lock: once accepted, status cannot be flipped back to pending
  await assertFails(
    bobDb.collection("friendships").doc(friendshipId).update({
      status: "pending",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Posts share: reshare post and increment sharesCount (including legacy posts without sharesCount)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("legacy_post").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      content: "Original post on TrueBond",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob shares legacy_post to his feed and increments sharesCount from missing -> 1
  const batch = bobDb.batch();
  batch.set(bobDb.collection("posts").doc("reshare_1"), {
    authorId: BOB_UID,
    authorName: "Bob Bello",
    authorHandle: "@bob",
    content: "Check this out!",
    sharedFromPostId: "legacy_post",
    sharedAuthorName: "Alice Amina",
    sharedAuthorHandle: "@alice",
    sharedContent: "Original post on TrueBond",
    visibility: "public",
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  batch.update(bobDb.collection("posts").doc("legacy_post"), {
    sharesCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batch.commit());

  // Second share increments sharesCount from 1 -> 2
  await assertSucceeds(
    aliceDb.collection("posts").doc("legacy_post").update({
      sharesCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Arbitrary jump from 2 -> 10 is rejected
  await assertFails(
    bobDb.collection("posts").doc("legacy_post").update({
      sharesCount: 10,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Stories: create, atomic like, and author-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      caption: "Morning coffee in Abuja!",
      backgroundColorHex: "#D32F2F",
      visibility: "public",
      likesCount: 0,
      createdAt: now,
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("stories").get());

  // Standalone like without liked_stories fails
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({ likesCount: 1 })
  );

  // Atomic like succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("liked_stories").doc("story_1"),
    { storyId: "story_1", createdAt: new Date(Date.now() - 1000) }
  );
  likeBatch.update(bobDb.collection("stories").doc("story_1"), { likesCount: 1 });
  await assertSucceeds(likeBatch.commit());

  // Bob cannot delete Alice's story; Alice can
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});

test("Shots: create short video, atomic like, comment, share, and author-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("shots").doc("shot_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      caption: "Sunset vibes on TrueBond Shots!",
      videoUrl: "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
      soundLabel: "Original Sound · @alice",
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("shots").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("shots").get());

  // Atomic like by Bob
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("liked_shots").doc("shot_1"),
    { shotId: "shot_1", createdAt: new Date(Date.now() - 1000) }
  );
  likeBatch.update(bobDb.collection("shots").doc("shot_1"), {
    likesCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Comment + increment commentsCount
  const commentBatch = bobDb.batch();
  commentBatch.set(
    bobDb.collection("shots").doc("shot_1").collection("comments").doc("sc_1"),
    {
      shotId: "shot_1",
      authorId: BOB_UID,
      authorName: "Bob Bello",
      text: "Great shot!",
      visibility: "public",
      createdAt: new Date(Date.now() - 500),
    }
  );
  commentBatch.update(bobDb.collection("shots").doc("shot_1"), {
    commentsCount: 1,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(commentBatch.commit());

  // Share increment
  await assertSucceeds(
    bobDb.collection("shots").doc("shot_1").update({
      sharesCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Only author can delete
  await assertFails(bobDb.collection("shots").doc("shot_1").delete());
  await assertSucceeds(aliceDb.collection("shots").doc("shot_1").delete());
});

test("Posts audience: Friends and Friends-of-Friends isolation + comment permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 10000);

  // Alice creates a Friends-only post visible to Alice and Bob (not Charlie)
  await assertSucceeds(
    aliceDb.collection("posts").doc("friends_post").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      content: "Only for my TrueBond friends!",
      visibility: "friends",
      audienceUids: [ALICE_UID, BOB_UID],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query audienceUids and read/comment; Charlie cannot get or comment
  await assertSucceeds(
    bobDb.collection("posts").where("audienceUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(bobDb.collection("posts").doc("friends_post").get());
  await assertFails(charlieDb.collection("posts").doc("friends_post").get());

  await assertSucceeds(
    bobDb.collection("posts").doc("friends_post").collection("comments").doc("fc_1").set({
      postId: "friends_post",
      authorId: BOB_UID,
      authorName: "Bob Bello",
      text: "Glad to see this!",
      visibility: "friends",
      audienceUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    charlieDb.collection("posts").doc("friends_post").collection("comments").doc("fc_2").set({
      postId: "friends_post",
      authorId: CHARLIE_UID,
      authorName: "Charlie",
      text: "Should be blocked",
      visibility: "friends",
      audienceUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Alice creates a Friends-of-Friends post including Charlie via audienceUids
  await assertSucceeds(
    aliceDb.collection("posts").doc("fof_post").set({
      authorId: ALICE_UID,
      authorName: "Alice Amina",
      authorHandle: "@alice",
      content: "Friends & Friends of Friends update!",
      visibility: "friends_of_friends",
      audienceUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("posts").where("audienceUids", "array-contains", CHARLIE_UID).get()
  );
  await assertSucceeds(charlieDb.collection("posts").doc("fof_post").get());
});

test("Group chats & voice messages: multi-member rooms, voice note validation, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const daveDb = testEnv.authenticatedContext("dave_000").firestore();
  const now = new Date(Date.now() - 10000);
  const groupId = "group_friends_hangout";

  // Alice creates a 3-person group chat with Bob and Charlie
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).set({
      title: "TrueBond Family",
      description: "Daily check-ins and voice notes",
      chatType: "group",
      publicChannel: false,
      createdBy: ALICE_UID,
      adminUids: [ALICE_UID],
      memberCount: 3,
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      lastMessageText: "Group created",
      lastMessageSenderName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Dave (non-member) cannot read the group or list its messages
  await assertFails(daveDb.collection("chats").doc(groupId).get());

  // Bob sends a voice message to the group
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .doc("voice_1")
      .set({
        chatId: groupId,
        senderId: BOB_UID,
        senderName: "Bob",
        messageType: "voice",
        text: "Voice message (0:08)",
        audioBase64: "AAAAIGZ0eXBtcDRh",
        audioDurationMs: 8000,
        publicChannel: false,
        participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Voice message missing audioBase64 must fail
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .doc("voice_invalid")
      .set({
        chatId: groupId,
        senderId: CHARLIE_UID,
        senderName: "Charlie",
        messageType: "voice",
        text: "Empty voice note",
        publicChannel: false,
        participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
        createdAt: new Date(Date.now() - 500),
      })
  );

  // Charlie reads group messages via participantUids filter; Dave fails to read voice_1, unfiltered list, or Alice query
  await assertSucceeds(
    charlieDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID)
      .get()
  );
  await assertFails(
    daveDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .doc("voice_1")
      .get()
  );
  await assertFails(
    daveDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .get()
  );
  await assertFails(
    daveDb
      .collection("chats")
      .doc(groupId)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );

  // Admin (Alice) updates group title and adds Dave; non-admin (Bob) cannot edit title
  await assertFails(
    bobDb.collection("chats").doc(groupId).update({
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).update({
      title: "TrueBond Extended",
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID, "dave_000"],
      memberCount: 4,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Voice & Video calls: ringing, answering, media state toggles, ending, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 10000);
  const callId = "call_12345";

  // Alice initiates a video call to Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      chatId: "alice_123_bob_456",
      chatTitle: "Bob",
      callType: "video",
      status: "ringing",
      publicChannel: false,
      callerId: ALICE_UID,
      callerName: "Alice Amina",
      participantUids: [ALICE_UID, BOB_UID],
      activeParticipantUids: [ALICE_UID],
      mutedUids: [],
      cameraOnUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob observes incoming call via participantUids query; Charlie cannot see it
  await assertSucceeds(
    bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("calls").doc(callId).get());

  // Bob answers video call and enables camera
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "active",
      activeParticipantUids: [ALICE_UID, BOB_UID],
      cameraOnUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice ends the call
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      status: "ended",
      activeParticipantUids: [],
      updatedAt: new Date(Date.now() - 500),
      endedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal lock: ended call cannot revert to active
  await assertFails(
    bobDb.collection("calls").doc(callId).update({
      status: "active",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

