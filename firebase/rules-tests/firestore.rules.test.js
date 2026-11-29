const { before, after, beforeEach, test } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");
const {
  arrayRemove,
  arrayUnion,
  doc,
  getDoc,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch
} = require("firebase/firestore");

let environment;

function profile(uid, friendIds = []) {
  return {
    uid,
    displayName: uid,
    email: `${uid}@example.com`,
    inviteCode: `${uid.toUpperCase()}123`.slice(0, 6),
    profilePhotoUrl: "",
    friendIds,
    fcmTokens: [],
    createdAt: Date.now()
  };
}

async function seed(documents) {
  await environment.withSecurityRulesDisabled(async (context) => {
    const database = context.firestore();
    await Promise.all(Object.entries(documents).map(([documentPath, value]) =>
      setDoc(doc(database, documentPath), value)
    ));
  });
}

function moment(id, senderId, recipientIds, createdAt) {
  return {
    id,
    senderId,
    senderName: senderId,
    recipientIds,
    participantIds: [senderId, ...recipientIds],
    imageUrl: "data:image/jpeg;base64,AA==",
    caption: "hello",
    createdAt
  };
}

before(async () => {
  environment = await initializeTestEnvironment({
    projectId: "demo-longlove",
    firestore: {
      rules: fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8")
    }
  });
});

beforeEach(async () => {
  await environment.clearFirestore();
});

after(async () => {
  await environment.cleanup();
});

test("profiles are private to self/friends and profile edits are bounded", async () => {
  await seed({
    "users/alice": profile("alice"),
    "users/bob": profile("bob"),
    "users/charlie": profile("charlie")
  });
  const alice = environment.authenticatedContext("alice").firestore();
  const charlie = environment.authenticatedContext("charlie").firestore();

  await assertFails(getDoc(doc(charlie, "users/alice")));
  await assertSucceeds(updateDoc(doc(alice, "users/alice"), {
    displayName: "Alice Love",
    profilePhotoUrl: "data:image/jpeg;base64,AA=="
  }));
  await assertFails(updateDoc(doc(alice, "users/alice"), {
    profilePhotoUrl: "https://tracker.invalid/avatar.jpg"
  }));
  await assertFails(updateDoc(doc(alice, "users/alice"), {
    profilePhotoUrl: "data:image/jpeg;base64," + "A".repeat(140000)
  }));
  await assertFails(updateDoc(doc(alice, "users/alice"), { inviteCode: "HACKED" }));
});

test("a valid invite proof pairs both accounts and an unproved add is denied", async () => {
  const now = Date.now();
  await seed({
    "users/alice": profile("alice"),
    "users/bob": profile("bob"),
    "users/charlie": profile("charlie"),
    "inviteCodes/BOB123": { uid: "bob", createdAt: now }
  });
  const alice = environment.authenticatedContext("alice").firestore();
  await assertSucceeds(setDoc(doc(alice, "pairingRequests/alice"), {
    requesterId: "alice",
    targetId: "bob",
    inviteCode: "BOB123",
    createdAt: serverTimestamp()
  }));
  const pair = writeBatch(alice);
  pair.update(doc(alice, "users/alice"), { friendIds: arrayUnion("bob") });
  pair.update(doc(alice, "users/bob"), { friendIds: arrayUnion("alice") });
  await assertSucceeds(pair.commit());
  await assertSucceeds(getDoc(doc(alice, "users/bob")));

  const forged = writeBatch(alice);
  forged.update(doc(alice, "users/alice"), { friendIds: arrayUnion("charlie") });
  forged.update(doc(alice, "users/charlie"), { friendIds: arrayUnion("alice") });
  await assertFails(forged.commit());
});

test("either friend can atomically unfriend and cannot send a new moment afterward", async () => {
  await seed({
    "users/alice": profile("alice", ["bob"]),
    "users/bob": profile("bob", ["alice", "charlie"]),
    "users/charlie": profile("charlie", ["bob"])
  });
  const alice = environment.authenticatedContext("alice").firestore();
  await assertFails(updateDoc(doc(alice, "users/bob"), {
    friendIds: arrayRemove("charlie")
  }));
  const removal = writeBatch(alice);
  removal.update(doc(alice, "users/alice"), { friendIds: arrayRemove("bob") });
  removal.update(doc(alice, "users/bob"), { friendIds: arrayRemove("alice") });
  await assertSucceeds(removal.commit());

  await assertFails(setDoc(
    doc(alice, "moments/after-unfriend"),
    moment("after-unfriend", "alice", ["bob"], Date.now())
  ));
});

test("valid friends can advance an inbox, but strangers and stale writes cannot", async () => {
  const now = Date.now();
  await seed({
    "users/alice": profile("alice", ["bob"]),
    "users/bob": profile("bob", ["alice"]),
    "users/charlie": profile("charlie")
  });
  const alice = environment.authenticatedContext("alice").firestore();
  const bob = environment.authenticatedContext("bob").firestore();
  const charlie = environment.authenticatedContext("charlie").firestore();

  await assertSucceeds(setDoc(
    doc(alice, "moments/new"),
    moment("new", "alice", ["bob"], now)
  ));
  await assertSucceeds(setDoc(doc(alice, "widgetInboxes/bob"), {
    recipientId: "bob", momentId: "new", senderId: "alice", createdAt: now
  }));
  await assertSucceeds(getDoc(doc(bob, "widgetInboxes/bob")));
  await assertFails(getDoc(doc(charlie, "widgetInboxes/bob")));

  const older = now - 1000;
  await assertSucceeds(setDoc(
    doc(alice, "moments/old"),
    moment("old", "alice", ["bob"], older)
  ));
  await assertFails(setDoc(doc(alice, "widgetInboxes/bob"), {
    recipientId: "bob", momentId: "old", senderId: "alice", createdAt: older
  }));
  await assertFails(setDoc(
    doc(charlie, "moments/spam"),
    moment("spam", "charlie", ["bob"], now)
  ));
});
