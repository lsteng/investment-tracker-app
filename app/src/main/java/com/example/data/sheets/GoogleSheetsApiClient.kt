package com.example.data.sheets

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class WorksheetInfo(
    val sheetId: Int,
    val title: String
)

data class SpreadsheetMetadata(
    val spreadsheetId: String,
    val title: String,
    val worksheets: List<WorksheetInfo>
)

class GoogleSheetsAuthExpiredException(message: String) : Exception(message)

/**
 * Direct HTTPS client for Google OAuth2 UserInfo and Google Sheets API v4.
 * - Uses only short-lived Bearer access token in Authorization header.
 * - Never logs access tokens.
 * - Strictly validates spreadsheet IDs to prevent path injection.
 */
object GoogleSheetsApiClient {

    private const val USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
    private const val SHEETS_API_BASE = "https://sheets.googleapis.com/v4/spreadsheets"

    private val SPREADSHEET_URL_REGEX = Regex("docs\\.google\\.com/spreadsheets/d/([a-zA-Z0-9_-]{15,120})")
    private val RAW_ID_REGEX = Regex("^[a-zA-Z0-9_-]{15,120}$")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Extracts and validates a Google Spreadsheet ID from either a full Google Sheets URL
     * or a raw spreadsheet ID string.
     */
    fun extractSpreadsheetId(urlOrId: String): String? {
        val trimmed = urlOrId.trim()
        if (trimmed.isEmpty()) return null

        val urlMatch = SPREADSHEET_URL_REGEX.find(trimmed)
        if (urlMatch != null) {
            return urlMatch.groupValues[1]
        }
        return if (RAW_ID_REGEX.matches(trimmed)) trimmed else null
    }

    suspend fun fetchUserInfo(accessToken: String): Result<GoogleAccountProfile> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(USERINFO_URL)
                .header("Authorization", "Bearer $accessToken")
                .build()

            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("無法讀取 Google 帳戶資訊（HTTP ${res.code}）")
                    )
                }
                val json = JSONObject(body)
                val email = json.optString("email").trim()
                val name = json.optString("name").trim().ifBlank { email }
                if (email.isBlank()) {
                    Result.failure(IllegalStateException("未取得 Google 帳戶信箱資訊"))
                } else {
                    Result.success(GoogleAccountProfile(email = email, displayName = name))
                }
            }
        } catch (_: UnknownHostException) {
            Result.failure(IllegalStateException("無法連線至 Google 帳戶服務，請檢查網路狀態。"))
        } catch (_: Exception) {
            Result.failure(IllegalStateException("取得 Google 帳戶資訊失敗。"))
        }
    }

    suspend fun fetchSpreadsheetMetadata(
        spreadsheetId: String,
        accessToken: String
    ): Result<SpreadsheetMetadata> = withContext(Dispatchers.IO) {
        if (!RAW_ID_REGEX.matches(spreadsheetId)) {
            return@withContext Result.failure(IllegalArgumentException("Google Sheet 網址或試算表 ID 格式無效"))
        }
        val url = "$SHEETS_API_BASE/$spreadsheetId?fields=properties.title,sheets.properties(sheetId,title)"
        try {
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .build()

            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(mapSheetsHttpError(res.code, body))
                }
                val root = JSONObject(body)
                val title = root.optJSONObject("properties")?.optString("title")?.trim()
                    .orEmpty()
                    .ifBlank { "未命名試算表" }

                val sheetsArr = root.optJSONArray("sheets")
                val worksheets = mutableListOf<WorksheetInfo>()
                if (sheetsArr != null) {
                    for (i in 0 until sheetsArr.length()) {
                        val props = sheetsArr.optJSONObject(i)?.optJSONObject("properties") ?: continue
                        val wsTitle = props.optString("title").trim()
                        val wsId = props.optInt("sheetId", i)
                        if (wsTitle.isNotEmpty()) {
                            worksheets.add(WorksheetInfo(sheetId = wsId, title = wsTitle))
                        }
                    }
                }
                if (worksheets.isEmpty()) {
                    Result.failure(IllegalStateException("此 Google Sheet 中找不到可讀取的工作表。"))
                } else {
                    Result.success(
                        SpreadsheetMetadata(
                            spreadsheetId = spreadsheetId,
                            title = title,
                            worksheets = worksheets
                        )
                    )
                }
            }
        } catch (_: UnknownHostException) {
            Result.failure(IllegalStateException("目前無網路連線，無法讀取 Google Sheet。"))
        } catch (_: SocketTimeoutException) {
            Result.failure(IllegalStateException("讀取 Google Sheet 逾時，請稍後再試。"))
        } catch (_: IOException) {
            Result.failure(IllegalStateException("連線 Google Sheets API 失敗，請檢查網路狀態。"))
        } catch (_: Exception) {
            Result.failure(IllegalStateException("解析 Google Sheet 資訊失敗。"))
        }
    }

    suspend fun fetchWorksheetMatrix(
        spreadsheetId: String,
        sheetTitle: String,
        accessToken: String
    ): Result<List<List<String>>> = withContext(Dispatchers.IO) {
        if (!RAW_ID_REGEX.matches(spreadsheetId)) {
            return@withContext Result.failure(IllegalArgumentException("試算表 ID 格式無效"))
        }
        val escapedSheetName = "'${sheetTitle.replace("'", "''")}'!A1:Z5000"
        val encodedRange = URLEncoder.encode(escapedSheetName, "UTF-8").replace("+", "%20")
        val url = "$SHEETS_API_BASE/$spreadsheetId/values/$encodedRange?valueRenderOption=FORMATTED_VALUE"

        try {
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .build()

            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(mapSheetsHttpError(res.code, body))
                }
                val root = JSONObject(body)
                val valuesArr = root.optJSONArray("values")
                    ?: return@withContext Result.failure(IllegalStateException("工作表「$sheetTitle」內沒有任何資料列。"))

                val matrix = mutableListOf<List<String>>()
                for (r in 0 until valuesArr.length()) {
                    val rowArr = valuesArr.optJSONArray(r) ?: continue
                    val rowCells = mutableListOf<String>()
                    for (c in 0 until rowArr.length()) {
                        rowCells.add(rowArr.optString(c, "").trim())
                    }
                    matrix.add(rowCells)
                }
                if (matrix.size < 2) {
                    Result.failure(IllegalStateException("工作表「$sheetTitle」至少需要標題列與一筆資料列。"))
                } else {
                    Result.success(matrix)
                }
            }
        } catch (_: UnknownHostException) {
            Result.failure(IllegalStateException("目前無網路連線，無法讀取工作表資料。"))
        } catch (_: SocketTimeoutException) {
            Result.failure(IllegalStateException("讀取工作表資料逾時，請稍後再試。"))
        } catch (_: IOException) {
            Result.failure(IllegalStateException("讀取工作表內容失敗，請檢查網路狀態。"))
        } catch (_: Exception) {
            Result.failure(IllegalStateException("解析工作表儲存格資料失敗。"))
        }
    }

    private fun mapSheetsHttpError(statusCode: Int, rawBody: String): Exception {
        val apiMessage = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (statusCode) {
            401 -> GoogleSheetsAuthExpiredException("Google 授權憑證已過期或失效，請重新點擊「使用 Google 帳戶登入」授權。")
            403 -> {
                if (apiMessage.contains("has not been used", ignoreCase = true) ||
                    apiMessage.contains("disabled", ignoreCase = true) ||
                    apiMessage.contains("SERVICE_DISABLED", ignoreCase = true)
                ) {
                    IllegalStateException("Google Cloud 專案尚未啟用 Google Sheets API，請至 Google Cloud Console 啟用後再試。")
                } else if (apiMessage.contains("insufficient", ignoreCase = true) ||
                    apiMessage.contains("scope", ignoreCase = true)
                ) {
                    IllegalStateException("Google 帳戶尚未授予試算表唯讀權限（spreadsheets.readonly），請登出後重新登入並勾選授權。")
                } else {
                    IllegalStateException("權限不足：目前登入的 Google 帳戶沒有檢視此私人試算表的權限，請確認檔案共用設定或切換其他 Google 帳戶。")
                }
            }
            404 -> IllegalStateException("找不到此 Google Sheet，請檢查貼上的網址或試算表 ID 是否正確。")
            429 -> IllegalStateException("Google Sheets API 請求過於頻繁，請稍候再試。")
            else -> IllegalStateException("Google Sheets API 回傳錯誤（HTTP $statusCode）${if (apiMessage.isNotBlank()) "：$apiMessage" else ""}")
        }
    }
}
