// ==UserScript==
// @name         PxEsora OAuth 自動復帰ヘルパー
// @namespace    https://morumtool.github.io/
// @version      1.0.0
// @description  pixivログイン後の白いコールバック画面で止まらず、PxEsora Webへ自動で戻るためのヘルパー（パスワード等は一切扱いません）
// @match        https://app-api.pixiv.net/web/v1/users/auth/pixiv/callback*
// @match        https://morumtool.github.io/*
// @match        http://localhost/*
// @match        http://127.0.0.1/*
// @grant        GM_setValue
// @grant        GM_getValue
// @grant        GM_deleteValue
// @grant        GM.setValue
// @grant        GM.getValue
// @grant        GM.deleteValue
// @run-at       document-start
// @noframes
// ==/UserScript==

(function () {
  'use strict';

  const PENDING_KEY = 'pxesora_oauth_pending';
  const PENDING_TTL_MS = 10 * 60 * 1000;
  const CALLBACK_HOST = 'app-api.pixiv.net';
  const CALLBACK_PATH = '/web/v1/users/auth/pixiv/callback';

  function getSafeReturnUrl(rawUrl) {
    try {
      const u = new URL(String(rawUrl || ''));
      if (u.username || u.password) return '';
      const isAllowedHttps =
        u.protocol === 'https:' && u.hostname === 'morumtool.github.io';
      const isAllowedLocal =
        u.protocol === 'http:' &&
        (u.hostname === 'localhost' || u.hostname === '127.0.0.1');
      if (!isAllowedHttps && !isAllowedLocal) return '';
      return u.origin + u.pathname;
    } catch {
      return '';
    }
  }

  async function storageGet(key, fallback) {
    if (typeof GM_getValue === 'function') {
      return GM_getValue(key, fallback);
    }
    if (typeof GM !== 'undefined' && typeof GM.getValue === 'function') {
      return await GM.getValue(key, fallback);
    }
    return fallback;
  }

  async function storageSet(key, value) {
    if (typeof GM_setValue === 'function') {
      GM_setValue(key, value);
      return;
    }
    if (typeof GM !== 'undefined' && typeof GM.setValue === 'function') {
      await GM.setValue(key, value);
    }
  }

  async function storageDelete(key) {
    if (typeof GM_deleteValue === 'function') {
      GM_deleteValue(key);
      return;
    }
    if (typeof GM !== 'undefined' && typeof GM.deleteValue === 'function') {
      await GM.deleteValue(key);
    }
  }

  async function handlePixivCallback() {
    const params = new URLSearchParams(window.location.search);
    const code = params.get('code');
    if (!code) return;

    const pending = await storageGet(PENDING_KEY, null);
    if (!pending || typeof pending !== 'object') return;
    if (Date.now() - Number(pending.ts || 0) > PENDING_TTL_MS) {
      await storageDelete(PENDING_KEY);
      return;
    }

    const safeReturn = getSafeReturnUrl(pending.returnUrl);
    if (!safeReturn) {
      await storageDelete(PENDING_KEY);
      return;
    }

    // Single-use: clear immediately before redirecting back
    await storageDelete(PENDING_KEY);

    const target = new URL(safeReturn);
    target.searchParams.set('code', code);
    window.location.replace(target.toString());
  }

  function initPxEsoraBridge() {
    if (!document.querySelector('meta[name="pxesora-app"][content="web"]')) return;
    const safeReturn = getSafeReturnUrl(window.location.origin + window.location.pathname);
    if (!safeReturn) return;

    document.documentElement.dataset.pxesoraOauthHelper = '1';
    window.dispatchEvent(new CustomEvent('pxesora-oauth-helper-ready'));

    window.addEventListener('pxesora-oauth-start', async () => {
      await storageSet(PENDING_KEY, { returnUrl: safeReturn, ts: Date.now() });
      window.dispatchEvent(new CustomEvent('pxesora-oauth-armed'));
    });
  }

  if (
    window.location.hostname === CALLBACK_HOST &&
    window.location.pathname.startsWith(CALLBACK_PATH)
  ) {
    handlePixivCallback();
    return;
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initPxEsoraBridge, { once: true });
  } else {
    initPxEsoraBridge();
  }
})();
