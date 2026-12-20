package com.example.data

import com.example.data.importer.CsvParsedRow
import com.example.data.importer.DuplicatePolicy
import com.example.data.local.AppDatabase
import com.example.data.local.DcaAllocationEntity
import com.example.data.local.DcaRecordEntity
import com.example.data.local.EtfHoldingEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.domain.model.TaiwanEtfCatalog
import com.example.domain.model.todayIsoDateString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor

data class ImportExecutionSummary(
    val importedCount: Int,
    val overwrittenCount: Int,
    val skippedDuplicateCount: Int,
    val skippedErrorCount: Int,
    val updatedPriceCount: Int = 0
)

class InvestmentRepository(
    private val database: AppDatabase,
    private val preferences: PreferencesRepository
) {
    private val holdingDao = database.holdingDao()
    private val transactionDao = database.transactionDao()
    private val dcaDao = database.dcaDao()

    val holdingsFlow: Flow<List<EtfHoldingEntity>> = holdingDao.observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val dcaAllocationsFlow: Flow<List<DcaAllocationEntity>> = dcaDao.observeAllocations()
    val dcaRecordsFlow: Flow<List<DcaRecordEntity>> = dcaDao.observeRecords().map { records ->
        records.filter { !it.isSample }
    }
    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    suspend fun ensureInitialSampleData() {
        val settings = preferences.getSettingsOnce()
        if (!settings.hasInitializedSampleData) {
            seedSamplePortfolio()
            preferences.markSampleInitialized(bannerVisible = true)
        }
        cleanupLegacySampleDcaData()
    }

    /**
     * Migrates/cleans up legacy seeded sample DCA records and sample 5-ETF allocations
     * on upgraded devices when the user has not explicitly configured their own DCA plan.
     * Never deletes any real user holdings, transactions, or user-saved DCA plans.
     */
    suspend fun cleanupLegacySampleDcaData() {
        dcaDao.deleteSampleRecords()
        val settings = preferences.getSettingsOnce()
        if (!settings.hasDcaPlan) {
            val currentAllocs = dcaDao.getAllocationsOnce()
            if (isLegacySeededAllocations(currentAllocs)) {
                dcaDao.clearAllocations()
            }
        }
    }

    private fun isLegacySeededAllocations(allocs: List<DcaAllocationEntity>): Boolean {
        if (allocs.isEmpty()) return false
        val legacySignature = mapOf(
            "0050" to 30.0,
            "006208" to 25.0,
            "00878" to 20.0,
            "0056" to 15.0,
            "00919" to 10.0
        )
        return allocs.size == legacySignature.size &&
            allocs.all { legacySignature[it.symbol.uppercase()] == it.percentage }
    }

    suspend fun seedSamplePortfolio() {
        val now = System.currentTimeMillis()
        val sampleHoldings = listOf(
            EtfHoldingEntity("0050", "元大台灣50", "市值型", 196.5, now, isSample = true, note = "範例資料：台股大盤核心配置"),
            EtfHoldingEntity("006208", "富邦台50", "市值型", 114.2, now, isSample = true, note = "範例資料：低費用市值型核心"),
            EtfHoldingEntity("0056", "元大高股息", "高股息", 37.8, now, isSample = true, note = "範例資料：老牌季配高股息"),
            EtfHoldingEntity("00878", "國泰永續高股息", "高股息", 22.9, now, isSample = true, note = "範例資料：ESG 穩健現金流"),
            EtfHoldingEntity("00919", "群益台灣精選高息", "高股息", 24.1, now, isSample = true, note = "範例資料：高息動能衛星配置")
        )
        holdingDao.upsertAll(sampleHoldings)

        val cal = Calendar.getInstance()
        val ymFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthsBack = (5 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            ymFmt.format(c.time)
        }
        val m5 = monthsBack[0]
        val m4 = monthsBack[1]
        val m3 = monthsBack[2]
        val m2 = monthsBack[3]
        val m1 = monthsBack[4]
        val m0 = monthsBack[5] // current month

        val sampleTxs = listOf(
            // Initial positions & 5 months of steady DCA
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m5-06", shares = 100.0, price = 174.0, fee = 24.0, note = "範例資料：初始建倉", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m5-06", shares = 150.0, price = 101.5, fee = 21.0, note = "範例資料：初始建倉", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.BUY, date = "$m5-06", shares = 500.0, price = 38.4, fee = 27.0, note = "範例資料：高股息部位", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.BUY, date = "$m5-06", shares = 1000.0, price = 21.8, fee = 31.0, note = "範例資料：高股息部位", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.BUY, date = "$m5-06", shares = 600.0, price = 24.6, fee = 21.0, note = "範例資料：高息部位", isSample = true),

            // Month -4 DCA
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m4-06", shares = 25.0, price = 179.5, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m4-06", shares = 35.0, price = 105.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.BUY, date = "$m4-06", shares = 140.0, price = 22.1, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.BUY, date = "$m4-06", shares = 60.0, price = 37.9, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.BUY, date = "$m4-06", shares = 65.0, price = 24.2, fee = 1.0, note = "範例資料：定期定額", isSample = true),

            // Month -3 DCA + Dividend
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m3-06", shares = 24.0, price = 185.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m3-06", shares = 35.0, price = 108.2, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.BUY, date = "$m3-06", shares = 135.0, price = 22.3, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.BUY, date = "$m3-06", shares = 60.0, price = 37.5, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.BUY, date = "$m3-06", shares = 65.0, price = 23.9, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.DIVIDEND, date = "$m3-18", shares = 1140.0, price = 0.55, fee = 10.0, note = "範例資料：季度現金股利", isSample = true),

            // Month -2 DCA + Dividend
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m2-06", shares = 24.0, price = 188.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m2-06", shares = 34.0, price = 110.5, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.BUY, date = "$m2-06", shares = 132.0, price = 22.6, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.BUY, date = "$m2-06", shares = 60.0, price = 37.6, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.BUY, date = "$m2-06", shares = 62.0, price = 24.3, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.DIVIDEND, date = "$m2-22", shares = 620.0, price = 1.07, fee = 10.0, note = "範例資料：季度現金股利", isSample = true),

            // Month -1 DCA + Dividend
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m1-06", shares = 23.0, price = 192.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m1-06", shares = 34.0, price = 112.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00878", name = "國泰永續高股息", type = TransactionType.BUY, date = "$m1-06", shares = 130.0, price = 22.7, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "0056", name = "元大高股息", type = TransactionType.BUY, date = "$m1-06", shares = 60.0, price = 37.4, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.BUY, date = "$m1-06", shares = 63.0, price = 24.0, fee = 1.0, note = "範例資料：定期定額", isSample = true),
            TransactionEntity(symbol = "00919", name = "群益台灣精選高息", type = TransactionType.DIVIDEND, date = "$m1-20", shares = 792.0, price = 0.72, fee = 10.0, note = "範例資料：季度現金股利", isSample = true),

            // Current month partial buy (so user sees active progress and can also tap 1-click DCA)
            TransactionEntity(symbol = "0050", name = "元大台灣50", type = TransactionType.BUY, date = "$m0-06", shares = 25.0, price = 195.0, fee = 1.0, note = "範例資料：本月首批投入", isSample = true),
            TransactionEntity(symbol = "006208", name = "富邦台50", type = TransactionType.BUY, date = "$m0-06", shares = 30.0, price = 113.5, fee = 1.0, note = "範例資料：本月首批投入", isSample = true)
        )
        transactionDao.insertAll(sampleTxs)
        // Do NOT seed sample DCA plan allocations or sample monthly records as real user plans.
        preferences.setSampleBannerVisible(true)
    }

    suspend fun clearAllSampleData() {
        transactionDao.deleteSampleTransactions()
        holdingDao.deleteSampleHoldings()
        dcaDao.deleteSampleRecords()
        val settings = preferences.getSettingsOnce()
        if (!settings.hasDcaPlan) {
            val currentAllocs = dcaDao.getAllocationsOnce()
            if (isLegacySeededAllocations(currentAllocs)) {
                dcaDao.clearAllocations()
            }
        }
        preferences.setSampleBannerVisible(false)
    }

    suspend fun clearAllData() {
        transactionDao.deleteAll()
        holdingDao.deleteAll()
        dcaDao.clearRecords()
        dcaDao.clearAllocations()
        preferences.clearDcaPlanConfig()
        preferences.setSampleBannerVisible(false)
    }

    suspend fun upsertHolding(
        symbol: String,
        name: String,
        category: String,
        manualPrice: Double,
        note: String
    ) {
        val normSymbol = symbol.trim().uppercase()
        holdingDao.upsert(
            EtfHoldingEntity(
                symbol = normSymbol,
                name = name.trim().ifBlank { TaiwanEtfCatalog.findBySymbol(normSymbol)?.name ?: normSymbol },
                category = category,
                manualPrice = manualPrice,
                priceUpdatedAt = System.currentTimeMillis(),
                isSample = false,
                note = note.trim()
            )
        )
    }

    suspend fun updateHoldingPrice(symbol: String, newPrice: Double) {
        holdingDao.updatePrice(symbol.trim().uppercase(), newPrice, System.currentTimeMillis())
    }

    suspend fun deleteHoldingAndTransactions(symbol: String) {
        val norm = symbol.trim().uppercase()
        transactionDao.deleteBySymbol(norm)
        holdingDao.deleteBySymbol(norm)
    }

    suspend fun saveTransaction(
        tx: TransactionEntity,
        importedCurrentPrice: Double? = null
    ): TransactionEntity {
        val normSymbol = tx.symbol.trim().uppercase()
        val known = TaiwanEtfCatalog.findBySymbol(normSymbol)
        val normName = tx.name.trim().ifBlank { known?.name ?: normSymbol }
        val normalized = tx.copy(
            symbol = normSymbol,
            name = normName,
            isSample = false
        )

        val validCurrentPrice = importedCurrentPrice?.takeIf { it > 0.0 }
        val existingHolding = holdingDao.getBySymbol(normSymbol)
        if (existingHolding == null) {
            val initialPrice = when {
                validCurrentPrice != null -> validCurrentPrice
                normalized.type != TransactionType.DIVIDEND && normalized.price > 0 -> normalized.price
                else -> known?.defaultPrice ?: 0.0
            }
            holdingDao.upsert(
                EtfHoldingEntity(
                    symbol = normSymbol,
                    name = normName,
                    category = known?.category ?: "其他",
                    manualPrice = initialPrice,
                    priceUpdatedAt = System.currentTimeMillis(),
                    isSample = false
                )
            )
        } else if (validCurrentPrice != null) {
            holdingDao.updatePrice(normSymbol, validCurrentPrice, System.currentTimeMillis())
        }

        return if (normalized.id == 0L) {
            val insertedId = transactionDao.insert(normalized)
            normalized.copy(id = insertedId)
        } else {
            transactionDao.update(normalized)
            normalized
        }
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun saveDcaPlan(
        monthlyTarget: Double,
        dayOfMonth: Int,
        allocations: List<DcaAllocationEntity>
    ) {
        preferences.updateDcaPlanConfig(monthlyTarget, dayOfMonth)
        dcaDao.clearAllocations()
        dcaDao.upsertAllocations(allocations.filter { it.percentage > 0.0 })
    }

    suspend fun executeMonthlyDcaPlan(
        yearMonth: String,
        targetAmount: Double,
        allocations: List<DcaAllocationEntity>,
        note: String = "月投入計畫一鍵執行"
    ): Int {
        val today = todayIsoDateString()
        val execDate = if (today.startsWith(yearMonth)) today else "$yearMonth-06"
        val existingHoldings = holdingDao.getAllOnce().associateBy { it.symbol.uppercase() }
        var createdCount = 0
        var actualInvested = 0.0

        for (alloc in allocations.filter { it.percentage > 0.0 }) {
            val budget = targetAmount * (alloc.percentage / 100.0)
            if (budget <= 0.0) continue

            val symbol = alloc.symbol.trim().uppercase()
            val holding = existingHoldings[symbol]
            val known = TaiwanEtfCatalog.findBySymbol(symbol)
            val price = holding?.manualPrice?.takeIf { it > 0.0 }
                ?: known?.defaultPrice
                ?: 50.0

            val shares = floor(budget / price).coerceAtLeast(1.0)
            val fee = 1.0 // Taiwan broker odd-lot / DCA typical NT$1 fee
            val txCost = shares * price + fee
            actualInvested += txCost

            saveTransaction(
                TransactionEntity(
                    symbol = symbol,
                    name = alloc.name.ifBlank { holding?.name ?: known?.name ?: symbol },
                    type = TransactionType.BUY,
                    date = execDate,
                    shares = shares,
                    price = price,
                    fee = fee,
                    note = "$note（目標 ${alloc.percentage.toInt()}%）",
                    isSample = false
                )
            )
            createdCount++
        }

        dcaDao.upsertRecord(
            DcaRecordEntity(
                yearMonth = yearMonth,
                targetAmount = targetAmount,
                investedAmount = actualInvested,
                executedDate = execDate,
                note = note,
                isSample = false
            )
        )
        return createdCount
    }

    suspend fun deleteDcaRecord(yearMonth: String) {
        dcaDao.deleteRecord(yearMonth)
    }

    suspend fun getExistingTransactionKeys(): Set<String> {
        return transactionDao.getAllOnce().map { it.duplicateKey() }.toSet()
    }

    private data class ImportedPriceUpdate(
        val symbol: String,
        val name: String,
        val currentPrice: Double,
        val date: String,
        val rowNumber: Int,
        val isBuy: Boolean
    )

    suspend fun executeCsvImport(
        rows: List<CsvParsedRow>,
        duplicatePolicy: DuplicatePolicy
    ): ImportExecutionSummary {
        val existingList = transactionDao.getAllOnce()
        val existingByKey = existingList.associateBy { it.duplicateKey() }.toMutableMap()
        val latestCurrentPriceBySymbol = mutableMapOf<String, ImportedPriceUpdate>()
        var imported = 0
        var overwritten = 0
        var skippedDup = 0
        var skippedErr = 0

        for (row in rows) {
            val tx = row.transaction
            if (!row.isValid || tx == null) {
                skippedErr++
                continue
            }

            val normSymbol = tx.symbol.trim().uppercase()
            val validCurrentPrice = row.currentPrice?.takeIf { it > 0.0 }
            if (validCurrentPrice != null) {
                val isBuy = tx.type.equals(TransactionType.BUY, ignoreCase = true)
                val candidate = ImportedPriceUpdate(
                    symbol = normSymbol,
                    name = tx.name,
                    currentPrice = validCurrentPrice,
                    date = tx.date,
                    rowNumber = row.rowNumber,
                    isBuy = isBuy
                )
                val prev = latestCurrentPriceBySymbol[normSymbol]
                val shouldReplace = when {
                    prev == null -> true
                    candidate.isBuy && !prev.isBuy -> true
                    !candidate.isBuy && prev.isBuy -> false
                    candidate.date != prev.date -> candidate.date > prev.date
                    else -> candidate.rowNumber > prev.rowNumber
                }
                if (shouldReplace) {
                    latestCurrentPriceBySymbol[normSymbol] = candidate
                }
            }

            val key = tx.duplicateKey()
            val existing = existingByKey[key]
            if (existing != null) {
                when (duplicatePolicy) {
                    DuplicatePolicy.SKIP -> {
                        skippedDup++
                    }
                    DuplicatePolicy.OVERWRITE -> {
                        val saved = saveTransaction(tx.copy(id = existing.id, isSample = false))
                        existingByKey[key] = saved
                        overwritten++
                    }
                }
            } else if (row.isDuplicate && duplicatePolicy == DuplicatePolicy.SKIP) {
                skippedDup++
            } else {
                val saved = saveTransaction(tx.copy(id = 0L, isSample = false))
                existingByKey[key] = saved
                imported++
            }
        }

        // Apply latest positive currentPrice per symbol (even when transactions were skipped as duplicates)
        // without creating duplicate holding rows.
        var updatedPriceCount = 0
        val now = System.currentTimeMillis()
        for (update in latestCurrentPriceBySymbol.values) {
            val existingHolding = holdingDao.getBySymbol(update.symbol)
            if (existingHolding != null) {
                holdingDao.updatePrice(update.symbol, update.currentPrice, now)
                updatedPriceCount++
            } else if (update.isBuy) {
                val known = TaiwanEtfCatalog.findBySymbol(update.symbol)
                holdingDao.upsert(
                    EtfHoldingEntity(
                        symbol = update.symbol,
                        name = update.name.trim().ifBlank { known?.name ?: update.symbol },
                        category = known?.category ?: "其他",
                        manualPrice = update.currentPrice,
                        priceUpdatedAt = now,
                        isSample = false
                    )
                )
                updatedPriceCount++
            }
        }

        return ImportExecutionSummary(
            importedCount = imported,
            overwrittenCount = overwritten,
            skippedDuplicateCount = skippedDup,
            skippedErrorCount = skippedErr,
            updatedPriceCount = updatedPriceCount
        )
    }

    suspend fun updateReminderSettings(enabled: Boolean, day: Int, hour: Int, minute: Int) {
        preferences.updateReminderConfig(enabled, day, hour, minute)
    }

    suspend fun saveLastSheetUrl(url: String) {
        preferences.saveLastSheetUrl(url)
    }
}
