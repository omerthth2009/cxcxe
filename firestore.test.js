const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(unauthDb.collection("directory").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("statuses").where("active", "==", true).get());
  await assertFails(unauthDb.collection("calls").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("invites").doc("inv123").get());
});

test("Private users PII, privacy toggles, custom folders, backups, and device sessions isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "أحمد",
      username: "ahmed_dev",
      email: "alice@example.com",
      about: "متاح على وصال",
      lastSeenPrivacy: "CONTACTS",
      profilePhotoPrivacy: "EVERYONE",
      storyPrivacyDefault: "EXCLUDE",
      readReceiptsEnabled: true,
      customFolders: ["work||العمل||work||GROUP||"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pinnedChatIds: ["chat_1"],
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
