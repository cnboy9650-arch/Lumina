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

function buildValidProfilePayload(userId, authUid, createdDate, updatedDate) {
  return {
    userId: userId,
    authUid: authUid,
    email: "alice@example.com",
    displayName: "Alice Vance",
    username: "alice_v",
    bio: "Minimalist photographer.",
    avatarBase64: "",
    passwordHash: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    onboardingStep: 3,
    privateAccount: false,
    messagePrivacy: "Everyone",
    activityStatusVisible: true,
    profileVisibility: "Public",
    notifyMessages: true,
    notifyFollowers: true,
    notifyLikes: true,
    notifyComments: true,
    notifyPush: true,
    notifyEmail: false,
    themeMode: "DARK",
    language: "English",
    mediaQuality: "HIGH",
    dataSaver: false,
    autoplayPref: "WIFI_ONLY",
    createdAt: createdDate,
    updatedAt: updatedDate,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildValidProfilePayload(ALICE_UID, ALICE_UID, now, now))
  );
  await assertFails(unauthDb.collection("posts").get());
  await assertFails(unauthDb.collection("follows").get());
});

test("User profile create, partial update, search list, and cross-user write protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildValidProfilePayload(ALICE_UID, ALICE_UID, created, created))
  );

  // Partial update by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M. Vance",
      bio: "Portrait & street photography.",
      updatedAt: updated,
    })
  );

  // Signed-in Bob CAN read/search Alice's profile
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("users").get());

  // Bob CANNOT modify Alice's profile
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked by Bob",
      updatedAt: updated,
    })
  );
});

test("Unique username reservation & hijack protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_v").set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      username: "alice_v",
      email: "alice@example.com",
      displayName: "Alice Vance",
      avatarBase64: "",
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("usernames").doc("alice_v").get());

  await assertFails(
    bobDb.collection("usernames").doc("alice_v").set({
      userId: BOB_UID,
      authUid: BOB_UID,
      username: "alice_v",
      email: "bob@example.com",
      displayName: "Bob",
      avatarBase64: "",
      updatedAt: now,
    })
  );
});

test("Public posts, real likes, real comments, and real follows (with self-follow prevention)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Alice publishes a real photo post
  const postRef = aliceDb.collection("posts").doc("post_101");
  await assertSucceeds(
    postRef.set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
      caption: "Morning light in the studio",
      hashtags: "#photography #minimal",
      locationTag: "Kyoto",
      taggedUsernames: "",
      aspectRatioLabel: "1:1",
      commentsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob likes Alice's post
  const likeId = `post_101_${BOB_UID}`;
  await assertSucceeds(
    bobDb.collection("post_likes").doc(likeId).set({
      postId: "post_101",
      userId: BOB_UID,
      authUid: BOB_UID,
      createdAt: updated,
    })
  );

  // Bob comments on Alice's post
  const commentRef = bobDb.collection("post_comments").doc("comment_1");
  await assertSucceeds(
    commentRef.set({
      postId: "post_101",
      userId: BOB_UID,
      authUid: BOB_UID,
      authorUsername: "bob_photo",
      authorDisplayName: "Bob Miller",
      authorAvatarBase64: "",
      text: "Great composition!",
      createdAt: updated,
    })
  );

  // Alice cannot delete Bob's comment; Bob can delete his own comment
  await assertFails(aliceDb.collection("post_comments").doc("comment_1").delete());
  await assertSucceeds(bobDb.collection("post_comments").doc("comment_1").delete());

  // Bob follows Alice
  const followId = `${BOB_UID}_${ALICE_UID}`;
  await assertSucceeds(
    bobDb.collection("follows").doc(followId).set({
      followerId: BOB_UID,
      followingId: ALICE_UID,
      authUid: BOB_UID,
      createdAt: updated,
    })
  );

  // Self-follow is strictly rejected by security rules
  const selfFollowId = `${BOB_UID}_${BOB_UID}`;
  await assertFails(
    bobDb.collection("follows").doc(selfFollowId).set({
      followerId: BOB_UID,
      followingId: BOB_UID,
      authUid: BOB_UID,
      createdAt: updated,
    })
  );
});

test("Real conversations, typing indicators, and messages between registered users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const convRef = aliceDb.collection("conversations").doc("conv_alice_bob");
  await assertSucceeds(
    convRef.set({
      userAId: ALICE_UID,
      userAUsername: "alice_v",
      userADisplayName: "Alice Vance",
      userAAvatarBase64: "",
      userATyping: false,
      userBId: BOB_UID,
      userBUsername: "bob_photo",
      userBDisplayName: "Bob Miller",
      userBAvatarBase64: "",
      userBTyping: false,
      lastMessageText: "Hello Bob!",
      lastSenderId: ALICE_UID,
      authUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob starts typing in the conversation (updates userBTyping boolean status)
  const bobConvRef = bobDb.collection("conversations").doc("conv_alice_bob");
  await assertSucceeds(
    bobConvRef.update({
      userBTyping: true,
      authUid: BOB_UID,
    })
  );

  // Reject non-boolean typing status
  await assertFails(
    bobConvRef.update({
      userBTyping: "typing_string_invalid",
      authUid: BOB_UID,
    })
  );

  // Bob stops typing
  await assertSucceeds(
    bobConvRef.update({
      userBTyping: false,
      authUid: BOB_UID,
    })
  );

  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      conversationId: "conv_alice_bob",
      senderId: ALICE_UID,
      authUid: ALICE_UID,
      text: "Hello Bob!",
      imageBase64: "",
      readByRecipient: false,
      createdAt: updated,
    })
  );

  // Sender cannot forge a pre-read receipt when creating a new message
  await assertFails(
    convRef.collection("messages").doc("msg_forged_read").set({
      conversationId: "conv_alice_bob",
      senderId: ALICE_UID,
      authUid: ALICE_UID,
      text: "Forged read receipt",
      imageBase64: "",
      readByRecipient: true,
      createdAt: updated,
    })
  );

  // Alice increments Bob's unread count and marks lastMessageRead = false
  await assertSucceeds(
    convRef.update({
      userBUnreadCount: 1,
      lastMessageRead: false,
      authUid: ALICE_UID,
      updatedAt: updated,
    })
  );

  // Bob marks Alice's message as read with readAt timestamp (read receipt)
  const bobMsgRef = bobConvRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    bobMsgRef.update({
      readByRecipient: true,
      readAt: updated,
    })
  );

  // Bob resets his unread counter and marks lastMessageRead = true
  await assertSucceeds(
    bobConvRef.update({
      userBUnreadCount: 0,
      lastMessageRead: true,
      authUid: BOB_UID,
    })
  );

  // Recipient CANNOT tamper with message text or senderId during read-receipt update
  await assertFails(
    bobMsgRef.update({
      readByRecipient: true,
      text: "Tampered message content",
    })
  );

  // Reject negative unread count
  await assertFails(
    bobConvRef.update({
      userBUnreadCount: -1,
      authUid: BOB_UID,
    })
  );
});

test("Private saved posts (bookmarks) are strictly isolated to the owning user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const saveId = `post_101_${ALICE_UID}`;
  const saveRef = aliceDb.collection("saved_posts").doc(saveId);

  // Alice can check if she has already saved the post before saving (resource == null)
  await assertSucceeds(saveRef.get());

  // Alice saves/bookmarks a post to her private collection
  await assertSucceeds(
    saveRef.set({
      postId: "post_101",
      userId: ALICE_UID,
      authUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Alice can read and list her own saved posts
  await assertSucceeds(saveRef.get());
  await assertSucceeds(
    aliceDb
      .collection("saved_posts")
      .where("userId", "==", ALICE_UID)
      .where("authUid", "==", ALICE_UID)
      .get()
  );

  // Bob CANNOT read, list, or delete Alice's private saved posts
  await assertFails(bobDb.collection("saved_posts").doc(saveId).get());
  await assertFails(
    bobDb
      .collection("saved_posts")
      .where("userId", "==", ALICE_UID)
      .get()
  );
  await assertFails(bobDb.collection("saved_posts").doc(saveId).delete());

  // Unauthenticated user CANNOT read or write saved posts
  await assertFails(unauthDb.collection("saved_posts").doc(saveId).get());

  // Alice can unsave (delete) her own bookmark
  await assertSucceeds(saveRef.delete());
});

test("User content reports are stored in /reports and strictly isolated per reporting user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const reportId = `post_101_${BOB_UID}`;
  const reportRef = bobDb.collection("reports").doc(reportId);

  // Bob submits a report flagging Alice's post
  await assertSucceeds(
    reportRef.set({
      postId: "post_101",
      postAuthorId: ALICE_UID,
      postAuthorUsername: "alice_v",
      reporterUserId: BOB_UID,
      reporterUsername: "bob_photo",
      authUid: BOB_UID,
      reason: "Inappropriate or offensive content",
      details: "Contains policy-violating imagery.",
      status: "PENDING",
      createdAt: now,
    })
  );

  // Bob can read and list his own submitted reports
  await assertSucceeds(reportRef.get());
  await assertSucceeds(
    bobDb
      .collection("reports")
      .where("authUid", "==", BOB_UID)
      .where("reporterUserId", "==", BOB_UID)
      .get()
  );

  // Alice CANNOT read or delete Bob's report
  await assertFails(aliceDb.collection("reports").doc(reportId).get());
  await assertFails(aliceDb.collection("reports").doc(reportId).delete());

  // Unauthenticated user CANNOT read or submit reports
  await assertFails(unauthDb.collection("reports").doc(reportId).get());
});

test("Collaboration and mention requests allow invite creation and recipient accept/decline", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const reqId = `post_101_${BOB_UID}`;
  const aliceReqRef = aliceDb.collection("collaboration_requests").doc(reqId);
  const bobReqRef = bobDb.collection("collaboration_requests").doc(reqId);

  // Alice invites Bob to collaborate on post_101
  await assertSucceeds(
    aliceReqRef.set({
      postId: "post_101",
      postImageBase64: "",
      postCaption: "Golden hour walk",
      fromUserId: ALICE_UID,
      fromUsername: "alice_v",
      fromDisplayName: "Alice Vance",
      fromAvatarBase64: "",
      toUserId: BOB_UID,
      toUsername: "bob_photo",
      toDisplayName: "Bob Miller",
      requestType: "COLLABORATION",
      status: "PENDING",
      authUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Self-invite is rejected
  await assertFails(
    aliceDb.collection("collaboration_requests").doc(`post_101_${ALICE_UID}`).set({
      postId: "post_101",
      postImageBase64: "",
      postCaption: "Golden hour walk",
      fromUserId: ALICE_UID,
      fromUsername: "alice_v",
      fromDisplayName: "Alice Vance",
      fromAvatarBase64: "",
      toUserId: ALICE_UID,
      toUsername: "alice_v",
      toDisplayName: "Alice Vance",
      requestType: "COLLABORATION",
      status: "PENDING",
      authUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can read and accept the collaboration request
  await assertSucceeds(bobReqRef.get());
  await assertSucceeds(
    bobReqRef.update({
      status: "ACCEPTED",
      authUid: BOB_UID,
      updatedAt: updated,
    })
  );

  // Reject invalid status value
  await assertFails(
    bobReqRef.update({
      status: "HACKED_STATUS",
      authUid: BOB_UID,
      updatedAt: updated,
    })
  );

  // Unauthenticated user cannot read or modify collaboration requests
  await assertFails(unauthDb.collection("collaboration_requests").doc(reqId).get());
});

test("FCM device tokens are strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const tokenRef = aliceDb.collection("fcm_tokens").doc(ALICE_UID);

  // Alice can save and update her own Android FCM token
  await assertSucceeds(
    tokenRef.set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      fcmToken: "fcm_token_sample_alice_123456",
      platform: "ANDROID",
      updatedAt: now,
    })
  );
  await assertSucceeds(tokenRef.get());
  await assertSucceeds(
    tokenRef.update({
      fcmToken: "fcm_token_refreshed_alice_7890",
      updatedAt: now,
    })
  );

  // Bob CANNOT read, update, or delete Alice's FCM token
  await assertFails(bobDb.collection("fcm_tokens").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("fcm_tokens").doc(ALICE_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("fcm_tokens").doc(ALICE_UID).delete());

  // Unauthenticated user CANNOT access FCM tokens
  await assertFails(unauthDb.collection("fcm_tokens").doc(ALICE_UID).get());
});

test("Push notification events support messages, followers, and collaboration requests with validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const notifRef = aliceDb.collection("notifications").doc("notif_msg_1");
  await assertSucceeds(
    notifRef.set({
      recipientUserId: BOB_UID,
      senderUserId: ALICE_UID,
      senderUsername: "alice_v",
      senderDisplayName: "Alice Vance",
      type: "NEW_MESSAGE",
      title: "New message from @alice_v",
      body: "Hey Bob, check out this shot!",
      targetId: "conv_alice_bob",
      read: false,
      delivered: false,
      authUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Reject self-notification
  await assertFails(
    aliceDb.collection("notifications").doc("notif_self").set({
      recipientUserId: ALICE_UID,
      senderUserId: ALICE_UID,
      senderUsername: "alice_v",
      senderDisplayName: "Alice Vance",
      type: "NEW_FOLLOWER",
      title: "Self follow",
      body: "Invalid self notification",
      targetId: ALICE_UID,
      read: false,
      delivered: false,
      authUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Reject unsupported notification type
  await assertFails(
    aliceDb.collection("notifications").doc("notif_bad_type").set({
      recipientUserId: BOB_UID,
      senderUserId: ALICE_UID,
      senderUsername: "alice_v",
      senderDisplayName: "Alice Vance",
      type: "SPAM_BLAST",
      title: "Spam",
      body: "Not allowed",
      targetId: "x",
      read: false,
      delivered: false,
      authUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Alice sends a POST_LIKE notification when liking Bob's post
  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_like_1").set({
      recipientUserId: BOB_UID,
      senderUserId: ALICE_UID,
      senderUsername: "alice_v",
      senderDisplayName: "Alice Vance",
      type: "POST_LIKE",
      title: "New Like",
      body: "@alice_v liked your post",
      targetId: "post_101",
      read: false,
      delivered: false,
      authUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Recipient Bob can list his incoming notifications and mark delivered/read
  await assertSucceeds(
    bobDb.collection("notifications").where("recipientUserId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_msg_1").update({
      delivered: true,
      read: true,
      authUid: BOB_UID,
    })
  );
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_like_1").update({
      delivered: true,
      read: true,
      authUid: BOB_UID,
    })
  );

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("notifications").doc("notif_msg_1").get());
});

test("Post comments sub-collection (/posts/{postId}/comments/{commentId}) enforces schema and owner deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const bobCommentRef = bobDb
    .collection("posts")
    .doc("post_101")
    .collection("comments")
    .doc("sub_comment_1");

  // Bob adds a valid comment to the post's comments sub-collection
  await assertSucceeds(
    bobCommentRef.set({
      postId: "post_101",
      userId: BOB_UID,
      authUid: BOB_UID,
      authorUsername: "bob_photo",
      authorDisplayName: "Bob Miller",
      authorAvatarBase64: "",
      text: "Love the lighting and colors in this frame!",
      createdAt: now,
    })
  );

  // Reject mismatched postId in sub-collection
  await assertFails(
    bobDb
      .collection("posts")
      .doc("post_101")
      .collection("comments")
      .doc("sub_comment_bad_post")
      .set({
        postId: "post_999",
        userId: BOB_UID,
        authUid: BOB_UID,
        authorUsername: "bob_photo",
        authorDisplayName: "Bob Miller",
        authorAvatarBase64: "",
        text: "Mismatched post ID",
        createdAt: now,
      })
  );

  // Reject empty comment text
  await assertFails(
    bobDb
      .collection("posts")
      .doc("post_101")
      .collection("comments")
      .doc("sub_comment_empty")
      .set({
        postId: "post_101",
        userId: BOB_UID,
        authUid: BOB_UID,
        authorUsername: "bob_photo",
        authorDisplayName: "Bob Miller",
        authorAvatarBase64: "",
        text: "",
        createdAt: now,
      })
  );

  // Signed-in users can list comments in the post sub-collection and via collectionGroup
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_101").collection("comments").get()
  );
  await assertSucceeds(aliceDb.collectionGroup("comments").get());

  // Alice cannot delete Bob's comment; Bob can delete his own comment
  await assertFails(
    aliceDb
      .collection("posts")
      .doc("post_101")
      .collection("comments")
      .doc("sub_comment_1")
      .delete()
  );
  await assertSucceeds(bobCommentRef.delete());

  // Unauthenticated access denied
  await assertFails(
    unauthDb.collection("posts").doc("post_101").collection("comments").get()
  );
});

test("Posts with Firebase Storage HTTPS imageUrl enforce valid URL, non-empty media, and image immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const storagePostRef = aliceDb.collection("posts").doc("post_storage_1");

  // Valid post storing a Firebase Storage download URL (with empty imageBase64)
  await assertSucceeds(
    storagePostRef.set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0152211666.firebasestorage.app/o/posts%2Falice_123%2Fpost_storage_1.jpg?alt=media",
      imageStoragePath: "posts/alice_123/post_storage_1.jpg",
      imageBase64: "",
      caption: "Uploaded directly from device gallery via Firebase Storage!",
      hashtags: "#gallery #storage",
      locationTag: "San Francisco",
      taggedUsernames: "",
      aspectRatioLabel: "4:5",
      commentsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject non-HTTPS imageUrl
  await assertFails(
    aliceDb.collection("posts").doc("post_storage_bad_url").set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "http://insecure.example.com/photo.jpg",
      imageStoragePath: "posts/alice_123/bad.jpg",
      imageBase64: "",
      caption: "Should fail",
      hashtags: "",
      locationTag: "",
      taggedUsernames: "",
      aspectRatioLabel: "1:1",
      commentsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject post with neither imageUrl nor imageBase64
  await assertFails(
    aliceDb.collection("posts").doc("post_empty_media").set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "",
      imageStoragePath: "",
      imageBase64: "",
      caption: "Missing photo",
      hashtags: "",
      locationTag: "",
      taggedUsernames: "",
      aspectRatioLabel: "1:1",
      commentsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can update caption on a Storage-backed post
  await assertSucceeds(
    storagePostRef.update({
      caption: "Updated gallery caption",
      updatedAt: updated,
    })
  );

  // Owner cannot tamper with immutable imageUrl after creation
  await assertFails(
    storagePostRef.update({
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/other/o/tampered.jpg?alt=media",
      updatedAt: updated,
    })
  );
});

test("User following sub-collection (/users/{userId}/following/{targetUserId}) enforces schema, self-follow denial, and owner deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const aliceFollowsBobRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("following")
    .doc(BOB_UID);

  // Alice follows Bob in her /users/{userId}/following sub-collection
  await assertSucceeds(
    aliceFollowsBobRef.set({
      followerId: ALICE_UID,
      followingId: BOB_UID,
      authUid: ALICE_UID,
      targetUsername: "bob_photo",
      targetDisplayName: "Bob Miller",
      targetAvatarBase64: "",
      createdAt: now,
    })
  );

  // Alice can list her following sub-collection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").get()
  );

  // Reject self-follow in following sub-collection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("following")
      .doc(ALICE_UID)
      .set({
        followerId: ALICE_UID,
        followingId: ALICE_UID,
        authUid: ALICE_UID,
        targetUsername: "alice_v",
        targetDisplayName: "Alice Vance",
        targetAvatarBase64: "",
        createdAt: now,
      })
  );

  // Reject mismatched followerId/followingId vs path IDs
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("following")
      .doc(BOB_UID)
      .set({
        followerId: BOB_UID,
        followingId: BOB_UID,
        authUid: ALICE_UID,
        targetUsername: "bob_photo",
        targetDisplayName: "Bob Miller",
        targetAvatarBase64: "",
        createdAt: now,
      })
  );

  // Bob cannot delete Alice's following entry
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("following")
      .doc(BOB_UID)
      .delete()
  );

  // Alice can unfollow (delete) her own following entry
  await assertSucceeds(aliceFollowsBobRef.delete());

  // Unauthenticated access denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("following").get()
  );
});

test("Story Highlights sub-collection (/users/{userId}/highlights/{highlightId}) enforces schema, ownership, and read visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const highlightRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("highlights")
    .doc("hl_kyoto_1");

  // Alice creates a valid Story Highlight collection of past posts
  await assertSucceeds(
    highlightRef.set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      title: "Kyoto Trip",
      coverImageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/cover.jpg?alt=media",
      coverImageBase64: "",
      postIds: ["post_101", "post_102"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Signed-in Bob can view and list Alice's profile Story Highlights (ordered by updatedAt desc)
  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("highlights")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Alice can partially update title, cover, and postIds (preserving immutable createdAt & userId)
  await assertSucceeds(
    highlightRef.update({
      title: "Kyoto 2026",
      postIds: ["post_101", "post_102", "post_103"],
      updatedAt: updated,
    })
  );

  // Reject empty postIds array
  await assertFails(
    highlightRef.update({
      postIds: [],
      updatedAt: updated,
    })
  );

  // Reject empty title or overly long title (> 32 chars)
  await assertFails(
    highlightRef.update({
      title: "",
      updatedAt: updated,
    })
  );
  await assertFails(
    highlightRef.update({
      title: "This highlight title is way too long for a circular label",
      updatedAt: updated,
    })
  );

  // Reject non-HTTPS coverImageUrl
  await assertFails(
    highlightRef.update({
      coverImageUrl: "http://insecure.example.com/cover.jpg",
      updatedAt: updated,
    })
  );

  // Reject tampering with immutable createdAt
  await assertFails(
    highlightRef.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Bob CANNOT edit or delete Alice's highlight
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("highlights")
      .doc("hl_kyoto_1")
      .update({
        title: "Hijacked",
        updatedAt: updated,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("highlights")
      .doc("hl_kyoto_1")
      .delete()
  );

  // Unauthenticated user CANNOT read or create highlights
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("highlights").get()
  );

  // Alice can delete her own highlight
  await assertSucceeds(highlightRef.delete());
});

test("Stories allow owner creation/deletion, viewer receipts, and reject unauthorized tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const expires = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const viewed = new Date(Date.now() - 1000);

  const storyRef = aliceDb.collection("stories").doc("story_1");

  // Alice creates a valid 24-hour story
  await assertSucceeds(
    storyRef.set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/story_1.jpg",
      imageStoragePath: `stories/${ALICE_UID}/story_1.jpg`,
      imageBase64: "",
      caption: "Morning coffee in Tokyo",
      locationTag: "Shibuya, Tokyo",
      createdAt: created,
      expiresAt: expires,
    })
  );

  // Reject story with neither imageUrl nor imageBase64
  await assertFails(
    aliceDb.collection("stories").doc("story_empty_img").set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "",
      imageStoragePath: "",
      imageBase64: "",
      caption: "Missing photo",
      locationTag: "",
      createdAt: created,
      expiresAt: expires,
    })
  );

  // Reject non-HTTPS imageUrl
  await assertFails(
    aliceDb.collection("stories").doc("story_bad_url").set({
      userId: ALICE_UID,
      authUid: ALICE_UID,
      authorUsername: "alice_v",
      authorDisplayName: "Alice Vance",
      authorAvatarBase64: "",
      imageUrl: "http://insecure.example.com/s.jpg",
      imageStoragePath: "",
      imageBase64: "",
      caption: "Bad url",
      locationTag: "",
      createdAt: created,
      expiresAt: expires,
    })
  );

  // Signed-in Bob can list stories and record his view
  await assertSucceeds(bobDb.collection("stories").get());
  await assertSucceeds(
    bobDb
      .collection("stories")
      .doc("story_1")
      .collection("views")
      .doc(BOB_UID)
      .set({
        storyId: "story_1",
        viewerUserId: BOB_UID,
        viewerUsername: "bob_photo",
        viewerDisplayName: "Bob Miller",
        viewerAvatarBase64: "",
        authUid: BOB_UID,
        viewedAt: viewed,
      })
  );

  // Alice can read views on her story
  await assertSucceeds(storyRef.collection("views").get());

  // Bob CANNOT delete Alice's story
  await assertFails(bobDb.collection("stories").doc("story_1").delete());

  // Unauthenticated user CANNOT read stories
  await assertFails(unauthDb.collection("stories").get());

  // Alice can delete her own story
  await assertSucceeds(storyRef.delete());
});






