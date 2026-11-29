const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const { DatabaseSync } = require("node:sqlite");

const DATA_DIR = path.join(__dirname, "data");
const UPLOADS_DIR = path.join(DATA_DIR, "uploads");
const DB_PATH = path.join(DATA_DIR, "longlove.db");

fs.mkdirSync(UPLOADS_DIR, { recursive: true });

const db = new DatabaseSync(DB_PATH);
db.exec("PRAGMA journal_mode = WAL;");
db.exec("PRAGMA foreign_keys = ON;");

db.exec(`
  CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    display_name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    invite_code TEXT NOT NULL UNIQUE,
    created_at INTEGER NOT NULL
  );

  CREATE TABLE IF NOT EXISTS sessions (
    token TEXT PRIMARY KEY,
    user_id INTEGER NOT NULL,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
  );

  CREATE TABLE IF NOT EXISTS friendships (
    user_id INTEGER NOT NULL,
    friend_id INTEGER NOT NULL,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (user_id, friend_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (friend_id) REFERENCES users(id) ON DELETE CASCADE
  );

  CREATE TABLE IF NOT EXISTS moments (
    id TEXT PRIMARY KEY,
    sender_id INTEGER NOT NULL,
    image_path TEXT NOT NULL,
    caption TEXT NOT NULL DEFAULT '',
    created_at INTEGER NOT NULL,
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE
  );

  CREATE TABLE IF NOT EXISTS moment_recipients (
    moment_id TEXT NOT NULL,
    recipient_id INTEGER NOT NULL,
    PRIMARY KEY (moment_id, recipient_id),
    FOREIGN KEY (moment_id) REFERENCES moments(id) ON DELETE CASCADE,
    FOREIGN KEY (recipient_id) REFERENCES users(id) ON DELETE CASCADE
  );
`);

const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString("hex");
  const hash = crypto.scryptSync(password, salt, 64).toString("hex");
  return `${salt}:${hash}`;
}

function verifyPassword(password, stored) {
  const [salt, expectedHex] = String(stored || "").split(":");
  if (!salt || !expectedHex) return false;
  const actual = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHex, "hex");
  if (actual.length !== expected.length) return false;
  return crypto.timingSafeEqual(actual, expected);
}

function generateUniqueInviteCode() {
  const checkStmt = db.prepare("SELECT 1 FROM users WHERE invite_code = ?");
  for (let attempt = 0; attempt < 20; attempt++) {
    let code = "";
    for (let i = 0; i < 6; i++) {
      code += CODE_ALPHABET[crypto.randomInt(CODE_ALPHABET.length)];
    }
    if (!checkStmt.get(code)) return code;
  }
  return crypto.randomBytes(3).toString("hex").toUpperCase();
}

function createSession(userId) {
  const token = crypto.randomBytes(32).toString("hex");
  db.prepare("INSERT INTO sessions (token, user_id, created_at) VALUES (?, ?, ?)")
    .run(token, userId, Date.now());
  return token;
}

function toPublicUser(row) {
  if (!row) return null;
  return {
    id: row.id,
    displayName: row.display_name,
    email: row.email,
    inviteCode: row.invite_code,
    createdAt: row.created_at
  };
}

function registerUser({ displayName, email, password }) {
  const cleanName = String(displayName || "").trim();
  const cleanEmail = String(email || "").trim().toLowerCase();
  const rawPassword = String(password || "");

  if (cleanName.length < 2) {
    throw new Error("Display name must be at least 2 characters.");
  }
  if (!cleanEmail || !cleanEmail.includes("@")) {
    throw new Error("Please enter a valid email address.");
  }
  if (rawPassword.length < 6) {
    throw new Error("Password must be at least 6 characters.");
  }

  const existing = db.prepare("SELECT id FROM users WHERE email = ?").get(cleanEmail);
  if (existing) {
    throw new Error("An account with this email already exists.");
  }

  const inviteCode = generateUniqueInviteCode();
  const passwordHash = hashPassword(rawPassword);
  const now = Date.now();

  const result = db.prepare(`
    INSERT INTO users (display_name, email, password_hash, invite_code, created_at)
    VALUES (?, ?, ?, ?, ?)
  `).run(cleanName, cleanEmail, passwordHash, inviteCode, now);

  const userId = Number(result.lastInsertRowid);
  const token = createSession(userId);
  const user = toPublicUser(
    db.prepare("SELECT * FROM users WHERE id = ?").get(userId)
  );
  return { token, user };
}

function loginUser({ email, password }) {
  const cleanEmail = String(email || "").trim().toLowerCase();
  const rawPassword = String(password || "");
  if (!cleanEmail || !rawPassword) {
    throw new Error("Email and password are required.");
  }

  const row = db.prepare("SELECT * FROM users WHERE email = ?").get(cleanEmail);
  if (!row || !verifyPassword(rawPassword, row.password_hash)) {
    throw new Error("Invalid email or password.");
  }

  const token = createSession(row.id);
  return { token, user: toPublicUser(row) };
}

function getUserByToken(token) {
  if (!token) return null;
  const row = db.prepare(`
    SELECT u.*
    FROM sessions s
    JOIN users u ON u.id = s.user_id
    WHERE s.token = ?
  `).get(token);
  return toPublicUser(row);
}

function logoutToken(token) {
  if (!token) return;
  db.prepare("DELETE FROM sessions WHERE token = ?").run(token);
}

function getFriends(userId) {
  const rows = db.prepare(`
    SELECT u.id, u.display_name, u.invite_code, f.created_at
    FROM friendships f
    JOIN users u ON u.id = f.friend_id
    WHERE f.user_id = ?
    ORDER BY f.created_at DESC
  `).all(userId);

  return rows.map((r) => ({
    id: r.id,
    displayName: r.display_name,
    inviteCode: r.invite_code,
    pairedAt: r.created_at
  }));
}

function pairByInviteCode(currentUserId, rawCode) {
  const code = String(rawCode || "").trim().toUpperCase();
  if (code.length < 4) {
    throw new Error("Please enter a valid 6-character invite code.");
  }

  const target = db.prepare("SELECT * FROM users WHERE invite_code = ?").get(code);
  if (!target) {
    throw new Error(`No user found with invite code ${code}.`);
  }
  if (target.id === currentUserId) {
    throw new Error("You cannot add your own invite code.");
  }

  const already = db.prepare(
    "SELECT 1 FROM friendships WHERE user_id = ? AND friend_id = ?"
  ).get(currentUserId, target.id);
  if (already) {
    throw new Error(`You are already paired with ${target.display_name}!`);
  }

  const now = Date.now();
  db.exec("BEGIN");
  try {
    const stmt = db.prepare(
      "INSERT OR IGNORE INTO friendships (user_id, friend_id, created_at) VALUES (?, ?, ?)"
    );
    stmt.run(currentUserId, target.id, now);
    stmt.run(target.id, currentUserId, now);
    db.exec("COMMIT");
  } catch (err) {
    db.exec("ROLLBACK");
    throw err;
  }

  return {
    id: target.id,
    displayName: target.display_name,
    inviteCode: target.invite_code,
    pairedAt: now
  };
}

function removeFriend(currentUserId, friendId) {
  const targetId = Number(friendId);
  db.exec("BEGIN");
  try {
    const stmt = db.prepare("DELETE FROM friendships WHERE user_id = ? AND friend_id = ?");
    stmt.run(currentUserId, targetId);
    stmt.run(targetId, currentUserId);
    db.exec("COMMIT");
  } catch (err) {
    db.exec("ROLLBACK");
    throw err;
  }
}

function saveImageDataUrl(momentId, dataUrl) {
  const match = /^data:(image\/(?:png|jpeg|jpg|webp|svg\+xml));base64,(.+)$/i.exec(dataUrl || "");
  if (!match) {
    const utf8Svg = /^data:image\/svg\+xml;charset=utf-8,(.+)$/i.exec(dataUrl || "");
    if (!utf8Svg) {
      throw new Error("Invalid image format.");
    }
    const fileName = `${momentId}.svg`;
    fs.writeFileSync(path.join(UPLOADS_DIR, fileName), decodeURIComponent(utf8Svg[1]), "utf8");
    return `/uploads/${fileName}`;
  }

  const mime = match[1].toLowerCase();
  const ext = mime === "image/png"
    ? "png"
    : mime === "image/webp"
      ? "webp"
      : mime === "image/svg+xml"
        ? "svg"
        : "jpg";
  const buffer = Buffer.from(match[2], "base64");
  if (buffer.length > 6 * 1024 * 1024) {
    throw new Error("Image is too large (max 6MB).");
  }
  const fileName = `${momentId}.${ext}`;
  fs.writeFileSync(path.join(UPLOADS_DIR, fileName), buffer);
  return `/uploads/${fileName}`;
}

function createMoment(senderId, { imageDataUrl, caption }) {
  const momentId = crypto.randomUUID();
  const imagePath = saveImageDataUrl(momentId, imageDataUrl);
  const cleanCaption = String(caption || "").trim().slice(0, 80);
  const now = Date.now();

  const friends = getFriends(senderId);
  const recipientIds = [...new Set([senderId, ...friends.map((f) => f.id)])];

  db.exec("BEGIN");
  try {
    db.prepare(`
      INSERT INTO moments (id, sender_id, image_path, caption, created_at)
      VALUES (?, ?, ?, ?, ?)
    `).run(momentId, senderId, imagePath, cleanCaption, now);

    const recStmt = db.prepare(
      "INSERT INTO moment_recipients (moment_id, recipient_id) VALUES (?, ?)"
    );
    for (const rid of recipientIds) {
      recStmt.run(momentId, rid);
    }
    db.exec("COMMIT");
  } catch (err) {
    db.exec("ROLLBACK");
    throw err;
  }

  const sender = db.prepare("SELECT display_name FROM users WHERE id = ?").get(senderId);
  return {
    moment: {
      id: momentId,
      senderId,
      senderName: sender?.display_name || "Someone",
      imageUrl: imagePath,
      caption: cleanCaption,
      createdAt: now
    },
    recipientIds
  };
}

function listMomentsForUser(userId, limit = 40) {
  const rows = db.prepare(`
    SELECT m.id, m.sender_id, u.display_name AS sender_name, m.image_path, m.caption, m.created_at
    FROM moment_recipients mr
    JOIN moments m ON m.id = mr.moment_id
    JOIN users u ON u.id = m.sender_id
    WHERE mr.recipient_id = ?
    ORDER BY m.created_at DESC
    LIMIT ?
  `).all(userId, limit);

  return rows.map((r) => ({
    id: r.id,
    senderId: r.sender_id,
    senderName: r.sender_name,
    imageUrl: r.image_path,
    caption: r.caption,
    createdAt: r.created_at
  }));
}

module.exports = {
  UPLOADS_DIR,
  registerUser,
  loginUser,
  getUserByToken,
  logoutToken,
  getFriends,
  pairByInviteCode,
  removeFriend,
  createMoment,
  listMomentsForUser
};

