const PIXIV_API_ORIGIN = 'https://app-api.pixiv.net';
const PIXIV_OAUTH_ORIGIN = 'https://oauth.secure.pixiv.net';
const PIXIV_REDIRECT_URI = 'https://app-api.pixiv.net/web/v1/users/auth/pixiv/callback';
const PIXIV_USER_AGENT = 'PixivAndroidApp/5.0.234 (Android 14; Pixel 8)';
const MAX_JSON_BODY_BYTES = 16 * 1024;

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

// Pure-JS RFC 1321 MD5 (works in all Cloudflare Workers isolates without nodejs_compat)
function md5Hex(input) {
  const bytes = new TextEncoder().encode(input);
  const len = bytes.length;
  const wordCount = (((len + 8) >> 6) + 1) * 16;
  const words = new Uint32Array(wordCount);
  for (let i = 0; i < len; i++) words[i >> 2] |= bytes[i] << ((i % 4) * 8);
  words[len >> 2] |= 0x80 << ((len % 4) * 8);
  words[wordCount - 2] = len * 8;

  const s = [
    7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
    5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
    4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
    6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
  ];
  const k = new Uint32Array(64);
  for (let i = 0; i < 64; i++) k[i] = Math.floor(Math.abs(Math.sin(i + 1)) * 0x100000000);

  let a0 = 0x67452301;
  let b0 = 0xefcdab89;
  let c0 = 0x98badcfe;
  let d0 = 0x10325476;

  for (let i = 0; i < wordCount; i += 16) {
    let a = a0, b = b0, c = c0, d = d0;
    for (let j = 0; j < 64; j++) {
      let f, g;
      if (j < 16) { f = (b & c) | (~b & d); g = j; }
      else if (j < 32) { f = (d & b) | (~d & c); g = (5 * j + 1) % 16; }
      else if (j < 48) { f = b ^ c ^ d; g = (3 * j + 5) % 16; }
      else { f = c ^ (b | ~d); g = (7 * j) % 16; }
      const temp = d;
      d = c;
      c = b;
      const x = (a + f + k[j] + words[i + g]) >>> 0;
      b = (b + ((x << s[j]) | (x >>> (32 - s[j])))) >>> 0;
      a = temp;
    }
    a0 = (a0 + a) >>> 0;
    b0 = (b0 + b) >>> 0;
    c0 = (c0 + c) >>> 0;
    d0 = (d0 + d) >>> 0;
  }

  return [a0, b0, c0, d0]
    .map((w) =>
      [0, 8, 16, 24].map((shift) => ((w >>> shift) & 0xff).toString(16).padStart(2, '0')).join('')
    )
    .join('');
}

function base64UrlEncode(bytes) {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function formatUtcIsoTime(date = new Date()) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getUTCFullYear()}-${pad(date.getUTCMonth() + 1)}-${pad(date.getUTCDate())}T${pad(date.getUTCHours())}:${pad(date.getUTCMinutes())}:${pad(date.getUTCSeconds())}+00:00`;
}

function buildPixivHeaders(env, extra = {}, { includeReferer = true } = {}) {
  const isoTime = formatUtcIsoTime();
  const headers = {
    'User-Agent': PIXIV_USER_AGENT,
    'App-OS': 'android',
    'App-OS-Version': '14',
    'App-Version': '5.0.234',
    'Accept-Language': 'ja_JP',
    'X-Client-Time': isoTime,
    ...extra,
  };
  if (includeReferer) {
    headers['Referer'] = 'https://app-api.pixiv.net/';
  }
  const salt = String(env.PIXIV_HASH_SALT || '').trim();
  if (salt) {
    headers['X-Client-Hash'] = md5Hex(isoTime + salt);
  }
  return headers;
}

function buildOAuthErrorResponse(upstream, text, data, env, fallbackPrefix, corsHeaders) {
  const contentType = String(upstream.headers.get('content-type') || '').toLowerCase();
  const isHtml = contentType.includes('text/html') || /^\s*<!doctype|^\s*<html/i.test(text);
  const hasSalt = Boolean(String(env.PIXIV_HASH_SALT || '').trim());

  let detail =
    data?.errors?.system?.message ||
    data?.error_description ||
    data?.message ||
    data?.error ||
    '';

  if (!detail && isHtml) {
    const titleMatch = text.match(/<title[^>]*>([^<]{1,120})<\/title>/i);
    detail = titleMatch
      ? `HTML応答 (${titleMatch[1].trim()})`
      : 'HTML応答（WAFまたはボット対策によるブロックの可能性）';
  }

  let message = `${fallbackPrefix} (HTTP ${upstream.status})`;
  if (upstream.status === 403 && !hasSalt) {
    message = 'Worker secrets に PIXIV_HASH_SALT が未設定のため認証が拒否されました (HTTP 403)';
  } else if (upstream.status === 403 && isHtml) {
    message = 'pixiv側またはWAFがCloudflare Workersからの認証リクエストを拒否しました (HTTP 403)';
  }

  return jsonResponse(
    {
      error: 'oauth_failed',
      message,
      detail: String(detail || '').slice(0, 240),
      upstreamStatus: upstream.status,
      upstreamContentType: contentType.split(';')[0] || 'unknown',
      hashSaltConfigured: hasSalt,
    },
    upstream.status,
    corsHeaders
  );
}

function getCorsHeaders(request, env) {
  const origin = request.headers.get('Origin');
  if (!origin) return {};
  const allowed = new Set(
    String(env.ALLOWED_ORIGINS || '')
      .split(',')
      .map((s) => s.trim().replace(/\/+$/, ''))
      .filter(Boolean)
  );
  if (allowed.has(origin)) {
    return {
      'Access-Control-Allow-Origin': origin,
      'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
      'Access-Control-Allow-Headers': 'Authorization, Content-Type',
      'Access-Control-Max-Age': '86400',
      'Vary': 'Origin',
    };
  }
  return {};
}

function jsonResponse(data, status, corsHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store',
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'no-referrer',
      ...corsHeaders,
    },
  });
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
  const host = parsed.hostname.toLowerCase();
  if (host !== 'pximg.net' && !host.endsWith('.pximg.net')) return null;
  if (parsed.username || parsed.password) return null;
  if (parsed.port && parsed.port !== '443') return null;
  return parsed;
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

async function readJsonBody(request) {
  const text = await request.text();
  if (new TextEncoder().encode(text).length > MAX_JSON_BODY_BYTES) {
    const err = new Error('PAYLOAD_TOO_LARGE');
    err.status = 413;
    throw err;
  }
  if (!text.trim()) return {};
  try {
    return JSON.parse(text);
  } catch {
    const err = new Error('INVALID_JSON');
    err.status = 400;
    throw err;
  }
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

async function handlePkceUrl(corsHeaders) {
  const verifierBytes = new Uint8Array(32);
  crypto.getRandomValues(verifierBytes);
  const codeVerifier = base64UrlEncode(verifierBytes);
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(codeVerifier));
  const codeChallenge = base64UrlEncode(new Uint8Array(digest));
  const loginUrl = `${PIXIV_API_ORIGIN}/web/v1/login?code_challenge=${encodeURIComponent(codeChallenge)}&code_challenge_method=S256&client=pixiv-android`;
  return jsonResponse({ loginUrl, codeVerifier }, 200, corsHeaders);
}

async function handleOAuthExchange(request, env, corsHeaders) {
  const clientId = String(env.PIXIV_CLIENT_ID || '').trim();
  const clientSecret = String(env.PIXIV_CLIENT_SECRET || '').trim();
  if (!clientId || !clientSecret) {
    return jsonResponse(
      { error: 'server_not_configured', message: 'Worker secrets に PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を設定してください。' },
      503,
      corsHeaders
    );
  }

  let body;
  try {
    body = await readJsonBody(request);
  } catch (err) {
    return jsonResponse({ error: err.message }, err.status || 400, corsHeaders);
  }

  const rawCode = String(body.code || '').trim();
  const codeVerifier = String(body.codeVerifier || '').trim();

  let code = rawCode;
  if (rawCode.includes('code=')) {
    try {
      const parsed = new URL(rawCode);
      code = parsed.searchParams.get('code') || rawCode;
    } catch {
      const m = rawCode.match(/(?:^|[?&])code=([^&\s#]+)/);
      if (m) code = decodeURIComponent(m[1]);
    }
  }

  if (!code || !codeVerifier) {
    return jsonResponse({ error: 'missing_params', message: '認可コードまたは認証セッションが不足しています。' }, 400, corsHeaders);
  }

  const form = new URLSearchParams({
    client_id: clientId,
    client_secret: clientSecret,
    grant_type: 'authorization_code',
    code,
    code_verifier: codeVerifier,
    redirect_uri: PIXIV_REDIRECT_URI,
    include_policy: 'true',
  });

  try {
    const upstream = await fetch(`${PIXIV_OAUTH_ORIGIN}/auth/token`, {
      method: 'POST',
      headers: buildPixivHeaders(
        env,
        { 'Content-Type': 'application/x-www-form-urlencoded' },
        { includeReferer: false }
      ),
      body: form.toString(),
      redirect: 'manual',
    });
    const text = await upstream.text();
    let data = {};
    try {
      data = JSON.parse(text);
    } catch {
      data = {};
    }
    if (!upstream.ok) {
      return buildOAuthErrorResponse(upstream, text, data, env, 'Pixiv認証に失敗しました', corsHeaders);
    }
    const normalized = normalizeAuthPayload(data);
    if (!normalized.accessToken || !normalized.user) {
      return jsonResponse({ error: 'invalid_oauth_response', message: 'トークンまたはユーザー情報の取得に失敗しました。' }, 502, corsHeaders);
    }
    return jsonResponse(normalized, 200, corsHeaders);
  } catch {
    return jsonResponse({ error: 'upstream_error', message: 'Pixiv認証サーバーへの接続に失敗しました。' }, 502, corsHeaders);
  }
}

async function handleOAuthRefresh(request, env, corsHeaders) {
  const clientId = String(env.PIXIV_CLIENT_ID || '').trim();
  const clientSecret = String(env.PIXIV_CLIENT_SECRET || '').trim();
  if (!clientId || !clientSecret) {
    return jsonResponse(
      { error: 'server_not_configured', message: 'Worker secrets に PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を設定してください。' },
      503,
      corsHeaders
    );
  }

  let body;
  try {
    body = await readJsonBody(request);
  } catch (err) {
    return jsonResponse({ error: err.message }, err.status || 400, corsHeaders);
  }

  const refreshToken = String(body.refreshToken || '').trim();
  if (!refreshToken) {
    return jsonResponse({ error: 'missing_refresh_token', message: 'Refresh Token を入力してください。' }, 400, corsHeaders);
  }

  const form = new URLSearchParams({
    client_id: clientId,
    client_secret: clientSecret,
    grant_type: 'refresh_token',
    refresh_token: refreshToken,
    include_policy: 'true',
  });

  try {
    const upstream = await fetch(`${PIXIV_OAUTH_ORIGIN}/auth/token`, {
      method: 'POST',
      headers: buildPixivHeaders(
        env,
        { 'Content-Type': 'application/x-www-form-urlencoded' },
        { includeReferer: false }
      ),
      body: form.toString(),
      redirect: 'manual',
    });
    const text = await upstream.text();
    let data = {};
    try {
      data = JSON.parse(text);
    } catch {
      data = {};
    }
    if (!upstream.ok) {
      return buildOAuthErrorResponse(upstream, text, data, env, 'トークン認証に失敗しました', corsHeaders);
    }
    const normalized = normalizeAuthPayload(data);
    if (!normalized.accessToken) {
      return jsonResponse({ error: 'invalid_oauth_response', message: 'Access Token の取得に失敗しました。' }, 502, corsHeaders);
    }
    return jsonResponse(normalized, 200, corsHeaders);
  } catch {
    return jsonResponse({ error: 'upstream_error', message: 'Pixiv認証サーバーへの接続に失敗しました。' }, 502, corsHeaders);
  }
}

async function handlePixivProxy(request, url, env, corsHeaders) {
  const endpoint = url.pathname.replace(/^\/api\/pixiv\//, '');
  const method = request.method;
  const isAllowed =
    (method === 'GET' && ALLOWED_GET_ENDPOINTS.has(endpoint)) ||
    (method === 'POST' && ALLOWED_POST_ENDPOINTS.has(endpoint));

  if (!isAllowed) {
    return jsonResponse({ error: 'endpoint_not_allowed', message: '許可されていないAPIエンドポイントです。' }, 404, corsHeaders);
  }

  const targetUrl = new URL(`/${endpoint}`, PIXIV_API_ORIGIN);
  if (targetUrl.origin !== PIXIV_API_ORIGIN) {
    return jsonResponse({ error: 'invalid_target' }, 400, corsHeaders);
  }
  if (method === 'GET') {
    for (const [k, v] of url.searchParams.entries()) targetUrl.searchParams.append(k, v);
  }

  const authHeader = request.headers.get('Authorization') || '';
  const extraHeaders = authHeader.startsWith('Bearer ') ? { Authorization: authHeader } : {};
  let body;

  if (method === 'POST') {
    try {
      const json = await readJsonBody(request);
      const form = new URLSearchParams();
      for (const [k, v] of Object.entries(json)) {
        if (v !== undefined && v !== null) form.append(k, String(v));
      }
      extraHeaders['Content-Type'] = 'application/x-www-form-urlencoded';
      body = form.toString();
    } catch (err) {
      return jsonResponse({ error: err.message }, err.status || 400, corsHeaders);
    }
  }

  try {
    const upstream = await fetch(targetUrl.toString(), {
      method,
      headers: buildPixivHeaders(env, extraHeaders),
      body,
      redirect: 'manual',
    });
    const text = await upstream.text();
    return new Response(text, {
      status: upstream.status,
      headers: {
        'Content-Type': upstream.headers.get('content-type') || 'application/json; charset=utf-8',
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
        'Referrer-Policy': 'no-referrer',
        ...corsHeaders,
      },
    });
  } catch {
    return jsonResponse({ error: 'upstream_error', message: 'Pixiv API への接続に失敗しました。' }, 502, corsHeaders);
  }
}

async function handleImageProxy(url, asDownload, corsHeaders) {
  const safeUrl = parseSafeImageUrl(url.searchParams.get('url') || '');
  if (!safeUrl) {
    return jsonResponse({ error: 'invalid_image_url', message: '無効な画像URLです。' }, 400, corsHeaders);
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
      return new Response('Image fetch failed', {
        status: upstream.status,
        headers: { 'Content-Type': 'text/plain; charset=utf-8', ...corsHeaders },
      });
    }
    const contentType = upstream.headers.get('content-type') || 'application/octet-stream';
    if (!contentType.toLowerCase().startsWith('image/')) {
      return jsonResponse({ error: 'unsupported_media_type' }, 415, corsHeaders);
    }

    const headers = {
      'Content-Type': contentType,
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'no-referrer',
      ...corsHeaders,
    };
    if (asDownload) {
      const filename = sanitizeDownloadFilename(url.searchParams.get('filename'), contentType);
      headers['Content-Disposition'] = `attachment; filename*=UTF-8''${encodeURIComponent(filename)}`;
      headers['Cache-Control'] = 'no-store';
    } else {
      headers['Cache-Control'] = 'public, max-age=86400';
    }
    return new Response(upstream.body, { status: 200, headers });
  } catch {
    return new Response('Image upstream error', {
      status: 502,
      headers: { 'Content-Type': 'text/plain; charset=utf-8', ...corsHeaders },
    });
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const corsHeaders = getCorsHeaders(request, env);

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders });
    }

    if (url.pathname === '/api/health' && request.method === 'GET') {
      return jsonResponse(
        {
          ok: true,
          runtime: 'cloudflare-workers',
          app: 'PxEsora Web',
          version: '3.0.0',
          oauthConfigured: Boolean(env.PIXIV_CLIENT_ID && env.PIXIV_CLIENT_SECRET),
          hashSaltConfigured: Boolean(env.PIXIV_HASH_SALT),
        },
        200,
        corsHeaders
      );
    }

    if (url.pathname === '/api/auth/pkce-url' && request.method === 'GET') {
      return handlePkceUrl(corsHeaders);
    }

    if (url.pathname === '/api/auth/exchange' && request.method === 'POST') {
      return handleOAuthExchange(request, env, corsHeaders);
    }

    if (url.pathname === '/api/auth/refresh' && request.method === 'POST') {
      return handleOAuthRefresh(request, env, corsHeaders);
    }

    if (url.pathname.startsWith('/api/pixiv/') && (request.method === 'GET' || request.method === 'POST')) {
      return handlePixivProxy(request, url, env, corsHeaders);
    }

    if (url.pathname === '/api/image' && request.method === 'GET') {
      return handleImageProxy(url, false, corsHeaders);
    }

    if (url.pathname === '/api/download' && request.method === 'GET') {
      return handleImageProxy(url, true, corsHeaders);
    }

    return jsonResponse({ error: 'not_found' }, 404, corsHeaders);
  },
};

export { md5Hex, parseSafeImageUrl, sanitizeDownloadFilename };
