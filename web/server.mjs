import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const PUBLIC_DIR = path.resolve(__dirname, 'public');

// Load local web/.env without external dependencies (existing process.env values take precedence)
function loadDotEnv() {
  const envPath = path.join(__dirname, '.env');
  if (!fs.existsSync(envPath)) return;
  const content = fs.readFileSync(envPath, 'utf8');
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#')) continue;
    const eqIndex = line.indexOf('=');
    if (eqIndex <= 0) continue;
    const key = line.slice(0, eqIndex).trim();
    let value = line.slice(eqIndex + 1).trim();
    if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
      value = value.slice(1, -1);
    }
    if (!Object.prototype.hasOwnProperty.call(process.env, key)) {
      process.env[key] = value;
    }
  }
}

loadDotEnv();

const PORT = Number.parseInt(process.env.PORT || '3000', 10);
const HOST = process.env.HOST || '127.0.0.1';
const PIXIV_CLIENT_ID = (process.env.PIXIV_CLIENT_ID || '').trim();
const PIXIV_CLIENT_SECRET = (process.env.PIXIV_CLIENT_SECRET || '').trim();
const PIXIV_HASH_SALT = (process.env.PIXIV_HASH_SALT || '').trim();

const PIXIV_API_ORIGIN = 'https://app-api.pixiv.net';
const PIXIV_OAUTH_ORIGIN = 'https://oauth.secure.pixiv.net';
const PIXIV_REDIRECT_URI = 'https://app-api.pixiv.net/web/v1/users/auth/pixiv/callback';
const PIXIV_USER_AGENT = 'PixivAndroidApp/5.0.234 (Android 14; Pixel 8)';
const MAX_JSON_BODY_BYTES = 16 * 1024;
const PKCE_TTL_MS = 10 * 60 * 1000;

const ALLOWED_GET_ENDPOINTS = new Set([
  'v1/illust/recommended',
  'v2/illust/follow',
  'v1/illust/ranking',
  'v1/manga/recommended',
  'v1/search/illust',
  'v1/search/user',
  'v2/search/autocomplete',
  'v1/trending-tags/illust',
  'v1/illust/detail',
  'v2/illust/related',
  'v1/user/detail',
  'v1/user/illusts',
  'v1/user/bookmarks/illust',
  'v1/user/bookmark-tags/illust',
  'v1/user/browsing-history/illusts',
  'v1/user/following',
  'v1/mute/list',
]);

const ALLOWED_POST_ENDPOINTS = new Set([
  'v2/illust/bookmark/add',
  'v1/illust/bookmark/delete',
  'v1/user/follow/add',
  'v1/user/follow/delete',
]);

const ALLOWED_ORIGINS = new Set(
  (process.env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((s) => s.trim().replace(/\/+$/, ''))
    .filter(Boolean)
);

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
};

// Short-lived in-memory PKCE verifier storage (never persisted to disk)
const pkceSessions = new Map();

function prunePkceSessions() {
  const now = Date.now();
  for (const [id, entry] of pkceSessions.entries()) {
    if (now - entry.createdAt > PKCE_TTL_MS) {
      pkceSessions.delete(id);
    }
  }
}

function formatUtcIsoTime(date = new Date()) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())}T${pad(date.getUTCHours())}:${pad(date.getUTCMinutes())}:${pad(date.getUTCSeconds())}+00:00`;
}

function buildPixivHeaders(extra = {}) {
  const isoTime = formatUtcIsoTime();
  const headers = {
    'User-Agent': PIXIV_USER_AGENT,
    'App-OS': 'android',
    'App-OS-Version': '14',
    'App-Version': '5.0.234',
    'Accept-Language': 'ja_JP',
    'Referer': 'https://app-api.pixiv.net/',
    'X-Client-Time': isoTime,
    ...extra,
  };
  if (PIXIV_HASH_SALT) {
    headers['X-Client-Hash'] = crypto
      .createHash('md5')
      .update(isoTime + PIXIV_HASH_SALT, 'utf8')
      .digest('hex');
  }
  return headers;
}

function base64UrlEncode(buf) {
  return buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function isAllowedImageHost(hostname) {
  const h = hostname.toLowerCase();
  return h === 'pximg.net' || h.endsWith('.pximg.net');
}

function parseSafeImageUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== 'string') return null;
  let parsed;
  try {
    parsed = new URL(rawUrl);
  } catch {
    return null;
  }
  if (parsed.protocol !== 'https:') return null;
  if (!isAllowedImageHost(parsed.hostname)) return null;
  if (parsed.username || parsed.password) return null;
  if (parsed.port && parsed.port !== '443') return null;
  return parsed;
}

function applySecurityHeaders(res) {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader(
    'Content-Security-Policy',
    "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; connect-src 'self'; font-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'"
  );
}

function applyCorsIfConfigured(req, res) {
  const origin = req.headers.origin;
  if (origin && ALLOWED_ORIGINS.has(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  }
}

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.statusCode = status;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');
  res.end(body);
}

function readBody(req, maxBytes = MAX_JSON_BODY_BYTES) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error('PAYLOAD_TOO_LARGE'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

async function readJsonBody(req) {
  const raw = await readBody(req);
  if (!raw.trim()) return {};
  try {
    return JSON.parse(raw);
  } catch {
    throw new Error('INVALID_JSON');
  }
}

function sanitizeDownloadFilename(rawName, contentType) {
  const extByType = {
    'image/jpeg': '.jpg',
    'image/png': '.png',
    'image/webp': '.webp',
    'image/gif': '.gif',
  };
  const fallbackExt = extByType[(contentType || '').split(';')[0].trim().toLowerCase()] || '.jpg';
  const cleaned = String(rawName || 'pxesora_image')
    .replace(/[\\/:*?"<>|\u0000-\u001f]+/g, '_')
    .replace(/^\.+/, '')
    .trim()
    .slice(0, 120);
  const base = cleaned || 'pxesora_image';
  return /\.(jpe?g|png|webp|gif)$/i.test(base) ? base : `${base}${fallbackExt}`;
}

function extractAuthHeader(req) {
  const header = req.headers.authorization;
  if (!header || typeof header !== 'string') return '';
  return header.startsWith('Bearer ') ? header : '';
}

function normalizeAuthPayload(data) {
  const effective = data?.response && typeof data.response === 'object' ? data.response : data;
  const userRaw = effective?.user || data?.user || null;
  const user = userRaw
    ? {
        id: Number(userRaw.id) || 0,
        name: String(userRaw.name || ''),
        account: String(userRaw.account || ''),
        avatarUrl:
          userRaw.profile_image_urls?.px_170x170 ||
          userRaw.profile_image_urls?.px_50x50 ||
          userRaw.profile_image_urls?.medium ||
          'https://s.pximg.net/common/images/no_profile.png',
        isPremium: Boolean(userRaw.is_premium),
      }
    : null;
  return {
    accessToken: String(effective?.access_token || data?.access_token || ''),
    refreshToken: String(effective?.refresh_token || data?.refresh_token || ''),
    expiresIn: Number(effective?.expires_in || data?.expires_in || 3600),
    user,
  };
}

async function handleOAuthPkceUrl(res) {
  prunePkceSessions();
  const verifier = base64UrlEncode(crypto.randomBytes(32));
  const challenge = base64UrlEncode(crypto.createHash('sha256').update(verifier, 'ascii').digest());
  const sessionId = crypto.randomBytes(18).toString('base64url');
  pkceSessions.set(sessionId, { verifier, createdAt: Date.now() });
  const loginUrl = `${PIXIV_API_ORIGIN}/web/v1/login?code_challenge=${encodeURIComponent(challenge)}&code_challenge_method=S256&client=pixiv-android`;
  sendJson(res, 200, { loginUrl, sessionId });
}

async function handleOAuthExchange(req, res) {
  if (!PIXIV_CLIENT_ID || !PIXIV_CLIENT_SECRET) {
    sendJson(res, 503, {
      error: 'server_not_configured',
      message: 'web/.env に PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を設定してサーバーを再起動してください。',
    });
    return;
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    sendJson(res, err.message === 'PAYLOAD_TOO_LARGE' ? 413 : 400, { error: err.message });
    return;
  }

  const rawCode = String(body.code || '').trim();
  const sessionId = String(body.sessionId || '').trim();
  let codeVerifier = String(body.codeVerifier || '').trim();

  // Accept either bare code or full callback URL pasted by user
  let code = rawCode;
  if (rawCode.includes('code=')) {
    try {
      const parsed = new URL(rawCode);
      code = parsed.searchParams.get('code') || rawCode;
    } catch {
      const m = rawCode.match(/[?&]code=([^&\s]+)/);
      if (m) code = decodeURIComponent(m[1]);
    }
  }

  if (!code) {
    sendJson(res, 400, { error: 'missing_code', message: '認可コード（またはリダイレクトURL）を入力してください。' });
    return;
  }

  if (!codeVerifier && sessionId) {
    prunePkceSessions();
    const entry = pkceSessions.get(sessionId);
    if (entry) {
      codeVerifier = entry.verifier;
      pkceSessions.delete(sessionId);
    }
  }

  if (!codeVerifier) {
    sendJson(res, 400, {
      error: 'missing_verifier',
      message: '認証セッションが見つかりません。もう一度ログインURLを開き直してください。',
    });
    return;
  }

  const form = new URLSearchParams({
    client_id: PIXIV_CLIENT_ID,
    client_secret: PIXIV_CLIENT_SECRET,
    grant_type: 'authorization_code',
    code,
    code_verifier: codeVerifier,
    redirect_uri: PIXIV_REDIRECT_URI,
    include_policy: 'true',
  });

  try {
    const upstream = await fetch(`${PIXIV_OAUTH_ORIGIN}/auth/token`, {
      method: 'POST',
      headers: buildPixivHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' }),
      body: form.toString(),
      redirect: 'manual',
    });
    const text = await upstream.text();
    let data = {};
    try {
      data = JSON.parse(text);
    } catch {
      data = { raw: text.slice(0, 300) };
    }
    if (!upstream.ok) {
      sendJson(res, upstream.status, {
        error: 'oauth_failed',
        message: `Pixiv認証に失敗しました (HTTP ${upstream.status})`,
        detail: data?.errors?.system?.message || data?.error || '',
      });
      return;
    }
    const normalized = normalizeAuthPayload(data);
    if (!normalized.accessToken || !normalized.user) {
      sendJson(res, 502, { error: 'invalid_oauth_response', message: 'トークンまたはユーザー情報の取得に失敗しました。' });
      return;
    }
    sendJson(res, 200, normalized);
  } catch {
    sendJson(res, 502, { error: 'upstream_error', message: 'Pixiv認証サーバーへの接続に失敗しました。' });
  }
}

async function handleOAuthRefresh(req, res) {
  if (!PIXIV_CLIENT_ID || !PIXIV_CLIENT_SECRET) {
    sendJson(res, 503, {
      error: 'server_not_configured',
      message: 'web/.env に PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を設定してサーバーを再起動してください。',
    });
    return;
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    sendJson(res, err.message === 'PAYLOAD_TOO_LARGE' ? 413 : 400, { error: err.message });
    return;
  }

  const refreshToken = String(body.refreshToken || '').trim();
  if (!refreshToken) {
    sendJson(res, 400, { error: 'missing_refresh_token', message: 'Refresh Token を入力してください。' });
    return;
  }

  const form = new URLSearchParams({
    client_id: PIXIV_CLIENT_ID,
    client_secret: PIXIV_CLIENT_SECRET,
    grant_type: 'refresh_token',
    refresh_token: refreshToken,
    include_policy: 'true',
  });

  try {
    const upstream = await fetch(`${PIXIV_OAUTH_ORIGIN}/auth/token`, {
      method: 'POST',
      headers: buildPixivHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' }),
      body: form.toString(),
      redirect: 'manual',
    });
    const text = await upstream.text();
    let data = {};
    try {
      data = JSON.parse(text);
    } catch {
      data = { raw: text.slice(0, 300) };
    }
    if (!upstream.ok) {
      sendJson(res, upstream.status, {
        error: 'refresh_failed',
        message: `トークン認証に失敗しました (HTTP ${upstream.status})`,
        detail: data?.errors?.system?.message || data?.error || '',
      });
      return;
    }
    const normalized = normalizeAuthPayload(data);
    if (!normalized.accessToken) {
      sendJson(res, 502, { error: 'invalid_oauth_response', message: 'Access Token の取得に失敗しました。' });
      return;
    }
    sendJson(res, 200, normalized);
  } catch {
    sendJson(res, 502, { error: 'upstream_error', message: 'Pixiv認証サーバーへの接続に失敗しました。' });
  }
}

async function handlePixivProxy(req, res, requestUrl) {
  const endpoint = requestUrl.pathname.replace(/^\/api\/pixiv\//, '');
  const method = req.method || 'GET';

  const isAllowed =
    (method === 'GET' && ALLOWED_GET_ENDPOINTS.has(endpoint)) ||
    (method === 'POST' && ALLOWED_POST_ENDPOINTS.has(endpoint));

  if (!isAllowed) {
    sendJson(res, 404, { error: 'endpoint_not_allowed', message: '許可されていないAPIエンドポイントです。' });
    return;
  }

  const targetUrl = new URL(`/${endpoint}`, PIXIV_API_ORIGIN);
  if (targetUrl.origin !== PIXIV_API_ORIGIN) {
    sendJson(res, 400, { error: 'invalid_target' });
    return;
  }
  if (method === 'GET') {
    for (const [key, value] of requestUrl.searchParams.entries()) {
      targetUrl.searchParams.append(key, value);
    }
  }

  const authHeader = extractAuthHeader(req);
  const headers = buildPixivHeaders(authHeader ? { Authorization: authHeader } : {});
  let upstreamBody;

  if (method === 'POST') {
    try {
      const json = await readJsonBody(req);
      const form = new URLSearchParams();
      for (const [k, v] of Object.entries(json)) {
        if (v !== undefined && v !== null) {
          form.append(k, String(v));
        }
      }
      headers['Content-Type'] = 'application/x-www-form-urlencoded';
      upstreamBody = form.toString();
    } catch (err) {
      sendJson(res, err.message === 'PAYLOAD_TOO_LARGE' ? 413 : 400, { error: err.message });
      return;
    }
  }

  try {
    const upstream = await fetch(targetUrl.toString(), {
      method,
      headers,
      body: upstreamBody,
      redirect: 'manual',
    });
    const text = await upstream.text();
    res.statusCode = upstream.status;
    res.setHeader('Content-Type', upstream.headers.get('content-type') || 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    res.end(text);
  } catch {
    sendJson(res, 502, { error: 'upstream_error', message: 'Pixiv API への接続に失敗しました。' });
  }
}

async function handleImageProxy(res, requestUrl, asDownload = false) {
  const safeUrl = parseSafeImageUrl(requestUrl.searchParams.get('url') || '');
  if (!safeUrl) {
    sendJson(res, 400, { error: 'invalid_image_url', message: '無効な画像URLです。' });
    return;
  }

  try {
    const upstream = await fetch(safeUrl.toString(), {
      method: 'GET',
      headers: {
        'User-Agent': PIXIV_USER_AGENT,
        'Referer': 'https://app-api.pixiv.net/',
      },
      redirect: 'manual',
    });

    if (!upstream.ok) {
      res.statusCode = upstream.status;
      res.setHeader('Content-Type', 'text/plain; charset=utf-8');
      res.end('Image fetch failed');
      return;
    }

    const contentType = upstream.headers.get('content-type') || 'application/octet-stream';
    if (!contentType.toLowerCase().startsWith('image/')) {
      sendJson(res, 415, { error: 'unsupported_media_type' });
      return;
    }

    const buffer = Buffer.from(await upstream.arrayBuffer());
    res.statusCode = 200;
    res.setHeader('Content-Type', contentType);
    res.setHeader('X-Content-Type-Options', 'nosniff');
    if (asDownload) {
      const filename = sanitizeDownloadFilename(requestUrl.searchParams.get('filename'), contentType);
      res.setHeader('Content-Disposition', `attachment; filename*=UTF-8''${encodeURIComponent(filename)}`);
      res.setHeader('Cache-Control', 'no-store');
    } else {
      res.setHeader('Cache-Control', 'public, max-age=86400');
    }
    res.end(buffer);
  } catch {
    res.statusCode = 502;
    res.setHeader('Content-Type', 'text/plain; charset=utf-8');
    res.end('Image upstream error');
  }
}

function handleStatic(res, requestUrl) {
  let reqPath = '/';
  try {
    reqPath = decodeURIComponent(requestUrl.pathname);
  } catch {
    res.statusCode = 400;
    res.end('Bad Request');
    return;
  }

  const relative = reqPath === '/' ? 'index.html' : reqPath.replace(/^\/+/, '');
  const resolved = path.resolve(PUBLIC_DIR, relative);

  if (!resolved.startsWith(PUBLIC_DIR + path.sep) && resolved !== path.join(PUBLIC_DIR, 'index.html')) {
    res.statusCode = 403;
    res.end('Forbidden');
    return;
  }

  let targetFile = resolved;
  if (!fs.existsSync(targetFile) || fs.statSync(targetFile).isDirectory()) {
    // Only fall back to index.html for navigation routes without file extension
    if (!path.extname(relative)) {
      targetFile = path.join(PUBLIC_DIR, 'index.html');
    } else {
      res.statusCode = 404;
      res.setHeader('Content-Type', 'text/plain; charset=utf-8');
      res.end('Not Found');
      return;
    }
  }

  const ext = path.extname(targetFile).toLowerCase();
  const contentType = MIME_TYPES[ext] || 'application/octet-stream';
  res.statusCode = 200;
  res.setHeader('Content-Type', contentType);
  res.setHeader('Cache-Control', ext === '.html' ? 'no-cache' : 'public, max-age=3600');
  fs.createReadStream(targetFile).pipe(res);
}

const server = http.createServer(async (req, res) => {
  applySecurityHeaders(res);
  applyCorsIfConfigured(req, res);

  if (req.method === 'OPTIONS') {
    res.statusCode = 204;
    res.end();
    return;
  }

  let requestUrl;
  try {
    requestUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  } catch {
    sendJson(res, 400, { error: 'invalid_url' });
    return;
  }

  const { pathname } = requestUrl;

  if (pathname === '/api/health' && req.method === 'GET') {
    sendJson(res, 200, {
      ok: true,
      app: 'PxEsora Web',
      version: '3.0.0',
      oauthConfigured: Boolean(PIXIV_CLIENT_ID && PIXIV_CLIENT_SECRET),
      hashSaltConfigured: Boolean(PIXIV_HASH_SALT),
    });
    return;
  }

  if (pathname === '/api/auth/pkce-url' && req.method === 'GET') {
    await handleOAuthPkceUrl(res);
    return;
  }

  if (pathname === '/api/auth/exchange' && req.method === 'POST') {
    await handleOAuthExchange(req, res);
    return;
  }

  if (pathname === '/api/auth/refresh' && req.method === 'POST') {
    await handleOAuthRefresh(req, res);
    return;
  }

  if (pathname.startsWith('/api/pixiv/') && (req.method === 'GET' || req.method === 'POST')) {
    await handlePixivProxy(req, res, requestUrl);
    return;
  }

  if (pathname === '/api/image' && req.method === 'GET') {
    await handleImageProxy(res, requestUrl, false);
    return;
  }

  if (pathname === '/api/download' && req.method === 'GET') {
    await handleImageProxy(res, requestUrl, true);
    return;
  }

  if (req.method === 'GET' || req.method === 'HEAD') {
    handleStatic(res, requestUrl);
    return;
  }

  sendJson(res, 405, { error: 'method_not_allowed' });
});

server.listen(PORT, HOST, () => {
  console.log(`PxEsora Web listening on http://${HOST}:${PORT}`);
  if (!PIXIV_CLIENT_ID || !PIXIV_CLIENT_SECRET || !PIXIV_HASH_SALT) {
    console.warn('Warning: Set PIXIV_CLIENT_ID, PIXIV_CLIENT_SECRET, and PIXIV_HASH_SALT in web/.env for full OAuth/API support.');
  }
});
