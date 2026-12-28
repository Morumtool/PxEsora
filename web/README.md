# PxEsora Web

既存のAndroidアプリ（`app/`）とは独立して動作する、**PxEsoraのWeb移植版**です（PWA非対応）。
**フロントエンド: GitHub Pages（`web/public/`）** ＋ **バックエンド: Cloudflare Workers（`web/worker/`）** の構成で、一度設定すれば**アクセスした全員がそのままログインして使えます**。

---

## 公開・運用手順（管理者が1回だけ行う設定）

### 1. バックエンド（Cloudflare Workers）をデプロイ
```bash
cd web/worker
npx wrangler login
npx wrangler deploy
```

デプロイ後に表示された URL（例: `https://pxesora-api.your-name.workers.dev`）を控え、シークレットを3つ登録します（Android版アプリで使用している値と同じもの）。
```bash
npx wrangler secret put PIXIV_CLIENT_ID
npx wrangler secret put PIXIV_CLIENT_SECRET
npx wrangler secret put PIXIV_HASH_SALT
```

### 2. Worker に GitHub Pages のURLを許可登録
`web/worker/wrangler.toml` の `ALLOWED_ORIGINS` に、GitHub Pages のオリジン（リポジトリ名・末尾スラッシュなし）を設定して再デプロイします。  
※これは**サイト自体のURL**なので、ここを1回設定すれば**世界中の利用者**からアクセスできます。

```toml
[vars]
ALLOWED_ORIGINS = "https://your-username.github.io"
```
```bash
cd web/worker && npx wrangler deploy
```

### 3. `web/public/config.js` に Worker URL を指定
`web/public/config.js` を編集し、手順1のURLを書き込みます。

```js
export const DEFAULT_WORKER_URL = 'https://pxesora-api.your-name.workers.dev';
```

### 4. GitHub Pages を公開
1. リポジトリを GitHub に push します。
2. **Settings → Pages → Build and deployment → Source** を **`GitHub Actions`** に設定します。
3. `.github/workflows/pages.yml` が `web/public/` を自動公開します。以後は利用者がURLを開くだけで、Worker URLの手動入力なしにそのまま使えます。

---

## ローカルで直接起動する場合

```bash
cd web
cp .env.example .env   # PIXIV_CLIENT_ID / PIXIV_CLIENT_SECRET / PIXIV_HASH_SALT を記入
npm start              # http://127.0.0.1:3000 を開く（DEFAULT_WORKER_URLは空文字のまま）
```

## セキュリティ・仕様メモ

- **アイコン**: `web/public/favicon.png` は `app/src/main/res/drawable-nodpi/pxesora_icon_fg.png` と同一です。
- **非PWA**: マニフェストやService Workerを含めない通常のWebアプリ構成です。
- **認証と通信保護**: PKCEの `code_verifier` と各利用者の認証トークンはブラウザのメモリ内のみに保持し、`localStorage` や Worker 側には保存しません。Workerはpixiv公式ドメインのみに中継し、`ALLOWED_ORIGINS` の完全一致オリジンのみ許可します。
