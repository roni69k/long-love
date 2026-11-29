const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();

/**
 * Sends a high-priority data-only FCM message to each recipient whenever
 * a new moment is created in Firestore so their Glance widget auto-updates.
 */
exports.onMomentCreated = onDocumentCreated("moments/{momentId}", async (event) => {
  const snapshot = event.data;
  if (!snapshot) return;

  const moment = snapshot.data();
  const recipientIds = Array.isArray(moment.recipientIds) ? moment.recipientIds : [];
  if (recipientIds.length === 0) return;

  const db = admin.firestore();
  const userDocs = await Promise.all(
    recipientIds.map((uid) => db.collection("users").doc(uid).get())
  );

  const tokens = [];
  for (const doc of userDocs) {
    if (!doc.exists) continue;
    const userTokens = doc.data().fcmTokens;
    if (Array.isArray(userTokens)) {
      for (const token of userTokens) {
        if (typeof token === "string" && token.length > 0) {
          tokens.push(token);
        }
      }
    }
  }

  const uniqueTokens = [...new Set(tokens)];
  if (uniqueTokens.length === 0) return;

  const message = {
    tokens: uniqueTokens,
    android: {
      priority: "high"
    },
    data: {
      type: "new_moment",
      momentId: event.params.momentId,
      senderName: String(moment.senderName || "Friend"),
      imageUrl: String(moment.imageUrl || ""),
      caption: String(moment.caption || ""),
      createdAt: String(moment.createdAt || Date.now())
    }
  };

  const response = await admin.messaging().sendEachForMulticast(message);
  console.log(`Widget push sent: ${response.successCount} ok, ${response.failureCount} failed`);
});

