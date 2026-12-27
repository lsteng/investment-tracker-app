# R.T.投資追蹤 [![Android CI](https://github.com/lsteng/investment-tracker-app/actions/workflows/android.yml/badge.svg)](https://github.com/lsteng/investment-tracker-app/actions/workflows/android.yml)

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-green.svg)
![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-purple.svg)

專為台灣投資人打造的原生 Android 台股 ETF 與定期定額追蹤工具（Repository：`lsteng/investment-tracker-app`）。採用離線優先本機儲存架構，**無自有後端伺服器、無廣告 SDK**，所有投資紀錄皆保存於使用者裝置本機；並整合 **Firebase Analytics 與 Firebase Crashlytics** 以監測基本使用穩定度與當機診斷（不收集個人投資明細，亦不使用 Firebase Auth、Firestore 或 Firebase AI Logic）。

📱 **Google Play 下載**：[R.T.投資追蹤](https://play.google.com/store/apps/details?id=com.aistudio.resonteng.kmvxqp) · [作品入口](https://lsteng.github.io/) · [MIT License](LICENSE)

> **免責聲明**：本應用程式與所有內建範例資料、統計圖表及 AI 評估摘要內容，**僅供個人紀錄與教育參考，非投資建議**。本 App 不提供即時股市報價、不保證任何投資報酬，亦不直接指示買賣任何特定標的。

---

## 文件索引

本專案以 **OKF（Open Knowledge Format，Markdown + YAML frontmatter）** 維護知識文件，並將開發規範與隱私政策獨立拆分（本 README 不記載具體 App 版本號或商店／OAuth 審查即時狀態；版本號以 `app/build.gradle.kts` 為準）：

| 文件 | 說明 |
| --- | --- |
| [`CODING_STYLE.md`](CODING_STYLE.md) | Kotlin／Compose 慣例、命名與分層規範、遙測 `setUserId` 規則、`google-services.json` 同步還原與版控守則 |
| [`docs/overview.md`](docs/overview.md) | 產品總覽、五大分頁功能與知識包導覽 |
| [`docs/architecture.md`](docs/architecture.md) | MVVM 架構分層、狀態流、領域計算、本地通知與 Firebase 遙測初始化 |
| [`docs/data-sources.md`](docs/data-sources.md) | Room／DataStore／Keystore 結構、CSV 與 Sheets 匯入管線、BYOK Gemini API 規格 |
| [`docs/release.md`](docs/release.md) | 建置簽署流程、`google-services.json` 版控還原、OAuth SHA-1 對齊與發版核對 |
| [`docs/privacy.md`](docs/privacy.md) | 隱私邊界、最小權限矩陣與 Google Play Data Safety 技術對照 |
| [`docs/PLAY_INTERNAL_TESTING.md`](docs/PLAY_INTERNAL_TESTING.md) | Google Play Console 內部測試發布實作指南 |
| [`docs/STORE_LISTING.md`](docs/STORE_LISTING.md) | Google Play 商店文案、本機素材規格與審核備註草稿 |
| [`PRIVACY.md`](PRIVACY.md) | 公開隱私權政策（供使用者與 Google Play 商店連結） |

---

## 核心功能

1. **總覽儀表板**
   - 一目了然呈現總市值、總投入成本、未實現損益與報酬率（採用台灣市場慣例：**紅漲綠跌**）。
   - 本月已投入金額與月投入目標達成進度條、資產配置視覺化圖表與持股清單。
   - 內建清楚標示為「範例資料」的台灣熱門 ETF（如 0050、006208、0056、00878、00919），可手動更新參考市價，亦可隨時編輯或一鍵清空範例資料改為個人紀錄。
2. **持股、交易與股利管理**
   - 支援新增、編輯、刪除 ETF 持股、買入／賣出交易與股利紀錄（含代號、名稱、日期、股數、成交價、手續費、備註）。
   - 自動計算平均成本、持有股數、總成本、估算市值、未實現損益與累計股利。
   - 資料以 Room SQLite 與 Preferences DataStore 持久化保存於本機，完全支援離線操作。
3. **CSV 與私人 Google Sheets 匯入**
   - **已發布 Google Sheet CSV 連結**：貼上「發布到網路」產生的 CSV 網址即可解析匯入。
   - **本機 CSV 檔案匯入**：透過 Android 系統檔案選擇器（Storage Access Framework）匯入，無須申請敏感儲存空間權限。
   - **私人 Google Sheet 唯讀匯入（獨立 OAuth）**：透過 Android Credential Manager 與 Google Identity Services 登入 Google 帳戶（不透過 Firebase Auth），僅請求最小唯讀權限 `spreadsheets.readonly`，貼上私人試算表網址或 ID 並選擇工作表即可直接讀取。若 OAuth 同意畫面設為測試模式，僅測試人員名單內帳號可登入；任何使用者皆可隨時改用已發布 CSV 連結或本機 CSV 檔案匯入。
   - **匯入前驗證管線**：所有來源均共用欄位對應、格式驗證、錯誤列提示、重複資料略過／覆寫選項，並內建可複製的範本欄位與範例 CSV。
4. **月投入（定期定額）計畫與本地通知**
   - 設定每月投入目標金額、扣款日與各 ETF 分配比例（自動驗證合計 100%），追蹤本月進度與歷月累計投入走勢。
   - 支援「一鍵記為已投入」，自動依比例產生當月對應交易紀錄。
   - 內建 Android 本地通知（`AlarmManager` + 開機重新排程），可自訂每月提醒日與時間並發送測試通知，關閉 App 後仍可按時提醒。
5. **BYOK Gemini AI 評估摘要（選用）**
   - 採用 **BYOK（Bring Your Own Key）** 設計：使用者可選擇在「AI／設定 → 設定」頁填入自己的 Google AI Studio Gemini API Key。
   - 金鑰以 Android Keystore（AES-256-GCM）加密保存於本機；未填寫時僅停用 AI 摘要產生功能，完全不影響其他功能。
   - 已填寫金鑰時，依目前持股配置、集中度、月投入達成率與損益產生繁體中文配置觀察、風險提醒、紀律檢視與下月行動清單，所有結果皆強制附加「僅供個人紀錄與教育參考，非投資建議」免責聲明。

---

## 技術棧

- **語言與 UI**：Kotlin、Jetpack Compose、Material Design 3（支援 Compact / Medium / Expanded 自適應導覽列與側邊欄）
- **架構與狀態管理**：MVVM、`ViewModel`、`StateFlow`、Kotlin Coroutines & Flow
- **本機持久化**：Room Database（搭配 KSP）、Jetpack DataStore Preferences
- **安全儲存**：Android Keystore（AES-256-GCM）保護使用者自填的 Gemini API Key，並於 `backup_rules.xml` / `data_extraction_rules.xml` 排除備份
- **網路與第三方整合**：OkHttp、Google Sheets API v4、Gemini REST API（使用者 BYOK 直連）
- **Google 登入與 OAuth**：Jetpack Credential Manager（`androidx.credentials` + `googleid`）、Google Play Services Identity `AuthorizationClient`（獨立於 Firebase Auth）
- **分析與當機監控**：Firebase Analytics、Firebase Crashlytics（透過 Firebase BOM 與 `app/google-services.json` 啟用，僅設定 `ANDROID_ID` 作為 `userId`，不埋設自訂事件）
- **本地提醒**：Android `AlarmManager`、`NotificationCompat`、`BOOT_COMPLETED` BroadcastReceiver

---

## 環境需求與建置步驟

### 環境需求
- **Android Studio**：支援專案 `gradle/libs.versions.toml` 所定義 AGP 與 Kotlin 之版本
- **JDK**：JDK 17 或以上（專案編譯目標相容 Java 11）
- **Android SDK**：依 `app/build.gradle.kts` 所定義之 `compileSdk`、`targetSdk` 與 `minSdk` 設定

### 本機建置 Debug 版本

GitHub Actions CI 使用 Java 21 執行 `./gradlew testDebugUnitTest assembleDebug`。
```bash
git clone https://github.com/lsteng/investment-tracker-app.git
cd investment-tracker-app

# 建置 Debug APK
./gradlew assembleDebug
```
建置完成後，APK 位於 `app/build/outputs/apk/debug/`。

> **提示**：請勿在 repository 中提交 `.env`、`local.properties` 或任何 `.jks` / `.keystore` 檔案。本機不需要填寫任何 API Key 即可編譯並執行整個 App。

### 建置正式簽署 Release AAB（供 Google Play 上架）
`app/build.gradle.kts` 的 `release` 簽署設定會從環境變數讀取正式上傳金鑰，不會把密碼寫進程式碼：

```bash
export KEYSTORE_PATH="/absolute/path/to/your-upload-key.jks"
export STORE_PASSWORD="your-keystore-password"
export KEY_PASSWORD="your-key-password"

./gradlew bundleRelease
```
建置完成後，AAB 位於 `app/build/outputs/bundle/release/app-release.aab`。

> 完整建置簽署、`app/google-services.json` 同步還原與 Google Play 發布流程，請參閱 [`docs/release.md`](docs/release.md) 與 [`docs/PLAY_INTERNAL_TESTING.md`](docs/PLAY_INTERNAL_TESTING.md)。

---

## Google Cloud OAuth 設定（私人 Google Sheet 讀取用）

若您從原始碼自行編譯，或準備發布至 Google Play，欲啟用「私人 Google Sheet 匯入」功能，請於您自己的 Google Cloud 專案完成以下設定（Google Sheets OAuth 獨立運作，無須啟用 Firebase Auth）：

1. **建立專案並啟用 API**
   - 開啟 [Google Cloud Console](https://console.cloud.google.com/)，建立或選取專案。
   - 前往 **「API 和服務 → 程式庫」**，搜尋並啟用 **Google Sheets API**。
2. **設定 OAuth 同意畫面（Google Auth Platform）**
   - 選擇 **外部（External）**，填寫應用程式名稱（如 `R.T.投資追蹤`）與開發者聯絡信箱。
   - 在 **資料存取權（Scopes）** 加入最小唯讀範圍：
     - `https://www.googleapis.com/auth/spreadsheets.readonly`
   - 若同意畫面設定為測試模式，請於 **測試使用者（Test users）** 加入允許測試登入的 Gmail 帳號。
3. **建立 Android OAuth 2.0 用戶端 ID（必要）**
   - 前往 **「Google Auth Platform → 用戶端 → 建立用戶端」**，應用程式類型選擇 **Android**。
   - **套件名稱（Package name）**：`com.aistudio.resonteng.kmvxqp`
   - **SHA-1 憑證指紋**：填入您本機 Debug 金鑰、正式上傳金鑰（Upload Key）與 Google Play 應用程式簽署金鑰（App Signing Key）各自的 SHA-1（同一專案可建立多組 Android OAuth 用戶端對應不同金鑰）。若 Play Console 同時顯示後量子密碼編譯金鑰，也必須為它的 SHA-1 另外建立一個 Android OAuth 用戶端；每一把實際簽署 App 的金鑰（包含 Debug 金鑰與 Play 應用程式簽署傳統金鑰）都要有對應用戶端，缺一把就可能在選完 Google 帳號後授權被取消。
   - 查詢本機金鑰 SHA-1 的指令範例：
     ```bash
     keytool -list -v -keystore /path/to/your.keystore -alias your_alias
     ```
4. **（選填）建立 Web 應用程式 OAuth 用戶端 ID**
   - 若希望登入前透過 Android Credential Manager 顯示系統帳戶選擇卡片，可在同專案新增一個 **網頁應用程式（Web application）** 類型用戶端（不需設定重新導向 URI），並將公開的 Client ID（`xxx.apps.googleusercontent.com`）貼入 App 內「匯入 → Google Cloud OAuth 設定步驟」的選填欄位即可。
   - 不填寫 Web Client ID 時，App 仍會自動使用上述 Android OAuth 用戶端完成授權。

---

## 隱私與安全設計

- **零機密進版控**：本 repository 與 APK/AAB 均不內含開發者 Gemini API Key、OAuth Client Secret、存取權杖、Service Account 或簽署密碼（詳見 [`.gitignore`](.gitignore) 與 [`.env.example`](.env.example)）；`app/google-services.json` 僅包含 Firebase Android 公開客戶端識別設定。
- **最小權限原則**：
  - 私人 Google Sheet 僅請求 `spreadsheets.readonly`，刻意不要求 `drive.readonly` 或 `drive.file`，無法列出或修改雲端硬碟內容。
  - 短效 OAuth Access Token 僅暫存於執行時期記憶體，不落盤、不輸出至日誌，登出或切換帳戶時立即清除快取與憑證狀態。
  - 匯入本機 CSV 使用 Android SAF 檔案選擇器，不要求 `READ_EXTERNAL_STORAGE` 等廣泛儲存權限。
- **本機優先儲存**：持股、交易、股利與定期定額資料全數儲存於使用者裝置本機。
- **BYOK 本機加密**：使用者自填的 Gemini API Key 以 Android Keystore（AES-256-GCM）加密保存且排除雲端備份，僅在使用者主動點擊產生摘要時由裝置直連 Google Gemini API。
- **分析與當機診斷揭露**：本 App 使用 Firebase Analytics 與 Firebase Crashlytics 收集預設基本使用統計、當機堆疊與裝置識別碼（`ANDROID_ID` 設為 `userId`），僅用於改善穩定度與排查閃退，不傳送任何個人投資明細、持股金額或金鑰。
- 詳細條款請參閱 [`PRIVACY.md`](PRIVACY.md)。

---

## 專案結構

```text
.
├── .env.example                        # 環境變數與 BYOK 說明（僅含註解佔位符）
├── .gitignore                          # 排除機密、金鑰與建置產物（保留 app/google-services.json）
├── CODING_STYLE.md                     # 程式碼風格、遙測與版控維護規範
├── LICENSE                             # MIT 開源授權條款
├── PRIVACY.md                          # 公開隱私權政策
├── README.md                           # 專案說明與文件索引
├── docs/                               # OKF 知識包（Markdown + YAML frontmatter）
│   ├── overview.md                     # 產品總覽與知識包導覽
│   ├── architecture.md                 # 系統架構與技術分層
│   ├── data-sources.md                 # 資料來源、儲存結構與外部連線
│   ├── release.md                      # 建置簽署、同步還原與發布總覽
│   ├── privacy.md                      # 隱私邊界、權限矩陣與 Data Safety 對照
│   ├── PLAY_INTERNAL_TESTING.md        # Google Play Console 內部測試發布指南
│   └── STORE_LISTING.md                # Google Play 商店文案與本機素材規格
├── gradle/
│   └── libs.versions.toml              # 依賴版本目錄
└── app/
    ├── google-services.json            # Firebase Android 公開客戶端設定（不進版控，CI 由 Secret 注入）
    └── src/main/
        ├── AndroidManifest.xml         # 應用程式與最小權限宣告
        └── java/com/example/
            ├── MainActivity.kt             # 主畫面與自適應底部導覽／側邊欄
            ├── data/
            │   ├── InvestmentRepository.kt # 持股、交易、股利與月投入資料協調層
            │   ├── importer/
            │   │   └── CsvImportEngine.kt  # CSV / Sheets 矩陣解析、驗證與去重引擎
            │   ├── local/
            │   │   ├── AppDatabase.kt      # Room 資料庫定義
            │   │   ├── Daos.kt             # Room DAO 介面
            │   │   └── Entities.kt         # Room 資料表實體
            │   ├── preferences/
            │   │   └── PreferencesRepository.kt # DataStore 偏好設定
            │   ├── security/
            │   │   └── SecureApiKeyStorage.kt   # Android Keystore AES-256-GCM 加密儲存
            │   └── sheets/
            │       ├── GoogleSheetsApiClient.kt # Google Sheets API v4 唯讀用戶端
            │       └── GoogleSheetsAuthManager.kt # Credential Manager + OAuth 授權管理
            ├── domain/
            │   ├── ai/
            │   │   └── AiSummaryRepository.kt   # BYOK Gemini API 摘要產生與免責規範
            │   └── model/
            │       └── PortfolioModels.kt       # 投組計算、定期定額與統計領域模型
            ├── notification/
            │   ├── DcaNotificationScheduler.kt  # AlarmManager 每月提醒排程器
            │   └── DcaReminderReceiver.kt       # 提醒廣播與開機重新排程接收器
            └── ui/
                ├── InvestmentViewModel.kt       # UI 狀態管理與業務操作協調
                ├── components/
                │   ├── AdaptiveTextComponents.kt # 共用自適應文字、單行等高按鈕與標籤元件
                │   └── FinancialComponents.kt    # 共用金融數據卡片與圖表元件
                ├── screens/
                │   ├── DashboardScreen.kt       # 總覽儀表板
                │   ├── HoldingsScreen.kt        # 持股、交易與股利管理
                │   ├── DcaPlanScreen.kt         # 月投入（定期定額）計畫與紀錄
                │   ├── ImportScreen.kt          # CSV / Sheet 匯入與預覽驗證
                │   ├── PrivateGoogleSheetSection.kt # 私人 Google Sheet 登入與選表卡片
                │   └── AiSettingsScreen.kt      # AI 評估摘要、BYOK Key 與通知設定
                └── theme/                       # Material 3 色彩、字體與主題定義
```

---

## 貢獻方式

歡迎透過 GitHub Issue 回報問題、提出功能建議或提交 Pull Request：

1. Fork 本專案 [`lsteng/investment-tracker-app`](https://github.com/lsteng/investment-tracker-app)。
2. 從預設分支建立功能或修復分支（例如 `git checkout -b feat/your-feature`）。
3. 確認修改符合本專案安全原則：**切勿在 Commit 中包含任何 API Key、OAuth 憑證、`.env`、`.jks`／`.keystore` 或個人財務檔案**。
4. 確認 `./gradlew assembleDebug` 可正常編譯後提交 Pull Request，並簡述修改動機與測試方式。

---

## 授權條款

本專案採用 **MIT License** 開源授權，詳見 [`LICENSE`](LICENSE)。

## 聯絡方式

如有問題、建議或隱私權相關詢問，歡迎來信：`reson.teng@gmail.com`。

## google-services.json（本機與 CI）

`app/google-services.json` 不進版控（已列入 `.gitignore`）。Clone 後本機建置需自備該檔，放在 `app/google-services.json`；GitHub Actions CI 則由 repository secret `GOOGLE_SERVICES_JSON_B64`（該檔內容的 Base64）在建置前解碼注入。請勿提交該檔。
