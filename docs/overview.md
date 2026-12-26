---
title: "R.T.投資追蹤 — 產品總覽與知識包導覽"
type: overview
id: okf-rt-investment-overview
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - overview
  - android
  - taiwan-etf
  - dca
  - local-first
updated: 2026-12-26
status: active
related:
  - architecture.md
  - data-sources.md
  - release.md
  - privacy.md
  - ../CODING_STYLE.md
---

# R.T.投資追蹤 — 產品總覽

**R.T.投資追蹤**（Android `applicationId`: `com.aistudio.resonteng.kmvxqp`，原始碼 `namespace`: `com.example`，開源儲存庫 `lsteng/investment-tracker-app`）是一款專為台灣投資人打造的原生 Android 台股 ETF 與定期定額（DCA）個人記帳追蹤應用程式。

本專案採用**離線優先（Local-First）**設計：所有持股、交易、股利與月投入計畫均保存於使用者裝置本機，**無開發者自有後端伺服器、無廣告 SDK**；並搭配選用的私人 Google Sheet 唯讀匯入、選用的 BYOK（自帶金鑰）Gemini AI 評估摘要，以及用於穩定度監測與當機診斷的 Firebase Analytics 與 Firebase Crashlytics。

> **免責聲明**：本應用程式內建之範例資料、計算數據、資產圖表與選用 AI 評估摘要，**僅供個人紀錄與教育參考，不構成任何投資建議、買賣邀約或獲利保證**。本 App 不提供即時股市報價、券商下單或真實資金移轉功能。

---

## 核心功能模組（對應五個主分頁）

| 分頁路由 | 畫面元件 | 真實功能範疇 |
| --- | --- | --- |
| `dashboard`（總覽） | `DashboardScreen` | 呈現總資產市值、總投入成本、未實現損益與報酬率（台灣市場慣例**紅漲綠跌**）、累計現金股利、本月投入達成進度條、資產配置分布圖（圓餅／長條切換），以及內建範例資料提示與一鍵清除／重載。 |
| `holdings`（持股） | `HoldingsScreen` | 管理 ETF 持股、買進／賣出交易與股利紀錄，支援手動更新各標的參考現價；依加權平均成本自動計算持有股數、平均成本、未實現損益、已實現損益與累計股利。 |
| `dca`（月投入） | `DcaPlanScreen` | 設定每月目標金額、扣款日與各 ETF 分配比例（合計須為 100%）；追蹤本月達成率（自動排除備註含「期初持股匯入」或「期初」之期初建倉買進）、歷月投入與累計走勢圖，並支援「一鍵記為已投入」自動產生當月交易紀錄。 |
| `import`（匯入） | `ImportScreen`、`PrivateGoogleSheetSection` | 支援三種匯入管道：（1）私人 Google Sheet 獨立 OAuth 唯讀匯入；（2）已發布 Google Sheet CSV 網址；（3）本機 CSV 檔案（Android SAF 零權限選擇器）。共用自動欄位對應（含選填「現價」欄）、錯誤列檢查與重複資料略過／覆寫預覽。 |
| `ai_settings`（AI／設定） | `AiSettingsScreen` | 管理選用 BYOK Gemini API Key（Android Keystore 加密儲存）並產生結構化繁中投資組合評估摘要；設定每月定期定額本地提醒通知（`AlarmManager` + 開機重新排程）與測試通知；管理範例資料清除／重載。 |

---

## 設計原則

1. **本機優先與離線可用**：核心記帳、投組統計、月投入計畫、本機 CSV 匯入與本地提醒均可在無網路狀態下運作。
2. **台灣投資習慣對齊**：新台幣（`NT$`）計價、紅漲綠跌配色、常見台股 ETF 目錄（`TaiwanEtfCatalog` 內建 0050、006208、0056、00878、00919、00713、00929、00679B、00757、00850 等預設對照）。
3. **範例資料與真實紀錄清楚隔離**：首次啟動載入標記 `isSample = true` 的 5 檔示範 ETF 與交易，但**不自動建立假的使用者月投入計畫**，避免範例目標金額干擾真實統計或 AI 摘要。
4. **零開發者金鑰與最小權限**：不內建開發者 Gemini Key，不申請 Google Drive 全硬碟或廣泛媒體儲存權限。

---

## OKF 知識包索引

- [`architecture.md`](architecture.md) — 應用程式架構分層、狀態流、導覽與遙測設計
- [`data-sources.md`](data-sources.md) — 本機資料庫、偏好設定、安全儲存、匯入管線與外部 API
- [`release.md`](release.md) — 建置簽署、版控還原、OAuth SHA-1 與上架發布流程
- [`privacy.md`](privacy.md) — 隱私邊界、權限矩陣、備份排除與 Play 資料安全對照
- [`PLAY_INTERNAL_TESTING.md`](PLAY_INTERNAL_TESTING.md) — Google Play Console 內部測試實作步驟
- [`STORE_LISTING.md`](STORE_LISTING.md) — Google Play 商店文案、素材規格與審核備註
- [`../CODING_STYLE.md`](../CODING_STYLE.md) — Kotlin / Compose 開發慣例與專案版控規則
