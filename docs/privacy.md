---
title: "R.T.投資追蹤 — 隱私邊界、安全機制與權限對照"
type: privacy
id: okf-rt-investment-privacy
app: "R.T.投資追蹤"
package: "com.aistudio.resonteng.kmvxqp"
tags:
  - privacy
  - security
  - permissions
  - data-safety
  - keystore
  - firebase
updated: 2026-12-26
status: active
related:
  - overview.md
  - data-sources.md
  - release.md
  - ../PRIVACY.md
  - ../CODING_STYLE.md
---

# 隱私邊界、安全機制與權限對照

本文件為開發與維運內部參考之隱私與安全架構說明；面向一般使用者與 Google Play 商店揭露之正式隱私權政策，請參閱根目錄 [`../PRIVACY.md`](../PRIVACY.md)。

---

## 一、資料流向與隱私邊界

| 資料類別 | 儲存／傳輸位置 | 加密與保護機制 | 使用者控制權 |
| --- | --- | --- | --- |
| 持股、交易、股利、月投入計畫 | 僅存裝置本機 Room（`resonteng_investment_tracker.db`）與 DataStore（`resonteng_prefs`） | Android 應用程式沙盒 | 可隨時單筆刪除、清除範例資料，或移除 App／清除儲存空間永久刪除 |
| 使用者自填 Gemini API Key（BYOK） | 僅存裝置本機 `resonteng_secure_keystore_prefs` | Android Keystore **AES-256-GCM** 硬體加密；`backup_rules.xml` 與 `data_extraction_rules.xml` 明確排除雲端備份與裝置移轉 | 可於「AI／設定」一鍵清除；未填寫時僅停用 AI 摘要 |
| AI 評估摘要請求（選用） | 裝置透過 HTTPS 直連 `generativelanguage.googleapis.com`（不經開發者伺服器） | TLS 傳輸加密；金鑰以 `x-goog-api-key` 標頭送出，不輸出至 log | 僅在使用者填入個人 Key 並主動點擊「產生 AI 評估摘要」時觸發 |
| 私人 Google Sheet 讀取（選用） | 裝置透過 HTTPS 直連 `sheets.googleapis.com` | 僅請求最小唯讀範圍 `spreadsheets.readonly`；短效 Access Token 僅存執行期記憶體、不落盤、不 log | 可隨時於「匯入」頁登出／切換帳號，或至 Google 帳戶權限頁撤銷 |
| 應用程式穩定度與閃退診斷 | 傳送至 Google Firebase（專案 `rtinvestmentapp`） | TLS 傳輸加密；僅啟用 Firebase Analytics 與 Crashlytics 預設收集＋以 `Settings.Secure.ANDROID_ID` 原始值呼叫 `setUserId`；**不埋設自訂事件**，不含持股、金額、試算表內容或金鑰 | 依 Google Firebase 資料保存政策定期清除 |

---

## 二、Android 權限最小化矩陣

對應 `app/src/main/AndroidManifest.xml` 實際宣告：

| 權限／機制 | 類型 | 實際用途 |
| --- | --- | --- |
| `android.permission.INTERNET` | 一般（安裝時授予） | 下載使用者貼上的已發布 CSV 連結、呼叫 Google Sheets API v4、以 BYOK 金鑰直連 Gemini REST API、傳送 Firebase Analytics 與 Crashlytics 診斷資料。 |
| `android.permission.POST_NOTIFICATIONS` | 危險（Android 13+ 執行期詢問） | 僅在使用者開啟每月定期定額本地提醒或發送測試通知時請求與顯示。 |
| `android.permission.RECEIVE_BOOT_COMPLETED` | 一般（安裝時授予） | 裝置重新開機後由 `BootCompletedReceiver` 自動恢復已啟用的本地定期定額排程。 |
| 本機 CSV 讀取（SAF `OpenDocument`） | 零權限系統選擇器 | 透過系統檔案選擇器讀取使用者主動挑選之單一檔案；**不申請** `READ_EXTERNAL_STORAGE`、`READ_MEDIA_IMAGES`、`READ_MEDIA_VIDEO` 等廣泛儲存權限。 |

---

## 三、Google Play Data Safety（資料安全表單）核對要點

於 Play Console 更新資料安全問卷時，須確保以下項目與實際程式碼一致：

1. **有收集之診斷與識別資料（由 Firebase Analytics & Crashlytics 處理）**：
   - **裝置或其他 ID**：使用 `Settings.Secure.ANDROID_ID` 設定為 Firebase Analytics 與 Crashlytics 的 `userId`（用途：應用程式功能／分析與當機診斷，非廣告行銷）。
   - **應用程式資訊與效能（當機紀錄、診斷）**：由 Firebase Crashlytics 收集閃退堆疊追蹤與裝置狀態。
   - **應用程式活動（基本啟動與工作階段）**：由 Firebase Analytics 預設收集，不含自訂投資事件。
2. **不收集至開發者伺服器之資料**：
   - 本 App 無開發者自有後端與投資資料庫，不收集或出售持股、交易、股利、月投入金額、試算表內容或 BYOK API Key。
3. **無廣告 SDK**：
   - 不整合 AdMob 或任何第三方廣告／跨 App 追蹤 SDK。
4. **安全實踐**：
   - 所有對外網路連線皆使用 HTTPS/TLS 傳輸加密。
   - `app/src/main/res/xml/backup_rules.xml` 與 `data_extraction_rules.xml` 已排除加密金鑰儲存檔 `resonteng_secure_keystore_prefs.xml`。
