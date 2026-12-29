const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const encoder = new TextEncoder();
const MAX_FILE_BYTES = 5 * 1024 * 1024; // App/API cap: 5 MB. Supabase bucket limit can be higher.

function json(data, status = 200, headers = {}) {
  return new Response(JSON.stringify(data), { status, headers: { ...JSON_HEADERS, ...headers } });
}
function bytesToHex(bytes) { return Array.from(new Uint8Array(bytes)).map(x => x.toString(16).padStart(2, "0")).join(""); }
function base64url(bytes) {
  let s = ""; for (const b of new Uint8Array(bytes)) s += String.fromCharCode(b);
  return btoa(s).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function fromBase64url(value) {
  const s = value.replace(/-/g, "+").replace(/_/g, "/");
  const raw = atob(s + "=".repeat((4 - s.length % 4) % 4));
  return Uint8Array.from(raw, c => c.charCodeAt(0));
}
async function sha256(value) { return bytesToHex(await crypto.subtle.digest("SHA-256", encoder.encode(value))); }
function randomHex(size = 16) { const b = new Uint8Array(size); crypto.getRandomValues(b); return bytesToHex(b); }
function nowIso() { return new Date().toISOString(); }
function safeName(name) { return String(name || "file").replace(/[^A-Za-z0-9._ -]/g, "_").slice(0, 120) || "file"; }
function validUsername(value) { return /^[A-Za-z0-9_.-]{3,32}$/.test(String(value || "")); }

function corsHeaders(request, env) {
  const origin = request.headers.get("Origin") || "";
  const configured = String(env.ALLOWED_ORIGINS || "").split(",").map(x => x.trim()).filter(Boolean);
  const allowed = !origin || !configured.length || configured.includes(origin) || origin === "null";
  return {
    "access-control-allow-origin": allowed ? (origin || "*") : "null",
    "access-control-allow-methods": "GET,POST,PATCH,PUT,DELETE,OPTIONS",
    "access-control-allow-headers": "Content-Type,Authorization,X-Nebula-Signature,X-Bootstrap-Key",
    "access-control-max-age": "86400",
    "vary": "Origin"
  };
}


function supabaseServerKey(env) {
  return String(env.SUPABASE_SECRET_KEY || env.SUPABASE_SERVICE_ROLE_KEY || "").trim();
}
function supabaseAuthHeaders(env) {
  const key = supabaseServerKey(env);
  const headers = { apikey: key };
  // New sb_secret_* keys are not JWTs; Supabase requires them on apikey, not Bearer.
  if (key && !key.startsWith("sb_secret_")) headers.authorization = "Bearer " + key;
  return headers;
}

async function db(env, path, method = "GET", body = undefined, extraHeaders = {}) {
  if (!env.SUPABASE_URL || !supabaseServerKey(env)) throw new Error("Supabase chưa được cấu hình. Cần SUPABASE_URL và SUPABASE_SECRET_KEY (hoặc khóa service_role cũ) trong Worker secrets.");
  const url = env.SUPABASE_URL.replace(/\/$/, "") + "/rest/v1/" + path;
  const headers = {
    ...supabaseAuthHeaders(env),
    accept: "application/json",
    ...extraHeaders
  };
  let payload;
  if (body !== undefined) { headers["content-type"] = "application/json"; payload = JSON.stringify(body); }
  const response = await fetch(url, { method, headers, body: payload });
  const raw = await response.text();
  if (!response.ok) throw new Error("Supabase " + response.status + ": " + raw.slice(0, 500));
  if (!raw) return null;
  try { return JSON.parse(raw); } catch { return raw; }
}
function query(parts) { return new URLSearchParams(parts).toString(); }

async function getAppLocked(env) {
  const rows = await db(env, "nebula_app_config?key=eq.app_locked&select=value");
  if (!rows || !rows.length) return false;
  const value = rows[0].value;
  return value === true || value === "true" || (value && value.enabled === true);
}

async function fetchUser(env, token) {
  if (!token || token.length < 10) return null;
  const hash = await sha256(token);
  const params = query({
    token_hash: "eq." + hash,
    status: "eq.active",
    select: "id,account_id,token_type,gemini_enabled,expires_at,account:nebula_accounts!inner(id,username,status,app_locked,gemini_enabled)"
  });
  const rows = await db(env, "nebula_tokens?" + params);
  if (!rows || !rows.length) return null;
  const record = rows[0];
  const account = record.account;
  if (!account) return null;
  if (account.status !== "active" || account.app_locked) {
    throw Object.assign(new Error("Tài khoản đang bị Admin khóa. Token vẫn được giữ; hãy thử lại sau khi được mở khóa."), { status: 403 });
  }
  if (record.expires_at && new Date(record.expires_at).getTime() <= Date.now()) return null;
  if (await getAppLocked(env)) {
    throw Object.assign(new Error("Ứng dụng đang được Admin tạm khóa. Hãy thử lại sau khi được mở khóa."), { status: 403 });
  }
  // last_used_at is telemetry only. A failed update must not block a valid request.
  db(env, "nebula_tokens?id=eq." + record.id, "PATCH", { last_used_at: nowIso() }, { prefer: "return=minimal" }).catch(() => {});
  return { token: record, account };
}

function bearer(request) {
  const value = request.headers.get("Authorization") || "";
  return value.toLowerCase().startsWith("bearer ") ? value.slice(7).trim() : "";
}

async function requireUser(request, env) {
  const user = await fetchUser(env, bearer(request));
  if (!user) throw Object.assign(new Error("Token không hợp lệ, đã hết hạn, bị thu hồi hoặc tài khoản đang khóa."), { status: 401 });
  return user;
}

async function requireGemini(request, env) {
  export default {
  async fetch(request, env) {
    console.log("SUPABASE_CONFIG_CHECK", {
      hasUrl: Boolean(String(env.SUPABASE_URL || "").trim()),
      hasSecretKey: Boolean(supabaseServerKey(env)),
      urlHost: (() => {
        try {
          return new URL(env.SUPABASE_URL).host;
        } catch {
          return "INVALID_OR_EMPTY";
        }
      })()
    });

    const cors = corsHeaders(request, env);
  const user = await requireUser(request, env);
  if (!user.account.gemini_enabled || !user.token.gemini_enabled) {
    throw Object.assign(new Error("Tài khoản hoặc token chưa được Admin cấp quyền sử dụng AI."), { status: 403 });
  }
  if (!env.GEMINI_API_KEY) throw Object.assign(new Error("Gemini API chưa được cấu hình trên Worker."), { status: 503 });
  return user;
}

async function hashPassword(password, saltBytes = undefined, iterations = 210000) {
  const salt = saltBytes || crypto.getRandomValues(new Uint8Array(16));
  const key = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations, hash: "SHA-256" }, key, 256);
  return "pbkdf2$" + iterations + "$" + base64url(salt) + "$" + base64url(bits);
}
async function verifyPassword(password, stored) {
  try {
    const parts = String(stored).split("$");
    if (parts.length !== 4 || parts[0] !== "pbkdf2") return false;
    const expected = fromBase64url(parts[3]);
    const actual = fromBase64url((await hashPassword(password, fromBase64url(parts[2]), Number(parts[1]))).split("$")[3]);
    if (actual.length !== expected.length) return false;
    let mismatch = 0; for (let i = 0; i < actual.length; i++) mismatch |= actual[i] ^ expected[i];
    return mismatch === 0;
  } catch { return false; }
}

async function signAdminToken(env, payload) {
  if (!env.ADMIN_JWT_SECRET) throw new Error("Thiếu ADMIN_JWT_SECRET.");
  const header = base64url(encoder.encode(JSON.stringify({ alg: "HS256", typ: "JWT" })));
  const body = base64url(encoder.encode(JSON.stringify(payload)));
  const unsigned = header + "." + body;
  const key = await crypto.subtle.importKey("raw", encoder.encode(env.ADMIN_JWT_SECRET), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, encoder.encode(unsigned));
  return unsigned + "." + base64url(sig);
}
async function verifyAdminToken(env, token) {
  if (!env.ADMIN_JWT_SECRET || !token) return null;
  try {
    const parts = token.split("."); if (parts.length !== 3) return null;
    const key = await crypto.subtle.importKey("raw", encoder.encode(env.ADMIN_JWT_SECRET), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]);
    const ok = await crypto.subtle.verify("HMAC", key, fromBase64url(parts[2]), encoder.encode(parts[0] + "." + parts[1]));
    if (!ok) return null;
    const payload = JSON.parse(new TextDecoder().decode(fromBase64url(parts[1])));
    if (!payload.exp || payload.exp <= Math.floor(Date.now() / 1000)) return null;
    const rows = await db(env, "nebula_admins?id=eq." + encodeURIComponent(payload.sub) + "&status=eq.active&select=id,username,status");
    return rows && rows[0] ? { ...rows[0] } : null;
  } catch { return null; }
}
async function requireAdmin(request, env) {
  const admin = await verifyAdminToken(env, bearer(request));
  if (!admin) throw Object.assign(new Error("Phiên Admin hết hạn. Vui lòng đăng nhập lại."), { status: 401 });
  return admin;
}
async function audit(env, adminId, event, accountId = null, details = {}) {
  try { await db(env, "nebula_audit_logs", "POST", { admin_id: adminId, account_id: accountId, event, details }, { prefer: "return=minimal" }); } catch { }
}

function makeRawToken() {
  const hex = randomHex(16).toUpperCase();
  return "NBL-" + hex.slice(0, 4) + "-" + hex.slice(4, 8) + "-" + hex.slice(8, 12) + "-" + hex.slice(12, 16) + "-" + hex.slice(16, 24) + "-" + hex.slice(24);
}
async function createToken(env, accountId, type = "admin_issued", days = 30, geminiEnabled = false) {
  const raw = makeRawToken();
  const expiresAt = days > 0 ? new Date(Date.now() + days * 86400000).toISOString() : null;
  const rows = await db(env, "nebula_tokens", "POST", {
    account_id: accountId,
    token_hash: await sha256(raw),
    token_type: type,
    status: "active",
    gemini_enabled: !!geminiEnabled,
    expires_at: expiresAt
  }, { prefer: "return=representation" });
  return { token: raw, record: rows && rows[0] ? rows[0] : null };
}
async function getOrCreateAccount(env, username, displayName = "", initialGeminiEnabled = false) {
  const clean = String(username || "").trim().toLowerCase();
  if (!validUsername(clean)) throw Object.assign(new Error("Tên tài khoản phải dài 3–32 ký tự, gồm chữ, số, dấu chấm, gạch dưới hoặc gạch ngang."), { status: 400 });
  const existing = await db(env, "nebula_accounts?username=eq." + encodeURIComponent(clean) + "&select=*");
  if (existing && existing[0]) return existing[0];
  const created = await db(env, "nebula_accounts", "POST", { username: clean, display_name: displayName || clean, gemini_enabled: !!initialGeminiEnabled }, { prefer: "return=representation" });
  return created[0];
}

function contentsFromHistory(history) {
  const contents = [];
  let systemText = "";
  let current = null;
  for (const item of (Array.isArray(history) ? history.slice(-30) : [])) {
    if (!item || typeof item !== "object") continue;
    const role = String(item.role || "user");
    const text = String(item.content || "").slice(0, 20000);
    if (role === "system") { systemText += (systemText ? "\n" : "") + text; continue; }
    const geminiRole = role === "assistant" || role === "model" ? "model" : "user";
    if (!current || current.role !== geminiRole) { current = { role: geminiRole, parts: [] }; contents.push(current); }
    if (text) current.parts.push({ text });
    const image = String(item.image || "");
    if (image) {
      if (image.length > 7 * 1024 * 1024) throw Object.assign(new Error("Ảnh đính kèm quá lớn."), { status: 413 });
      current.parts.push({ inlineData: { mimeType: "image/jpeg", data: image } });
    }
  }
  return { contents, systemText };
}
function getAllowedModels(env) {
  const defaults = ["gemini-helium", "gemini-4-hydrogen", "gemini-4-neon", "gemini-4-carbon", "gemini-4-argon", "gemini-3.8-flash", "gemini-3.5-flash-lite"];
  const configured = String(env.GEMINI_ALLOWED_MODELS || defaults.join(","))
    .split(",").map(x => x.trim()).filter(x => /^[A-Za-z0-9._-]{3,80}$/.test(x));
  return Array.from(new Set(configured.length ? configured : defaults));
}
async function getConfiguredAiModel(env) {
  const fallback = String(env.GEMINI_MODEL || "gemini-helium").trim();
  try {
    const rows = await db(env, "nebula_app_config?key=eq.gemini_model&select=value");
    const saved = rows && rows[0] ? rows[0].value : "";
    const value = typeof saved === "string" ? saved : (saved && typeof saved.model === "string" ? saved.model : "");
    return getAllowedModels(env).includes(value) ? value : fallback;
  } catch { return fallback; }
}
async function getThinkingEnabled(env) {
  const fallback = String(env.GEMINI_THINKING_ENABLED || "true").toLowerCase() !== "false";
  try {
    const rows = await db(env, "nebula_app_config?key=eq.thinking_enabled&select=value");
    if (!rows || !rows.length) return fallback;
    const value = rows[0].value;
    if (typeof value === "boolean") return value;
    if (typeof value === "string") return value.toLowerCase() === "true";
    return !!(value && value.enabled === true);
  } catch { return fallback; }
}

async function callGemini(env, body) {
  let contents, systemText;
  if (Array.isArray(body.history)) {
    const parsed = contentsFromHistory(body.history); contents = parsed.contents; systemText = parsed.systemText;
  } else {
    contents = [{ role: "user", parts: [{ text: String(body.user || "").slice(0, 20000) }] }];
    if (body.imageBase64) {
      if (String(body.imageBase64).length > 7 * 1024 * 1024) throw Object.assign(new Error("Ảnh đính kèm quá lớn."), { status: 413 });
      contents[0].parts.push({ inlineData: { mimeType: "image/jpeg", data: String(body.imageBase64) } });
    }
    systemText = String(body.system || "").slice(0, 12000);
  }
  if (!contents.length) throw Object.assign(new Error("Nội dung yêu cầu đang trống."), { status: 400 });
  // Clients may choose only from the server-managed allow-list. Never accept an arbitrary model ID.
  const allowedModels = getAllowedModels(env);
  const requestedModel = String(body.model || "").trim();
  const defaultModel = await getConfiguredAiModel(env);
  if (requestedModel && !allowedModels.includes(requestedModel)) {
    throw Object.assign(new Error("Model này chưa được Admin cho phép."), { status: 400 });
  }
  const model = requestedModel || (allowedModels.includes(defaultModel) ? defaultModel : allowedModels[0]);
  const generationConfig = { temperature: 0.35, maxOutputTokens: 8192 };
  const thinkingEnabled = await getThinkingEnabled(env);
  const requestedThinking = String(body.thinkingLevel || "high").toLowerCase();
  const thinkingLevel = ["low", "medium", "high"].includes(requestedThinking) ? requestedThinking : "high";
  if (thinkingEnabled && /^(gemini-(3|4)|gemini-helium)/.test(model)) {
    generationConfig.thinkingConfig = { thinkingLevel: thinkingLevel.toUpperCase() };
  }
  const payload = { contents, generationConfig };
  if (systemText) payload.systemInstruction = { parts: [{ text: systemText }] };
  const response = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + encodeURIComponent(model) + ":generateContent", {
    method: "POST",
    headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
    body: JSON.stringify(payload)
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const detail = data && data.error && data.error.message ? data.error.message : "Gemini chưa xử lý được yêu cầu.";
    throw Object.assign(new Error(detail), { status: response.status >= 500 ? 502 : 400 });
  }
  const parts = data && data.candidates && data.candidates[0] && data.candidates[0].content && data.candidates[0].content.parts;
  const answer = Array.isArray(parts) ? parts.filter(p => p && p.text && !p.thought).map(p => p.text).join("\n").trim() : "";
  if (!answer) throw Object.assign(new Error("Gemini trả về nội dung rỗng."), { status: 502 });
  return answer;
}

async function handleAuthVerify(request, env) {
  const body = await request.json().catch(() => ({}));
  const token = String(body.token || "").trim();
  if (!token) return json({ success: false, message: "Vui lòng nhập token." }, 400);
  if (await getAppLocked(env)) return json({ success: false, message: "Ứng dụng đang được Admin tạm khóa." }, 403);
  const user = await fetchUser(env, token);
  if (!user) return json({ success: false, message: "Token không hợp lệ, đã hết hạn, bị thu hồi hoặc tài khoản đang khóa." }, 401);
  return json({
    success: true,
    account: user.account.username,
    account_id: user.account.id,
    expires_at: user.token.expires_at,
    gemini_enabled: !!(user.account.gemini_enabled && user.token.gemini_enabled),
    message: "Đăng nhập thành công. Chào mừng bạn đến với NEBULA AI."
  });
}

function storageBucket(env) {
  return String(env.SUPABASE_STORAGE_BUCKET || "nebula-files").trim();
}
function storageUrl(env, objectKey) {
  if (!env.SUPABASE_URL || !supabaseServerKey(env)) {
    throw Object.assign(new Error("Thiếu SUPABASE_URL hoặc SUPABASE_SECRET_KEY trong Worker secrets."), { status: 503 });
  }
  const bucket = storageBucket(env);
  if (!/^[A-Za-z0-9._-]{3,100}$/.test(bucket)) {
    throw Object.assign(new Error("SUPABASE_STORAGE_BUCKET không hợp lệ."), { status: 500 });
  }
  const safePath = String(objectKey || "").split("/").map(encodeURIComponent).join("/");
  return env.SUPABASE_URL.replace(/\/$/, "") + "/storage/v1/object/" + encodeURIComponent(bucket) + "/" + safePath;
}
async function storageUpload(env, objectKey, binary, mime) {
  const response = await fetch(storageUrl(env, objectKey), {
    method: "POST",
    headers: {
      ...supabaseAuthHeaders(env),
      "content-type": mime,
      "cache-control": "3600",
      "x-upsert": "false"
    },
    body: binary
  });
  if (!response.ok) {
    const detail = (await response.text()).slice(0, 400);
    const status = response.status === 404 ? 503 : response.status;
    throw Object.assign(new Error("Supabase Storage upload " + response.status + ": " + detail), { status });
  }
}
async function storageDownload(env, objectKey) {
  const response = await fetch(storageUrl(env, objectKey), {
    method: "GET",
    headers: supabaseAuthHeaders(env)
  });
  if (!response.ok) {
    const detail = (await response.text()).slice(0, 300);
    const status = response.status === 404 ? 404 : response.status;
    throw Object.assign(new Error("Supabase Storage download " + response.status + ": " + detail), { status });
  }
  return response;
}
async function storageDelete(env, objectKey) {
  const response = await fetch(storageUrl(env, objectKey), { method: "DELETE", headers: supabaseAuthHeaders(env) });
  if (!response.ok && response.status !== 404) {
    const detail = (await response.text()).slice(0, 250);
    throw new Error("Supabase Storage delete " + response.status + ": " + detail);
  }
}

async function handleFiles(request, env, user, url) {
  if (request.method === "GET" && url.pathname === "/files") {
    const rows = await db(env, "nebula_files?account_id=eq." + user.account.id + "&select=id,name,mime,size_bytes,created_at&order=created_at.desc&limit=100");
    return json({ success: true, files: (rows || []).map(f => ({ ...f, size_label: Math.max(1, Math.round(Number(f.size_bytes || 0) / 1024)) + " KB" })) });
  }
  if (request.method === "POST" && url.pathname === "/files/upload") {
    const body = await request.json().catch(() => ({}));
    const name = safeName(body.name);
    const mime = String(body.mime || "application/octet-stream").toLowerCase();
    const allowed = new Set(["application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/msword", "text/plain", "image/jpeg", "image/png", "image/webp"]);
    if (!allowed.has(mime)) throw Object.assign(new Error("Định dạng tệp chưa được hỗ trợ."), { status: 415 });
    const base64 = String(body.base64 || "");
    if (!base64 || base64.length > Math.ceil(MAX_FILE_BYTES * 4 / 3) + 10) throw Object.assign(new Error("Tệp trống hoặc vượt giới hạn 5 MB."), { status: 413 });
    let binary;
    try { const raw = atob(base64); if (raw.length > MAX_FILE_BYTES) throw new Error("large"); binary = Uint8Array.from(raw, c => c.charCodeAt(0)); }
    catch { throw Object.assign(new Error("Dữ liệu tệp không hợp lệ hoặc vượt 5 MB."), { status: 400 }); }
    const id = crypto.randomUUID();
    // Private object path: every account has its own folder and every upload gets a random id.
    const key = user.account.id + "/" + id + "/" + name;
    await storageUpload(env, key, binary, mime);
    try {
      const rows = await db(env, "nebula_files", "POST", { id, account_id: user.account.id, object_key: key, name, mime, size_bytes: binary.length }, { prefer: "return=representation" });
      return json({ success: true, file: rows && rows[0] ? rows[0] : { id, name }, message: "Đã tải tệp lên Supabase Storage (kho riêng tư)." });
    } catch (error) {
      // Roll back the uploaded object if its metadata row could not be saved.
      try { await storageDelete(env, key); } catch { /* preserve the original error */ }
      throw error;
    }
  }
  const match = url.pathname.match(/^\/files\/([0-9a-f-]{36})$/i);
  if (request.method === "GET" && match) {
    const rows = await db(env, "nebula_files?id=eq." + match[1] + "&account_id=eq." + user.account.id + "&select=*");
    if (!rows || !rows[0]) return json({ success: false, message: "Không tìm thấy tệp." }, 404);
    const object = await storageDownload(env, rows[0].object_key);
    return new Response(object.body, { headers: {
      "content-type": rows[0].mime,
      "content-disposition": "attachment; filename*=UTF-8''" + encodeURIComponent(rows[0].name),
      "cache-control": "private, no-store"
    }});
  }
  return json({ success: false, message: "Không tìm thấy API tệp." }, 404);
}

async function adminRoute(request, env, url) {
  const path = url.pathname;
  if (path === "/admin/bootstrap" && request.method === "POST") {
    if (!env.ADMIN_BOOTSTRAP_KEY || request.headers.get("X-Bootstrap-Key") !== env.ADMIN_BOOTSTRAP_KEY)
      return json({ success: false, message: "Bootstrap key không đúng." }, 403);
    const count = await db(env, "nebula_admins?select=id");
    if (count && count.length) return json({ success: false, message: "Admin đã được khởi tạo. Hãy đăng nhập." }, 409);
    const body = await request.json().catch(() => ({}));
    const username = String(body.username || "").trim().toLowerCase();
    const password = String(body.password || "");
    if (!/^[a-z0-9_.-]{3,32}$/.test(username) || password.length < 12)
      return json({ success: false, message: "Tên Admin 3–32 ký tự; mật khẩu tối thiểu 12 ký tự." }, 400);
    const rows = await db(env, "nebula_admins", "POST", { username, password_hash: await hashPassword(password) }, { prefer: "return=representation" });
    return json({ success: true, admin: { id: rows[0].id, username }, message: "Đã tạo Admin đầu tiên. Đăng nhập để tiếp tục." });
  }
  if (path === "/admin/login" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const username = String(body.username || "").trim().toLowerCase();
    const rows = await db(env, "nebula_admins?username=eq." + encodeURIComponent(username) + "&status=eq.active&select=id,username,password_hash");
    if (!rows || !rows[0] || !await verifyPassword(String(body.password || ""), rows[0].password_hash))
      return json({ success: false, message: "Tên đăng nhập hoặc mật khẩu không đúng." }, 401);
    await db(env, "nebula_admins?id=eq." + rows[0].id, "PATCH", { last_login_at: nowIso() }, { prefer: "return=minimal" });
    const token = await signAdminToken(env, { sub: rows[0].id, exp: Math.floor(Date.now() / 1000) + 8 * 60 * 60 });
    return json({ success: true, token, admin: { id: rows[0].id, username: rows[0].username } });
  }

  const admin = await requireAdmin(request, env);
  if (path === "/admin/me" && request.method === "GET") return json({ success: true, admin });
  if (path === "/admin/overview" && request.method === "GET") {
    const [accounts, tokens, orders, appLocked] = await Promise.all([
      db(env, "nebula_accounts?select=id"), db(env, "nebula_tokens?status=eq.active&select=id"),
      db(env, "nebula_orders?status=eq.pending&select=id"), getAppLocked(env)
    ]);
    return json({ success: true, overview: { accounts: accounts.length, active_tokens: tokens.length, pending_orders: orders.length, app_locked: appLocked } });
  }
  if (path === "/admin/ai-model" && request.method === "GET") {
    return json({ success: true, model: await getConfiguredAiModel(env), models: getAllowedModels(env), thinking_enabled: await getThinkingEnabled(env) });
  }
  if (path === "/admin/ai-model" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const model = String(body.model || "").trim();
    if (!getAllowedModels(env).includes(model)) return json({ success: false, message: "Model không nằm trong GEMINI_ALLOWED_MODELS." }, 400);
    const thinkingEnabled = typeof body.thinking_enabled === "boolean" ? body.thinking_enabled : await getThinkingEnabled(env);
    await db(env, "nebula_app_config", "POST", [
      { key: "gemini_model", value: model, updated_at: nowIso() },
      { key: "thinking_enabled", value: thinkingEnabled, updated_at: nowIso() }
    ], { prefer: "resolution=merge-duplicates,return=minimal" });
    await audit(env, admin.id, "ai.settings.update", null, { model, thinking_enabled: thinkingEnabled });
    return json({ success: true, model, thinking_enabled: thinkingEnabled, message: "Đã lưu model Gemini và thiết lập Thinking." });
  }
  if (path === "/admin/accounts" && request.method === "GET") {
    const rows = await db(env, "nebula_accounts?select=id,username,display_name,status,app_locked,gemini_enabled,created_at&order=created_at.desc&limit=500");
    return json({ success: true, accounts: rows || [] });
  }
  if (path === "/admin/accounts" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const account = await getOrCreateAccount(env, body.username, body.display_name, !!body.gemini_enabled);
    if (typeof body.gemini_enabled === "boolean" && account.gemini_enabled !== body.gemini_enabled) {
      await db(env, "nebula_accounts?id=eq." + account.id, "PATCH", { gemini_enabled: body.gemini_enabled, updated_at: nowIso() }, { prefer: "return=minimal" });
      account.gemini_enabled = body.gemini_enabled;
    }
    const days = Math.max(1, Math.min(3650, Number(body.days || 30)));
    const issued = await createToken(env, account.id, "admin_issued", days, !!body.gemini_enabled);
    await audit(env, admin.id, "account.create_and_token.issue", account.id, { username: account.username, days });
    return json({ success: true, account, issued_token: issued.token, expires_at: issued.record && issued.record.expires_at,
      message: "Đã tạo tài khoản và cấp token. Hãy sao chép token ngay; máy chủ chỉ lưu bản băm." }, 201);
  }
  const accountMatch = path.match(/^\/admin\/accounts\/([0-9a-f-]{36})$/i);
  if (accountMatch && request.method === "PATCH") {
    const body = await request.json().catch(() => ({}));
    const patch = {};
    if (body.status === "active" || body.status === "locked") patch.status = body.status;
    if (typeof body.app_locked === "boolean") patch.app_locked = body.app_locked;
    if (typeof body.gemini_enabled === "boolean") patch.gemini_enabled = body.gemini_enabled;
    if (typeof body.display_name === "string") patch.display_name = body.display_name.slice(0, 80);
    patch.updated_at = nowIso();
    const rows = await db(env, "nebula_accounts?id=eq." + accountMatch[1], "PATCH", patch, { prefer: "return=representation" });
    if (!rows || !rows[0]) return json({ success: false, message: "Không tìm thấy tài khoản." }, 404);
    await audit(env, admin.id, "account.update", accountMatch[1], patch);
    return json({ success: true, account: rows[0] });
  }
  if (path === "/admin/tokens" && request.method === "GET") {
    const accountId = url.searchParams.get("account_id");
    const filter = accountId ? "&account_id=eq." + encodeURIComponent(accountId) : "";
    const rows = await db(env, "nebula_tokens?select=id,account_id,token_type,status,gemini_enabled,expires_at,created_at,last_used_at&order=created_at.desc&limit=500" + filter);
    return json({ success: true, tokens: rows || [] });
  }
  if (path === "/admin/tokens" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    if (!body.account_id) return json({ success: false, message: "Thiếu account_id." }, 400);
    const days = Math.max(1, Math.min(3650, Number(body.days || 30)));
    const issued = await createToken(env, body.account_id, body.token_type || "admin_issued", days, !!body.gemini_enabled);
    await audit(env, admin.id, "token.issue", body.account_id, { days, type: body.token_type || "admin_issued" });
    return json({ success: true, token: issued.token, record: issued.record, message: "Token đã cấp. Hãy sao chép ngay." }, 201);
  }
  const revokeMatch = path.match(/^\/admin\/tokens\/([0-9a-f-]{36})\/revoke$/i);
  if (revokeMatch && request.method === "POST") {
    const rows = await db(env, "nebula_tokens?id=eq." + revokeMatch[1], "PATCH", { status: "revoked" }, { prefer: "return=representation" });
    await audit(env, admin.id, "token.revoke", rows && rows[0] ? rows[0].account_id : null, { token_id: revokeMatch[1] });
    return json({ success: true, message: "Đã thu hồi token." });
  }
  if (path === "/admin/app-lock" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const locked = !!body.locked;
    await db(env, "nebula_app_config", "POST", { key: "app_locked", value: locked, updated_at: nowIso() }, { prefer: "resolution=merge-duplicates,return=minimal" });
    await audit(env, admin.id, locked ? "app.lock" : "app.unlock");
    return json({ success: true, app_locked: locked, message: locked ? "Đã khóa ứng dụng trên toàn hệ thống." : "Đã mở khóa ứng dụng." });
  }
  if (path === "/admin/gemini" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    if (body.scope === "account" && body.id && typeof body.enabled === "boolean") {
      await db(env, "nebula_accounts?id=eq." + body.id, "PATCH", { gemini_enabled: body.enabled, updated_at: nowIso() }, { prefer: "return=minimal" });
      await audit(env, admin.id, "gemini.account.permission", body.id, { enabled: body.enabled });
    } else if (body.scope === "token" && body.id && typeof body.enabled === "boolean") {
      await db(env, "nebula_tokens?id=eq." + body.id, "PATCH", { gemini_enabled: body.enabled }, { prefer: "return=minimal" });
      await audit(env, admin.id, "gemini.token.permission", null, { token_id: body.id, enabled: body.enabled });
    } else return json({ success: false, message: "Yêu cầu quyền Gemini không hợp lệ." }, 400);
    return json({ success: true, message: "Đã cập nhật quyền Gemini." });
  }
  if (path === "/admin/products" && request.method === "GET") {
    return json({ success: true, products: await db(env, "nebula_products?select=*&order=created_at.desc") });
  }
  if (path === "/admin/products" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    if (!body.name || Number(body.price_amount) < 0) return json({ success: false, message: "Tên hoặc giá sản phẩm không hợp lệ." }, 400);
    const rows = await db(env, "nebula_products", "POST", {
      name: String(body.name).slice(0, 80), description: String(body.description || "").slice(0, 500),
      price_amount: Math.round(Number(body.price_amount || 0)), currency: "VND",
      token_days: Math.max(1, Math.min(3650, Number(body.token_days || 30))), token_gemini_enabled: !!body.token_gemini_enabled,
      active: body.active !== false
    }, { prefer: "return=representation" });
    return json({ success: true, product: rows[0] }, 201);
  }
  const productMatch = path.match(/^\/admin\/products\/([0-9a-f-]{36})$/i);
  if (productMatch && request.method === "PATCH") {
    const body = await request.json().catch(() => ({}));
    const patch = {};
    if (typeof body.active === "boolean") patch.active = body.active;
    if (typeof body.name === "string" && body.name.trim()) patch.name = body.name.trim().slice(0, 80);
    if (typeof body.description === "string") patch.description = body.description.slice(0, 500);
    if (Number.isFinite(Number(body.price_amount)) && body.price_amount !== "") patch.price_amount = Math.max(0, Math.round(Number(body.price_amount)));
    if (Number.isFinite(Number(body.token_days)) && body.token_days !== "") patch.token_days = Math.max(1, Math.min(3650, Math.round(Number(body.token_days))));
    if (typeof body.token_gemini_enabled === "boolean") patch.token_gemini_enabled = body.token_gemini_enabled;
    if (!Object.keys(patch).length) return json({ success: false, message: "Không có trường hợp lệ để cập nhật." }, 400);
    const rows = await db(env, "nebula_products?id=eq." + productMatch[1], "PATCH", patch, { prefer: "return=representation" });
    if (!rows || !rows.length) return json({ success: false, message: "Không tìm thấy gói sản phẩm." }, 404);
    await audit(env, admin.id, "product.update", null, { product_id: productMatch[1], fields: Object.keys(patch) });
    return json({ success: true, product: rows[0] });
  }
  const extendMatch = path.match(/^\/admin\/tokens\/([0-9a-f-]{36})\/extend$/i);
  if (extendMatch && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const days = Math.max(1, Math.min(3650, Number(body.days || 30)));
    const existing = await db(env, "nebula_tokens?id=eq." + extendMatch[1] + "&status=eq.active&select=id,account_id,expires_at");
    if (!existing || !existing[0]) return json({ success: false, message: "Không tìm thấy token đang hoạt động." }, 404);
    const base = existing[0].expires_at && new Date(existing[0].expires_at).getTime() > Date.now() ? new Date(existing[0].expires_at).getTime() : Date.now();
    const expiresAt = new Date(base + days * 86400000).toISOString();
    await db(env, "nebula_tokens?id=eq." + extendMatch[1], "PATCH", { expires_at: expiresAt }, { prefer: "return=minimal" });
    await audit(env, admin.id, "token.extend", existing[0].account_id, { token_id: extendMatch[1], days, expires_at: expiresAt });
    return json({ success: true, expires_at: expiresAt, message: "Đã gia hạn token." });
  }
  if (path === "/admin/getkey-codes" && request.method === "GET") {
    const rows = await db(env, "nebula_getkey_claims?select=id,status,token_days,gemini_enabled,expires_at,created_at&order=created_at.desc&limit=100");
    return json({ success: true, codes: rows || [] });
  }
  if (path === "/admin/getkey-codes" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const days = Math.max(1, Math.min(365, Number(body.token_days || 1)));
    const validHours = Math.max(1, Math.min(720, Number(body.valid_hours || 72)));
    const rawCode = "NBLFREE-" + randomHex(8).toUpperCase();
    const expires = new Date(Date.now() + validHours * 3600000).toISOString();
    const rows = await db(env, "nebula_getkey_claims", "POST", {
      claim_code_hash: await sha256(rawCode), status: "pending", token_days: days,
      gemini_enabled: !!body.gemini_enabled, expires_at: expires
    }, { prefer: "return=representation" });
    await audit(env, admin.id, "getkey.code.issue", null, { days, valid_hours: validHours });
    return json({ success: true, code: rawCode, record: rows && rows[0] ? rows[0] : null,
      message: "Đã tạo mã miễn phí. Mã chỉ hiện một lần." }, 201);
  }
  if (path === "/admin/orders" && request.method === "GET") {
    const rows = await db(env, "nebula_orders?select=id,buyer_username,amount,currency,status,payment_reference,created_at,paid_at,product:nebula_products(name)&order=created_at.desc&limit=200");
    return json({ success: true, orders: rows || [] });
  }
  const markPaidMatch = path.match(/^\/admin\/orders\/([0-9a-f-]{36})\/mark-paid$/i);
  if (markPaidMatch && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const reference = String(body.payment_reference || "ADMIN_MANUAL").slice(0, 120);
    const rows = await db(env, "nebula_orders?id=eq." + markPaidMatch[1] + "&status=eq.pending", "PATCH",
      { status: "paid", payment_reference: reference, paid_at: nowIso() }, { prefer: "return=representation" });
    if (!rows || !rows.length) return json({ success: false, message: "Đơn không tồn tại hoặc đã được xử lý." }, 409);
    await audit(env, admin.id, "order.mark_paid_manual", rows[0].account_id, { order_id: rows[0].id, payment_reference: reference });
    return json({ success: true, message: "Đã xác nhận đơn hàng. Người mua có thể bấm nhận token trong trang cửa hàng." });
  }
  return json({ success: false, message: "Không tìm thấy Admin API." }, 404);
}

async function storeRoute(request, env, url) {
  if (url.pathname === "/store/products" && request.method === "GET") {
    const rows = await db(env, "nebula_products?active=eq.true&select=id,name,description,price_amount,currency,token_days,token_gemini_enabled&order=price_amount.asc");
    return json({ success: true, products: rows || [] });
  }
  if (url.pathname === "/store/orders" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const products = await db(env, "nebula_products?id=eq." + encodeURIComponent(body.product_id || "") + "&active=eq.true&select=*");
    if (!products || !products[0]) return json({ success: false, message: "Gói dịch vụ không còn khả dụng." }, 404);
    const product = products[0];
    const account = await getOrCreateAccount(env, body.username, "", !!product.token_gemini_enabled);
    const claimSecret = randomHex(24);
    const rows = await db(env, "nebula_orders", "POST", {
      account_id: account.id, product_id: product.id, buyer_username: account.username,
      amount: product.price_amount, currency: product.currency, status: "pending",
      claim_secret_hash: await sha256(claimSecret)
    }, { prefer: "return=representation" });
    let checkoutUrl = "";
    if (env.PAYMENT_CHECKOUT_URL) checkoutUrl = String(env.PAYMENT_CHECKOUT_URL).replaceAll("{order_id}", rows[0].id).replaceAll("{amount}", String(product.price_amount));
    return json({ success: true, order_id: rows[0].id, claim_secret: claimSecret, checkout_url: checkoutUrl,
      message: checkoutUrl ? "Đơn hàng đã tạo. Tiếp tục thanh toán ở cổng thanh toán." : "Đơn hàng đã tạo ở trạng thái chờ thanh toán." }, 201);
  }
  if (url.pathname === "/store/claim" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const orderId = String(body.order_id || ""); const secret = String(body.claim_secret || "");
    if (!/^[0-9a-f-]{36}$/i.test(orderId) || secret.length < 24) return json({ success: false, message: "Thông tin nhận token không hợp lệ." }, 400);
    const orders = await db(env, "nebula_orders?id=eq." + orderId + "&claim_secret_hash=eq." + await sha256(secret) + "&select=*");
    if (!orders || !orders[0]) return json({ success: false, message: "Không tìm thấy đơn hàng hoặc mã nhận token không đúng." }, 404);
    const order = orders[0];
    if (order.status !== "paid") return json({ success: false, pending: true, message: "Đơn hàng chưa được xác nhận thanh toán." }, 409);
    if (order.token_claimed_at) return json({ success: false, message: "Token đơn hàng này đã được nhận. Liên hệ Admin nếu bạn mất token." }, 409);
    const claimed = await db(env, "nebula_orders?id=eq." + order.id + "&token_claimed_at=is.null&status=eq.paid", "PATCH", { token_claimed_at: nowIso() }, { prefer: "return=representation" });
    if (!claimed || !claimed.length) return json({ success: false, message: "Token của đơn hàng đã được nhận." }, 409);
    const products = await db(env, "nebula_products?id=eq." + order.product_id + "&select=token_days,token_gemini_enabled");
    const product = products && products[0] ? products[0] : { token_days: 30, token_gemini_enabled: false };
    const issued = await createToken(env, order.account_id, "paid", product.token_days, !!product.token_gemini_enabled);
    await db(env, "nebula_orders?id=eq." + order.id, "PATCH", { token_id: issued.record && issued.record.id }, { prefer: "return=minimal" });
    return json({ success: true, token: issued.token, expires_at: issued.record && issued.record.expires_at, message: "Đã phát hành token. Hãy sao chép và lưu ở nơi an toàn." });
  }
  return json({ success: false, message: "Không tìm thấy Store API." }, 404);
}

async function getkeyRoute(request, env, url) {
  if (url.pathname === "/getkey/config" && request.method === "GET") {
    return json({ success: true, mode: "admin_code", message: "Nhập mã miễn phí được Admin cấp để nhận token." });
  }
  if (url.pathname === "/getkey/claim" && request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const username = String(body.username || "").trim().toLowerCase();
    const claimCode = String(body.claim_code || "").trim().toUpperCase();
    if (!validUsername(username) || claimCode.length < 8) return json({ success: false, message: "Vui lòng nhập username và mã cấp token hợp lệ." }, 400);
    const claimHash = await sha256(claimCode);
    const matches = await db(env, "nebula_getkey_claims?claim_code_hash=eq." + claimHash + "&status=eq.pending&select=*");
    if (!matches || !matches[0]) return json({ success: false, message: "Mã không đúng hoặc đã được sử dụng." }, 404);
    const claim = matches[0];
    if (claim.expires_at && new Date(claim.expires_at).getTime() <= Date.now()) {
      await db(env, "nebula_getkey_claims?id=eq." + claim.id, "PATCH", { status: "rejected" }, { prefer: "return=minimal" });
      return json({ success: false, message: "Mã cấp token đã hết hạn." }, 410);
    }
    const account = await getOrCreateAccount(env, username, "", !!claim.gemini_enabled);
    const claimed = await db(env, "nebula_getkey_claims?id=eq." + claim.id + "&status=eq.pending", "PATCH",
      { status: "completed", account_id: account.id }, { prefer: "return=representation" });
    if (!claimed || !claimed.length) return json({ success: false, message: "Mã này vừa được sử dụng. Hãy kiểm tra lại." }, 409);
    const days = Math.max(1, Math.min(365, Number(claim.token_days || 1)));
    const issued = await createToken(env, account.id, "getkey", days, !!claim.gemini_enabled);
    await db(env, "nebula_getkey_claims?id=eq." + claim.id, "PATCH", { token_id: issued.record && issued.record.id }, { prefer: "return=minimal" });
    return json({ success: true, token: issued.token, expires_at: issued.record && issued.record.expires_at,
      message: "Đã cấp token miễn phí. Hãy sao chép và lưu lại." }, 201);
  }
  return json({ success: false, message: "Không tìm thấy GetKey API." }, 404);
}

async function paymentWebhook(request, env) {
  if (!env.PAYMENT_WEBHOOK_SECRET) return json({ success: false, message: "Payment webhook chưa được cấu hình." }, 503);
  const raw = await request.text();
  const signature = request.headers.get("X-Nebula-Signature") || "";
  const key = await crypto.subtle.importKey("raw", encoder.encode(env.PAYMENT_WEBHOOK_SECRET), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const expected = bytesToHex(await crypto.subtle.sign("HMAC", key, encoder.encode(raw)));
  if (signature.toLowerCase() !== expected.toLowerCase()) return json({ success: false, message: "Chữ ký webhook không hợp lệ." }, 401);
  const body = JSON.parse(raw);
  if (body.status !== "paid" || !body.order_id) return json({ success: true, ignored: true });
  const orders = await db(env, "nebula_orders?id=eq." + encodeURIComponent(body.order_id) + "&status=eq.pending&select=*");
  if (!orders || !orders[0]) return json({ success: true, message: "Đơn hàng đã được xử lý hoặc không tồn tại." });
  const order = orders[0];
  await db(env, "nebula_orders?id=eq." + order.id, "PATCH", { status: "paid", payment_reference: String(body.payment_reference || "").slice(0, 120), paid_at: nowIso() }, { prefer: "return=minimal" });
  // Buyer claims the one-time token using order_id + claim_secret returned at checkout creation.
  return json({ success: true, message: "Đã xác nhận thanh toán. Người mua có thể nhận token trên trang cửa hàng." });
}

async function handleHistory(request, env, user, url) {
  if (request.method === "GET") {
    const rows = await db(env, "nebula_conversations?account_id=eq." + user.account.id + "&select=id,title,messages,created_at,updated_at&order=updated_at.desc&limit=100");
    return json({ success: true, conversations: rows || [] });
  }
  if (request.method === "POST") {
    const body = await request.json().catch(() => ({}));
    const messages = Array.isArray(body.messages) ? body.messages.slice(-100) : [];
    const id = body.id && /^[0-9a-f-]{36}$/i.test(body.id) ? body.id : crypto.randomUUID();
    const payload = { id, account_id: user.account.id, title: String(body.title || "Cuộc trò chuyện mới").slice(0, 120), messages, updated_at: nowIso() };
    const rows = await db(env, "nebula_conversations", "POST", payload, { prefer: "resolution=merge-duplicates,return=representation" });
    return json({ success: true, conversation: rows && rows[0] ? rows[0] : payload });
  }
  return json({ success: false, message: "Không hỗ trợ phương thức này." }, 405);
}

export default {
  async fetch(request, env) {
    const cors = corsHeaders(request, env);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors });
    const url = new URL(request.url);
    try {
      let response;
      if (url.pathname === "/health" && request.method === "GET") response = json({ success: true, service: "nebula-ai-api", status: "online", version: "4.1.0" });
      else if (url.pathname === "/auth/verify" && request.method === "POST") response = await handleAuthVerify(request, env);
      else if (url.pathname.startsWith("/admin/")) response = await adminRoute(request, env, url);
      else if (url.pathname.startsWith("/store/")) response = await storeRoute(request, env, url);
      else if (url.pathname.startsWith("/getkey/")) response = await getkeyRoute(request, env, url);
      else if (url.pathname === "/webhooks/payment" && request.method === "POST") response = await paymentWebhook(request, env);
      else if (url.pathname === "/ai/models" && request.method === "GET") {
        const user = await requireGemini(request, env);
        response = json({ success: true, models: getAllowedModels(env), default_model: await getConfiguredAiModel(env), thinking_enabled: await getThinkingEnabled(env), account: user.account.username });
      } else if (url.pathname === "/ai/chat" || url.pathname === "/ai/generate") {
        const user = await requireGemini(request, env);
        const body = await request.json().catch(() => ({}));
        const answer = await callGemini(env, body);
        response = json({ success: true, text: answer, account: user.account.username });
      } else if (url.pathname === "/history") {
        const user = await requireUser(request, env); response = await handleHistory(request, env, user, url);
      } else if (url.pathname === "/files" || url.pathname === "/files/upload" || url.pathname.startsWith("/files/")) {
        const user = await requireUser(request, env); response = await handleFiles(request, env, user, url);
      } else response = json({ success: false, message: "Không tìm thấy API." }, 404);
      const headers = new Headers(response.headers);
      Object.entries(cors).forEach(([k, v]) => headers.set(k, v));
      return new Response(response.body, { status: response.status, statusText: response.statusText, headers });
    } catch (error) {
      const status = Number(error && error.status) || 500;
      const message = status >= 500 ? (String(error && error.message || "Server error").includes("Supabase") || String(error && error.message || "").includes("chưa được cấu hình") ? error.message : "Máy chủ gặp lỗi. Vui lòng thử lại sau.") : error.message;
      const response = json({ success: false, message }, status, cors);
      return response;
    }
  }
};
