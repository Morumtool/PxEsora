import { getOffsetFromNextUrl, resolveApiUrl } from './utils.js';

const PKCE_VERIFIER_KEY = 'pxesora_pending_pkce_verifier';
const PKCE_SESSION_KEY = 'pxesora_pending_pkce_session';

// Tokens stay strictly in JS memory (never written to localStorage/sessionStorage)
const session = {
  accessToken: '',
  refreshToken: '',
  user: null,
  pkceSessionId: '',
  pkceCodeVerifier: '',
};

let bookmarkQueue = Promise.resolve();
let lastBookmarkAt = 0;

export function getAuthUser() {
  return session.user;
}

export function isLoggedIn() {
  return Boolean(session.accessToken && session.user && !session.user.isGuest);
}

export function clearAuthSession() {
  session.accessToken = '';
  session.refreshToken = '';
  session.user = null;
  session.pkceSessionId = '';
  session.pkceCodeVerifier = '';
  try {
    sessionStorage.removeItem(PKCE_VERIFIER_KEY);
    sessionStorage.removeItem(PKCE_SESSION_KEY);
  } catch {
    // ignore
  }
}

function setAuthFromResponse(data) {
  session.accessToken = data.accessToken || '';
  session.refreshToken = data.refreshToken || session.refreshToken || '';
  session.user = data.user ? { ...data.user, isGuest: false } : null;
  return session.user;
}

export function normalizeIllust(dto) {
  const tags = (dto.tags || []).map((t) => (typeof t === 'string' ? t : t?.name || '')).filter(Boolean);
  const tagLower = tags.map((t) => t.toLowerCase());
  const isR18 = Number(dto.x_restrict) === 1 || tagLower.includes('r-18') || tagLower.includes('r18');
  const isR18G = Number(dto.x_restrict) === 2 || tagLower.includes('r-18g') || tagLower.includes('r18g');
  const isAiGenerated = Number(dto.illust_ai_type) === 2;
  const width = Number(dto.width) || 1;
  const height = Number(dto.height) || 1;
  const totalBookmarks = Number(dto.total_bookmarks) || 0;
  const totalViews = Number(dto.total_view) || 0;
  const totalLikes = Number(dto.total_likes ?? Math.round(totalBookmarks * 0.72));
  const bookmarkRatePercent = totalViews > 0 ? (totalBookmarks / totalViews) * 100 : 0;

  const metaPages = Array.isArray(dto.meta_pages) && dto.meta_pages.length > 0
    ? dto.meta_pages.map((p) => ({
        mediumUrl: p.image_urls?.medium || dto.image_urls?.medium || '',
        largeUrl: p.image_urls?.large || dto.image_urls?.large || '',
        originalUrl: p.image_urls?.original || p.image_urls?.large || '',
      }))
    : [
        {
          mediumUrl: dto.image_urls?.medium || dto.image_urls?.square_medium || '',
          largeUrl: dto.image_urls?.large || dto.image_urls?.medium || '',
          originalUrl: dto.meta_single_page?.original_image_url || dto.image_urls?.large || '',
        },
      ];

  const user = dto.user || {};
  return {
    id: Number(dto.id) || 0,
    title: String(dto.title || ''),
    type: String(dto.type || 'illust'),
    caption: String(dto.caption || ''),
    createDate: String(dto.create_date || ''),
    pageCount: Number(dto.page_count) || metaPages.length || 1,
    width,
    height,
    aspectRatio: height > 0 ? width / height : 1,
    totalViews,
    totalBookmarks,
    totalLikes,
    bookmarkRatePercent,
    isBookmarked: Boolean(dto.is_bookmarked),
    isR18,
    isR18G,
    isAiGenerated,
    tags,
    squareMediumUrl: dto.image_urls?.square_medium || dto.image_urls?.medium || '',
    mediumUrl: dto.image_urls?.medium || dto.image_urls?.square_medium || '',
    largeUrl: dto.image_urls?.large || dto.image_urls?.medium || '',
    originalUrl: dto.meta_single_page?.original_image_url || metaPages[0]?.originalUrl || dto.image_urls?.large || '',
    pages: metaPages,
    author: {
      id: Number(user.id) || 0,
      name: String(user.name || ''),
      account: String(user.account || ''),
      avatarUrl:
        user.profile_image_urls?.medium ||
        user.profile_image_urls?.px_170x170 ||
        'https://s.pximg.net/common/images/no_profile.png',
      isFollowed: Boolean(user.is_followed),
    },
  };
}

export function normalizeUserPreview(item) {
  const user = item?.user || item || {};
  return {
    id: Number(user.id) || 0,
    name: String(user.name || ''),
    account: String(user.account || ''),
    avatarUrl:
      user.profile_image_urls?.medium ||
      user.profile_image_urls?.px_170x170 ||
      'https://s.pximg.net/common/images/no_profile.png',
    isFollowed: Boolean(user.is_followed),
    illusts: Array.isArray(item?.illusts) ? item.illusts.slice(0, 3).map(normalizeIllust) : [],
  };
}

async function rawRequest(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  if (session.accessToken) {
    headers.Authorization = `Bearer ${session.accessToken}`;
  }
  const target = path.startsWith('http://') || path.startsWith('https://') ? path : resolveApiUrl(path);
  const res = await fetch(target, { ...options, headers });
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { raw: text };
  }
  if (!res.ok) {
    const baseMsg = data?.message || data?.errors?.system?.message || data?.error || `HTTP ${res.status}`;
    const detail = data?.detail && !String(baseMsg).includes(String(data.detail)) ? ` / ${data.detail}` : '';
    const err = new Error(`${baseMsg}${detail}`);
    err.status = res.status;
    err.data = data;
    throw err;
  }
  return data;
}

async function pixivGet(endpoint, params = {}) {
  const paramsObj = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && v !== '') {
      paramsObj.set(k, String(v));
    }
  }
  const qs = paramsObj.toString();
  const path = `/api/pixiv/${endpoint}${qs ? `?${qs}` : ''}`;
  try {
    return await rawRequest(path, { method: 'GET' });
  } catch (err) {
    if (err.status === 401 && session.refreshToken) {
      await refreshSession();
      return rawRequest(path, { method: 'GET' });
    }
    throw err;
  }
}

async function pixivPost(endpoint, body = {}) {
  const execute = () =>
    rawRequest(`/api/pixiv/${endpoint}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
  try {
    return await execute();
  } catch (err) {
    if (err.status === 401 && session.refreshToken) {
      await refreshSession();
      return execute();
    }
    throw err;
  }
}

export async function checkServerHealth() {
  return rawRequest('/api/health', { method: 'GET' });
}

export async function createPkceLoginUrl() {
  const data = await rawRequest('/api/auth/pkce-url', { method: 'GET' });
  session.pkceSessionId = data.sessionId || '';
  session.pkceCodeVerifier = data.codeVerifier || '';
  try {
    if (session.pkceCodeVerifier) sessionStorage.setItem(PKCE_VERIFIER_KEY, session.pkceCodeVerifier);
    if (session.pkceSessionId) sessionStorage.setItem(PKCE_SESSION_KEY, session.pkceSessionId);
  } catch {
    // ignore
  }
  return data.loginUrl;
}

export async function exchangePkceCode(codeInput) {
  let verifier = session.pkceCodeVerifier;
  let sessionId = session.pkceSessionId;
  try {
    if (!verifier) verifier = sessionStorage.getItem(PKCE_VERIFIER_KEY) || '';
    if (!sessionId) sessionId = sessionStorage.getItem(PKCE_SESSION_KEY) || '';
  } catch {
    // ignore
  }
  const data = await rawRequest('/api/auth/exchange', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      code: codeInput,
      sessionId,
      codeVerifier: verifier,
    }),
  });
  session.pkceSessionId = '';
  session.pkceCodeVerifier = '';
  try {
    sessionStorage.removeItem(PKCE_VERIFIER_KEY);
    sessionStorage.removeItem(PKCE_SESSION_KEY);
  } catch {
    // ignore
  }
  return setAuthFromResponse(data);
}

export async function loginWithRefreshToken(refreshToken) {
  const data = await rawRequest('/api/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken }),
  });
  return setAuthFromResponse(data);
}

export async function refreshSession() {
  if (!session.refreshToken) throw new Error('セッションが期限切れです');
  const data = await rawRequest('/api/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: session.refreshToken }),
  });
  return setAuthFromResponse(data);
}

export async function fetchRecommended(offset = null) {
  const data = await pixivGet('v1/illust/recommended', { include_ranking_label: true, filter: 'for_android', offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchFollowFeed(offset = null) {
  const data = await pixivGet('v2/illust/follow', { restrict: 'all', offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchMangaRecommended(offset = null) {
  const data = await pixivGet('v1/manga/recommended', { include_ranking_label: true, filter: 'for_android', offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchRanking(mode = 'day', date = '', offset = null) {
  const data = await pixivGet('v1/illust/ranking', { mode, date: date || undefined, filter: 'for_android', offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchSearchIllusts(word, searchTarget = 'partial_match_for_tags', pages = 1, startOffset = 0) {
  const collected = [];
  const seen = new Set();
  let nextOffset = startOffset || null;

  for (let p = 0; p < Math.max(1, Math.min(6, pages)); p++) {
    const data = await pixivGet('v1/search/illust', {
      word,
      search_target: searchTarget,
      sort: 'date_desc',
      filter: 'for_android',
      offset: nextOffset,
    });
    for (const raw of data.illusts || []) {
      const item = normalizeIllust(raw);
      if (!seen.has(item.id)) {
        seen.add(item.id);
        collected.push(item);
      }
    }
    nextOffset = getOffsetFromNextUrl(data.next_url);
    if (nextOffset === null) break;
  }

  return { items: collected, nextOffset };
}

export async function fetchSearchUsers(word, offset = null) {
  const data = await pixivGet('v1/search/user', { word, filter: 'for_android', offset });
  return {
    items: (data.user_previews || []).map(normalizeUserPreview),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchAutocomplete(word) {
  const data = await pixivGet('v2/search/autocomplete', { word, merge_plain_keyword_results: true });
  return (data.tags || []).map((t) => ({
    name: String(t.name || ''),
    translated: String(t.translated_name || ''),
  }));
}

export async function fetchTrendingTags() {
  const data = await pixivGet('v1/trending-tags/illust', { filter: 'for_android' });
  return (data.trend_tags || []).map((t) => ({
    tag: String(t.tag || ''),
    translated: String(t.translated_name || ''),
    thumbUrl: t.illust?.image_urls?.square_medium || t.illust?.image_urls?.medium || '',
  }));
}

export async function fetchIllustDetail(illustId) {
  const data = await pixivGet('v1/illust/detail', { illust_id: illustId });
  return data.illust ? normalizeIllust(data.illust) : null;
}

export async function fetchRelatedIllusts(illustId) {
  const data = await pixivGet('v2/illust/related', { illust_id: illustId, filter: 'for_android' });
  return (data.illusts || []).map(normalizeIllust);
}

export async function fetchUserDetail(userId) {
  const data = await pixivGet('v1/user/detail', { user_id: userId, filter: 'for_android' });
  const u = data.user || {};
  const p = data.profile || {};
  return {
    id: Number(u.id) || 0,
    name: String(u.name || ''),
    account: String(u.account || ''),
    comment: String(u.comment || ''),
    avatarUrl:
      u.profile_image_urls?.medium ||
      u.profile_image_urls?.px_170x170 ||
      'https://s.pximg.net/common/images/no_profile.png',
    isFollowed: Boolean(u.is_followed),
    totalIllusts: Number(p.total_illusts) || 0,
    totalManga: Number(p.total_manga) || 0,
    totalFollowUsers: Number(p.total_follow_users) || 0,
    totalPublicBookmarks: Number(p.total_illust_bookmarks_public) || 0,
  };
}

export async function fetchUserIllusts(userId, type = 'illust', offset = null) {
  const data = await pixivGet('v1/user/illusts', { user_id: userId, type, filter: 'for_android', offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchBookmarks(userId, restrict = 'public', tag = '', offset = null) {
  const data = await pixivGet('v1/user/bookmarks/illust', {
    user_id: userId,
    restrict,
    tag: tag || undefined,
    filter: 'for_android',
    offset,
  });
  return {
    items: (data.illusts || []).map((dto) => ({ ...normalizeIllust(dto), isBookmarked: true })),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchBookmarkTags(userId, restrict = 'public') {
  const data = await pixivGet('v1/user/bookmark-tags/illust', { user_id: userId, restrict });
  return (data.bookmark_tags || []).map((t) => ({
    name: String(t.name || ''),
    count: Number(t.count) || 0,
  }));
}

export async function fetchBrowsingHistory(offset = null) {
  const data = await pixivGet('v1/user/browsing-history/illusts', { offset });
  return {
    items: (data.illusts || []).map(normalizeIllust),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchFollowing(userId, offset = null) {
  const data = await pixivGet('v1/user/following', { user_id: userId, restrict: 'public', offset });
  return {
    items: (data.user_previews || []).map(normalizeUserPreview),
    nextOffset: getOffsetFromNextUrl(data.next_url),
  };
}

export async function fetchMuteList() {
  const data = await pixivGet('v1/mute/list');
  const rawUsers = data.mute_users || data.muted_users || [];
  const rawTags = data.mute_tags || data.muted_tags || [];
  return {
    users: rawUsers
      .map((item) => {
        const u = item?.user || item;
        return u?.id ? { id: Number(u.id), name: String(u.name || `ID:${u.id}`) } : null;
      })
      .filter(Boolean),
    tags: rawTags
      .map((item) => {
        const name = item?.tag?.name || item?.name || '';
        return name ? String(name) : null;
      })
      .filter(Boolean),
  };
}

export function enqueueBookmarkChange(illustId, shouldBookmark, restrict = 'public', protectedMode = true) {
  const run = async () => {
    if (protectedMode) {
      const waitMs = Math.max(0, 850 - (Date.now() - lastBookmarkAt));
      if (waitMs > 0) await new Promise((r) => setTimeout(r, waitMs));
    }
    let attempt = 0;
    while (true) {
      try {
        if (shouldBookmark) {
          await pixivPost('v2/illust/bookmark/add', { illust_id: illustId, restrict });
        } else {
          await pixivPost('v1/illust/bookmark/delete', { illust_id: illustId });
        }
        lastBookmarkAt = Date.now();
        return;
      } catch (err) {
        if (protectedMode && (err.status === 429 || err.status === 403) && attempt < 2) {
          attempt++;
          await new Promise((r) => setTimeout(r, 1500 * attempt));
          continue;
        }
        throw err;
      }
    }
  };
  bookmarkQueue = bookmarkQueue.then(run, run);
  return bookmarkQueue;
}

export async function setFollowState(userId, shouldFollow) {
  if (shouldFollow) {
    return pixivPost('v1/user/follow/add', { user_id: userId, restrict: 'public' });
  }
  return pixivPost('v1/user/follow/delete', { user_id: userId });
}
