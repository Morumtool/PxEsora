import { DEFAULT_WORKER_URL } from '../config.js';
import {
  checkServerHealth,
  clearAuthSession,
  createPkceLoginUrl,
  enqueueBookmarkChange,
  exchangePkceCode,
  fetchAutocomplete,
  fetchBookmarks,
  fetchBookmarkTags,
  fetchBrowsingHistory,
  fetchFollowFeed,
  fetchFollowing,
  fetchIllustDetail,
  fetchMangaRecommended,
  fetchMuteList,
  fetchRanking,
  fetchRecommended,
  fetchRelatedIllusts,
  fetchSearchIllusts,
  fetchSearchUsers,
  fetchTrendingTags,
  fetchUserDetail,
  fetchUserIllusts,
  getAuthUser,
  isLoggedIn,
  loginWithRefreshToken,
  setFollowState,
} from './api.js';
import {
  createEmptyState,
  createIllustCard,
  createSettingSelect,
  createSettingSwitch,
  createUserCard,
  openModal,
  showToast,
} from './components.js';
import {
  applyFiltersAndSort,
  countActiveFilters,
  DEFAULT_FILTERS,
  DEFAULT_SETTINGS,
} from './filters.js';
import {
  buildDownloadFilename,
  buildSafeCaptionFragment,
  el,
  extractPixivId,
  formatCount,
  getApiBaseUrl,
  getTodayIsoDateMinus,
  loadJsonStorage,
  normalizeApiBaseUrl,
  proxyDownloadUrl,
  proxyImageUrl,
  saveJsonStorage,
  setApiBaseUrl,
} from './utils.js';

const STORAGE_KEYS = {
  filters: 'pxesora_web_filters_v1',
  settings: 'pxesora_web_settings_v1',
  apiBaseUrl: 'pxesora_web_api_base_url_v1',
  searchHistory: 'pxesora_web_search_history_v1',
  localHistory: 'pxesora_web_local_history_v1',
  mutedUsers: 'pxesora_web_muted_users_v1',
  mutedTags: 'pxesora_web_muted_tags_v1',
};

const TAB_TITLES = {
  home: 'ホーム',
  ranking: 'ランキング',
  search: '検索',
  bookmarks: 'ブックマーク',
  profile: 'マイページ',
};

const RANKING_MODES = [
  ['day', 'デイリー'],
  ['week', 'ウィークリー'],
  ['month', 'マンスリー'],
  ['week_rookie', 'ルーキー'],
  ['week_original', 'オリジナル'],
  ['day_male', '男性人気'],
  ['day_female', '女性人気'],
];

const state = {
  tab: 'home',
  health: null,
  filters: { ...DEFAULT_FILTERS, ...loadJsonStorage(STORAGE_KEYS.filters, {}) },
  settings: { ...DEFAULT_SETTINGS, ...loadJsonStorage(STORAGE_KEYS.settings, {}) },
  searchHistory: loadJsonStorage(STORAGE_KEYS.searchHistory, []),
  localHistory: loadJsonStorage(STORAGE_KEYS.localHistory, []),
  mutedUsers: loadJsonStorage(STORAGE_KEYS.mutedUsers, []),
  mutedTags: loadJsonStorage(STORAGE_KEYS.mutedTags, []),

  // Home
  homeMode: 'recommended', // recommended | follow | manga
  homeItems: [],
  homeNextOffset: null,
  homeLoading: false,

  // Ranking
  rankingMode: 'day',
  rankingDate: getTodayIsoDateMinus(1),
  rankingItems: [],
  rankingNextOffset: null,
  rankingLoading: false,

  // Search
  searchQuery: '',
  searchMode: 'illust', // illust | title | manga | user
  searchTarget: 'partial_match_for_tags',
  searchItems: [],
  searchUsers: [],
  searchNextOffset: null,
  searchLoading: false,
  trendingTags: [],
  autocompleteTags: [],

  // Bookmarks
  bookmarkRestrict: 'public',
  bookmarkTags: [],
  selectedBookmarkTag: '',
  bookmarkSort: 'ADDED_ORDER',
  bookmarkFilterQuery: '',
  bookmarkItems: [],
  bookmarkNextOffset: null,
  bookmarkLoading: false,

  // Account
  accountStats: null,
  followingUsers: [],
  followingNextOffset: null,
  accountHistory: [],
  accountHistoryNextOffset: null,
};

const illustCache = new Map();

function mutedUserIdSet() {
  return new Set(state.mutedUsers.map((u) => Number(u.id)));
}

function mutedTagSet() {
  return new Set(state.mutedTags.map((t) => String(t).toLowerCase()));
}

function persistSettings() {
  saveJsonStorage(STORAGE_KEYS.settings, state.settings);
  applyVisualSettings();
}

function persistFilters() {
  saveJsonStorage(STORAGE_KEYS.filters, state.filters);
  updateFilterBadge();
}

function applyVisualSettings() {
  const root = document.documentElement;
  if (state.settings.theme === 'light' || state.settings.theme === 'dark') {
    root.dataset.theme = state.settings.theme;
  } else {
    delete root.dataset.theme;
  }
  root.style.setProperty('--grid-cols', String(state.settings.gridColumns || 4));
}

function updateFilterBadge() {
  const badge = document.getElementById('active-filter-badge');
  if (!badge) return;
  const count = countActiveFilters(state.filters);
  if (count > 0) {
    badge.textContent = `絞り込み ${count}`;
    badge.hidden = false;
  } else {
    badge.hidden = true;
  }
}

function updateAuthUI() {
  const user = getAuthUser();
  const img = document.getElementById('topbar-avatar');
  const fallback = document.getElementById('topbar-avatar-fallback');
  const btn = document.getElementById('btn-open-auth');
  const navLogin = document.getElementById('btn-nav-login');

  if (user && isLoggedIn()) {
    img.src = proxyImageUrl(user.avatarUrl);
    img.hidden = false;
    fallback.hidden = true;
    btn.classList.add('has-avatar');
    navLogin.textContent = user.name || 'アカウント';
  } else {
    img.hidden = true;
    fallback.hidden = false;
    fallback.textContent = 'ログイン';
    btn.classList.remove('has-avatar');
    navLogin.textContent = 'ログイン';
  }
}

function cacheIllusts(list) {
  for (const item of list || []) {
    if (item?.id) illustCache.set(item.id, item);
  }
}

function pushLocalHistory(illust) {
  if (!illust?.id) return;
  const entry = {
    id: illust.id,
    title: illust.title,
    authorName: illust.author?.name || '',
    thumbUrl: illust.squareMediumUrl || illust.mediumUrl,
    viewedAt: Date.now(),
  };
  state.localHistory = [entry, ...state.localHistory.filter((x) => x.id !== illust.id)].slice(0, 120);
  saveJsonStorage(STORAGE_KEYS.localHistory, state.localHistory);
}

function pushSearchHistory(query) {
  const q = String(query || '').trim();
  if (!q) return;
  state.searchHistory = [q, ...state.searchHistory.filter((x) => x !== q)].slice(0, 30);
  saveJsonStorage(STORAGE_KEYS.searchHistory, state.searchHistory);
}

function muteAuthor(author) {
  if (!author?.id) return;
  if (!state.mutedUsers.some((u) => Number(u.id) === Number(author.id))) {
    state.mutedUsers = [{ id: Number(author.id), name: author.name || `ID:${author.id}` }, ...state.mutedUsers];
    saveJsonStorage(STORAGE_KEYS.mutedUsers, state.mutedUsers);
    showToast(`「${author.name}」を非表示にしました`);
    renderActiveTab();
  }
}

function muteTag(tagName) {
  const t = String(tagName || '').trim();
  if (!t) return;
  if (!state.mutedTags.some((x) => x.toLowerCase() === t.toLowerCase())) {
    state.mutedTags = [t, ...state.mutedTags];
    saveJsonStorage(STORAGE_KEYS.mutedTags, state.mutedTags);
    showToast(`タグ「${t}」を非表示にしました`);
    renderActiveTab();
  }
}

function getPreferredImageUrl(illust, pageIndex = 0) {
  const page = illust.pages?.[pageIndex];
  const quality = state.settings.imageQuality || 'LARGE';
  if (page) {
    if (quality === 'ORIGINAL') return page.originalUrl || page.largeUrl || page.mediumUrl;
    if (quality === 'MEDIUM') return page.mediumUrl || page.largeUrl;
    return page.largeUrl || page.mediumUrl;
  }
  if (quality === 'ORIGINAL') return illust.originalUrl || illust.largeUrl || illust.mediumUrl;
  if (quality === 'MEDIUM') return illust.mediumUrl || illust.largeUrl;
  return illust.largeUrl || illust.mediumUrl;
}

function triggerDownload(illust, pageIndex = 0) {
  const rawUrl = illust.pages?.[pageIndex]?.originalUrl || illust.originalUrl || illust.largeUrl;
  if (!rawUrl) return;
  const filename = buildDownloadFilename(illust, pageIndex, state.settings.saveFilenameFormat);
  const a = document.createElement('a');
  a.href = proxyDownloadUrl(rawUrl, filename);
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
}

async function handleBookmarkToggle(illust, forcePrivate = false, onChanged = null) {
  if (!isLoggedIn()) {
    showToast('ブックマークにはログインが必要です', true);
    openLoginModal();
    return;
  }
  const shouldBookmark = forcePrivate ? true : !illust.isBookmarked;
  const restrict = forcePrivate || (shouldBookmark && state.settings.defaultPrivateBookmark) ? 'private' : 'public';

  // Optimistic update across lists
  const applyLocal = (val, delta) => {
    const mutate = (it) => {
      if (it && it.id === illust.id) {
        it.isBookmarked = val;
        it.totalBookmarks = Math.max(0, (it.totalBookmarks || 0) + delta);
      }
    };
    mutate(illust);
    state.homeItems.forEach(mutate);
    state.rankingItems.forEach(mutate);
    state.searchItems.forEach(mutate);
    state.bookmarkItems.forEach(mutate);
    state.accountHistory.forEach(mutate);
    const cached = illustCache.get(illust.id);
    if (cached && cached !== illust) mutate(cached);
    if (shouldBookmark && !state.bookmarkItems.some((x) => x.id === illust.id) && restrict === state.bookmarkRestrict) {
      state.bookmarkItems.unshift({ ...illust, isBookmarked: true });
    } else if (!shouldBookmark) {
      state.bookmarkItems = state.bookmarkItems.filter((x) => x.id !== illust.id);
    }
  };

  const prev = illust.isBookmarked;
  const delta = shouldBookmark === prev ? 0 : shouldBookmark ? 1 : -1;
  applyLocal(shouldBookmark, delta);
  onChanged?.();
  renderActiveTab();

  try {
    await enqueueBookmarkChange(illust.id, shouldBookmark, restrict, state.settings.bookmarkProtection);
    if (state.settings.bookmarkToastMode !== 'ERRORS_ONLY') {
      showToast(
        shouldBookmark
          ? restrict === 'private'
            ? '非公開ブックマークに追加しました'
            : 'ブックマークに追加しました'
          : 'ブックマークを解除しました'
      );
    }
  } catch (err) {
    applyLocal(prev, -delta);
    onChanged?.();
    renderActiveTab();
    showToast(`ブックマーク更新に失敗: ${err.message}`, true);
  }
}

function getCurrentFeedPool() {
  if (state.tab === 'ranking') return state.rankingItems;
  if (state.tab === 'search') return state.searchItems;
  if (state.tab === 'bookmarks') return state.bookmarkItems;
  return state.homeItems;
}

function switchTab(tab) {
  state.tab = tab;
  document.getElementById('page-title').textContent = TAB_TITLES[tab] || 'PxEsora';
  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.tab === tab);
  });
  document.querySelectorAll('.tab-view').forEach((sec) => {
    sec.classList.toggle('active', sec.id === `tab-${tab}`);
  });
  renderActiveTab();

  if (tab === 'home' && state.homeItems.length === 0 && isLoggedIn()) loadHome();
  if (tab === 'ranking' && state.rankingItems.length === 0 && isLoggedIn()) loadRanking();
  if (tab === 'search' && state.trendingTags.length === 0 && isLoggedIn()) loadTrendingTags();
  if (tab === 'bookmarks' && state.bookmarkItems.length === 0 && isLoggedIn()) loadBookmarks();
  if (tab === 'profile' && isLoggedIn() && !state.accountStats) syncAccountData(false);
}

// --- Data Loaders ---
async function loadHome(append = false) {
  if (!isLoggedIn()) {
    renderHome();
    return;
  }
  state.homeLoading = true;
  renderHome();
  try {
    const offset = append ? state.homeNextOffset : null;
    const res =
      state.homeMode === 'follow'
        ? await fetchFollowFeed(offset)
        : state.homeMode === 'manga'
        ? await fetchMangaRecommended(offset)
        : await fetchRecommended(offset);
    cacheIllusts(res.items);
    state.homeItems = append ? [...state.homeItems, ...res.items] : res.items;
    state.homeNextOffset = res.nextOffset;
  } catch (err) {
    showToast(`ホーム取得エラー: ${err.message}`, true);
  } finally {
    state.homeLoading = false;
    renderHome();
  }
}

async function loadRanking(append = false) {
  if (!isLoggedIn()) {
    renderRanking();
    return;
  }
  state.rankingLoading = true;
  renderRanking();
  try {
    const offset = append ? state.rankingNextOffset : null;
    const res = await fetchRanking(state.rankingMode, state.rankingDate, offset);
    cacheIllusts(res.items);
    state.rankingItems = append ? [...state.rankingItems, ...res.items] : res.items;
    state.rankingNextOffset = res.nextOffset;
  } catch (err) {
    showToast(`ランキング取得エラー: ${err.message}`, true);
  } finally {
    state.rankingLoading = false;
    renderRanking();
  }
}

async function loadTrendingTags() {
  if (!isLoggedIn()) return;
  try {
    state.trendingTags = await fetchTrendingTags();
    if (state.tab === 'search') renderSearch();
  } catch {
    // non-fatal
  }
}

async function executeSearch(rawWord = state.searchQuery, append = false) {
  const word = String(rawWord || '').trim();
  state.searchQuery = word;
  state.autocompleteTags = [];
  if (!word) {
    renderSearch();
    return;
  }
  if (!isLoggedIn()) {
    openLoginModal();
    return;
  }

  const direct = extractPixivId(word);
  if (direct && !append) {
    pushSearchHistory(word);
    if (direct.type === 'user') {
      openAuthorById(direct.id);
    } else {
      openIllustById(direct.id);
    }
    return;
  }

  pushSearchHistory(word);
  state.searchLoading = true;
  renderSearch();
  try {
    if (state.searchMode === 'user') {
      const res = await fetchSearchUsers(word, append ? state.searchNextOffset : null);
      state.searchUsers = append ? [...state.searchUsers, ...res.items] : res.items;
      state.searchNextOffset = res.nextOffset;
    } else {
      const effectiveWord = state.searchMode === 'manga' && !word.includes('漫画') ? `${word} 漫画` : word;
      const res = await fetchSearchIllusts(
        effectiveWord,
        state.searchMode === 'title' ? 'title_and_caption' : state.searchTarget,
        append ? 1 : state.settings.deepSearchPages,
        append ? state.searchNextOffset : 0
      );
      cacheIllusts(res.items);
      state.searchItems = append ? [...state.searchItems, ...res.items] : res.items;
      state.searchNextOffset = res.nextOffset;
    }
  } catch (err) {
    showToast(`検索エラー: ${err.message}`, true);
  } finally {
    state.searchLoading = false;
    renderSearch();
  }
}

async function loadBookmarks(append = false) {
  const user = getAuthUser();
  if (!isLoggedIn() || !user?.id) {
    renderBookmarks();
    return;
  }
  state.bookmarkLoading = true;
  renderBookmarks();
  try {
    const res = await fetchBookmarks(
      user.id,
      state.bookmarkRestrict,
      state.selectedBookmarkTag,
      append ? state.bookmarkNextOffset : null
    );
    cacheIllusts(res.items);
    state.bookmarkItems = append ? [...state.bookmarkItems, ...res.items] : res.items;
    state.bookmarkNextOffset = res.nextOffset;
    if (!append) {
      state.bookmarkTags = await fetchBookmarkTags(user.id, state.bookmarkRestrict).catch(() => []);
    }
  } catch (err) {
    showToast(`ブックマーク取得エラー: ${err.message}`, true);
  } finally {
    state.bookmarkLoading = false;
    renderBookmarks();
  }
}

async function syncAccountData(toastOnSuccess = true) {
  const user = getAuthUser();
  if (!isLoggedIn() || !user?.id) return;
  try {
    const [detail, following, history, mutes] = await Promise.allSettled([
      fetchUserDetail(user.id),
      fetchFollowing(user.id),
      fetchBrowsingHistory(),
      fetchMuteList(),
    ]);
    if (detail.status === 'fulfilled') state.accountStats = detail.value;
    if (following.status === 'fulfilled') {
      state.followingUsers = following.value.items;
      state.followingNextOffset = following.value.nextOffset;
    }
    if (history.status === 'fulfilled') {
      cacheIllusts(history.value.items);
      state.accountHistory = history.value.items;
      state.accountHistoryNextOffset = history.value.nextOffset;
    }
    if (mutes.status === 'fulfilled') {
      const mergedUsers = new Map(state.mutedUsers.map((u) => [Number(u.id), u]));
      for (const u of mutes.value.users) mergedUsers.set(Number(u.id), u);
      state.mutedUsers = Array.from(mergedUsers.values());

      const mergedTags = new Map(state.mutedTags.map((t) => [t.toLowerCase(), t]));
      for (const t of mutes.value.tags) mergedTags.set(t.toLowerCase(), t);
      state.mutedTags = Array.from(mergedTags.values());

      saveJsonStorage(STORAGE_KEYS.mutedUsers, state.mutedUsers);
      saveJsonStorage(STORAGE_KEYS.mutedTags, state.mutedTags);
    }
    if (toastOnSuccess) showToast('アカウントデータを同期しました');
    renderActiveTab();
  } catch (err) {
    if (toastOnSuccess) showToast(`同期エラー: ${err.message}`, true);
  }
}

async function onLoggedIn() {
  updateAuthUI();
  state.homeItems = [];
  state.rankingItems = [];
  state.bookmarkItems = [];
  state.accountStats = null;
  state.trendingTags = [];
  await Promise.allSettled([loadHome(), loadRanking(), loadTrendingTags(), loadBookmarks(), syncAccountData(false)]);
}

// --- Renderers ---
function renderActiveTab() {
  if (state.tab === 'home') renderHome();
  else if (state.tab === 'ranking') renderRanking();
  else if (state.tab === 'search') renderSearch();
  else if (state.tab === 'bookmarks') renderBookmarks();
  else if (state.tab === 'profile') renderProfile();
}

function renderIllustGrid(items, isRanking = false) {
  return el(
    'div',
    { className: 'illust-grid' },
    items.map((illust, idx) =>
      createIllustCard(illust, {
        rankIndex: isRanking ? idx : null,
        onOpen: openIllustDetail,
        onBookmarkToggle: (item) => handleBookmarkToggle(item),
        onOpenAuthor: (author) => openAuthorById(author.id),
      })
    )
  );
}

function renderHome() {
  const root = document.getElementById('tab-home');
  root.innerHTML = '';

  const modes = [
    ['recommended', 'おすすめ'],
    ['follow', 'フォロー新着'],
    ['manga', 'マンガ'],
  ];
  root.appendChild(
    el(
      'div',
      { className: 'chip-row' },
      modes.map(([key, label]) =>
        el('button', {
          className: state.homeMode === key ? 'chip active' : 'chip',
          type: 'button',
          textContent: label,
          onClick: () => {
            state.homeMode = key;
            state.homeItems = [];
            loadHome();
          },
        })
      )
    )
  );

  if (!isLoggedIn()) {
    root.appendChild(
      createEmptyState(
        'pixivアカウントでログインすると、おすすめ・フォロー新着・マンガを取得できます。',
        'ログインする',
        openLoginModal
      )
    );
    return;
  }

  const display = applyFiltersAndSort(state.homeItems, {
    filters: state.filters,
    mutedUserIds: mutedUserIdSet(),
    mutedTags: mutedTagSet(),
  });

  if (state.homeLoading && display.length === 0) {
    root.appendChild(createEmptyState('読み込み中...'));
    return;
  }
  if (display.length === 0) {
    root.appendChild(createEmptyState('表示できる作品がありません。絞り込み条件やログイン状態を確認してください。', '再読み込み', () => loadHome()));
    return;
  }

  root.appendChild(renderIllustGrid(display));
  if (state.homeNextOffset !== null) {
    root.appendChild(
      el('div', { className: 'load-more-wrap' }, [
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: state.homeLoading ? '読み込み中...' : 'さらに読み込む',
          disabled: state.homeLoading,
          onClick: () => loadHome(true),
        }),
      ])
    );
  }
}

function renderRanking() {
  const root = document.getElementById('tab-ranking');
  root.innerHTML = '';

  root.appendChild(
    el(
      'div',
      { className: 'chip-row' },
      RANKING_MODES.map(([key, label]) =>
        el('button', {
          className: state.rankingMode === key ? 'chip active' : 'chip',
          type: 'button',
          textContent: label,
          onClick: () => {
            state.rankingMode = key;
            state.rankingItems = [];
            loadRanking();
          },
        })
      )
    )
  );

  const dateInput = el('input', {
    className: 'text-input',
    type: 'date',
    value: state.rankingDate,
    'aria-label': 'ランキング日付',
  });
  dateInput.addEventListener('change', () => {
    state.rankingDate = dateInput.value;
    loadRanking();
  });

  root.appendChild(
    el('div', { className: 'toolbar' }, [
      el('label', { style: 'display:flex;align-items:center;gap:8px;font-size:13px;font-weight:700;' }, ['日付:', dateInput]),
      el('button', {
        className: 'ghost-btn',
        type: 'button',
        textContent: '日付クリア(最新)',
        onClick: () => {
          state.rankingDate = '';
          loadRanking();
        },
      }),
    ])
  );

  if (!isLoggedIn()) {
    root.appendChild(createEmptyState('ランキングを表示するにはログインしてください。', 'ログインする', openLoginModal));
    return;
  }

  const display = applyFiltersAndSort(state.rankingItems, {
    filters: state.filters,
    mutedUserIds: mutedUserIdSet(),
    mutedTags: mutedTagSet(),
  });

  if (state.rankingLoading && display.length === 0) {
    root.appendChild(createEmptyState('ランキングを読み込み中...'));
    return;
  }
  if (display.length === 0) {
    root.appendChild(createEmptyState('該当する作品がありません。', '再読み込み', () => loadRanking()));
    return;
  }

  root.appendChild(renderIllustGrid(display, true));
  if (state.rankingNextOffset !== null) {
    root.appendChild(
      el('div', { className: 'load-more-wrap' }, [
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: state.rankingLoading ? '読み込み中...' : 'さらに読み込む',
          disabled: state.rankingLoading,
          onClick: () => loadRanking(true),
        }),
      ])
    );
  }
}

let autocompleteTimer = null;

function renderSearch() {
  const root = document.getElementById('tab-search');
  root.innerHTML = '';

  const input = el('input', {
    className: 'text-input',
    type: 'text',
    value: state.searchQuery,
    placeholder: 'タグ・作品名・作品ID・pixiv URL・ユーザー名',
    'aria-label': '検索キーワード',
  });

  const acContainer = el('div', { className: 'autocomplete-list', hidden: true });
  const renderAutocomplete = () => {
    acContainer.innerHTML = '';
    if (state.autocompleteTags.length === 0) {
      acContainer.hidden = true;
      return;
    }
    acContainer.hidden = false;
    for (const tag of state.autocompleteTags.slice(0, 10)) {
      acContainer.appendChild(
        el('button', {
          className: 'autocomplete-item',
          type: 'button',
          onClick: () => executeSearch(tag.name),
        }, [
          el('span', { textContent: tag.name }),
          tag.translated ? el('span', { className: 'autocomplete-translated', textContent: tag.translated }) : null,
        ])
      );
    }
  };

  input.addEventListener('input', () => {
    state.searchQuery = input.value;
    if (autocompleteTimer) clearTimeout(autocompleteTimer);
    const q = input.value.trim();
    if (!q || !isLoggedIn() || state.searchMode === 'user' || /^\d+$/.test(q)) {
      state.autocompleteTags = [];
      renderAutocomplete();
      return;
    }
    autocompleteTimer = setTimeout(async () => {
      try {
        state.autocompleteTags = await fetchAutocomplete(q);
        renderAutocomplete();
      } catch {
        // ignore
      }
    }, 280);
  });

  input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') executeSearch(input.value);
  });

  root.appendChild(
    el('div', { className: 'toolbar' }, [
      el('div', { className: 'search-box-wrap' }, [
        input,
        el('button', { className: 'primary-btn', type: 'button', textContent: '検索', onClick: () => executeSearch(input.value) }),
        acContainer,
      ]),
    ])
  );

  const modeChips = [
    ['illust', '作品'],
    ['title', 'タイトル優先'],
    ['manga', 'マンガ'],
    ['user', 'ユーザー'],
  ];
  root.appendChild(
    el(
      'div',
      { className: 'chip-row' },
      modeChips.map(([key, label]) =>
        el('button', {
          className: state.searchMode === key ? 'chip active' : 'chip',
          type: 'button',
          textContent: label,
          onClick: () => {
            state.searchMode = key;
            if (state.searchQuery.trim() && isLoggedIn()) executeSearch(state.searchQuery);
            else renderSearch();
          },
        })
      )
    )
  );

  // Search results if present
  if (state.searchLoading) {
    root.appendChild(createEmptyState('検索中...'));
    return;
  }

  if (state.searchMode === 'user' && state.searchUsers.length > 0) {
    root.appendChild(
      el(
        'div',
        { className: 'user-grid' },
        state.searchUsers.map((u) =>
          createUserCard(u, {
            onOpenAuthor: (author) => openAuthorById(author.id),
            onOpenIllust: openIllustDetail,
          })
        )
      )
    );
    if (state.searchNextOffset !== null) {
      root.appendChild(
        el('div', { className: 'load-more-wrap' }, [
          el('button', { className: 'ghost-btn', type: 'button', textContent: 'さらに読み込む', onClick: () => executeSearch(state.searchQuery, true) }),
        ])
      );
    }
    return;
  }

  if (state.searchMode !== 'user' && state.searchItems.length > 0) {
    const display = applyFiltersAndSort(state.searchItems, {
      filters: state.filters,
      mutedUserIds: mutedUserIdSet(),
      mutedTags: mutedTagSet(),
      query: state.searchQuery,
      titlePriority: state.searchMode === 'title',
    });
    root.appendChild(
      el('div', { className: 'section-title' }, [
        el('span', { textContent: `検索結果 (${display.length}件表示 / 読込${state.searchItems.length}件)` }),
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: 'クリア',
          onClick: () => {
            state.searchItems = [];
            state.searchUsers = [];
            state.searchQuery = '';
            renderSearch();
          },
        }),
      ])
    );
    root.appendChild(renderIllustGrid(display));
    if (state.searchNextOffset !== null) {
      root.appendChild(
        el('div', { className: 'load-more-wrap' }, [
          el('button', { className: 'ghost-btn', type: 'button', textContent: '次のページも読み込む', onClick: () => executeSearch(state.searchQuery, true) }),
        ])
      );
    }
    return;
  }

  // Search history grid
  if (state.searchHistory.length > 0) {
    root.appendChild(
      el('div', { className: 'section-title' }, [
        el('span', { textContent: '検索履歴' }),
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: 'すべて削除',
          onClick: () => {
            state.searchHistory = [];
            saveJsonStorage(STORAGE_KEYS.searchHistory, state.searchHistory);
            renderSearch();
          },
        }),
      ])
    );
    root.appendChild(
      el(
        'div',
        { className: 'history-grid' },
        state.searchHistory.map((q) =>
          el('div', { className: 'history-tile', onClick: () => executeSearch(q) }, [
            el('span', { textContent: q }),
            el('button', {
              className: 'history-del',
              type: 'button',
              'aria-label': `${q}を削除`,
              textContent: '✕',
              onClick: (e) => {
                e.stopPropagation();
                state.searchHistory = state.searchHistory.filter((item) => item !== q);
                saveJsonStorage(STORAGE_KEYS.searchHistory, state.searchHistory);
                renderSearch();
              },
            }),
          ])
        )
      )
    );
  }

  // Trending tags visual grid
  if (state.trendingTags.length > 0) {
    root.appendChild(el('div', { className: 'section-title' }, [el('span', { textContent: '注目のタグ' })]));
    root.appendChild(
      el(
        'div',
        { className: 'trending-grid' },
        state.trendingTags.slice(0, 24).map((t) =>
          el('div', { className: 'trending-card', onClick: () => executeSearch(t.tag) }, [
            t.thumbUrl ? el('img', { src: proxyImageUrl(t.thumbUrl), alt: t.tag, loading: 'lazy' }) : null,
            el('div', { className: 'trending-overlay', textContent: `#${t.tag}` }),
          ])
        )
      )
    );
  } else if (!isLoggedIn()) {
    root.appendChild(createEmptyState('ログインするとタグ補完・注目のタグ・ID/URL検索が利用できます。', 'ログインする', openLoginModal));
  }
}

function renderBookmarks() {
  const root = document.getElementById('tab-bookmarks');
  root.innerHTML = '';

  root.appendChild(
    el('div', { className: 'chip-row' }, [
      ['public', '公開'],
      ['private', '非公開'],
    ].map(([key, label]) =>
      el('button', {
        className: state.bookmarkRestrict === key ? 'chip active' : 'chip',
        type: 'button',
        textContent: label,
        onClick: () => {
          state.bookmarkRestrict = key;
          state.selectedBookmarkTag = '';
          loadBookmarks();
        },
      })
    ))
  );

  if (!isLoggedIn()) {
    root.appendChild(createEmptyState('ログインするとpixivのブックマークとカスタムタグを同期できます。', 'ログインする', openLoginModal));
    return;
  }

  const filterInput = el('input', {
    className: 'text-input',
    type: 'text',
    value: state.bookmarkFilterQuery,
    placeholder: 'ブクマ内を検索（タイトル・作者・タグ）',
    style: 'flex:1 1 220px;',
  });
  filterInput.addEventListener('input', () => {
    state.bookmarkFilterQuery = filterInput.value;
    renderBookmarksListOnly();
  });

  const sortSelect = el('select', { className: 'select-input' }, [
    ['ADDED_ORDER', '追加順'],
    ['POPULARITY', '人気順'],
    ['NEWEST', '新しい順'],
    ['MANGA_ONLY', 'マンガのみ'],
  ].map(([v, l]) => {
    const o = el('option', { value: v, textContent: l });
    if (state.bookmarkSort === v) o.selected = true;
    return o;
  }));
  sortSelect.addEventListener('change', () => {
    state.bookmarkSort = sortSelect.value;
    renderBookmarksListOnly();
  });

  root.appendChild(el('div', { className: 'toolbar' }, [filterInput, sortSelect]));

  if (state.bookmarkTags.length > 0) {
    root.appendChild(
      el('div', { className: 'chip-row' }, [
        el('button', {
          className: !state.selectedBookmarkTag ? 'chip active' : 'chip',
          type: 'button',
          textContent: 'タグ: すべて',
          onClick: () => {
            state.selectedBookmarkTag = '';
            loadBookmarks();
          },
        }),
        ...state.bookmarkTags.map((t) =>
          el('button', {
            className: state.selectedBookmarkTag === t.name ? 'chip active' : 'chip',
            type: 'button',
            textContent: `${t.name} (${t.count})`,
            onClick: () => {
              state.selectedBookmarkTag = state.selectedBookmarkTag === t.name ? '' : t.name;
              loadBookmarks();
            },
          })
        ),
      ])
    );
  }

  root.appendChild(el('div', { id: 'bookmarks-list-slot' }));
  renderBookmarksListOnly();
}

function renderBookmarksListOnly() {
  const slot = document.getElementById('bookmarks-list-slot');
  if (!slot) return;
  slot.innerHTML = '';

  const q = state.bookmarkFilterQuery.trim().toLowerCase();
  const mutedU = mutedUserIdSet();
  let list = state.bookmarkItems.filter((ill) => {
    if (state.settings.autoHideMutedInBookmarks && mutedU.has(ill.author?.id)) return false;
    if (state.bookmarkSort === 'MANGA_ONLY' && ill.type !== 'manga' && ill.pageCount <= 1) return false;
    if (!q) return true;
    return (
      ill.title.toLowerCase().includes(q) ||
      ill.author.name.toLowerCase().includes(q) ||
      ill.tags.some((t) => t.toLowerCase().includes(q))
    );
  });

  if (state.bookmarkSort === 'POPULARITY') list = [...list].sort((a, b) => b.totalBookmarks - a.totalBookmarks);
  if (state.bookmarkSort === 'NEWEST') list = [...list].sort((a, b) => String(b.createDate).localeCompare(String(a.createDate)));

  if (state.bookmarkLoading && list.length === 0) {
    slot.appendChild(createEmptyState('ブックマークを読み込み中...'));
    return;
  }
  if (list.length === 0) {
    slot.appendChild(createEmptyState('該当するブックマークはありません。'));
    return;
  }

  slot.appendChild(renderIllustGrid(list));
  if (state.bookmarkNextOffset !== null) {
    slot.appendChild(
      el('div', { className: 'load-more-wrap' }, [
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: state.bookmarkLoading ? '読み込み中...' : 'さらに読み込む',
          disabled: state.bookmarkLoading,
          onClick: () => loadBookmarks(true),
        }),
      ])
    );
  }
}

function renderProfile() {
  const root = document.getElementById('tab-profile');
  root.innerHTML = '';
  const user = getAuthUser();

  const profileCard = el('div', { className: 'profile-card' }, [
    el('div', { className: 'profile-head' }, [
      el('img', {
        className: 'profile-avatar',
        src: user ? proxyImageUrl(user.avatarUrl) : './favicon.png',
        alt: user?.name || 'PxEsora',
      }),
      el('div', { style: 'flex:1;min-width:160px;' }, [
        el('div', { style: 'font-size:18px;font-weight:800;', textContent: user ? user.name : '未ログイン（ゲスト）' }),
        el('div', { style: 'font-size:13px;color:var(--text-muted);', textContent: user ? `@${user.account} · ID: ${user.id}` : 'ログインして履歴・ブクマ・フォローを同期' }),
      ]),
      user && isLoggedIn()
        ? el('button', {
            className: 'ghost-btn',
            type: 'button',
            textContent: 'ログアウト',
            onClick: () => {
              clearAuthSession();
              state.homeItems = [];
              state.rankingItems = [];
              state.bookmarkItems = [];
              state.accountStats = null;
              state.followingUsers = [];
              state.accountHistory = [];
              updateAuthUI();
              showToast('ログアウトしました');
              renderActiveTab();
            },
          })
        : el('button', { className: 'primary-btn', type: 'button', textContent: 'ログイン', onClick: openLoginModal }),
    ]),
    state.accountStats
      ? el('div', { className: 'stats-strip' }, [
          el('div', {}, [el('div', { className: 'stat-value', textContent: String(state.accountStats.totalIllusts + state.accountStats.totalManga) }), el('div', { className: 'stat-label', textContent: '投稿作品' })]),
          el('div', {}, [el('div', { className: 'stat-value', textContent: String(state.accountStats.totalFollowUsers) }), el('div', { className: 'stat-label', textContent: 'フォロー中' })]),
          el('div', {}, [el('div', { className: 'stat-value', textContent: String(state.accountStats.totalPublicBookmarks) }), el('div', { className: 'stat-label', textContent: '公開ブクマ' })]),
        ])
      : null,
  ]);
  root.appendChild(profileCard);

  // Account Menu Group
  root.appendChild(
    el('div', { className: 'settings-group' }, [
      el('div', { className: 'settings-group-title', textContent: 'アカウント連携 & 管理' }),
      el('div', { className: 'setting-row clickable', onClick: () => syncAccountData(true) }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: 'アカウントデータを今すぐ同期' }),
          el('div', { className: 'setting-sub', textContent: '履歴・ブックマーク・フォロー・ミュートを再取得' }),
        ]),
        el('span', { textContent: '↻' }),
      ]),
      el('div', { className: 'setting-row clickable', onClick: () => user?.id && openAuthorById(user.id) }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: '自分の投稿作品' }),
          el('div', { className: 'setting-sub', textContent: 'ログイン中アカウントの作品一覧を表示' }),
        ]),
        el('span', { textContent: '›' }),
      ]),
      el('div', { className: 'setting-row clickable', onClick: openFollowingModal }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: 'フォロー中ユーザー' }),
          el('div', { className: 'setting-sub', textContent: `${state.followingUsers.length}件取得済み` }),
        ]),
        el('span', { textContent: '›' }),
      ]),
      el('div', { className: 'setting-row clickable', onClick: openHistoryModal }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: '閲覧履歴（pixiv同期 / 端末履歴）' }),
          el('div', { className: 'setting-sub', textContent: `同期 ${state.accountHistory.length}件 / 端末 ${state.localHistory.length}件` }),
        ]),
        el('span', { textContent: '›' }),
      ]),
      el('div', { className: 'setting-row clickable', onClick: openMuteManagerModal }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: 'ミュート管理（無制限）' }),
          el('div', { className: 'setting-sub', textContent: `ユーザー ${state.mutedUsers.length}人 / タグ ${state.mutedTags.length}件` }),
        ]),
        el('span', { textContent: '›' }),
      ]),
    ])
  );

  // Display & Filter Settings
  root.appendChild(
    el('div', { className: 'settings-group' }, [
      el('div', { className: 'settings-group-title', textContent: '表示・フィルタ設定' }),
      createSettingSelect('セーフモード', 'R-18 / R-18G 作品の表示範囲', state.filters.safeMode, [
        ['SAFE', '全年齢のみ'],
        ['R18', 'R-18を含む'],
        ['ALL', 'すべて（R-18G含む）'],
      ], (v) => { state.filters.safeMode = v; persistFilters(); renderActiveTab(); }),
      createSettingSelect('AI生成作品フィルタ', 'AI作品の扱い', state.filters.aiFilter, [
        ['ALL', 'すべて表示'],
        ['NO_AI', 'AI作品を隠す'],
        ['AI_ONLY', 'AI作品のみ'],
      ], (v) => { state.filters.aiFilter = v; persistFilters(); renderActiveTab(); }),
      createSettingSelect('テーマ', '外観の配色', state.settings.theme, [
        ['system', 'システム設定に従う'],
        ['light', 'ライト'],
        ['dark', 'ダーク'],
      ], (v) => { state.settings.theme = v; persistSettings(); }),
      createSettingSelect('PCグリッド列数', '一覧画面の列数', String(state.settings.gridColumns), [
        ['2', '2列'],
        ['3', '3列'],
        ['4', '4列'],
        ['5', '5列'],
      ], (v) => { state.settings.gridColumns = Number(v); persistSettings(); }),
      createSettingSelect('詳細画面の画質', '表示する画像サイズ', state.settings.imageQuality, [
        ['MEDIUM', '中画質（高速）'],
        ['LARGE', '高画質（推奨）'],
        ['ORIGINAL', 'オリジナル'],
      ], (v) => { state.settings.imageQuality = v; persistSettings(); }),
      createSettingSelect('検索の自動読込ページ数', '人気順ソートで比較するページ数', String(state.settings.deepSearchPages), [
        ['1', '1ページ'],
        ['2', '2ページ'],
        ['3', '3ページ'],
        ['4', '4ページ'],
        ['5', '5ページ'],
        ['6', '6ページ'],
      ], (v) => { state.settings.deepSearchPages = Number(v); persistSettings(); }),
    ])
  );

  // Bookmark Protection Settings
  root.appendChild(
    el('div', { className: 'settings-group' }, [
      el('div', { className: 'settings-group-title', textContent: 'ブックマーク保護 & 保存' }),
      createSettingSwitch('連続ブックマーク保護', '送信間隔を空けてレート制限を防止', state.settings.bookmarkProtection, (v) => {
        state.settings.bookmarkProtection = v;
        persistSettings();
      }),
      createSettingSwitch('ワンタップで非公開ブックマーク', '通常タップを非公開登録にする', state.settings.defaultPrivateBookmark, (v) => {
        state.settings.defaultPrivateBookmark = v;
        persistSettings();
      }),
      createSettingSwitch('ブクマ内のミュート作者を隠す', 'ミュート中の作者を非表示にする', state.settings.autoHideMutedInBookmarks, (v) => {
        state.settings.autoHideMutedInBookmarks = v;
        persistSettings();
      }),
      createSettingSelect('ブックマーク通知', 'トースト表示頻度', state.settings.bookmarkToastMode, [
        ['ALL', 'すべて表示'],
        ['SUMMARY', '最新のみ表示'],
        ['ERRORS_ONLY', 'エラー時のみ'],
      ], (v) => { state.settings.bookmarkToastMode = v; persistSettings(); }),
      createSettingSelect('保存ファイル名形式', 'ダウンロード時のファイル名', state.settings.saveFilenameFormat, [
        ['ID_TITLE_AUTHOR', 'ID_タイトル_作者'],
        ['AUTHOR_ID', '作者_ID'],
        ['ID_ONLY', 'IDのみ'],
      ], (v) => { state.settings.saveFilenameFormat = v; persistSettings(); }),
    ])
  );

  // Relay Server & Security
  root.appendChild(
    el('div', { className: 'settings-group' }, [
      el('div', { className: 'settings-group-title', textContent: 'Cloudflare Workers 中継 & セキュリティ' }),
      el('div', { className: 'setting-row clickable', onClick: openRelaySettingsModal }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: 'Worker（API中継）URL' }),
          el('div', { className: 'setting-sub', textContent: getApiBaseUrl() || '未設定（同一オリジン）' }),
        ]),
        el('span', { textContent: '編集 ›' }),
      ]),
      el('div', { className: 'setting-row' }, [
        el('div', {}, [
          el('div', { className: 'setting-title', textContent: '認証トークンの保存方式' }),
          el('div', { className: 'setting-sub', textContent: 'ブラウザのメモリ内のみ保持（localStorageに保存しません）' }),
        ]),
      ]),
      el('div', { className: 'setting-row clickable', onClick: () => {
        state.filters = { ...DEFAULT_FILTERS };
        state.settings = { ...DEFAULT_SETTINGS };
        persistFilters();
        persistSettings();
        showToast('設定を初期化しました');
        renderActiveTab();
      } }, [
        el('div', {}, [
          el('div', { className: 'setting-title', style: 'color:var(--danger);', textContent: 'すべての設定をリセット' }),
          el('div', { className: 'setting-sub', textContent: 'フィルタ・表示設定を初期値に戻します' }),
        ]),
      ]),
    ])
  );
}

// --- Modals ---
function openRelaySettingsModal() {
  let close = () => {};
  const input = el('input', {
    className: 'text-input',
    type: 'url',
    value: getApiBaseUrl(),
    placeholder: '例: https://pxesora-api.your-name.workers.dev',
  });
  const statusEl = el('div', { className: 'setting-sub', textContent: '通常は web/public/config.js の DEFAULT_WORKER_URL を使用します。別の Worker を試したい場合のみ入力してください。' });

  const saveAndTest = async () => {
    const normalized = normalizeApiBaseUrl(input.value);
    if (normalized === null) {
      statusEl.textContent = 'URLは https://（または localhost / 127.0.0.1 の http://）で入力してください。';
      statusEl.style.color = 'var(--danger)';
      return;
    }
    setApiBaseUrl(normalized);
    saveJsonStorage(STORAGE_KEYS.apiBaseUrl, normalized);
    statusEl.textContent = '接続テスト中...';
    statusEl.style.color = 'var(--text-muted)';
    await refreshServerHealthBanner();
    if (state.health?.ok) {
      showToast('中継サーバーに接続しました');
      close();
      renderActiveTab();
    } else {
      statusEl.textContent = '接続できませんでした。URLとサーバー側の ALLOWED_ORIGINS 設定を確認してください。';
      statusEl.style.color = 'var(--danger)';
    }
  };

  close = openModal({
    title: 'API中継サーバー設定',
    narrow: true,
    body: [
      el('label', { className: 'field-label' }, ['中継サーバーURL', input]),
      statusEl,
      el('div', { style: 'display:flex;gap:8px;justify-content:flex-end;' }, [
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: '空欄にする',
          onClick: () => {
            input.value = '';
          },
        }),
        el('button', {
          className: 'primary-btn',
          type: 'button',
          textContent: '保存して接続確認',
          onClick: saveAndTest,
        }),
      ]),
    ],
  });
}
function openLoginModal() {
  let selectedTab = 'oauth'; // oauth | token | guest
  let oauthPopup = null;
  let submitting = false;
  let cachedPkceUrl = '';
  let pkceUrlPromise = null;
  let oauthStatusKind = 'idle'; // idle | waiting | working | error
  let oauthStatusText = '';
  let close = () => {};
  const user = getAuthUser();

  const tabContent = el('div', { style: 'display:flex;flex-direction:column;gap:12px;' });
  const tabsBar = el('div', { className: 'modal-tabs' });
  const statusBanner = el('div', { className: 'oauth-status' });

  const hasOauthHelper = () =>
    document.documentElement.dataset.pxesoraOauthHelper === '1';

  const getDefaultStatusText = () =>
    hasOauthHelper()
      ? '「1. pixivにログイン」を押すと、完了後に自動でウィンドウが閉じてログインされます。'
      : '手順に沿って操作してください。ログイン後にこの画面でURLを貼り付けると自動で閉じてログインされます。';

  const setOauthStatus = (kind, text) => {
    oauthStatusKind = kind;
    oauthStatusText = text;
    statusBanner.className = kind === 'idle' ? 'oauth-status' : `oauth-status ${kind}`;
    statusBanner.textContent = text;
  };

  setOauthStatus('idle', getDefaultStatusText());

  const closeOAuthPopup = () => {
    try {
      if (oauthPopup && !oauthPopup.closed) oauthPopup.close();
    } catch {
      // ignore
    }
    oauthPopup = null;
  };

  const preparePkceUrl = () => {
    if (pkceUrlPromise) return pkceUrlPromise;
    pkceUrlPromise = createPkceLoginUrl()
      .then((url) => {
        cachedPkceUrl = url;
        return url;
      })
      .catch((err) => {
        pkceUrlPromise = null;
        throw err;
      });
    return pkceUrlPromise;
  };

  // Pre-fetch PKCE URL when modal opens so window.open stays synchronous inside click
  preparePkceUrl().catch(() => {
    // will retry on click
  });

  const completeCodeLogin = async (rawValue) => {
    const val = String(rawValue || '').trim();
    if (!val || submitting) return;
    submitting = true;
    setOauthStatus('working', 'ログイン処理中です…（完了すると自動で閉じます）');
    try {
      const u = await exchangePkceCode(val);
      closeOAuthPopup();
      close();
      showToast(`「${u.name}」でログインしました`);
      onLoggedIn();
    } catch (err) {
      setOauthStatus('error', `ログインに失敗しました: ${err.message}（もう一度やり直してください）`);
      cachedPkceUrl = '';
      pkceUrlPromise = null;
      preparePkceUrl().catch(() => { /* ignore */ });
      showToast(err.message, true);
    } finally {
      submitting = false;
    }
  };

  const openOAuthWindow = async () => {
    // Open synchronously inside the click handler so popup blockers allow it
    // and window.opener / oauthPopup.close() work reliably with the address bar visible
    closeOAuthPopup();
    const targetInitial = cachedPkceUrl || 'about:blank';
    if (hasOauthHelper()) {
      window.dispatchEvent(new CustomEvent('pxesora-oauth-start'));
    }
    const win = window.open(
      targetInitial,
      'pxesora_oauth',
      'width=520,height=760,resizable=yes,scrollbars=yes'
    );
    oauthPopup = win;

    if (!win) {
      setOauthStatus('error', 'ポップアップがブロックされました。ブラウザのポップアップ許可をオンにするか、もう一度押してください。');
      showToast('ポップアップがブロックされました', true);
      return;
    }

    setOauthStatus(
      'waiting',
      hasOauthHelper()
        ? 'pixivログイン中… 完了すると自動で閉じてログインされます。'
        : 'pixivログイン中… 白い画面が出たらURLをコピーしてここに戻り、Ctrl+V（または下のボタン）を押してください。'
    );

    if (!cachedPkceUrl) {
      try {
        const url = await preparePkceUrl();
        if (oauthPopup && !oauthPopup.closed) {
          oauthPopup.location.href = url;
        }
      } catch (err) {
        closeOAuthPopup();
        setOauthStatus('error', `ログインURLの取得に失敗しました: ${err.message}`);
        showToast(err.message, true);
      }
    }
  };

  const onOAuthMessage = (event) => {
    if (event.origin !== 'https://app-api.pixiv.net') return;
    if (!oauthPopup || event.source !== oauthPopup) return;
    const data = event.data;
    if (!data || data.type !== 'pxesora-oauth-code' || typeof data.code !== 'string') return;
    if (!data.code.trim()) return;
    closeOAuthPopup();
    completeCodeLogin(data.code);
  };

  const onGlobalPaste = (event) => {
    if (selectedTab !== 'oauth' || submitting) return;
    const active = document.activeElement;
    if (active && active.tagName === 'INPUT') return;
    const text = (event.clipboardData?.getData('text') || '').trim();
    if (text && text.includes('code=')) {
      event.preventDefault();
      completeCodeLogin(text);
    }
  };

  const renderTab = () => {
    tabsBar.innerHTML = '';
    tabContent.innerHTML = '';

    [
      ['oauth', 'ログイン'],
      ['token', 'トークン'],
      ['guest', 'ゲスト'],
    ].forEach(([key, label]) => {
      tabsBar.appendChild(
        el('button', {
          className: selectedTab === key ? 'modal-tab active' : 'modal-tab',
          type: 'button',
          textContent: label,
          onClick: () => {
            selectedTab = key;
            renderTab();
          },
        })
      );
    });

    if (selectedTab === 'oauth') {
      const helperReady = hasOauthHelper();
      if (oauthStatusKind === 'idle') {
        setOauthStatus('idle', getDefaultStatusText());
      } else {
        setOauthStatus(oauthStatusKind, oauthStatusText);
      }
      tabContent.appendChild(statusBanner);

      const codeInput = el('input', {
        className: 'text-input',
        type: 'text',
        autocomplete: 'off',
        placeholder: 'ここに貼り付け（Ctrl+V）するだけでも自動ログイン',
      });
      codeInput.addEventListener('input', () => {
        const val = codeInput.value.trim();
        if (val.includes('code=')) {
          codeInput.value = '';
          completeCodeLogin(val);
        }
      });
      codeInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && codeInput.value.trim()) {
          const val = codeInput.value.trim();
          codeInput.value = '';
          completeCodeLogin(val);
        }
      });

      tabContent.appendChild(
        el('div', { className: 'oauth-step-card' }, [
          el('div', { className: 'oauth-step-head' }, [
            el('span', { className: 'oauth-step-num', textContent: '1' }),
            el('span', { textContent: 'pixivにログインする' }),
          ]),
          el('button', {
            className: 'primary-btn full-width',
            type: 'button',
            textContent: helperReady
              ? '1. pixivにログイン（自動で閉じる）'
              : '1. pixivにログインする',
            onClick: openOAuthWindow,
          }),
        ])
      );

      tabContent.appendChild(
        el('div', { className: 'oauth-step-card' }, [
          el('div', { className: 'oauth-step-head' }, [
            el('span', { className: 'oauth-step-num', textContent: '2' }),
            el('span', {
              textContent: helperReady
                ? 'ログイン完了を待つだけ'
                : '白い画面のURLをコピーして戻る',
            }),
          ]),
          el('div', {
            className: 'oauth-step-desc',
            textContent: helperReady
              ? '自動復帰ヘルパーが有効です。ログインが完了すると白い画面は自動で閉じ、この画面でログインされます。'
              : 'ログイン後に真っ白な画面が出たら「ログイン成功」です。アドレスバーのURL全体（callback?code=...）をコピーして、下のボタンを押すか貼り付けてください。完了すると両方自動で閉じます。',
          }),
        ])
      );

      tabContent.appendChild(
        el('div', { className: 'oauth-step-card' }, [
          el('div', { className: 'oauth-step-head' }, [
            el('span', { className: 'oauth-step-num', textContent: '3' }),
            el('span', {
              textContent: helperReady
                ? '自動で閉じない場合のみ貼り付け'
                : 'コピーしたURLでログイン完了',
            }),
          ]),
          el('button', {
            className: helperReady ? 'ghost-btn full-width' : 'primary-btn full-width',
            type: 'button',
            textContent: 'コピーしたURLでログイン（自動で閉じる）',
            onClick: async () => {
              try {
                const text = (await navigator.clipboard.readText()).trim();
                if (!text) {
                  setOauthStatus('error', 'クリップボードが空です。白い画面のURLをコピーしてから押してください。');
                  showToast('クリップボードが空です', true);
                  return;
                }
                await completeCodeLogin(text);
              } catch {
                setOauthStatus('error', 'クリップボードを読み取れませんでした。下の入力欄に貼り付けてください。');
                codeInput.focus();
              }
            },
          }),
          codeInput,
          el('button', {
            className: 'ghost-btn full-width',
            type: 'button',
            textContent: '入力したコードで認証完了',
            onClick: () => {
              const val = codeInput.value.trim();
              if (!val) return;
              codeInput.value = '';
              completeCodeLogin(val);
            },
          }),
        ])
      );

      tabContent.appendChild(
        el('div', { className: 'oauth-helper-note' }, [
          helperReady
            ? el('span', { textContent: '自動復帰ヘルパー有効中（うまく動かない場合は上の手順3で貼り付けできます）' })
            : el('span', {}, [
                el('span', { textContent: 'PC等でコピペも省略したい場合：' }),
                el('a', {
                  href: './pxesora-oauth-redirect.user.js',
                  target: '_blank',
                  rel: 'noopener noreferrer',
                  textContent: '自動復帰スクリプト（Tampermonkey等）',
                }),
              ]),
        ])
      );
    } else if (selectedTab === 'token') {
      const tokenInput = el('input', {
        className: 'text-input',
        type: 'password',
        autocomplete: 'off',
        placeholder: 'Refresh Token を貼り付け',
      });
      const togglePw = el('button', {
        className: 'icon-btn',
        type: 'button',
        textContent: '表示',
        style: 'font-size:12px;padding:0 10px;',
        'aria-label': '表示切替',
        onClick: (e) => {
          const isPw = tokenInput.type === 'password';
          tokenInput.type = isPw ? 'text' : 'password';
          e.currentTarget.textContent = isPw ? '隠す' : '表示';
        },
      });
      tabContent.appendChild(
        el('div', { style: 'font-size:13px;color:var(--text-muted);line-height:1.5;' }, [
          '他のクライアント等で取得済みの pixiv OAuth Refresh Token を貼り付けて連携できます。',
        ])
      );
      tabContent.appendChild(el('div', { className: 'pw-wrap' }, [tokenInput, togglePw]));
      tabContent.appendChild(
        el('button', {
          className: 'primary-btn full-width',
          type: 'button',
          textContent: 'トークンで連携してログイン',
          onClick: async () => {
            const val = tokenInput.value.trim();
            if (!val) return;
            tokenInput.value = '';
            try {
              const u = await loginWithRefreshToken(val);
              close();
              showToast(`「${u.name}」でログインしました`);
              onLoggedIn();
            } catch (err) {
              showToast(err.message, true);
            }
          },
        })
      );
    } else {
      tabContent.appendChild(
        el('div', { style: 'font-size:13px;color:var(--text-muted);line-height:1.6;' }, [
          '未ログイン状態で画面構成・設定・ミュート管理などを確認できます。pixiv のおすすめ・ランキング・検索・ブックマークを利用するには「ログイン」タブからご自身のアカウントで連携してください。',
        ])
      );
      tabContent.appendChild(
        el('button', {
          className: 'primary-btn full-width',
          type: 'button',
          textContent: 'ゲストモードで利用',
          onClick: () => {
            close();
            showToast('ゲストモードで利用中');
          },
        })
      );
    }
  };

  renderTab();

  const statusCard =
    user && isLoggedIn()
      ? el('div', { className: 'oauth-info-card', style: 'flex-direction:row;align-items:center;justify-content:space-between;' }, [
          el('div', {}, [
            el('div', { style: 'font-weight:800;color:var(--text);', textContent: `ログイン中: ${user.name}` }),
            el('div', { textContent: `@${user.account} (ID: ${user.id})` }),
          ]),
          el('button', {
            className: 'ghost-btn',
            type: 'button',
            textContent: 'ログアウト',
            onClick: () => {
              clearAuthSession();
              state.homeItems = [];
              state.rankingItems = [];
              state.bookmarkItems = [];
              state.accountStats = null;
              state.followingUsers = [];
              state.accountHistory = [];
              updateAuthUI();
              close();
              showToast('ログアウトしました');
              renderActiveTab();
            },
          }),
        ])
      : null;

  const onHelperReady = () => {
    if (selectedTab === 'oauth') renderTab();
  };
  window.addEventListener('pxesora-oauth-helper-ready', onHelperReady);
  window.addEventListener('message', onOAuthMessage);
  window.addEventListener('paste', onGlobalPaste);

  close = openModal({
    title: 'pixivアカウント連携',
    narrow: true,
    onClose: () => {
      window.removeEventListener('pxesora-oauth-helper-ready', onHelperReady);
      window.removeEventListener('message', onOAuthMessage);
      window.removeEventListener('paste', onGlobalPaste);
      closeOAuthPopup();
    },
    body: el('div', { style: 'display:flex;flex-direction:column;gap:12px;' }, [
      statusCard,
      tabsBar,
      tabContent,
    ]),
  });
}

function openFilterModal() {
  const draft = { ...state.filters };
  let close = () => {};

  const makeSelect = (label, key, options) => {
    const sel = el(
      'select',
      { className: 'select-input' },
      options.map(([v, l]) => {
        const o = el('option', { value: v, textContent: l });
        if (String(draft[key]) === String(v)) o.selected = true;
        return o;
      })
    );
    sel.addEventListener('change', () => {
      draft[key] = sel.value;
    });
    return el('label', { className: 'field-label' }, [label, sel]);
  };

  const makeNum = (label, key) => {
    const inp = el('input', { className: 'text-input', type: 'number', min: '0', value: String(draft[key] || 0) });
    inp.addEventListener('input', () => {
      draft[key] = Math.max(0, Number(inp.value) || 0);
    });
    return el('label', { className: 'field-label' }, [label, inp]);
  };

  const negInput = el('input', { className: 'text-input', type: 'text', value: draft.negativeTags, placeholder: 'スペース区切りで除外タグ' });
  negInput.addEventListener('input', () => {
    draft.negativeTags = negInput.value;
  });

  const exactChk = el('input', { type: 'checkbox' });
  exactChk.checked = Boolean(draft.exactMatchOnly);
  exactChk.addEventListener('change', () => {
    draft.exactMatchOnly = exactChk.checked;
  });

  const body = [
    el('div', { className: 'field-grid' }, [
      makeSelect('並び順', 'sortOrder', [
        ['POPULARITY_BOOKMARKS', '人気順（ブックマーク）'],
        ['POPULARITY_LIKES', '人気順（いいね）'],
        ['BOOKMARK_RATE', 'ブクマ率順'],
        ['NEWEST', '新しい順'],
        ['OLDEST', '古い順'],
      ]),
      makeSelect('セーフモード', 'safeMode', [
        ['SAFE', '全年齢のみ'],
        ['R18', 'R-18を含む'],
        ['ALL', 'すべて（R-18G含む）'],
      ]),
      makeSelect('AI生成作品', 'aiFilter', [
        ['ALL', 'すべて表示'],
        ['NO_AI', 'AI作品を隠す'],
        ['AI_ONLY', 'AI作品のみ'],
      ]),
      makeSelect('縦横比', 'aspectRatio', [
        ['ALL', 'すべて'],
        ['PORTRAIT', '縦長'],
        ['LANDSCAPE', '横長'],
        ['SQUARE', '正方形'],
      ]),
      makeSelect('種別', 'typeFilter', [
        ['ALL', 'すべて'],
        ['ILLUST', 'イラスト'],
        ['MANGA', 'マンガ'],
        ['UGOIRA', 'うごイラ'],
        ['MULTI_PAGE', '複数ページ'],
      ]),
      makeSelect('投稿期間', 'timeRange', [
        ['ALL', 'すべて'],
        ['DAY', '24時間以内'],
        ['WEEK', '1週間以内'],
        ['MONTH', '1か月以内'],
        ['YEAR', '1年以内'],
      ]),
      makeSelect('ブックマーク状態', 'bookmarkStatus', [
        ['ALL', 'すべて'],
        ['BOOKMARKED', 'ブクマ済みのみ'],
        ['UNBOOKMARKED', '未ブクマのみ'],
      ]),
      makeNum('最低ブックマーク数', 'minBookmarks'),
      makeNum('最低いいね数', 'minLikes'),
      makeNum('最低ブクマ率 (%)', 'minBookmarkRate'),
    ]),
    el('label', { className: 'field-label' }, ['除外タグ', negInput]),
    el('label', { style: 'display:flex;align-items:center;gap:8px;font-size:13px;font-weight:700;' }, [exactChk, 'タグ完全一致のみ']),
    el('div', { style: 'display:flex;gap:10px;justify-content:flex-end;' }, [
      el('button', {
        className: 'ghost-btn',
        type: 'button',
        textContent: 'リセット',
        onClick: () => {
          state.filters = { ...DEFAULT_FILTERS };
          persistFilters();
          renderActiveTab();
          close();
        },
      }),
      el('button', {
        className: 'primary-btn',
        type: 'button',
        textContent: '適用',
        onClick: () => {
          state.filters = { ...draft };
          persistFilters();
          renderActiveTab();
          close();
        },
      }),
    ]),
  ];

  close = openModal({ title: '絞り込み・並び替え', body });
}

async function openIllustById(illustId) {
  const cached = illustCache.get(Number(illustId));
  if (cached) {
    openIllustDetail(cached);
    return;
  }
  try {
    const illust = await fetchIllustDetail(Number(illustId));
    if (illust) {
      cacheIllusts([illust]);
      openIllustDetail(illust);
    } else {
      showToast('作品が見つかりませんでした', true);
    }
  } catch (err) {
    showToast(`作品取得エラー: ${err.message}`, true);
  }
}

function openIllustDetail(illust) {
  pushLocalHistory(illust);
  let pageIndex = 0;
  const totalPages = illust.pages?.length || 1;
  let close = () => {};

  const imageEl = el('img', {
    src: proxyImageUrl(getPreferredImageUrl(illust, 0)),
    alt: illust.title,
    onClick: () => openLightbox(illust, pageIndex, () => syncBookmarkButton()),
  });
  const counterEl = el('span', { className: 'page-counter', textContent: `1 / ${totalPages}`, hidden: totalPages <= 1 });

  const updatePage = (next) => {
    pageIndex = (next + totalPages) % totalPages;
    imageEl.src = proxyImageUrl(getPreferredImageUrl(illust, pageIndex));
    counterEl.textContent = `${pageIndex + 1} / ${totalPages}`;
  };

  // Compact bookmark button placed right beside the title with count underneath (matches Android PxEsora!)
  const bmCircle = el('div', { className: 'title-bookmark-circle' });
  const bmCount = el('span', { className: 'title-bookmark-count' });
  const bmBtn = el('button', {
    className: 'title-bookmark-col',
    type: 'button',
    'aria-label': 'ブックマーク',
    onClick: () => handleBookmarkToggle(illust, false, syncBookmarkButton),
  }, [bmCircle, bmCount]);

  const syncBookmarkButton = () => {
    bmBtn.classList.toggle('active', Boolean(illust.isBookmarked));
    bmCircle.textContent = illust.isBookmarked ? '♥' : '♡';
    bmCount.textContent = formatCount(illust.totalBookmarks);
  };
  syncBookmarkButton();

  const followBtn = el('button', {
    className: illust.author.isFollowed ? 'ghost-btn' : 'primary-btn',
    type: 'button',
    textContent: illust.author.isFollowed ? 'フォロー中' : 'フォロー',
    onClick: async () => {
      if (!isLoggedIn()) return openLoginModal();
      const next = !illust.author.isFollowed;
      try {
        await setFollowState(illust.author.id, next);
        illust.author.isFollowed = next;
        followBtn.className = next ? 'ghost-btn' : 'primary-btn';
        followBtn.textContent = next ? 'フォロー中' : 'フォロー';
        showToast(next ? 'フォローしました' : 'フォロー解除しました');
      } catch (err) {
        showToast(err.message, true);
      }
    },
  });

  const relatedSlot = el('div', {});
  fetchRelatedIllusts(illust.id)
    .then((rel) => {
      if (!rel.length) return;
      cacheIllusts(rel);
      relatedSlot.appendChild(el('div', { className: 'section-title' }, [el('span', { textContent: '関連作品' })]));
      relatedSlot.appendChild(
        el(
          'div',
          { className: 'related-grid' },
          rel.slice(0, 12).map((r) =>
            el('img', {
              src: proxyImageUrl(r.squareMediumUrl || r.mediumUrl),
              alt: r.title,
              loading: 'lazy',
              onClick: () => {
                close();
                openIllustDetail(r);
              },
            })
          )
        )
      );
    })
    .catch(() => {});

  const captionBox = el('div', { className: 'caption-box' });
  if (illust.caption) {
    captionBox.appendChild(buildSafeCaptionFragment(illust.caption));
  }

  const headerExtra = el('div', { style: 'display:flex;gap:6px;flex-wrap:wrap;' }, [
    el('button', {
      className: 'icon-btn',
      type: 'button',
      title: '全画面表示',
      textContent: '⛶',
      onClick: () => openLightbox(illust, pageIndex, syncBookmarkButton),
    }),
    el('button', {
      className: 'icon-btn',
      type: 'button',
      title: '保存',
      textContent: '⬇',
      onClick: () => triggerDownload(illust, pageIndex),
    }),
    el('a', {
      className: 'icon-btn',
      href: `https://www.pixiv.net/artworks/${illust.id}`,
      target: '_blank',
      rel: 'noopener noreferrer',
      title: 'pixiv公式で開く',
      textContent: '↗',
    }),
  ]);

  const body = [
    el('div', { className: 'detail-image-box' }, [
      imageEl,
      totalPages > 1 ? el('button', { className: 'page-nav-btn prev', type: 'button', textContent: '‹', onClick: () => updatePage(pageIndex - 1) }) : null,
      totalPages > 1 ? el('button', { className: 'page-nav-btn next', type: 'button', textContent: '›', onClick: () => updatePage(pageIndex + 1) }) : null,
      counterEl,
    ]),
    el('div', { className: 'detail-author-bar' }, [
      el('div', {
        style: 'display:flex;align-items:center;gap:10px;cursor:pointer;',
        onClick: () => {
          close();
          openAuthorById(illust.author.id);
        },
      }, [
        el('img', {
          src: proxyImageUrl(illust.author.avatarUrl),
          alt: illust.author.name,
          style: 'width:40px;height:40px;border-radius:50%;object-fit:cover;',
        }),
        el('div', {}, [
          el('div', { style: 'font-weight:700;', textContent: illust.author.name }),
          el('div', { style: 'font-size:12px;color:var(--text-muted);', textContent: `@${illust.author.account}` }),
        ]),
      ]),
      el('div', { style: 'display:flex;gap:8px;flex-wrap:wrap;' }, [
        followBtn,
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: '非公開ブクマ',
          onClick: () => handleBookmarkToggle(illust, true, syncBookmarkButton),
        }),
        el('button', {
          className: 'ghost-btn',
          type: 'button',
          textContent: '非表示',
          onClick: () => {
            muteAuthor(illust.author);
            close();
          },
        }),
      ]),
    ]),
    // Title row with compact bookmark icon + count underneath on the right
    el('div', { className: 'detail-title-row' }, [
      el('h3', { className: 'detail-title', textContent: illust.title || '無題' }),
      bmBtn,
    ]),
    el('div', { className: 'detail-stats' }, [
      el('span', { className: 'stat-star', textContent: `★ ${formatCount(illust.totalBookmarks)}` }),
      el('span', { className: 'stat-pink', textContent: `♥ ${formatCount(illust.totalLikes)}` }),
      el('span', { textContent: `👁 ${formatCount(illust.totalViews)}` }),
      illust.totalViews > 0 ? el('span', { style: 'color:var(--primary);font-weight:700;', textContent: `ブクマ率 ${illust.bookmarkRatePercent.toFixed(1)}%` }) : null,
      el('span', { textContent: `${illust.width}×${illust.height}` }),
      el('button', {
        className: 'chip',
        style: 'min-height:26px;padding:2px 8px;font-size:11px;',
        type: 'button',
        textContent: `ID: ${illust.id} (コピー)`,
        onClick: async () => {
          await navigator.clipboard?.writeText(String(illust.id)).catch(() => {});
          showToast(`作品ID「${illust.id}」をコピーしました`);
        },
      }),
      illust.createDate ? el('span', { textContent: illust.createDate.slice(0, 10) }) : null,
      totalPages > 1
        ? el('button', {
            className: 'chip',
            style: 'min-height:26px;padding:2px 8px;font-size:11px;',
            type: 'button',
            textContent: `全${totalPages}Pを保存`,
            onClick: () => {
              for (let i = 0; i < totalPages; i++) {
                setTimeout(() => triggerDownload(illust, i), i * 350);
              }
            },
          })
        : null,
    ]),
    illust.caption ? captionBox : null,
    el(
      'div',
      { className: 'chip-row wrap' },
      illust.tags.map((tag) =>
        el('button', {
          className: 'chip tag-chip',
          type: 'button',
          title: 'クリックで検索 / 右クリックでミュート',
          textContent: `#${tag}`,
          onClick: () => {
            close();
            switchTab('search');
            executeSearch(tag);
          },
          onContextmenu: (e) => {
            e.preventDefault();
            muteTag(tag);
          },
        })
      )
    ),
    relatedSlot,
  ];

  close = openModal({ title: '作品詳細', body, headerExtra });
}

function openLightbox(illust, initialPage = 0, onBookmarkChanged = null) {
  const root = document.getElementById('lightbox-root');
  if (!root) return;
  root.innerHTML = '';
  root.hidden = false;

  let pageIndex = initialPage;
  const totalPages = illust.pages?.length || 1;
  let zoomed = false;

  const stage = el('div', { className: 'lightbox-stage' });
  const img = el('img', {
    src: proxyImageUrl(getPreferredImageUrl(illust, pageIndex)),
    alt: illust.title,
    onClick: () => {
      zoomed = !zoomed;
      stage.classList.toggle('zoomed', zoomed);
    },
  });
  stage.appendChild(img);

  const counter = el('span', { textContent: `${pageIndex + 1} / ${totalPages}` });
  const update = (next) => {
    pageIndex = (next + totalPages) % totalPages;
    img.src = proxyImageUrl(getPreferredImageUrl(illust, pageIndex));
    counter.textContent = `${pageIndex + 1} / ${totalPages}`;
    zoomed = false;
    stage.classList.remove('zoomed');
  };

  const close = () => {
    root.hidden = true;
    root.innerHTML = '';
    document.removeEventListener('keydown', onKey);
  };

  const onKey = (e) => {
    if (e.key === 'Escape') close();
    if (e.key === 'ArrowLeft' && totalPages > 1) update(pageIndex - 1);
    if (e.key === 'ArrowRight' && totalPages > 1) update(pageIndex + 1);
  };
  document.addEventListener('keydown', onKey);

  const bar = el('div', { className: 'lightbox-bar' }, [
    el('button', { className: 'ghost-btn', type: 'button', textContent: '✕ 閉じる', onClick: close }),
    counter,
    el('div', { style: 'display:flex;gap:8px;' }, [
      el('button', {
        className: illust.isBookmarked ? 'pink-btn' : 'ghost-btn',
        type: 'button',
        textContent: illust.isBookmarked ? '♥' : '♡',
        onClick: (e) => {
          handleBookmarkToggle(illust, false, () => {
            e.currentTarget.className = illust.isBookmarked ? 'pink-btn' : 'ghost-btn';
            e.currentTarget.textContent = illust.isBookmarked ? '♥' : '♡';
            onBookmarkChanged?.();
          });
        },
      }),
      el('button', { className: 'ghost-btn', type: 'button', textContent: '⬇ 保存', onClick: () => triggerDownload(illust, pageIndex) }),
    ]),
  ]);

  if (totalPages > 1) {
    stage.appendChild(el('button', { className: 'page-nav-btn prev', type: 'button', textContent: '‹', onClick: () => update(pageIndex - 1) }));
    stage.appendChild(el('button', { className: 'page-nav-btn next', type: 'button', textContent: '›', onClick: () => update(pageIndex + 1) }));
  }

  root.appendChild(bar);
  root.appendChild(stage);
}

async function openAuthorById(userId) {
  if (!userId) return;
  if (!isLoggedIn()) return openLoginModal();
  try {
    const [detail, works] = await Promise.all([
      fetchUserDetail(userId),
      fetchUserIllusts(userId, 'illust'),
    ]);
    cacheIllusts(works.items);
    let close = () => {};
    const followBtn = el('button', {
      className: detail.isFollowed ? 'ghost-btn' : 'primary-btn',
      type: 'button',
      textContent: detail.isFollowed ? 'フォロー中' : 'フォロー',
      onClick: async () => {
        const next = !detail.isFollowed;
        try {
          await setFollowState(detail.id, next);
          detail.isFollowed = next;
          followBtn.className = next ? 'ghost-btn' : 'primary-btn';
          followBtn.textContent = next ? 'フォロー中' : 'フォロー';
        } catch (err) {
          showToast(err.message, true);
        }
      },
    });
    const gridWrap = el('div', { className: 'illust-grid', style: 'grid-template-columns:repeat(auto-fill,minmax(160px,1fr));' });
    for (const ill of works.items) {
      gridWrap.appendChild(
        createIllustCard(ill, {
          onOpen: (item) => {
            close();
            openIllustDetail(item);
          },
          onBookmarkToggle: (item) => handleBookmarkToggle(item),
          onOpenAuthor: () => {},
        })
      );
    }
    const body = [
      el('div', { className: 'profile-head' }, [
        el('img', { className: 'profile-avatar', src: proxyImageUrl(detail.avatarUrl), alt: detail.name }),
        el('div', { style: 'flex:1;' }, [
          el('div', { style: 'font-size:18px;font-weight:800;', textContent: detail.name }),
          el('div', { style: 'font-size:12px;color:var(--text-muted);', textContent: `@${detail.account} · ID: ${detail.id}` }),
          el('div', { style: 'font-size:12px;color:var(--text-muted);margin-top:4px;', textContent: `イラスト ${detail.totalIllusts} / マンガ ${detail.totalManga} / フォロー ${detail.totalFollowUsers}` }),
        ]),
        followBtn,
      ]),
      detail.comment ? el('div', { className: 'caption-box', textContent: detail.comment }) : null,
      gridWrap,
    ];
    close = openModal({ title: detail.name, body });
  } catch (err) {
    showToast(`作者情報の取得に失敗: ${err.message}`, true);
  }
}

function openFollowingModal() {
  let close = () => {};
  const content = state.followingUsers.length > 0
    ? el(
        'div',
        { className: 'user-grid' },
        state.followingUsers.map((u) =>
          createUserCard(u, {
            onOpenAuthor: (a) => { close(); openAuthorById(a.id); },
            onOpenIllust: (ill) => { close(); openIllustDetail(ill); },
          })
        )
      )
    : createEmptyState('フォロー中ユーザーがまだ読み込まれていません。', '同期する', async () => {
        await syncAccountData(true);
        close();
        openFollowingModal();
      });
  close = openModal({ title: 'フォロー中ユーザー', body: content });
}

function openHistoryModal() {
  let mode = isLoggedIn() ? 'account' : 'local';
  const bodySlot = el('div', {});
  let close = () => {};

  const renderInner = () => {
    bodySlot.innerHTML = '';
    bodySlot.appendChild(
      el('div', { className: 'chip-row' }, [
        el('button', { className: mode === 'account' ? 'chip active' : 'chip', type: 'button', textContent: 'pixiv同期', onClick: () => { mode = 'account'; renderInner(); } }),
        el('button', { className: mode === 'local' ? 'chip active' : 'chip', type: 'button', textContent: '端末履歴', onClick: () => { mode = 'local'; renderInner(); } }),
      ])
    );
    if (mode === 'account') {
      if (state.accountHistory.length === 0) {
        bodySlot.appendChild(createEmptyState('pixiv同期履歴はありません。', '再取得', async () => {
          await syncAccountData(true);
          renderInner();
        }));
      } else {
        bodySlot.appendChild(
          el('div', { className: 'illust-grid', style: 'grid-template-columns:repeat(auto-fill,minmax(160px,1fr));' },
            state.accountHistory.map((ill) =>
              createIllustCard(ill, {
                onOpen: (item) => { close(); openIllustDetail(item); },
                onBookmarkToggle: (item) => handleBookmarkToggle(item),
                onOpenAuthor: (a) => { close(); openAuthorById(a.id); },
              })
            )
          )
        );
      }
    } else {
      if (state.localHistory.length === 0) {
        bodySlot.appendChild(createEmptyState('端末履歴はありません。'));
      } else {
        bodySlot.appendChild(
          el('div', { style: 'display:flex;justify-content:flex-end;margin-bottom:8px;' }, [
            el('button', {
              className: 'ghost-btn',
              type: 'button',
              textContent: 'すべて削除',
              onClick: () => {
                state.localHistory = [];
                saveJsonStorage(STORAGE_KEYS.localHistory, state.localHistory);
                renderInner();
              },
            }),
          ])
        );
        bodySlot.appendChild(
          el(
            'div',
            { className: 'trending-grid' },
            state.localHistory.map((h) =>
              el('div', { className: 'trending-card', onClick: () => { close(); openIllustById(h.id); } }, [
                h.thumbUrl ? el('img', { src: proxyImageUrl(h.thumbUrl), alt: h.title, loading: 'lazy' }) : null,
                el('div', { className: 'trending-overlay', textContent: h.title || `ID:${h.id}` }),
              ])
            )
          )
        );
      }
    }
  };
  renderInner();
  close = openModal({ title: '閲覧履歴', body: bodySlot });
}

function openMuteManagerModal() {
  const slot = el('div', { style: 'display:flex;flex-direction:column;gap:14px;' });
  const render = () => {
    slot.innerHTML = '';
    const tagInput = el('input', { className: 'text-input', type: 'text', placeholder: '非表示にするタグを追加' });
    slot.appendChild(
      el('div', { style: 'display:flex;gap:8px;' }, [
        tagInput,
        el('button', {
          className: 'primary-btn',
          type: 'button',
          textContent: '追加',
          onClick: () => {
            if (tagInput.value.trim()) {
              muteTag(tagInput.value.trim());
              render();
            }
          },
        }),
      ])
    );

    slot.appendChild(el('div', { className: 'section-title', style: 'margin:0;' }, [el('span', { textContent: `非表示タグ (${state.mutedTags.length})` })]));
    slot.appendChild(
      el('div', { className: 'chip-row wrap' },
        state.mutedTags.map((tag) =>
          el('button', {
            className: 'chip',
            type: 'button',
            textContent: `#${tag} ✕`,
            onClick: () => {
              state.mutedTags = state.mutedTags.filter((t) => t !== tag);
              saveJsonStorage(STORAGE_KEYS.mutedTags, state.mutedTags);
              render();
              renderActiveTab();
            },
          })
        )
      )
    );

    slot.appendChild(el('div', { className: 'section-title', style: 'margin:0;' }, [el('span', { textContent: `非表示ユーザー (${state.mutedUsers.length})` })]));
    slot.appendChild(
      el('div', { className: 'chip-row wrap' },
        state.mutedUsers.map((u) =>
          el('button', {
            className: 'chip',
            type: 'button',
            textContent: `${u.name} (${u.id}) ✕`,
            onClick: () => {
              state.mutedUsers = state.mutedUsers.filter((x) => x.id !== u.id);
              saveJsonStorage(STORAGE_KEYS.mutedUsers, state.mutedUsers);
              render();
              renderActiveTab();
            },
          })
        )
      )
    );
  };
  render();
  openModal({ title: 'ミュート管理（無制限）', body: slot });
}

async function refreshServerHealthBanner() {
  const warn = document.getElementById('server-warning');
  const isStaticPages =
    window.location.hostname.endsWith('.pages.dev') ||
    window.location.hostname.endsWith('.github.io');
  warn.innerHTML = '';

  if (isStaticPages && !getApiBaseUrl()) {
    state.health = null;
    warn.appendChild(document.createTextNode('公開設定が未完了です：管理者は web/public/config.js の DEFAULT_WORKER_URL に Cloudflare Worker のURLを設定してください。 '));
    warn.appendChild(el('button', { className: 'ghost-btn', style: 'min-height:30px;padding:4px 10px;margin-left:6px;', type: 'button', textContent: '一時的にURLを指定', onClick: openRelaySettingsModal }));
    warn.hidden = false;
    return;
  }

  try {
    state.health = await checkServerHealth();
    if (!state.health.oauthConfigured || !state.health.hashSaltConfigured) {
      warn.textContent = 'Worker未設定: wrangler secret put で PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を登録してください。';
      warn.hidden = false;
    } else {
      warn.hidden = true;
    }
  } catch {
    state.health = null;
    warn.appendChild(document.createTextNode('API中継サーバー（Worker）に接続できませんでした。 '));
    warn.appendChild(el('button', { className: 'ghost-btn', style: 'min-height:30px;padding:4px 10px;margin-left:6px;', type: 'button', textContent: 'Worker URLを設定', onClick: openRelaySettingsModal }));
    warn.hidden = false;
  }
}

// --- Bootstrap ---
async function init() {
  const savedBaseUrl = loadJsonStorage(STORAGE_KEYS.apiBaseUrl, '');
  const initialWorkerUrl = typeof savedBaseUrl === 'string' && savedBaseUrl.trim()
    ? savedBaseUrl
    : DEFAULT_WORKER_URL;
  if (typeof initialWorkerUrl === 'string' && initialWorkerUrl.trim()) {
    setApiBaseUrl(initialWorkerUrl);
  }

  applyVisualSettings();
  updateFilterBadge();
  updateAuthUI();

  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab));
  });
  document.getElementById('btn-open-filter').addEventListener('click', openFilterModal);
  document.getElementById('btn-nav-filter').addEventListener('click', openFilterModal);
  document.getElementById('btn-open-auth').addEventListener('click', openLoginModal);
  document.getElementById('btn-nav-login').addEventListener('click', openLoginModal);
  document.getElementById('btn-refresh').addEventListener('click', () => {
    if (state.tab === 'home') loadHome();
    else if (state.tab === 'ranking') loadRanking();
    else if (state.tab === 'search') executeSearch(state.searchQuery);
    else if (state.tab === 'bookmarks') loadBookmarks();
    else if (state.tab === 'profile') syncAccountData(true);
  });
  document.getElementById('btn-random-pick').addEventListener('click', () => {
    const pool = applyFiltersAndSort(getCurrentFeedPool(), {
      filters: state.filters,
      mutedUserIds: mutedUserIdSet(),
      mutedTags: mutedTagSet(),
    });
    if (pool.length === 0) {
      showToast('表示できる作品がありません');
      return;
    }
    const pick = pool[Math.floor(Math.random() * pool.length)];
    openIllustDetail(pick);
  });

  await refreshServerHealthBanner();

  // Auto-complete OAuth if the page is opened with ?code=...
  const params = new URLSearchParams(window.location.search);
  const urlCode = params.get('code');
  if (urlCode) {
    params.delete('code');
    const cleanQuery = params.toString();
    window.history.replaceState({}, '', `${window.location.pathname}${cleanQuery ? `?${cleanQuery}` : ''}${window.location.hash}`);
    try {
      showToast('pixiv認証を完了しています...');
      const u = await exchangePkceCode(urlCode);
      showToast(`「${u.name}」でログインしました`);
      await onLoggedIn();
      return;
    } catch (err) {
      showToast(`認証エラー: ${err.message}`, true);
    }
  }

  renderActiveTab();
}

init();
