# 隱私權政策 — R.T.投資追蹤

**最後更新日期**：2026-12-23  
**適用應用程式**：R.T.投資追蹤（Android 套件名稱：`com.aistudio.resonteng.kmvxqp`）  
**開發者聯絡信箱**：`reson.teng@gmail.com`

---

## 一、總覽與核心原則

「R.T.投資追蹤」（以下稱「本 App」）重視您的個人隱私。本 App 採用**本機優先（Local-First）**設計：

- **投資紀錄僅存本機、無自有後端伺服器**：開發者不營運任何投資資料庫或自有後端伺服器，不會將您的 ETF 持股、交易明細、股利或月投入金額上傳至開發者伺服器，亦不出售個人資料。
- **無廣告 SDK；使用 Firebase Analytics 與 Crashlytics 改善品質**：本 App 不含廣告 SDK，不進行廣告追蹤；為監測當機問題與基本使用穩定度，本 App 整合 Google Firebase Analytics 與 Firebase Crashlytics，並使用裝置識別碼（Android ID）作為使用者識別碼（`userId`）以關聯診斷資訊（不傳送您的投資明細或個人聯絡資訊）。

---

## 二、我們如何處理您的資料

### 1. 投資組合與設定資料（僅存於您的裝置本機）
您在本 App 中輸入或匯入的所有資料——包含 ETF 持股、買賣交易、股利紀錄、月投入（定期定額）計畫、歷月投入紀錄與本地提醒設定——均透過 Android Room 資料庫與 DataStore 儲存於**您的裝置本機**。除非您主動使用下列「私人 Google Sheet 匯入」或「BYOK Gemini AI 評估摘要」功能，否則這些資料不會離開您的裝置。

### 2. Google 登入與私人 Google Sheets 唯讀存取（選用功能）
當您主動於「匯入」頁選擇「使用 Google 帳戶登入」以讀取未公開的私人 Google Sheet 時：
- **最小權限範圍**：本 App 僅申請 `https://www.googleapis.com/auth/spreadsheets.readonly`（試算表唯讀權限）以及顯示登入帳戶名稱與信箱所需的基本資訊（`openid`、`email`、`profile`）。本 App **不申請** `drive.readonly` 或 `drive.file` 權限，無法瀏覽、列出、修改或刪除您的 Google 雲端硬碟檔案。
- **用途限制**：僅用於讀取您手動貼上的指定試算表之工作表名稱與儲存格內容，以進行匯入預覽與紀錄建立。本 App 對 Google API 取得資訊的使用與傳輸，均遵守《[Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy)》（包含 Limited Use 限制使用規範）。
- **權杖處理**：OAuth 存取憑證（Access Token）為短效期且**僅暫存於執行時期記憶體**，不會寫入裝置磁碟、不會傳送至開發者伺服器，亦不會記錄於系統日誌。您可隨時在 App 內點擊「登出」或「切換帳戶」立即清除本機憑證狀態，亦可隨時前往 [Google 帳戶安全性設定](https://myaccount.google.com/permissions) 撤銷本 App 的存取權限。

### 3. 個人 Gemini API Key（BYOK 自帶金鑰）與 AI 評估摘要（選用功能）
本 App 不內建開發者 API Key，亦不提供共用 AI 後端：
- **本機加密儲存**：若您自行於「AI／設定 → 設定」填入個人 Google AI Studio Gemini API Key，該金鑰會透過 **Android Keystore（AES-256-GCM）** 加密後僅保存於您的裝置本機，並已明確排除於 Android 雲端備份（Auto Backup）與裝置移轉之外。您可隨時於設定頁一鍵清除金鑰。
- **裝置直連 Google Gemini API**：僅在您已填入個人金鑰並**主動點擊「產生 AI 評估摘要」**時，您的裝置才會直接透過 HTTPS 將當次分析所需的投資組合彙整指標（例如持股配置比例、集中度、月投入達成率與估算損益摘要）傳送至 Google Gemini API（`generativelanguage.googleapis.com`）以產生繁體中文摘要文字。該次連線係直接發生於您的裝置與 Google 之間，相關資料處理適用 Google 的 API 服務條款與隱私權政策；開發者不會攔截、經手或保留任何金鑰、提示內容或 AI 回應。

### 4. 已發布的 CSV 連結與本機 CSV 檔案
- 若您貼上公開發布的 CSV 網址，裝置會直接透過 HTTPS 向該網址下載 CSV 文字並於本機解析。
- 若您匯入本機 CSV 檔案，本 App 透過 Android 系統檔案選擇器（Storage Access Framework）僅讀取您明確挑選的單一檔案，不要求廣泛的媒體或儲存空間權限。

### 5. 應用程式分析與當機回報（Firebase Analytics 與 Firebase Crashlytics）
為了解本 App 的基本使用狀況、偵測並修復閃退問題，本 App 整合 Google 提供的 **Firebase Analytics** 與 **Firebase Crashlytics**：
- **收集之資料類型**：
  - **裝置識別碼**：透過 Android 系統 `Settings.Secure.ANDROID_ID` 取得之裝置識別碼，設定為 Firebase Analytics 與 Firebase Crashlytics 的 `userId`，用於區分異常裝置與彙整當機紀錄。
  - **基本使用與裝置資訊**：由 Firebase Analytics 預設收集之基本應用程式啟動、工作階段、裝置型號與作業系統版本等資訊（本 App 不埋設包含持股、金額或交易細節之自訂分析事件）。
  - **當機與診斷紀錄**：當 App 發生未預期錯誤或閃退時，由 Firebase Crashlytics 收集當機堆疊追蹤（Stack trace）、裝置狀態、App 版本與作業系統資訊。
- **使用目的與限制**：上述資料僅用於監測穩定性、排除程式錯誤與改善使用體驗，**不會**包含您的投資組合持股、交易紀錄、股利、Google Sheets 內容或自填 Gemini API Key，亦不會用於廣告投放或出售給第三方。
- **第三方處理者**：相關診斷與分析資料係傳送至並由 Google Firebase 處理，其資料處理與保存機制適用《[Google 隱私權政策](https://policies.google.com/privacy)》與《[Firebase 隱私權與安全性說明](https://firebase.google.com/support/privacy)》。

---

## 三、裝置權限使用說明

本 App 僅申請運作所必需的最小 Android 權限：
- **網際網路（`INTERNET`）**：用於您主動下載 CSV 連結、連線 Google Sheets API 讀取指定試算表、以自填金鑰呼叫 Google Gemini API，以及傳送 Firebase Analytics 與 Firebase Crashlytics 的使用統計與當機診斷資料。
- **通知（`POST_NOTIFICATIONS`）**：僅在您同意開啟每月定期定額本地提醒時使用，於本機端觸發提醒通知。
- **開機完成接收（`RECEIVE_BOOT_COMPLETED`）**：僅用於在裝置重新開機後，於本機端重新排程您已開啟的每月定期定額提醒。

---

## 四、資料保存、刪除與您的控制權

您的個人投資紀錄與設定皆保存於裝置本機，您擁有完全控制權：
- 您可隨時於 App 內刪除個別持股、交易或股利紀錄，或清除範例資料。
- 您可隨時於「設定」頁清除已儲存的 Gemini API Key，或關閉本地提醒通知。
- 您可隨時於「匯入」頁登出 Google 帳戶。
- 透過 Android 系統設定「清除儲存空間」或直接解除安裝本 App，即可永久刪除裝置上所有本機紀錄與設定。
- 已傳送至 Firebase Analytics 與 Firebase Crashlytics 的診斷與統計資料，則依 Google Firebase 之資料保存政策自動保留並定期清除。

---

## 五、兒童隱私

本 App 為個人投資紀錄與財務管理工具，並非針對未滿 13 歲（或當地法定數位同意年齡）之兒童設計，亦不會刻意收集兒童之個人資料。

---

## 六、免責聲明

本 App 顯示的所有財務計算、圖表與選用 AI 評估摘要結果，**僅供個人紀錄與教育參考，不構成任何投資建議、買賣邀約或獲利保證**。投資人應自行判斷並承擔投資風險。

---

## 七、政策修訂與聯絡方式

本隱私權政策可能隨功能調整或法規要求而更新，修訂後將更新本頁日期並公布於公開網址。  
若您對本隱私權政策或資料處理方式有任何疑問，請來信聯絡：

- **電子郵件**：`reson.teng@gmail.com`
- **開源專案**：`https://github.com/lsteng/investment-tracker-app`
