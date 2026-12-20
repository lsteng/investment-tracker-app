package com.example.data.importer

import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.model.TaiwanEtfCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class DuplicatePolicy(val labelZh: String) {
    SKIP("略過重複資料"),
    OVERWRITE("覆寫既有資料")
}

data class CsvColumnMapping(
    val dateCol: Int = 0,
    val symbolCol: Int = 1,
    val nameCol: Int = 2,
    val sharesCol: Int = 3,
    val priceCol: Int = 4,
    val feeCol: Int = 5,
    val typeCol: Int = 6,
    val noteCol: Int = 7,
    val currentPriceCol: Int = -1
)

data class CsvParsedRow(
    val rowNumber: Int,
    val rawCells: List<String>,
    val transaction: TransactionEntity?,
    val errors: List<String>,
    val isDuplicate: Boolean,
    val currentPrice: Double? = null
) {
    val isValid: Boolean get() = errors.isEmpty() && transaction != null
}

data class CsvPreviewResult(
    val sourceLabel: String,
    val headers: List<String>,
    val rawDataRows: List<List<String>>,
    val mapping: CsvColumnMapping,
    val parsedRows: List<CsvParsedRow>
) {
    val validCount: Int get() = parsedRows.count { it.isValid }
    val errorCount: Int get() = parsedRows.count { !it.isValid }
    val duplicateCount: Int get() = parsedRows.count { it.isValid && it.isDuplicate }
}

object CsvImportEngine {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val TEMPLATE_CSV_CONTENT = """
日期,代號,名稱,股數,價格,手續費,類型,備註
2026-10-06,0050,元大台灣50,25,188.5,1,買進,10月定期定額
2026-10-06,006208,富邦台50,35,109.0,1,買進,10月定期定額
2026-10-06,00878,國泰永續高股息,130,22.4,1,買進,10月定期定額
2026-11-15,00878,國泰永續高股息,1000,0.55,10,股利,2026 Q4 季配息
2026-11-20,0056,元大高股息,100,37.2,5,買進,逢低加碼
    """.trimIndent()

    val TEMPLATE_COLUMN_GUIDE = listOf(
        "日期" to "必填，格式 YYYY-MM-DD 或 YYYY/MM/DD（例如 2026-12-06）",
        "代號" to "必填，台股 ETF 代號（例如 0050、006208、00878、00919）",
        "名稱" to "選填，若留空將自動比對常見台股 ETF 名稱",
        "股數" to "買賣必填正數；股利可填領息股數或填 1 並於價格欄填總股利",
        "價格" to "必填正數，買賣為成交單價；股利為每股配息金額（或總金額）",
        "手續費" to "選填，未填視為 0（新台幣，不可為負數）",
        "類型" to "必填：買進/BUY、賣出/SELL、股利/配息/DIVIDEND",
        "備註" to "選填，自由記錄扣款批號或交易原因",
        "現價" to "選填，填寫目前參考股價（正數），匯入時自動更新持股現價以計算未實現損益"
    )

    fun normalizeGoogleSheetUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return trimmed
        // Already published CSV or export CSV
        if (trimmed.contains("output=csv", ignoreCase = true) ||
            trimmed.contains("format=csv", ignoreCase = true)
        ) {
            return trimmed
        }
        // Standard Google Sheets link: https://docs.google.com/spreadsheets/d/{ID}/edit...
        val sheetIdRegex = Regex("docs\\.google\\.com/spreadsheets/d/([a-zA-Z0-9_-]+)")
        val match = sheetIdRegex.find(trimmed)
        if (match != null) {
            val id = match.groupValues[1]
            val gidRegex = Regex("gid=([0-9]+)")
            val gid = gidRegex.find(trimmed)?.groupValues?.get(1)
            return if (gid != null) {
                "https://docs.google.com/spreadsheets/d/$id/export?format=csv&gid=$gid"
            } else {
                "https://docs.google.com/spreadsheets/d/$id/export?format=csv"
            }
        }
        return trimmed
    }

    suspend fun downloadCsvFromUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val url = normalizeGoogleSheetUrl(rawUrl)
            if (!url.startsWith("http://", ignoreCase = true) &&
                !url.startsWith("https://", ignoreCase = true)
            ) {
                return@withContext Result.failure(IllegalArgumentException("請輸入以 https:// 開頭的有效 Google Sheet 或 CSV 連結"))
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ResonTengTracker/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("下載失敗（HTTP ${response.code}），請確認試算表已設為「發布到網路（CSV）」或公開檢視")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("下載的檔案內容為空"))
                }
                if (body.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true) ||
                    body.trimStart().startsWith("<html", ignoreCase = true)
                ) {
                    return@withContext Result.failure(
                        IllegalStateException("連結回傳的是網頁而非 CSV，請在 Google 試算表選擇「檔案 → 共用 → 發布到網路」並選取 CSV 格式")
                    )
                }
                Result.success(body)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("無法連線取得 CSV：${e.localizedMessage ?: "請檢查網路狀態"}"))
        }
    }

    fun parseCsvAndPreview(
        csvText: String,
        sourceLabel: String,
        existingKeys: Set<String>,
        overrideMapping: CsvColumnMapping? = null
    ): Result<CsvPreviewResult> {
        val cleaned = csvText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("CSV 內容為空，無法解析"))
        }

        val matrix = parseCsvMatrix(cleaned)
        return parseMatrixAndPreview(
            matrix = matrix,
            sourceLabel = sourceLabel,
            existingKeys = existingKeys,
            overrideMapping = overrideMapping
        )
    }

    fun parseMatrixAndPreview(
        matrix: List<List<String>>,
        sourceLabel: String,
        existingKeys: Set<String>,
        overrideMapping: CsvColumnMapping? = null
    ): Result<CsvPreviewResult> {
        if (matrix.size < 2) {
            return Result.failure(IllegalArgumentException("資料表至少需要標題列與一筆資料列"))
        }

        val headers = matrix.first().map { it.trim() }
        val dataRows = matrix.drop(1).filter { row -> row.any { it.isNotBlank() } }
        if (dataRows.isEmpty()) {
            return Result.failure(IllegalArgumentException("標題列下方沒有可匯入的資料列"))
        }

        val mapping = overrideMapping ?: autoDetectMapping(headers)
        val parsed = evaluateRows(dataRows, mapping, existingKeys)

        return Result.success(
            CsvPreviewResult(
                sourceLabel = sourceLabel,
                headers = headers,
                rawDataRows = dataRows,
                mapping = mapping,
                parsedRows = parsed
            )
        )
    }

    fun reevaluateWithMapping(
        previous: CsvPreviewResult,
        newMapping: CsvColumnMapping,
        existingKeys: Set<String>
    ): CsvPreviewResult {
        return previous.copy(
            mapping = newMapping,
            parsedRows = evaluateRows(previous.rawDataRows, newMapping, existingKeys)
        )
    }

    private fun evaluateRows(
        dataRows: List<List<String>>,
        mapping: CsvColumnMapping,
        existingKeys: Set<String>
    ): List<CsvParsedRow> {
        val seenInBatch = mutableSetOf<String>()
        return dataRows.mapIndexed { idx, cells ->
            val rowNum = idx + 2
            val errors = mutableListOf<String>()

            fun cellAt(col: Int): String = if (col in cells.indices) cells[col].trim() else ""

            val rawDate = cellAt(mapping.dateCol)
            val normDate = normalizeDate(rawDate)
            if (normDate == null) {
                errors.add("日期格式無效（需 YYYY-MM-DD，目前為「$rawDate」）")
            }

            val symbol = cellAt(mapping.symbolCol).uppercase().replace(" ", "")
            if (symbol.isEmpty()) {
                errors.add("缺少 ETF 代號")
            }

            val rawType = cellAt(mapping.typeCol)
            val normType = normalizeType(rawType)
            if (normType == null) {
                errors.add("交易類型無效（目前為「$rawType」，請填 買進/賣出/股利）")
            }

            val rawShares = cellAt(mapping.sharesCol).replace(",", "")
            val parsedShares = rawShares.toDoubleOrNull()
            val finalShares = when {
                normType == TransactionType.DIVIDEND && rawShares.isEmpty() -> 1.0
                parsedShares == null || parsedShares <= 0.0 -> {
                    errors.add("股數須為大於 0 的數字（目前為「$rawShares」）")
                    0.0
                }
                else -> parsedShares
            }

            val rawPrice = cellAt(mapping.priceCol)
                .replace("NT$", "", ignoreCase = true)
                .replace("$", "")
                .replace(",", "")
                .trim()
            val parsedPrice = rawPrice.toDoubleOrNull()
            val finalPrice = if (parsedPrice == null || parsedPrice <= 0.0) {
                errors.add("價格須為大於 0 的數字（目前為「$rawPrice」）")
                0.0
            } else {
                parsedPrice
            }

            val rawCurrentPrice = if (mapping.currentPriceCol >= 0) {
                cellAt(mapping.currentPriceCol)
                    .replace("NT$", "", ignoreCase = true)
                    .replace("$", "")
                    .replace(",", "")
                    .trim()
            } else {
                ""
            }
            val parsedCurrentPrice = rawCurrentPrice.toDoubleOrNull()?.takeIf { it > 0.0 }

            val rawFee = cellAt(mapping.feeCol)
                .replace("NT$", "", ignoreCase = true)
                .replace("$", "")
                .replace(",", "")
                .trim()
            val finalFee = if (rawFee.isEmpty()) {
                0.0
            } else {
                val f = rawFee.toDoubleOrNull()
                if (f == null || f < 0.0) {
                    errors.add("手續費須為大於等於 0 的數字（目前為「$rawFee」）")
                    0.0
                } else f
            }

            val rawName = cellAt(mapping.nameCol)
            val finalName = rawName.ifBlank {
                TaiwanEtfCatalog.findBySymbol(symbol)?.name ?: symbol
            }
            val note = cellAt(mapping.noteCol)

            if (errors.isEmpty() && normDate != null && normType != null) {
                val tx = TransactionEntity(
                    symbol = symbol,
                    name = finalName,
                    type = normType,
                    date = normDate,
                    shares = finalShares,
                    price = finalPrice,
                    fee = finalFee,
                    note = note,
                    isSample = false
                )
                val key = tx.duplicateKey()
                val isDup = existingKeys.contains(key) || !seenInBatch.add(key)
                CsvParsedRow(
                    rowNumber = rowNum,
                    rawCells = cells,
                    transaction = tx,
                    errors = emptyList(),
                    isDuplicate = isDup,
                    currentPrice = parsedCurrentPrice
                )
            } else {
                CsvParsedRow(
                    rowNumber = rowNum,
                    rawCells = cells,
                    transaction = null,
                    errors = errors,
                    isDuplicate = false,
                    currentPrice = parsedCurrentPrice
                )
            }
        }
    }

    private fun autoDetectMapping(headers: List<String>): CsvColumnMapping {
        fun findOptionalCol(
            keywords: List<String>,
            excludeCols: Set<Int> = emptySet()
        ): Int {
            return headers.indices.firstOrNull { idx ->
                if (idx in excludeCols) return@firstOrNull false
                val normalized = headers[idx].trim().lowercase().replace("_", " ")
                keywords.any { k -> normalized.contains(k) }
            } ?: -1
        }

        fun findCol(
            keywords: List<String>,
            fallback: Int,
            excludeCols: Set<Int> = emptySet()
        ): Int {
            val found = findOptionalCol(keywords, excludeCols)
            if (found >= 0) return found
            val safeFallback = fallback.coerceAtMost((headers.size - 1).coerceAtLeast(0))
            return if (safeFallback !in excludeCols) {
                safeFallback
            } else {
                headers.indices.firstOrNull { it !in excludeCols } ?: safeFallback
            }
        }

        // Detect optional current price column FIRST so keywords like "price" never steal it,
        // while cost/transaction price headers ("價格", "成本價", "成交價") do not match current price keywords.
        val currentPriceCol = findOptionalCol(
            keywords = listOf("現價", "目前股價", "current price", "market price")
        )
        val excludeCurrentPrice = if (currentPriceCol >= 0) setOf(currentPriceCol) else emptySet()

        val noteCol = if (headers.size > 7) {
            val matchedNote = findOptionalCol(listOf("備註", "note", "memo"), excludeCurrentPrice)
            when {
                matchedNote >= 0 -> matchedNote
                7 !in excludeCurrentPrice -> 7
                else -> -1
            }
        } else {
            -1
        }

        return CsvColumnMapping(
            dateCol = findCol(listOf("日期", "date", "時間"), 0, excludeCurrentPrice),
            symbolCol = findCol(listOf("代號", "代碼", "symbol", "ticker", "etf"), 1, excludeCurrentPrice),
            nameCol = findCol(listOf("名稱", "標的", "name"), 2, excludeCurrentPrice),
            sharesCol = findCol(listOf("股數", "數量", "shares", "qty", "quantity"), 3, excludeCurrentPrice),
            priceCol = findCol(listOf("價格", "成本價", "成交價", "單價", "股利金額", "price"), 4, excludeCurrentPrice),
            feeCol = findCol(listOf("手續費", "費用", "fee"), 5, excludeCurrentPrice),
            typeCol = findCol(listOf("類型", "買賣", "類別", "type", "action"), 6, excludeCurrentPrice),
            noteCol = noteCol,
            currentPriceCol = currentPriceCol
        )
    }

    private fun normalizeDate(raw: String): String? {
        val cleaned = raw.trim().replace("/", "-").replace(".", "-")
        val parts = cleaned.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (y !in 2000..2100 || m !in 1..12 || d !in 1..31) return null
        return "%04d-%02d-%02d".format(java.util.Locale.US, y, m, d)
    }

    private fun normalizeType(raw: String): String? {
        val t = raw.trim().uppercase()
        return when {
            t in listOf("BUY", "B", "買進", "買入", "買", "申購", "定期定額") -> TransactionType.BUY
            t in listOf("SELL", "S", "賣出", "賣", "贖回") -> TransactionType.SELL
            t in listOf("DIVIDEND", "DIV", "股利", "配息", "現金股利", "息") -> TransactionType.DIVIDEND
            else -> null
        }
    }

    private fun parseCsvMatrix(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                    }
                    '\r' -> {
                        if (i + 1 < content.length && content[i + 1] == '\n') i++
                        currentRow.add(cell.toString())
                        cell.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
