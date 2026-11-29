const { test } = require("node:test");
const assert = require("node:assert/strict");
const { notifyMoment } = require("./notify-moment");

function harness(users) {
  const messages = [];
  const db = { collection: () => ({ doc: (uid) => ({ get: async () => ({
    exists: Object.hasOwn(users, uid), data: () => users[uid]
  }) }) }) };
  const messaging = { sendEachForMulticast: async (message) => {
    messages.push(message);
    return { successCount: message.tokens.length, failureCount: 0 };
  } };
  return { db, messaging, messages };
}

test("large inline photos and Unicode captions fit within the FCM payload limit", async () => {
  const h = harness({ alice: { fcmTokens: ["device"] } });
  await notifyMoment(h.db, h.messaging, "moment-1", {
    recipientIds: ["alice"], imageUrl: "data:image/jpeg;base64," + "a".repeat(500000),
    senderName: "💗".repeat(5000), caption: "💗".repeat(5000)
  });
  const data = h.messages[0].data;
  assert.equal(data.imageUrl, undefined);
  assert.equal(data.momentId, "moment-1");
  assert.equal(data.recipientUid, "alice");
  assert.ok(Buffer.byteLength(JSON.stringify(data), "utf8") < 4096);
});

test("deduplicates tokens and splits more than 500 devices into batches", async () => {
  const tokens = Array.from({ length: 501 }, (_, i) => `token-${i}`);
  const h = harness({ alice: { fcmTokens: [...tokens, tokens[0], null, ""] } });
  const result = await notifyMoment(h.db, h.messaging, "m", { recipientIds: ["alice", "alice"] });
  assert.deepEqual(h.messages.map((m) => m.tokens.length), [500, 1]);
  assert.equal(result.successCount, 501);
});

test("messages identify the intended account even when a device token is shared", async () => {
  const h = harness({ alice: { fcmTokens: ["shared"] }, bob: { fcmTokens: ["shared"] } });
  await notifyMoment(h.db, h.messaging, "m", { recipientIds: ["alice", "bob"] });
  assert.deepEqual(h.messages.map((m) => m.data.recipientUid), ["alice", "bob"]);
});

test("missing users, invalid recipients and absent tokens do not send messages", async () => {
  const h = harness({ alice: {}, bob: { fcmTokens: "invalid" } });
  await notifyMoment(h.db, h.messaging, "m", { recipientIds: [null, "", "missing", "alice", "bob"] });
  assert.equal(h.messages.length, 0);
});
