/**
 * PxEsora Web 公開用設定ファイル
 * ここにデプロイ済み Cloudflare Worker の HTTPS URL を記入して push すると、
 * アクセスした全員が手動入力なしでそのまま利用できます。
 *
 * 例: export const DEFAULT_WORKER_URL = 'https://pxesora-api.your-name.workers.dev';
 * （末尾のスラッシュは不要。ローカルで node web/server.mjs を使う場合は空文字のまま）
 */
export const DEFAULT_WORKER_URL = 'https://pxesora-api.mayonezuch.workers.dev';
