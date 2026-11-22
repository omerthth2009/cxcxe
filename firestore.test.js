const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users are blocked from all collections including usernames", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("usernames").doc("ahmed_iraq").get());
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(unauthDb.collection("directory").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("statuses").where("active", "==", true).get());
  await assertFails(unauthDb.collection("calls").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("invites").doc("inv123").get());
});

test("Unique username reservation, case-insensitive uniqueness, no enumeration, anti-hijack, and atomic username change", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Invalid usernames (too short <3, digits-only, invalid char, uppercase doc key) must fail
  await assertFails(
    aliceDb.collection("usernames").doc("ab").set({
      uid: ALICE_UID,
      username: "ab",
      normalizedUsername: "ab",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("12345").set({
      uid: ALICE_UID,
      username: "12345",
      normalizedUsername: "12345",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("Ahmed_Iraq").set({
      uid: ALICE_UID,
      username: "Ahmed_Iraq",
      normalizedUsername: "Ahmed_Iraq",
      createdAt: past,
    })
  );

  // Valid 3-character username (@ali) succeeds for Charlie
  await assertSucceeds(
    charlieDb.collection("usernames").doc("ali").set({
      uid: CHARLIE_UID,
      username: "Ali",
      normalizedUsername: "ali",
      createdAt: past,
    })
  );
  await assertSucceeds(charlieDb.collection("usernames").doc("ali").delete());

  // Alice atomically claims @Ahmed_Iraq + users/{alice} + directory/{alice}
  const claimBatch = aliceDb.batch();
  claimBatch.set(aliceDb.collection("usernames").doc("ahmed_iraq"), {
    uid: ALICE_UID,
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    createdAt: past,
  });
  claimBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    displayName: "أحمد العراقي",
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    email: "alice.private@gmail.com",
    about: "متاح على وصال",
    savedContactIds: [],
    fcmToken: "fcm_secret_alice_123",
    onlineStatus: "ONLINE",
    lastSeen: past,
    createdAt: past,
    updatedAt: past,
  });
  claimBatch.set(aliceDb.collection("directory").doc(ALICE_UID), {
    uid: ALICE_UID,
    displayName: "أحمد العراقي",
    searchName: "أحمد العراقي",
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    searchUsername: "ahmed_iraq",
    about: "متاح على وصال",
    avatarColorIndex: 1,
    online: true,
    discoverable: true,
    showOnlineStatus: true,
    showPhoto: true,
    lastSeenAt: past,
    updatedAt: past,
  });
  await assertSucceeds(claimBatch.commit());

  // Bob can look up exact username @ahmed_iraq and read Alice's non-PII public profile
  const mappingSnap = await assertSucceeds(bobDb.collection("usernames").doc("ahmed_iraq").get());
  assert.equal(mappingSnap.data().uid, ALICE_UID);
  const aliceDirSnap = await assertSucceeds(bobDb.collection("directory").doc(mappingSnap.data().uid).get());
  assert.equal(aliceDirSnap.data().username, "Ahmed_Iraq");
  assert.equal(aliceDirSnap.data().email, undefined);
  assert.equal(aliceDirSnap.data().fcmToken, undefined);

  // Listing usernames collection is strictly denied (prevents scraping/enumeration)
  await assertFails(bobDb.collection("usernames").get());

  // Bob cannot hijack/overwrite/delete Alice's username mapping
  await assertFails(
    bobDb.collection("usernames").doc("ahmed_iraq").set({
      uid: BOB_UID,
      username: "ahmed_iraq",
      normalizedUsername: "ahmed_iraq",
      createdAt: past,
    })
  );
  await assertFails(bobDb.collection("usernames").doc("ahmed_iraq").delete());

  // Bob cannot spoof Alice's username directly into directory/{bob} without owning usernames/ahmed_iraq
  await assertFails(
    bobDb.collection("directory").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "منتحل",
      searchName: "منتحل",
      username: "Ahmed_Iraq",
      normalizedUsername: "ahmed_iraq",
      searchUsername: "ahmed_iraq",
      about: "",
      avatarColorIndex: 0,
      online: true,
      discoverable: true,
      lastSeenAt: past,
      updatedAt: past,
    })
  );

  // PII protection: directory rejects email or fcmToken ghost fields
  await assertFails(
    bobDb.collection("directory").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "سارة",
      searchName: "سارة",
      about: "أهلاً",
      email: "bob@gmail.com",
      avatarColorIndex: 2,
      online: true,
      discoverable: false,
      lastSeenAt: past,
      updatedAt: past,
    })
  );

  // Alice atomically changes username from @Ahmed_Iraq to @ahmed_baghdad
  const changeBatch = aliceDb.batch();
  changeBatch.delete(aliceDb.collection("usernames").doc("ahmed_iraq"));
  changeBatch.set(aliceDb.collection("usernames").doc("ahmed_baghdad"), {
    uid: ALICE_UID,
    username: "ahmed_baghdad",
    normalizedUsername: "ahmed_baghdad",
    createdAt: new Date(Date.now() - 1000),
  });
  changeBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    username: "ahmed_baghdad",
    normalizedUsername: "ahmed_baghdad",
    updatedAt: new Date(Date.now() - 1000),
  });
  changeBatch.update(aliceDb.collection("directory").doc(ALICE_UID), {
    username: "ahmed_baghdad",
    normalizedUsername: "ahmed_baghdad",
    searchUsername: "ahmed_baghdad",
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(changeBatch.commit());

  // Old username @ahmed_iraq is released and can now be claimed by Charlie
  await assertSucceeds(
    charlieDb.collection("usernames").doc("ahmed_iraq").set({
      uid: CHARLIE_UID,
      username: "ahmed_iraq",
      normalizedUsername: "ahmed_iraq",
      createdAt: new Date(Date.now() - 500),
    })
  );
});

test("Two-account DM creation via username lookup, saved contacts, real-time messages, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Setup Alice & Bob accounts with unique usernames
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_wesal").set({
      uid: ALICE_UID,
      username: "alice_wesal",
      normalizedUsername: "alice_wesal",
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أليس",
      searchName: "أليس",
      username: "alice_wesal",
      normalizedUsername: "alice_wesal",
      searchUsername: "alice_wesal",
      about: "حساب أليس",
      avatarColorIndex: 1,
      online: true,
      discoverable: true,
      lastSeenAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("usernames").doc("bob_wesal").set({
      uid: BOB_UID,
      username: "bob_wesal",
      normalizedUsername: "bob_wesal",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "باسم",
      username: "bob_wesal",
      normalizedUsername: "bob_wesal",
      about: "حساب باسم",
      savedContactIds: [ALICE_UID],
      recentDiscoveredIds: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob looks up Alice via @alice_wesal -> directory/{alice} -> starts deterministic DM
  const lookup = await assertSucceeds(bobDb.collection("usernames").doc("alice_wesal").get());
  const targetUid = lookup.data().uid;
  const dmId = [BOB_UID, targetUid].sort().join("_");

  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).set({
      type: "DIRECT",
      title: "",
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "أليس", [BOB_UID]: "باسم" },
      adminIds: [ALICE_UID, BOB_UID],
      lastMessageText: "مرحباً أليس!",
      lastMessageType: "TEXT",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0 },
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("msg_1").set({
      chatId: dmId,
      senderId: BOB_UID,
      senderName: "باسم",
      participantIds: [ALICE_UID, BOB_UID],
      type: "TEXT",
      text: "مرحباً أليس!",
      readBy: [BOB_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Alice sees chat, reads message, marks readBy
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("msg_1").update({
      readBy: [BOB_UID, ALICE_UID],
    })
  );

  // Charlie cannot read Bob's private doc or Alice-Bob DM
  await assertFails(charlieDb.collection("users").doc(BOB_UID).get());
  await assertFails(charlieDb.collection("chats").doc(dmId).get());
  await assertFails(charlieDb.collection("chats").doc(dmId).collection("messages").doc("msg_1").get());
});

test("Private users PII, privacy toggles, custom folders, backups, and device sessions isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("ahmed_dev").set({
      uid: ALICE_UID,
      username: "ahmed_dev",
      normalizedUsername: "ahmed_dev",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      username: "ahmed_dev",
      normalizedUsername: "ahmed_dev",
      email: "alice@example.com",
      about: "متاح على وصال",
      lastSeenPrivacy: "CONTACTS",
      profilePhotoPrivacy: "EVERYONE",
      storyPrivacyDefault: "EXCLUDE",
      readReceiptsEnabled: true,
      customFolders: ["work||العمل||work||GROUP||"],
      fcmToken: "token_abc_123",
      onlineStatus: "ONLINE",
      lastSeen: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pinnedChatIds: ["chat_1"],
      savedContactIds: [BOB_UID],
      mutedStoryAuthorIds: [CHARLIE_UID],
      wallpaperPreset: "aurora_lavender",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Backups & Sessions owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bkp_1").set({
      accountEmail: "alice@example.com",
      displayName: "أحمد",
      chatCount: 5,
      messageCount: 120,
      storyCount: 2,
      folderCount: 1,
      wallpaperPreset: "AURORA_LAVENDER",
      snapshotSummary: "{\"folders\":1}",
      status: "COMPLETED",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      deviceName: "Pixel 8 Pro",
      platform: "Android 15",
      appVersion: "2.0",
      currentSession: true,
      revoked: false,
      lastActiveAt: past,
      createdAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").delete());
});

test("Chats, Polls, Reactions, Editing, Pinning & Channels subscription", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const chatId = "chan_news_1";

  // Create a public channel
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      type: "CHANNEL",
      title: "أخبار التقنية",
      description: "قناة عامة لتحديثات التقنية",
      participantIds: [ALICE_UID],
      participantNames: { [ALICE_UID]: "أحمد" },
      adminIds: [ALICE_UID],
      publicChannel: true,
      channelHandle: "tech_news",
      inviteCode: "INV_TECH_1",
      subscriberCount: 1,
      lastMessageText: "",
      lastMessageType: "SYSTEM",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0 },
      createdAt: past,
      updatedAt: past,
    })
  );

  // Invite lookup by exact ID works; list fails
  await assertSucceeds(
    aliceDb.collection("invites").doc("INV_TECH_1").set({
      chatId,
      chatTitle: "أخبار التقنية",
      chatType: "CHANNEL",
      createdBy: ALICE_UID,
      createdAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("invites").doc("INV_TECH_1").get());
  await assertFails(bobDb.collection("invites").get());

  // Bob discovers public channel & subscribes
  await assertSucceeds(
    bobDb.collection("chats").where("type", "==", "CHANNEL").where("publicChannel", "==", true).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).update({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "أحمد", [BOB_UID]: "سارة" },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      subscriberCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice creates a Poll message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "أحمد",
      participantIds: [ALICE_UID, BOB_UID],
      type: "POLL",
      text: "ما أفضل وقت للاجتماع؟",
      pollQuestion: "ما أفضل وقت للاجتماع؟",
      pollOptions: ["صباحاً", "مساءً"],
      pollVotes: {},
      pollAnonymous: false,
      pollMultiChoice: false,
      pollClosed: false,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Bob votes & views channel post
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").update({
      pollVotes: { [BOB_UID]: "1" },
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").update({
      viewedBy: [BOB_UID],
      viewCount: 1,
    })
  );

  // Charlie (non-subscriber) cannot vote on private message or hijack adminIds
  await assertFails(
    charlieDb.collection("chats").doc(chatId).update({
      adminIds: [CHARLIE_UID],
      participantIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Stories: photo/video-only enforcement, caption/privacy/archive/reactions & Reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 86400000);

  // Text-only stories are strictly rejected
  await assertFails(
    aliceDb.collection("statuses").doc("text_story_rejected").set({
      authorId: ALICE_UID,
      authorName: "أحمد",
      authorColorIndex: 1,
      type: "TEXT",
      mediaBase64: "dGVzdA==",
      viewerIds: [],
      active: true,
      createdAt: past,
      expiresAt: future,
    })
  );

  await assertSucceeds(
    aliceDb.collection("statuses").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "أحمد",
      authorColorIndex: 1,
      type: "IMAGE",
      caption: "رحلة جميلة",
      mediaBase64: "/9j/4AAQSkZJRg==",
      privacyMode: "EXCLUDE",
      excludedViewerIds: [CHARLIE_UID],
      reactions: {},
      viewerIds: [],
      active: true,
      archived: false,
      createdAt: past,
      expiresAt: future,
    })
  );

  // Bob marks viewed & reacts
  await assertSucceeds(
    bobDb.collection("statuses").doc("story_1").update({
      viewerIds: [BOB_UID],
      reactions: { [BOB_UID]: "🔥" },
    })
  );

  // Alice archives her story; Bob cannot archive Alice's story
  await assertFails(
    bobDb.collection("statuses").doc("story_1").update({ archived: true, active: false })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("story_1").update({
      archived: true,
      active: false,
      editedAt: new Date(Date.now() - 500),
    })
  );

  // Reports: Bob can submit a report and only read his own
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetId: CHARLIE_UID,
      targetType: "USER",
      reason: "رسائل مزعجة",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
});

test("Calls WebRTC signaling: SDP offer/answer & participant-scoped ICE candidates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const callId = "call_webrtc_1";

  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      callerId: ALICE_UID,
      callerName: "أحمد",
      calleeId: BOB_UID,
      calleeName: "سارة",
      participantIds: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      durationSeconds: 0,
      callerVideoEnabled: true,
      calleeVideoEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Offer & Answer SDP exchange by participants
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      offerSdp: "v=0\no=- 12345 2 IN IP4 127.0.0.1\n",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "ACTIVE",
      answerSdp: "v=0\no=- 67890 2 IN IP4 127.0.0.1\n",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // ICE candidate exchange
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("iceCandidates").doc("cand_1").set({
      senderId: ALICE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 54321 typ host",
      createdAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("iceCandidates")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );

  // Non-participant Charlie is denied
  await assertFails(charlieDb.collection("calls").doc(callId).get());
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("iceCandidates")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
});

test("Profile photoBase64, owner-only bookmarks, and owner-only notifications isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice sets photoBase64 in users & directory
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      about: "متاح على وصال",
      photoBase64: "/9j/4AAQSkZJRg==",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      searchName: "أحمد",
      about: "متاح على وصال",
      avatarColorIndex: 2,
      photoBase64: "/9j/4AAQSkZJRg==",
      online: true,
      discoverable: true,
      showOnlineStatus: true,
      showPhoto: true,
      lastSeenAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("directory").doc(ALICE_UID).get());

  // Bookmarks: Alice creates and deletes; Bob is denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      messageId: "msg_1",
      chatId: "chat_1",
      chatTitle: "المحادثة",
      senderId: BOB_UID,
      senderName: "سارة",
      type: "TEXT",
      previewText: "رسالة مهمة",
      createdAt: past,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_2").set({
      messageId: "msg_2",
      chatId: "chat_1",
      chatTitle: "المحادثة",
      senderId: BOB_UID,
      senderName: "سارة",
      type: "TEXT",
      previewText: "تطفل",
      createdAt: past,
    })
  );

  // Notifications: strictly owner-only (no cross-user writes)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      type: "MESSAGE",
      title: "رسالة جديدة",
      body: "مرحباً يا أحمد",
      chatId: "chat_1",
      messageId: "msg_1",
      read: false,
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_spoof").set({
      type: "MESSAGE",
      title: "اختراق",
      body: "لا يسمح بالكتابة لمستخدم آخر",
      read: false,
      createdAt: past,
    })
  );
});

test("First-login profile sync without username, subsequent claim, case-only update, non-discoverable exact lookup, and searchUsername spoofing rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  // 1. First Google login creates users/{uid} + directory/{uid} WITHOUT an unreserved username
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      email: "ahmed@gmail.com",
      about: "متاح على وصال",
      onlineStatus: "ONLINE",
      lastSeen: past,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      searchName: "أحمد",
      about: "متاح على وصال",
      avatarColorIndex: 3,
      online: true,
      discoverable: false,
      showOnlineStatus: true,
      showPhoto: true,
      lastSeenAt: past,
      updatedAt: past,
    })
  );

  // 2. Onboarding transaction claims @Ahmed_Iraq
  const claimBatch = aliceDb.batch();
  claimBatch.set(aliceDb.collection("usernames").doc("ahmed_iraq"), {
    uid: ALICE_UID,
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    createdAt: new Date(Date.now() - 2000),
  });
  claimBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    updatedAt: new Date(Date.now() - 2000),
  });
  claimBatch.update(aliceDb.collection("directory").doc(ALICE_UID), {
    username: "Ahmed_Iraq",
    normalizedUsername: "ahmed_iraq",
    searchUsername: "ahmed_iraq",
    updatedAt: new Date(Date.now() - 2000),
  });
  await assertSucceeds(claimBatch.commit());

  // 3. Case-only casing update (@Ahmed_Iraq -> @ahmed_iraq) succeeds on users & directory without touching /usernames
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "ahmed_iraq",
      normalizedUsername: "ahmed_iraq",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      username: "ahmed_iraq",
      normalizedUsername: "ahmed_iraq",
      searchUsername: "ahmed_iraq",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Non-discoverable user (discoverable: false) is omitted from directory list, but exact lookup via usernames/{key} + get /directory/{uid} works
  const listSnap = await assertSucceeds(bobDb.collection("directory").where("discoverable", "==", true).get());
  assert.equal(listSnap.size, 0);
  const idxSnap = await assertSucceeds(bobDb.collection("usernames").doc("ahmed_iraq").get());
  assert.equal(idxSnap.data().uid, ALICE_UID);
  const exactDirSnap = await assertSucceeds(bobDb.collection("directory").doc(idxSnap.data().uid).get());
  assert.equal(exactDirSnap.data().username, "ahmed_iraq");

  // 5. Spoofing searchUsername mismatching normalizedUsername is rejected
  await assertFails(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      searchUsername: "other_user",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Disappearing messages, chat theme customization, important highlighting, edit history, and owner-only scheduledMessages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const future = new Date(Date.now() + 3600_000);
  const chatId = [ALICE_UID, BOB_UID].sort().join("_");

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      type: "DIRECT",
      title: "",
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "أحمد", [BOB_UID]: "سارة" },
      adminIds: [ALICE_UID, BOB_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      disappearAfterSeconds: 3600,
      themePreset: "GLACIER_SKY",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Participant updates disappearing timer and themePreset; non-participant Charlie denied
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).update({
      disappearAfterSeconds: 86400,
      themePreset: "VIOLET_BLOOM",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).update({
      disappearAfterSeconds: 300,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Disappearing timer out of range fails
  await assertFails(
    aliceDb.collection("chats").doc(chatId).update({
      disappearAfterSeconds: 99999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create expiring message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_exp_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "أحمد",
      participantIds: [ALICE_UID, BOB_UID],
      type: "TEXT",
      text: "رسالة مؤقتة",
      important: false,
      editHistory: [],
      expiresAt: future,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Expired timestamp beyond clock-skew tolerance rejected
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_bad_exp").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "أحمد",
      participantIds: [ALICE_UID, BOB_UID],
      type: "TEXT",
      text: "منتهية مسبقاً",
      expiresAt: new Date(past.getTime() - 10 * 60_000),
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Sender edits message keeping bounded editHistory
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_exp_1").update({
      text: "رسالة معدلة",
      edited: true,
      editedAt: new Date(Date.now() - 500),
      editHistory: ["رسالة مؤقتة"],
    })
  );

  // Participant marks message important; outsider Charlie rejected
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_exp_1").update({
      important: true,
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_exp_1").update({
      important: true,
    })
  );

  // Scheduled messages: owner CRUD succeeds; another user denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduledMessages").doc("sched_1").set({
      chatId,
      chatTitle: "سارة",
      text: "تذكير بالاجتماع",
      type: "TEXT",
      scheduledForMillis: Date.now() + 3600_000,
      status: "PENDING",
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduledMessages").doc("sched_1").update({
      status: "CANCELLED",
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scheduledMessages").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scheduledMessages").doc("sched_2").set({
      chatId,
      chatTitle: "سارة",
      text: "تطفل",
      type: "TEXT",
      scheduledForMillis: Date.now() + 3600_000,
      status: "PENDING",
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduledMessages").doc("sched_1").delete()
  );
});

test("Custom social presence, advanced profiles, ephemeral tap-to-reveal, location sharing, and group activities", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const groupId = "group_phase3_1";

  // 1. Custom Presence & Advanced Social Profile fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      about: "مطور أندرويد",
      onlineStatus: "STUDYING",
      presenceStatus: "STUDYING",
      customStatusText: "أستعد لاختبارات الجامعة",
      profileTheme: "EMERALD_GOLD",
      profileCoverBase64: "/9j/4AAQSkZJRg==",
      profileLinks: ["https://github.com/ahmed", "https://wesal.app"],
      lastSeen: past,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      searchName: "أحمد",
      about: "مطور أندرويد",
      avatarColorIndex: 2,
      online: true,
      presenceStatus: "STUDYING",
      customStatusText: "أستعد لاختبارات الجامعة",
      profileTheme: "EMERALD_GOLD",
      profileCoverBase64: "/9j/4AAQSkZJRg==",
      profileLinks: ["https://github.com/ahmed"],
      discoverable: true,
      showOnlineStatus: true,
      showPhoto: true,
      lastSeenAt: past,
      updatedAt: past,
    })
  );

  // Over 3 profileLinks rejected
  await assertFails(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      profileLinks: ["https://a.com", "https://b.com", "https://c.com", "https://d.com"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Group chat creation, Ephemeral photo & Location message
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).set({
      type: "GROUP",
      title: "مجموعة المشروع",
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "أحمد", [BOB_UID]: "سارة" },
      adminIds: [ALICE_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).collection("messages").doc("eph_1").set({
      chatId: groupId,
      senderId: ALICE_UID,
      senderName: "أحمد",
      participantIds: [ALICE_UID, BOB_UID],
      type: "IMAGE",
      text: "صورة سريعة",
      mediaBase64: "/9j/4AAQSkZJRg==",
      ephemeral: true,
      revealedBy: [],
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Bob reveals ephemeral message; Charlie (non-participant) denied
  await assertSucceeds(
    bobDb.collection("chats").doc(groupId).collection("messages").doc("eph_1").update({
      revealedBy: [BOB_UID],
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc(groupId).collection("messages").doc("eph_1").update({
      revealedBy: [CHARLIE_UID],
    })
  );

  // Foreground Location message
  await assertSucceeds(
    bobDb.collection("chats").doc(groupId).collection("messages").doc("loc_1").set({
      chatId: groupId,
      senderId: BOB_UID,
      senderName: "سارة",
      participantIds: [ALICE_UID, BOB_UID],
      type: "LOCATION",
      text: "بغداد - المنصور",
      locationLat: 33.3152,
      locationLng: 44.3661,
      locationLabel: "بغداد - المنصور",
      readBy: [BOB_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // Outsider Charlie cannot list group messages before joining
  await assertFails(charlieDb.collection("chats").doc(groupId).collection("messages").get());

  // Alice adds Charlie to the group -> Charlie can now read and react to pre-join message history
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).update({
      participantIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      participantNames: { [ALICE_UID]: "أحمد", [BOB_UID]: "سارة", [CHARLIE_UID]: "علي" },
      updatedAt: new Date(Date.now() - 500),
    })
  );
  const groupHistory = await assertSucceeds(
    charlieDb.collection("chats").doc(groupId).collection("messages").get()
  );
  assert.equal(groupHistory.size, 2);
  await assertSucceeds(
    charlieDb.collection("chats").doc(groupId).collection("messages").doc("loc_1").update({
      reactions: { [CHARLIE_UID]: "❤️" },
    })
  );
  await assertSucceeds(
    charlieDb.collection("chats").doc(groupId).collection("messages").doc("loc_1").update({
      readBy: [BOB_UID, CHARLIE_UID],
    })
  );

  // Out-of-bounds latitude rejected
  await assertFails(
    bobDb.collection("chats").doc(groupId).collection("messages").doc("loc_bad").set({
      chatId: groupId,
      senderId: BOB_UID,
      senderName: "سارة",
      participantIds: [ALICE_UID, BOB_UID],
      type: "LOCATION",
      text: "إحداثيات غير صالحة",
      locationLat: 195.0,
      locationLng: 44.0,
      readBy: [BOB_UID],
      deleted: false,
      createdAt: past,
    })
  );

  // 3. Group Activities (Events + RSVP, Tasks, Deletion isolation)
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).collection("activities").doc("act_1").set({
      chatId: groupId,
      creatorId: ALICE_UID,
      creatorName: "أحمد",
      participantIds: [ALICE_UID, BOB_UID],
      type: "EVENT",
      title: "اجتماع مراجعة الكود",
      description: "نراجع ميزات المرحلة الثالثة",
      scheduledAtMillis: Date.now() + 86400_000,
      rsvps: { [ALICE_UID]: "GOING" },
      completedBy: [],
      completed: false,
      createdAt: past,
    })
  );

  // Bob responds GOING to event; Charlie denied
  await assertSucceeds(
    bobDb.collection("chats").doc(groupId).collection("activities").doc("act_1").update({
      rsvps: { [ALICE_UID]: "GOING", [BOB_UID]: "GOING" },
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc(groupId).collection("activities").doc("act_1").update({
      rsvps: { [CHARLIE_UID]: "GOING" },
    })
  );

  // Bob completes a task & cannot delete Alice's activity (since Bob is not creator/admin)
  await assertSucceeds(
    bobDb.collection("chats").doc(groupId).collection("activities").doc("act_1").update({
      completed: true,
      completedBy: [BOB_UID],
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(groupId).collection("activities").doc("act_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).collection("activities").doc("act_1").delete()
  );
});

test("Group calls, activeParticipantIds updates, peerSignals, and iceCandidates isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const callId = "group_call_1";
  const pairId = `${ALICE_UID}__${BOB_UID}`;

  // Alice starts a group video call with Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      callerId: ALICE_UID,
      callerName: "أحمد",
      calleeId: BOB_UID,
      calleeName: "مجموعة المشروع",
      participantIds: [ALICE_UID, BOB_UID],
      activeParticipantIds: [ALICE_UID],
      groupCall: true,
      chatId: "group_phase3_1",
      chatTitle: "مجموعة المشروع",
      callType: "VIDEO",
      status: "RINGING",
      durationSeconds: 0,
      callerVideoEnabled: true,
      calleeVideoEnabled: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Outsider Charlie cannot read the group call
  await assertFails(charlieDb.collection("calls").doc(callId).get());

  // Bob joins the group call (updates activeParticipantIds & status)
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      activeParticipantIds: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Deterministic pair peerSignal offer by Alice, answer update by Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("peerSignals").doc(pairId).set({
      callerId: ALICE_UID,
      calleeId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("peerSignals").doc(pairId).update({
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Pair ICE candidate allowed for Bob, denied for outsider Charlie
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("iceCandidates").doc("ice_grp_1").set({
      senderId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 54321 typ host",
      createdAt: new Date(Date.now() - 800),
    })
  );

  await assertFails(charlieDb.collection("calls").doc(callId).collection("peerSignals").doc(pairId).get());
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("peerSignals").doc("hack_pair").set({
      callerId: CHARLIE_UID,
      calleeId: ALICE_UID,
      participantIds: [CHARLIE_UID, ALICE_UID],
      offerSdp: "v=0",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("iceCandidates").doc("ice_hack").set({
      senderId: CHARLIE_UID,
      participantIds: [CHARLIE_UID, ALICE_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:0",
      createdAt: past,
    })
  );

  // Bob leaves cleanly, then Alice ends the call
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      activeParticipantIds: [ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      activeParticipantIds: [],
      status: "ENDED",
      durationSeconds: 42,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Persistent Outbox Queue: create, query pending, retry backoff updates, delete, and cross-user/validation isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 3000);
  const outboxId = "out_retry_test_1";
  const chatId = "dm_alice_bob";

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).get());

  // Alice creates a persistent queued text outbox message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).set({
      chatId,
      chatTitle: "سارة",
      type: "TEXT",
      text: "رسالة محفوظة في قائمة الانتظار",
      status: "QUEUED",
      retryCount: 0,
      maxRetries: 5,
      lastError: "",
      nextRetryAtMillis: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice can query her outbox by chatId and by pending status
  const byChat = await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").where("chatId", "==", chatId).get()
  );
  assert.equal(byChat.size, 1);

  const pending = await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").where("status", "in", ["QUEUED", "SENDING"]).get()
  );
  assert.equal(pending.size, 1);

  // Alice updates retry state & backoff timestamp
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).update({
      status: "QUEUED",
      retryCount: 1,
      lastError: "انقطع الاتصال مؤقتاً",
      nextRetryAtMillis: Date.now() + 15000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable fields like chatId cannot be mutated during retry updates
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).update({
      chatId: "other_chat_hijack",
      status: "SENDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid status or out-of-range retryCount rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc("out_bad_status").set({
      chatId,
      chatTitle: "سارة",
      type: "TEXT",
      text: "اختبار",
      status: "UNKNOWN_STATUS",
      retryCount: 0,
      maxRetries: 5,
      nextRetryAtMillis: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user isolation: Bob cannot read, create, update, or delete Alice's outbox
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("outboxMessages").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).update({
      status: "FAILED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).delete());

  // Alice deletes delivered outbox item cleanly
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("outboxMessages").doc(outboxId).delete());
});
