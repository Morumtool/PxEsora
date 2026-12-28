export const DEFAULT_FILTERS = {
  safeMode: 'SAFE', // SAFE | R18 | ALL
  aiFilter: 'ALL', // ALL | NO_AI | AI_ONLY
  sortOrder: 'POPULARITY_BOOKMARKS', // POPULARITY_BOOKMARKS | POPULARITY_LIKES | BOOKMARK_RATE | NEWEST | OLDEST
  minBookmarks: 0,
  minLikes: 0,
  minBookmarkRate: 0,
  aspectRatio: 'ALL', // ALL | PORTRAIT | LANDSCAPE | SQUARE
  typeFilter: 'ALL', // ALL | ILLUST | MANGA | UGOIRA | MULTI_PAGE
  timeRange: 'ALL', // ALL | DAY | WEEK | MONTH | YEAR
  bookmarkStatus: 'ALL', // ALL | BOOKMARKED | UNBOOKMARKED
  exactMatchOnly: false,
  negativeTags: '',
};

export const DEFAULT_SETTINGS = {
  theme: 'system', // system | light | dark
  gridColumns: 4, // 2 | 3 | 4 | 5
  imageQuality: 'LARGE', // MEDIUM | LARGE | ORIGINAL
  bookmarkProtection: true,
  bookmarkToastMode: 'SUMMARY', // ALL | SUMMARY | ERRORS_ONLY
  defaultPrivateBookmark: false,
  autoHideMutedInBookmarks: true,
  deepSearchPages: 3, // 1..6
  saveFilenameFormat: 'ID_TITLE_AUTHOR',
};

export function countActiveFilters(filters) {
  let count = 0;
  if (filters.safeMode !== DEFAULT_FILTERS.safeMode) count++;
  if (filters.aiFilter !== DEFAULT_FILTERS.aiFilter) count++;
  if (filters.sortOrder !== DEFAULT_FILTERS.sortOrder) count++;
  if (filters.minBookmarks > 0) count++;
  if (filters.minLikes > 0) count++;
  if (filters.minBookmarkRate > 0) count++;
  if (filters.aspectRatio !== 'ALL') count++;
  if (filters.typeFilter !== 'ALL') count++;
  if (filters.timeRange !== 'ALL') count++;
  if (filters.bookmarkStatus !== 'ALL') count++;
  if (filters.exactMatchOnly) count++;
  if (String(filters.negativeTags || '').trim()) count++;
  return count;
}

export function applyFiltersAndSort(items, options) {
  const {
    filters,
    mutedUserIds = new Set(),
    mutedTags = new Set(),
    query = '',
    titlePriority = false,
  } = options;

  const negTags = String(filters.negativeTags || '')
    .split(/[\s,、]+/)
    .map((t) => t.trim().toLowerCase())
    .filter(Boolean);

  const normalizedQuery = String(query || '').trim().toLowerCase();
  const nowMs = Date.now();
  const rangeMsMap = {
    DAY: 86400 * 1000,
    WEEK: 7 * 86400 * 1000,
    MONTH: 30 * 86400 * 1000,
    YEAR: 365 * 86400 * 1000,
  };

  let filtered = (items || []).filter((illust) => {
    if (!illust) return false;
    if (mutedUserIds.has(illust.author?.id)) return false;

    const tagsLower = (illust.tags || []).map((t) => t.toLowerCase());
    if (tagsLower.some((t) => mutedTags.has(t))) return false;
    if (negTags.length > 0 && tagsLower.some((t) => negTags.some((nt) => t.includes(nt)))) return false;

    if (filters.safeMode === 'SAFE' && (illust.isR18 || illust.isR18G)) return false;
    if (filters.safeMode === 'R18' && illust.isR18G) return false;

    if (filters.aiFilter === 'NO_AI' && illust.isAiGenerated) return false;
    if (filters.aiFilter === 'AI_ONLY' && !illust.isAiGenerated) return false;

    if (filters.minBookmarks > 0 && illust.totalBookmarks < filters.minBookmarks) return false;
    if (filters.minLikes > 0 && illust.totalLikes < filters.minLikes) return false;
    if (filters.minBookmarkRate > 0 && illust.bookmarkRatePercent < filters.minBookmarkRate) return false;

    if (filters.aspectRatio === 'PORTRAIT' && illust.aspectRatio >= 0.92) return false;
    if (filters.aspectRatio === 'LANDSCAPE' && illust.aspectRatio <= 1.08) return false;
    if (filters.aspectRatio === 'SQUARE' && (illust.aspectRatio < 0.92 || illust.aspectRatio > 1.08)) return false;

    if (filters.typeFilter === 'ILLUST' && illust.type !== 'illust') return false;
    if (filters.typeFilter === 'MANGA' && illust.type !== 'manga') return false;
    if (filters.typeFilter === 'UGOIRA' && illust.type !== 'ugoira') return false;
    if (filters.typeFilter === 'MULTI_PAGE' && illust.pageCount <= 1) return false;

    if (filters.timeRange !== 'ALL' && illust.createDate) {
      const createdMs = Date.parse(illust.createDate);
      const limit = rangeMsMap[filters.timeRange];
      if (!Number.isNaN(createdMs) && limit && nowMs - createdMs > limit) return false;
    }

    if (filters.bookmarkStatus === 'BOOKMARKED' && !illust.isBookmarked) return false;
    if (filters.bookmarkStatus === 'UNBOOKMARKED' && illust.isBookmarked) return false;

    if (normalizedQuery && filters.exactMatchOnly) {
      if (!tagsLower.includes(normalizedQuery)) return false;
    }

    return true;
  });

  if (titlePriority && normalizedQuery) {
    filtered = [...filtered].sort((a, b) => {
      const aHit = a.title.toLowerCase().includes(normalizedQuery) ? 1 : 0;
      const bHit = b.title.toLowerCase().includes(normalizedQuery) ? 1 : 0;
      if (aHit !== bHit) return bHit - aHit;
      return b.totalBookmarks - a.totalBookmarks;
    });
    return filtered;
  }

  switch (filters.sortOrder) {
    case 'POPULARITY_LIKES':
      return [...filtered].sort((a, b) => b.totalLikes - a.totalLikes);
    case 'BOOKMARK_RATE':
      return [...filtered].sort((a, b) => b.bookmarkRatePercent - a.bookmarkRatePercent);
    case 'NEWEST':
      return [...filtered].sort((a, b) => String(b.createDate).localeCompare(String(a.createDate)));
    case 'OLDEST':
      return [...filtered].sort((a, b) => String(a.createDate).localeCompare(String(b.createDate)));
    case 'POPULARITY_BOOKMARKS':
    default:
      return [...filtered].sort((a, b) => b.totalBookmarks - a.totalBookmarks);
  }
}
