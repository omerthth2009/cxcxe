import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";

// Stub Deno ESM URL imports when importing media-gate/index.ts under Node 22 test runner.
registerHooks({
  resolve(specifier, context, nextResolve) {
    if (specifier.startsWith("https://esm.sh/")) {
      return { shortCircuit: true, url: `stub:${specifier}` };
    }
    return nextResolve(specifier, context);
  },
  load(url, context, nextLoad) {
    if (url.startsWith("stub:https://esm.sh/")) {
      return {
        shortCircuit: true,
        format: "module",
        source:
          "export const createClient = () => ({});" +
          "export const createRemoteJWKSet = () => () => ({});" +
          "export const jwtVerify = async () => ({ payload: {} });",
      };
    }
    return nextLoad(url, context);
  },
});

const { authorizeRequest, parseStoragePath } = await import("./index.ts");

function makeFetchDoc(docsMap) {
  return async (docPath) => {
    const doc = docsMap[docPath];
    if (!doc) return { status: 404, doc: null };
    return { status: 200, doc };
  };
}

function docFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (typeof v === "string") fields[k] = { stringValue: v };
    else if (typeof v === "boolean") fields[k] = { booleanValue: v };
    else if (Array.isArray(v)) fields[k] = { arrayValue: { values: v.map((s) => ({ stringValue: s })) } };
    else if (v && typeof v === "object" && "timestampValue" in v) fields[k] = { timestampValue: v.timestampValue };
    else if (v && typeof v === "object" && "mapValue" in v) fields[k] = { mapValue: { fields: docFields(v.mapValue) } };
  }
  return fields;
}

const FIXED_NOW_MS = Date.parse("2026-12-07T12:00:00.000Z");

test("A.1 positive: allows sender pending outbox upload & committed sender retry for voice and chat_media", async () => {
  const docs = {
    "chats/chat_ab": {
      fields: docFields({ type: "DIRECT", participantIds: ["uid_a", "uid_b"], adminIds: ["uid_a", "uid_b"] }),
    },
    "users/uid_a/outboxMessages/msg_voice_pending": {
      fields: docFields({ chatId: "chat_ab", type: "AUDIO", status: "SENDING" }),
    },
    "users/uid_a/outboxMessages/msg_img_pending": {
      fields: docFields({ chatId: "chat_ab", type: "IMAGE", status: "FAILED" }),
    },
    "chats/chat_ab/messages/msg_committed_a": {
      fields: docFields({ chatId: "chat_ab", messageId: "msg_committed_a", senderId: "uid_a", deleted: false }),
    },
  };
  const deps = { fetchDoc: makeFetchDoc(docs), nowMs: () => FIXED_NOW_MS };

  const voicePending = parseStoragePath("voice_messages/chat_ab/msg_voice_pending.m4a");
  assert.ok(voicePending);
  const resVoicePending = await authorizeRequest(
    "sign-upload",
    voicePending.target,
    voicePending.cleanPath,
    "uid_a",
    "tok_a",
    {
      action: "sign-upload",
      storagePath: voicePending.cleanPath,
      contentType: "audio/mp4",
      fileSizeBytes: 2048,
      durationMs: 4000,
      chatId: "chat_ab",
      messageId: "msg_voice_pending",
    },
    deps,
  );
  assert.deepEqual(resVoicePending, { ok: true });

  const imgRetry = parseStoragePath("chat_media/chat_ab/msg_img_pending/photo.jpg");
  assert.ok(imgRetry);
  const resImgRetry = await authorizeRequest(
    "sign-upload",
    imgRetry.target,
    imgRetry.cleanPath,
    "uid_a",
    "tok_a",
    {
      action: "sign-upload",
      storagePath: imgRetry.cleanPath,
      contentType: "image/jpeg",
      fileSizeBytes: 65536,
      chatId: "chat_ab",
      messageId: "msg_img_pending",
    },
    deps,
  );
  assert.deepEqual(resImgRetry, { ok: true });

  const committedRetry = parseStoragePath("chat_media/chat_ab/msg_committed_a/video.mp4");
  assert.ok(committedRetry);
  const resCommitted = await authorizeRequest(
    "sign-upload",
    committedRetry.target,
    committedRetry.cleanPath,
    "uid_a",
    "tok_a",
    {
      action: "sign-upload",
      storagePath: committedRetry.cleanPath,
      contentType: "video/mp4",
      fileSizeBytes: 128000,
      chatId: "chat_ab",
      messageId: "msg_committed_a",
    },
    deps,
  );
  assert.deepEqual(resCommitted, { ok: true });
});

test("A.1 negative: blocks another participant from overwriting existing media or spoofing outbox/chat/messageId", async () => {
  const docs = {
    "chats/chat_ab": {
      fields: docFields({ type: "DIRECT", participantIds: ["uid_a", "uid_b"], adminIds: ["uid_a", "uid_b"] }),
    },
    "chats/chat_other": {
      fields: docFields({ type: "DIRECT", participantIds: ["uid_a", "uid_b"] }),
    },
    "chats/chat_ab/messages/msg_owned_by_a": {
      fields: docFields({ chatId: "chat_ab", messageId: "msg_owned_by_a", senderId: "uid_a", deleted: false }),
    },
    // Attacker B even creates a shadow outbox doc with the same messageId in B's outbox:
    "users/uid_b/outboxMessages/msg_owned_by_a": {
      fields: docFields({ chatId: "chat_ab", type: "AUDIO", status: "QUEUED" }),
    },
    // Caller A has an outbox doc for chat_other, NOT chat_ab:
    "users/uid_a/outboxMessages/msg_wrong_chat": {
      fields: docFields({ chatId: "chat_other", type: "IMAGE", status: "QUEUED" }),
    },
    // Cancelled outbox doc:
    "users/uid_a/outboxMessages/msg_cancelled": {
      fields: docFields({ chatId: "chat_ab", type: "AUDIO", status: "CANCELLED" }),
    },
    // Wrong-type outbox doc (TEXT trying to upload chat_media):
    "users/uid_a/outboxMessages/msg_text_only": {
      fields: docFields({ chatId: "chat_ab", type: "TEXT", status: "QUEUED" }),
    },
  };
  const deps = { fetchDoc: makeFetchDoc(docs), nowMs: () => FIXED_NOW_MS };

  // 1. Participant B tries to overwrite A's committed voice note
  const voiceTarget = parseStoragePath("voice_messages/chat_ab/msg_owned_by_a.m4a");
  const r1 = await authorizeRequest(
    "sign-upload",
    voiceTarget.target,
    voiceTarget.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-upload", storagePath: voiceTarget.cleanPath, contentType: "audio/mp4", fileSizeBytes: 1024 },
    deps,
  );
  assert.equal(r1.ok, false);
  assert.equal(r1.status, 403);

  // 2. Participant B tries to upload new chat_media with no message and no outbox item
  const noOutboxTarget = parseStoragePath("chat_media/chat_ab/msg_no_outbox/photo.jpg");
  const r2 = await authorizeRequest(
    "sign-upload",
    noOutboxTarget.target,
    noOutboxTarget.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-upload", storagePath: noOutboxTarget.cleanPath, contentType: "image/jpeg", fileSizeBytes: 1024 },
    deps,
  );
  assert.equal(r2.ok, false);
  assert.equal(r2.status, 403);

  // 3. Outbox belongs to chat_other, caller tries uploading into chat_ab
  const crossChatTarget = parseStoragePath("chat_media/chat_ab/msg_wrong_chat/pic.jpg");
  const r3 = await authorizeRequest(
    "sign-upload",
    crossChatTarget.target,
    crossChatTarget.cleanPath,
    "uid_a",
    "tok_a",
    { action: "sign-upload", storagePath: crossChatTarget.cleanPath, contentType: "image/jpeg", fileSizeBytes: 1024 },
    deps,
  );
  assert.equal(r3.ok, false);
  assert.equal(r3.status, 403);

  // 4. Mismatched body chatId vs storagePath chatId
  const r4 = await authorizeRequest(
    "sign-upload",
    voiceTarget.target,
    voiceTarget.cleanPath,
    "uid_a",
    "tok_a",
    {
      action: "sign-upload",
      storagePath: voiceTarget.cleanPath,
      contentType: "audio/mp4",
      fileSizeBytes: 1024,
      chatId: "chat_other",
      messageId: "msg_owned_by_a",
    },
    deps,
  );
  assert.equal(r4.ok, false);
  assert.equal(r4.status, 403);

  // 5. Cancelled outbox cannot upload
  const cancelledTarget = parseStoragePath("voice_messages/chat_ab/msg_cancelled.m4a");
  const r5 = await authorizeRequest(
    "sign-upload",
    cancelledTarget.target,
    cancelledTarget.cleanPath,
    "uid_a",
    "tok_a",
    { action: "sign-upload", storagePath: cancelledTarget.cleanPath, contentType: "audio/mp4", fileSizeBytes: 1024 },
    deps,
  );
  assert.equal(r5.ok, false);
  assert.equal(r5.status, 403);

  // 6. TEXT outbox cannot authorize chat_media upload
  const textTarget = parseStoragePath("chat_media/chat_ab/msg_text_only/pic.jpg");
  const r6 = await authorizeRequest(
    "sign-upload",
    textTarget.target,
    textTarget.cleanPath,
    "uid_a",
    "tok_a",
    { action: "sign-upload", storagePath: textTarget.cleanPath, contentType: "image/jpeg", fileSizeBytes: 1024 },
    deps,
  );
  assert.equal(r6.ok, false);
  assert.equal(r6.status, 403);
});

test("A.2 positive & negative: status sign-download enforces active, non-archived, and expiresAt > server time", async () => {
  const futureTs = new Date(FIXED_NOW_MS + 60_000).toISOString();
  const pastTs = new Date(FIXED_NOW_MS - 1_000).toISOString();
  const docs = {
    "statuses/st_valid": {
      fields: docFields({
        authorId: "uid_a",
        active: true,
        archived: false,
        privacyMode: "CONTACTS",
        audienceUids: ["uid_a", "uid_b"],
        expiresAt: { timestampValue: futureTs },
      }),
    },
    "statuses/st_expired": {
      fields: docFields({
        authorId: "uid_a",
        active: true,
        archived: false,
        privacyMode: "EVERYONE",
        audienceUids: ["uid_a", "uid_b"],
        expiresAt: { timestampValue: pastTs },
      }),
    },
    "statuses/st_archived": {
      fields: docFields({
        authorId: "uid_a",
        active: true,
        archived: true,
        privacyMode: "CONTACTS",
        audienceUids: ["uid_a", "uid_b"],
        expiresAt: { timestampValue: futureTs },
      }),
    },
    "statuses/st_inactive": {
      fields: docFields({
        authorId: "uid_a",
        active: false,
        archived: false,
        privacyMode: "CONTACTS",
        audienceUids: ["uid_a", "uid_b"],
        expiresAt: { timestampValue: futureTs },
      }),
    },
    "statuses/st_no_expiry": {
      fields: docFields({
        authorId: "uid_a",
        active: true,
        archived: false,
        privacyMode: "CONTACTS",
        audienceUids: ["uid_a", "uid_b"],
      }),
    },
  };
  const deps = { fetchDoc: makeFetchDoc(docs), nowMs: () => FIXED_NOW_MS };

  // Positive: Authorized viewer B accesses active, non-archived, non-expired status
  const validPath = parseStoragePath("statuses/uid_a/items/st_valid.jpg");
  const okViewer = await authorizeRequest(
    "sign-download",
    validPath.target,
    validPath.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-download", storagePath: validPath.cleanPath },
    deps,
  );
  assert.deepEqual(okViewer, { ok: true });

  // Negative: Expired status rejected for viewer B even when active=true & archived=false
  const expiredPath = parseStoragePath("statuses/uid_a/items/st_expired.jpg");
  const resExpired = await authorizeRequest(
    "sign-download",
    expiredPath.target,
    expiredPath.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-download", storagePath: expiredPath.cleanPath },
    deps,
  );
  assert.equal(resExpired.ok, false);
  assert.equal(resExpired.status, 403);

  // Negative: Archived status rejected for viewer B
  const archivedPath = parseStoragePath("statuses/uid_a/items/st_archived.jpg");
  const resArchived = await authorizeRequest(
    "sign-download",
    archivedPath.target,
    archivedPath.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-download", storagePath: archivedPath.cleanPath },
    deps,
  );
  assert.equal(resArchived.ok, false);
  assert.equal(resArchived.status, 403);

  // Negative: Inactive status rejected for viewer B
  const inactivePath = parseStoragePath("statuses/uid_a/items/st_inactive.jpg");
  const resInactive = await authorizeRequest(
    "sign-download",
    inactivePath.target,
    inactivePath.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-download", storagePath: inactivePath.cleanPath },
    deps,
  );
  assert.equal(resInactive.ok, false);
  assert.equal(resInactive.status, 403);

  // Negative: Missing expiresAt fails closed
  const noExpiryPath = parseStoragePath("statuses/uid_a/items/st_no_expiry.jpg");
  const resNoExpiry = await authorizeRequest(
    "sign-download",
    noExpiryPath.target,
    noExpiryPath.cleanPath,
    "uid_b",
    "tok_b",
    { action: "sign-download", storagePath: noExpiryPath.cleanPath },
    deps,
  );
  assert.equal(resNoExpiry.ok, false);
  assert.equal(resNoExpiry.status, 403);

  // Negative: Non-audience Eve rejected on active valid status
  const resEve = await authorizeRequest(
    "sign-download",
    validPath.target,
    validPath.cleanPath,
    "uid_eve",
    "tok_eve",
    { action: "sign-download", storagePath: validPath.cleanPath },
    deps,
  );
  assert.equal(resEve.ok, false);
  assert.equal(resEve.status, 403);

  // Positive: Author A retains archive access & pre-commit upload finalizing access
  const okAuthorArchived = await authorizeRequest(
    "sign-download",
    archivedPath.target,
    archivedPath.cleanPath,
    "uid_a",
    "tok_a",
    { action: "sign-download", storagePath: archivedPath.cleanPath },
    deps,
  );
  assert.deepEqual(okAuthorArchived, { ok: true });
});
