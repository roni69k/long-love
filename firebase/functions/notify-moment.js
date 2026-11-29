// Photos live in Firestore. FCM carries only a small hint to fetch them.
async function notifyMoment(db, messaging, momentId, moment) {
  const recipients = [...new Set(
    (Array.isArray(moment.recipientIds) ? moment.recipientIds : [])
      .filter((uid) => typeof uid === "string" && uid.length > 0 && uid.length <= 128)
  )];
  let successCount = 0;
  let failureCount = 0;
  for (const uid of recipients) {
    const doc = await db.collection("users").doc(uid).get();
    if (!doc.exists) continue;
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
  return { successCount, failureCount };
}

module.exports = { notifyMoment };
