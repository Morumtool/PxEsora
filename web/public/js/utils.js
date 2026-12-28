export function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs || {})) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'className') {
      node.className = String(value);
    } else if (key === 'textContent') {
      node.textContent = String(value);
    } else if (key === 'dataset' && typeof value === 'object') {
      for (const [dk, dv] of Object.entries(value)) {
        node.dataset[dk] = String(dv);
      }
    } else if (key.startsWith('on') && typeof value === 'function') {
      node.addEventListener(key.slice(2).toLowerCase(), value);
    } else if (value === true) {
      node.setAttribute(key, '');
    } else {
      node.setAttribute(key, String(value));
    }
  }
  const list = Array.isArray(children) ? children : [children];
  for (const child of list) {
    if (child === null || child === undefined || child === false) continue;
    if (child instanceof Node) {
      node.appendChild(child);
    } else {
      node.appendChild(document.createTextNode(String(child)));
    }
  }
  return node;
}

export function formatCount(count) {
  const n = Number(count) || 0;
  if (n >= 10000) return `${(n / 10000).toFixed(1).replace(/\.0$/, '')}万`;
  if (n >= 1000) return `${(n / 1000).toFixed(1).replace(/\.0$/, '')}k`;
  return String(n);
}

let apiBaseUrl = '';

export function normalizeApiBaseUrl(rawUrl) {
  const trimmed = String(rawUrl || '').trim().replace(/\/+$/, '');
  if (!trimmed) return '';
  try {
    const parsed = new URL(trimmed);
    const isLocal = parsed.hostname === 'localhost' || parsed.hostname === '127.0.0.1' || parsed.hostname === '[::1]';
    if (parsed.protocol === 'https:' || (parsed.protocol === 'http:' && isLocal)) {
      return parsed.origin + (parsed.pathname === '/' ? '' : parsed.pathname.replace(/\/+$/, ''));
    }
  } catch {
    return null;
  }
  return null;
}

export function setApiBaseUrl(rawUrl) {
  const normalized = normalizeApiBaseUrl(rawUrl);
  if (normalized === null) return false;
  apiBaseUrl = normalized;
  return true;
}

export function getApiBaseUrl() {
  return apiBaseUrl;
}

export function resolveApiUrl(apiPath) {
  return `${apiBaseUrl}${apiPath}`;
}

export function proxyImageUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== 'string') return '';
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol === 'https:' && (parsed.hostname === 'pximg.net' || parsed.hostname.endsWith('.pximg.net'))) {
      return resolveApiUrl(`/api/image?url=${encodeURIComponent(rawUrl)}`);
    }
  } catch {
    return '';
  }
  return '';
}

export function proxyDownloadUrl(rawUrl, filename) {
  if (!rawUrl) return '';
  return resolveApiUrl(`/api/download?url=${encodeURIComponent(rawUrl)}&filename=${encodeURIComponent(filename)}`);
}

export function isSafeHttpUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== 'string') return false;
  try {
    const parsed = new URL(rawUrl);
    return (parsed.protocol === 'https:' || parsed.protocol === 'http:') && Boolean(parsed.hostname);
  } catch {
    return false;
  }
}

export function unwrapPixivJumpUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.pathname.includes('/jump.php')) {
      const inner = parsed.searchParams.get('url') || parsed.search.slice(1);
      if (inner && isSafeHttpUrl(inner)) return inner;
    }
  } catch {
    // ignore
  }
  return rawUrl;
}

/**
 * Safely converts Pixiv HTML captions to pure DOM nodes without innerHTML injection.
 * Allows only text, line breaks, and verified http/https links.
 */
export function buildSafeCaptionFragment(html) {
  const frag = document.createDocumentFragment();
  if (!html) return frag;

  const doc = new DOMParser().parseFromString(String(html), 'text/html');
  const walk = (node) => {
    for (const child of node.childNodes) {
      if (child.nodeType === Node.TEXT_NODE) {
        const text = child.textContent || '';
        const urlRegex = /https?:\/\/[^\s<>"]+/g;
        let lastIndex = 0;
        let match;
        while ((match = urlRegex.exec(text)) !== null) {
          if (match.index > lastIndex) {
            frag.appendChild(document.createTextNode(text.slice(lastIndex, match.index)));
          }
          if (isSafeHttpUrl(match[0])) {
            frag.appendChild(
              el('a', {
                href: match[0],
                target: '_blank',
                rel: 'noopener noreferrer',
                textContent: match[0],
              })
            );
          } else {
            frag.appendChild(document.createTextNode(match[0]));
          }
          lastIndex = urlRegex.lastIndex;
        }
        if (lastIndex < text.length) {
          frag.appendChild(document.createTextNode(text.slice(lastIndex)));
        }
      } else if (child.nodeType === Node.ELEMENT_NODE) {
        const tag = child.tagName.toLowerCase();
        if (tag === 'br') {
          frag.appendChild(document.createElement('br'));
        } else if (tag === 'a') {
          const unwrapped = unwrapPixivJumpUrl(child.getAttribute('href') || '');
          const label = child.textContent || unwrapped;
          if (isSafeHttpUrl(unwrapped)) {
            frag.appendChild(
              el('a', {
                href: unwrapped,
                target: '_blank',
                rel: 'noopener noreferrer',
                textContent: label,
              })
            );
          } else {
            frag.appendChild(document.createTextNode(label));
          }
        } else {
          walk(child);
          if (tag === 'p' || tag === 'div') {
            frag.appendChild(document.createElement('br'));
          }
        }
      }
    }
  };
  walk(doc.body);
  return frag;
}

export function extractPixivId(input) {
  const trimmed = String(input || '').trim();
  const artworkMatch = trimmed.match(/artworks\/(\d+)/);
  if (artworkMatch) return { type: 'illust', id: Number(artworkMatch[1]) };
  const userMatch = trimmed.match(/users\/(\d+)/);
  if (userMatch) return { type: 'user', id: Number(userMatch[1]) };
  if (/^\d{4,12}$/.test(trimmed)) return { type: 'illust', id: Number(trimmed) };
  return null;
}

export function buildDownloadFilename(illust, pageIndex, format = 'ID_TITLE_AUTHOR') {
  const cleanTitle = String(illust.title || '').replace(/[\\/:*?"<>|]/g, '_').slice(0, 40);
  const cleanAuthor = String(illust.author?.name || '').replace(/[\\/:*?"<>|]/g, '_').slice(0, 24);
  if (format === 'ID_ONLY') return `PxEsora_${illust.id}_p${pageIndex}.jpg`;
  if (format === 'AUTHOR_ID') return `${cleanAuthor}_${illust.id}_p${pageIndex}.jpg`;
  return `PxEsora_${illust.id}_p${pageIndex}_${cleanTitle}_by_${cleanAuthor}.jpg`;
}

export function loadJsonStorage(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw);
  } catch {
    return fallback;
  }
}

export function saveJsonStorage(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // ignore storage quota errors
  }
}

export function getOffsetFromNextUrl(nextUrl) {
  if (!nextUrl) return null;
  try {
    const parsed = new URL(nextUrl);
    const val = parsed.searchParams.get('offset');
    return val !== null ? Number(val) : null;
  } catch {
    return null;
  }
}

export function getTodayIsoDateMinus(daysAgo = 1) {
  const d = new Date(Date.now() - daysAgo * 86400 * 1000);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}
