const TOKEN_KEY = "longlove_session_token";

let authMode = "register";
let authToken = sessionStorage.getItem(TOKEN_KEY) || localStorage.getItem(TOKEN_KEY) || "";
let currentUser = null;
let friends = [];
let moments = [];
let activeWidgetId = "";
let eventSource = null;
let mediaStream = null;
let pendingPhotoDataUrl = "";

const authScreen = document.getElementById("authScreen");
const appShell = document.getElementById("appShell");
const tabRegister = document.getElementById("tabRegister");
const tabLogin = document.getElementById("tabLogin");
const nameFieldWrap = document.getElementById("nameFieldWrap");
const authForm = document.getElementById("authForm");
const authName = document.getElementById("authName");
const authEmail = document.getElementById("authEmail");
const authPassword = document.getElementById("authPassword");
const authError = document.getElementById("authError");
const authSubmitBtn = document.getElementById("authSubmitBtn");

const userDisplayName = document.getElementById("userDisplayName");
const headerInviteCode = document.getElementById("headerInviteCode");
const friendCountLabel = document.getElementById("friendCountLabel");
const sendTargetBadge = document.getElementById("sendTargetBadge");
const myInviteCode = document.getElementById("myInviteCode");
const friendsList = document.getElementById("friendsList");
const pairFeedback = document.getElementById("pairFeedback");

const widgetPhoto = document.getElementById("widgetPhoto");
const widgetEmpty = document.getElementById("widgetEmpty");
const widgetOverlay = document.getElementById("widgetOverlay");
const widgetSender = document.getElementById("widgetSender");
const widgetTime = document.getElementById("widgetTime");
const widgetCaption = document.getElementById("widgetCaption");
const momentsFeed = document.getElementById("momentsFeed");

const cameraVideo = document.getElementById("cameraVideo");
const previewImage = document.getElementById("previewImage");
const cameraFallback = document.getElementById("cameraFallback");
const cameraControls = document.getElementById("cameraControls");
const composerBar = document.getElementById("composerBar");
const retakeBtn = document.getElementById("retakeBtn");
const captionInput = document.getElementById("captionInput");

function saveToken(token) {
  authToken = token;
  if (token) {
    sessionStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    sessionStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(TOKEN_KEY);
  }
}

async function apiFetch(url, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (authToken) headers.Authorization = `Bearer ${authToken}`;

  const res = await fetch(url, { ...options, headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

function showToast(msg) {
  const toast = document.getElementById("toast");
  toast.textContent = msg;
  toast.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => toast.classList.add("hidden"), 2800);
}

function formatRelative(ts) {
  const mins = Math.max(0, Math.floor((Date.now() - ts) / 60000));
  if (mins < 1) return "now";
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  return `${Math.floor(hrs / 24)}d ago`;
}

function escapeHtml(text) {
  return String(text || "").replace(/[&<>"']/g, (c) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;"
  }[c]));
}

function svgSampleDataUrl(title, subtitle, c1, c2) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="720" height="720" viewBox="0 0 720 720">
    <defs>
      <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="${c1}" />
        <stop offset="100%" stop-color="${c2}" />
      </linearGradient>
    </defs>
    <rect width="720" height="720" fill="url(#g)" />
    <circle cx="540" cy="180" r="120" fill="rgba(255,255,255,0.14)" />
    <circle cx="190" cy="520" r="160" fill="rgba(255,184,77,0.18)" />
    <text x="54" y="330" fill="#ffffff" font-family="Segoe UI, sans-serif" font-size="52" font-weight="800">${escapeHtml(title)}</text>
    <text x="54" y="392" fill="rgba(255,255,255,0.86)" font-family="Segoe UI, sans-serif" font-size="28">${escapeHtml(subtitle)}</text>
  </svg>`;
  return "data:image/svg+xml;charset=utf-8," + encodeURIComponent(svg);
}

function setAuthMode(mode) {
  authMode = mode;
  authError.classList.add("hidden");
  if (mode === "register") {
    tabRegister.classList.add("active");
    tabLogin.classList.remove("active");
    nameFieldWrap.classList.remove("hidden");
    authSubmitBtn.textContent = "Create Account & Get Code";
  } else {
    tabLogin.classList.add("active");
    tabRegister.classList.remove("active");
    nameFieldWrap.classList.add("hidden");
    authSubmitBtn.textContent = "Sign In";
  }
}

function renderProfile() {
  if (!currentUser) return;
  userDisplayName.textContent = currentUser.displayName;
  headerInviteCode.textContent = currentUser.inviteCode;
  myInviteCode.textContent = currentUser.inviteCode;
  friendCountLabel.textContent = friends.length === 1 ? "1 Friend" : `${friends.length} Friends`;
  sendTargetBadge.textContent = friends.length === 1 ? "1 recipient" : `${friends.length} recipients`;
}

function renderFriends() {
  renderProfile();
  friendsList.innerHTML = "";
  if (friends.length === 0) {
    friendsList.innerHTML = `<div class="feed-empty">No friends paired yet. Share your code <strong>${escapeHtml(currentUser?.inviteCode)}</strong> or enter your friend's/GF's code above.</div>`;
    return;
  }
  for (const friend of friends) {
    const row = document.createElement("div");
    row.className = "friend-row";
    row.innerHTML = `
      <div class="friend-meta">
        <strong>${escapeHtml(friend.displayName)}</strong>
        <small>Code: ${escapeHtml(friend.inviteCode)}</small>
      </div>
      <button class="remove-btn" type="button">Remove</button>
    `;
    row.querySelector(".remove-btn").addEventListener("click", async () => {
      try {
        const res = await apiFetch(`/api/friends/${friend.id}`, { method: "DELETE" });
        friends = res.friends;
        renderFriends();
        showToast(`Removed ${friend.displayName}`);
      } catch (err) {
        showToast(err.message);
      }
    });
    friendsList.appendChild(row);
  }
}

function renderWidget() {
  const fromFriend = moments.find((m) => currentUser && m.senderId !== currentUser.id);
  const target = moments.find((m) => m.id === activeWidgetId) || fromFriend || moments[0];
  if (!target) {
    widgetPhoto.classList.add("hidden");
    widgetOverlay.classList.add("hidden");
    widgetEmpty.classList.remove("hidden");
    return;
  }
  widgetEmpty.classList.add("hidden");
  widgetPhoto.classList.remove("hidden");
  widgetOverlay.classList.remove("hidden");
  widgetPhoto.src = target.imageUrl;
  widgetSender.textContent = currentUser && target.senderId === currentUser.id ? "You" : target.senderName;
  widgetTime.textContent = formatRelative(target.createdAt);
  widgetCaption.textContent = target.caption || "";
}

function renderFeed() {
  momentsFeed.innerHTML = "";
  if (moments.length === 0) {
    momentsFeed.innerHTML = `<div class="feed-empty">No moments yet. Snap a photo on the left or pair with your partner/friends using your code!</div>`;
    return;
  }
  for (const moment of moments) {
    const isMine = currentUser && moment.senderId === currentUser.id;
    const card = document.createElement("div");
    card.className = "moment-card";
    card.innerHTML = `
      <img src="${moment.imageUrl}" alt="Moment" />
      <div class="moment-card-footer">
        <strong>${isMine ? "You" : escapeHtml(moment.senderName)}</strong>
        <small> • ${formatRelative(moment.createdAt)}</small>
        ${moment.caption ? `<p>${escapeHtml(moment.caption)}</p>` : ""}
      </div>
    `;
    card.addEventListener("click", () => {
      activeWidgetId = moment.id;
      renderWidget();
      showToast("Pinned to home screen widget!");
    });
    momentsFeed.appendChild(card);
  }
}

function connectLiveEvents() {
  if (eventSource) {
    eventSource.close();
    eventSource = null;
  }
  if (!authToken) return;
  eventSource = new EventSource(`/api/events?token=${encodeURIComponent(authToken)}`);

  eventSource.addEventListener("new_moment", (event) => {
    const moment = JSON.parse(event.data);
    if (!moments.some((m) => m.id === moment.id)) {
      moments.unshift(moment);
    }
    activeWidgetId = moment.id;
    renderWidget();
    renderFeed();
    if (currentUser && moment.senderId !== currentUser.id) {
      showToast(`New photo from ${moment.senderName}!`);
    }
  });

  eventSource.addEventListener("friend_paired", (event) => {
    const friend = JSON.parse(event.data);
    if (!friends.some((f) => f.id === friend.id)) {
      friends.unshift(friend);
      renderFriends();
      showToast(`${friend.displayName} paired with you!`);
    }
  });
}

function enterApp(payload) {
  currentUser = payload.user;
  friends = payload.friends || [];
  moments = payload.moments || [];
  activeWidgetId = "";
  authScreen.classList.add("hidden");
  appShell.classList.remove("hidden");
  renderFriends();
  renderWidget();
  renderFeed();
  connectLiveEvents();
}

function leaveApp() {
  if (eventSource) {
    eventSource.close();
    eventSource = null;
  }
  saveToken("");
  currentUser = null;
  friends = [];
  moments = [];
  appShell.classList.add("hidden");
  authScreen.classList.remove("hidden");
}

function showCapturedPreview(dataUrl) {
  pendingPhotoDataUrl = dataUrl;
  previewImage.src = dataUrl;
  previewImage.classList.remove("hidden");
  cameraVideo.classList.add("hidden");
  cameraFallback.classList.add("hidden");
  cameraControls.classList.add("hidden");
  composerBar.classList.remove("hidden");
  retakeBtn.classList.remove("hidden");
}

function resetCameraView() {
  pendingPhotoDataUrl = "";
  captionInput.value = "";
  previewImage.classList.add("hidden");
  composerBar.classList.add("hidden");
  retakeBtn.classList.add("hidden");
  cameraControls.classList.remove("hidden");
  if (mediaStream) {
    cameraVideo.classList.remove("hidden");
    cameraFallback.classList.add("hidden");
  } else {
    cameraFallback.classList.remove("hidden");
  }
}

async function enableWebcam() {
  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
    showToast("Webcam unavailable; upload a photo instead.");
    return;
  }
  try {
    mediaStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "user" }, audio: false });
    cameraVideo.srcObject = mediaStream;
    cameraVideo.classList.remove("hidden");
    cameraFallback.classList.add("hidden");
  } catch {
    showToast("Camera blocked; upload or use ✨ sample snap.");
  }
}

function handleFileSelection(file) {
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => showCapturedPreview(reader.result);
  reader.readAsDataURL(file);
}

tabRegister.addEventListener("click", () => setAuthMode("register"));
tabLogin.addEventListener("click", () => setAuthMode("login"));

authForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  authError.classList.add("hidden");
  try {
    const endpoint = authMode === "register" ? "/api/auth/register" : "/api/auth/login";
    const body = authMode === "register"
      ? { displayName: authName.value, email: authEmail.value, password: authPassword.value }
      : { email: authEmail.value, password: authPassword.value };
    const data = await apiFetch(endpoint, { method: "POST", body: JSON.stringify(body) });
    saveToken(data.token);
    enterApp(data);
    if (authMode === "register") {
      showToast(`Welcome! Your unique code is ${data.user.inviteCode}`);
    }
  } catch (err) {
    authError.textContent = err.message;
    authError.classList.remove("hidden");
  }
});

document.getElementById("logoutBtn").addEventListener("click", async () => {
  await apiFetch("/api/auth/logout", { method: "POST" }).catch(() => {});
  leaveApp();
});

document.getElementById("enableCameraBtn").addEventListener("click", enableWebcam);
document.getElementById("fileInput").addEventListener("change", (e) => handleFileSelection(e.target.files[0]));
document.getElementById("galleryInput").addEventListener("change", (e) => handleFileSelection(e.target.files[0]));

document.getElementById("shutterBtn").addEventListener("click", () => {
  if (!mediaStream) {
    showCapturedPreview(svgSampleDataUrl("Live Snap", `From ${currentUser?.displayName || "Me"}`, "#ffb84d", "#ff6b8b"));
    return;
  }
  const canvas = document.getElementById("captureCanvas");
  const size = Math.min(cameraVideo.videoWidth || 720, cameraVideo.videoHeight || 720);
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext("2d");
  const sx = ((cameraVideo.videoWidth || size) - size) / 2;
  const sy = ((cameraVideo.videoHeight || size) - size) / 2;
  ctx.drawImage(cameraVideo, sx, sy, size, size, 0, 0, size, size);
  showCapturedPreview(canvas.toDataURL("image/jpeg", 0.88));
});

document.getElementById("presetBtn").addEventListener("click", () => {
  showCapturedPreview(svgSampleDataUrl("Miss You ♥", `From ${currentUser?.displayName || "Me"}`, "#7f5af0", "#ff6b8b"));
});

retakeBtn.addEventListener("click", resetCameraView);
document.getElementById("cancelSendBtn").addEventListener("click", resetCameraView);

document.getElementById("sendBtn").addEventListener("click", async () => {
  if (!pendingPhotoDataUrl) return;
  try {
    const res = await apiFetch("/api/moments", {
      method: "POST",
      body: JSON.stringify({
        imageDataUrl: pendingPhotoDataUrl,
        caption: captionInput.value.trim()
      })
    });
    if (!moments.some((m) => m.id === res.moment.id)) {
      moments.unshift(res.moment);
    }
    activeWidgetId = res.moment.id;
    renderWidget();
    renderFeed();
    resetCameraView();
    showToast(friends.length === 0 ? "Saved! Pair with a friend so they receive it too." : `Sent to ${friends.length} friend(s)!`);
  } catch (err) {
    showToast(err.message);
  }
});

document.getElementById("widgetRefreshBtn").addEventListener("click", async () => {
  try {
    const data = await apiFetch("/api/moments");
    moments = data.moments;
    renderWidget();
    renderFeed();
    showToast("Widget synced!");
  } catch (err) {
    showToast(err.message);
  }
});

const friendsModal = document.getElementById("friendsModal");
document.getElementById("friendsBtn").addEventListener("click", () => {
  pairFeedback.classList.add("hidden");
  friendsModal.classList.remove("hidden");
});
document.getElementById("closeFriendsBtn").addEventListener("click", () => friendsModal.classList.add("hidden"));
document.getElementById("copyCodeBtn").addEventListener("click", async () => {
  const code = currentUser?.inviteCode || "";
  await navigator.clipboard?.writeText(code).catch(() => {});
  showToast(`Invite code ${code} copied!`);
});

document.getElementById("pairForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  pairFeedback.classList.add("hidden");
  const input = document.getElementById("pairCodeInput");
  try {
    const res = await apiFetch("/api/friends/pair", {
      method: "POST",
      body: JSON.stringify({ code: input.value.trim().toUpperCase() })
    });
    friends = res.friends;
    input.value = "";
    renderFriends();
    pairFeedback.textContent = `Paired with ${res.friend.displayName} (${res.friend.inviteCode})!`;
    pairFeedback.className = "pair-feedback ok";
    pairFeedback.classList.remove("hidden");
  } catch (err) {
    pairFeedback.textContent = err.message;
    pairFeedback.className = "pair-feedback";
    pairFeedback.classList.remove("hidden");
  }
});

document.getElementById("clockLabel").textContent = new Date().toLocaleTimeString([], {
  hour: "2-digit",
  minute: "2-digit"
});

const cursorGlow = document.getElementById("cursorGlow");
if (cursorGlow) {
  window.addEventListener("pointermove", (e) => {
    cursorGlow.style.left = `${e.clientX}px`;
    cursorGlow.style.top = `${e.clientY}px`;
  }, { passive: true });
}

(async function bootstrap() {
  if (!authToken) return;
  try {
    const data = await apiFetch("/api/auth/me");
    enterApp(data);
  } catch {
    leaveApp();
  }
})();
