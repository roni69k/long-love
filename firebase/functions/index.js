const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");
const { notifyMoment } = require("./notify-moment");

admin.initializeApp();

exports.onMomentCreated = onDocumentCreated("moments/{momentId}", async (event) => {
  if (!event.data) return;
  const response = await notifyMoment(
    admin.firestore(), admin.messaging(), event.params.momentId, event.data.data()
  );
  console.log(`Widget push sent: ${response.successCount} ok, ${response.failureCount} failed`);
});
