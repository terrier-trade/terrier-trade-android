/**
 * Terrier Trade push notifications.
 *
 * Runs on Firebase, not on the phone. When a chat message or a review is saved in Firestore,
 * these functions send a push (Firebase Cloud Messaging) to the other person's phones,
 * so they're notified even when the app is closed. The app's TTMessagingService shows it.
 *
 * Deploy from the repo root:  firebase deploy --only functions
 */
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { setGlobalOptions } = require("firebase-functions/v2");
const logger = require("firebase-functions/logger");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

// Must match the Firestore database's location (Firestore > Settings in the console).
// "nam5" (United States multi-region) uses us-central1.
setGlobalOptions({ region: "us-central1", maxInstances: 10 });

/** A new chat message (text, request, suggested changes, accepted, done...): notify the other person. */
exports.onNewMessage = onDocumentCreated("chats/{chatId}/messages/{messageId}", async (event) => {
  const message = event.data && event.data.data();
  if (!message) return;
  const { chatId, messageId } = event.params;

  const chat = (await db.doc(`chats/${chatId}`).get()).data();
  if (!chat) return;

  const senderId = String(message.senderId || "");
  const toUserId = (chat.participantIds || []).find((id) => id !== senderId);
  if (!senderId || !toUserId) return;

  // Accept and Decline only make sense while this suggestion is still the one waiting
  const pending = chat.deal && chat.deal.pending;
  const actionable =
    message.type === "SUGGESTION" && pending && pending.id === message.proposalId ? message.proposalId : "";

  await sendTo(toUserId, {
    kind: "message",
    toUserId,
    chatId,
    messageId,
    senderId,
    senderName: await firstNameOf(senderId),
    type: String(message.type || "TEXT"),
    text: String(message.text || ""),
    proposalId: String(message.proposalId || ""),
    actionableProposalId: String(actionable || ""),
    createdAt: String(message.createdAt || Date.now()),
  });
});

/** A new review: notify the person who was reviewed. */
exports.onNewReview = onDocumentCreated("reviews/{reviewId}", async (event) => {
  const review = event.data && event.data.data();
  if (!review || !review.toUserId || !review.fromUserId) return;

  await sendTo(review.toUserId, {
    kind: "review",
    toUserId: String(review.toUserId),
    reviewId: event.params.reviewId,
    fromUserId: String(review.fromUserId),
    fromName: await firstNameOf(review.fromUserId),
    chatId: String(review.chatId || ""),
    stars: String(review.stars || 5),
    tags: (review.tags || []).join(","),
    text: String(review.text || ""),
    createdAt: String(review.createdAt || Date.now()),
  });
});

/**
 * Sends [data] to every phone [userId] is signed in on (users/{uid}/devices/{token}).
 * It's a data-only push with high priority, so Android wakes the app and TTMessagingService builds the notification.
 */
async function sendTo(userId, data) {
  const devices = await db.collection(`users/${userId}/devices`).get();
  if (devices.empty) return;

  const response = await getMessaging().sendEachForMulticast({
    tokens: devices.docs.map((doc) => doc.id),
    data,
    android: { priority: "high" },
  });

  // Tokens from uninstalled apps or signed-out phones stop working, so forget them
  const forgotten = [];
  response.responses.forEach((result, i) => {
    const code = result.error && result.error.code;
    if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token") {
      forgotten.push(devices.docs[i].ref.delete());
    } else if (result.error) {
      logger.warn("Push failed", { userId, code });
    }
  });
  await Promise.all(forgotten);
}

/** The first name on a profile, like the app shows. */
async function firstNameOf(userId) {
  const profile = (await db.doc(`users/${userId}`).get()).data();
  const name = String((profile && profile.name) || "").trim();
  return name.split(" ")[0] || "Someone";
}
