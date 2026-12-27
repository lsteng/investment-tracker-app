# Coding Style & Engineering Conventions — R.T.投資追蹤

本文件定義 **R.T.投資追蹤**（`applicationId`: `com.aistudio.resonteng.kmvxqp`、`namespace`: `com.example`）的程式碼風格、架構分層、資料與隱私邊界、遙測慣例及版控維護規則。所有新增功能與修補皆應遵循本規範，以維持專案一致性與可維護性。

---

## 1. Kotlin 與 Jetpack Compose 慣例

### 1.1 語言與非同步處理
- 全專案統一使用 **Kotlin** 與 **Gradle Kotlin DSL（`.gradle.kts`）**，依賴版本集中於 `gradle/libs.versions.toml`（於 `build.gradle.kts` 以點號引用，例如 `libs.androidx.room.ktx`）。
- 非同步與資料流一律使用 **Kotlin Coroutines + Flow / StateFlow**；I/O 操作（網路、Room、檔案讀取）置於 `Dispatchers.IO`，UI 層使用 `collectAsStateWithLifecycle()` 訂閱狀態。
- 不使用 `Any` 與不安全轉型；複合 UI 狀態（如 `AiSummaryUiState`、`GoogleAuthStepResult`）以 `sealed interface` / `sealed class` 表達。
- 避免超過 500 行的單一龐大檔案；複雜畫面或元件應拆分為獨立檔案或可重用 Composable。

### 1.2 Jetpack Compose 與 Material 3
- 全面採用 **Jetpack Compose + Material Design 3**，不使用 XML Layout。
- **主題集中管理**：所有色彩與字體集中於 `ui/theme/`（`Color.kt`、`Theme.kt`、`Type.kt`），採用深午夜藍黑搭配香檳金的 `ResonTengTheme`；**禁止在 Composable 中硬編碼色碼**。
- **台灣股市視覺慣例**：嚴格維持**紅漲綠跌**（`TaiwanGainRed` 表示正損益／上漲、`TaiwanLossGreen` 表示負損益／下跌）。
- **Edge-to-Edge 與安全邊距**：於 `MainActivity` 啟用 `enableEdgeToEdge()`，並透過 `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)` 正確處理狀態列與導覽列邊距。
- **自適應版面**：使用 `BoxWithConstraints` 依可用寬度切換導覽形式（`maxWidth >= 600.dp` 採用 `NavigationRail`，否則使用 `NavigationBar`），不硬編碼螢幕像素尺寸。
- **自適應文字與不換行等高按鈕**：
  - 所有標題、關鍵金額／百分比、按鈕、Chip、SegmentedButton、Badge、表格欄位與導覽標籤統一使用 `ui/components/AdaptiveTextComponents.kt` 提供的共用元件（`AutoSizeText`、`AdaptiveButton`、`AdaptiveOutlinedButton`、`AdaptiveTextButton`、`AdaptiveFilterChip`、`SegmentedButtonLabel`、`SingleLineBadge`）。
  - `AutoSizeText` 會在可讀上下限內自動縮小字級並等比例調整 `lineHeight`，真的放不下時才以單行省略號（`TextOverflow.Ellipsis`）收尾；禁止以會裁切文字的固定 `.height(...)` 包覆文字容器，改用 `heightIn(min = ...)` 與足夠的垂直 padding。
  - 同列或同組並列按鈕與指標卡必須包在 `EqualHeightButtonRow`（`IntrinsicSize.Max` + 子元件 `.weight(1f).fillMaxHeight()`），按鈕文字預設單行不換行且圖示與文字垂直置中，避免因文字折行造成同列高度不一。
  - 提示橫幅或卡片內若含動作按鈕，應採「上列標題＋右側單行動作按鈕、下列全寬說明文字」的分層排版，避免長段落與按鈕同列互擠導致換行或孤字錯位。
- **無障礙與可測性**：
  - 所有互動元件保留至少 `48.dp × 48.dp` 觸控目標。
  - 所有非裝飾性 `Icon` / `Image` / `IconButton` 皆提供有意義的 `contentDescription`。
  - 主要互動元件與導覽項目皆加上 `Modifier.testTag("snake_case_name")`。

---

## 2. 命名與識別慣例

| 類型 | 慣例 | 本專案範例 |
| --- | --- | --- |
| App 顯示名稱 | 統一使用 `R.T.投資追蹤`（`strings.xml` 與 `metadata.json` 保持同步） | `<string name="app_name">R.T.投資追蹤</string>` |
| `namespace` | 維持 `com.example`，不任意更動原始碼目錄 | `namespace = "com.example"` |
| `applicationId` | 固定為 `com.aistudio.resonteng.kmvxqp`，嚴禁變更 | `applicationId = "com.aistudio.resonteng.kmvxqp"` |
| 類別與檔案 | `PascalCase`，依角色加後綴 | `DashboardScreen.kt`、`InvestmentRepository.kt`、`PortfolioModels.kt` |
| UI 狀態與 Entity | `*UiState`、`*Entity`、`*Dao`、`*Summary` | `AppUiState`、`TransactionEntity`、`HoldingDao` |
| 函式與屬性 | `camelCase`，布林值用 `is*` / `has*` | `isInitialPositionImport()`、`hasDcaPlan` |
| 常數 | `UPPER_SNAKE_CASE` | `ROUTE_DASHBOARD`、`DEFAULT_GEMINI_MODEL`、`SCOPE_SHEETS_READONLY` |
| Room 資料表 | `snake_case` 複數名詞 | `etf_holdings`、`transactions`、`dca_allocations`、`dca_records` |
| Compose `testTag` | `snake_case` | `nav_dashboard`、`nav_holdings`、`nav_ai_settings` |
| 資源檔 | `ic_*`（圖示）、描述性 string ID | `ic_launcher_foreground` |

---

## 3. 架構分層

本專案採用 **MVVM 單向資料流**，並以手動建構注入（不引入 Hilt/Dagger 等註解處理 DI 框架）保持建置輕量。原始碼位於 `app/src/main/java/com/example/`，分為四層：

```text
com.example/
├── MainActivity.kt            # 應用程式進入點、Edge-to-Edge、Firebase 遙測初始化、自適應導覽與 NavHost
├── data/                      # 資料存取、持久化、安全儲存、匯入引擎與外部 API 用戶端
│   ├── InvestmentRepository.kt
│   ├── local/                 # Room Database、DAO、Entity（resonteng_investment_tracker.db）
│   ├── preferences/           # DataStore Preferences（resonteng_prefs）
│   ├── security/              # Android Keystore AES-256-GCM（SecureApiKeyStorage）
│   ├── importer/              # CsvImportEngine（CSV / 矩陣解析、自動欄位對應、驗證與去重）
│   └── sheets/                # GoogleSheetsAuthManager（OAuth）、GoogleSheetsApiClient（Sheets API v4）
├── domain/                    # 純業務計算與領域服務（不依賴 Compose）
│   ├── model/                 # PortfolioModels.kt（PortfolioCalculator、期初持股/月投入共用判斷、TaiwanEtfCatalog）
│   └── ai/                    # AiSummaryRepository 介面與 ByokGeminiAiSummaryRepository
├── notification/              # 本地排程通知（DcaNotificationScheduler、DcaReminderReceiver、BootCompletedReceiver）
└── ui/                        # 狀態協調與 Jetpack Compose 畫面
    ├── InvestmentViewModel.kt # 合併 Repository Flow 產出單一 AppUiState，協調匯入／OAuth／AI／通知
    ├── screens/               # 五大分頁畫面與私人 Sheet 元件
    ├── components/            # 共用自適應文字／按鈕元件（AdaptiveTextComponents.kt）與金融圖表元件（FinancialComponents.kt）
    └── theme/                 # Material 3 色彩、字體與主題
```

### 分層守則
- **共用業務規則集中於 `domain/model/`**：例如判斷期初建倉匯入（`TransactionEntity.isInitialPositionImport()`）與是否計入月投入（`TransactionEntity.isCountedInMonthlyDca()`）必須統一由共用函式計算，不可在各畫面各自撰寫條件。
- **UI 不直接存取 Room / OkHttp / Keystore**：所有資料讀寫與副作用皆透過 `InvestmentViewModel` 觸發，畫面只接收不可變 State 與事件 Callback。
- **單向錯誤回饋**：非致命訊息透過 `snackbarMessage` Flow 顯示並即時消費（`consumeSnackbar()`）；功能區塊錯誤（匯入、OAuth、AI）以該區塊專屬狀態欄位呈現清楚的繁體中文指引。

---

## 4. 資料來源與安全邊界

1. **本機投資資料庫（Room SQLite）**
   - 資料庫名稱 `resonteng_investment_tracker.db`，涵蓋 `etf_holdings`、`transactions`、`dca_allocations`、`dca_records`。
   - 範例資料以 `isSample = true` 明確區隔，不可將範例定期定額計畫冒充為使用者真實計畫。
2. **本機偏好設定（DataStore Preferences）**
   - 檔案名稱 `resonteng_prefs`，保存月投入目標設定、扣款日、本地提醒排程、範例提示狀態、上次匯入網址與選填 Web Client ID。
   - **不可**將 API Key 或 OAuth Access Token 寫入 DataStore 或明文 SharedPreferences。
3. **BYOK Gemini API Key（Android Keystore）**
   - 透過 `SecureApiKeyStorage` 以硬體支援的 **AES-256-GCM** 加密保存於 `resonteng_secure_keystore_prefs`。
   - 必須於 `app/src/main/res/xml/backup_rules.xml` 與 `data_extraction_rules.xml` 排除雲端備份與裝置移轉。
   - `ByokGeminiAiSummaryRepository` 直接以 `x-goog-api-key` 標頭透過 HTTPS 呼叫 Google Gemini REST API（預設模型 `gemini-3.5-flash-lite`）；禁止內建開發者金鑰、禁止輸出金鑰至 log、禁止以硬編碼文字假冒 AI 回應，且所有輸出必附「非投資建議」免責聲明。
4. **CSV 與 Google Sheets 匯入**
   - 三種來源（本機 SAF CSV、已發布 CSV 連結、私人 Google Sheets API v4）統一進入 `CsvImportEngine` 執行欄位對應（優先辨識「現價」欄避免與成本「價格」衝突）、格式檢核與去重。
   - 私人 Google Sheets 採用獨立 OAuth（Jetpack Credential Manager + Google Identity Services `AuthorizationClient`，**不使用 Firebase Auth**），僅申請最小唯讀範圍 `https://www.googleapis.com/auth/spreadsheets.readonly`。
   - OAuth Access Token 僅暫存於執行時期記憶體，禁止寫入磁碟或 log，登出或切換帳號時清除。

---

## 5. Firebase Analytics 與 Crashlytics 規範

本專案僅啟用 **Firebase Analytics** 與 **Firebase Crashlytics** 作為穩定度與閃退診斷用途（透過 Firebase BOM 管理），**不啟用** Firebase Auth、Firestore、Firebase AI Logic 或 App Check。

- **初始化位置**：`MainActivity.onCreate()` 呼叫 `initFirebaseTelemetry()`，並以 `runCatching { ... }` 包覆以避免任何初始化例外影響主流程。
- **`setUserId` 慣例**：
  - 使用 `@SuppressLint("HardwareIds")` 讀取 `Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)`。
  - 若值非空白，直接以 **Android ID 原始值** 同時呼叫：
    - `FirebaseAnalytics.getInstance(this).setUserId(androidId)`
    - `FirebaseCrashlytics.getInstance().setUserId(androidId)`
- **禁止埋設自訂事件**：本專案採「僅啟用預設收集＋`setUserId`」原則，**不呼叫 `logEvent(...)` 埋設自訂事件**，亦不得將持股代號、金額、交易備註、試算表內容或 API Key 寫入 Crashlytics custom keys 或 log。

---

## 6. 版本控制、同步與文件維護規範

### 6.1 `app/google-services.json` 版控與 AI Studio 同步還原
- `app/google-services.json` 僅包含 Firebase Android 公開客戶端識別設定（不含私鑰），**刻意不進版控，CI 由 Secret 注入**（`.gitignore` 不忽略此檔），以確保本機與 CI 皆能正常編譯 Firebase Analytics 與 Crashlytics。
- **重要注意事項**：透過 **AI Studio 同步 GitHub** 時，平台同步機制可能會自動刪除 `app/google-services.json`。每次同步並推送至 GitHub 後，**務必檢查 `app/google-services.json` 是否仍存在**；若發現遺失，須立即從 Git 歷史或本機備份還原並補提交（例如 `git checkout HEAD~1 -- app/google-services.json`）。

### 6.2 敏感機密絕不進版控
- 嚴禁提交 `.env`、`local.properties`、`*.jks`、`*.keystore`、`*.keystore.base64`、`keystore.properties`、`*service-account*.json`、`client_secret*.json` 或任何真實 API Key、簽署密碼。
- Release 簽署金鑰路徑與密碼一律於建置環境透過環境變數（`KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_PASSWORD`）注入。

### 6.3 商店素材不進 Repository
- Google Play 上架用視覺素材（512×512 App Icon、1024×500 主打圖、手機／平板螢幕截圖等二進位媒體檔案）**不納入 Git repository 版控**，應於本機維護並直接上傳 Google Play Console，避免膨脹 repo 體積。
- 商店文字文案、尺寸規格與審核備註統一維護於 [`docs/STORE_LISTING.md`](docs/STORE_LISTING.md)。

### 6.4 README 不記載版本號與審查狀態
- **`README.md` 不寫具體 App 版本號（`versionCode` / `versionName`）與即時審查／發布狀態**（例如「目前處於內部測試／OAuth 審核中」等時效性敘述），避免每次發版或審核狀態變動時造成文件過期。
- 實際版本號以 `app/build.gradle.kts` 為唯一真實來源（Single Source of Truth）；發布與送審作業規範則維護於 `docs/` 知識包中。

### 6.5 知識文件格式（OKF）
- `docs/` 內的知識文件採用 **OKF（Open Knowledge Format，Markdown + YAML frontmatter）** 格式，每篇均應包含 `title`、`type`、`tags`、`updated` 等欄位，內容須對應本 App 真實實作，不得編造未實作功能。

## google-services.json（本機與 CI）

`app/google-services.json` 不進版控（已列入 `.gitignore`）。Clone 後本機建置需自備該檔，放在 `app/google-services.json`；GitHub Actions CI 則由 repository secret `GOOGLE_SERVICES_JSON_B64`（該檔內容的 Base64）在建置前解碼注入。請勿提交該檔。

## 文件同步更新

- 每次功能更新或修復，AI Studio 必須檢查 `README.md` 與 `docs/` 文件是否受影響，並同步更新受影響內容，確保文件與實際功能、行為及設定一致。
- `README.md` 與 `docs/` 文件不記載版本號或審查狀態。
