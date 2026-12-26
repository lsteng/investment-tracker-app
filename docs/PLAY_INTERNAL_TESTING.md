---
title: "Google Play Console 內部測試發布指南 — R.T.投資追蹤"
type: release-guide
id: okf-rt-investment-play-internal-testing
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - release
  - google-play
  - internal-testing
  - oauth-sha1
  - data-safety
updated: 2026-12-26
status: active
related:
  - release.md
  - STORE_LISTING.md
  - privacy.md
  - ../CODING_STYLE.md
---

# Google Play Console 內部測試發布指南 — R.T.投資追蹤

本指南協助您將 **R.T.投資追蹤**（`applicationId`: `com.aistudio.resonteng.kmvxqp`）安全地上傳至 Google Play Console 進行 **內部測試（Internal Testing）**，並確保私人 Google Sheet OAuth 登入在 Play 商店下載的測試版本中可正常運作。總覽流程與同步注意事項請併同參閱 [`release.md`](release.md)。

> **安全鐵律**：本機上傳金鑰（`.jks`／`.keystore`）、金鑰密碼、API Key 與 OAuth Client Secret **絕不可提交至 Git Repository**（`app/google-services.json` 為 Firebase 公開客戶端識別設定，刻意不進版控，CI 由 Secret 注入）。

---

## 一、前置準備

1. **Google Play 開發人員帳號**：已註冊並完成身分驗證的 Google Play Console 帳號。
2. **公開隱私權政策網址（HTTPS）**：
   - 先將專案根目錄的 [`PRIVACY.md`](../PRIVACY.md) 發布為免登入即可公開瀏覽的 HTTPS 網頁（例如透過 GitHub Pages：`https://lsteng.github.io/investment-tracker-app/privacy` 或其他靜態網站）。
3. **建立本機上傳金鑰（Upload Key）**：
   - 若尚未建立正式上傳金鑰，請於專案目錄**以外**的安全資料夾產生（避免誤觸版控）：
     ```bash
     keytool -genkey -v \
       -keystore ~/keys/resonteng-upload-key.jks \
       -keyalg RSA -keysize 2048 -validity 10000 \
       -alias upload
     ```
   - 請使用與 `app/build.gradle.kts` 中 `release` 設定一致的 `keyAlias = "upload"`，並妥善備份金鑰檔案與密碼至密碼管理器。
   - 記錄此**上傳金鑰的 SHA-1 指紋**（後續步驟需填入 Google Cloud）：
     ```bash
     keytool -list -v -keystore ~/keys/resonteng-upload-key.jks -alias upload
     ```

---

## 二、在 Play Console 建立應用程式

1. 登入 [Google Play Console](https://play.google.com/console/)，點擊 **「建立應用程式」**。
2. 填寫基本資訊：
   - **應用程式名稱**：`R.T.投資追蹤`
   - **預設語言**：`中文（台灣）– zh-TW`
   - **應用程式或遊戲**：`應用程式`
   - **免費或付費**：`免費`
3. 勾選開發人員計畫政策與美國出口法規聲明後，點擊 **「建立應用程式」**。

---

## 三、啟用 Play 應用程式簽署（Play App Signing）與建置上傳 AAB

### 1. 建置簽署版 AAB（Android App Bundle）
於本機終端機以環境變數提供上傳金鑰路徑與密碼（**切勿寫入 `build.gradle.kts` 或 `.env` 並提交**）：

```bash
export KEYSTORE_PATH="$HOME/keys/resonteng-upload-key.jks"
export STORE_PASSWORD="<您的 Keystore 密碼>"
export KEY_PASSWORD="<您的 Key 密碼>"

./gradlew bundleRelease
```

建置完成後，確認輸出檔案位於：
`app/build/outputs/bundle/release/app-release.aab`

> **版本號提醒**：每次上傳新版本至 Play Console 前，都必須遞增 `app/build.gradle.kts` 中的 `versionCode`（例如 `1 → 2`）並依需求更新 `versionName`。

### 2. 設定 Play 應用程式簽署並上傳 AAB
1. 在 Play Console 左側選單前往 **「測試 → 內部測試」**。
2. 點擊 **「建立新版本」**。
3. 在「應用程式簽署」區塊，選擇使用 **Google 管理的金鑰（Play 應用程式簽署 / Play App Signing）**（Google Play 新上架 App 皆強制啟用；您本機的 `.jks` 即成為 Upload Key，Google Play 會以另一把專屬的 App Signing Key 重新簽署分發給使用者的 APK）。
4. 上傳 `app/build/outputs/bundle/release/app-release.aab`。
5. 填寫版本名稱（例如 `1.0 (1)`）與版本說明（繁體中文），點擊 **「儲存」** 與 **「下一步」**。

---

## 四、設定內部測試群組與測試人員

1. 在 Play Console 前往 **「測試 → 內部測試 → 測試人員」** 分頁。
2. 點擊 **「建立電子郵件清單」**（例如命名為 `R.T.投資追蹤 內部測試人員`），加入測試人員的 Google Play 帳號信箱（支援最多 100 名內部測試人員）。
3. 勾選該測試人員清單並點擊 **「儲存變更」**。
4. 切回 **「版本」** 分頁，確認發布至內部測試軌道。
5. 回到 **「測試人員」** 分頁，複製 **「如何加入測試」** 中的測試連結，提供給測試人員以瀏覽器開啟接受邀請，再從 Google Play 下載內部測試版。

> **小提醒**：內部測試版通常於發布後幾分鐘至數小時內即可供名單內測試人員下載，但首次提交仍須先完成下方「應用程式內容」必要問卷。

---

## 五、關鍵步驟：將正式 SHA-1 與 Play 簽署 SHA-1 加入 Google Cloud OAuth

從 Google Play 內部測試下載的 App 是由 **Google Play 應用程式簽署金鑰（App Signing Key）** 簽署的，與本機 Debug 或 Upload Key 不同。若漏填 SHA-1，點擊「使用 Google 帳戶登入」會出現 **`DEVELOPER_ERROR (代碼 10)`**。

請務必於 [Google Cloud Console](https://console.cloud.google.com/) 完成以下檢查：

1. **取得 Google Play 應用程式簽署金鑰 SHA-1**：
   - 於 Play Console 前往 **「測試和發布 → 設定 → 應用程式簽署（App integrity / App signing）」**。
   - 複製 **「應用程式簽署金鑰憑證（App signing key certificate）」** 區塊中的 **SHA-1 憑證指紋**。
   - 同時確認 **「上傳金鑰憑證（Upload key certificate）」** 的 **SHA-1 憑證指紋**。
2. **在 Google Cloud 建立對應的 Android OAuth 2.0 用戶端**：
   - 前往 **「Google Auth Platform → 用戶端 → 建立用戶端」**，類型選 **Android**，套件名稱皆填 **`com.aistudio.resonteng.kmvxqp`**。
   - 建議於同一個 Google Cloud 專案中，為以下所有實際簽署 App 的金鑰**各自建立一組 Android OAuth 用戶端**：
     1. **Play 應用程式簽署金鑰 SHA-1**（從 Google Play 內部測試／正式版下載必備；若 Play Console 同時顯示後量子密碼編譯金鑰，亦須為其 SHA-1 另建一組 Android OAuth 用戶端）
     2. **正式上傳金鑰（Upload Key）SHA-1**（本機直接安裝 release APK 測試時使用）
     3. **開發用 Debug 金鑰 SHA-1**（Android Studio 本機除錯時使用）
3. **同步確認 OAuth 同意畫面設定**：
   - 確認已啟用 **Google Sheets API**。
   - 確認已設定最小唯讀範圍 `https://www.googleapis.com/auth/spreadsheets.readonly`（App 刻意不請求 `openid`、`email`、`profile`、`drive.readonly` 或 `drive.file`）。
   - 當 OAuth 同意畫面尚處於 **「測試（Testing）」** 發布狀態時，務必將所有**內部測試人員的 Gmail** 加入 Google Cloud 的 **「測試使用者（Test users）」** 清單，否則他們登入會被 Google OAuth 擋下。
   - 準備公開上架（正式版）前，再將 Google Cloud OAuth 同意畫面提交 Google 驗證並切換為「正式環境（In production）」。

---

## 六、完成 Play Console「應用程式內容」必要申報

前往 Play Console 左側 **「政策和計畫 → 應用程式內容（App content）」**，依序完成以下項目：

### 1. 隱私權政策
- 填入已公開發布之 [`PRIVACY.md`](../PRIVACY.md) 的 HTTPS 網址。

### 2. 應用程式存取權（App Access）
- 選擇 **「無須特殊存取權即可使用所有功能」**（因核心功能含範例資料、持股、月投入、CSV 匯入與通知皆免登入即可操作；若審核需要測試私人 Google Sheet 或 BYOK AI，請於審核備註中說明，範本見 [`STORE_LISTING.md`](STORE_LISTING.md)）。

### 3. 廣告（Ads）
- 選擇 **「否，我的應用程式不含廣告」**。

### 4. 內容分級（Content Rating / IARC）
- 填寫 IARC 問卷：
  - 類別選擇 **「實用工具、生產力、通訊或其他」**（非遊戲、非社群）。
  - 暴力、性愛、不當言詞、受管制物質、模擬賭博、使用者公開分享內容等均選擇 **「否」**。
- 預期取得 **普遍級（Everyone / 3+）** 分級，提交套用。

### 5. 目標對象與內容（Target Audience and Content）
- 目標年齡層建議勾選 **「18 歲以上」**（個人投資紀錄與理財工具），並確認商店資訊不會對兒童產生不當吸引力，避免適用兒童家庭政策額外審查。

### 6. 資料安全表單（Data Safety）
依據本 App 實際行為填寫（詳見 [`privacy.md`](privacy.md) 與 [`../PRIVACY.md`](../PRIVACY.md)，請於送審前再次核對最新 Play 表單文字）：
- **無開發者自有後端與廣告 SDK**：本 App 不營運投資資料庫或開發者伺服器，不收集、不出售任何個人投資明細、持股金額、試算表內容或 BYOK API Key，且不含廣告 SDK。
- **Firebase Analytics 與 Firebase Crashlytics 診斷收集**：
  - 本 App 啟用 Firebase Analytics 與 Crashlytics 監測基本使用穩定度與當機堆疊，並以 `Settings.Secure.ANDROID_ID` 原始值呼叫 `setUserId`（不埋設自訂投資事件）。
  - 於資料安全表單中應如實申報：**裝置或其他 ID（`ANDROID_ID`）**、**當機紀錄與診斷資訊**、**基本應用程式啟動與工作階段活動**；用途為「分析／應用程式功能（穩定度與閃退排查）」，傳輸過程均經 HTTPS/TLS 加密，不用於廣告或行銷。
- **選用功能（私人 Google Sheet 與 BYOK Gemini API）**：
  - 皆由使用者主動觸發且由裝置透過 HTTPS 直連 Google 官方 API，不經由開發者伺服器；OAuth 短效憑證僅存記憶體並可隨時登出清除，BYOK 金鑰以 Android Keystore 加密保存於本機並排除備份。

### 7. 金融功能宣告（Financial Features）
- 在「金融功能」問卷中，勾選 **「我的應用程式不提供任何金融功能」**（本 App 為純個人手動記帳與 ETF 紀錄工具，不涉及真實資金移轉、銀行帳戶串接、券商下單、借貸、保險、虛擬貨幣交易或投資顧問服務）。

### 8. 政府應用程式與新聞應用程式
- 兩者皆選擇 **「否」**。

---

## 七、內部測試發布前檢查清單（Pre-Release Checklist）

- [ ] **版本控制安全與設定檢查**：確認 `git status` 不含 `.env`、`.jks`、`.keystore`、`*service-account*.json`、`client_secret*.json`、`local.properties` 或任何真實 API Key／密碼；同時確認 `app/google-services.json` **存在且未被 AI Studio 同步誤刪**。
- [ ] **公開隱私權政策上線**：已將 `PRIVACY.md` 發布為可公開存取的 HTTPS 網址，且內容聯絡信箱為 `reson.teng@gmail.com`。
- [ ] **AAB 簽署建置成功**：已透過環境變數以正式 Upload Key 成功建置 `app-release.aab`，且 `versionCode` / `versionName` 正確。
- [ ] **Google Cloud SHA-1 完整登錄**：已將 **Play 應用程式簽署金鑰 SHA-1**（含後量子金鑰，若有）與 **Upload Key SHA-1** 皆加入 Google Cloud Android OAuth 用戶端（套件名稱 `com.aistudio.resonteng.kmvxqp`）。
- [ ] **測試人員名單雙邊同步**：測試人員 Gmail 已同時加入 **Play Console 內部測試清單** 與 **Google Cloud OAuth 測試使用者**。
- [ ] **商店基本資料與素材備妥**：已依 [`STORE_LISTING.md`](STORE_LISTING.md) 於本機備齊圖示、主打圖、手機截圖（不提交至 repo）與繁中介紹文案。
- [ ] **實機安裝驗證（自內部測試下載）**：
  - [ ] 首次開啟顯示清楚標示「範例資料」的台股 ETF 總覽與紅漲綠跌視覺。
  - [ ] 新增／編輯／刪除持股、交易與股利後重開 App 資料不遺失。
  - [ ] 測試本機 CSV 檔案、已發布 CSV 連結與私人 Google Sheet 登入選表匯入皆可正常預覽與去重匯入。
  - [ ] 測試月投入計畫一鍵記為已投入與「發送測試通知」。
  - [ ] 未填 Gemini API Key 時 AI 摘要清楚停用且引導前往設定；填入個人 Key 後可正常產生含免責聲明之繁中摘要，清除後即恢復停用。
