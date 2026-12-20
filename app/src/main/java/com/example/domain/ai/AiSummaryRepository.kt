package com.example.domain.ai

import com.example.data.local.DcaAllocationEntity
import com.example.data.local.DcaRecordEntity
import com.example.data.preferences.UserSettings
import com.example.data.security.SecureApiKeyStorage
import com.example.domain.model.PortfolioSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

data class AiPortfolioEvaluation(
    val modelUsed: String,
    val generatedAtLabel: String,
    val headline: String,
    val allocationObservations: List<String>,
    val riskReminders: List<String>,
    val disciplineReview: List<String>,
    val nextMonthChecklist: List<String>,
    val disclaimer: String = MANDATORY_DISCLAIMER
) {
    companion object {
        const val MANDATORY_DISCLAIMER =
            "僅供個人紀錄與教育參考，非投資建議。本摘要由您個人設定的 Gemini API Key 產生，不構成任何證券買賣邀約或獲利保證，投資決策請依個人財務目標與風險承受度審慎評估。"
    }
}

sealed class AiEvaluationException(message: String) : Exception(message)
class MissingApiKeyException : AiEvaluationException("尚未設定 Gemini API Key，請先到設定填入後才能使用 AI 評估摘要。")
class InvalidApiKeyException(detail: String) : AiEvaluationException(detail)
class QuotaExceededAiException(detail: String) : AiEvaluationException(detail)
class NetworkAiException(detail: String) : AiEvaluationException(detail)
class ParseAiException(detail: String) : AiEvaluationException(detail)

interface AiSummaryRepository {
    suspend fun generateEvaluation(
        portfolio: PortfolioSummary,
        allocations: List<DcaAllocationEntity>,
        dcaRecords: List<DcaRecordEntity>,
        settings: UserSettings
    ): AiPortfolioEvaluation
}

/**
 * BYOK (Bring Your Own Key) Gemini REST client.
 * - Uses only the user's locally stored API key from [SecureApiKeyStorage].
 * - Sends the key exclusively via the `x-goog-api-key` HTTPS header directly to
 *   Google's official Gemini API endpoint (`generativelanguage.googleapis.com`).
 * - Never logs the API key and never fabricates rule-based or mock AI output.
 */
class ByokGeminiAiSummaryRepository(
    private val keyStorage: SecureApiKeyStorage
) : AiSummaryRepository {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun generateEvaluation(
        portfolio: PortfolioSummary,
        allocations: List<DcaAllocationEntity>,
        dcaRecords: List<DcaRecordEntity>,
        settings: UserSettings
    ): AiPortfolioEvaluation = withContext(Dispatchers.IO) {
        val apiKey = keyStorage.getApiKey()
            ?: throw MissingApiKeyException()

        val prompt = buildPortfolioPrompt(portfolio, allocations, dcaRecords, settings)
        val payloadJson = buildRequestPayload(prompt)

        var lastTransientError: AiEvaluationException? = null
        for (model in MODEL_FALLBACK_ORDER) {
            try {
                return@withContext callGeminiModel(model, apiKey, payloadJson)
            } catch (e: QuotaExceededAiException) {
                lastTransientError = e
            } catch (e: NetworkAiException) {
                // Only fall back to lighter model on server overload/timeout, not offline DNS failure
                if (e.message?.contains("暫時忙碌") == true || e.message?.contains("逾時") == true) {
                    lastTransientError = e
                } else {
                    throw e
                }
            }
        }
        throw lastTransientError ?: NetworkAiException("目前無法取得 Gemini 回應，請稍後再試。")
    }

    private fun callGeminiModel(
        modelName: String,
        apiKey: String,
        payloadJson: String
    ): AiPortfolioEvaluation {
        val endpoint = "$GEMINI_BASE_URL/models/$modelName:generateContent"
        val request = Request.Builder()
            .url(endpoint)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json; charset=utf-8")
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (_: UnknownHostException) {
            throw NetworkAiException("目前無網路連線，無法呼叫 Gemini API（您的本機持股、月投入與匯入功能仍可離線正常使用）。")
        } catch (_: SocketTimeoutException) {
            throw NetworkAiException("連線 Gemini API 逾時，請稍後重試。")
        } catch (_: IOException) {
            throw NetworkAiException("無法連線至 Gemini 伺服器，請檢查網路環境後再試。")
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val apiErrorMsg = extractErrorMessage(rawBody)
                when (res.code) {
                    400 -> {
                        if (apiErrorMsg.contains("API_KEY_INVALID", ignoreCase = true) ||
                            apiErrorMsg.contains("API key not valid", ignoreCase = true)
                        ) {
                            throw InvalidApiKeyException("Gemini API Key 無效，請前往「設定」確認是否複製完整或已過期。")
                        }
                        throw InvalidApiKeyException("請求遭 Gemini API 拒絕（HTTP 400）：${apiErrorMsg.ifBlank { "請檢查 API Key 狀態" }}")
                    }
                    401, 403 -> throw InvalidApiKeyException("Gemini API Key 驗證失敗或權限不足（HTTP ${res.code}），請至「設定」確認您的 Key 是否有效並已啟用 Generative Language API。")
                    404 -> {
                        if (apiErrorMsg.contains("model", ignoreCase = true)) {
                            throw NetworkAiException("目前使用的 Gemini 模型已停用，請更新 App 版本")
                        }
                        throw NetworkAiException("呼叫 Gemini API 失敗（HTTP 404）${if (apiErrorMsg.isNotBlank()) "：$apiErrorMsg" else ""}")
                    }
                    429 -> throw QuotaExceededAiException("您的 Gemini API Key 已達請求頻率或免費額度上限（HTTP 429），請稍後再試。")
                    500, 502, 503, 504 -> throw NetworkAiException("Gemini 服務暫時忙碌（HTTP ${res.code}），請稍後再試。")
                    else -> throw NetworkAiException("呼叫 Gemini API 失敗（HTTP ${res.code}）${if (apiErrorMsg.isNotBlank()) "：$apiErrorMsg" else ""}")
                }
            }

            return parseSuccessResponse(modelName, rawBody)
        }
    }

    private fun parseSuccessResponse(modelName: String, rawBody: String): AiPortfolioEvaluation {
        try {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates")
                ?: throw ParseAiException("Gemini 未回傳候選內容，請稍後再試。")
            if (candidates.length() == 0) {
                throw ParseAiException("Gemini 回傳內容為空，請稍後再試。")
            }
            val firstCandidate = candidates.getJSONObject(0)
            val content = firstCandidate.optJSONObject("content")
                ?: throw ParseAiException("無法解析 Gemini 回應結構。")
            val parts = content.optJSONArray("parts")
                ?: throw ParseAiException("無法解析 Gemini 文字內容。")
            val textBuilder = StringBuilder()
            for (i in 0 until parts.length()) {
                val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                textBuilder.append(partText)
            }
            val jsonText = textBuilder.toString().trim()
            if (jsonText.isBlank()) {
                throw ParseAiException("Gemini 回傳了空白摘要，請再試一次。")
            }

            val parsed = JSONObject(jsonText)
            val headline = parsed.optString("headline").trim()
                .ifBlank { "已完成投資組合配置與定期定額紀律評估。" }
            val allocation = parsed.optStringList("allocationObservations")
            val risks = parsed.optStringList("riskReminders")
            val discipline = parsed.optStringList("disciplineReview")
            val checklist = parsed.optStringList("nextMonthChecklist")

            if (allocation.isEmpty() && risks.isEmpty() && discipline.isEmpty() && checklist.isEmpty()) {
                throw ParseAiException("Gemini 回傳的摘要欄位不完整，請點擊重新產生。")
            }

            val timeLabel = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN).format(Date())
            return AiPortfolioEvaluation(
                modelUsed = modelName,
                generatedAtLabel = timeLabel,
                headline = headline,
                allocationObservations = allocation,
                riskReminders = risks,
                disciplineReview = discipline,
                nextMonthChecklist = checklist
            )
        } catch (e: AiEvaluationException) {
            throw e
        } catch (_: Exception) {
            throw ParseAiException("解析 Gemini 回應格式失敗，請再試一次。")
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i).trim()
            if (item.isNotEmpty()) list.add(item)
        }
        return list
    }

    private fun extractErrorMessage(rawBody: String): String {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildRequestPayload(userPrompt: String): String {
        val systemInstruction = JSONObject().apply {
            put(
                "parts",
                JSONArray().put(
                    JSONObject().put(
                        "text",
                        """
                        你是台灣 ETF 與定期定額投資紀錄分析助理，請一律使用「繁體中文（台灣用語）」回應。
                        請嚴格遵守以下合規原則：
                        1. 僅做客觀的資產配置結構觀察、集中度與重疊度風險提醒、定期定額紀律檢視（僅在已設定真實月投入計畫時評論）與下月紀錄／檢視行動清單。
                        2. 絕對不得保證獲利、預測漲跌，也絕對不得直接指示買進或賣出任何特定股票或 ETF 代號。
                        3. 語氣沉穩專業、簡明易讀，每個項目 1～2 句話。
                        4. 台灣股市慣例為紅漲綠跌，引用金額請使用新台幣（NT$）。
                        5. 若使用者尚未設定月投入計畫，絕對不要臆測目標金額或評論定期定額達成率，僅簡要提示尚未設定月投入計畫即可。
                        """.trimIndent()
                    )
                )
            )
        }

        val responseSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("headline", JSONObject().put("type", "STRING").put("description", "一句話總結目前投資組合現況（僅在已設定月投入計畫時才提及定期定額狀態）"))
                    put(
                        "allocationObservations",
                        JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
                            .put("description", "2至4點配置觀察（依實際分類比重、前大持股、現價市值、損益與股利）")
                    )
                    put(
                        "riskReminders",
                        JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
                            .put("description", "2至4點風險提醒（集中度、HHI、ETF成分股重疊、參考現價提醒）")
                    )
                    put(
                        "disciplineReview",
                        JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
                            .put("description", "1至3點定期定額紀律檢視；若尚未設定月投入計畫，僅提供1點提示尚未設定月投入計畫，不得評論達成率")
                    )
                    put(
                        "nextMonthChecklist",
                        JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
                            .put("description", "3至4點具體可執行的下月追蹤與檢視清單（不可包含買賣指令）")
                    )
                }
            )
            put(
                "required",
                JSONArray(listOf("headline", "allocationObservations", "riskReminders", "disciplineReview", "nextMonthChecklist"))
            )
        }

        val generationConfig = JSONObject().apply {
            put("temperature", 0.3)
            put("maxOutputTokens", 2048)
            put("responseMimeType", "application/json")
            put("responseSchema", responseSchema)
        }

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            }
        )

        return JSONObject().apply {
            put("systemInstruction", systemInstruction)
            put("contents", contents)
            put("generationConfig", generationConfig)
        }.toString()
    }

    private fun buildPortfolioPrompt(
        portfolio: PortfolioSummary,
        allocations: List<DcaAllocationEntity>,
        dcaRecords: List<DcaRecordEntity>,
        settings: UserSettings
    ): String {
        val nf = NumberFormat.getNumberInstance(Locale.TAIWAN)
        val realDcaRecords = dcaRecords.filter { !it.isSample }
        val hasRealPlan = portfolio.hasDcaPlan && portfolio.monthlyTargetAmount > 0.0

        val holdingsLines = if (portfolio.holdings.isEmpty()) {
            "（目前尚未建立任何持股部位）"
        } else {
            portfolio.holdings.joinToString("\n") { h ->
                val pnlSign = if (h.unrealizedPnl >= 0.0) "+" else ""
                val displayCategory = if (h.category.isBlank() || h.category == "其他") "未分類" else h.category
                "- ${h.symbol} ${h.name}（$displayCategory）：權重 ${"%.1f%%".format(Locale.US, h.weightPercent)}，" +
                    "持有 ${"%.2f".format(Locale.US, h.shares)} 股，平均成本 ${"%.2f".format(Locale.US, h.averageCost)}，" +
                    "參考現價 ${"%.2f".format(Locale.US, h.manualPrice)}，投入成本 NT$${nf.format(h.totalCost.roundToLong())}，" +
                    "現價市值 NT$${nf.format(h.marketValue.roundToLong())}，" +
                    "未實現損益 ${pnlSign}NT$${nf.format(h.unrealizedPnl.roundToLong())}（報酬率 ${"%+.2f%%".format(Locale.US, h.returnRate)}），" +
                    "累計股利 NT$${nf.format(h.totalDividends.roundToLong())}"
            }
        }

        val categorySummaryLine = when {
            portfolio.categoryBreakdown.isEmpty() -> "尚無持股分類資料"
            else -> portfolio.categoryBreakdown.joinToString("、") { (cat, pct) ->
                "$cat ${"%.1f%%".format(Locale.US, pct)}"
            }
        }

        val dcaSection = if (!hasRealPlan && realDcaRecords.isEmpty()) {
            """
            【月投入（定期定額）計畫與進度】
            - 狀態：使用者尚未設定月投入計畫，亦無歷月定期定額紀錄。
            - 處理原則：請勿評論定期定額紀律或臆測目標金額，於 disciplineReview 僅以 1 點提示「目前尚未設定月投入計畫，可依需求至『月投入』分頁建立目標金額與分配比例」。
            """.trimIndent()
        } else {
            val completionPct = if (hasRealPlan) {
                portfolio.currentMonthInvested / portfolio.monthlyTargetAmount * 100.0
            } else 0.0
            val allocLines = if (allocations.isEmpty()) {
                "（尚未設定月投入分配比例）"
            } else {
                allocations.joinToString("、") { "${it.symbol} ${it.name} ${"%.1f%%".format(Locale.US, it.percentage)}" }
            }
            val recentDcaLines = if (realDcaRecords.isEmpty()) {
                "（尚無歷月定期定額完成紀錄）"
            } else {
                realDcaRecords.take(6).joinToString("\n") { r ->
                    "- ${r.yearMonth}：實投 NT$${nf.format(r.investedAmount.roundToLong())} / 目標 NT$${nf.format(r.targetAmount.roundToLong())}"
                }
            }
            val planStatusLines = if (hasRealPlan) {
                """
                - 當前月份：${portfolio.currentYearMonth}
                - 每月目標金額：NT$${nf.format(portfolio.monthlyTargetAmount.roundToLong())}（每月 ${settings.dcaDayOfMonth} 號扣款）
                - 本月已投入（已排除期初持股匯入）：NT$${nf.format(portfolio.currentMonthInvested.roundToLong())}（達成率 ${"%.1f%%".format(Locale.US, completionPct)}）
                - 計畫分配比例：$allocLines
                - 本地提醒狀態：${if (settings.reminderEnabled) "已開啟（每月 ${settings.reminderDay} 號 ${"%02d:%02d".format(settings.reminderHour, settings.reminderMinute)}）" else "未開啟"}
                """.trimIndent()
            } else {
                "- 狀態：目前尚未設定有效的每月目標金額，僅列出既有歷月紀錄。"
            }
            """
            【月投入（定期定額）計畫與進度】
            $planStatusLines

            【近期歷月定期定額紀錄】
            $recentDcaLines
            """.trimIndent()
        }

        val totalPnlSign = if (portfolio.totalUnrealizedPnl >= 0.0) "+" else ""
        return """
            請根據以下台灣投資人的 ETF 投資組合紀錄，產生結構化的繁體中文評估摘要：

            【總體資產概況（市值與未實現損益皆以各標的目前參考現價計算）】
            - 是否包含範例資料：${if (portfolio.hasSampleData) "是（請於風險提醒中溫和提示可切換為個人真實紀錄）" else "否"}
            - 總市值（依現價計算）：NT$${nf.format(portfolio.totalMarketValue.roundToLong())}
            - 總投入成本：NT$${nf.format(portfolio.totalCost.roundToLong())}
            - 未實現損益（現價市值 − 總成本）：${totalPnlSign}NT$${nf.format(portfolio.totalUnrealizedPnl.roundToLong())}（報酬率 ${"%+.2f%%".format(Locale.US, portfolio.totalReturnRate)}）
            - 累計已領現金股利：NT$${nf.format(portfolio.totalDividends.roundToLong())}
            - 類型比重：$categorySummaryLine
            - 集中度指標 HHI：${portfolio.hhiConcentration.toInt()}（最大單一持股 ${portfolio.topHoldingSymbol} 占 ${"%.1f%%".format(Locale.US, portfolio.topHoldingWeight)}）

            【個別持股明細】
            $holdingsLines

            $dcaSection
        """.trimIndent()
    }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
        private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val MODEL_FALLBACK_ORDER = listOf(
            DEFAULT_GEMINI_MODEL
        )
    }
}
