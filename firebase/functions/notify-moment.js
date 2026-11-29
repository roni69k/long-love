// Photos live in Firestore. FCM carries only a small hint to fetch them.
async function notifyMoment(db, messaging, momentId, moment) {
  const senderId = typeof moment.senderId === "string" ? moment.senderId : "";
  const recipients = [...new Set(
    (Array.isArray(moment.recipientIds) ? moment.recipientIds : [])
      .filter((uid) => typeof uid === "string" && uid.length > 0 && uid.length <= 128)
  )];
  let successCount = 0;
  let failureCount = 0;
  let inboxCount = 0;
  if (!senderId || recipients.length === 0) {
    return { successCount, failureCount, inboxCount };
  }
  const [senderDoc, userDocs] = await Promise.all([
    db.collection("users").doc(senderId).get(),
    Promise.all(recipients.map((uid) => db.collection("users").doc(uid).get()))
  ]);
  const senderFriends = senderDoc.exists && Array.isArray(senderDoc.data().friendIds)
    ? senderDoc.data().friendIds : [];
  for (let recipientIndex = 0; recipientIndex < recipients.length; recipientIndex++) {
    const uid = recipients[recipientIndex];
    const doc = userDocs[recipientIndex];
    if (!doc.exists) continue;
    const recipientFriends = Array.isArray(doc.data().friendIds) ? doc.data().friendIds : [];
    if (!senderFriends.includes(uid) || !recipientFriends.includes(senderId)) continue;

    const createdAt = Number.isFinite(Number(moment.createdAt))
      ? Number(moment.createdAt) : Date.now();
    const inboxRef = db.collection("widgetInboxes").doc(uid);
    const accepted = await db.runTransaction(async (transaction) => {
      const current = await transaction.get(inboxRef);
      const currentCreatedAt = current.exists ? Number(current.data().createdAt || 0) : 0;
      if (currentCreatedAt > createdAt) return false;
      transaction.set(inboxRef, {
        recipientId: uid,
        momentId: String(momentId).slice(0, 128),
        senderId,
        createdAt
      });
      return true;
    });
    if (!accepted) continue;
    inboxCount++;

    const storedTokens = doc.data().fcmTokens;
    const tokens = [...new Set(
      (Array.isArray(storedTokens) ? storedTokens : [])
        .filter((token) => typeof token === "string" && token.length > 0)
    )];
    for (let offset = 0; offset < tokens.length; offset += 500) {
      const response = await messaging.sendEachForMulticast({
        tokens: tokens.slice(offset, offset + 500),
        android: { priority: "high" },
        data: {
          type: "new_moment",
          momentId: String(momentId).slice(0, 128),
          recipientUid: uid,
          senderName: String(moment.senderName || "Friend").slice(0, 80),
          caption: String(moment.caption || "").slice(0, 80),
          createdAt: String(moment.createdAt || Date.now()).slice(0, 24)
        }
      });
      successCount += response.successCount;
      failureCount += response.failureCount;
    }
  }
  return { successCount, failureCount, inboxCount };
}

module.exports = { notifyMoment };
