const { test } = require("node:test");
const assert = require("node:assert/strict");
const { notifyMoment } = require("./notify-moment");

function harness(users) {
  const messages = [];
  const inboxes = {};
  for (const document of Object.values(users)) {
    if (!Array.isArray(document.friendIds)) document.friendIds = [];
  }

  const snapshot = (collection, id) => {
    const source = collection === "users" ? users : inboxes;
    return { exists: Object.hasOwn(source, id), data: () => source[id] };
  };
  const db = {
    collection: (collection) => ({
      doc: (id) => ({
        collection,
        id,
        get: async () => snapshot(collection, id)
      })
    }),
    runTransaction: async (callback) => callback({
      get: async (document) => snapshot(document.collection, document.id),
      set: (document, value) => { inboxes[document.id] = value; }
    })
  };
  const messaging = {
    sendEachForMulticast: async (message) => {
      messages.push(message);
      return { successCount: message.tokens.length, failureCount: 0 };
    }
  };
  return { db, messaging, messages, inboxes };
}

function mutualUsers(recipients, extra = {}) {
  const users = { sender: { friendIds: recipients } };
  for (const uid of recipients) {
    users[uid] = { friendIds: ["sender"], ...(extra[uid] || {}) };
  }
  return users;
}

test("large inline photos and Unicode captions fit within the FCM payload limit", async () => {
  const h = harness(mutualUsers(["alice"], { alice: { fcmTokens: ["device"] } }));
  await notifyMoment(h.db, h.messaging, "moment-1", {
    senderId: "sender",
    recipientIds: ["alice"],
    imageUrl: "data:image/jpeg;base64," + "a".repeat(500000),
    senderName: "💗".repeat(5000),
    caption: "💗".repeat(5000),
    createdAt: 100
  });
  const data = h.messages[0].data;
  assert.equal(data.imageUrl, undefined);
  assert.equal(data.momentId, "moment-1");
  assert.equal(data.recipientUid, "alice");
  assert.ok(Buffer.byteLength(JSON.stringify(data), "utf8") < 4096);
});

test("deduplicates tokens and splits more than 500 devices into batches", async () => {
  const tokens = Array.from({ length: 501 }, (_, i) => `token-${i}`);
  const h = harness(mutualUsers(["alice"], {
    alice: { fcmTokens: [...tokens, tokens[0], null, ""] }
  }));
  const result = await notifyMoment(h.db, h.messaging, "m", {
    senderId: "sender",
    recipientIds: ["alice", "alice"],
    createdAt: 100
  });
  assert.deepEqual(h.messages.map((message) => message.tokens.length), [500, 1]);
  assert.equal(result.successCount, 501);
});

test("messages identify the intended account even when a device token is shared", async () => {
  const h = harness(mutualUsers(["alice", "bob"], {
    alice: { fcmTokens: ["shared"] },
    bob: { fcmTokens: ["shared"] }
  }));
  await notifyMoment(h.db, h.messaging, "m", {
    senderId: "sender",
    recipientIds: ["alice", "bob"],
    createdAt: 100
  });
  assert.deepEqual(h.messages.map((message) => message.data.recipientUid), ["alice", "bob"]);
});

test("missing users, invalid recipients and absent tokens do not send messages", async () => {
  const h = harness(mutualUsers(["alice", "bob"], {
    alice: {}, bob: { fcmTokens: "invalid" }
  }));
  await notifyMoment(h.db, h.messaging, "m", {
    senderId: "sender",
    recipientIds: [null, "", "missing", "alice", "bob"],
    createdAt: 100
  });
  assert.equal(h.messages.length, 0);
});

test("rejects non-friends and never regresses a newer widget inbox", async () => {
  const h = harness(mutualUsers(["alice"], { alice: { fcmTokens: ["device"] } }));
  await notifyMoment(h.db, h.messaging, "new", {
    senderId: "sender", recipientIds: ["alice"], createdAt: 200
  });
  await notifyMoment(h.db, h.messaging, "old", {
    senderId: "sender", recipientIds: ["alice"], createdAt: 100
  });
  assert.equal(h.inboxes.alice.momentId, "new");
  assert.equal(h.messages.length, 1);

  const stranger = harness({
    sender: { friendIds: [] },
    alice: { friendIds: [], fcmTokens: ["device"] }
  });
  const result = await notifyMoment(stranger.db, stranger.messaging, "spam", {
    senderId: "sender", recipientIds: ["alice"], createdAt: 300
  });
  assert.equal(result.inboxCount, 0);
  assert.equal(stranger.messages.length, 0);
});
