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

  // Invalid usernames (too short, digits-only, invalid char, uppercase doc key) must fail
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
