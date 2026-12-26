const crypto = require("node:crypto");
const DEFAULT_ORIGINS = ["https://narsing-s.github.io"];
function applyCors(req, res) {
  const allowed = (process.env.APP_CORS_ALLOWED_ORIGIN_PATTERNS || DEFAULT_ORIGINS.join(",")).split(",").map(x => x.trim()).filter(Boolean);
  const origin = req.headers.origin;
  if (origin && (allowed.includes("*") || allowed.includes(origin))) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Vary", "Origin");
  }
  res.setHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Authorization,Content-Type");
  res.setHeader("Cache-Control", "no-store");
}
function handleOptions(req, res) {
  applyCors(req, res);
  if (req.method === "OPTIONS") { res.statusCode = 204; res.end(); return true; }
  return false;
}
function safeEqual(a, b) {
  const left = Buffer.from(String(a)), right = Buffer.from(String(b));
  return left.length === right.length && crypto.timingSafeEqual(left, right);
}
function requireAdmin(req, res) {
  const username = process.env.ADMIN_USERNAME, password = process.env.ADMIN_PASSWORD;
  if (!username || !password || password.length < 16) {
    res.status(503).json({ error: "Admin authentication is not configured correctly." }); return false;
  }
  const header = req.headers.authorization || "";
  if (!header.startsWith("Basic ")) {
    res.setHeader("WWW-Authenticate", 'Basic realm="DreamBank Admin"');
    res.status(401).json({ error: "Admin sign-in required." }); return false;
  }
  let decoded = "";
  try { decoded = Buffer.from(header.slice(6), "base64").toString("utf8"); } catch {}
  const i = decoded.indexOf(":");
  if (i < 0 || !safeEqual(decoded.slice(0, i), username) || !safeEqual(decoded.slice(i + 1), password)) {
    res.setHeader("WWW-Authenticate", 'Basic realm="DreamBank Admin"');
    res.status(401).json({ error: "Invalid admin credentials." }); return false;
  }
  return true;
}
module.exports = { applyCors, handleOptions, requireAdmin };
