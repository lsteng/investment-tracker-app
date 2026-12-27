---
title: "R.T.投資追蹤 — 系統架構與技術分層"
type: architecture
id: okf-rt-investment-architecture
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - architecture
  - mvvm
  - jetpack-compose
  - room
  - firebase-analytics
  - firebase-crashlytics
updated: 2026-12-27
status: active
related:
  - overview.md
  - data-sources.md
  - privacy.md
  - ../CODING_STYLE.md
---

# 系統架構與技術分層

本應用程式採用 **MVVM（Model-View-ViewModel）單向資料流**，搭配手動建構注入（不使用 Hilt/Dagger），以 Kotlin、Jetpack Compose 與 Material Design 3 實作。

---

## 技術棧總覽

| 層級 | 採用技術 | 說明 |
| --- | --- | --- |
| 語言與建置 | Kotlin、Gradle Kotlin DSL、`gradle/libs.versions.toml` | AGP 9.x、KSP、Secrets Gradle Plugin |
| UI 框架 | Jetpack Compose、Material 3、Navigation Compose | Edge-to-Edge 深色主題 `ResonTengTheme`、自適應 `NavigationBar` / `NavigationRail` |
| 狀態與非同步 | `AndroidViewModel`、`StateFlow`、Kotlin Coroutines & Flow | `collectAsStateWithLifecycle()` 驅動畫面更新 |
| 本機持久化 | Room SQLite（KSP）、Jetpack DataStore Preferences | 離線優先本機儲存 |
| 安全儲存 | Android Keystore（`AES/GCM/NoPadding`, 256-bit） | 保護使用者自填 Gemini API Key |
| 網路與外部整合 | OkHttp、Google Sheets API v4、Gemini REST API | 無自有後端；裝置直連官方端點 |
| Google 授權 | Jetpack Credential Manager + Google Identity Services `AuthorizationClient` | 獨立於 Firebase Auth，最小 `spreadsheets.readonly` 權限 |
| 穩定度監測 | Firebase Analytics、Firebase Crashlytics（Firebase BOM） | 僅啟用預設收集與 `setUserId(ANDROID_ID)`，不埋設自訂事件 |
| 本地排程通知 | `AlarmManager`、`NotificationCompat`、`BroadcastReceiver` | 支援關機重開後自動重新排程 |

---

## 套件與模組分層

原始碼位於 `app/src/main/java/com/example/`（維持 `namespace = "com.example"`，對外 `applicationId = "com.aistudio.resonteng.kmvxqp"`）：

```text
com.example/
├── MainActivity.kt
├── data/
│   ├── InvestmentRepository.kt
│   ├── importer/
│   │   └── CsvImportEngine.kt
│   ├── local/
│   │   ├── AppDatabase.kt
│   │   ├── Daos.kt
│   │   └── Entities.kt
│   ├── preferences/
│   │   └── PreferencesRepository.kt
│   ├── security/
│   │   └── SecureApiKeyStorage.kt
│   └── sheets/
│       ├── GoogleSheetsApiClient.kt
│       └── GoogleSheetsAuthManager.kt
├── domain/
│   ├── ai/
│   │   └── AiSummaryRepository.kt
│   └── model/
│       └── PortfolioModels.kt
├── notification/
│   ├── DcaNotificationScheduler.kt
│   └── DcaReminderReceiver.kt       # 內含 DcaReminderReceiver 與 BootCompletedReceiver
└── ui/
    ├── InvestmentViewModel.kt
    ├── components/
    │   ├── AdaptiveTextComponents.kt
    │   └── FinancialComponents.kt
    ├── screens/
    │   ├── DashboardScreen.kt
    │   ├── HoldingsScreen.kt
    │   ├── DcaPlanScreen.kt
    │   ├── ImportScreen.kt
    │   ├── PrivateGoogleSheetSection.kt
    │   └── AiSettingsScreen.kt
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

---

## 資料流與狀態管理

1. **單一事實來源（Single Source of Truth）**：
   - `InvestmentRepository` 暴露五條響應式資料流：`holdingsFlow`、`transactionsFlow`、`dcaAllocationsFlow`、`dcaRecordsFlow`（自動濾除舊版範例紀錄）、`settingsFlow`。
   - `InvestmentViewModel` 透過 `combine(...)` 合併五條 Flow，呼叫純函式 `PortfolioCalculator.calculate(...)` 與 `PortfolioCalculator.buildDcaChartPoints(...)`，轉為不可變的 `StateFlow<AppUiState>`。
2. **專屬功能狀態流**：
   - `importState: StateFlow<ImportUiState>`：CSV / Google Sheet 匯入載入、預覽、欄位對應與重複策略。
   - `googleSheetsState: StateFlow<GoogleSheetsUiState>`：私人 Google Sheet 登入授權狀態、工作表清單與錯誤提示（OAuth Access Token 僅保存在 ViewModel 記憶體變數中，不進持久化儲存）。
   - `aiState: StateFlow<AiSummaryUiState>`：sealed interface（`Idle` / `Loading` / `Success` / `Error`）。
   - `apiKeyState: StateFlow<ApiKeyUiState>`：僅暴露「是否已設定」與遮罩預覽（`maskedPreview`），不向 UI 暴露明文金鑰。
   - `snackbarMessage: StateFlow<String?>`：一次性提示訊息，由 `MainActivity` 透過 `SnackbarHostState` 顯示後呼叫 `consumeSnackbar()` 清除。

---

## 關鍵領域計算邏輯（`domain/model/PortfolioModels.kt`）

- **加權平均成本法**：依交易日期與 `id` 排序重播每檔標的之 `BUY`、`SELL`、`DIVIDEND`：
  - `BUY`：`heldShares += shares`、`totalCostBasis += shares * price + fee`
  - `SELL`：依賣出當下平均成本扣除成本基數，差額計入 `realizedPnl`
  - `DIVIDEND`：累計 `(shares * price - fee).coerceAtLeast(0.0)` 至 `totalDividends`
- **市值與集中度**：以各標的 `manualPrice` 估算市值與未實現損益，並計算各分類比重與 HHI 集中度指標（`sum(weightPercent^2)`）。
- **期初持股排除月投入**：共用擴充函式 `TransactionEntity.isInitialPositionImport()` 檢查備註是否包含 `期初持股匯入` 或 `期初`；`TransactionEntity.isCountedInMonthlyDca()` 僅將非期初之 `BUY` 交易計入本月投入、達成率、歷月走勢圖與 AI 定期定額紀律檢視。

---

## 導覽與自適應版面（`MainActivity.kt`）

- 使用 `Navigation Compose` 搭配 5 個頂層路由：`dashboard`、`holdings`、`dca`、`import`、`ai_settings`。
- 透過 `BoxWithConstraints` 依容器寬度自動切換：
  - `maxWidth < 600.dp`：底部 `NavigationBar`
  - `maxWidth >= 600.dp`：左側 `NavigationRail`
- 切頁時保留並還原各分頁狀態（`saveState = true`、`restoreState = true`、`launchSingleTop = true`）。
- 全 App 文字、按鈕與表格欄位透過 `ui/components/AdaptiveTextComponents.kt`（`AutoSizeText`、`EqualHeightButtonRow`、`AdaptiveButton`／`AdaptiveOutlinedButton`／`AdaptiveTextButton`、`AdaptiveFilterChip`、`SegmentedButtonLabel`、`SingleLineBadge`）統一處理：依容器寬高自動縮放字級並等比例調整 `lineHeight`，同列按鈕與分段控制維持單行不換行且等高對齊，避免文字擠壓或上下裁切。

---

## 本地通知排程（`notification/`）

- `DcaNotificationScheduler` 建立高重要性通知頻道 `resonteng_dca_reminder_channel`，使用 `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, ...)` 排程每月提醒（日期限制 1–28 號避免大小月偏差）。
- `DcaReminderReceiver` 收到廣播後透過 `goAsync()` 於 `Dispatchers.IO` 讀取最新 `UserSettings`、發送通知並自動排程下一個月提醒。
- `BootCompletedReceiver` 監聽 `ACTION_BOOT_COMPLETED`，於裝置重開機後自動恢復已啟用的提醒排程。

---

## Firebase 遙測初始化（`MainActivity.kt`）

- 僅引入 `firebase-analytics` 與 `firebase-crashlytics`（透過 Firebase BOM），不啟用 Firebase Auth、Firestore、AI Logic 或 App Check。
- `MainActivity.onCreate()` 執行 `initFirebaseTelemetry()`：以 `runCatching` 包覆，取得 `Settings.Secure.ANDROID_ID` 原始值後，同時對 `FirebaseAnalytics` 與 `FirebaseCrashlytics` 呼叫 `setUserId(androidId)`。
- 全專案**不埋設自訂 Analytics 事件**，確保不將任何個人財務明細送出裝置。
