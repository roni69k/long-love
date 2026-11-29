const http = require("http");
const fs = require("fs");
const path = require("path");
const db = require("./db");

const PORT = 8080;
const ROOT = __dirname;
const MAX_BODY_BYTES = 8 * 1024 * 1024;

const MIME = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".webp": "image/webp",
  ".svg": "image/svg+xml"
};

// Map<userId, Set<http.ServerResponse>> for live Server-Sent Events
const sseClients = new Map();

function addSseClient(userId, res) {
  if (!sseClients.has(userId)) sseClients.set(userId, new Set());
  sseClients.get(userId).add(res);
}

function removeSseClient(userId, res) {
  const set = sseClients.get(userId);
  if (!set) return;
  set.delete(res);
  if (set.size === 0) sseClients.delete(userId);
}

function notifyUsers(userIds, eventName, payload) {
  const frame = `event: ${eventName}\ndata: ${JSON.stringify(payload)}\n\n`;
  for (const uid of userIds) {
    const clients = sseClients.get(uid);
    if (!clients) continue;
    for (const res of clients) {
      res.write(frame);
    }
  }
}

function sendJson(res, statusCode, body) {
  res.writeHead(statusCode, { "Content-Type": "application/json; charset=utf-8" });
  res.end(JSON.stringify(body));
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(new Error("Payload too large."));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const raw = Buffer.concat(chunks).toString("utf8");
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(new Error("Invalid JSON body."));
      }
    });
    req.on("error", reject);
  });
}

function getBearerToken(req, urlObj) {
  const authHeader = req.headers.authorization || "";
  if (authHeader.startsWith("Bearer ")) {
    return authHeader.slice(7).trim();
  }
  return urlObj.searchParams.get("token") || "";
}

function serveStaticFile(res, baseDir, relPath) {
  const safePath = path.normalize(relPath).replace(/^(\.\.[/\\])+/, "");
  const filePath = path.join(baseDir, safePath);
  if (!filePath.startsWith(baseDir)) {
    res.writeHead(403);
    res.end("Forbidden");
    return;
  }
  fs.readFile(filePath, (err, data) => {
    if (err) {
      res.writeHead(404);
      res.end("Not found");
      return;
    }
    const ext = path.extname(filePath).toLowerCase();
    res.writeHead(200, { "Content-Type": MIME[ext] || "application/octet-stream" });
    res.end(data);
  });
}

const server = http.createServer(async (req, res) => {
  const urlObj = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
  const pathname = urlObj.pathname;
  const method = req.method || "GET";

  try {
    // Public auth endpoints
    if (pathname === "/api/auth/register" && method === "POST") {
      const body = await readJsonBody(req);
      const result = db.registerUser(body);
      return sendJson(res, 201, {
        token: result.token,
        user: result.user,
        friends: [],
        moments: []
      });
    }

    if (pathname === "/api/auth/login" && method === "POST") {
      const body = await readJsonBody(req);
      const result = db.loginUser(body);
      return sendJson(res, 200, {
        token: result.token,
        user: result.user,
        friends: db.getFriends(result.user.id),
        moments: db.listMomentsForUser(result.user.id)
      });
    }

    // Authenticated API endpoints
    if (pathname.startsWith("/api/")) {
      const token = getBearerToken(req, urlObj);
      const user = db.getUserByToken(token);
      if (!user) {
        return sendJson(res, 401, { error: "Unauthorized. Please sign in." });
      }

      if (pathname === "/api/auth/me" && method === "GET") {
        return sendJson(res, 200, {
          user,
          friends: db.getFriends(user.id),
          moments: db.listMomentsForUser(user.id)
        });
      }

      if (pathname === "/api/auth/logout" && method === "POST") {
        db.logoutToken(token);
        return sendJson(res, 200, { ok: true });
      }

      if (pathname === "/api/friends" && method === "GET") {
        return sendJson(res, 200, { friends: db.getFriends(user.id) });
      }

      if (pathname === "/api/friends/pair" && method === "POST") {
        const body = await readJsonBody(req);
        const friend = db.pairByInviteCode(user.id, body.code);
        notifyUsers([friend.id], "friend_paired", {
          id: user.id,
          displayName: user.displayName,
          inviteCode: user.inviteCode
        });
        return sendJson(res, 200, {
          friend,
          friends: db.getFriends(user.id)
        });
      }

      if (pathname.startsWith("/api/friends/") && method === "DELETE") {
        const friendId = pathname.split("/").pop();
        db.removeFriend(user.id, friendId);
        return sendJson(res, 200, { friends: db.getFriends(user.id) });
      }

      if (pathname === "/api/moments" && method === "GET") {
        return sendJson(res, 200, { moments: db.listMomentsForUser(user.id) });
      }

      if (pathname === "/api/moments" && method === "POST") {
        const body = await readJsonBody(req);
        const { moment, recipientIds } = db.createMoment(user.id, body);
        notifyUsers(recipientIds, "new_moment", moment);
        return sendJson(res, 201, { moment });
      }

      if (pathname === "/api/events" && method === "GET") {
        res.writeHead(200, {
          "Content-Type": "text/event-stream",
          "Cache-Control": "no-cache",
          Connection: "keep-alive"
        });
        res.write("event: connected\ndata: {}\n\n");
        addSseClient(user.id, res);
        req.on("close", () => removeSseClient(user.id, res));
        return;
      }

      return sendJson(res, 404, { error: "API route not found." });
    }

    // Favicon (avoid 404 console error)
    if (pathname === "/favicon.ico") {
      res.writeHead(204);
      res.end();
      return;
    }

    // Uploaded moment images
    if (pathname.startsWith("/uploads/")) {
      const fileName = pathname.slice("/uploads/".length);
      return serveStaticFile(res, db.UPLOADS_DIR, fileName);
    }

    // Static web frontend
    const relPath = pathname === "/" ? "/index.html" : pathname;
    return serveStaticFile(res, ROOT, relPath);
  } catch (err) {
    return sendJson(res, 400, { error: err.message || "Request failed." });
  }
});

server.listen(PORT, "127.0.0.1", () => {
  console.log(`LongLove server + SQLite DB running at http://127.0.0.1:${PORT}`);
});
