# Google Play 商店上架資料與審核備註 — ResonTeng 投資追蹤

本文件整理 **ResonTeng 投資追蹤** 於 Google Play Console「主要商店資訊（Main Store Listing）」所需的繁體中文文案、視覺素材規格、權限與資料安全摘要，以及給 Google Play 審核團隊的備註草稿。

---

## 一、商店文字資料（繁體中文 zh-TW）

### 1. 應用程式名稱（上限 30 字元）
```text
ResonTeng 投資追蹤
```
- **字數檢查**：14 字元（符合 Google Play ≤ 30 字元政策；無 Emoji、無全大寫、無「免費／最佳／#1」等違規宣傳詞）。

### 2. 簡短說明（上限 80 字元）
```text
台股 ETF 與定期定額本機追蹤工具，整合持股損益、股利紀錄、CSV 與 Google Sheet 匯入、每月投入提醒與選用 AI 摘要。
```
- **字數檢查**：67 字元（符合 ≤ 80 字元上限）。

### 3. 完整說明（上限 4,000 字元）
```text
「ResonTeng 投資追蹤」是專為台灣投資人設計的台股 ETF 與定期定額個人記帳追蹤工具。採用離線優先本機儲存架構，介面清爽易讀並符合台灣市場「紅漲綠跌」視覺慣例，協助您有系統地整理持股成本、股利紀錄與每月投入紀律。

【核心功能】

1. 總覽儀表板
• 一目了然呈現總市值、總投入成本、未實現損益與報酬率。
• 即時追蹤本月已投入進度與資產配置圖表。
• 內建清楚標示為「範例資料」的常見台股 ETF 範例，方便初次體驗；參考市價由使用者手動更新，隨時可編輯或清空改為個人紀錄。

2. 持股、買賣交易與股利管理
• 自由新增、編輯與刪除 ETF 持股、買入／賣出交易與股利紀錄，完整記錄代號、名稱、日期、股數、成交價、手續費與備註。
• 自動計算平均成本、持有股數、估算市值與未實現損益。
• 所有紀錄以本機資料庫保存，離線亦可使用，重開 App 不遺失。

3. 彈性 Google Sheet 與 CSV 匯入
• 支援三種匯入方式：私人 Google Sheet（登入 Google 帳戶並授權最小唯讀權限後貼上網址／ID 選擇工作表）、已發布的 Google Sheet CSV 連結，以及本機 CSV 檔案。
• 匯入前提供欄位對應、格式驗證、錯誤列提示與重複資料略過／覆寫選項，並內建範本欄位說明與範例 CSV 供快速整理表格。

4. 月投入（定期定額）計畫與本地提醒
• 設定每月投入目標金額、扣款日與各 ETF 分配比例（自動檢核合計 100%）。
• 查看本月達成進度與歷月累計投入趨勢，並可一鍵將本月計畫記為已投入、自動建立對應交易紀錄。
• 支援本機每月定期定額通知提醒與測試通知，關閉 App 後仍能準時提醒。

5. 選用 AI 評估摘要（BYOK 自帶金鑰模式）
• 若您希望以 AI 輔助整理投組配置觀察、集中度提醒與紀律檢視，可選擇在設定頁填入您個人的 Gemini API Key。
• 金鑰以 Android Keystore 加密保存於裝置本機；未填寫時僅停用 AI 摘要，完全不影響其他所有核心功能。

【隱私優先設計】
• 無廣告、無第三方行為追蹤 SDK、無開發者自有伺服器。
• 您的投資紀錄保存於個人裝置本機；私人 Google Sheet 僅請求最小試算表唯讀權限（spreadsheets.readonly），絕不要求存取整個 Google 雲端硬碟。

【免責聲明】
本應用程式所呈現之範例資料、計算數據、圖表與選用 AI 評估摘要，僅供個人紀錄與教育參考，不構成任何投資建議、買賣邀約或獲利保證。本 App 亦不提供即時股市報價或券商下單功能，投資前請自行審慎評估風險。
```
- **字數檢查**：約 1,030 字元（遠低於 4,000 字元上限，無誇大收益承諾）。

---

## 二、分類、聯絡資訊與連結

| 欄位 | 建議填入值 |
| --- | --- |
| 應用程式類型 | 應用程式（App） |
| 類別（Category） | **財經（Finance）** |
| 標籤（Tags，選填） | 個人理財、記帳與預算、投資追蹤 |
| 開發者聯絡電子郵件 | `reson.teng@gmail.com` |
| 網站（選填） | `https://github.com/lsteng/investment-tracker-app` |
| 隱私權政策 URL | **`[待填入：發布 PRIVACY.md 後的公開 HTTPS 網址]`** |

---

## 三、視覺素材規格與素材清單

以下可直接上傳 Google Play Console 之視覺素材皆已放置於 `docs/store-assets/`：

- [x] **應用程式圖示（App Icon）**
  - 檔案：`docs/store-assets/app-icon-512.png`
  - 規格：`512 × 512 px`、32-bit PNG（RGBA，不透明深午夜藍黑背景）、約 `53 KB`（上限 `1 MB`）
  - 內容：與現行向量 Adaptive Icon 一致（深午夜藍黑底、香檳金立體幾何「R」與複利弧線、珊瑚紅五段定期定額階梯柱），由 Google Play 自動套用圓角遮罩。
- [x] **主打圖（Feature Graphic）**
  - 檔案：`docs/store-assets/feature-graphic-1024x500.png`
  - 規格：`1024 × 500 px`、24-bit PNG（無 Alpha 通道）、約 `128 KB`（上限 `15 MB`）
  - 內容：以新版 App Icon 主視覺搭配「ResonTeng 投資追蹤」與精簡功能標語置於中央安全區，未含任何誇大獲利數字。
- [x] **手機螢幕截圖（Phone Screenshots，共 5 張實機擷取原圖）**
  - 規格：皆由 App 實際預覽畫面原圖等比例縮放並補齊深午夜藍黑底邊至 `1080 × 1920 px`（9:16，符合 Google Play ≤ 2:1 比例、單邊 `320–3840 px`、每張 `< 1 MB` 遠低於 `8 MB` 上限），未經重繪、未加裝手機框、未竄改任何數字，且均使用內建「範例資料」拍攝：
    1. `docs/store-assets/phone-01-overview.png`（`1080 × 1920 px`）— **總覽儀表板**：總市值、損益（台股紅漲綠跌）、本月投入進度與資產配置圖。
    2. `docs/store-assets/phone-02-holdings.png`（`1080 × 1920 px`）— **持股與交易管理**：台股 ETF 持股清單、平均成本、手動現價與累計股利。
    3. `docs/store-assets/phone-03-dca.png`（`1080 × 1920 px`）— **月投入（定期定額）計畫**：本月達成進度、一鍵記為已投入、歷月投入與累計曲線、分配比例設定。
    4. `docs/store-assets/phone-04-import.png`（`1080 × 1920 px`）— **Google Sheet／CSV 匯入**：私人 Google Sheet 唯讀授權登入、已發布 CSV 連結、本機 CSV 檔與範本格式說明。
    5. `docs/store-assets/phone-05-ai-settings.png`（`1080 × 1920 px`）— **AI 評估摘要與設定**：未填 Key 時的 BYOK 停用引導畫面與「僅供個人紀錄與教育參考，非投資建議」免責聲明。
- [ ] **平板截圖（選填，7 吋與 10 吋）**
  - 本 App 支援大螢幕 `NavigationRail` 自適應版面，若希望在平板商店獲得更佳展示，可額外截取 2–4 張橫向／直向平板畫面。

---

## 四、權限與資料安全摘要（對應實際程式碼）

| Android 權限／機制 | 是否需要執行期授權 | 實際用途說明 |
| --- | --- | --- |
| `android.permission.INTERNET` | 否（安裝時一般權限） | 僅在使用者主動匯入網路 CSV 連結、登入授權讀取指定私人 Google Sheet，或填入個人 Gemini Key 產生 AI 摘要時使用。 |
| `android.permission.POST_NOTIFICATIONS` | 是（Android 13+ 執行期詢問） | 僅在使用者開啟「每月定期定額本地提醒」或點擊「發送測試通知」時請求，用於本機顯示提醒通知。 |
| `android.permission.RECEIVE_BOOT_COMPLETED` | 否（安裝時一般權限） | 裝置重新開機後於本機自動恢復使用者已開啟的每月定期定額 `AlarmManager` 提醒排程。 |
| 本機 CSV 檔案選擇（SAF `OpenDocument`） | 否（零權限系統選擇器） | 使用系統檔案選擇器讀取使用者主動挑選的單一 CSV 檔，**完全不申請** `READ_EXTERNAL_STORAGE`、`READ_MEDIA_IMAGES` 等敏感儲存權限。 |

- **資料儲存位置**：所有持股、交易、股利與月投入計畫皆保存於裝置本機 Room 與 DataStore。
- **無廣告與無分析 SDK**：不含 AdMob、Firebase Analytics、Crashlytics 或任何第三方追蹤器。

---

## 五、Google Play 審核備註草稿（Review Notes）

以下提供中文與英文對照版本，可直接貼入 Play Console「應用程式存取權」或送審備註欄位，降低因選用 OAuth 或 BYOK AI 造成審核誤解的機率：

### 中文版
> 本應用程式為台灣 ETF 與定期定額的個人本機記帳追蹤工具（不含券商下單、即時報價或真實金流）。
> 1. **免登入即可測試核心功能**：首次開啟即載入清楚標示為「範例資料」的示範組合，總覽、持股、交易、股利、定期定額計畫、本地通知、內建 CSV 範本與本機 CSV 匯入皆不需登入即可完整操作。
> 2. **選用 Google 登入（最小唯讀範圍）**：僅於「匯入」頁讀取使用者自己指定的私人 Google Sheet 時使用，僅申請 `https://www.googleapis.com/auth/spreadsheets.readonly`（加上顯示登入帳號用的 `openid`、`email`、`profile`），不申請任何 Google Drive 全硬碟權限；短效權杖僅存於記憶體並於登出時立即清除。
> 3. **選用 BYOK Gemini AI 評估摘要**：本 App 不內含開發者 API Key。使用者可自行於設定頁填入個人 Google AI Studio Gemini API Key（以 Android Keystore 加密存於本機，未填時該功能優雅停用且不影響其他操作）。所有 AI 摘要僅供個人紀錄與教育參考，均明確標註「非投資建議」免責聲明。

### English Version (Recommended for Google Play Reviewers)
> **ResonTeng Investment Tracker** is an offline-first, local-storage personal ETF and dollar-cost-averaging (DCA) record-keeping app for Taiwanese investors. It does not offer brokerage execution, real-time market quotes, real-money transactions, or financial advisory services.
>
> 1. **No Login Required for Core Features**: On first launch, clearly labeled sample ETF data is preloaded so reviewers can immediately test the Dashboard, Holdings/Transactions/Dividends, Monthly DCA Plan, Local Reminders, and Built-in/Local CSV Import without signing in.
> 2. **Optional Google Sign-In (`spreadsheets.readonly` Only)**: Located in the "匯入" (Import) tab solely for users who choose to import their own private Google Sheet by pasting a Spreadsheet URL/ID and picking a worksheet tab. It requests the strictly minimal `https://www.googleapis.com/auth/spreadsheets.readonly` scope (plus `openid`, `email`, `profile` to display the signed-in account) and intentionally omits `drive.readonly` / `drive.file`. Short-lived access tokens stay in memory only and are cleared on sign-out.
> 3. **Optional BYOK (Bring Your Own Key) Gemini AI Summary**: No developer API key is bundled in the app or APK. Users may optionally enter their own Gemini API key in Settings (encrypted locally via Android Keystore and excluded from cloud backups). When no key is configured, the AI Summary feature is gracefully disabled with clear guidance while all other features remain fully usable. All AI outputs carry an explicit educational/non-investment-advice disclaimer.
