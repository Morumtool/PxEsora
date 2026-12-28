import { el, formatCount, proxyImageUrl } from './utils.js';

let toastTimer = null;

export function showToast(message, isError = false) {
  const toast = document.getElementById('toast');
  if (!toast) return;
  if (toastTimer) clearTimeout(toastTimer);
  toast.textContent = String(message || '');
  toast.className = isError ? 'toast error' : 'toast';
  toast.hidden = false;
  toastTimer = setTimeout(() => {
    toast.hidden = true;
  }, 2600);
}

export function createIllustCard(illust, opts = {}) {
  const {
    rankIndex = null,
    onOpen,
    onBookmarkToggle,
    onOpenAuthor,
  } = opts;

  const badges = [];
  if (illust.isR18G) badges.push(el('span', { className: 'badge r18', textContent: 'R-18G' }));
  else if (illust.isR18) badges.push(el('span', { className: 'badge r18', textContent: 'R-18' }));
  if (illust.isAiGenerated) badges.push(el('span', { className: 'badge ai', textContent: 'AI' }));
  if (illust.type === 'ugoira') badges.push(el('span', { className: 'badge ugoira', textContent: 'うごイラ' }));
  else if (illust.type === 'manga') badges.push(el('span', { className: 'badge manga', textContent: 'マンガ' }));
  if (illust.pageCount > 1) badges.push(el('span', { className: 'badge', textContent: `${illust.pageCount}P` }));

  const thumb = el('div', { className: 'card-thumb', onClick: () => onOpen?.(illust) }, [
    el('img', {
      src: proxyImageUrl(illust.squareMediumUrl || illust.mediumUrl),
      alt: illust.title,
      loading: 'lazy',
    }),
    badges.length > 0 ? el('div', { className: 'badge-stack' }, badges) : null,
    rankIndex !== null
      ? el('span', {
          className: rankIndex < 3 ? 'rank-badge top3' : 'rank-badge',
          textContent: `#${rankIndex + 1}`,
        })
      : null,
    el('button', {
      className: illust.isBookmarked ? 'card-bookmark-btn active' : 'card-bookmark-btn',
      type: 'button',
      title: illust.isBookmarked ? 'ブックマーク解除' : 'ブックマーク',
      'aria-label': illust.isBookmarked ? 'ブックマーク解除' : 'ブックマーク',
      textContent: illust.isBookmarked ? '♥' : '♡',
      onClick: (e) => {
        e.stopPropagation();
        onBookmarkToggle?.(illust);
      },
    }),
  ]);

  const body = el('div', { className: 'card-body' }, [
    el('div', {
      className: 'card-title',
      textContent: illust.title || '無題',
      title: illust.title,
      onClick: () => onOpen?.(illust),
    }),
    el('div', { className: 'card-meta' }, [
      el(
        'div',
        {
          className: 'card-author',
          title: illust.author?.name || '',
          onClick: (e) => {
            e.stopPropagation();
            onOpenAuthor?.(illust.author);
          },
        },
        [
          illust.author?.avatarUrl
            ? el('img', { src: proxyImageUrl(illust.author.avatarUrl), alt: '', loading: 'lazy' })
            : null,
          el('span', { textContent: illust.author?.name || '' }),
        ]
      ),
      el('div', { className: 'card-stats' }, [
        el('span', { className: 'stat-star', textContent: `★ ${formatCount(illust.totalBookmarks)}` }),
      ]),
    ]),
  ]);

  return el('article', { className: 'illust-card' }, [thumb, body]);
}

export function createUserCard(user, opts = {}) {
  const { onOpenAuthor, onOpenIllust } = opts;
  return el('div', { className: 'user-card' }, [
    el('div', { className: 'user-card-head', onClick: () => onOpenAuthor?.(user) }, [
      el('img', { src: proxyImageUrl(user.avatarUrl), alt: user.name, loading: 'lazy' }),
      el('div', {}, [
        el('div', { style: 'font-weight:700;font-size:14px;', textContent: user.name }),
        el('div', { style: 'color:var(--text-muted);font-size:12px;', textContent: `@${user.account} · ID: ${user.id}` }),
      ]),
    ]),
    Array.isArray(user.illusts) && user.illusts.length > 0
      ? el(
          'div',
          { className: 'user-card-previews' },
          user.illusts.slice(0, 3).map((ill) =>
            el('img', {
              src: proxyImageUrl(ill.squareMediumUrl || ill.mediumUrl),
              alt: ill.title,
              loading: 'lazy',
              onClick: () => onOpenIllust?.(ill),
            })
          )
        )
      : null,
  ]);
}

export function openModal({ title, narrow = false, body, onClose, headerExtra = null }) {
  const root = document.getElementById('modal-root');
  if (!root) return () => {};
  root.innerHTML = '';
  root.hidden = false;

  const close = () => {
    root.hidden = true;
    root.innerHTML = '';
    document.removeEventListener('keydown', onKey);
    onClose?.();
  };

  const onKey = (e) => {
    if (e.key === 'Escape') close();
  };
  document.addEventListener('keydown', onKey);

  const panel = el('div', { className: narrow ? 'modal-panel narrow' : 'modal-panel' }, [
    el('div', { className: 'modal-header' }, [
      el('h2', { textContent: title }),
      el('div', { style: 'display:flex;align-items:center;gap:6px;' }, [
        headerExtra,
        el('button', {
          className: 'icon-btn',
          type: 'button',
          'aria-label': '閉じる',
          textContent: '✕',
          onClick: close,
        }),
      ]),
    ]),
    el('div', { className: 'modal-body' }, Array.isArray(body) ? body : [body]),
  ]);

  root.onclick = (e) => {
    if (e.target === root) close();
  };
  root.appendChild(panel);
  return close;
}

export function createEmptyState(message, actionLabel = '', onAction = null) {
  return el('div', { className: 'empty-state' }, [
    el('div', { style: 'font-size:15px;font-weight:600;', textContent: message }),
    actionLabel && onAction
      ? el('button', { className: 'primary-btn', type: 'button', textContent: actionLabel, onClick: onAction })
      : null,
  ]);
}

export function createSettingSwitch(title, subtitle, checked, onChange) {
  const input = el('input', { type: 'checkbox' });
  input.checked = Boolean(checked);
  input.addEventListener('change', () => onChange(input.checked));
  return el('div', { className: 'setting-row' }, [
    el('div', {}, [
      el('div', { className: 'setting-title', textContent: title }),
      subtitle ? el('div', { className: 'setting-sub', textContent: subtitle }) : null,
    ]),
    input,
  ]);
}

export function createSettingSelect(title, subtitle, value, options, onChange) {
  const select = el(
    'select',
    { className: 'select-input' },
    options.map(([optVal, optLabel]) => {
      const o = el('option', { value: optVal, textContent: optLabel });
      if (String(optVal) === String(value)) o.selected = true;
      return o;
    })
  );
  select.addEventListener('change', () => onChange(select.value));
  return el('div', { className: 'setting-row' }, [
    el('div', {}, [
      el('div', { className: 'setting-title', textContent: title }),
      subtitle ? el('div', { className: 'setting-sub', textContent: subtitle }) : null,
    ]),
    select,
  ]);
}
