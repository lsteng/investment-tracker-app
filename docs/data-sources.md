---
title: "R.T.投資追蹤 — 資料來源、儲存結構與外部連線"
type: data-sources
id: okf-rt-investment-data-sources
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - data-sources
  - room
  - datastore
  - keystore
  - csv-import
  - google-sheets
  - gemini-byok
updated: 2026-12-26
status: active
related:
  - overview.md
  - architecture.md
  - privacy.md
  - ../CODING_STYLE.md
---

# 資料來源、儲存結構與外部連線

本文件完整盤點 **R.T.投資追蹤** 的所有本機儲存媒體、匯入資料來源與外部網路端點。本 App 不設自有後端伺服器，亦不串接即時股市報價 API。

---

## 一、本機持久化儲存

### 1. Room SQLite 資料庫（`resonteng_investment_tracker.db`）
定義於 `data/local/AppDatabase.kt` 與 `Entities.kt`（目前資料庫結構 version = 1）：

| 資料表 | Entity 類別 | 主鍵 | 主要欄位與用途 |
| --- | --- | --- | --- |
| `etf_holdings` | `EtfHoldingEntity` | `symbol` | ETF 代號、名稱、分類（市值型／高股息／債券型／主題型／其他）、手動參考現價 `manualPrice`、價格更新時間、`isSample`、備註 |
| `transactions` | `TransactionEntity` | `id`（自增） | 代號、名稱、類型（`BUY` / `SELL` / `DIVIDEND`）、日期（`YYYY-MM-DD`）、股數、價格、手續費、備註、`isSample`、`createdAt`；提供 `duplicateKey()` 供匯入去重（`日期\|代號\|股數\|價格`） |
| `dca_allocations` | `DcaAllocationEntity` | `symbol` | 使用者設定的每月定期定額分配標的、名稱與百分比 |
| `dca_records` | `DcaRecordEntity` | `yearMonth` | 每月定期定額執行紀錄（目標金額、實投金額、執行日期、備註、`isSample`） |

### 2. Jetpack DataStore Preferences（`resonteng_prefs`）
定義於 `data/preferences/PreferencesRepository.kt`，對應 `UserSettings`：
- 月投入計畫設定：`has_user_dca_plan`、`monthly_target_amount`、`dca_day_of_month`
- 本地通知排程：`reminder_enabled`、`reminder_day`、`reminder_hour`、`reminder_minute`
- 範例資料旗標：`has_initialized_sample_data`、`sample_banner_visible`
- 匯入便利紀錄：`last_sheet_url`、`last_private_sheet_input`、`google_web_client_id`（選填公開 OAuth Web Client ID）

### 3. Android Keystore 加密儲存（`resonteng_secure_keystore_prefs`）
定義於 `data/security/SecureApiKeyStorage.kt`：
- 使用硬體支援的 Android Keystore 金鑰（alias: `resonteng_gemini_api_key_aes_v1`、`AES/GCM/NoPadding`、256-bit、128-bit GCM Tag）。
- 僅將加密後的 IV 與密文以 Base64 存入 `MODE_PRIVATE` SharedPreferences，且已於 `backup_rules.xml` 與 `data_extraction_rules.xml` 排除於雲端備份與裝置移轉之外。
- 解密異常（如金鑰失效）時自動清除損毀內容而非閃退。

---

## 二、內建範例資料機制

- 首次開啟時若 `has_initialized_sample_data == false`，`InvestmentRepository.ensureInitialSampleData()` 會寫入 5 檔台股 ETF（0050、006208、0056、00878、00919）與過去數月示範交易／股利，全部標記 `isSample = true`。
- **不寫入範例月投入計畫**：系統刻意不預設真實月投入目標金額與分配比例，並於啟動時執行 `cleanupLegacySampleDcaData()` 清除升級裝置遺留的舊版範例 DCA 紀錄，避免干擾真實達成率與 AI 摘要。
- 使用者可隨時於總覽或設定頁一鍵清除範例資料，或重新載入範例資料體驗。

---

## 三、匯入資料管線（`data/importer/CsvImportEngine.kt`）

所有三種匯入來源解析後皆轉為二維字串矩陣，共用同一套欄位對應、驗證、現價更新與去重管線：

### 支援的三種匯入來源
1. **私人 Google Sheet（唯讀 OAuth）**：
   - 授權由 `GoogleSheetsAuthManager` 負責：若有填入選填 Web Client ID，先透過 Jetpack Credential Manager（`GetSignInWithGoogleOption`）選擇帳號；接著以 Google Identity Services `AuthorizationClient` 申請最小唯讀範圍 `https://www.googleapis.com/auth/spreadsheets.readonly`（刻意不包含 `openid`、`email`、`profile`、`drive.readonly`、`drive.file`）。
   - 讀取由 `GoogleSheetsApiClient` 透過 HTTPS 呼叫 Google Sheets API v4（`https://sheets.googleapis.com/v4/spreadsheets/{id}` 取得工作表清單，與 `/values/'{sheet}'!A1:Z5000?valueRenderOption=FORMATTED_VALUE` 讀取儲存格矩陣）。
   - 嚴格驗證 Spreadsheet ID 格式（`^[a-zA-Z0-9_-]{15,120}$`）防止路徑注入；Access Token 僅留存執行期記憶體。
2. **已發布 Google Sheet CSV 連結**：
   - `CsvImportEngine.normalizeGoogleSheetUrl()` 自動相容 `output=csv`、`format=csv` 與標準試算表分享連結（自動轉為 `export?format=csv`，保留 `gid`）。
   - 若遠端回傳 HTML 頁面（未公開發布為 CSV），明確回報引導錯誤訊息。
3. **本機 CSV 檔案**：
   - 透過 Android 系統檔案選擇器（Storage Access Framework `OpenDocument`）讀取使用者挑選之單一檔案，不申請任何儲存空間權限。

### 欄位自動對應與規則
- 支援欄位：**日期、代號、名稱、股數、價格、手續費、類型、備註、現價（選填）**。
- **現價欄優先偵測**：優先以關鍵字（`現價`、`目前股價`、`current price`、`market price`）偵測 `currentPriceCol`，並將其排除於成本價（`價格`、`成本價`、`成交價`、`單價`、`price`）偵測之外，避免誤判。
- **現價同步更新**：匯入買進紀錄且該列現價為正數時，同步更新對應代號持股的 `manualPrice`，重複匯入同代號以最新現價為準，不重複建立持股。
- **去重策略**：以 `TransactionEntity.duplicateKey()` 比對既有紀錄與同批次紀錄，使用者可於預覽畫面選擇 `SKIP`（略過重複）或 `OVERWRITE`（覆寫既有）。
- **期初建倉處理**：備註含「期初持股匯入」或「期初」之買進紀錄會正常納入持股成本與市值，但不計入月投入達成率與歷月定期定額統計。

---

## 四、選用外部 AI 端點（BYOK Gemini REST API）

定義於 `domain/ai/AiSummaryRepository.kt`（`ByokGeminiAiSummaryRepository`）：
- **端點**：`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`
- **現行預設模型**：`gemini-3.5-flash-lite`（透過 `x-goog-api-key` HTTP 標頭驗證）
- **傳送內容**：僅在使用者已填入個人 Key 並主動點擊「產生 AI 評估摘要」時，傳送當次彙整的投組指標（市值、成本、損益、分類比重、HHI、各標的彙整數據，及僅在已設定真實計畫時附帶的月投入進度）。
- **回應規格**：要求模型回傳符合 `responseSchema` 的繁體中文 JSON（`headline`、`allocationObservations`、`riskReminders`、`disciplineReview`、`nextMonthChecklist`），並強制附加固定免責聲明（`MANDATORY_DISCLAIMER`）。
- **錯誤處理**：明確區分無金鑰、無效金鑰（400/401/403）、模型停用（404 含 `model` 提示更新 App）、額度上限（429）、服務忙碌（5xx）與離線錯誤。

---

## 五、遙測與診斷資料（Firebase）

- **Firebase Analytics & Crashlytics**：透過 `app/google-services.json` 連線至 Firebase 專案 `rtinvestmentapp`。
- 啟動時由 `MainActivity.initFirebaseTelemetry()` 讀取 `Settings.Secure.ANDROID_ID` 原始值呼叫 `setUserId(androidId)`。
- 僅收集 Firebase 預設基本使用與當機堆疊資訊，**無任何自訂事件**，亦不傳送財務明細或金鑰。
