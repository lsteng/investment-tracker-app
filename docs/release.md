---
title: "R.T.投資追蹤 — 建置、簽署與上架發布總覽"
type: release
id: okf-rt-investment-release
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - release
  - google-play
  - signing
  - oauth-sha1
  - google-services
updated: 2026-12-26
status: active
related:
  - overview.md
  - privacy.md
  - PLAY_INTERNAL_TESTING.md
  - STORE_LISTING.md
  - ../CODING_STYLE.md
---

# 建置、簽署與上架發布總覽

本文件整理 **R.T.投資追蹤** 的建置指令、簽署規範、版控同步注意事項與 Google Play 上架協作流程。詳細的 Play Console 逐步操作與商店文案請參閱整合於同目錄的 [`PLAY_INTERNAL_TESTING.md`](PLAY_INTERNAL_TESTING.md) 與 [`STORE_LISTING.md`](STORE_LISTING.md)。

---

## 一、版本號與專案識別管理

- **識別固定不變**：
  - `applicationId`: `com.aistudio.resonteng.kmvxqp`
  - `namespace`: `com.example`
- **版本號唯一真實來源**：`app/build.gradle.kts` 內的 `versionCode` 與 `versionName`。
  - 每次上傳新 AAB 至 Google Play Console 前，須遞增 `versionCode`（整數 +1）並同步推進 `versionName`。
  - 依 [`../CODING_STYLE.md`](../CODING_STYLE.md) 規範，`README.md` **不記載具體版本號與即時審查狀態**。

---

## 二、建置與簽署流程

GitHub Actions CI 使用 Java 21 執行 `./gradlew testDebugUnitTest assembleDebug`。

### Debug APK（本機測試）
```bash
./gradlew assembleDebug
```
輸出位置：`app/build/outputs/apk/debug/`（使用專案既有 `debugConfig` 簽署設定，不可任意修改 `signingConfigs`）。

### Release AAB（上傳 Google Play）
`app/build.gradle.kts` 的 `release` 簽署設定固定讀取環境變數與 `keyAlias = "upload"`，嚴禁將金鑰或密碼寫入程式碼或提交版控：

```bash
export KEYSTORE_PATH="/absolute/path/to/your-upload-key.jks"
export STORE_PASSWORD="<keystore-password>"
export KEY_PASSWORD="<key-password>"

./gradlew bundleRelease
```
輸出位置：`app/build/outputs/bundle/release/app-release.aab`。

---

## 三、版控與同步關鍵檢查

### 1. `app/google-services.json` 版控與 AI Studio 同步還原
- `app/google-services.json`（Firebase 專案 `rtinvestmentapp` 公開客戶端設定）**刻意不進版控，CI 由 Secret 注入**（`.gitignore` 不忽略），供 Gradle `google-services` 與 `firebase-crashlytics` 外掛編譯使用。
- **AI Studio 同步注意**：透過 AI Studio 同步至 GitHub 時，同步機制可能會將 `app/google-services.json` 刪除。每次同步推送後，務必確認 GitHub 與本機的 `app/google-services.json` 仍存在；若遺失請立即從前次提交或備份還原：
  ```bash
  git checkout HEAD~1 -- app/google-services.json
  ```

### 2. 商店視覺素材不進 Repository
- Google Play 所需二進位素材（512×512 App Icon、1024×500 主打圖、手機／平板截圖）**不不進版控，CI 由 Secret 注入**，應於本機整理並直接上傳至 Play Console。
- 上架繁中文字文案、圖檔尺寸規格與審核備註集中維護於 [`STORE_LISTING.md`](STORE_LISTING.md)。

### 3. 嚴禁提交的機密檔案
確認 `git status` 不包含 `.env`、`local.properties`、`*.jks`、`*.keystore`、`keystore.properties`、`*service-account*.json`、`client_secret*.json` 或任何真實 API Key／密碼。

---

## 四、Google Cloud OAuth 與 Play App Signing 對齊

從 Google Play 下載的版本係由 **Play 應用程式簽署金鑰（App Signing Key）** 重新簽署，與本機 Debug／Upload Key 不同。為避免「私人 Google Sheet 匯入」授權失敗或回傳 `DEVELOPER_ERROR (10)`，請於 Google Cloud Console（套件名稱 `com.aistudio.resonteng.kmvxqp`）確認：

1. 已啟用 **Google Sheets API**。
2. OAuth 同意畫面已設定最小唯讀權限 `https://www.googleapis.com/auth/spreadsheets.readonly`；若處於「測試（Testing）」狀態，須將測試人員 Gmail 加入 Test Users 清單。
3. 已為所有實際簽署 App 的金鑰 SHA-1 分別建立 **Android OAuth 2.0 用戶端**：
   - Google Play 應用程式簽署金鑰（App Signing Key）SHA-1（若 Play Console 同時提供後量子金鑰，亦須獨立建立對應 Android 用戶端）
   - 正式上傳金鑰（Upload Key）SHA-1
   - 開發用 Debug 金鑰 SHA-1

---

## 五、發版前快速核對

- [ ] `app/google-services.json` 存在且設定正確（特別在 AI Studio 同步後複查）。
- [ ] `app/build.gradle.kts` 的 `versionCode` 與 `versionName` 已更新，未誤改 `applicationId` / `namespace` / `signingConfigs`。
- [ ] `./gradlew bundleRelease` 建置成功且無任何機密檔案進入 Git。
- [ ] Play Console「資料安全（Data Safety）」與公開 [`PRIVACY.md`](../PRIVACY.md) 均已正確揭露 Firebase Analytics、Firebase Crashlytics（含 `ANDROID_ID` `setUserId`）、私人 Google Sheets 唯讀 OAuth 與 BYOK Gemini API。
- [ ] 完整 Play Console 操作步驟請續見 [`PLAY_INTERNAL_TESTING.md`](PLAY_INTERNAL_TESTING.md)，商店文案與審核備註請見 [`STORE_LISTING.md`](STORE_LISTING.md)。
