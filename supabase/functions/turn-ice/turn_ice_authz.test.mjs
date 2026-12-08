import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";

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
          "export const createRemoteJWKSet = () => () => ({});" +
          "export const jwtVerify = async () => ({ payload: {} });",
      };
    }
    return nextLoad(url, context);
  },
});

const {
  authorizeCallParticipant,
  resolveIceServersFromSecrets,
} = await import("./index.ts");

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
  }
  return fields;
}

test("authorizeCallParticipant allows active 1-to-1 call participants and blocks outsiders or ended calls", async () => {
  const docs = {
    "calls/call_active": {
      fields: docFields({
        callerId: "uid_a",
        calleeId: "uid_b",
        participantIds: ["uid_a", "uid_b"],
        groupCall: false,
        status: "RINGING",
      }),
    },
    "calls/call_ended": {
      fields: docFields({
        callerId: "uid_a",
        calleeId: "uid_b",
        participantIds: ["uid_a", "uid_b"],
        groupCall: false,
        status: "ENDED",
      }),
    },
    "calls/call_group": {
      fields: docFields({
        callerId: "uid_a",
        calleeId: "chat_1",
        participantIds: ["uid_a", "uid_b", "uid_c"],
        groupCall: true,
        status: "ACTIVE",
      }),
    },
  };
  const deps = { fetchDoc: makeFetchDoc(docs) };

  assert.deepEqual(
    await authorizeCallParticipant("call_active", "uid_a", "tok_a", deps),
    { ok: true },
  );
  assert.deepEqual(
    await authorizeCallParticipant("call_active", "uid_b", "tok_b", deps),
    { ok: true },
  );

  const outsider = await authorizeCallParticipant("call_active", "uid_eve", "tok_e", deps);
  assert.equal(outsider.ok, false);
  assert.equal(outsider.status, 403);

  const ended = await authorizeCallParticipant("call_ended", "uid_a", "tok_a", deps);
  assert.equal(ended.ok, false);
  assert.equal(ended.status, 403);

  const groupCall = await authorizeCallParticipant("call_group", "uid_a", "tok_a", deps);
  assert.equal(groupCall.ok, false);
  assert.equal(groupCall.status, 403);

  const invalidId = await authorizeCallParticipant("../bad", "uid_a", "tok_a", deps);
  assert.equal(invalidId.ok, false);
  assert.equal(invalidId.status, 400);
});

test("resolveIceServersFromSecrets fails closed with STUN-only when secrets are unset or placeholders", async () => {
  const unset = await resolveIceServersFromSecrets({
    getSecret: () => "",
  });
  assert.equal(unset.configured, false);
  assert.equal(unset.iceServers.length, 2);
  assert.equal(unset.iceServers[0].urls[0], "stun:stun.relay.metered.ca:80");

  const placeholderSecrets = {
    METERED_TURN_USERNAME: "REPLACE_ME",
    METERED_TURN_CREDENTIAL: "secret",
  };
  const placeholder = await resolveIceServersFromSecrets({
    getSecret: (name) => placeholderSecrets[name] ?? "",
  });
  assert.equal(placeholder.configured, false);
});

test("resolveIceServersFromSecrets returns Metered STUN + TURN endpoints when server secrets are configured", async () => {
  const secrets = {
    METERED_TURN_USERNAME: "rotated_user_test",
    METERED_TURN_CREDENTIAL: "rotated_cred_test",
  };
  const resolved = await resolveIceServersFromSecrets({
    getSecret: (name) => secrets[name] ?? "",
  });
  assert.equal(resolved.configured, true);
  assert.equal(resolved.ttlSeconds, 3600);
  const turnEntry = resolved.iceServers.find((entry) => entry.username === "rotated_user_test");
  assert.ok(turnEntry);
  assert.equal(turnEntry.credential, "rotated_cred_test");
  assert.deepEqual(turnEntry.urls, [
    "turn:global.relay.metered.ca:80",
    "turn:global.relay.metered.ca:80?transport=tcp",
    "turn:global.relay.metered.ca:443",
    "turns:global.relay.metered.ca:443?transport=tcp",
  ]);
});

test("resolveIceServersFromSecrets prefers dynamic Metered API credentials when configured", async () => {
  const secrets = {
    METERED_API_KEY: "test_api_key",
    METERED_APP_DOMAIN: "wesal.metered.live",
  };
  const resolved = await resolveIceServersFromSecrets({
    getSecret: (name) => secrets[name] ?? "",
    fetchDynamicMetered: async () => [
      {
        urls: ["turn:global.relay.metered.ca:443"],
        username: "ephemeral_user",
        credential: "ephemeral_pass",
      },
    ],
  });
  assert.equal(resolved.configured, true);
  const turnEntry = resolved.iceServers.find((e) => e.username === "ephemeral_user");
  assert.ok(turnEntry);
  assert.equal(turnEntry.credential, "ephemeral_pass");
});
